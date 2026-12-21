package com.sms.app.model

/**
 * Extracts 4–8 digit one-time passwords / verification codes from incoming SMS messages.
 */
object OtpCodeExtractor {

    private val otpKeywordRegex = Regex(
        pattern = "\\b(?:otp|verification|verify|passcode|security\\s+code|login\\s+code|auth(?:entication)?\\s+code|one[-\\s]?time(?:\\s+password|\\s+passcode|\\s+pin|\\s+code)?|confirmation\\s+code|2fa|two[-\\s]?factor|pin\\s+code|secret\\s+code|activation\\s+code|use\\s+code|your\\s+code|code\\s+is)\\b|\\bcode\\s*[:\\-]\\s*\\d{4,8}\\b",
        option = RegexOption.IGNORE_CASE
    )

    // Preferred pattern: keyword closely followed by a 4-8 digit code
    private val keywordThenCodeRegex = Regex(
        pattern = "(?:otp|passcode|verification\\s+code|security\\s+code|login\\s+code|auth\\s+code|confirmation\\s+code|activation\\s+code|one[-\\s]?time\\s+(?:password|passcode|pin|code)|code|pin)\\s*(?:is|:|-|for\\s+[\\w\\s]{1,20}(?:is|:|-))?\\s*\\b(\\d{4,8})\\b",
        option = RegexOption.IGNORE_CASE
    )

    // Alternate pattern: "123456 is your verification code"
    private val codeThenKeywordRegex = Regex(
        pattern = "\\b(\\d{4,8})\\b\\s+(?:is\\s+(?:your|the)\\s+(?:otp|verification|security|login|one[-\\s]?time|confirmation|activation|secret)?\\s*(?:code|otp|pin|passcode))",
        option = RegexOption.IGNORE_CASE
    )

    // Fallback: standalone 4-8 digit token when message contains strong OTP keyword
    private val standaloneDigitsRegex = Regex("\\b(\\d{4,8})\\b")

    private val currencyPrefixRegex = Regex("(?:ksh|kes|tsh|tzs|ush|ugx|usd|gbp|eur|\\$|£|€)\\s*$", RegexOption.IGNORE_CASE)
    private val dateAdjacentRegex = Regex("^\\s*[/\\-.]\\s*\\d")

    fun extractOtpCode(address: String, body: String): String? {
        if (body.isBlank()) return null
        // Skip purely M-Pesa transaction receipts unless an explicit OTP keyword is present
        val hasStrongKeyword = otpKeywordRegex.containsMatchIn(body)
        if (!hasStrongKeyword) return null

        // 1. "123456 is your verification code"
        for (match in codeThenKeywordRegex.findAll(body)) {
            val candidate = match.groupValues[1]
            if (isValidCandidate(body, match.groups[1]!!.range, candidate)) {
                return candidate
            }
        }

        // 2. "Your OTP is 482913" / "Code: 9042"
        for (match in keywordThenCodeRegex.findAll(body)) {
            val candidate = match.groupValues[1]
            if (isValidCandidate(body, match.groups[1]!!.range, candidate)) {
                return candidate
            }
        }

        // 3. Fallback: first safe 4-8 digit code in an OTP-keyword message
        for (match in standaloneDigitsRegex.findAll(body)) {
            val candidate = match.groupValues[1]
            if (isValidCandidate(body, match.groups[1]!!.range, candidate)) {
                return candidate
            }
        }

        return null
    }

    private fun isValidCandidate(body: String, range: IntRange, digits: String): Boolean {
        // Avoid matching current/recent calendar years like 2024, 2025, 2026, 2027
        if (digits.length == 4 && digits.toIntOrNull() in 1990..2035) {
            return false
        }
        val before = body.substring(0, range.first).takeLast(6)
        if (currencyPrefixRegex.containsMatchIn(before)) {
            return false
        }
        val after = body.substring((range.last + 1).coerceAtMost(body.length)).take(4)
        if (dateAdjacentRegex.containsMatchIn(after)) {
            return false
        }
        if (before.endsWith("/") || before.endsWith(":") || before.endsWith(".") || before.endsWith(",")) {
            return false
        }
        if (after.startsWith(":") || after.startsWith(".")) {
            // Allow trailing sentence period like "Your OTP is 482913."
            val isSentenceEnd = after.startsWith(".") && (after.length == 1 || after[1].isWhitespace())
            if (!isSentenceEnd) return false
        }
        return true
    }
}
