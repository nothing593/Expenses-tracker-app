package com.moneytracker.app.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

data class CurrencyOption(val code: String, val name: String, val locale: Locale)

object Money {
    val currencies = listOf(
        CurrencyOption("INR", "Indian Rupee", Locale("en", "IN")),
        CurrencyOption("USD", "US Dollar", Locale.US),
        CurrencyOption("EUR", "Euro", Locale("en", "IE")),
        CurrencyOption("GBP", "British Pound", Locale.UK),
        CurrencyOption("AED", "UAE Dirham", Locale("en", "AE")),
        CurrencyOption("SGD", "Singapore Dollar", Locale("en", "SG")),
        CurrencyOption("CAD", "Canadian Dollar", Locale.CANADA),
        CurrencyOption("AUD", "Australian Dollar", Locale("en", "AU")),
        CurrencyOption("JPY", "Japanese Yen", Locale.JAPAN),
    )

    private fun option(code: String) = currencies.firstOrNull { it.code == code } ?: currencies.first()

    private val symbols = HashMap<String, String>()

    fun symbol(code: String): String = synchronized(symbols) {
        symbols.getOrPut(code) {
            val opt = option(code)
            Currency.getInstance(opt.code).getSymbol(opt.locale)
        }
    }

    private fun fractionDigits(code: String): Int =
        Currency.getInstance(option(code).code).defaultFractionDigits.coerceIn(0, 2)

    /** Groups digits as 12,34,567 for INR and 1,234,567 for everything else. */
    private fun group(digits: String, indian: Boolean): String {
        if (digits.length <= 3) return digits
        val last3 = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val size = if (indian) 2 else 3
        val parts = rest.reversed().chunked(size).map { it.reversed() }.reversed()
        return parts.joinToString(",") + "," + last3
    }

    /** Formats minor units (paise/cents). Shows decimals only when the amount has them. */
    fun format(minor: Long, code: String, signed: Boolean = false): String {
        val value = BigDecimal.valueOf(abs(minor), 2)
            .setScale(fractionDigits(code), RoundingMode.HALF_UP)
        val whole = value.toBigInteger().toString()
        val fraction = value.remainder(BigDecimal.ONE).movePointRight(value.scale()).toBigInteger().toString()
            .padStart(value.scale(), '0')
        val text = buildString {
            append(symbol(code))
            append(group(whole, code == "INR"))
            if (value.scale() > 0 && fraction.any { it != '0' }) append('.').append(fraction)
        }
        return when {
            minor < 0 -> "−$text"
            signed && minor > 0 -> "+$text"
            else -> text
        }
    }

    /** Rounds to whole units, for estimates where paise/cents are just noise. */
    fun formatWhole(minor: Long, code: String): String =
        format(BigDecimal.valueOf(minor, 2).setScale(0, RoundingMode.HALF_UP).movePointRight(2).toLong(), code)

    /** Short form for chart labels: ₹1.2L, ₹3.4Cr, $12K, $1.5M. */
    fun compact(minor: Long, code: String): String {
        val value = abs(minor) / 100.0
        val sym = symbol(code)
        val sign = if (minor < 0) "−" else ""
        val text = if (code == "INR") {
            when {
                value >= 1_00_00_000 -> trim(value / 1_00_00_000) + "Cr"
                value >= 1_00_000 -> trim(value / 1_00_000) + "L"
                value >= 1_000 -> trim(value / 1_000) + "K"
                else -> trim(value)
            }
        } else {
            when {
                value >= 1_000_000 -> trim(value / 1_000_000) + "M"
                value >= 1_000 -> trim(value / 1_000) + "K"
                else -> trim(value)
            }
        }
        return "$sign$sym$text"
    }

    private fun trim(v: Double): String {
        val bd = BigDecimal(v).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }

    /**
     * Parses user input like "1,250.50" into minor units.
     * Returns null for empty, invalid, non-positive, or absurdly large input.
     */
    fun parse(input: String): Long? {
        val clean = input.replace(",", "").replace(" ", "").trim()
        if (clean.isEmpty()) return null
        if (!Regex("""^\d*\.?\d{0,2}$""").matches(clean) || clean == ".") return null
        val minor = try {
            BigDecimal(clean).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (e: ArithmeticException) {
            return null
        } catch (e: NumberFormatException) {
            return null
        }
        return minor.takeIf { it in 1..99_999_999_999L }
    }

    /** Minor units to a plain editable string, e.g. 125050 -> "1250.5". */
    fun toInput(minor: Long): String =
        BigDecimal.valueOf(minor, 2).stripTrailingZeros().toPlainString()
}
