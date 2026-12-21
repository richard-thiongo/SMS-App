package com.sms.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sms.app.data.SmsPreferences
import com.sms.app.model.HomeTab
import com.sms.app.ui.theme.GlassTextMuted
import com.sms.app.ui.theme.GlassTextPrimary
import com.sms.app.ui.theme.GlassTextSecondary
import com.sms.app.ui.theme.PrimaryRedAccentText
import com.sms.app.ui.theme.PrimaryRedBorder
import com.sms.app.ui.theme.PrimaryRedFill
import com.sms.app.ui.theme.PrimaryRedTint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Containerless stretchy segmented filter bar synced continuously with HorizontalPager offset.
 * Only the active pill floats and stretches between SIM 1, SIM 2, and Archived directly over main_bg.
 */
@Composable
fun StretchyFilterBar(
    tabs: List<HomeTab>,
    pagePosition: Float,
    unreadCounts: Map<HomeTab, Int>,
    onTabClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val count = tabs.size.coerceAtLeast(1)
    val clampedPos = pagePosition.coerceIn(0f, (count - 1).toFloat())
    val base = floor(clampedPos).toInt().coerceIn(0, count - 1)
    val next = (base + 1).coerceAtMost(count - 1)
    val t = clampedPos - base

    val leftUnits = if (base == next) base.toFloat() else base + (t * t)
    val rightUnits = if (base == next) (base + 1).toFloat() else (base + 1) + (1f - (1f - t) * (1f - t))

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
    ) {
        val density = LocalDensity.current
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val slotWidthPx = totalWidthPx / count
        val pillStartPx = leftUnits * slotWidthPx
        val pillWidthPx = ((rightUnits - leftUnits) * slotWidthPx).coerceAtLeast(slotWidthPx * 0.9f)
        val pillWidthDp = with(density) { pillWidthPx.toDp() }

        // Floating stretchy active glass pill (no outer container around the bar)
        GlassSurface(
            shape = RoundedCornerShape(50),
            tintColor = PrimaryRedTint,
            borderBrush = Brush.linearGradient(
                listOf(PrimaryRedBorder, Color.White.copy(alpha = 0.25f))
            ),
            modifier = Modifier
                .offset { IntOffset(pillStartPx.roundToInt(), 0) }
                .width(pillWidthDp)
                .fillMaxHeight()
        ) {}

        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEachIndexed { index, tab ->
                val isActive = kotlin.math.abs(clampedPos - index) < 0.5f
                val unread = unreadCounts[tab] ?: 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onTabClick(index) }
                        )
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = tab.label,
                        color = if (isActive) Color.White else Color(0xFFE4ECE6),
                        style = TextStyle(
                            fontSize = 13.5.sp,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                            shadow = Shadow(
                                color = Color(0x99000000),
                                offset = Offset(0f, 1f),
                                blurRadius = 4f
                            )
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (unread > 0) {
                        val badgeSize = if (unread >= 10) 22.dp else 19.dp
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .size(badgeSize)
                                .clip(CircleShape)
                                .background(PrimaryRedFill)
                        ) {
                            Text(
                                text = if (unread > 99) "99" else unread.toString(),
                                color = Color.White,
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Center,
                                        trim = LineHeightStyle.Trim.Both
                                    )
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Side selection box with a tick inside for multi-select mode.
 */
@Composable
fun SelectionCheckBox(
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(22.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) PrimaryRedFill else Color(0x33000000))
            .border(
                width = 1.25.dp,
                color = if (selected) PrimaryRedBorder else Color.White.copy(alpha = 0.45f),
                shape = RoundedCornerShape(7.dp)
            )
    ) {
        if (selected) {
            Canvas(modifier = Modifier.size(13.dp)) {
                val w = size.width
                val h = size.height
                val check = Path().apply {
                    moveTo(w * 0.16f, h * 0.52f)
                    lineTo(w * 0.40f, h * 0.76f)
                    lineTo(w * 0.86f, h * 0.24f)
                }
                drawPath(
                    path = check,
                    color = Color.White,
                    style = Stroke(width = w * 0.17f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

enum class PanelActionIcon {
    SELECT,
    PIN,
    ARCHIVE,
    MARK_READ,
    UNBLUR,
    COPY,
    RESEND,
    SPAM,
    DELETE,
    CLOSE
}

@Immutable
data class IconRailAction(
    val icon: PanelActionIcon,
    val isDestructive: Boolean = false,
    val isHighlighted: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Vertical icon-only floating action rail anchored on the right side of the screen
 * during long-press selection.
 */
@Composable
fun VerticalIconActionRail(
    actions: List<IconRailAction>,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(end = 2.dp)
    ) {
        actions.forEach { action ->
            val iconColor = when {
                action.isDestructive -> PrimaryRedAccentText
                action.isHighlighted -> Color.White
                else -> GlassTextPrimary
            }
            val tint = when {
                action.isDestructive -> Color(0x47FF0000)
                action.isHighlighted -> PrimaryRedTint
                else -> Color(0x8A121313)
            }
            val border = when {
                action.isDestructive || action.isHighlighted -> Brush.linearGradient(
                    listOf(PrimaryRedBorder, Color.White.copy(alpha = 0.30f))
                )
                else -> Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.10f))
                )
            }

            GlassSurface(
                shape = CircleShape,
                tintColor = tint,
                borderBrush = border,
                modifier = Modifier
                    .size(44.dp)
                    .clickable(onClick = action.onClick)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ActionGlyph(
                        icon = action.icon,
                        color = iconColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Immutable
data class PanelActionItem(
    val label: String,
    val icon: PanelActionIcon,
    val badge: String? = null,
    val isDestructive: Boolean = false,
    val isHighlighted: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Floating glass menu panel styled after the reference dropdown card:
 * rounded outer frosted panel, optional highlighted top item, clean icon+label rows,
 * and a horizontal divider separating secondary/destructive actions.
 */
@Composable
fun FloatingActionPanel(
    title: String?,
    primaryActions: List<PanelActionItem>,
    secondaryActions: List<PanelActionItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 36.dp)
    ) {
        GlassSurface(
            shape = RoundedCornerShape(24.dp),
            tintColor = Color(0xC4141515),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.34f),
                    Color.White.copy(alpha = 0.10f)
                )
            ),
            modifier = Modifier
                .widthIn(min = 240.dp, max = 310.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        color = GlassTextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                primaryActions.forEach { action ->
                    ActionPanelRow(action = action)
                }

                if (secondaryActions.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.14f))
                    )

                    secondaryActions.forEach { action ->
                        ActionPanelRow(action = action)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionPanelRow(action: PanelActionItem) {
    val rowBg = when {
        action.isHighlighted -> Color.White.copy(alpha = 0.13f)
        else -> Color.Transparent
    }
    val contentColor = when {
        action.isDestructive -> PrimaryRedAccentText
        else -> GlassTextPrimary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .clickable(onClick = action.onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        ActionGlyph(
            icon = action.icon,
            color = contentColor,
            modifier = Modifier.size(18.dp)
        )

        Text(
            text = action.label,
            color = contentColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )

        if (!action.badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(PrimaryRedTint)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = action.badge,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ActionGlyph(
    icon: PanelActionIcon,
    color: Color,
    modifier: Modifier = Modifier
) {
    when (icon) {
        PanelActionIcon.PIN -> PinIcon(color = color, modifier = modifier)
        PanelActionIcon.SELECT -> Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.14f, h * 0.14f),
                size = Size(w * 0.72f, h * 0.72f),
                cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
                style = stroke
            )
            val check = Path().apply {
                moveTo(w * 0.30f, h * 0.52f)
                lineTo(w * 0.44f, h * 0.66f)
                lineTo(w * 0.72f, h * 0.36f)
            }
            drawPath(check, color = color, style = stroke)
        }
        PanelActionIcon.ARCHIVE -> Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.12f, h * 0.18f),
                size = Size(w * 0.76f, h * 0.22f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                style = stroke
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.18f, h * 0.40f),
                size = Size(w * 0.64f, h * 0.44f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                style = stroke
            )
            drawLine(
                color = color,
                start = Offset(w * 0.40f, h * 0.58f),
                end = Offset(w * 0.60f, h * 0.58f),
                strokeWidth = w * 0.11f,
                cap = StrokeCap.Round
            )
        }
        PanelActionIcon.MARK_READ -> Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val check = Path().apply {
                moveTo(w * 0.16f, h * 0.52f)
                lineTo(w * 0.38f, h * 0.74f)
                lineTo(w * 0.84f, h * 0.26f)
            }
            drawPath(check, color = color, style = stroke)
        }
        PanelActionIcon.UNBLUR -> Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val eye = Path().apply {
                moveTo(w * 0.10f, h * 0.50f)
                cubicTo(w * 0.28f, h * 0.22f, w * 0.72f, h * 0.22f, w * 0.90f, h * 0.50f)
                cubicTo(w * 0.72f, h * 0.78f, w * 0.28f, h * 0.78f, w * 0.10f, h * 0.50f)
                close()
            }
            drawPath(eye, color = color, style = stroke)
            drawCircle(color = color, radius = w * 0.13f, center = Offset(w * 0.50f, h * 0.50f))
        }
        PanelActionIcon.COPY -> Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.34f, h * 0.14f),
                size = Size(w * 0.52f, h * 0.56f),
                cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                style = stroke
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.14f, h * 0.32f),
                size = Size(w * 0.52f, h * 0.56f),
                cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                style = stroke
            )
        }
        PanelActionIcon.SPAM -> Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(
                color = color,
                radius = w * 0.38f,
                center = Offset(w * 0.50f, h * 0.50f),
                style = stroke
            )
            drawLine(
                color = color,
                start = Offset(w * 0.24f, h * 0.76f),
                end = Offset(w * 0.76f, h * 0.24f),
                strokeWidth = w * 0.11f,
                cap = StrokeCap.Round
            )
        }
        PanelActionIcon.DELETE -> Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawLine(
                color = color,
                start = Offset(w * 0.20f, h * 0.28f),
                end = Offset(w * 0.80f, h * 0.28f),
                strokeWidth = w * 0.11f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(w * 0.38f, h * 0.16f),
                end = Offset(w * 0.62f, h * 0.16f),
                strokeWidth = w * 0.11f,
                cap = StrokeCap.Round
            )
            val body = Path().apply {
                moveTo(w * 0.28f, h * 0.28f)
                lineTo(w * 0.32f, h * 0.84f)
                lineTo(w * 0.68f, h * 0.84f)
                lineTo(w * 0.72f, h * 0.28f)
            }
            drawPath(body, color = color, style = stroke)
        }
        PanelActionIcon.RESEND -> Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawArc(
                color = color,
                startAngle = -35f,
                sweepAngle = 285f,
                useCenter = false,
                topLeft = Offset(w * 0.16f, h * 0.16f),
                size = Size(w * 0.68f, h * 0.68f),
                style = stroke
            )
            val arrow = Path().apply {
                moveTo(w * 0.72f, h * 0.14f)
                lineTo(w * 0.84f, h * 0.34f)
                lineTo(w * 0.62f, h * 0.36f)
            }
            drawPath(arrow, color = color, style = stroke)
        }
        PanelActionIcon.CLOSE -> Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val strokeWidth = w * 0.12f
            drawLine(
                color = color,
                start = Offset(w * 0.24f, h * 0.24f),
                end = Offset(w * 0.76f, h * 0.76f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(w * 0.76f, h * 0.24f),
                end = Offset(w * 0.24f, h * 0.76f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Curved rotary arc ruler matching the reference dial screenshot for dragging text size.
 */
@Composable
fun CurvedTextSizeDial(
    textSizeSp: Float,
    onTextSizeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentSize by rememberUpdatedState(textSizeSp)
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumulator -= dragAmount
                        val stepPx = 14f
                        if (kotlin.math.abs(dragAccumulator) >= stepPx) {
                            val deltaSp = (dragAccumulator / stepPx) * 0.5f
                            dragAccumulator %= stepPx
                            onTextSizeChange(
                                (currentSize + deltaSp).coerceIn(
                                    SmsPreferences.MIN_TEXT_SIZE_SP,
                                    SmsPreferences.MAX_TEXT_SIZE_SP
                                )
                            )
                        }
                    }
                )
            }
    ) {
        Text(
            text = "${textSizeSp.roundToInt()}",
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .padding(top = 8.dp)
        ) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h * 1.42f)
            val outerR = h * 1.24f
            val innerR = h * 0.94f

            val minSp = SmsPreferences.MIN_TEXT_SIZE_SP
            val maxSp = SmsPreferences.MAX_TEXT_SIZE_SP
            val normalized = (textSizeSp - minSp) / (maxSp - minSp)

            val totalTicks = 35
            val spreadDeg = 104f
            val stepDeg = spreadDeg / (totalTicks - 1)
            val phaseOffsetDeg = (normalized * 36f) % stepDeg

            for (i in -2 until totalTicks + 2) {
                val angleFromTopDeg = -spreadDeg / 2f + i * stepDeg - phaseOffsetDeg
                if (angleFromTopDeg < -spreadDeg / 2f || angleFromTopDeg > spreadDeg / 2f) continue

                val rad = Math.toRadians((angleFromTopDeg - 90f).toDouble())
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()

                val edgeFade = (1f - kotlin.math.abs(angleFromTopDeg) / (spreadDeg / 2f))
                    .coerceIn(0.08f, 1f)

                val tickColor = if (angleFromTopDeg < 0f) {
                    Color(0xFF7B93B8).copy(alpha = 0.72f * edgeFade)
                } else {
                    Color(0xFFB39D66).copy(alpha = 0.72f * edgeFade)
                }

                val start = Offset(center.x + innerR * cosA, center.y + innerR * sinA)
                val end = Offset(center.x + outerR * cosA, center.y + outerR * sinA)
                drawLine(
                    color = tickColor,
                    start = start,
                    end = end,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            val indicatorAngle = (-38f + normalized * 76f)
            val indRad = Math.toRadians((indicatorAngle - 90f).toDouble())
            val indR = (innerR + outerR) * 0.45f
            val indPos = Offset(
                center.x + indR * cos(indRad).toFloat(),
                center.y + indR * sin(indRad).toFloat()
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = 3.dp.toPx(),
                center = indPos,
                style = Stroke(width = 1.5.dp.toPx())
            )

            drawLine(
                brush = Brush.verticalGradient(
                    listOf(Color.White, Color.White.copy(alpha = 0.15f))
                ),
                start = Offset(w / 2f, h * 0.04f),
                end = Offset(w / 2f, h * 0.96f),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Text(
            text = "Drag dial or pinch in chat",
            color = GlassTextMuted,
            fontSize = 11.sp
        )
    }
}

/**
 * Pin icon with NO background, shown beside pinned rows.
 */
@Composable
fun PinIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val head = Path().apply {
            moveTo(w * 0.34f, h * 0.16f)
            lineTo(w * 0.66f, h * 0.16f)
            lineTo(w * 0.62f, h * 0.44f)
            lineTo(w * 0.76f, h * 0.56f)
            lineTo(w * 0.24f, h * 0.56f)
            lineTo(w * 0.38f, h * 0.44f)
            close()
        }
        drawPath(path = head, color = color, style = stroke)
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.56f),
            end = Offset(w * 0.50f, h * 0.88f),
            strokeWidth = w * 0.12f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun SettingsIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val strokeWidth = size.minDimension * 0.10f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawCircle(
            color = color,
            radius = size.minDimension * 0.16f,
            center = Offset(cx, cy),
            style = stroke
        )
        drawCircle(
            color = color,
            radius = size.minDimension * 0.34f,
            center = Offset(cx, cy),
            style = stroke
        )

        val innerR = size.minDimension * 0.35f
        val outerR = size.minDimension * 0.46f
        for (i in 0 until 8) {
            val angle = i * (PI / 4.0)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = color,
                start = Offset(cx + innerR * cosA, cy + innerR * sinA),
                end = Offset(cx + outerR * cosA, cy + outerR * sinA),
                strokeWidth = strokeWidth * 1.15f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun BackArrowIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(
            width = w * 0.11f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        val path = Path().apply {
            moveTo(w * 0.80f, h * 0.50f)
            lineTo(w * 0.20f, h * 0.50f)
            moveTo(w * 0.46f, h * 0.24f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.76f)
        }
        drawPath(path = path, color = color, style = stroke)
    }
}

