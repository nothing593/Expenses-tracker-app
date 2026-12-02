package com.moneytracker.app.sms

import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.moneytracker.app.MoneyTrackerApp
import com.moneytracker.app.data.AppDatabase
import com.moneytracker.app.data.Category
import com.moneytracker.app.data.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DetectionFlowTest {
    private val app get() = ApplicationProvider.getApplicationContext<MoneyTrackerApp>()
    private val repo get() = app.container.repository

    @get:Rule
    val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun smsBecomesReviewItemThenTransaction() = runBlocking {
        val sms = "Sent Rs.450.00 From HDFC Bank A/C *1234 To ZOMATO On 02/12/26 Ref 634512345678"
        val id = PaymentDetector.handle(app, "AX-HDFCBK", sms, System.currentTimeMillis(), notify = false)
        assertNotNull(id)
        // The same SMS again (e.g. live + 90-day scan) is not duplicated
        assertNull(PaymentDetector.handle(app, "VM-HDFCBK", sms, System.currentTimeMillis(), notify = false))
        // Personal numbers are ignored
        assertNull(PaymentDetector.handle(app, "+919812345678", "Sent Rs.10 To ZOMATO", System.currentTimeMillis(), notify = false))

        val pending = repo.pending.first()
        assertEquals(1, pending.size)
        assertEquals("Zomato", pending.first().merchant)
        assertEquals(Category.FOOD, pending.first().category)

        repo.confirmDetected(id!!)
        assertTrue(repo.pending.first().isEmpty())
        val tx = repo.transactions.first().single()
        assertEquals(45000L, tx.amountMinor)
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals("Zomato", tx.note)
        // Confirming twice does nothing
        assertNull(repo.confirmDetected(id))
    }

    @Test fun remembersYourCategoryForAMerchant() = runBlocking {
        val first = PaymentDetector.handle(app, "AX-HDFCBK", "Sent Rs.80.00 From HDFC Bank A/C *1234 To RAMU TEA STALL On 01/12/26 Ref 1", 1L, false)!!
        assertEquals(Category.OTHER_EXPENSE, repo.pendingPayment(first)!!.category)
        val p = repo.pendingPayment(first)!!
        repo.confirmDetected(first, com.moneytracker.app.data.TransactionEntity(
            type = p.type, amountMinor = p.amountMinor, category = Category.FOOD, note = p.merchant, date = java.time.LocalDate.now(),
        ))
        val second = PaymentDetector.handle(app, "AX-HDFCBK", "Sent Rs.90.00 From HDFC Bank A/C *1234 To RAMU TEA STALL On 02/12/26 Ref 2", 2L, false)!!
        assertEquals(Category.FOOD, repo.pendingPayment(second)!!.category)
    }

    @Test fun ignoredPaymentsLeaveTheList() = runBlocking {
        val id = PaymentDetector.handle(app, "AX-AXISBK", "INR 200.00 debited A/c XX9876 UPI/P2M/634512349876/UBER INDIA", 3L, false)!!
        repo.ignoreDetected(id)
        assertTrue(repo.pending.first().isEmpty())
        assertTrue(repo.transactions.first().isEmpty())
    }

    @Test fun upgradeFromVersion1KeepsData() {
        migrations.createDatabase("migration-test", 1).use { db ->
            db.execSQL(
                "INSERT INTO transactions (id, type, amountMinor, category, note, date, paymentMethod, subscriptionId, createdAt) " +
                    "VALUES (1, 'EXPENSE', 12300, 'FOOD', 'Lunch', 20000, 'UPI', NULL, 0)"
            )
        }
        migrations.runMigrationsAndValidate("migration-test", 2, true).use { db ->
            db.query("SELECT note, amountMinor FROM transactions").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Lunch", c.getString(0))
                assertEquals(12300L, c.getLong(1))
            }
            db.query("SELECT COUNT(*) FROM pending_payments").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }
}
