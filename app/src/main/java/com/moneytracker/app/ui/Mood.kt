package com.moneytracker.app.ui

import androidx.compose.ui.graphics.Color
import com.moneytracker.app.data.TransactionEntity
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.theme.Vibe
import java.time.LocalDate
import java.time.YearMonth

/**
 * How the month feels, based on spending pace against the monthly budget.
 * [headline] uses *asterisks* for the words shown in italics.
 */
enum class SpendMood(
    val word: String,
    val headline: String,
    val card: Color,
    val cardDeep: Color,
    val buddy: Color,
) {
    CHILL("Chill", "You're *crushing* it this month", Vibe.Forest, Vibe.ForestDeep, Vibe.Sun),
    BALANCED("Balanced", "Right on *track*, nice and steady", Vibe.Cobalt, Vibe.CobaltDeep, Vibe.Pink),
    CAREFUL("Careful", "Spending is *creeping* up a bit", Color(0xFFA0671A), Color(0xFF7D4F12), Vibe.Sky),
    STRETCHED("Stretched", "Time to *slow down* a little", Color(0xFFB4532F), Color(0xFF8A3B1F), Vibe.Sun),
    OVER("Over", "Over budget. *Reset* mode on", Color(0xFF9E2F3A), Color(0xFF75202A), Vibe.Pink);

    companion object {
        /** Ratio of actual spending to where spending "should" be by now. */
        fun of(stats: MonthStats, limit: Long?, today: LocalDate = LocalDate.now()): SpendMood? {
            if (limit == null || limit <= 0) return null
            if (stats.expense > limit) return OVER
            val month = stats.month
            val fraction = when {
                month == YearMonth.from(today) -> today.dayOfMonth.toDouble() / month.lengthOfMonth()
                month.isBefore(YearMonth.from(today)) -> 1.0
                else -> return CHILL
            }
            val pace = stats.expense / (limit * fraction)
            return when {
                pace < 0.75 -> CHILL
                pace < 1.0 -> BALANCED
                pace < 1.15 -> CAREFUL
                else -> STRETCHED
            }
        }
    }
}

data class Streak(val days: Int, val withBudget: Boolean)

/**
 * With a budget: consecutive days (ending today) where spending stayed within the daily allowance.
 * Without one: consecutive days (ending today or yesterday) with at least one transaction logged.
 */
fun streakOf(transactions: List<TransactionEntity>, monthlyLimit: Long?, today: LocalDate = LocalDate.now()): Streak {
    if (transactions.isEmpty()) return Streak(0, monthlyLimit != null)
    val first = transactions.minOf { it.date }
    if (monthlyLimit != null && monthlyLimit > 0) {
        val spentByDay = transactions.filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.date }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
        var day = today
        var count = 0
        while (!day.isBefore(first) && count < 3650) {
            val allowance = monthlyLimit / day.lengthOfMonth()
            if ((spentByDay[day] ?: 0) > allowance) break
            count++
            day = day.minusDays(1)
        }
        return Streak(count, true)
    }
    val days = transactions.map { it.date }.toHashSet()
    var day = if (today in days) today else today.minusDays(1)
    var count = 0
    while (day in days) {
        count++
        day = day.minusDays(1)
    }
    return Streak(count, false)
}