@Composable
fun ChatPlusIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.085f
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        val bubble = Path().apply {
            moveTo(w * 0.22f, h * 0.16f)
            lineTo(w * 0.78f, h * 0.16f)
            cubicTo(w * 0.88f, h * 0.16f, w * 0.90f, h * 0.22f, w * 0.90f, h * 0.30f)
            lineTo(w * 0.90f, h * 0.64f)
            cubicTo(w * 0.90f, h * 0.72f, w * 0.86f, h * 0.76f, w * 0.76f, h * 0.76f)
            lineTo(w * 0.38f, h * 0.76f)
            lineTo(w * 0.18f, h * 0.90f)
            lineTo(w * 0.20f, h * 0.76f)
            cubicTo(w * 0.12f, h * 0.76f, w * 0.10f, h * 0.70f, w * 0.10f, h * 0.62f)
            lineTo(w * 0.10f, h * 0.30f)
            cubicTo(w * 0.10f, h * 0.20f, w * 0.14f, h * 0.16f, w * 0.22f, h * 0.16f)
            close()
        }
        drawPath(path = bubble, color = color, style = stroke)

        val plusPath = Path().apply {
            moveTo(w * 0.50f, h * 0.33f)
            lineTo(w * 0.50f, h * 0.59f)
            moveTo(w * 0.37f, h * 0.46f)
            lineTo(w * 0.63f, h * 0.46f)
        }
        drawPath(path = plusPath, color = color, style = stroke)
    }
}

