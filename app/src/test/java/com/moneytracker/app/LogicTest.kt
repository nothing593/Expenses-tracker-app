package com.moneytracker.app

import com.moneytracker.app.data.BillingCycle
import com.moneytracker.app.data.Category
import com.moneytracker.app.data.PaymentMethod
import com.moneytracker.app.data.SubscriptionEntity
import com.moneytracker.app.data.TransactionEntity
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.statsFor
import com.moneytracker.app.util.Csv
import com.moneytracker.app.util.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LogicTest {
    @Test fun parsesAmounts() {
        assertEquals(125050L, Money.parse("1,250.50"))
        assertEquals(100L, Money.parse("1"))
        assertEquals(5L, Money.parse(".05"))
        assertNull(Money.parse(""))
        assertNull(Money.parse("0"))
        assertNull(Money.parse("1.234"))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("."))
        assertEquals("1250.5", Money.toInput(125050))
    }

    @Test fun formatsIndianRupees() {
        assertEquals("₹1,00,000", Money.format(1_00_000_00, "INR"))
        assertEquals("₹12.50", Money.format(1250, "INR"))
        assertEquals("₹1.5L", Money.compact(1_50_000_00, "INR"))
        assertEquals("₹12,34,567.05", Money.format(12_34_567_05, "INR"))
        assertEquals("−₹500", Money.format(-500_00, "INR"))
        assertEquals("$1,234,567", Money.format(1_234_567_00, "USD"))
        assertEquals("¥1,235", Money.format(1_234_50, "JPY").replace("￥", "¥"))
    }

    @Test fun monthlyBillKeepsMonthEnd() {
        val s = SubscriptionEntity(name = "Rent", amountMinor = 100, nextDueDate = LocalDate.of(2026, 1, 31))
        val feb = s.dueDateAfter(s.nextDueDate)
        assertEquals(LocalDate.of(2026, 2, 28), feb)
        assertEquals(LocalDate.of(2026, 3, 31), s.dueDateAfter(feb))
        assertEquals(LocalDate.of(2026, 2, 7), s.copy(cycle = BillingCycle.WEEKLY).dueDateAfter(LocalDate.of(2026, 1, 31)))
    }

    @Test fun csvRoundTrip() {
        val list = listOf(
            TransactionEntity(type = TransactionType.EXPENSE, amountMinor = 45050, category = Category.FOOD,
                note = "Dinner, \"fancy\"", date = LocalDate.of(2026, 3, 4), paymentMethod = PaymentMethod.CARD),
            TransactionEntity(type = TransactionType.INCOME, amountMinor = 5_000_000, category = Category.SALARY,
                date = LocalDate.of(2026, 3, 1), paymentMethod = PaymentMethod.BANK),
        )
        val result = Csv.import(Csv.export(list))
        assertEquals(0, result.skipped)
        val back = result.transactions.sortedBy { it.date }
        assertEquals(list.sortedBy { it.date }.map { listOf(it.type, it.amountMinor, it.category, it.note, it.date, it.paymentMethod) },
            back.map { listOf(it.type, it.amountMinor, it.category, it.note, it.date, it.paymentMethod) })
    }

    @Test fun monthStats() {
        val list = listOf(
            TransactionEntity(type = TransactionType.EXPENSE, amountMinor = 300, category = Category.FOOD, date = LocalDate.of(2026, 3, 2)),
            TransactionEntity(type = TransactionType.EXPENSE, amountMinor = 200, category = Category.FUEL, date = LocalDate.of(2026, 3, 2)),
            TransactionEntity(type = TransactionType.INCOME, amountMinor = 1000, category = Category.SALARY, date = LocalDate.of(2026, 3, 1)),
            TransactionEntity(type = TransactionType.EXPENSE, amountMinor = 999, category = Category.FOOD, date = LocalDate.of(2026, 4, 1)),
        )
        val s = list.statsFor(YearMonth.of(2026, 3))
        assertEquals(500L, s.expense)
        assertEquals(1000L, s.income)
        assertEquals(500L, s.dailyExpense[1])
        assertEquals(Category.FOOD, s.byCategory.first().first)
    }

    @Test fun csvFromOtherAppsDatesAndAmounts() {
        assertEquals(LocalDate.of(2026, 11, 3), Csv.parseDate("03/11/2026"))
        assertEquals(LocalDate.of(2026, 11, 3), Csv.parseDate("Nov 03, 2026"))
        assertEquals(LocalDate.of(2026, 11, 3), Csv.parseDate("2026-11-03T10:15:00"))
        assertEquals(LocalDate.of(2026, 11, 3), Csv.parseDate("03 Nov 2026 10:15"))
        val r = Csv.import("Date,Description,Amount,Category\n03/11/2026,Lunch,₹250.00,Food\n04/11/2026,Refund,+120,Other\n")
        assertEquals(2, r.transactions.size)
        assertEquals(TransactionType.EXPENSE, r.transactions[0].type)
        assertEquals(25000L, r.transactions[0].amountMinor)
        assertEquals("Lunch", r.transactions[0].note)
        assertEquals(TransactionType.INCOME, r.transactions[1].type)
    }
}
