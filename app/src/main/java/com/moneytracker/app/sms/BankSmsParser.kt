package com.moneytracker.app.sms

import com.moneytracker.app.data.Category
import com.moneytracker.app.data.PaymentMethod
import com.moneytracker.app.data.TransactionType
import java.math.BigDecimal
import java.security.MessageDigest

/** What we keep from a bank SMS. The message text itself is never stored. */
data class ParsedPayment(
    val type: TransactionType,
    val amountMinor: Long,
    val merchant: String,
    val account: String?,
    val method: PaymentMethod,
    val fingerprint: String,
    val category: Category,
)

/**
 * Understands transaction SMS from Indian banks (HDFC, SBI, ICICI, Axis, Kotak and similar formats).
 * Runs entirely on the phone; nothing here touches the network.
 */
object BankSmsParser {

    /**
     * Bank and card SMS come from registered alphanumeric sender IDs such as "AX-HDFCBK" or "VM-SBIUPI-S".
     * Messages from ordinary phone numbers are ignored, which also filters out most scam texts.
     */
    fun isBankSender(sender: String?): Boolean {
        val s = sender?.trim()?.uppercase() ?: return false
        if (s.any { it.isDigit() } && s.count { it.isDigit() } >= 6) return false
        return Regex("""^[A-Z]{2}-[A-Z0-9]{3,9}(-[A-Z])?$""").matches(s) || Regex("""^[A-Z]{6}$""").matches(s)
    }

