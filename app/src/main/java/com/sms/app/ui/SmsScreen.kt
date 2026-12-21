package com.sms.app.ui

import android.content.ClipData
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sms.app.model.AddressUtils
import com.sms.app.model.ContactEntry
import com.sms.app.model.ConversationRow
import com.sms.app.model.HomeTab
import com.sms.app.model.MessageDirection
import com.sms.app.model.OtpCodeExtractor
import com.sms.app.model.SendStatus
import com.sms.app.model.SimCardInfo
import com.sms.app.model.SimSlot
import com.sms.app.model.SmsMessageItem
import com.sms.app.model.TimeFormatter
import com.sms.app.ui.theme.GlassTextMuted
import com.sms.app.ui.theme.GlassTextPrimary
import com.sms.app.ui.theme.GlassTextSecondary
import com.sms.app.ui.theme.PrimaryRedAccentText
import com.sms.app.ui.theme.PrimaryRedBorder
import com.sms.app.ui.theme.PrimaryRedFill
import com.sms.app.ui.theme.PrimaryRedSoft
import com.sms.app.ui.theme.PrimaryRedTint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs

@Composable
fun SmsScreen(
    state: SmsUiState,
    onSelectHomeTab: (HomeTab) -> Unit,
    onOpenConversation: (ConversationRow) -> Unit,
    onTogglePinThreads: (List<ConversationRow>) -> Unit,
    onToggleArchiveThreads: (List<ConversationRow>) -> Unit,
    onMarkThreadsRead: (List<ConversationRow>) -> Unit,
    onBlockSpamThreads: (List<ConversationRow>) -> Unit,
    onUnblockSender: (String) -> Unit,
    onDeleteThreads: (List<ConversationRow>) -> Unit,
    onDeleteMessages: (List<SmsMessageItem>) -> Unit,
    onToggleMessagesBlur: (List<SmsMessageItem>) -> Unit,
    onScaleMessageTextSize: (Float) -> Unit,
    onSetMessageTextSizeSp: (Float) -> Unit,
    onOpenNewCompose: () -> Unit,
    onCloseThread: () -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onToggleBlurBalances: () -> Unit,
    onToggleBalanceBlur: (String) -> Unit,
    onSelectContact: (ContactEntry) -> Unit,
    onBrowseContactsClick: () -> Unit,
    onRecipientChange: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onSendWithSim: (SimSlot?) -> Unit,
    onResendWithSim: (SmsMessageItem, SimSlot) -> Unit,
    onRequestPermissions: () -> Unit,
    onRequestDefaultSms: () -> Unit,
    onSaveUserName: (String) -> Unit,
    onDismissNamePrompt: () -> Unit,
    onDismissStatusNotice: () -> Unit
) {
    LaunchedEffect(state.statusNotice) {
        if (state.statusNotice != null) {
            delay(2600L)
            onDismissStatusNotice()
        }
    }

    GlassWallpaperRoot(modifier = Modifier.fillMaxSize()) {
        if (state.isInitializing) {
            SimpleSplashScreen()
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when {
                        state.showSettings -> {
                            SettingsContent(
                                state = state,
                                onCloseSettings = onCloseSettings,
                                onToggleBlurBalances = onToggleBlurBalances,
                                onSetMessageTextSizeSp = onSetMessageTextSizeSp,
                                onUnblockSender = onUnblockSender,
                                onRequestDefaultSms = onRequestDefaultSms,
                                onRequestPermissions = onRequestPermissions
                            )
                        }

                        state.activeThreadKey == null -> {
                            HomeInboxContent(
                                state = state,
                                onSelectHomeTab = onSelectHomeTab,
                                onOpenSettings = onOpenSettings,
                                onOpenConversation = onOpenConversation,
                                onTogglePinThreads = onTogglePinThreads,
                                onToggleArchiveThreads = onToggleArchiveThreads,
                                onMarkThreadsRead = onMarkThreadsRead,
                                onBlockSpamThreads = onBlockSpamThreads,
                                onDeleteThreads = onDeleteThreads,
                                onOpenNewCompose = onOpenNewCompose,
                                onRequestPermissions = onRequestPermissions,
                                onDismissStatusNotice = onDismissStatusNotice
                            )
                        }

                        else -> {
                            ThreadDetailContent(
                                state = state,
                                onCloseThread = onCloseThread,
                                onToggleBalanceBlur = onToggleBalanceBlur,
                                onToggleMessagesBlur = onToggleMessagesBlur,
                                onDeleteMessages = onDeleteMessages,
                                onScaleMessageTextSize = onScaleMessageTextSize,
                                onSelectContact = onSelectContact,
                                onBrowseContactsClick = onBrowseContactsClick,
                                onRecipientChange = onRecipientChange,
                                onMessageChange = onMessageChange,
                                onSendWithSim = onSendWithSim,
                                onResendWithSim = onResendWithSim,
                                onDismissStatusNotice = onDismissStatusNotice
                            )
                        }
                    }
                }

                if (state.userName.isBlank() && !state.namePromptDismissed) {
                    NamePromptFullScreen(
                        onSave = onSaveUserName,
                        onSkip = onDismissNamePrompt
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.HomeInboxContent(
    state: SmsUiState,
    onSelectHomeTab: (HomeTab) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenConversation: (ConversationRow) -> Unit,
    onTogglePinThreads: (List<ConversationRow>) -> Unit,
    onToggleArchiveThreads: (List<ConversationRow>) -> Unit,
    onMarkThreadsRead: (List<ConversationRow>) -> Unit,
    onBlockSpamThreads: (List<ConversationRow>) -> Unit,
    onDeleteThreads: (List<ConversationRow>) -> Unit,
    onOpenNewCompose: () -> Unit,
    onRequestPermissions: () -> Unit,
    onDismissStatusNotice: () -> Unit
) {
    val tabs = state.availableHomeTabs
    val pagerState = rememberPagerState(
        initialPage = tabs.indexOf(state.selectedHomeTab).coerceAtLeast(0),
        pageCount = { tabs.size }
    )
    val coroutineScope = rememberCoroutineScope()

    var selectedThreadKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(pagerState, tabs) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                tabs.getOrNull(page)?.let(onSelectHomeTab)
                selectedThreadKeys = emptySet()
            }
    }

    LaunchedEffect(state.selectedHomeTab, tabs) {
        val targetIndex = tabs.indexOf(state.selectedHomeTab)
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage) {
            pagerState.scrollToPage(targetIndex)
        }
    }

    val safePageIndex = pagerState.currentPage.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val currentTab = tabs[safePageIndex]
    val allVisibleRows = state.rowsForTab(currentTab)
    val selectedRows = allVisibleRows.filter { it.threadKey in selectedThreadKeys }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: Settings icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassSurface(
                    shape = CircleShape,
                    tintColor = Color(0x5E101010),
                    modifier = Modifier
                        .size(40.dp)
                        .clickable(onClick = onOpenSettings)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        SettingsIcon(
                            color = GlassTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Generous spacing between top bar and greeting text
            Spacer(modifier = Modifier.height(24.dp))

            // Instant greeting with subtle endless neon gradient on the user's name
            val greetingPrefix = remember { timeOfDayGreeting() }
            val userName = state.userName.trim()
            val neonSpanPx = 420f
            val neonTransition = rememberInfiniteTransition(label = "subtle_neon")
            val shift by neonTransition.animateFloat(
                initialValue = 0f,
                targetValue = neonSpanPx,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 5200, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "subtle_neon_shift"
            )
            val neonBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFF8A8A),
                    Color(0xFFFFB299),
                    Color(0xFFA8F0FF),
                    Color(0xFFD5B8FF),
                    Color(0xFFFF8A8A)
                ),
                start = Offset(shift, 0f),
                end = Offset(shift + neonSpanPx, 80f),
                tileMode = TileMode.Repeated
            )

            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append(if (userName.isNotEmpty()) "$greetingPrefix " else greetingPrefix)
                    }
                    if (userName.isNotEmpty()) {
                        withStyle(
                            SpanStyle(
                                brush = neonBrush,
                                fontWeight = FontWeight.Bold,
                                shadow = Shadow(
                                    color = Color(0x4DFF6B6B),
                                    offset = Offset(0f, 0f),
                                    blurRadius = 10f
                                )
                            )
                        ) {
                            append(userName)
                        }
                    }
                    withStyle(
                        SpanStyle(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append("?")
                    }
                },
                fontSize = 31.sp,
                lineHeight = 37.sp
            )

            // Spacing between top text and filter bar
            Spacer(modifier = Modifier.height(20.dp))

            // Containerless stretchy segmented filter bar
            StretchyFilterBar(
                tabs = tabs,
                pagePosition = pagerState.currentPage + pagerState.currentPageOffsetFraction,
                unreadCounts = mapOf(
                    HomeTab.SIM_1 to state.sim1UnreadCount,
                    HomeTab.SIM_2 to state.sim2UnreadCount,
                    HomeTab.ARCHIVED to state.archivedUnreadCount
                ),
                onTabClick = { index ->
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(index)
                    }
                }
            )

            // Spacing between filter bar and message body list
            Spacer(modifier = Modifier.height(14.dp))

            // Swipeable UI content area (main_bg remains stationary)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val tab = tabs[pageIndex]
                val rows = state.rowsForTab(tab)

                if (rows.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            Text(
                                text = when {
                                    !state.hasCorePermissions -> "SMS permission required"
                                    tab == HomeTab.ARCHIVED -> "No archived messages"
                                    else -> "No messages on ${tab.label}"
                                },
                                color = GlassTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (state.hasCorePermissions) {
                                    "Swipe left or right to switch tabs"
                                } else {
                                    "Grant SMS access in Settings or tap below"
                                },
                                color = GlassTextSecondary,
                                fontSize = 12.sp
                            )
                            if (!state.hasCorePermissions) {
                                GlassPill(
                                    text = "Allow SMS",
                                    isSelected = true,
                                    onClick = onRequestPermissions
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = 72.dp,
                            end = if (selectedRows.isNotEmpty()) 54.dp else 0.dp
                        )
                    ) {
                        itemsIndexed(
                            items = rows,
                            key = { _, row -> "${tab.name}_${row.threadKey}" }
                        ) { index, row ->
                            val isSelectionMode = selectedThreadKeys.isNotEmpty()
                            val isSelected = row.threadKey in selectedThreadKeys
                            FloatingConversationRow(
                                row = row,
                                showSimLabel = (tab == HomeTab.ARCHIVED),
                                showSelectionBox = isSelectionMode,
                                isSelected = isSelected,
                                isUnblurred = !state.blurBalances || row.latestMessage.id in state.unblurredMessageIds,
                                onClick = {
                                    if (isSelectionMode) {
                                        val next = selectedThreadKeys.toMutableSet()
                                        if (!next.add(row.threadKey)) next.remove(row.threadKey)
                                        selectedThreadKeys = next
                                    } else {
                                        onOpenConversation(row)
                                    }
                                },
                                onLongClick = {
                                    val next = selectedThreadKeys.toMutableSet()
                                    if (!next.add(row.threadKey)) next.remove(row.threadKey)
                                    selectedThreadKeys = next
                                }
                            )
                            if (index < rows.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 58.dp)
                                        .height(1.dp)
                                        .background(Color.White.copy(alpha = 0.14f))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating status notice + New Chat+ button
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.statusNotice?.let { notice ->
                GlassPill(
                    text = notice,
                    isSelected = true,
                    onClick = onDismissStatusNotice,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            GlassSurface(
                shape = CircleShape,
                tintColor = PrimaryRedFill,
                borderBrush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.55f),
                        PrimaryRedBorder
                    )
                ),
                modifier = Modifier
                    .size(54.dp)
                    .clickable(onClick = onOpenNewCompose)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ChatPlusIcon(
                        color = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Vertical icon-only action rail on the right side when holding/selecting Home rows
        if (selectedRows.isNotEmpty()) {
            val anyUnread = selectedRows.any { it.unreadCount > 0 }
            val anyPinned = selectedRows.any { it.isPinned }
            val anyArchived = selectedRows.any { it.isArchived }

            val railActions = buildList {
                add(
                    IconRailAction(
                        icon = PanelActionIcon.PIN,
                        isHighlighted = anyPinned,
                        onClick = {
                            onTogglePinThreads(selectedRows)
                            selectedThreadKeys = emptySet()
                        }
                    )
                )
                add(
                    IconRailAction(
                        icon = PanelActionIcon.ARCHIVE,
                        isHighlighted = anyArchived,
                        onClick = {
                            onToggleArchiveThreads(selectedRows)
                            selectedThreadKeys = emptySet()
                        }
                    )
                )
                if (anyUnread) {
                    add(
                        IconRailAction(
                            icon = PanelActionIcon.MARK_READ,
                            onClick = {
                                onMarkThreadsRead(selectedRows)
                                selectedThreadKeys = emptySet()
                            }
                        )
                    )
                }
                add(
                    IconRailAction(
                        icon = PanelActionIcon.SPAM,
                        onClick = {
                            onBlockSpamThreads(selectedRows)
                            selectedThreadKeys = emptySet()
                        }
                    )
                )
                add(
                    IconRailAction(
                        icon = PanelActionIcon.DELETE,
                        isDestructive = true,
                        onClick = {
                            onDeleteThreads(selectedRows)
                            selectedThreadKeys = emptySet()
                        }
                    )
                )
                add(
                    IconRailAction(
                        icon = PanelActionIcon.CLOSE,
                        onClick = { selectedThreadKeys = emptySet() }
                    )
                )
            }

            VerticalIconActionRail(
                actions = railActions,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SettingsContent(
    state: SmsUiState,
    onCloseSettings: () -> Unit,
    onToggleBlurBalances: () -> Unit,
    onSetMessageTextSizeSp: (Float) -> Unit,
    onUnblockSender: (String) -> Unit,
    onRequestDefaultSms: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCloseSettings
                )
        ) {
            BackArrowIcon(
                color = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        Text(
            text = "Settings",
            color = GlassTextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
    }

    Spacer(modifier = Modifier.height(6.dp))

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Blur",
                    color = GlassTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (state.blurBalances) {
                        "M-Pesa balances are blurred"
                    } else {
                        "M-Pesa balances are visible"
                    },
                    color = GlassTextSecondary,
                    fontSize = 12.sp
                )
            }

            Switch(
                checked = state.blurBalances,
                onCheckedChange = { onToggleBlurBalances() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = PrimaryRedFill,
                    checkedBorderColor = PrimaryRedBorder,
                    uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
                    uncheckedTrackColor = Color.White.copy(alpha = 0.16f),
                    uncheckedBorderColor = Color.White.copy(alpha = 0.35f)
                )
            )
        }

        SettingsDivider()

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Text Size",
                color = GlassTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )

            CurvedTextSizeDial(
                textSizeSp = state.messageTextSizeSp,
                onTextSizeChange = onSetMessageTextSizeSp
            )

            Text(
                text = "Sample message text size preview",
                color = GlassTextSecondary,
                fontSize = state.messageTextSizeSp.sp,
                lineHeight = (state.messageTextSizeSp + 6f).sp
            )
        }

        SettingsDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Default SMS App",
                    color = GlassTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (state.isDefaultSmsApp) {
                        "SMS is your active default messaging app"
                    } else {
                        "Set SMS as default to manage incoming inbox messages"
                    },
                    color = GlassTextSecondary,
                    fontSize = 12.sp
                )
            }

            GlassPill(
                text = if (state.isDefaultSmsApp) "Active" else "Set Default",
                isSelected = !state.isDefaultSmsApp,
                onClick = if (state.isDefaultSmsApp) null else onRequestDefaultSms
            )
        }

        SettingsDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "SMS & SIM Permissions",
                    color = GlassTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (state.hasCorePermissions) {
                        "Access granted for reading, receiving, and sending"
                    } else {
                        "Required for SIM 1 and SIM 2 messaging"
                    },
                    color = GlassTextSecondary,
                    fontSize = 12.sp
                )
            }

            GlassPill(
                text = if (state.hasCorePermissions) "Granted" else "Allow SMS",
                isSelected = !state.hasCorePermissions,
                onClick = if (state.hasCorePermissions) null else onRequestPermissions
            )
        }

        if (state.blockedSenders.isNotEmpty()) {
            SettingsDivider()
            Text(
                text = "Blocked Spam Sources",
                color = GlassTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            state.blockedSenders.sorted().forEach { key ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = key,
                        color = GlassTextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    GlassPill(
                        text = "Unblock",
                        isSelected = false,
                        onClick = { onUnblockSender(key) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.14f))
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingConversationRow(
    row: ConversationRow,
    showSimLabel: Boolean,
    showSelectionBox: Boolean,
    isSelected: Boolean,
    isUnblurred: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val latest = row.latestMessage
    val hasUnread = row.unreadCount > 0

    // Unopened rows use primary color opacity fading to transparent instead of count labels
    val rowModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .then(
            when {
                isSelected -> Modifier
                    .background(Color(0x47FF0000))
                    .border(1.dp, PrimaryRedBorder, RoundedCornerShape(18.dp))
                hasUnread -> Modifier
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0x3DFF0000),
                                Color(0x18FF0000),
                                Color.Transparent
                            )
                        )
                    )
                else -> Modifier
            }
        )
        .combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick
        )
        .padding(horizontal = if (hasUnread || isSelected) 10.dp else 2.dp, vertical = 14.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showSelectionBox) {
            SelectionCheckBox(selected = isSelected)
        }

        LetterAvatar(
            letter = row.avatarLetter,
            size = 44.dp
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = row.displayName,
                    color = Color.White,
                    style = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold,
                        shadow = Shadow(
                            color = Color(0xB8000000),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 5f
                        )
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (row.isPinned) {
                    PinIcon(
                        color = GlassTextPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }

                if (showSimLabel && (latest.simSlot == SimSlot.SIM_1 || latest.simSlot == SimSlot.SIM_2)) {
                    Text(
                        text = latest.simSlot.label,
                        color = GlassTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = formatTimestamp(latest.timestampMillis),
                    color = if (hasUnread) Color.White else GlassTextMuted,
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Medium,
                        shadow = Shadow(
                            color = Color(0xA6000000),
                            offset = Offset(0f, 1f),
                            blurRadius = 4f
                        )
                    ),
                    maxLines = 1
                )
            }

            MpesaAwareMessageBody(
                body = latest.body,
                balanceRanges = latest.balanceRanges,
                isUnblurred = isUnblurred,
                onToggleBlur = onClick,
                textColor = if (hasUnread) Color.White else GlassTextSecondary,
                fontSizeSp = 14f,
                hasReadabilityShadow = true,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.ThreadDetailContent(
    state: SmsUiState,
    onCloseThread: () -> Unit,
    onToggleBalanceBlur: (String) -> Unit,
    onToggleMessagesBlur: (List<SmsMessageItem>) -> Unit,
    onDeleteMessages: (List<SmsMessageItem>) -> Unit,
    onScaleMessageTextSize: (Float) -> Unit,
    onSelectContact: (ContactEntry) -> Unit,
    onBrowseContactsClick: () -> Unit,
    onRecipientChange: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onSendWithSim: (SimSlot?) -> Unit,
    onResendWithSim: (SmsMessageItem, SimSlot) -> Unit,
    onDismissStatusNotice: () -> Unit
) {
    val activeRow = state.activeConversation
    val isNew = state.isNewComposeMode
    val canReply = isNew || (activeRow?.canReply ?: AddressUtils.isReplyable(state.recipientInput))
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val copyPlainText: (String, String) -> Unit = { label, text ->
        coroutineScope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))
        }
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    var selectedMessageIds by remember(state.activeThreadKey) { mutableStateOf<Set<String>>(emptySet()) }
    var copiedOtpMessageId by remember(state.activeThreadKey) { mutableStateOf<String?>(null) }
    var showSimChooserModal by remember(state.activeThreadKey) { mutableStateOf(false) }
    var pendingShowSimChooser by remember(state.activeThreadKey) { mutableStateOf(false) }
    var pendingResendMessage by remember(state.activeThreadKey) { mutableStateOf<SmsMessageItem?>(null) }

    LaunchedEffect(copiedOtpMessageId) {
        if (copiedOtpMessageId != null) {
            delay(1800L)
            copiedOtpMessageId = null
        }
    }

    val threadMessages = state.activeThreadMessages
    val selectedMessages = threadMessages.filter { it.id in selectedMessageIds }
    val singleSimFallbackSlot = state.simCards.firstOrNull()?.slot ?: state.sendSimSlot

    val effectiveRecipient = (activeRow?.address ?: state.recipientInput).trim()
    val requestSendModal = {
        if (effectiveRecipient.isEmpty() || state.messageInput.trim().isEmpty()) {
            onSendWithSim(null)
        } else if (!state.shouldShowSimChooser) {
            onSendWithSim(singleSimFallbackSlot)
        } else {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            if (isImeVisible) {
                pendingShowSimChooser = true
            } else {
                showSimChooserModal = true
            }
        }
    }

    LaunchedEffect(pendingShowSimChooser, isImeVisible) {
        if (pendingShowSimChooser) {
            if (!isImeVisible) {
                delay(40L)
                pendingShowSimChooser = false
                showSimChooserModal = true
            } else {
                delay(280L)
                pendingShowSimChooser = false
                showSimChooserModal = true
            }
        }
    }

    val openResendChooser: (SmsMessageItem) -> Unit = { failed ->
        if (!state.shouldShowSimChooser) {
            onResendWithSim(failed, singleSimFallbackSlot)
        } else {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            pendingResendMessage = failed
            if (isImeVisible) {
                pendingShowSimChooser = true
            } else {
                showSimChooserModal = true
            }
        }
    }

    val headerName = when {
        isNew -> "New SMS"
        activeRow != null -> activeRow.displayName
        !state.draftRecipientName.isNullOrBlank() -> state.draftRecipientName
        else -> state.recipientInput.ifBlank { "Conversation" }
    }
    val headerLetter = when {
        isNew -> AddressUtils.avatarLetter(state.recipientInput.ifBlank { "N" })
        activeRow != null -> activeRow.avatarLetter
        else -> AddressUtils.avatarLetter(headerName)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: Back arrow with NO background + Avatar + Name
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onCloseThread
                        )
                ) {
                    BackArrowIcon(
                        color = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                LetterAvatar(
                    letter = headerLetter,
                    size = 40.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = headerName,
                        color = GlassTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitleAddress = activeRow?.address ?: state.recipientInput
                    if (!isNew && subtitleAddress.isNotBlank() && subtitleAddress != headerName) {
                        Text(
                            text = subtitleAddress,
                            color = GlassTextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isNew) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassInputField(
                        value = state.recipientInput,
                        onValueChange = onRecipientChange,
                        placeholder = "Type name or phone number",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    GlassPill(
                        text = "Contacts",
                        isSelected = false,
                        onClick = onBrowseContactsClick
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val matchingContacts = state.filteredContacts
                if (matchingContacts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.recipientInput.isBlank()) {
                                "Type a number or tap Contacts"
                            } else {
                                "Write a message below to send"
                            },
                            color = GlassTextSecondary,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        itemsIndexed(
                            items = matchingContacts,
                            key = { _, contact -> contact.id }
                        ) { index, contact ->
                            FloatingContactRow(
                                contact = contact,
                                onClick = { onSelectContact(contact) }
                            )
                            if (index < matchingContacts.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 54.dp)
                                        .height(1.dp)
                                        .background(Color.White.copy(alpha = 0.14f))
                                )
                            }
                        }
                    }
                }
            } else {
                if (threadMessages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Write a message below",
                            color = GlassTextSecondary,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    do {
                                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                        val pressedCount = event.changes.count { it.pressed }
                                        if (pressedCount >= 2) {
                                            val zoom = event.calculateZoom()
                                            if (abs(zoom - 1f) > 0.01f) {
                                                onScaleMessageTextSize(zoom)
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                    ) {
                        val listState = rememberLazyListState()
                        val newestMessageId = threadMessages.firstOrNull()?.id
                        var lastNewestId by remember(state.activeThreadKey) { mutableStateOf(newestMessageId) }
                        val showJumpToBottom by remember {
                            derivedStateOf { listState.firstVisibleItemIndex > 1 }
                        }

                        LaunchedEffect(state.activeThreadKey, newestMessageId) {
                            if (newestMessageId != null && newestMessageId != lastNewestId) {
                                lastNewestId = newestMessageId
                                listState.animateScrollToItem(0)
                            } else if (lastNewestId == null && newestMessageId != null) {
                                lastNewestId = newestMessageId
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            reverseLayout = true,
                            contentPadding = PaddingValues(
                                top = 8.dp,
                                bottom = 10.dp,
                                end = if (selectedMessages.isNotEmpty()) 54.dp else 0.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(
                                items = threadMessages,
                                key = { _, item -> item.id }
                            ) { index, message ->
                                val isMsgSelectionMode = selectedMessageIds.isNotEmpty()
                                val isMsgSelected = message.id in selectedMessageIds
                                val isUnreadHighlight = message.isUnread || message.id in state.justOpenedUnreadIds
                                val msgUnblurred = !state.blurBalances || message.id in state.unblurredMessageIds
                                val olderMessage = threadMessages.getOrNull(index + 1)
                                val showDateHeader = olderMessage == null ||
                                    !TimeFormatter.isSameCalendarDay(
                                        message.timestampMillis,
                                        olderMessage.timestampMillis
                                    )
                                val otpCode = remember(message.id, message.body, message.direction) {
                                    if (message.direction == MessageDirection.INCOMING) {
                                        OtpCodeExtractor.extractOtpCode(message.address, message.body)
                                    } else {
                                        null
                                    }
                                }
                                val onMsgClick: () -> Unit = {
                                    if (isMsgSelectionMode) {
                                        val next = selectedMessageIds.toMutableSet()
                                        if (!next.add(message.id)) next.remove(message.id)
                                        selectedMessageIds = next
                                    }
                                }
                                val onMsgLongPress: () -> Unit = {
                                    val next = selectedMessageIds.toMutableSet()
                                    if (!next.add(message.id)) next.remove(message.id)
                                    selectedMessageIds = next
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = tween(durationMillis = 220),
                                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (showDateHeader) {
                                        DateHeaderLabel(
                                            label = TimeFormatter.formatDateHeader(message.timestampMillis),
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        )
                                    }

                                    if (canReply) {
                                        ChatMessageBubble(
                                            message = message,
                                            textSizeSp = state.messageTextSizeSp,
                                            showSelectionBox = isMsgSelectionMode,
                                            isSelected = isMsgSelected,
                                            isUnreadHighlight = isUnreadHighlight,
                                            isUnblurred = msgUnblurred,
                                            otpCode = otpCode,
                                            isOtpCopied = copiedOtpMessageId == message.id,
                                            onCopyOtp = { code ->
                                                copyPlainText("OTP", code)
                                                copiedOtpMessageId = message.id
                                            },
                                            onClick = {
                                                if (isMsgSelectionMode) {
                                                    onMsgClick()
                                                } else if (message.sendStatus == SendStatus.FAILED) {
                                                    openResendChooser(message)
                                                }
                                            },
                                            onToggleBlur = { onToggleBalanceBlur(message.id) },
                                            onLongPress = onMsgLongPress
                                        )
                                    } else {
                                        ReadOnlyBroadcastCard(
                                            message = message,
                                            textSizeSp = state.messageTextSizeSp,
                                            showSelectionBox = isMsgSelectionMode,
                                            isSelected = isMsgSelected,
                                            isUnreadHighlight = isUnreadHighlight,
                                            isUnblurred = msgUnblurred,
                                            otpCode = otpCode,
                                            isOtpCopied = copiedOtpMessageId == message.id,
                                            onCopyOtp = { code ->
                                                copyPlainText("OTP", code)
                                                copiedOtpMessageId = message.id
                                            },
                                            onClick = onMsgClick,
                                            onToggleBlur = { onToggleBalanceBlur(message.id) },
                                            onLongPress = onMsgLongPress
                                        )
                                    }
                                }
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showJumpToBottom,
                            enter = fadeIn(animationSpec = tween(180)),
                            exit = fadeOut(animationSpec = tween(180)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x99121313))
                                    .clickable {
                                        coroutineScope.launch {
                                            listState.animateScrollToItem(0)
                                        }
                                    }
                            ) {
                                DownArrowIcon(
                                    color = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            state.statusNotice?.let { notice ->
                GlassPill(
                    text = notice,
                    isSelected = true,
                    onClick = onDismissStatusNotice,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (canReply) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    GlassInputField(
                        value = state.messageInput,
                        onValueChange = onMessageChange,
                        placeholder = "Message",
                        singleLine = false,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { requestSendModal() }),
                        modifier = Modifier.weight(1f)
                    )
                    SendTelegramButton(onClick = requestSendModal)
                }
            } else {
                Text(
                    text = "Replies unavailable for this sender",
                    color = GlassTextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(vertical = 8.dp)
                )
            }
        }

        // Vertical icon-only action rail on the right side when holding/selecting inside thread
        if (selectedMessages.isNotEmpty()) {
            val hasMpesaBalances = selectedMessages.any { it.balanceRanges.isNotEmpty() }
            val singleFailed = selectedMessages.singleOrNull()?.takeIf { it.sendStatus == SendStatus.FAILED }

            val railActions = buildList {
                if (singleFailed != null) {
                    add(
                        IconRailAction(
                            icon = PanelActionIcon.RESEND,
                            isHighlighted = true,
                            onClick = {
                                openResendChooser(singleFailed)
                                selectedMessageIds = emptySet()
                            }
                        )
                    )
                }
                add(
                    IconRailAction(
                        icon = PanelActionIcon.COPY,
                        onClick = {
                            val combined = selectedMessages.joinToString("\n\n") { it.body }
                            copyPlainText("SMS", combined)
                            selectedMessageIds = emptySet()
                        }
                    )
                )
                if (hasMpesaBalances && state.blurBalances) {
                    add(
                        IconRailAction(
                            icon = PanelActionIcon.UNBLUR,
                            onClick = {
                                onToggleMessagesBlur(selectedMessages)
                                selectedMessageIds = emptySet()
                            }
                        )
                    )
                }
                add(
                    IconRailAction(
                        icon = PanelActionIcon.DELETE,
                        isDestructive = true,
                        onClick = {
                            onDeleteMessages(selectedMessages)
                            selectedMessageIds = emptySet()
                        }
                    )
                )
                add(
                    IconRailAction(
                        icon = PanelActionIcon.CLOSE,
                        onClick = { selectedMessageIds = emptySet() }
                    )
                )
            }

            VerticalIconActionRail(
                actions = railActions,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        val resendTarget = pendingResendMessage
        if (showSimChooserModal) {
            SendWithSimModal(
                recipientLabel = resendTarget?.displayName
                    ?: headerName.takeIf { it != "New SMS" }
                    ?: effectiveRecipient,
                simCards = state.simCards,
                preferredSlot = resendTarget?.simSlot?.takeIf {
                    it == SimSlot.SIM_1 || it == SimSlot.SIM_2
                } ?: state.sendSimSlot,
                onSelectSim = { slot ->
                    showSimChooserModal = false
                    if (resendTarget != null) {
                        pendingResendMessage = null
                        onResendWithSim(resendTarget, slot)
                    } else {
                        onSendWithSim(slot)
                    }
                },
                onDismiss = {
                    showSimChooserModal = false
                    pendingResendMessage = null
                }
            )
        }
    }
}

@Composable
private fun FloatingContactRow(
    contact: ContactEntry,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LetterAvatar(
            letter = contact.avatarLetter,
            size = 40.dp
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = contact.name,
                color = GlassTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = contact.phoneNumber,
                color = GlassTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    message: SmsMessageItem,
    textSizeSp: Float,
    showSelectionBox: Boolean,
    isSelected: Boolean,
    isUnreadHighlight: Boolean,
    isUnblurred: Boolean,
    otpCode: String?,
    isOtpCopied: Boolean,
    onCopyOtp: (String) -> Unit,
    onClick: () -> Unit,
    onToggleBlur: () -> Unit,
    onLongPress: () -> Unit
) {
    val isOutgoing = message.direction == MessageDirection.OUTGOING
    val sideMargin = if (isOutgoing) Modifier.padding(start = 44.dp) else Modifier.padding(end = 44.dp)
    val bubbleShape = if (isOutgoing) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
    }

    val borderBrush = when {
        isSelected -> Brush.linearGradient(listOf(PrimaryRedBorder, Color.White.copy(alpha = 0.65f)))
        isUnreadHighlight -> Brush.linearGradient(listOf(PrimaryRedBorder, Color.Transparent))
        isOutgoing -> Brush.linearGradient(listOf(PrimaryRedBorder, Color.White.copy(alpha = 0.18f)))
        else -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f)))
    }

    val tint = when {
        isSelected -> Color(0x47FF0000)
        isUnreadHighlight -> Color(0x2EFF0000)
        isOutgoing -> Color(0x78240606)
        else -> Color(0x66121414)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showSelectionBox && !isOutgoing) {
            SelectionCheckBox(
                selected = isSelected,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
            )
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = if (isOutgoing) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            GlassSurface(
                shape = bubbleShape,
                tintColor = tint,
                borderBrush = borderBrush,
                modifier = sideMargin
                    .widthIn(min = 110.dp)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                        onDoubleClick = onToggleBlur,
                        onLongClick = onLongPress
                    )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MpesaAwareMessageBody(
                        body = message.body,
                        balanceRanges = message.balanceRanges,
                        isUnblurred = isUnblurred,
                        onToggleBlur = onToggleBlur,
                        fontSizeSp = textSizeSp
                    )

                    if (otpCode != null) {
                        OtpCopyPill(
                            code = otpCode,
                            isCopied = isOtpCopied,
                            onClick = { onCopyOtp(otpCode) }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatTimestamp(message.timestampMillis),
                            color = GlassTextMuted,
                            fontSize = 10.sp
                        )

                        val statusLabel = when (message.sendStatus) {
                            SendStatus.SENDING -> "Sending"
                            SendStatus.SENT -> "Sent"
                            SendStatus.DELIVERED -> "Delivered"
                            SendStatus.FAILED -> "Failed"
                            SendStatus.NONE -> ""
                        }
                        if (statusLabel.isNotEmpty()) {
                            Text(
                                text = statusLabel,
                                color = if (message.sendStatus == SendStatus.FAILED) {
                                    PrimaryRedAccentText
                                } else {
                                    GlassTextSecondary
                                },
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        if (showSelectionBox && isOutgoing) {
            SelectionCheckBox(
                selected = isSelected,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadOnlyBroadcastCard(
    message: SmsMessageItem,
    textSizeSp: Float,
    showSelectionBox: Boolean,
    isSelected: Boolean,
    isUnreadHighlight: Boolean,
    isUnblurred: Boolean,
    otpCode: String?,
    isOtpCopied: Boolean,
    onCopyOtp: (String) -> Unit,
    onClick: () -> Unit,
    onToggleBlur: () -> Unit,
    onLongPress: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showSelectionBox) {
            SelectionCheckBox(
                selected = isSelected,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
            )
        }

        GlassSurface(
            shape = RoundedCornerShape(20.dp),
            tintColor = when {
                isSelected -> Color(0x47FF0000)
                isUnreadHighlight -> Color(0x2EFF0000)
                else -> Color(0x66101111)
            },
            showBorder = isSelected,
            borderBrush = Brush.linearGradient(listOf(PrimaryRedBorder, Color.White.copy(alpha = 0.4f))),
            modifier = Modifier
                .weight(1f)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                    onDoubleClick = onToggleBlur,
                    onLongClick = onLongPress
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MpesaAwareMessageBody(
                    body = message.body,
                    balanceRanges = message.balanceRanges,
                    isUnblurred = isUnblurred,
                    onToggleBlur = onToggleBlur,
                    fontSizeSp = textSizeSp
                )

                if (otpCode != null) {
                    OtpCopyPill(
                        code = otpCode,
                        isCopied = isOtpCopied,
                        onClick = { onCopyOtp(otpCode) }
                    )
                }

                Text(
                    text = formatTimestamp(message.timestampMillis),
                    color = GlassTextMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun LetterAvatar(
    letter: String,
    size: Dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(PrimaryRedFill)
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
    ) {
        Text(
            text = letter,
            color = Color.White,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MpesaAwareMessageBody(
    body: String,
    balanceRanges: List<IntRange>,
    isUnblurred: Boolean,
    onToggleBlur: () -> Unit,
    textColor: Color = GlassTextPrimary,
    fontSizeSp: Float = 14f,
    hasReadabilityShadow: Boolean = false,
    maxLines: Int = Int.MAX_VALUE
) {
    val bodyStyle = TextStyle(
        color = textColor,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 6f).sp,
        shadow = if (hasReadabilityShadow) {
            Shadow(
                color = Color(0xAD000000),
                offset = Offset(0f, 1.5f),
                blurRadius = 5f
            )
        } else {
            null
        }
    )

    if (balanceRanges.isEmpty()) {
        Text(
            text = body,
            style = bodyStyle,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
        return
    }

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val inlineContent = remember(body, balanceRanges, isUnblurred, fontSizeSp) {
        val map = mutableMapOf<String, InlineTextContent>()
        balanceRanges.forEachIndexed { index, range ->
            val safeEnd = (range.last + 1).coerceAtMost(body.length)
            val safeStart = range.first.coerceIn(0, safeEnd)
            val balanceText = body.substring(safeStart, safeEnd)
            val measured = textMeasurer.measure(text = balanceText, style = bodyStyle)
            val widthSp = with(density) { (measured.size.width + 14.dp.roundToPx()).toSp() }
            val heightSp = with(density) { (measured.size.height + 6.dp.roundToPx()).toSp() }

            map["bal_$index"] = InlineTextContent(
                placeholder = Placeholder(
                    width = widthSp,
                    height = heightSp,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                )
            ) {
                val blurred = !isUnblurred
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (blurred) Color.White.copy(alpha = 0.14f) else PrimaryRedTint)
                        .border(
                            width = 0.75.dp,
                            color = if (blurred) Color.White.copy(alpha = 0.30f) else PrimaryRedBorder,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleBlur
                        )
                        .padding(horizontal = 5.dp)
                ) {
                    val supportsRealBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    Text(
                        text = balanceText,
                        style = bodyStyle.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = when {
                            blurred && supportsRealBlur -> Modifier.blur(9.dp)
                            blurred -> Modifier.alpha(0f)
                            else -> Modifier
                        }
                    )
                    if (blurred && !supportsRealBlur) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp, vertical = 5.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.28f),
                                            Color.White.copy(alpha = 0.44f),
                                            Color.White.copy(alpha = 0.24f)
                                        )
                                    )
                                )
                        )
                    }
                }
            }
        }
        map
    }

    val annotated = remember(body, balanceRanges) {
        buildAnnotatedString {
            var cursor = 0
            balanceRanges.forEachIndexed { index, range ->
                val safeStart = range.first.coerceIn(cursor, body.length)
                val safeEnd = (range.last + 1).coerceIn(safeStart, body.length)
                if (safeStart > cursor) {
                    append(body.substring(cursor, safeStart))
                }
                appendInlineContent("bal_$index", body.substring(safeStart, safeEnd))
                cursor = safeEnd
            }
            if (cursor < body.length) {
                append(body.substring(cursor))
            }
        }
    }

    Text(
        text = annotated,
        style = bodyStyle,
        inlineContent = inlineContent,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun SendWithSimModal(
    recipientLabel: String,
    simCards: List<SimCardInfo>,
    preferredSlot: SimSlot,
    onSelectSim: (SimSlot) -> Unit,
    onDismiss: () -> Unit
) {
    val availableSims = simCards.filter { it.slot == SimSlot.SIM_1 || it.slot == SimSlot.SIM_2 }
        .ifEmpty {
            listOf(SimCardInfo(SimSlot.SIM_1, -1, SimSlot.SIM_1.label, null))
        }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 28.dp)
    ) {
        GlassSurface(
            shape = RoundedCornerShape(24.dp),
            tintColor = Color(0xCC121313),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.36f),
                    PrimaryRedBorder
                )
            ),
            modifier = Modifier
                .widthIn(min = 250.dp, max = 330.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "You are sending with ?",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                if (recipientLabel.isNotBlank()) {
                    Text(
                        text = "To $recipientLabel",
                        color = GlassTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                availableSims.forEach { simInfo ->
                    SimModalChoiceRow(
                        slot = simInfo.slot,
                        simInfo = simInfo,
                        isPreferred = preferredSlot == simInfo.slot,
                        onClick = { onSelectSim(simInfo.slot) }
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "Cancel",
                        color = GlassTextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun SimModalChoiceRow(
    slot: SimSlot,
    simInfo: SimCardInfo?,
    isPreferred: Boolean,
    onClick: () -> Unit
) {
    val carrier = simInfo?.carrierName?.takeIf { it.isNotBlank() && it != slot.label }
    val subtitle = listOfNotNull(carrier, simInfo?.phoneNumber).joinToString("  ")

    GlassSurface(
        shape = RoundedCornerShape(16.dp),
        tintColor = if (isPreferred) PrimaryRedTint else Color(0x5E1A1B1B),
        borderBrush = if (isPreferred) {
            Brush.linearGradient(listOf(PrimaryRedBorder, Color.White.copy(alpha = 0.28f)))
        } else {
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f)))
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = slot.label,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        color = GlassTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isPreferred) {
                Text(
                    text = "Last used",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun GlassPill(
    text: String,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val borderBrush = if (isSelected) {
        Brush.linearGradient(listOf(PrimaryRedBorder, PrimaryRedSoft))
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.32f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    }

    val tint = if (isSelected) PrimaryRedTint else Color(0x5E101010)

    GlassSurface(
        shape = RoundedCornerShape(50),
        tintColor = tint,
        borderBrush = borderBrush,
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        )
    ) {
        Text(
            text = text,
            color = if (isSelected) Color.White else GlassTextPrimary,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun GlassInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
    maxLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        shape = RoundedCornerShape(24.dp),
        tintColor = Color(0x7A101010),
        modifier = modifier.defaultMinSize(minHeight = 54.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = GlassTextMuted,
                    fontSize = 16.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = maxLines,
                textStyle = TextStyle(
                    color = GlassTextPrimary,
                    fontSize = 16.5.sp,
                    lineHeight = 22.sp
                ),
                cursorBrush = SolidColor(PrimaryRedBorder),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SendTelegramButton(onClick: () -> Unit) {
    GlassSurface(
        shape = CircleShape,
        tintColor = PrimaryRedFill,
        borderBrush = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.55f),
                PrimaryRedBorder
            )
        ),
        modifier = Modifier
            .size(52.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            TelegramSendIcon(
                color = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun DateHeaderLabel(
    label: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        color = GlassTextSecondary,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        style = TextStyle(
            shadow = Shadow(
                color = Color(0xB8000000),
                offset = Offset(0f, 1f),
                blurRadius = 4f
            )
        ),
        modifier = modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun OtpCopyPill(
    code: String,
    isCopied: Boolean,
    onClick: () -> Unit
) {
    GlassPill(
        text = if (isCopied) "Copied $code" else "Copy $code",
        isSelected = isCopied,
        onClick = onClick
    )
}

@Composable
private fun NamePromptFullScreen(
    onSave: (String) -> Unit,
    onSkip: () -> Unit
) {
    val fullTitle = "Hey, what's your name?"
    val fullSubtitle = "It will help me greet you every day you open the app."

    val titleStream = remember { Animatable(0f) }
    val subtitleStream = remember { Animatable(0f) }
    var showForm by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }

    // Fast, smooth letter-by-letter streaming (no typewriter cursor)
    val softTailChars = 5f
    LaunchedEffect(Unit) {
        delay(120L)
        titleStream.animateTo(
            targetValue = fullTitle.length + softTailChars,
            animationSpec = tween(durationMillis = 560, easing = LinearEasing)
        )
        showForm = true
        subtitleStream.animateTo(
            targetValue = fullSubtitle.length + softTailChars,
            animationSpec = tween(durationMillis = 780, easing = LinearEasing)
        )
    }

    // Smoothly shifting dark top gradient matching the luminous-to-black falloff
    val hueTransition = rememberInfiniteTransition(label = "prompt_gradient")
    val phase by hueTransition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "prompt_gradient_phase"
    )
    val topPalette = remember {
        listOf(
            Color(0xFF7B4BE0), // Violet
            Color(0xFF3662DC), // Indigo
            Color(0xFFC42847), // Crimson
            Color(0xFF1D8799)  // Teal
        )
    }
    val midPalette = remember {
        listOf(
            Color(0xFF5A2FB5),
            Color(0xFF223D94),
            Color(0xFF7A172B),
            Color(0xFF124D5C)
        )
    }
    val deepPalette = remember {
        listOf(
            Color(0xFF281354),
            Color(0xFF101D47),
            Color(0xFF360B15),
            Color(0xFF0A242D)
        )
    }
    val glowPalette = remember {
        listOf(
            Color(0x6BB28BFF),
            Color(0x6B7BA6FF),
            Color(0x6BFF6B88),
            Color(0x6B6AE4F2)
        )
    }
    val idx = phase.toInt().coerceIn(0, topPalette.lastIndex)
    val nextIdx = (idx + 1) % topPalette.size
    val frac = phase - idx
    val topColor = lerp(topPalette[idx], topPalette[nextIdx], frac)
    val midColor = lerp(midPalette[idx], midPalette[nextIdx], frac)
    val deepColor = lerp(deepPalette[idx], deepPalette[nextIdx], frac)
    val glowColor = lerp(glowPalette[idx], glowPalette[nextIdx], frac)

    val cleanName = nameInput.trim().filterNot(Char::isWhitespace)
    val canSave = cleanName.isNotEmpty()
    val submit = {
        if (canSave) {
            onSave(cleanName)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050507))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to topColor,
                        0.22f to midColor,
                        0.44f to deepColor,
                        0.62f to Color(0xFF0B0812),
                        1.00f to Color(0xFF050507)
                    ),
                    startY = 0f,
                    endY = size.height
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor,
                        midColor.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.56f, size.height * 0.14f),
                    radius = size.maxDimension * 0.52f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            // Top bar: bare X icon with no background
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onSkip
                        )
                ) {
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val strokeW = 2.dp.toPx()
                        drawLine(
                            color = Color.White,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color.White,
                            start = Offset(size.width, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(52.dp))

            // Streaming letter-fade reveal (no cursor, no jumping layout)
            Text(
                text = streamingText(fullTitle, titleStream.value, Color.White, softTailChars),
                fontSize = 33.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.defaultMinSize(minHeight = 82.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = streamingText(fullSubtitle, subtitleStream.value, Color(0xFFD8D2EE), softTailChars),
                fontSize = 16.sp,
                lineHeight = 23.sp,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            )

            Spacer(modifier = Modifier.height(34.dp))

            AnimatedVisibility(
                visible = showForm,
                enter = fadeIn(animationSpec = tween(380))
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0x99121218))
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (nameInput.isEmpty()) {
                            Text(
                                text = "One name",
                                color = Color(0xFF9C97B0),
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = nameInput,
                            onValueChange = { updated ->
                                nameInput = updated.filterNot(Char::isWhitespace)
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(Color(0xFFC5A8FF)),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (canSave) Color.White else Color(0x24FFFFFF))
                            .clickable(enabled = canSave, onClick = submit)
                    ) {
                        Text(
                            text = "Continue",
                            color = if (canSave) Color(0xFF0B0A10) else Color(0xFF8C889C),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Skip button at the bottom with no background
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSkip
                    )
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "Skip",
                    color = Color(0xFFB8B3CC),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

private fun streamingText(
    text: String,
    streamCursor: Float,
    baseColor: Color,
    tailChars: Float
) = buildAnnotatedString {
    for (i in text.indices) {
        val alpha = ((streamCursor - i) / tailChars).coerceIn(0f, 1f)
        withStyle(SpanStyle(color = baseColor.copy(alpha = baseColor.alpha * alpha))) {
            append(text[i])
        }
    }
}

private fun timeOfDayGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
}

private fun formatTimestamp(millis: Long): String {
    return TimeFormatter.formatSmartTimestamp(millis)
}
