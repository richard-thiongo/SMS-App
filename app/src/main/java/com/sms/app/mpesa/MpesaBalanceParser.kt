package com.sms.app.mpesa

/**
 * Detects M-Pesa messages and locates monetary balance spans within the message body
 * so balances can be blurred by default and manually toggled by the user.
 */
object MpesaBalanceParser {

    private val mpesaAddressRegex = Regex(
        pattern = "(?:m[-\\s]?pesa|m[-\\s]?shwari|fuliza)",
        option = RegexOption.IGNORE_CASE
    )

    private val mpesaBodyRegex = Regex(
        pattern = "\\b(?:m[-\\s]?pesa|m[-\\s]?shwari|fuliza|pochi\\s+la\\s+biashara)\\b",
        option = RegexOption.IGNORE_CASE
    )

    private const val CURRENCY_GROUP =
        "(?:Ksh|KSh|KES|Tsh|TSh|TZS|Ush|USh|UGX|USD|GBP|EUR|\\$|£|€)"

    // Matches explicit balance/limit phrases followed by a currency + amount, e.g.:
    // "New M-PESA balance is Ksh45,670.50."
    // "Your M-PESA balance was KES 12,000.00"
    // "Fuliza M-PESA limit is Ksh5,000.00"
    private val balanceWithCurrencyRegex = Regex(
        pattern = "(?:balance(?:\\s+(?:is|was|of|after|now|remains))?|bal(?:\\s+(?:is|was|of))?|limit(?:\\s+(?:is|was|of))?|bal\\.?)\\s*[:\\-]?\\s*($CURRENCY_GROUP\\s*[\\d,]+(?:\\.\\d{1,2})?)",
        option = RegexOption.IGNORE_CASE
    )

    // Matches M-Pesa/account balance phrases even when currency code is omitted, e.g.:
    // "M-PESA balance is 4,500.00"
    private val mpesaBalanceNumericRegex = Regex(
        pattern = "(?:m[-\\s]?pesa|m[-\\s]?shwari|fuliza|pochi|ziidi|account|available|new|current)\\s+(?:a/c\\s+)?(?:balance|bal|limit)\\s*(?:is|was|of|:|-)?\\s*((?:$CURRENCY_GROUP\\s*)?[\\d,]+(?:\\.\\d{1,2})?)",
        option = RegexOption.IGNORE_CASE
    )

    fun isMpesaMessage(address: String, body: String): Boolean {
        return mpesaAddressRegex.containsMatchIn(address) || mpesaBodyRegex.containsMatchIn(body)
    }

    fun findBalanceRanges(address: String, body: String): List<IntRange> {
        if (!isMpesaMessage(address, body)) return emptyList()

        val rawRanges = mutableListOf<IntRange>()

        for (match in balanceWithCurrencyRegex.findAll(body)) {
            val group = match.groups[1] ?: continue
            val trimmed = trimRange(body, group.range)
            if (!trimmed.isEmpty()) rawRanges += trimmed
        }

        for (match in mpesaBalanceNumericRegex.findAll(body)) {
            val group = match.groups[1] ?: continue
            val trimmed = trimRange(body, group.range)
            if (!trimmed.isEmpty()) rawRanges += trimmed
        }

        if (rawRanges.isEmpty()) return emptyList()

        // Merge overlapping or duplicate ranges
        val sorted = rawRanges.sortedBy { it.first }
        val merged = mutableListOf<IntRange>()
        for (range in sorted) {
            val last = merged.lastOrNull()
            if (last == null || range.first > last.last + 1) {
                merged += range
            } else {
                merged[merged.lastIndex] = last.first..maxOf(last.last, range.last)
            }
        }
        return merged
    }

    /**
     * Produces a privacy-safe preview (for notifications) where M-Pesa balances are masked.
     */
    fun redactBalancesForNotification(address: String, body: String): String {
        val ranges = findBalanceRanges(address, body)
        if (ranges.isEmpty()) return body
        val builder = StringBuilder(body)
        for (range in ranges.asReversed()) {
            builder.replace(range.first, range.last + 1, "[Balance Hidden]")
        }
        return builder.toString()
    }

    private fun trimRange(text: String, range: IntRange): IntRange {
        var start = range.first
        var end = range.last
        while (start <= end && text[start].isWhitespace()) start++
        while (end >= start && (text[end].isWhitespace() || text[end] == '.')) end--
        return if (start <= end) start..end else IntRange.EMPTY
    }
}
