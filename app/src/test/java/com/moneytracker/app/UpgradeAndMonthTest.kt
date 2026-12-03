package com.moneytracker.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.moneytracker.app.data.BillingCycle
import com.moneytracker.app.data.Category
import com.moneytracker.app.data.LegacyImport
import com.moneytracker.app.data.TransactionEntity
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.statsFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class UpgradeAndMonthTest {
    private val app get() = ApplicationProvider.getApplicationContext<MoneyTrackerApp>()
    private fun clockAt(date: String) = Clock.fixed(LocalDate.parse(date).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())

    @Test fun newMonthMovesAppAlongAndBudgetResets() = runBlocking {
        app.container.repository.saveTransaction(
            TransactionEntity(type = TransactionType.EXPENSE, amountMinor = 50_000, category = Category.FOOD, date = LocalDate.parse("2026-11-28"))
        )
        val vm = AppViewModel(app, clockAt("2026-11-30"))
        assertEquals(YearMonth.of(2026, 11), vm.month.value)

        // App stays open; midnight passes into December
        vm.clock = clockAt("2026-12-01")
        vm.onDateMaybeChanged()
        assertEquals(YearMonth.of(2026, 12), vm.month.value)
        assertEquals(LocalDate.parse("2026-12-01"), vm.today.value)

        // December starts fresh: November's spending no longer counts
        val all = app.container.repository.transactions.first()
        assertEquals(0L, all.statsFor(vm.month.value).expense)
        assertEquals(50_000L, all.statsFor(YearMonth.of(2026, 11)).expense)
    }

    @Test fun lookingAtAnOldMonthOnPurposeStaysPut() {
        val vm = AppViewModel(app, clockAt("2026-11-30"))
        vm.setMonth(YearMonth.of(2026, 10))
        vm.clock = clockAt("2026-12-01")
        vm.onDateMaybeChanged()
        assertEquals(YearMonth.of(2026, 10), vm.month.value)
        // Going back to the current month resumes following it
        vm.setMonth(YearMonth.of(2026, 12))
        vm.clock = clockAt("2027-01-01")
        vm.onDateMaybeChanged()
        assertEquals(YearMonth.of(2027, 1), vm.month.value)
    }

    private val oldTransactions = """
        [
          {"id":"a1","title":"Lunch Special","amount":250.0,"type":"EXPENSE","category":"FOOD","date":1764324000000,"vendor":"Cafe Bloom","tags":["work"],"splits":[]},
          {"id":"a2","title":"Salary","amount":85000.0,"type":"INCOME","category":"SALARY","date":1764583200000},
          {"id":"a3","title":"Zomato refund","amount":120.5,"type":"REFUND","category":"FOOD","date":1764669600000,"isAutoRefund":true},
          {"id":"a4","title":"Rent","amount":22000,"type":"EXPENSE","category":"HOME","dateString":"2026-11-03"},
          {"id":"bad","title":"Broken","amount":"oops"}
        ]
    """.trimIndent()
    private val oldBudgets = """[{"category":"FOOD","monthlyLimit":8000.0},{"category":"SHOPPING","monthlyLimit":5000.0}]"""
    private val oldSubs = """[{"id":"s1","name":"Netflix","amount":649.0,"billingCycle":"MONTHLY","dueDayOfMonth":5,"reminderDaysPrior":2,"isActive":true,"category":"ENTERTAINMENT"}]"""

    @Test fun parsesTheOldAppFormat() {
        val r = LegacyImport.parse(oldTransactions, oldBudgets, oldSubs, "₹", "Dinesh", LocalDate.parse("2026-12-03"))
        assertEquals(4, r.transactions.size)
        val lunch = r.transactions[0]
        assertEquals(25_000L, lunch.amountMinor)
        assertEquals(Category.FOOD, lunch.category)
        assertEquals("Lunch Special · Cafe Bloom", lunch.note)
        assertEquals(Category.SALARY, r.transactions[1].category)
        assertEquals(TransactionType.INCOME, r.transactions[2].type)
        assertEquals(Category.REFUND, r.transactions[2].category)
        assertEquals(12_050L, r.transactions[2].amountMinor)
        assertEquals(Category.RENT, r.transactions[3].category)
        assertEquals(LocalDate.parse("2026-11-03"), r.transactions[3].date)
        assertEquals(2, r.budgets.size)
        val netflix = r.subscriptions.single()
        assertEquals(BillingCycle.MONTHLY, netflix.cycle)
        assertEquals(LocalDate.parse("2027-01-05").minusMonths(1), netflix.nextDueDate)
        assertEquals("INR", r.currencyCode)
    }

    @Test fun updatingOverTheOldAppBringsDataAcrossOnce() = runBlocking {
        app.getSharedPreferences(LegacyImport.PREFS, Context.MODE_PRIVATE).edit()
            .putString("transactions_json", oldTransactions)
            .putString("budgets_json", oldBudgets)
            .putString("subscriptions_json", oldSubs)
            .putString("currency_symbol", "₹")
            .putString("user_name", "Dinesh")
            .commit()
        val repo = app.container.repository
        AppViewModel(app)
        waitFor { app.container.settings.settings.first().legacyImported }
        assertEquals(4, repo.transactions.first().size)
        assertEquals(2, repo.budgets.first().size)
        assertEquals("Netflix", repo.subscriptions.first().single().name)
        assertEquals("Dinesh", app.container.settings.settings.first().userName)

        // Opening the app again doesn't import twice
        AppViewModel(app)
        Thread.sleep(300); ShadowLooper.idleMainLooper()
        assertEquals(4, repo.transactions.first().size)
    }

    private suspend fun waitFor(condition: suspend () -> Boolean) {
        repeat(100) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            Thread.sleep(50)
        }
        assertTrue("timed out", condition())
    }
}
