package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class TradeGuardExtendedColors(
    val profit: Color,
    val profitContainer: Color,
    val onProfitContainer: Color,
    val loss: Color,
    val lossContainer: Color,
    val onLossContainer: Color,
    val caution: Color,
    val cautionContainer: Color,
    val onCautionContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val heroBorder: Color,
    val gold: Color,
    val goldContainer: Color,
    val onGoldContainer: Color
)

private val RoyalNavyExtendedColors = TradeGuardExtendedColors(
    profit = EmeraldProfit,
    profitContainer = EmeraldProfitContainer,
    onProfitContainer = OnEmeraldProfitContainer,
    loss = CrimsonLoss,
    lossContainer = CrimsonLossContainer,
    onLossContainer = OnCrimsonLossContainer,
    caution = RoyalGoldAccent,
    cautionContainer = RoyalGoldContainer,
    onCautionContainer = OnRoyalGoldContainer,
    info = SkyInfo,
    infoContainer = SkyInfoContainer,
    heroStart = Color(0xFF0C2245),
    heroMid = Color(0xFF15376D),
    heroEnd = Color(0xFF0E2954),
    heroBorder = Color(0xFF2B5699),
    gold = RoyalGoldAccent,
    goldContainer = RoyalGoldContainer,
    onGoldContainer = OnRoyalGoldContainer
)

private val LightExtendedColors = TradeGuardExtendedColors(
    profit = Color(0xFF059669),
    profitContainer = Color(0xFFD1FAE5),
    onProfitContainer = Color(0xFF064E3B),
    loss = Color(0xFFDC2626),
    lossContainer = Color(0xFFFEE2E2),
    onLossContainer = Color(0xFF7F1D1D),
    caution = Color(0xFFD97706),
    cautionContainer = Color(0xFFFEF3C7),
    onCautionContainer = Color(0xFF78350F),
    info = Color(0xFF0284C7),
    infoContainer = Color(0xFFE0F2FE),
    heroStart = Color(0xFF0B1F3F),
    heroMid = Color(0xFF15376D),
    heroEnd = Color(0xFF0E2954),
    heroBorder = Color(0xFF2B5699),
    gold = Color(0xFFD97706),
    goldContainer = Color(0xFFFEF3C7),
    onGoldContainer = Color(0xFF78350F)
)

val LocalTradeGuardColors = staticCompositionLocalOf { RoyalNavyExtendedColors }

private val RoyalNavyColorScheme = darkColorScheme(
    primary = RoyalAzurePrimary,
    onPrimary = Color(0xFF041833),
    primaryContainer = RoyalAzureContainer,
    onPrimaryContainer = OnRoyalAzureContainer,
    secondary = EmeraldProfit,
    onSecondary = Color(0xFF03281D),
    secondaryContainer = EmeraldProfitContainer,
    onSecondaryContainer = OnEmeraldProfitContainer,
    tertiary = RoyalGoldAccent,
    onTertiary = Color(0xFF2E1E00),
    tertiaryContainer = RoyalGoldContainer,
    onTertiaryContainer = OnRoyalGoldContainer,
    error = CrimsonLoss,
    onError = Color(0xFF450A0A),
    errorContainer = CrimsonLossContainer,
    onErrorContainer = OnCrimsonLossContainer,
    background = RoyalNavyBg,
    onBackground = NavyTextPrimary,
    surface = RoyalNavySurface,
    onSurface = NavyTextPrimary,
    surfaceVariant = RoyalNavySurfaceVariant,
    onSurfaceVariant = NavyTextSecondary,
    surfaceContainerLow = RoyalNavyBar,
    surfaceContainer = RoyalNavySurfaceVariant,
    surfaceContainerHigh = RoyalNavySurfaceHigh,
    outline = RoyalNavyBorder,
    outlineVariant = RoyalNavyBorder
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0F2E5A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4F7),
    onPrimaryContainer = Color(0xFF0A1D3B),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = AlabasterBackground,
    onBackground = TextPrimaryLight,
    surface = AlabasterSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = AlabasterSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = AlabasterSurface,
    surfaceContainer = AlabasterSurfaceVariant,
    surfaceContainerHigh = Color(0xFFDCE5F2),
    outline = AlabasterOutline,
    outlineVariant = AlabasterOutline
)

private val TradeGuardShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TradeGuardTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RoyalNavyColorScheme else LightColorScheme
    val extended = if (darkTheme) RoyalNavyExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalTradeGuardColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TradeGuardTypography,
            shapes = TradeGuardShapes,
            content = content
        )
    }
}
