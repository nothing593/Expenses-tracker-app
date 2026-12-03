package com.moneytracker.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Brings data across from the original Money Tracker app (version 1.0). That app kept everything as JSON
 * in the "money_tracker_prefs" settings file, which Android keeps when this version is installed over it.
 * Every field is read defensively; anything unreadable is skipped rather than crashing.
 */
object LegacyImport {
    const val PREFS = "money_tracker_prefs"

    data class Result(
        val transactions: List<TransactionEntity>,
        val budgets: List<BudgetEntity>,
        val subscriptions: List<SubscriptionEntity>,
        val currencyCode: String?,
        val userName: String?,
    ) {
        val isEmpty get() = transactions.isEmpty() && budgets.isEmpty() && subscriptions.isEmpty()
    }

    /** Reads the old settings file, if it's there. */
    fun read(context: Context, today: LocalDate = LocalDate.now()): Result? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.all.isEmpty()) return null
        return parse(
            transactionsJson = prefs.getString("transactions_json", null),
            budgetsJson = prefs.getString("budgets_json", null),
            subscriptionsJson = prefs.getString("subscriptions_json", null),
            currencySymbol = prefs.getString("currency_symbol", null),
            userName = prefs.getString("user_name", null),
            today = today,
        )
    }

    fun parse(
        transactionsJson: String?,
        budgetsJson: String?,
        subscriptionsJson: String?,
        currencySymbol: String?,
        userName: String?,
        today: LocalDate = LocalDate.now(),
    ): Result = Result(
        transactions = objects(transactionsJson).mapNotNull { runCatching { transaction(it, today) }.getOrNull() },
        budgets = budgets(budgetsJson),
        subscriptions = objects(subscriptionsJson).mapNotNull { runCatching { subscription(it, today) }.getOrNull() },
        currencyCode = currencySymbol?.let(::currencyFor),
        userName = userName?.trim()?.takeIf { it.isNotEmpty() },
    )

    private fun objects(json: String?): List<JSONObject> {
        if (json.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }

    private fun JSONObject.text(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { k -> optString(k, "").trim().takeIf { it.isNotEmpty() && it != "null" } }

    private fun JSONObject.money(vararg keys: String): Long? = keys.firstNotNullOfOrNull { k ->
        if (!has(k)) return@firstNotNullOfOrNull null
        val v = optDouble(k, Double.NaN)
        if (v.isNaN() || v == 0.0) null
        else BigDecimal(v).abs().setScale(2, RoundingMode.HALF_UP).movePointRight(2).toLong()
    }

    private fun transaction(o: JSONObject, today: LocalDate): TransactionEntity? {
        val amount = o.money("amount", "totalAmount") ?: return null
        val rawType = o.text("type")?.uppercase().orEmpty()
        val isRefund = rawType == "REFUND" || o.optBoolean("isAutoRefund", false)
        val type = if (rawType == "INCOME" || isRefund) TransactionType.INCOME else TransactionType.EXPENSE
        val category = if (isRefund) Category.REFUND else categoryFor(o.text("category"), type)
        val note = listOfNotNull(o.text("title", "description"), o.text("vendor", "merchant"))
            .distinct().joinToString(" · ").take(120)
        return TransactionEntity(
            type = type,
            amountMinor = amount,
            category = category,
            note = note.ifEmpty { o.text("note", "notes")?.take(120).orEmpty() },
            date = dateOf(o, today),
            paymentMethod = PaymentMethod.OTHER,
        )
    }

    private fun dateOf(o: JSONObject, today: LocalDate): LocalDate {
        val zone = ZoneId.systemDefault()
        val n = o.optLong("date", Long.MIN_VALUE)
        if (n != Long.MIN_VALUE) {
            return when {
                n > 100_000_000_000L -> Instant.ofEpochMilli(n).atZone(zone).toLocalDate()   // milliseconds
                n > 1_000_000_000L -> Instant.ofEpochSecond(n).atZone(zone).toLocalDate()    // seconds
                n in 1..100_000 -> LocalDate.ofEpochDay(n)                                   // days
                else -> today
            }
        }
        val s = o.text("date", "dateString") ?: return today
        return runCatching { LocalDate.parse(s.take(10)) }.getOrNull() ?: today
    }

    /** Maps the old app's category names onto this app's categories. */
    fun categoryFor(raw: String?, type: TransactionType): Category {
        val key = raw?.trim()?.uppercase()?.replace(' ', '_').orEmpty()
        Category.entries.firstOrNull { it.name == key && it.type == type }?.let { return it }
        val mapped = when {
            key.contains("FOOD") || key.contains("DINING") -> Category.FOOD
            key.contains("GROCER") -> Category.GROCERIES
            key == "HOME_SUPPLIES" || key.contains("SHOP") -> Category.SHOPPING
            key == "HOME" || key.contains("RENT") -> Category.RENT
            key.contains("BILL") || key.contains("UTIL") -> Category.BILLS
            key.contains("ENTERTAIN") -> Category.ENTERTAINMENT
            key.contains("HEALTH") || key.contains("MEDIC") -> Category.HEALTH
            key.contains("INVEST") -> Category.INVESTMENT
            key.contains("TRANSPORT") || key.contains("TRAVEL") || key.contains("COMMUTE") -> Category.TRANSPORT
            key.contains("FUEL") || key.contains("GAS") -> Category.FUEL
            key.contains("SUBSCRI") -> Category.SUBSCRIPTIONS
            key.contains("EDUCA") -> Category.EDUCATION
            key.contains("SALARY") -> Category.SALARY
            key.contains("FREELANCE") -> Category.FREELANCE
            key.contains("REFUND") -> Category.REFUND
            else -> null
        }
        return if (mapped != null && mapped.type == type) mapped
        else if (type == TransactionType.EXPENSE) Category.OTHER_EXPENSE else Category.OTHER_INCOME
    }

    private fun budgets(json: String?): List<BudgetEntity> {
        if (json.isNullOrBlank()) return emptyList()
        val fromArray = objects(json).mapNotNull { o ->
            val limit = o.money("monthlyLimit", "limit", "amount") ?: return@mapNotNull null
            BudgetEntity(categoryFor(o.text("category"), TransactionType.EXPENSE).name, limit)
        }
        if (fromArray.isNotEmpty()) return fromArray.distinctBy { it.key }
        // Or an object: { "FOOD": 8000, ... } / { "FOOD": { "monthlyLimit": 8000 } }
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        return obj.keys().asSequence().mapNotNull { k ->
            val limit = obj.optJSONObject(k)?.money("monthlyLimit", "limit", "amount")
                ?: obj.optDouble(k, Double.NaN).takeIf { !it.isNaN() && it > 0 }
                    ?.let { BigDecimal(it).setScale(2, RoundingMode.HALF_UP).movePointRight(2).toLong() }
                ?: return@mapNotNull null
            BudgetEntity(categoryFor(k, TransactionType.EXPENSE).name, limit)
        }.distinctBy { it.key }.toList()
    }

    private fun subscription(o: JSONObject, today: LocalDate): SubscriptionEntity? {
        val name = o.text("name", "title") ?: return null
        val amount = o.money("amount") ?: return null
        val raw = o.text("billingCycle", "cycle")?.uppercase().orEmpty()
        val cycle = when {
            raw.startsWith("WEEK") -> BillingCycle.WEEKLY
            raw.startsWith("QUART") -> BillingCycle.QUARTERLY
            raw.startsWith("YEAR") || raw.startsWith("ANNUAL") -> BillingCycle.YEARLY
            else -> BillingCycle.MONTHLY
        }
        val day = o.optInt("dueDayOfMonth", o.optInt("dueDay", today.dayOfMonth)).coerceIn(1, 31)
        var due = today.withDayOfMonth(minOf(day, today.lengthOfMonth()))
        if (due.isBefore(today)) due = due.plusMonths(1).let { it.withDayOfMonth(minOf(day, it.lengthOfMonth())) }
        return SubscriptionEntity(
            name = name.take(60),
            amountMinor = amount,
            category = categoryFor(o.text("category"), TransactionType.EXPENSE).let {
                if (it == Category.OTHER_EXPENSE) Category.SUBSCRIPTIONS else it
            },
            cycle = cycle,
            nextDueDate = due,
            billingDay = day,
            remindDaysBefore = o.optInt("reminderDaysPrior", o.optInt("reminderDays", 1)).coerceIn(0, 7),
            active = o.optBoolean("isActive", true),
        )
    }

    private fun currencyFor(symbol: String): String? = when (symbol.trim()) {
        "₹", "Rs", "Rs.", "INR" -> "INR"
        "$", "US$", "USD" -> "USD"
        "€", "EUR" -> "EUR"
        "£", "GBP" -> "GBP"
        "¥", "JPY" -> "JPY"
        "C$", "CA$", "CAD" -> "CAD"
        "A$", "AU$", "AUD" -> "AUD"
        "AED", "د.إ" -> "AED"
        "S$", "SGD" -> "SGD"
        else -> null
    }
}
