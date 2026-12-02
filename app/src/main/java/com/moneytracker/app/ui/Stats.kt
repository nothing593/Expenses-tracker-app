package com.moneytracker.app.ui

import com.moneytracker.app.data.Category
import com.moneytracker.app.data.TransactionEntity
import com.moneytracker.app.data.TransactionType
import java.time.LocalDate
import java.time.YearMonth

data class MonthStats(
    val month: YearMonth,
    val transactions: List<TransactionEntity>,
    val income: Long,
    val expense: Long,
    val byCategory: List<Pair<Category, Long>>,
    val dailyExpense: List<Long>,
) {
    val net: Long get() = income - expense

    /** Days elapsed in the month (all days for past months, up to today for the current one). */
    val daysElapsed: Int
        get() {
            val today = LocalDate.now()
            return when {
                month == YearMonth.from(today) -> today.dayOfMonth
                month.isBefore(YearMonth.from(today)) -> month.lengthOfMonth()
                else -> 0
            }
        }

    val averageDaily: Long get() = if (daysElapsed > 0) expense / daysElapsed else 0

    fun spentIn(category: Category): Long = byCategory.firstOrNull { it.first == category }?.second ?: 0
}

fun List<TransactionEntity>.statsFor(month: YearMonth): MonthStats {
    val inMonth = filter { YearMonth.from(it.date) == month }
    val expenses = inMonth.filter { it.type == TransactionType.EXPENSE }
    val daily = LongArray(month.lengthOfMonth())
    expenses.forEach { daily[it.date.dayOfMonth - 1] += it.amountMinor }
    return MonthStats(
        month = month,
        transactions = inMonth,
        income = inMonth.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor },
        expense = expenses.sumOf { it.amountMinor },
        byCategory = expenses.groupBy { it.category }
            .map { (c, list) -> c to list.sumOf { it.amountMinor } }
            .sortedByDescending { it.second },
        dailyExpense = daily.toList(),
    )
}
