package com.moneytracker.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.R
import com.moneytracker.app.data.ThemeMode

/** Brand palette: warm, earthy and playful. */
object Vibe {
    val Coral = Color(0xFFEE6A4D)
    val CoralDeep = Color(0xFFD9502F)
    val Forest = Color(0xFF3E5E4D)
    val ForestDeep = Color(0xFF2C4639)
    val Pink = Color(0xFFF0A6CF)
    val Cobalt = Color(0xFF2F4E8C)
    val CobaltDeep = Color(0xFF223A6B)
    val Sun = Color(0xFFF7C548)
    val Sky = Color(0xFF9CC3FF)
    val Clay = Color(0xFFC4553A)
    val Ink = Color(0xFF19191B)
    val InkSoft = Color(0xFF242427)
    val Cream = Color(0xFFF6F1E9)
    val OnDark = Color(0xFFF4F0EA)
}

/** Headlines use a soft editorial serif; numbers stay in the clean sans for readability. */
val SerifFamily = FontFamily(
    Font(R.font.instrument_serif_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic),
)

private val LightColors = lightColorScheme(
    primary = Vibe.Coral,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBD1),
    onPrimaryContainer = Color(0xFF3B0A00),
    secondary = Vibe.Forest,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5E8DC),
    onSecondaryContainer = Color(0xFF0F2018),
    tertiary = Vibe.Cobalt,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCE4FF),
    onTertiaryContainer = Color(0xFF0B1A3D),
    error = Color(0xFFBA1A1A),
    background = Vibe.Cream,
    onBackground = Color(0xFF1E1D1B),
    surface = Vibe.Cream,
    onSurface = Color(0xFF1E1D1B),
    surfaceVariant = Color(0xFFEAE2D6),
    onSurfaceVariant = Color(0xFF5F5A53),
    outline = Color(0xFF8C857B),
    outlineVariant = Color(0xFFE3DACC),
    inverseSurface = Vibe.Ink,
    inverseOnSurface = Vibe.OnDark,
    inversePrimary = Color(0xFFFF9C82),
    surfaceTint = Vibe.Coral,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFCF7),
    surfaceContainer = Color(0xFFF1EBE1),
    surfaceContainerHigh = Color(0xFFECE5D9),
    surfaceContainerHighest = Color(0xFFE5DDCF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF7C5E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5C2417),
    onPrimaryContainer = Color(0xFFFFDBD1),
    secondary = Color(0xFF9FCBB1),
    onSecondary = Color(0xFF0F2018),
    secondaryContainer = Vibe.Forest,
    onSecondaryContainer = Color(0xFFE3F1E8),
    tertiary = Vibe.Sky,
    onTertiary = Color(0xFF0B1A3D),
    tertiaryContainer = Vibe.Cobalt,
    onTertiaryContainer = Color(0xFFDCE4FF),
    error = Color(0xFFFFB4AB),
    background = Vibe.Ink,
    onBackground = Vibe.OnDark,
    surface = Vibe.Ink,
    onSurface = Vibe.OnDark,
    surfaceVariant = Color(0xFF34343A),
    onSurfaceVariant = Color(0xFFAAA6A0),
    outline = Color(0xFF77736D),
    outlineVariant = Color(0xFF34343A),
    inverseSurface = Vibe.OnDark,
    inverseOnSurface = Vibe.Ink,
    inversePrimary = Vibe.CoralDeep,
    surfaceTint = Vibe.Coral,
    surfaceContainerLowest = Color(0xFF121214),
    surfaceContainerLow = Color(0xFF222225),
    surfaceContainer = Color(0xFF27272B),
    surfaceContainerHigh = Color(0xFF2E2E33),
    surfaceContainerHighest = Color(0xFF37373C),
)

private val base = Typography()
private val AppTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = SerifFamily),
    displayMedium = base.displayMedium.copy(fontFamily = SerifFamily),
    displaySmall = base.displaySmall.copy(fontFamily = SerifFamily),
    headlineLarge = base.headlineLarge.copy(fontFamily = SerifFamily, fontSize = 34.sp, lineHeight = 38.sp),
    headlineMedium = base.headlineMedium.copy(fontFamily = SerifFamily, fontSize = 30.sp, lineHeight = 34.sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = SerifFamily, fontSize = 26.sp, lineHeight = 30.sp),
    titleLarge = base.titleLarge.copy(fontFamily = SerifFamily, fontSize = 28.sp, lineHeight = 32.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Immutable
data class MoneyColors(val income: Color, val expense: Color, val warning: Color, val dark: Boolean)

private val LightMoney = MoneyColors(income = Color(0xFF2E7D4F), expense = Color(0xFFC8452C), warning = Color(0xFFB07A00), dark = false)
private val DarkMoney = MoneyColors(income = Color(0xFF8BD3A6), expense = Color(0xFFFF8A70), warning = Color(0xFFF7C548), dark = true)

val LocalMoneyColors = staticCompositionLocalOf { LightMoney }

@Composable
fun MoneyTrackerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    CompositionLocalProvider(LocalMoneyColors provides if (dark) DarkMoney else LightMoney) {
        MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
