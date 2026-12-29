package com.starparty.app.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class StarPartyColors(
    val isDark: Boolean,
    val headerStart: Color,
    val headerEnd: Color,
    val cardStart: Color,
    val cardEnd: Color,
    val glassBorder: Color,
    val divider: Color,
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val chatBg: Color,
    val handleText: Color,
)

val LocalStarPartyColors = staticCompositionLocalOf {
    StarPartyColors(
        isDark = true,
        headerStart = NavyAbyss,
        headerEnd = NavyElevated,
        cardStart = NavyElevated,
        cardEnd = NavySurface,
        glassBorder = GlassBorderDark,
        divider = Color(0xFF1F355C),
        outgoingBubble = Color(0xFF124680),
        incomingBubble = NavySurface,
        chatBg = NavyDeep,
        handleText = GlowBlue,
    )
}

private val DarkScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF103766),
    onPrimaryContainer = SkySoft,
    secondary = ElectricCyan,
    onSecondary = Color(0xFF001A26),
    secondaryContainer = Color(0xFF0C3B52),
    onSecondaryContainer = SkySoft,
    background = NavyAbyss,
    onBackground = DarkTextPrimary,
    surface = NavyDeep,
    onSurface = DarkTextPrimary,
    surfaceVariant = NavySurface,
    onSurfaceVariant = DarkTextSecondary,
    outline = NavyBorder,
    error = LiveRed,
)

private val LightScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = NavyDeep,
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = Color(0xFFE7EEF8),
    onSurfaceVariant = LightTextSecondary,
    outline = LightDivider,
    error = Color(0xFFDC2626),
)

@Composable
fun StarPartyTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val ext = if (darkTheme) {
        StarPartyColors(
            isDark = true,
            headerStart = NavyAbyss,
            headerEnd = NavyElevated,
            cardStart = Color(0xFF15294C),
            cardEnd = Color(0xFF0D1B33),
            glassBorder = GlassBorderDark,
            divider = Color(0xFF1D3358),
            outgoingBubble = Color(0xFF154C8A),
            incomingBubble = Color(0xFF122340),
            chatBg = NavyAbyss,
            handleText = GlowBlue,
        )
    } else {
        StarPartyColors(
            isDark = false,
            headerStart = NavyDeep,
            headerEnd = ElectricBlue,
            cardStart = Color(0xFFFFFFFF),
            cardEnd = Color(0xFFEEF4FC),
            glassBorder = GlassBorderLight,
            divider = LightDivider,
            outgoingBubble = Color(0xFFDCEEFF),
            incomingBubble = Color(0xFFFFFFFF),
            chatBg = Color(0xFFECF2FA),
            handleText = ElectricBlue,
        )
    }

    CompositionLocalProvider(LocalStarPartyColors provides ext) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = StarPartyTypography,
            content = content,
        )
    }
}
