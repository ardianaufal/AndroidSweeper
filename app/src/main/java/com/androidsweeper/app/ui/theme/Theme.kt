package com.androidsweeper.app.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object OledTokens {
    val PureBlack = Color(0xFF000000)
    val CardSurface = Color(0xFF0C0C0F)
    val CardSurfaceElevated = Color(0xFF141419)
    val CardSurfaceHigh = Color(0xFF1C1C23)
    val HairlineBorder = Color(0xFF23232C)
    val SubtleDivider = Color(0xFF191920)
    val MutedText = Color(0xFF9E9EA8)
    val LiveGreen = Color(0xFF3DDC84)
}

private val FallbackOledDarkScheme = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF2A145E),
    primaryContainer = Color(0xFF3E2873),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF282235),
    secondaryContainer = Color(0xFF23202B),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFF8BE2C3),
    onTertiary = Color(0xFF003828),
    tertiaryContainer = Color(0xFF10382C),
    onTertiaryContainer = Color(0xFFA7F7DA),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF47000A),
    errorContainer = Color(0xFF5C1119),
    onErrorContainer = Color(0xFFFFDAD8),
    background = OledTokens.PureBlack,
    onBackground = Color(0xFFF4F4F8),
    surface = OledTokens.PureBlack,
    onSurface = Color(0xFFF4F4F8),
    surfaceVariant = OledTokens.CardSurfaceElevated,
    onSurfaceVariant = Color(0xFFA4A4B0),
    outline = OledTokens.HairlineBorder,
    outlineVariant = OledTokens.SubtleDivider,
    surfaceContainerLowest = OledTokens.PureBlack,
    surfaceContainerLow = OledTokens.CardSurface,
    surfaceContainer = OledTokens.CardSurfaceElevated,
    surfaceContainerHigh = OledTokens.CardSurfaceHigh,
    surfaceContainerHighest = Color(0xFF24242C)
)

private val SweeperTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun AndroidSweeperTheme(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseScheme: ColorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        FallbackOledDarkScheme
    }

    // Anchor root background and surfaces strictly to pure #000000 AMOLED black
    // while retaining Material You dynamic primary/secondary/tertiary/error accents
    val pureBlackMaterialYouScheme = baseScheme.copy(
        background = OledTokens.PureBlack,
        surface = OledTokens.PureBlack,
        surfaceContainerLowest = OledTokens.PureBlack,
        surfaceContainerLow = OledTokens.CardSurface,
        surfaceContainer = OledTokens.CardSurfaceElevated,
        surfaceContainerHigh = OledTokens.CardSurfaceHigh,
        surfaceContainerHighest = Color(0xFF24242C),
        surfaceVariant = OledTokens.CardSurfaceElevated,
        outlineVariant = OledTokens.HairlineBorder
    )

    MaterialTheme(
        colorScheme = pureBlackMaterialYouScheme,
        typography = SweeperTypography,
        content = content
    )
}
