package com.bzu.vpn.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object BzuColors {
    val Violet = Color(0xFF7C5CFF)
    val VioletDeep = Color(0xFF5B3CFF)
    val Cyan = Color(0xFF22D3EE)
    val Mint = Color(0xFF34D399)
    val Rose = Color(0xFFF43F5E)
    val Amber = Color(0xFFFBBF24)
    val Ink = Color(0xFF07060E)
    val Ink2 = Color(0xFF0D0B18)
    val Card = Color(0xFF151324)
    val CardHi = Color(0xFF1D1A30)
    val Stroke = Color(0xFF2A2740)
    val TextHi = Color(0xFFF5F3FF)
    val TextMid = Color(0xFFB8B4D0)
    val TextLo = Color(0xFF8A86A6)
}

private val AppColorScheme = darkColorScheme(
    primary = BzuColors.Violet,
    onPrimary = Color.White,
    primaryContainer = BzuColors.VioletDeep,
    onPrimaryContainer = Color.White,
    secondary = BzuColors.Cyan,
    onSecondary = Color(0xFF04141A),
    tertiary = BzuColors.Mint,
    onTertiary = Color(0xFF04140E),
    background = BzuColors.Ink,
    onBackground = BzuColors.TextHi,
    surface = BzuColors.Card,
    onSurface = BzuColors.TextHi,
    surfaceVariant = BzuColors.CardHi,
    onSurfaceVariant = BzuColors.TextMid,
    outline = BzuColors.Stroke,
    error = BzuColors.Rose,
    onError = Color.White,
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.4.sp,
    ),
)

@Composable
fun BzuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = AppTypography,
        content = content,
    )
}
