package com.moneytracker.app.sms

import com.moneytracker.app.data.Category
import com.moneytracker.app.data.PaymentMethod
import com.moneytracker.app.data.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BankSmsParserTest {
    private fun p(sender: String, body: String) = BankSmsParser.parse(sender, body)

    @Test fun hdfcUpiSent() {
        val r = p("AX-HDFCBK", "Sent Rs.450.00\nFrom HDFC Bank A/C *1234\nTo ZOMATO\nOn 02/12/26\nRef 634512345678\nNot You?\nCall 18002586161/SMS BLOCK UPI to 7308080808")!!
        assertEquals(TransactionType.EXPENSE, r.type)
        assertEquals(45000L, r.amountMinor)
        assertEquals("Zomato", r.merchant)
        assertEquals("1234", r.account)
        assertEquals(PaymentMethod.UPI, r.method)
        assertEquals(Category.FOOD, r.category)
    }

    @Test fun hdfcCardSpent() {
        val r = p("VM-HDFCBK", "Spent Rs.2,499 On HDFC Bank Card 5678 At AMAZON PAY INDIA On 2026-12-02:13:45:10. Not You? To Block+Reissue Call 18002323232")!!
        assertEquals(249900L, r.amountMinor)
        assertEquals("Amazon Pay India", r.merchant)
        assertEquals(PaymentMethod.CARD, r.method)
        assertEquals(Category.SHOPPING, r.category)
        assertEquals("5678", r.account)
    }

    @Test fun sbiUpiDebit() {
        val r = p("JD-SBIUPI-S", "Dear UPI user A/C X4321 debited by 120.0 on date 02Dec26 trf to SWIGGY Refno 634500001111. If not u? call 1800111109. -SBI")
        // SBI omits "Rs" before the amount in this format; without a currency marker we skip rather than guess.
        assertNull(r)
        val r2 = p("JD-SBIUPI-S", "Dear UPI user A/C X4321 debited by Rs.120.0 on date 02Dec26 trf to SWIGGY Refno 634500001111. -SBI")!!
        assertEquals(12000L, r2.amountMinor)
        assertEquals("Swiggy", r2.merchant)
        assertEquals(Category.FOOD, r2.category)
    }

    @Test fun iciciDebitWithMerchantCredited() {
        val r = p("AD-ICICIT", "ICICI Bank Acct XX123 debited for Rs 649.00 on 02-Dec-26; NETFLIX credited. UPI:634599998888. Call 18002662 for dispute. SMS BLOCK 123 to 9215676766.")!!
        assertEquals(TransactionType.EXPENSE, r.type)
        assertEquals(64900L, r.amountMinor)
        assertEquals("Netflix", r.merchant)
        assertEquals(Category.SUBSCRIPTIONS, r.category)
    }

    @Test fun axisP2m() {
        val r = p("AX-AXISBK", "INR 1,250.00 debited\nA/c no. XX9876\n02-12-26, 13:45:10\nUPI/P2M/634512349876/BLINKIT\nNot you? SMS BLOCKUPI Cust ID to 919951860002\nAxis Bank")!!
        assertEquals(125000L, r.amountMinor)
        assertEquals("Blinkit", r.merchant)
        assertEquals(Category.GROCERIES, r.category)
        assertEquals("9876", r.account)
    }

    @Test fun kotakSentToVpa() {
        val r = p("BZ-KOTAKB", "Sent Rs.300.00 from Kotak Bank AC X5555 to rapido.bike@ybl on 02-12-26.UPI Ref 634511112222. Not you, https://kotak.com/KBANKT/Fraud")!!
        assertEquals("Rapido.bike", r.merchant)
        assertEquals(Category.TRANSPORT, r.category)
    }

    @Test fun salaryCredit() {
        val r = p("AX-HDFCBK", "Update! INR 85,000.00 deposited in HDFC Bank A/c XX1234 on 01-DEC-26 for NEFT Cr-ACME000123-ACME TECHNOLOGIES PVT LTD-SALARY DEC 2026.Avl bal INR 1,12,345.67. Cheque deposits in A/C are subject to clearing")!!
        assertEquals(TransactionType.INCOME, r.type)
        assertEquals(8500000L, r.amountMinor)
        assertEquals(Category.SALARY, r.category)
    }

    @Test fun upiReceived() {
        val r = p("BZ-KOTAKB", "Received Rs.500.00 in your Kotak Bank AC X5555 from rahul.k@okaxis on 02-12-26.UPI Ref:634500002222.")!!
        assertEquals(TransactionType.INCOME, r.type)
        assertEquals("Rahul.k", r.merchant)
        assertEquals(Category.OTHER_INCOME, r.category)
    }

    @Test fun ignoresBalanceAsAmount() {
        val r = p("AX-AXISBK", "Avl Bal Rs 5,000.00. INR 200.00 debited A/c XX9876 UPI/P2M/634512349876/UBER INDIA")!!
        assertEquals(20000L, r.amountMinor)
        assertEquals(Category.TRANSPORT, r.category)
    }

    @Test fun ignoresNonTransactions() {
        assertNull(p("AX-HDFCBK", "OTP is 123456 for txn of Rs.450.00 at ZOMATO on HDFC Bank card 5678. Valid for 10 mins."))
        assertNull(p("AX-HDFCBK", "Your HDFC Bank Credit Card bill of Rs.12,345 is due on 15-12-26. Minimum amount due Rs.620."))
        assertNull(p("AX-ICICIT", "Rs 999.00 will be debited from your account on 05-12-26 towards JIO autopay."))
        assertNull(p("AX-PAYTMB", "Payment of Rs.450 to ZOMATO failed. Money if debited will be refunded in 3 days."))
        assertNull(p("AX-HDFCBK", "Congrats! You are pre-approved for a loan of Rs.5,00,000. Apply now."))
        assertNull(p("AX-SBIUPI", "rahul@okaxis has requested Rs.500 from you on UPI. Approve in app."))
    }

    @Test fun ignoresPersonalNumbers() {
        assertNull(p("+919876543210", "Sent Rs.450.00 From HDFC Bank A/C *1234 To ZOMATO On 02/12/26"))
        assertNull(p("9876543210", "INR 500 credited to your account"))
        assertNotNull(p("AX-HDFCBK", "Sent Rs.450.00 From HDFC Bank A/C *1234 To ZOMATO On 02/12/26"))
    }

    @Test fun sameMessageSameFingerprint() {
        val a = p("AX-HDFCBK", "Sent Rs.450.00 From HDFC Bank A/C *1234 To ZOMATO On 02/12/26 Ref 1")!!
        val b = p("VM-HDFCBK", "Sent Rs.450.00 From HDFC Bank A/C *1234 To ZOMATO On 02/12/26 Ref 1")!!
        assertEquals(a.fingerprint, b.fingerprint)
    }
}
