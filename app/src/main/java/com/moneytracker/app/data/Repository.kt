package com.moneytracker.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import kotlin.random.Random

class Repository(private val db: AppDatabase) {
    private val txDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val subDao = db.subscriptionDao()
    private val pendingDao = db.pendingDao()

    val transactions: Flow<List<TransactionEntity>> = txDao.observeAll()
    val budgets: Flow<List<BudgetEntity>> = budgetDao.observeAll()
    val subscriptions: Flow<List<SubscriptionEntity>> = subDao.observeAll()
    val pending: Flow<List<PendingPayment>> = pendingDao.observePending()

    // ---------------- Detected payments ----------------

    suspend fun pendingPayment(id: Long) = pendingDao.getById(id)

    /**
     * Stores a detected payment; returns its id, or null if it was already seen.
     * The same payment often arrives twice (bank SMS + UPI app notification): matching amount
     * within 10 minutes counts as one, keeping whichever merchant name is more specific.
     */
    suspend fun addDetected(p: PendingPayment): Long? = db.withTransaction {
        val key = com.moneytracker.app.sms.BankSmsParser.merchantKey(p.merchant)
        val learned = pendingDao.rule(key)?.category
        val withCategory = if (learned != null && learned.type == p.type) p.copy(category = learned) else p
        if (p.isAutoPay) {
            val exists = subDao.getActive().any {
                it.amountMinor == p.amountMinor && com.moneytracker.app.sms.BankSmsParser.merchantKey(it.name) == key
            }
            if (exists) return@withTransaction null
        } else {
            val window = 10 * 60 * 1000L
            val near = pendingDao.findNear(p.type, p.amountMinor, p.receivedAt - window, p.receivedAt + window)
            if (near != null) {
                if (near.status != PendingStatus.IGNORED && isGeneric(near.merchant) && !isGeneric(p.merchant)) {
                    pendingDao.rename(near.id, p.merchant, withCategory.category)
                    // Already auto-added under the generic name? Give the saved entry the better name too.
                    if (near.status == PendingStatus.ADDED) {
                        val day = java.time.Instant.ofEpochMilli(near.receivedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                        txDao.find(near.amountMinor, near.merchant, day)?.let { t ->
                            val generic = t.category == Category.OTHER_EXPENSE || t.category == Category.OTHER_INCOME
                            txDao.upsert(t.copy(note = p.merchant, category = if (generic) withCategory.category else t.category))
                        }
                    }
                }
                return@withTransaction null
            }
        }
        pendingDao.insert(withCategory).takeIf { it > 0 }
    }

    private fun isGeneric(name: String) = name in setOf("Bank payment", "Money received", "UPI payment", "UPI received")

    /** Turns a detected payment into a transaction (optionally edited) and remembers its category. */
    suspend fun confirmDetected(id: Long, edited: TransactionEntity? = null): Long? = db.withTransaction {
        val p = pendingDao.getById(id) ?: return@withTransaction null
        if (p.status != PendingStatus.PENDING) return@withTransaction null
        if (p.isAutoPay) {
            // AutoPay becomes a bill; the first debit is expected one cycle from now.
            val category = edited?.category ?: p.category
            val sub = SubscriptionEntity(name = p.merchant, amountMinor = p.amountMinor, category = category,
                cycle = p.cycle ?: BillingCycle.MONTHLY, nextDueDate = LocalDate.now())
            val subId = subDao.upsert(sub.copy(nextDueDate = sub.dueDateAfter(LocalDate.now())))
            pendingDao.setStatus(id, PendingStatus.ADDED)
            return@withTransaction subId
        }
        val draft = edited ?: TransactionEntity(
            type = p.type,
            amountMinor = p.amountMinor,
            category = p.category,
            note = p.merchant,
            date = java.time.Instant.ofEpochMilli(p.receivedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate(),
            paymentMethod = p.method,
        )
        // If this is the monthly debit of a bill you track, link it and move the bill to its next due date.
        val noteKey = com.moneytracker.app.sms.BankSmsParser.merchantKey(draft.note)
        val bill = if (draft.type == TransactionType.EXPENSE && noteKey.length >= 3) subDao.getActive().firstOrNull {
            val k = com.moneytracker.app.sms.BankSmsParser.merchantKey(it.name)
            it.amountMinor == draft.amountMinor && k.length >= 3 && (k in noteKey || noteKey in k) &&
                it.nextDueDate <= LocalDate.now().plusDays(7)
        } else null
        val t = if (bill != null) draft.copy(subscriptionId = bill.id) else draft
        if (bill != null) subDao.upsert(bill.copy(nextDueDate = bill.dueDateAfter(bill.nextDueDate)))
        val txId = txDao.upsert(t)
        pendingDao.setStatus(id, PendingStatus.ADDED)
        pendingDao.saveRule(MerchantRule(com.moneytracker.app.sms.BankSmsParser.merchantKey(p.merchant), t.category))
        txId
    }

    suspend fun ignoreDetected(id: Long) = pendingDao.setStatus(id, PendingStatus.IGNORED)

    /** Undo an automatic add: remove the transaction (or bill) it created and mark the payment ignored. */
    suspend fun undoDetected(pendingId: Long, createdId: Long) = db.withTransaction {
        val p = pendingDao.getById(pendingId) ?: return@withTransaction
        if (p.status != PendingStatus.ADDED) return@withTransaction
        if (p.isAutoPay) {
            subDao.getById(createdId)?.let { subDao.delete(it) }
        } else {
            txDao.getById(createdId)?.let { txDao.delete(it) }
        }
        pendingDao.setStatus(pendingId, PendingStatus.IGNORED)
    }

    suspend fun transaction(id: Long) = txDao.getById(id)
    suspend fun allTransactions() = txDao.getAll()
    suspend fun saveTransaction(t: TransactionEntity): Long {
        // Re-categorising a merchant you've auto-added before teaches the next guess.
        if (t.id != 0L && t.note.isNotBlank()) {
            val key = com.moneytracker.app.sms.BankSmsParser.merchantKey(t.note)
            if (pendingDao.rule(key) != null) pendingDao.saveRule(MerchantRule(key, t.category))
        }
        return txDao.upsert(t)
    }
    suspend fun deleteTransaction(t: TransactionEntity) = txDao.delete(t)
    suspend fun restoreTransaction(t: TransactionEntity) = txDao.upsert(t)
    suspend fun importTransactions(list: List<TransactionEntity>) = txDao.insertAll(list)

    suspend fun setBudget(key: String, limitMinor: Long) = budgetDao.upsert(BudgetEntity(key, limitMinor))
    suspend fun removeBudget(key: String) = budgetDao.delete(key)

    suspend fun subscription(id: Long) = subDao.getById(id)
    suspend fun activeSubscriptions() = subDao.getActive()
    suspend fun saveSubscription(s: SubscriptionEntity) = subDao.upsert(s)
    suspend fun deleteSubscription(s: SubscriptionEntity) = subDao.delete(s)

    /** Logs a payment as an expense and moves the subscription to its next due date. */
    suspend fun markSubscriptionPaid(s: SubscriptionEntity, paidOn: LocalDate = LocalDate.now()) {
        db.withTransaction {
            txDao.upsert(
                TransactionEntity(
                    type = TransactionType.EXPENSE,
                    amountMinor = s.amountMinor,
                    category = s.category,
                    note = s.name,
                    date = paidOn,
                    paymentMethod = s.paymentMethod,
                    subscriptionId = s.id,
                )
            )
            subDao.upsert(s.copy(nextDueDate = s.dueDateAfter(s.nextDueDate)))
        }
    }

    /** Adds everything brought over from the original app in one go. */
    suspend fun importLegacy(r: LegacyImport.Result) = db.withTransaction {
        if (r.transactions.isNotEmpty()) txDao.insertAll(r.transactions)
        r.budgets.forEach { budgetDao.upsert(it) }
        r.subscriptions.forEach { subDao.upsert(it) }
    }

    suspend fun clearAll() {
        db.withTransaction {
            txDao.deleteAll()
            budgetDao.deleteAll()
            subDao.deleteAll()
            pendingDao.deleteAll()
            pendingDao.deleteRules()
        }
    }

    suspend fun loadSampleData() {
        val today = LocalDate.now()
        val rnd = Random(42)
        val list = mutableListOf<TransactionEntity>()
        for (monthsAgo in 0..3) {
            val monthStart = today.minusMonths(monthsAgo.toLong()).withDayOfMonth(1)
            val lastDay = if (monthsAgo == 0) today.dayOfMonth else monthStart.lengthOfMonth()
            fun on(day: Int) = monthStart.withDayOfMonth(day.coerceIn(1, lastDay))
            list += TransactionEntity(type = TransactionType.INCOME, amountMinor = 85_000_00, category = Category.SALARY,
                note = "Monthly salary", date = on(1), paymentMethod = PaymentMethod.BANK)
            if (lastDay >= 3) list += TransactionEntity(type = TransactionType.EXPENSE, amountMinor = 22_000_00,
                category = Category.RENT, note = "House rent", date = on(3), paymentMethod = PaymentMethod.BANK)
            if (lastDay >= 15 && monthsAgo % 2 == 1) list += TransactionEntity(type = TransactionType.INCOME,
                amountMinor = 12_500_00, category = Category.FREELANCE, note = "Website project", date = on(15),
                paymentMethod = PaymentMethod.BANK)
            val daily = listOf(
                Triple(Category.FOOD, "Lunch", 150..450),
                Triple(Category.FOOD, "Swiggy order", 250..700),
                Triple(Category.GROCERIES, "Groceries", 400..1800),
                Triple(Category.TRANSPORT, "Metro / auto", 40..250),
                Triple(Category.SHOPPING, "Amazon", 500..3000),
                Triple(Category.ENTERTAINMENT, "Movie", 300..900),
                Triple(Category.FUEL, "Petrol", 500..1500),
                Triple(Category.HEALTH, "Pharmacy", 150..800),
            )
            for (day in 1..lastDay) {
                repeat(rnd.nextInt(0, 3)) {
                    val (cat, note, range) = daily[rnd.nextInt(daily.size)]
                    list += TransactionEntity(type = TransactionType.EXPENSE,
                        amountMinor = rnd.nextInt(range.first, range.last) * 100L, category = cat, note = note,
                        date = on(day), paymentMethod = if (rnd.nextBoolean()) PaymentMethod.UPI else PaymentMethod.CARD)
                }
            }
            if (lastDay >= 10) list += TransactionEntity(type = TransactionType.EXPENSE, amountMinor = 1_850_00,
                category = Category.BILLS, note = "Electricity bill", date = on(10), paymentMethod = PaymentMethod.UPI)
        }
        db.withTransaction {
            txDao.insertAll(list)
            budgetDao.upsert(BudgetEntity(BudgetEntity.OVERALL, 60_000_00))
            budgetDao.upsert(BudgetEntity(Category.FOOD.name, 8_000_00))
            budgetDao.upsert(BudgetEntity(Category.SHOPPING.name, 6_000_00))
            budgetDao.upsert(BudgetEntity(Category.ENTERTAINMENT.name, 2_500_00))
            subDao.upsert(SubscriptionEntity(name = "Netflix", amountMinor = 649_00, nextDueDate = today.plusDays(2)))
            subDao.upsert(SubscriptionEntity(name = "Spotify", amountMinor = 119_00, nextDueDate = today.plusDays(9)))
            subDao.upsert(SubscriptionEntity(name = "Jio Fiber", amountMinor = 999_00, category = Category.RECHARGE,
                nextDueDate = today.plusDays(1)))
            subDao.upsert(SubscriptionEntity(name = "Gym membership", amountMinor = 6_000_00, category = Category.HEALTH,
                cycle = BillingCycle.QUARTERLY, nextDueDate = today.plusDays(20), remindDaysBefore = 3))
            subDao.upsert(SubscriptionEntity(name = "Amazon Prime", amountMinor = 1_499_00,
                cycle = BillingCycle.YEARLY, nextDueDate = today.plusMonths(5), remindDaysBefore = 7))
        }
    }
}
