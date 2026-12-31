package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.hesab.data.TransactionEntity

/** Parse once per filter operation, not once per ledger row. */
internal class LedgerQuery(input: String) {
    private val text = input.trim().ledgerText()
    private val price = AMOUNT.matchEntire(text)
    private val sign = price?.groupValues?.get(1).orEmpty()
    private val digits = price?.groupValues?.get(2)?.replace(",", "")?.replace("٬", "")
    private val unit = price?.groupValues?.get(3).orEmpty()
    private val exact = unit.isNotEmpty() || sign.isNotEmpty() || digits?.contains('.') == true

    fun matches(row: TransactionEntity): Boolean {
        if (text.isEmpty()) return true
        if (digits != null) {
            val amount = if (row.isTransaction) row.amount else row.balance
            val hit = amount != null && matchesAmount(amount, row.isTransaction && !row.isIncome)
            // An explicit amount must not match a different price inside the SMS text.
            if (hit || exact) return hit
        }
        return row.categoryEnum.fa.containsText() || row.bankName?.containsText() == true ||
            row.note.containsText() || row.body.containsText()
    }

    private fun matchesAmount(rial: Long, debit: Boolean): Boolean {
        val negative = debit || rial < 0
        if ((sign == "-" && !negative) || (sign == "+" && negative)) return false
        val query = digits ?: return false
        val magnitude = rial.toString().removePrefix("-")
        if (unit == "ریال") return magnitude == query
        val whole = magnitude.dropLast(1).ifEmpty { "0" }
        if (!exact) return whole.contains(query)
        val tenth = magnitude.last()
        return query.substringBefore('.') == whole && query.substringAfter('.', "0") == tenth.toString()
    }

    private fun String.containsText(): Boolean = ledgerText().contains(text, ignoreCase = true)

    private companion object {
        val AMOUNT = Regex("""([+-]?)\s*((?:[0-9]{1,3}(?:[,٬][0-9]{3})+|[0-9]+)(?:\.[0-9])?)\s*(تومان|ریال)?""")
    }
}

private fun String.ledgerText(): String = buildString(length) {
    for (ch in this@ledgerText) {
        // Direction marks in a copied amount only affect how it is displayed.
        if (ch == '\u200E' || ch == '\u200F') continue
        append(
            when (ch) {
                in '۰'..'۹' -> '0' + (ch - '۰')
                in '٠'..'٩' -> '0' + (ch - '٠')
                'ي', 'ى' -> 'ی'
                'ك' -> 'ک'
                '٫' -> '.'
                '−' -> '-'
                else -> ch
            },
        )
    }
}
