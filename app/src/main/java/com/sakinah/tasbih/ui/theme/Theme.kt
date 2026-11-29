package com.sakinah.tasbih.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.sakinah.tasbih.data.ArabicFontStyle
import com.sakinah.tasbih.data.ThemeMode

private val ColorSand = Color(0xFFF0E7CE)

internal val LightColors = lightColorScheme(
    primary = Emerald,
    onPrimary = Color(0xFFFFFBF3),
    primaryContainer = Mint,
    onPrimaryContainer = DeepEmerald,
    secondary = Color(0xFF806123),
    onSecondary = Color(0xFFFFFBF3),
    secondaryContainer = ColorSand,
    onSecondaryContainer = Color(0xFF45391D),
    tertiary = Color(0xFF496B63),
    onTertiary = Color(0xFFFFFBF3),
    tertiaryContainer = Color(0xFFD6E8E1),
    onTertiaryContainer = Color(0xFF213E38),
    background = Sand,
    onBackground = Ink,
    surface = Color(0xFFF9F5EA),
    onSurface = Ink,
    surfaceVariant = Color(0xFFE9E7DE),
    onSurfaceVariant = SoftInk,
    outline = Color(0xFF9C874F),
    outlineVariant = Color(0xFFC5B68F),
    surfaceDim = Color(0xFFDDD9CF),
    surfaceBright = Color(0xFFF9F5EA),
    surfaceContainerLowest = Color(0xFFFFFDF8),
    surfaceContainerLow = Color(0xFFF9F5EA),
    surfaceContainer = Color(0xFFF4F1E9),
    surfaceContainerHigh = Color(0xFFEEECE4),
    surfaceContainerHighest = Color(0xFFE8E6DE),
)

internal val DarkColors = darkColorScheme(
    primary = NightMint,
    onPrimary = DeepEmerald,
    primaryContainer = Color(0xFF174D42),
    onPrimaryContainer = Mint,
    secondary = Color(0xFFD6B66C),
    onSecondary = Night,
    secondaryContainer = Color(0xFF443C27),
    onSecondaryContainer = Color(0xFFF4E4B8),
    tertiary = Color(0xFFB9CCC4),
    onTertiary = Night,
    tertiaryContainer = Color(0xFF294840),
    onTertiaryContainer = Color(0xFFD4E9E1),
    background = Night,
    onBackground = Color(0xFFE0E8E2),
    surface = NightSurface,
    onSurface = Color(0xFFE0E8E2),
    surfaceVariant = Color(0xFF2D423C),
    onSurfaceVariant = Color(0xFFB9CCC4),
    outline = Color(0xFF91A49E),
    outlineVariant = Color(0xFF40564F),
    surfaceDim = Color(0xFF081713),
    surfaceBright = Color(0xFF2B3E38),
    surfaceContainerLowest = Color(0xFF06110E),
    surfaceContainerLow = Color(0xFF0C1E19),
    surfaceContainer = Color(0xFF10251F),
    surfaceContainerHigh = Color(0xFF192F28),
    surfaceContainerHighest = Color(0xFF243A33),
)

private val SakinahShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun SakinahTheme(
    dynamicColor: Boolean,
    themeMode: ThemeMode,
    arabicFontStyle: ArabicFontStyle,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val context = LocalContext.current
    // Remembered: a new colour scheme or typography on every recomposition would redraw the
    // whole app, and the app's state changes with each count of the tasbih.
    val colorScheme = remember(dynamicColor, darkTheme, context) {
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme -> dynamicDarkColorScheme(context)
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
            darkTheme -> DarkColors
            else -> LightColors
        }
    }

    val brandColors = if (darkTheme) DarkSakinahBrandColors else LightSakinahBrandColors

    val typography = remember(arabicFontStyle) { sakinahTypography(arabicFontStyle) }
    val dhikrFont = remember(arabicFontStyle) { dhikrFontFor(arabicFontStyle) }
    CompositionLocalProvider(
        LocalDhikrFontFamily provides dhikrFont,
        LocalSakinahBrandColors provides brandColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = SakinahShapes,
        ) {
            // Covers unstyled Text calls too, so the selection truly applies everywhere.
            CompositionLocalProvider(LocalTextStyle provides typography.bodyLarge) {
                content()
            }
        }
    }
}
