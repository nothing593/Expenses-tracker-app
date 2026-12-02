package com.moneytracker.app.sms

import com.moneytracker.app.data.BillingCycle
import com.moneytracker.app.data.PaymentMethod
import com.moneytracker.app.data.TransactionType
import java.math.BigDecimal

/** UPI apps whose payment notifications we read. Notifications from every other app are ignored unread. */
object UpiApps {
    val packages = mapOf(
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "com.phonepe.app" to "PhonePe",
        "net.one97.paytm" to "Paytm",
        "in.org.npci.upiapp" to "BHIM",
        "com.dreamplug.androidapp" to "CRED",
        "in.amazon.mShop.android.shopping" to "Amazon Pay",
        "com.mobikwik_new" to "MobiKwik",
        "com.freecharge.android" to "Freecharge",
        "com.naviapp" to "Navi",
    )
}

private fun amountOf(text: String): Long? {
    val m = BankSmsParser.amountRegex.find(text) ?: return null
    return runCatching { BigDecimal(m.groupValues[1].replace(",", "")).movePointRight(2).toLong() }
        .getOrNull()?.takeIf { it in 1..99_999_999_999L }
}

private const val NAME = """([A-Za-z0-9][A-Za-z0-9 .&'@_-]{0,40}?)"""
private const val AMT = """(?:₹|rs\.?|inr)\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?"""

private fun cleanName(raw: String): String? {
    val n = raw.substringBefore('@').replace(Regex("""\s+(on|via|using|from your|with|for|successfully)\b.*$""", RegexOption.IGNORE_CASE), "")
        .trim(' ', '.', ',', '!', '-')
    return n.takeIf { it.length >= 2 }?.let { BankSmsParser.pretty(it) }
}

/** Reads "Paid ₹450 to Zomato"-style notifications from UPI apps. */
object UpiNotificationParser {

    private val skip = Regex(
        """\b(request(ed|s)?|collect|remind(er)?|cashback|scratch|reward|offer|failed|pending|declined|unsuccessful|""" +
            """due|pay now|bill (is )?ready|will be|autopay|mandate|set up|refer|invite|kyc|otp|limit)\b""",
        RegexOption.IGNORE_CASE,
    )

    private val expensePatterns = listOf(
        Regex("""(?:you\s+)?(?:paid|sent)\s+$AMT\s+to\s+$NAME(?:\s|$|[.!,])""", RegexOption.IGNORE_CASE),
        Regex("""$AMT\s+(?:paid|sent)\s+to\s+$NAME(?:\s|$|[.!,])""", RegexOption.IGNORE_CASE),
        Regex("""payment of\s+$AMT\s+to\s+$NAME(?:\s|$|[.!,])""", RegexOption.IGNORE_CASE),
        Regex("""(?:paid|sent)\s+to\s+$NAME\s*[:\-–]?\s*$AMT""", RegexOption.IGNORE_CASE),
        // "Payment to Zomato successful · ₹450" (amount elsewhere in the notification)
        Regex("""payment\s+to\s+$NAME\s+(?:was\s+|is\s+)?success""", RegexOption.IGNORE_CASE),
    )
    private val incomePatterns = listOf(
        Regex("""(?:received|got)\s+$AMT\s+from\s+$NAME(?:\s|$|[.!,])""", RegexOption.IGNORE_CASE),
        Regex("""$AMT\s+received\s+from\s+$NAME(?:\s|$|[.!,])""", RegexOption.IGNORE_CASE),
        Regex("""$NAME\s+(?:paid|sent)\s+you\s+$AMT""", RegexOption.IGNORE_CASE),
    )

    fun parse(packageName: String, title: String?, text: String?, postTime: Long): ParsedPayment? {
        if (packageName !in UpiApps.packages) return null
        val joined = listOfNotNull(title, text).joinToString(" · ").replace(Regex("""\s+"""), " ").trim()
        if (joined.isEmpty() || skip.containsMatchIn(joined)) return null

        fun build(type: TransactionType, match: MatchResult): ParsedPayment? {
            val amount = amountOf(match.value) ?: amountOf(joined) ?: return null
            val name = cleanName(match.groupValues[1]) ?: if (type == TransactionType.EXPENSE) "UPI payment" else "UPI received"
            return ParsedPayment(
                type = type,
                amountMinor = amount,
                merchant = name,
                account = null,
                method = PaymentMethod.UPI,
                // The same notification can be re-posted; bucket by minute so updates don't count twice.
                fingerprint = BankSmsParser.fingerprint("$packageName|$joined|${postTime / 60_000}"),
                category = BankSmsParser.guessCategory(if (type == TransactionType.INCOME) "$name $joined" else name, type),
            )
        }
        expensePatterns.firstNotNullOfOrNull { it.find(joined) }?.let { return build(TransactionType.EXPENSE, it) }
        incomePatterns.firstNotNullOfOrNull { it.find(joined) }?.let { return build(TransactionType.INCOME, it) }
        return null
    }
}

/** A UPI AutoPay / e-mandate that was just set up, e.g. Netflix ₹649 every month. */
data class ParsedMandate(val name: String, val amountMinor: Long, val cycle: BillingCycle, val fingerprint: String)

object MandateParser {
    private val isMandate = Regex("""\b(auto\s?pay|e-?mandate|mandate|standing instruction|recurring payment)\b""", RegexOption.IGNORE_CASE)
    private val isSetup = Regex(
        """\b(set ?up|created|registered|activated|enabled|approved|successfully (set|created|registered))\b""",
        RegexOption.IGNORE_CASE,
    )
    private val notSetup = Regex("""\b(debited|paid|failed|declined|revoked|cancel(l)?ed|paused|will be debited|request)\b""", RegexOption.IGNORE_CASE)

    private val namePatterns = listOf(
        Regex("""\b(?:to|for|towards|with|in favou?r of)\s+([A-Za-z][A-Za-z0-9 .&'_-]{1,40}?)(?:\s+(?:has|have|is|was|of|for|on|from|via|using|successfully|max|upto|up to|frequency|every|monthly|weekly|yearly)\b|[.,(]|$)""", RegexOption.IGNORE_CASE),
    )

    fun parse(text: String): ParsedMandate? {
        val t = text.replace(Regex("""\s+"""), " ").trim()
        if (!isMandate.containsMatchIn(t) || !isSetup.containsMatchIn(t) || notSetup.containsMatchIn(t)) return null
        val amount = amountOf(t) ?: return null
        val lower = t.lowercase()
        val cycle = when {
            "weekly" in lower || "every week" in lower -> BillingCycle.WEEKLY
            "quarter" in lower -> BillingCycle.QUARTERLY
            "yearly" in lower || "annual" in lower || "every year" in lower -> BillingCycle.YEARLY
            else -> BillingCycle.MONTHLY
        }
        val name = namePatterns.firstNotNullOfOrNull { p ->
            p.findAll(t).map { it.groupValues[1] }
                .map { it.trim() }
                .firstOrNull { n -> n.isNotEmpty() && !Regex("""^(rs|inr|upi|a/?c|your|the|auto ?pay|mandate|e-?mandate|amount)\b""", RegexOption.IGNORE_CASE).containsMatchIn(n) }
        }?.let(::cleanName) ?: return null
        return ParsedMandate(name, amount, cycle, BankSmsParser.fingerprint("mandate|$t"))
    }
}
