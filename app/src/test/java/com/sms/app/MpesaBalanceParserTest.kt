package com.sms.app

import com.sms.app.model.AddressUtils
import com.sms.app.model.HomeTab
import com.sms.app.model.MessageDirection
import com.sms.app.model.OtpCodeExtractor
import com.sms.app.model.SimCardInfo
import com.sms.app.model.SimSlot
import com.sms.app.model.SmsMessageItem
import com.sms.app.model.TimeFormatter
import com.sms.app.mpesa.MpesaBalanceParser
import com.sms.app.ui.SmsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class MpesaBalanceParserTest {

    @Test
    fun detectsStandardMpesaSentBalanceOnly() {
        val body = "UC12AB34CD Confirmed. Ksh1,250.00 sent to JOHN DOE 0712345678 on 18/12/26 at 6:15 PM. New M-PESA balance is Ksh45,670.50. Transaction cost, Ksh23.00."
        assertTrue(MpesaBalanceParser.isMpesaMessage("MPESA", body))

        val ranges = MpesaBalanceParser.findBalanceRanges("MPESA", body)
        assertEquals(1, ranges.size)
        val extracted = body.substring(ranges[0].first, ranges[0].last + 1)
        assertEquals("Ksh45,670.50", extracted)
    }

    @Test
    fun detectsMpesaBalanceWithSpaceAfterCurrencyAndKes() {
        val body = "Confirmed. You have received KES 3,000.00 from JANE DOE. New M-PESA balance is KES 48,670.50."
        val ranges = MpesaBalanceParser.findBalanceRanges("M-PESA", body)
        assertEquals(1, ranges.size)
        assertEquals("KES 48,670.50", body.substring(ranges[0].first, ranges[0].last + 1))
    }

    @Test
    fun detectsMultipleBalancesInMpesaFulizaMessage() {
        val body = "New M-PESA balance is Ksh0.00. Fuliza M-PESA limit is Ksh5,000.00."
        val ranges = MpesaBalanceParser.findBalanceRanges("MPESA", body)
        assertEquals(2, ranges.size)
        assertEquals("Ksh0.00", body.substring(ranges[0].first, ranges[0].last + 1))
        assertEquals("Ksh5,000.00", body.substring(ranges[1].first, ranges[1].last + 1))
    }

    @Test
    fun ignoresNonMpesaNormalMessages() {
        val body = "Hey, your parcel balance is Ksh500.00 on delivery."
        assertFalse(MpesaBalanceParser.isMpesaMessage("+254712345678", body))
        assertTrue(MpesaBalanceParser.findBalanceRanges("+254712345678", body).isEmpty())
    }

    @Test
    fun redactsBalanceInNotificationPreview() {
        val body = "Confirmed. New M-PESA balance is Ksh19,420.00."
        val redacted = MpesaBalanceParser.redactBalancesForNotification("MPESA", body)
        assertFalse(redacted.contains("19,420.00"))
        assertTrue(redacted.contains("[Balance Hidden]"))
    }

    @Test
    fun mapsDualSimSlotIndicesCorrectly() {
        assertEquals(SimSlot.SIM_1, SimSlot.fromSlotIndex(0))
        assertEquals(SimSlot.SIM_2, SimSlot.fromSlotIndex(1))
        assertEquals(SimSlot.UNKNOWN, SimSlot.fromSlotIndex(-1))
    }

    @Test
    fun distinguishesReplyableContactsFromServiceSenders() {
        assertTrue(AddressUtils.isReplyable("+254712345678"))
        assertTrue(AddressUtils.isReplyable("0712345678"))
        assertFalse(AddressUtils.isReplyable("MPESA"))
        assertFalse(AddressUtils.isReplyable("Safaricom"))
        assertFalse(AddressUtils.isReplyable("40400"))
    }

    @Test
    fun extractsUppercaseAvatarLetter() {
        assertEquals("M", AddressUtils.avatarLetter("MPESA"))
        assertEquals("R", AddressUtils.avatarLetter("richard"))
        assertEquals("2", AddressUtils.avatarLetter("+254712345678"))
    }

    @Test
    fun formatsTimeAsMinutesHoursYesterdayAndDate() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 18, 16, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals("Now", TimeFormatter.formatSmartTimestamp(now - 20_000L, now, tz, Locale.US))
        assertEquals("14m", TimeFormatter.formatSmartTimestamp(now - 14 * 60_000L, now, tz, Locale.US))
        assertEquals("3h", TimeFormatter.formatSmartTimestamp(now - 3 * 3_600_000L, now, tz, Locale.US))

        val yesterday = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 17, 10, 0, 0)
        }.timeInMillis
        assertEquals("Yesterday", TimeFormatter.formatSmartTimestamp(yesterday, now, tz, Locale.US))

        val dec4 = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 4, 15, 0, 0)
        }.timeInMillis
        assertEquals("Dec 4", TimeFormatter.formatSmartTimestamp(dec4, now, tz, Locale.US))
    }

    @Test
    fun countsUnreadPerSimAndSeparatesPinnedAndArchivedRows() {
        val m1 = SmsMessageItem(
            id = "1",
            address = "+254700000001",
            displayName = "Alice",
            body = "Hi on SIM 1",
            timestampMillis = 1000L,
            direction = MessageDirection.INCOMING,
            simSlot = SimSlot.SIM_1,
            subscriptionId = 1,
            isUnread = true
        )
        val m2 = SmsMessageItem(
            id = "2",
            address = "+254700000002",
            displayName = "Bob",
            body = "Hi newer on SIM 1",
            timestampMillis = 2000L,
            direction = MessageDirection.INCOMING,
            simSlot = SimSlot.SIM_1,
            subscriptionId = 1,
            isUnread = false
        )
        val m3 = SmsMessageItem(
            id = "3",
            address = "+254700000003",
            displayName = "Carol",
            body = "Hi on SIM 2",
            timestampMillis = 3000L,
            direction = MessageDirection.INCOMING,
            simSlot = SimSlot.SIM_2,
            subscriptionId = 2,
            isUnread = true
        )

        val state = SmsUiState(
            allMessages = listOf(m3, m2, m1),
            pinnedThreads = setOf(AddressUtils.normalizeKey("+254700000001")),
            archivedThreads = setOf(AddressUtils.normalizeKey("+254700000003"))
        )

        assertEquals(1, state.sim1UnreadCount)
        assertEquals(0, state.sim2UnreadCount)
        assertEquals(1, state.archivedUnreadCount)

        val sim1Rows = state.rowsForTab(HomeTab.SIM_1)
        assertEquals(2, sim1Rows.size)
        // Pinned thread (Alice) comes before newer unpinned thread (Bob)
        assertEquals("Alice", sim1Rows[0].displayName)
        assertTrue(sim1Rows[0].isPinned)
        assertEquals("Bob", sim1Rows[1].displayName)

        val archivedRows = state.rowsForTab(HomeTab.ARCHIVED)
        assertEquals(1, archivedRows.size)
        assertEquals("Carol", archivedRows[0].displayName)
    }

    @Test
    fun adaptsTabsAndSimChooserForSingleDualAndNoSimPhones() {
        val sim1Info = SimCardInfo(SimSlot.SIM_1, 1, "Safaricom", null)
        val sim2Info = SimCardInfo(SimSlot.SIM_2, 2, "Airtel", null)

        val dualSimState = SmsUiState(simCards = listOf(sim1Info, sim2Info))
        assertEquals(listOf(HomeTab.SIM_1, HomeTab.SIM_2, HomeTab.ARCHIVED), dualSimState.availableHomeTabs)
        assertTrue(dualSimState.shouldShowSimChooser)

        val sim1OnlyState = SmsUiState(simCards = listOf(sim1Info))
        assertEquals(listOf(HomeTab.SIM_1, HomeTab.ARCHIVED), sim1OnlyState.availableHomeTabs)
        assertFalse(sim1OnlyState.shouldShowSimChooser)

        val sim2OnlyState = SmsUiState(simCards = listOf(sim2Info))
        assertEquals(listOf(HomeTab.SIM_2, HomeTab.ARCHIVED), sim2OnlyState.availableHomeTabs)
        assertFalse(sim2OnlyState.shouldShowSimChooser)

        val noSimState = SmsUiState(simCards = emptyList())
        assertEquals(listOf(HomeTab.SIM_1, HomeTab.ARCHIVED), noSimState.availableHomeTabs)
        assertFalse(noSimState.shouldShowSimChooser)
    }

    @Test
    fun extractsOtpCodesAndIgnoresCurrencyAndYears() {
        assertEquals("482913", OtpCodeExtractor.extractOtpCode("GOOGLE", "Your OTP is 482913. Do not share."))
        assertEquals("123456", OtpCodeExtractor.extractOtpCode("BANK", "123456 is your verification code."))
        assertEquals("9042", OtpCodeExtractor.extractOtpCode("APP", "Code: 9042 expires in 5 minutes."))
        assertNull(
            OtpCodeExtractor.extractOtpCode(
                "MPESA",
                "UC12AB34CD Confirmed. Ksh1,250.00 sent on 18/12/2026. New M-PESA balance is Ksh45,670.50."
            )
        )
    }

    @Test
    fun formatsDateHeadersAndDetectsSameCalendarDay() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 21, 18, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val earlierToday = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 21, 8, 15, 0)
        }.timeInMillis

        val yesterday = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 20, 23, 59, 0)
        }.timeInMillis

        val dec4 = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 4, 15, 0, 0)
        }.timeInMillis

        val dec4LastYear = Calendar.getInstance(tz, Locale.US).apply {
            set(2025, Calendar.DECEMBER, 4, 15, 0, 0)
        }.timeInMillis

        assertTrue(TimeFormatter.isSameCalendarDay(now, earlierToday, tz, Locale.US))
        assertFalse(TimeFormatter.isSameCalendarDay(now, yesterday, tz, Locale.US))
        assertEquals("Today", TimeFormatter.formatDateHeader(earlierToday, now, tz, Locale.US))
        assertEquals("Yesterday", TimeFormatter.formatDateHeader(yesterday, now, tz, Locale.US))
        assertEquals("Dec 4", TimeFormatter.formatDateHeader(dec4, now, tz, Locale.US))
        assertEquals("Dec 4, 2025", TimeFormatter.formatDateHeader(dec4LastYear, now, tz, Locale.US))
    }
}
