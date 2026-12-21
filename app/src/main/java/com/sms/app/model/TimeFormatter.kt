package com.sms.app.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TimeFormatter {

    fun formatSmartTimestamp(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        if (timestampMillis <= 0L) return ""

        val nowCal = Calendar.getInstance(timeZone, locale).apply { timeInMillis = nowMillis }
        val msgCal = Calendar.getInstance(timeZone, locale).apply { timeInMillis = timestampMillis }

        val sameDay = nowCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)

        if (sameDay) {
            val diffMillis = (nowMillis - timestampMillis).coerceAtLeast(0L)
            val minutes = diffMillis / 60_000L
            return when {
                minutes < 1L -> "Now"
                minutes < 60L -> "${minutes}m"
                else -> "${minutes / 60L}h"
            }
        }

        val yesterdayCal = Calendar.getInstance(timeZone, locale).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val isYesterday = yesterdayCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
            yesterdayCal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)

        if (isYesterday) {
            return "Yesterday"
        }

        val formatter = SimpleDateFormat("MMM d", locale).apply {
            this.timeZone = timeZone
        }
        return formatter.format(Date(timestampMillis))
    }

    fun formatDateHeader(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        if (timestampMillis <= 0L) return ""

        val nowCal = Calendar.getInstance(timeZone, locale).apply { timeInMillis = nowMillis }
        val msgCal = Calendar.getInstance(timeZone, locale).apply { timeInMillis = timestampMillis }

        val sameYear = nowCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR)
        val sameDay = sameYear && nowCal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)
        if (sameDay) return "Today"

        val yesterdayCal = Calendar.getInstance(timeZone, locale).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val isYesterday = yesterdayCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
            yesterdayCal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)
        if (isYesterday) return "Yesterday"

        val pattern = if (sameYear) "MMM d" else "MMM d, yyyy"
        return SimpleDateFormat(pattern, locale).apply {
            this.timeZone = timeZone
        }.format(Date(timestampMillis))
    }

    fun isSameCalendarDay(
        firstMillis: Long,
        secondMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): Boolean {
        val c1 = Calendar.getInstance(timeZone, locale).apply { timeInMillis = firstMillis }
        val c2 = Calendar.getInstance(timeZone, locale).apply { timeInMillis = secondMillis }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }
}
