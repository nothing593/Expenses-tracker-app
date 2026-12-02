package com.moneytracker.app.util

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object Dates {
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy")
    private val shortMonth = DateTimeFormatter.ofPattern("MMM")
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM")
    private val full = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
    private val dayHeader = DateTimeFormatter.ofPattern("EEEE, d MMM")

    fun monthYear(month: YearMonth): String = month.format(monthYear)
    fun shortMonth(month: YearMonth): String = month.format(shortMonth)
    fun dayMonth(date: LocalDate): String = date.format(dayMonth)
    fun full(date: LocalDate): String = date.format(full)

    fun relativeDay(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> if (date.year == today.year) date.format(dayHeader) else date.format(full)
    }

    fun dueLabel(due: LocalDate, today: LocalDate = LocalDate.now()): String {
        val days = ChronoUnit.DAYS.between(today, due)
        return when {
            days < -1 -> "Overdue by ${-days} days"
            days == -1L -> "Overdue by 1 day"
            days == 0L -> "Due today"
            days == 1L -> "Due tomorrow"
            days < 7 -> "Due in $days days"
            else -> "Due ${dayMonth(due)}"
        }
    }

    fun daysUntil(due: LocalDate, today: LocalDate = LocalDate.now()): Long =
        ChronoUnit.DAYS.between(today, due)
}
