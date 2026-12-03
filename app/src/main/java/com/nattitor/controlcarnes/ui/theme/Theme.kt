package com.nattitor.controlcarnes.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val MeatRed = Color(0xFF8B1E1E)
val MeatRedDark = Color(0xFF5F1111)
val MeatRedSoft = Color(0xFFFEE2E2)
val SteelBlue = Color(0xFF1E3A5F)
val SteelBlueSoft = Color(0xFFE0F2FE)
val NetGreen = Color(0xFF065F46)
val NetGreenSoft = Color(0xFFD1FAE5)
val WarningAmber = Color(0xFFB45309)
val WarningAmberSoft = Color(0xFFFEF3C7)
val DangerRed = Color(0xFFB91C1C)
val DangerRedSoft = Color(0xFFFEE2E2)
val NeutralBg = Color(0xFFF3F4F6)
val CardWhite = Color(0xFFFFFFFF)
val BorderGray = Color(0xFFD1D5DB)
val TextPrimary = Color(0xFF111827)
val TextSecondary = Color(0xFF4B5563)

private val AppColorScheme = lightColorScheme(
    primary = MeatRed,
    onPrimary = Color.White,
    primaryContainer = MeatRedSoft,
    onPrimaryContainer = MeatRedDark,
    secondary = SteelBlue,
    onSecondary = Color.White,
    secondaryContainer = SteelBlueSoft,
    onSecondaryContainer = Color(0xFF0C2340),
    tertiary = NetGreen,
    onTertiary = Color.White,
    tertiaryContainer = NetGreenSoft,
    onTertiaryContainer = Color(0xFF064E3B),
    background = NeutralBg,
    onBackground = TextPrimary,
    surface = CardWhite,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFE5E7EB),
    onSurfaceVariant = TextSecondary,
    outline = BorderGray,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerRedSoft,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val AppTypography = Typography(
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    )
)

@Composable
fun ControlCarnesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = AppTypography,
        content = content
    )
}
