package com.moneytracker.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "transactions", indices = [Index("date")])
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    /** Amount in minor units (paise / cents). Always positive. */
    val amountMinor: Long,
    val category: Category,
    val note: String = "",
    val date: LocalDate,
    val paymentMethod: PaymentMethod = PaymentMethod.UPI,
    val subscriptionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** A monthly spending limit. [key] is a [Category] name or [OVERALL]. */
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val key: String,
    val limitMinor: Long,
) {
    val category: Category? get() = Category.entries.firstOrNull { it.name == key }

    companion object {
        const val OVERALL = "__overall__"
    }
}

enum class BillingCycle(val label: String, val months: Int) {
    WEEKLY("Weekly", 0),
    MONTHLY("Monthly", 1),
    QUARTERLY("Quarterly", 3),
    YEARLY("Yearly", 12);

    /** Cost of one cycle expressed per month. */
    fun monthlyEquivalent(amountMinor: Long): Long = yearlyEquivalent(amountMinor) / 12

    fun yearlyEquivalent(amountMinor: Long): Long = when (this) {
        WEEKLY -> amountMinor * 52
        else -> amountMinor * (12 / months)
    }
}

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val category: Category = Category.SUBSCRIPTIONS,
    val cycle: BillingCycle = BillingCycle.MONTHLY,
    val nextDueDate: LocalDate,
    /** Preferred day of month, so a bill due on the 31st stays on month-end instead of drifting. */
    val billingDay: Int = nextDueDate.dayOfMonth,
    val remindDaysBefore: Int = 1,
    val paymentMethod: PaymentMethod = PaymentMethod.UPI,
    val active: Boolean = true,
) {
    fun dueDateAfter(date: LocalDate): LocalDate = when (cycle) {
        BillingCycle.WEEKLY -> date.plusWeeks(1)
        else -> {
            val next = date.plusMonths(cycle.months.toLong())
            next.withDayOfMonth(minOf(billingDay, next.lengthOfMonth()))
        }
    }
}
