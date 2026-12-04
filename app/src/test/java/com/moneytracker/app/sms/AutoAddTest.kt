package com.moneytracker.app.sms

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.moneytracker.app.MoneyTrackerApp
import com.moneytracker.app.data.Category
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AutoAddTest {
    private val app get() = ApplicationProvider.getApplicationContext<MoneyTrackerApp>()
    private val repo get() = app.container.repository
    private val gpay = "com.google.android.apps.nbu.paisa.user"

    @Test fun livePaymentIsAddedStraightAwayAndUndoRemovesIt() = runBlocking {
        val id = PaymentDetector.handleNotification(app, gpay, "₹299 paid to Swiggy", null, 1_700_000_000_000)
        assertNotNull(id)
        val tx = repo.transactions.first().single()
        assertEquals("Swiggy", tx.note)
        assertEquals(29900L, tx.amountMinor)
        assertEquals(Category.FOOD, tx.category)
        assertTrue("nothing left to review", repo.pending.first().isEmpty())

        repo.undoDetected(id!!, tx.id)
        assertTrue(repo.transactions.first().isEmpty())
        // Undo twice is harmless
        repo.undoDetected(id, tx.id)
    }

    @Test fun withAutoAddOffItAsksFirst() = runBlocking {
        app.container.settings.setAutoAdd(false)
        PaymentDetector.handleNotification(app, gpay, "₹299 paid to Swiggy", null, 1_700_000_000_000)
        assertTrue(repo.transactions.first().isEmpty())
        assertEquals(1, repo.pending.first().size)
    }

    @Test fun bankSmsThenUpiNotificationAddsOnceWithTheRealName() = runBlocking {
        val t = 1_700_000_000_000L
        PaymentDetector.handle(app, "AX-AXISBK", "INR 450.00 debited A/c XX9876 UPI Ref 634512349876", t, notify = true)
        assertEquals("Bank payment", repo.transactions.first().single().note)
        assertNull(PaymentDetector.handleNotification(app, gpay, "₹450 paid to Zomato", null, t + 90_000))
        val only = repo.transactions.first().single()
        assertEquals("Zomato", only.note)
        assertEquals(Category.FOOD, only.category)
    }

    @Test fun pastSmsScanStillWaitsForReview() = runBlocking {
        PaymentDetector.handle(app, "AX-HDFCBK", "Sent Rs.120.00 From HDFC Bank A/C *1234 To RAPIDO On 01/12/26 Ref 9", 1L, notify = false)
        assertTrue(repo.transactions.first().isEmpty())
        assertEquals(1, repo.pending.first().size)
    }

    @Test fun changingTheCategoryIsRememberedForNextTime() = runBlocking {
        PaymentDetector.handleNotification(app, gpay, "₹80 paid to Ramu Tea Stall", null, 1_700_000_000_000)
        val tx = repo.transactions.first().single()
        assertEquals(Category.OTHER_EXPENSE, tx.category)
        repo.saveTransaction(tx.copy(category = Category.FOOD))   // "Change" → pick Food
        PaymentDetector.handleNotification(app, gpay, "₹90 paid to Ramu Tea Stall", null, 1_700_100_000_000)
        assertEquals(Category.FOOD, repo.transactions.first().first { it.amountMinor == 9000L }.category)
    }
}
