package com.moneytracker.app.sms

import com.moneytracker.app.data.BillingCycle
import com.moneytracker.app.data.Category
import com.moneytracker.app.data.PaymentMethod
import com.moneytracker.app.data.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpiParsersTest {
    private val gpay = "com.google.android.apps.nbu.paisa.user"
    private val phonepe = "com.phonepe.app"
    private val paytm = "net.one97.paytm"
    private fun n(pkg: String, title: String?, text: String?) = UpiNotificationParser.parse(pkg, title, text, 1_700_000_000_000)

    @Test fun gpayPaid() {
        val r = n(gpay, "₹450 paid to Zomato", "Paid via HDFC Bank ••1234")!!
        assertEquals(TransactionType.EXPENSE, r.type)
        assertEquals(45000L, r.amountMinor)
        assertEquals("Zomato", r.merchant)
        assertEquals(PaymentMethod.UPI, r.method)
        assertEquals(Category.FOOD, r.category)
    }

    @Test fun gpayPaymentSuccessful() {
        val r = n(gpay, "Payment to Blinkit successful", "₹1,250.00")!!
        assertEquals(125000L, r.amountMinor)
        assertEquals("Blinkit", r.merchant)
        assertEquals(Category.GROCERIES, r.category)
    }

    @Test fun phonepeAndPaytm() {
        assertEquals("Swiggy", n(phonepe, "Paid ₹299 to Swiggy", "Debited from SBI XX4321")!!.merchant)
        val r = n(paytm, "You sent Rs.120 to Rapido", null)!!
        assertEquals(12000L, r.amountMinor)
        assertEquals(Category.TRANSPORT, r.category)
    }

    @Test fun upiLiteAndReceived() {
        assertEquals(2000L, n(gpay, "₹20 paid to Ramesh Tea Stall", "UPI Lite")!!.amountMinor)
        val r = n(gpay, "Rahul Kumar paid you ₹500", "Money received in your HDFC account")!!
        assertEquals(TransactionType.INCOME, r.type)
        assertEquals("Rahul Kumar", r.merchant)
        val r2 = n(phonepe, "Received ₹1,000 from Priya", null)!!
        assertEquals(100000L, r2.amountMinor)
    }

    @Test fun ignoresNonPayments() {
        assertNull(n(gpay, "Rahul requested ₹500", "Tap to pay"))
        assertNull(n(gpay, "You won ₹25 cashback", "Scratch card"))
        assertNull(n(phonepe, "Payment of ₹450 to Zomato failed", null))
        assertNull(n(paytm, "Electricity bill of ₹1,200 is due", "Pay now"))
        assertNull(n(gpay, "Payment pending", "₹450 to Zomato is pending"))
        // Not a UPI app: never read
        assertNull(n("com.whatsapp", "Paid ₹450 to Zomato", null))
    }

    @Test fun repostedNotificationSameFingerprint() {
        val a = UpiNotificationParser.parse(gpay, "₹450 paid to Zomato", null, 1_700_000_000_000)!!
        val b = UpiNotificationParser.parse(gpay, "₹450 paid to Zomato", null, 1_700_000_030_000)!!
        val c = UpiNotificationParser.parse(gpay, "₹450 paid to Zomato", null, 1_700_000_300_000)!!
        assertEquals(a.fingerprint, b.fingerprint)
        assertNotEquals(a.fingerprint, c.fingerprint)
    }

    @Test fun autopaySetup() {
        val m = MandateParser.parse("Your UPI AutoPay mandate for Rs.649.00 to NETFLIX has been successfully created. Frequency: Monthly. -HDFC Bank")!!
        assertEquals("Netflix", m.name)
        assertEquals(64900L, m.amountMinor)
        assertEquals(BillingCycle.MONTHLY, m.cycle)
        val y = MandateParser.parse("AutoPay set up for Amazon Prime of ₹1,499 every year")!!
        assertEquals(BillingCycle.YEARLY, y.cycle)
        assertEquals("Amazon Prime", y.name)
    }

    @Test fun autopayNonSetupIgnored() {
        assertNull(MandateParser.parse("Rs.649 debited for UPI AutoPay mandate to NETFLIX"))
        assertNull(MandateParser.parse("Your AutoPay mandate to NETFLIX has been revoked"))
        assertNull(MandateParser.parse("Rs.649 will be debited on 05-12-26 for AutoPay to NETFLIX"))
    }

    @Test fun autopayDebitIsAnExpense() {
        val r = BankSmsParser.parse("AX-HDFCBK", "Rs.649.00 debited from A/c XX1234 for UPI AutoPay mandate to NETFLIX. UPI Ref 1234")!!
        assertEquals(TransactionType.EXPENSE, r.type)
        assertEquals(64900L, r.amountMinor)
    }
}
