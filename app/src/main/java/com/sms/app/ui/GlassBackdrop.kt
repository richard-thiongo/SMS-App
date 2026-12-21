package com.sms.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sms.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
data class GlassBackdropState(
    val sharpBitmap: ImageBitmap? = null,
    val blurredBitmap: ImageBitmap? = null,
    val rootSize: IntSize = IntSize.Zero
)

val LocalGlassBackdrop = compositionLocalOf { GlassBackdropState() }

@Composable
fun GlassWallpaperRoot(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    val bitmaps by produceState<Pair<ImageBitmap?, ImageBitmap?>>(initialValue = null to null, context) {
        value = withContext(Dispatchers.Default) {
            loadMainBgAndBlurred(context)
        }
    }

    val backdropState = remember(bitmaps, rootSize) {
        GlassBackdropState(
            sharpBitmap = bitmaps.first,
            blurredBitmap = bitmaps.second,
            rootSize = rootSize
        )
    }

    CompositionLocalProvider(LocalGlassBackdrop provides backdropState) {
        Box(
            modifier = modifier.onGloballyPositioned { coords ->
                if (rootSize != coords.size) {
                    rootSize = coords.size
                }
            }
        ) {
            val sharp = bitmaps.first
            Canvas(modifier = Modifier.matchParentSize()) {
                if (sharp != null) {
                    val scale = max(
                        size.width / sharp.width.toFloat(),
                        size.height / sharp.height.toFloat()
                    )
                    val dstW = (sharp.width * scale).roundToInt()
                    val dstH = (sharp.height * scale).roundToInt()
                    val offsetX = ((size.width - dstW) / 2f).roundToInt()
                    val offsetY = ((size.height - dstH) / 2f).roundToInt()
                    drawImage(
                        image = sharp,
                        dstOffset = IntOffset(offsetX, offsetY),
                        dstSize = IntSize(dstW, dstH)
                    )
                    // Neutral contrast veil so floating homepage & chat text remains crisp over bright fern highlights
                    drawRect(color = Color(0x4A000000))
                } else {
                    drawRect(color = Color(0xFF050505))
                }
            }
            content()
        }
    }
}

/**
 * Standalone frosted-glass surface that renders a real-time backdrop-aligned blur
 * of main_bg directly underneath the component, without any enclosing container.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    tintColor: Color = Color(0x66111111),
    showBorder: Boolean = true,
    borderBrush: Brush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.30f),
            Color.White.copy(alpha = 0.08f)
        )
    ),
    content: @Composable BoxScope.() -> Unit
) {
    val backdrop = LocalGlassBackdrop.current
    var positionInRoot by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                positionInRoot = coords.positionInRoot()
            }
            .clip(shape)
            .drawBehind {
                val blurred = backdrop.blurredBitmap
                val rootW = backdrop.rootSize.width.toFloat()
                val rootH = backdrop.rootSize.height.toFloat()

                if (blurred != null && rootW > 0f && rootH > 0f) {
                    val scale = max(rootW / blurred.width.toFloat(), rootH / blurred.height.toFloat())
                    val dstW = (blurred.width * scale).roundToInt()
                    val dstH = (blurred.height * scale).roundToInt()
                    val rootOffsetX = (rootW - dstW) / 2f
                    val rootOffsetY = (rootH - dstH) / 2f

                    drawImage(
                        image = blurred,
                        dstOffset = IntOffset(
                            (rootOffsetX - positionInRoot.x).roundToInt(),
                            (rootOffsetY - positionInRoot.y).roundToInt()
                        ),
                        dstSize = IntSize(dstW, dstH)
                    )
                }

                // Smoked translucent glass body + specular top highlight sheen
                drawRect(color = tintColor)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.12f),
                            Color.White.copy(alpha = 0.02f),
                            Color.Black.copy(alpha = 0.10f)
                        )
                    )
                )
            }
            .then(
                if (showBorder) Modifier.border(width = 1.dp, brush = borderBrush, shape = shape)
                else Modifier
            ),
        content = content
    )
}

private fun loadMainBgAndBlurred(context: Context): Pair<ImageBitmap?, ImageBitmap?> {
    val sharpBmp = BitmapFactory.decodeResource(context.resources, R.drawable.main_bg)
        ?: return null to null

    val targetW = (sharpBmp.width / 5).coerceAtLeast(160)
    val targetH = (sharpBmp.height / 5).coerceAtLeast(240)
    val small = Bitmap.createScaledBitmap(sharpBmp, targetW, targetH, true)
    val blurredBmp = fastBoxBlur(small, radius = 14)
    if (small !== blurredBmp) {
        small.recycle()
    }
    return sharpBmp.asImageBitmap() to blurredBmp.asImageBitmap()
}

private fun fastBoxBlur(source: Bitmap, radius: Int): Bitmap {
    val w = source.width
    val h = source.height
    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)

    val temp = IntArray(w * h)
    repeat(2) {
        horizontalBlurPass(pixels, temp, w, h, radius)
        verticalBlurPass(temp, pixels, w, h, radius)
    }

    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}

private fun horizontalBlurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val window = r * 2 + 1
    for (y in 0 until h) {
        val rowOffset = y * w
        var sumR = 0
        var sumG = 0
        var sumB = 0
        for (i in -r..r) {
            val c = src[rowOffset + i.coerceIn(0, w - 1)]
            sumR += (c ushr 16) and 0xFF
            sumG += (c ushr 8) and 0xFF
            sumB += c and 0xFF
        }
        for (x in 0 until w) {
            dst[rowOffset + x] = (0xFF shl 24) or
                ((sumR / window) shl 16) or
                ((sumG / window) shl 8) or
                (sumB / window)

            val prevX = (x - r).coerceIn(0, w - 1)
            val nextX = (x + r + 1).coerceIn(0, w - 1)
            val prev = src[rowOffset + prevX]
            val next = src[rowOffset + nextX]
            sumR += ((next ushr 16) and 0xFF) - ((prev ushr 16) and 0xFF)
            sumG += ((next ushr 8) and 0xFF) - ((prev ushr 8) and 0xFF)
            sumB += (next and 0xFF) - (prev and 0xFF)
        }
    }
}

private fun verticalBlurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val window = r * 2 + 1
    for (x in 0 until w) {
        var sumR = 0
        var sumG = 0
        var sumB = 0
        for (i in -r..r) {
            val c = src[i.coerceIn(0, h - 1) * w + x]
            sumR += (c ushr 16) and 0xFF
            sumG += (c ushr 8) and 0xFF
            sumB += c and 0xFF
        }
        for (y in 0 until h) {
            dst[y * w + x] = (0xFF shl 24) or
                ((sumR / window) shl 16) or
                ((sumG / window) shl 8) or
                (sumB / window)

            val prevY = (y - r).coerceIn(0, h - 1)
            val nextY = (y + r + 1).coerceIn(0, h - 1)
            val prev = src[prevY * w + x]
            val next = src[nextY * w + x]
            sumR += ((next ushr 16) and 0xFF) - ((prev ushr 16) and 0xFF)
            sumG += ((next ushr 8) and 0xFF) - ((prev ushr 8) and 0xFF)
            sumB += (next and 0xFF) - (prev and 0xFF)
        }
    }
}