    internal val amountRegex = Regex("""(?:rs\.?|inr|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)

    private val debitWords = Regex(
        """\b(debited|debit(ed)? by|spent|paid|sent|withdrawn|withdrawal|purchase|transferred|txn of|payment of|used for)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val creditWords = Regex(
        """\b(credited|received|deposited|refund(ed)?|reversed|cashback (of )?rs)\b""",
        RegexOption.IGNORE_CASE,
    )

    /** Things that look like money but are not a completed transaction. */
    private val notATransaction = Regex(
        """\b(otp|one time password|will be debited|to be debited|is due|due on|due date|min(imum)? amt|minimum amount|""" +
            """request(ed)?|collect request|requesting|failed|declined|unsuccessful|offer|win|eligible|pre-?approved|""" +
            """loan of|limit (of|is)|set up|has been set|successfully (created|registered|activated)|reminder|statement|bill (is )?generated)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(sender: String?, body: String): ParsedPayment? {
        if (!isBankSender(sender)) return null
        val text = body.replace(Regex("""\s+"""), " ").trim()
        if (notATransaction.containsMatchIn(text)) return null

        val debit = debitWords.find(text)
        val credit = creditWords.find(text)
        // Both can appear ("debited ... ZOMATO credited"); the earliest keyword describes your account.
        val type = when {
            debit != null && (credit == null || debit.range.first <= credit.range.first) -> TransactionType.EXPENSE
            credit != null -> TransactionType.INCOME
            else -> return null
        }

        // Skip amounts that are labelled as a balance or limit ("Avl Bal Rs 5,000").
        val labelledBalance = Regex("""(bal|balance|limit|avl|available)\W*(is|of)?\W*$""", RegexOption.IGNORE_CASE)
        val amount = amountRegex.findAll(text).firstOrNull { m ->
            !labelledBalance.containsMatchIn(text.substring(maxOf(0, m.range.first - 20), m.range.first))
        } ?: return null
        val minor = runCatching {
            BigDecimal(amount.groupValues[1].replace(",", "")).movePointRight(2).toLong()
        }.getOrNull()?.takeIf { it in 1..99_999_999_999L } ?: return null

        val lower = text.lowercase()
        val method = when {
            "upi" in lower || "vpa" in lower -> PaymentMethod.UPI
            "card" in lower -> PaymentMethod.CARD
            "atm" in lower || "withdrawn" in lower -> PaymentMethod.CASH
            else -> PaymentMethod.BANK
        }

        val merchant = merchantOf(text, type) ?: if (type == TransactionType.EXPENSE) "Bank payment" else "Money received"
        return ParsedPayment(
            type = type,
            amountMinor = minor,
            merchant = merchant,
            account = accountOf(text),
            method = method,
            fingerprint = fingerprint(text),
            // Income words like "salary" or "refund" usually sit in the message, not the payer's name.
            category = guessCategory(if (type == TransactionType.INCOME) "$merchant $text" else merchant, type),
        )
    }

    private fun accountOf(text: String): String? =
        Regex("""(?:a/?c|acct|account|card)\s*(?:no\.?)?\s*(?:ending\s*(?:with)?\s*)?[*xX.]*\s*(\d{3,6})""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)?.takeLast(4)

    private val stopWords = Regex(
        """\s+(on|via|ref|refno|upi|avl|bal|not you|if not|call|dated|date|from|for|txn|using|-\s*\w+ bank).*$""",
        RegexOption.IGNORE_CASE,
    )

    private fun merchantOf(text: String, type: TransactionType): String? {
        val patterns = buildList {
            add(Regex("""vpa\s+([a-z0-9._-]+)@[a-z]+""", RegexOption.IGNORE_CASE))
            add(Regex("""UPI/(?:P2[AM]/)?\d+/([A-Za-z0-9 .&'_-]{2,40}?)(?:/|\s|$)"""))
            add(Regex(""";\s*([A-Za-z0-9 .&'_-]{2,40}?)\s+credited""", RegexOption.IGNORE_CASE))
            add(Regex("""\b(?:trf|transfer(?:red)?) to\s+([A-Za-z0-9 .&'_-]{2,40})""", RegexOption.IGNORE_CASE))
            if (type == TransactionType.EXPENSE) {
                add(Regex("""\bat\s+([A-Za-z0-9 .&'*_-]{2,40})""", RegexOption.IGNORE_CASE))
                add(Regex("""\bto\s+([A-Za-z0-9._-]+)@[a-z]+""", RegexOption.IGNORE_CASE))
                add(Regex("""\bto\s+([A-Za-z][A-Za-z0-9 .&'_-]{1,40})""", RegexOption.IGNORE_CASE))
                add(Regex("""\btowards\s+([A-Za-z0-9 .&'_-]{2,40})""", RegexOption.IGNORE_CASE))
            } else {
                add(Regex("""\bfrom\s+([A-Za-z0-9._-]+)@[a-z]+""", RegexOption.IGNORE_CASE))
                add(Regex("""\bby\s+(?:NEFT|IMPS|RTGS|UPI)?[-/ ]*([A-Za-z][A-Za-z0-9 .&'_-]{1,40})""", RegexOption.IGNORE_CASE))
                add(Regex("""\bfrom\s+([A-Za-z][A-Za-z0-9 .&'_-]{1,40})""", RegexOption.IGNORE_CASE))
            }
        }
        for (p in patterns) {
            val raw = p.find(text)?.groupValues?.get(1) ?: continue
            val cleaned = raw.replace(stopWords, "").trim(' ', '.', '-', '*', '_', ',', ';')
            if (cleaned.length < 2) continue
            val lower = cleaned.lowercase()
            if (lower.startsWith("your") || lower.startsWith("a/c") || lower.startsWith("ac ") || lower.startsWith("hdfc bank") ||
                lower.startsWith("account") || lower.matches(Regex("""[x*\d ]+"""))
            ) continue
            return pretty(cleaned)
        }
        return null
    }

    internal fun pretty(s: String): String =
        s.replace('_', ' ').replace(Regex("""\s+"""), " ").split(' ')
            // Keep short vowel-less acronyms (KFC, PVR); title-case everything else.
            .joinToString(" ") { w ->
                if (w.length <= 3 && w.all { it.isUpperCase() } && w.none { it in "AEIOU" }) w
                else w.lowercase().replaceFirstChar { it.uppercase() }
            }
            .take(40)

    fun fingerprint(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.trim().toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    // -----------------------------------------------------------------------------------------
    // Category guesses for common Indian merchants
    // -----------------------------------------------------------------------------------------

    private val keywordCategories: List<Pair<Regex, Category>> = listOf(
        "zomato|swiggy|eatsure|domino|pizza|kfc|mcdonald|burger|starbucks|cafe|restaurant|haldiram|biryani|chaayos" to Category.FOOD,
        "blinkit|zepto|bigbasket|instamart|dmart|jiomart|grofers|more retail|reliance fresh|spencer|nature'?s basket|milk|dairy" to Category.GROCERIES,
        "uber|ola|rapido|irctc|metro|redbus|namma yatri|fastag|parking|railway" to Category.TRANSPORT,
        "petrol|fuel|hpcl|bpcl|iocl|indian oil|bharat petroleum|hp pay|shell|nayara" to Category.FUEL,
        "amazon|flipkart|myntra|ajio|meesho|nykaa|tata cliq|croma|reliance digital|decathlon|ikea|lenskart" to Category.SHOPPING,
        "jio|airtel|vodafone|\\bvi\\b|bsnl|act fibernet|hathway|tata play|dth|recharge" to Category.RECHARGE,
        "electricity|bescom|tneb|tangedco|msedcl|bses|adani elec|water|gas|indane|bharat gas|hp gas|broadband|bill" to Category.BILLS,
        "netflix|spotify|hotstar|disney|prime video|youtube|sonyliv|zee5|apple\\.com|google play|jiocinema" to Category.SUBSCRIPTIONS,
        "apollo|pharm|medplus|1mg|netmeds|hospital|clinic|diagnostic|practo|pharmeasy|health" to Category.HEALTH,
        "bookmyshow|pvr|inox|cinepolis|district|paytm insider|steam|playstation" to Category.ENTERTAINMENT,
        "makemytrip|goibibo|cleartrip|indigo|air india|vistara|akasa|spicejet|oyo|airbnb|booking\\.com|yatra|ixigo" to Category.TRAVEL,
        "zerodha|groww|upstox|kuvera|coin|mutual fund|\\bsip\\b|nps|ppf" to Category.INVESTMENT,
        "school|college|university|udemy|coursera|byju|unacademy|fees" to Category.EDUCATION,
        "salon|spa|urban company|barber|grooming" to Category.PERSONAL,
        "\\brent\\b|nobroker|society maint|maintenance" to Category.RENT,
    ).map { (k, c) -> Regex(k, RegexOption.IGNORE_CASE) to c }

    fun guessCategory(merchant: String, type: TransactionType): Category {
        if (type == TransactionType.INCOME) {
            val m = merchant.lowercase()
            return when {
                "salary" in m || Regex("\\bsal\\b").containsMatchIn(m) || "payroll" in m -> Category.SALARY
                "refund" in m || "reversal" in m -> Category.REFUND
                "interest" in m || "dividend" in m -> Category.INTEREST
                else -> Category.OTHER_INCOME
            }
        }
        return keywordCategories.firstOrNull { it.first.containsMatchIn(merchant) }?.second ?: Category.OTHER_EXPENSE
    }

    /** Key used to remember the category you pick for a merchant. */
    fun merchantKey(merchant: String): String = merchant.lowercase().replace(Regex("""[^a-z0-9]"""), "").take(24)
}
