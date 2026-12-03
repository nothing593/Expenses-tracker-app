package com.moneytracker.app.util

import com.moneytracker.app.data.Category
import com.moneytracker.app.data.PaymentMethod
import com.moneytracker.app.data.TransactionEntity
import com.moneytracker.app.data.TransactionType
import java.math.BigDecimal
import java.time.LocalDate

/** CSV backup format: Date,Type,Amount,Category,Payment Method,Note */
object Csv {
    private const val HEADER = "Date,Type,Amount,Category,Payment Method,Note"

    fun export(transactions: List<TransactionEntity>): String = buildString {
        append(HEADER).append("\r\n")
        transactions.sortedBy { it.date }.forEach { t ->
            append(t.date.toString()).append(',')
            append(if (t.type == TransactionType.EXPENSE) "Expense" else "Income").append(',')
            append(BigDecimal.valueOf(t.amountMinor, 2).toPlainString()).append(',')
            append(escape(t.category.label)).append(',')
            append(t.paymentMethod.label).append(',')
            append(escape(t.note)).append("\r\n")
        }
    }

    data class ImportResult(val transactions: List<TransactionEntity>, val skipped: Int)

    fun import(text: String): ImportResult {
        val rows = parse(text.removePrefix("﻿"))
        if (rows.isEmpty()) return ImportResult(emptyList(), 0)
        val header = rows.first().map { it.trim().lowercase() }
        fun col(vararg names: String) = names.firstNotNullOfOrNull { n -> header.indexOf(n).takeIf { it >= 0 } }
        val dateCol = col("date") ?: return ImportResult(emptyList(), rows.size - 1)
        val amountCol = col("amount") ?: return ImportResult(emptyList(), rows.size - 1)
        val typeCol = col("type")
        val catCol = col("category")
        val payCol = col("payment method", "payment")
        val noteCol = col("note", "description", "notes")

        var skipped = 0
        val result = rows.drop(1).filter { r -> r.any { it.isNotBlank() } }.mapNotNull { r ->
            fun get(i: Int?) = i?.let { r.getOrNull(it) }?.trim().orEmpty()
            val date = parseDate(get(dateCol))
            val rawAmount = get(amountCol).replace(",", "").replace("₹", "").replace("$", "").replace("Rs.", "").trim()
            val amount = runCatching { BigDecimal(rawAmount) }.getOrNull()
            if (date == null || amount == null || amount.signum() == 0) {
                skipped++; return@mapNotNull null
            }
            val typeText = get(typeCol).lowercase()
            // Without a type column, amounts count as expenses unless marked "+" (money in).
            val type = if (typeText.startsWith("inc") || typeText == "credit" || typeText == "refund" ||
                (typeCol == null && amount.signum() > 0 && rawAmount.startsWith("+"))
            ) {
                TransactionType.INCOME
            } else {
                TransactionType.EXPENSE
            }
            val catText = get(catCol)
            val category = Category.entries.firstOrNull {
                it.type == type && (it.label.equals(catText, true) || it.name.equals(catText, true))
            } ?: if (type == TransactionType.EXPENSE) Category.OTHER_EXPENSE else Category.OTHER_INCOME
            val payText = get(payCol)
            val payment = PaymentMethod.entries.firstOrNull {
                it.label.equals(payText, true) || it.name.equals(payText, true)
            } ?: PaymentMethod.OTHER
            TransactionEntity(
                type = type,
                amountMinor = amount.abs().movePointRight(2).toLong(),
                category = category,
                note = get(noteCol),
                date = date,
                paymentMethod = payment,
            )
        }
        return ImportResult(result, skipped)
    }

    private val dateFormats = listOf(
        "yyyy-MM-dd", "dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy", "d-M-yyyy", "MM/dd/yyyy",
        "MMM dd, yyyy", "MMM d, yyyy", "dd MMM yyyy", "d MMM yyyy", "dd-MMM-yyyy", "yyyy/MM/dd",
    ).map { java.time.format.DateTimeFormatter.ofPattern(it, java.util.Locale.ENGLISH) }

    /** Accepts ISO dates and the common formats other apps export (with or without a time part). */
    internal fun parseDate(raw: String): LocalDate? {
        val s = raw.trim().substringBefore('T').let { if (Regex("""\d{1,2}:\d{2}""").containsMatchIn(it)) it.substringBeforeLast(' ') else it }.trim()
        if (s.isEmpty()) return null
        return dateFormats.firstNotNullOfOrNull { f -> runCatching { LocalDate.parse(s, f) }.getOrNull() }
    }

    private fun escape(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    /** RFC 4180 parser supporting quoted fields with commas, quotes and newlines. */
    internal fun parse(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { field.append('"'); i++ } else inQuotes = false
                } else field.append(c)
            } else when (c) {
                '"' -> inQuotes = true
                ',' -> { row.add(field.toString()); field.clear() }
                '\r' -> {}
                '\n' -> { row.add(field.toString()); field.clear(); rows.add(row); row = mutableListOf() }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) { row.add(field.toString()); rows.add(row) }
        return rows
    }
}