@Composable
fun TelegramSendIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val plane = Path().apply {
            moveTo(w * 0.92f, h * 0.14f)
            lineTo(w * 0.08f, h * 0.48f)
            lineTo(w * 0.38f, h * 0.59f)
            lineTo(w * 0.78f, h * 0.28f)
            lineTo(w * 0.46f, h * 0.65f)
            lineTo(w * 0.74f, h * 0.86f)
            close()
        }
        drawPath(path = plane, color = color)

        val fold = Path().apply {
            moveTo(w * 0.38f, h * 0.59f)
            lineTo(w * 0.42f, h * 0.86f)
            lineTo(w * 0.54f, h * 0.71f)
            close()
        }
        drawPath(path = fold, color = color.copy(alpha = 0.78f))
    }
}

@Composable
fun SplashChatGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bubble = Path().apply {
            moveTo(w * 0.22f, h * 0.18f)
            lineTo(w * 0.78f, h * 0.18f)
            cubicTo(w * 0.90f, h * 0.18f, w * 0.92f, h * 0.26f, w * 0.92f, h * 0.36f)
            lineTo(w * 0.92f, h * 0.62f)
            cubicTo(w * 0.92f, h * 0.72f, w * 0.88f, h * 0.78f, w * 0.78f, h * 0.78f)
            lineTo(w * 0.40f, h * 0.78f)
            lineTo(w * 0.16f, h * 0.92f)
            lineTo(w * 0.20f, h * 0.78f)
            cubicTo(w * 0.10f, h * 0.78f, w * 0.08f, h * 0.70f, w * 0.08f, h * 0.60f)
            lineTo(w * 0.08f, h * 0.36f)
            cubicTo(w * 0.08f, h * 0.24f, w * 0.12f, h * 0.18f, w * 0.22f, h * 0.18f)
            close()
        }
        drawPath(path = bubble, color = color)
    }
}

@Composable
fun SimpleSplashScreen(
    modifier: Modifier = Modifier
) {
    val pulse = remember { Animatable(0.45f) }
    LaunchedEffect(Unit) {
        while (true) {
            pulse.animateTo(1f, tween(750))
            pulse.animateTo(0.45f, tween(750))
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xB8050505))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(PrimaryRedFill.copy(alpha = 0.28f + 0.34f * pulse.value))
            ) {
                SplashChatGlyph(
                    color = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = "SMS",
                color = GlassTextPrimary.copy(alpha = 0.7f + 0.3f * pulse.value),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.sp
            )
        }
    }
}
