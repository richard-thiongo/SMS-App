package com.sms.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PrimaryRed = Color(0xFFFF0000)
val PrimaryRedFill = Color(0x9EFF0000)
val PrimaryRedSoft = Color(0x88FF0000)
val PrimaryRedBorder = Color(0xADFF0000)
val PrimaryRedAccentText = Color(0xFFFF5A5A)
val PrimaryRedTint = Color(0x2EFF0000)
val SimOneAccent = Color(0x9EFF0000)
val SimTwoAccent = Color(0xFFD6E4E5)
val GlassTextPrimary = Color(0xFFF5F7F5)
val GlassTextSecondary = Color(0xFFB8C4BA)
val GlassTextMuted = Color(0xFF8A998E)

private val SmsColorScheme = darkColorScheme(
    primary = PrimaryRedFill,
    onPrimary = Color.White,
    secondary = SimTwoAccent,
    onSecondary = Color(0xFF0E1410),
    background = Color.Transparent,
    surface = Color.Transparent,
    onBackground = GlassTextPrimary,
    onSurface = GlassTextPrimary
)

@Composable
fun SmsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SmsColorScheme,
        content = content
    )
}
