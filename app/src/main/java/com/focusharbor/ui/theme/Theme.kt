package com.focusharbor.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.focusharbor.R
import java.util.Locale

@Immutable
data class FocusHarborColors(
    val isDark: Boolean,
    val primarySage: Color,
    val primaryForest: Color,
    val forestText: Color,
    val sageText: Color,
    val secondaryOlive: Color,
    val tertiaryMoss: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val elevatedSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val disabled: Color,
    val outline: Color,
    val clay: Color,
    val softSky: Color,
    val sand: Color,
    val glass: Color,
    val glassBorder: Color,
    val hill1: Color,
    val hill2: Color,
    val hill3: Color,
    val tree: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val info: Color,
    val waveAccentGreen: Color = FocusHarborPalette.WaveAccentGreen,
    val protectionOffGlyph: Color = FocusHarborPalette.ProtectionOffShieldGlyph,
    val protectionOffBackground: Color = FocusHarborPalette.ProtectionOffShieldBackground,
    /** Icon shown in the Home header top-right for the current appearance (light, dark or Dracula). */
    val themeHeaderIconRes: Int = R.drawable.ic_theme_header_light,
)

/**
 * Shared layout & surface tokens (`03_UI_Spec.md` §4 & §6, `prototype/parts/app.css`).
 *
 * Keeps the two frosted-glass surfaces strictly separate:
 * - Generic `.glass` (`app.css` L143): blur 18 dp, saturate 1.3f, radius 18 dp
 * - `.bottomnav` (`app.css` L321): blur 22 dp, saturate 1.5f, radius 18 dp (`bottomNavCornerRadius` kept swappable),
 *   1 dp `glassBorder`, shadow `0 12 30 rgba(30,45,35,.16)`
 */
@Immutable
data class FocusHarborMetrics(
    val glassCornerRadius: Dp = 18.dp,
    val glassBlurRadius: Dp = 18.dp,
    val glassSaturation: Float = 1.3f,
    val bottomNavCornerRadius: Dp = 18.dp,
    val bottomNavHeight: Dp = 66.dp,
    val bottomNavHorizontalMargin: Dp = 14.dp,
    val bottomNavBottomMargin: Dp = 20.dp,
    val bottomNavBlurRadius: Dp = 22.dp,
    val bottomNavSaturation: Float = 1.5f,
    val bottomNavBorderWidth: Dp = 1.dp,
    val bottomNavShadowElevation: Dp = 12.dp,
    val cardCornerRadius: Dp = 18.dp,
    val screenHorizontalPadding: Dp = 16.dp,
    val spacingUnit: Dp = 8.dp,
)

private val LightExtendedColors = FocusHarborColors(
    isDark = false,
    primarySage = FocusHarborPalette.PrimarySageLight,
    primaryForest = FocusHarborPalette.PrimaryForestLight,
    forestText = FocusHarborPalette.PrimaryForestLight,
    sageText = FocusHarborPalette.PrimarySageLight,
    secondaryOlive = FocusHarborPalette.SecondaryOliveLight,
    tertiaryMoss = FocusHarborPalette.TertiaryMossLight,
    background = FocusHarborPalette.BackgroundLight,
    surface = FocusHarborPalette.SurfaceLight,
    surfaceVariant = FocusHarborPalette.SurfaceVariantLight,
    elevatedSurface = FocusHarborPalette.ElevatedSurfaceLight,
    primaryText = FocusHarborPalette.PrimaryTextLight,
    secondaryText = FocusHarborPalette.SecondaryTextLight,
    disabled = FocusHarborPalette.DisabledLight,
    outline = FocusHarborPalette.OutlineLight,
    clay = FocusHarborPalette.ClayLight,
    softSky = FocusHarborPalette.SoftSkyLight,
    sand = FocusHarborPalette.SandLight,
    glass = FocusHarborPalette.GlassLight,
    glassBorder = FocusHarborPalette.GlassBorderLight,
    hill1 = FocusHarborPalette.Hill1Light,
    hill2 = FocusHarborPalette.Hill2Light,
    hill3 = FocusHarborPalette.Hill3Light,
    tree = FocusHarborPalette.TreeLight,
    success = FocusHarborPalette.SuccessLight,
    warning = FocusHarborPalette.WarningLight,
    error = FocusHarborPalette.ErrorLight,
    info = FocusHarborPalette.InfoLight,
)

private val DarkExtendedColors = FocusHarborColors(
    isDark = true,
    primarySage = FocusHarborPalette.PrimarySageDark,
    primaryForest = FocusHarborPalette.PrimaryContainerDark,
    forestText = FocusHarborPalette.PrimarySageDark,
    sageText = FocusHarborPalette.SecondaryOliveDark,
    secondaryOlive = FocusHarborPalette.SecondaryOliveDark,
    tertiaryMoss = FocusHarborPalette.TertiaryMossDark,
    background = FocusHarborPalette.BackgroundDark,
    surface = FocusHarborPalette.SurfaceDark,
    surfaceVariant = FocusHarborPalette.SurfaceVariantDark,
    elevatedSurface = FocusHarborPalette.ElevatedSurfaceDark,
    primaryText = FocusHarborPalette.PrimaryTextDark,
    secondaryText = FocusHarborPalette.SecondaryTextDark,
    disabled = FocusHarborPalette.DisabledDark,
    outline = FocusHarborPalette.OutlineDark,
    clay = FocusHarborPalette.ClayDark,
    softSky = FocusHarborPalette.SoftSkyDark,
    sand = FocusHarborPalette.SandDark,
    glass = FocusHarborPalette.GlassDark,
    glassBorder = FocusHarborPalette.GlassBorderDark,
    hill1 = FocusHarborPalette.Hill1Dark,
    hill2 = FocusHarborPalette.Hill2Dark,
    hill3 = FocusHarborPalette.Hill3Dark,
    tree = FocusHarborPalette.TreeDark,
    success = FocusHarborPalette.SuccessDark,
    warning = FocusHarborPalette.WarningDark,
    error = FocusHarborPalette.ErrorDark,
    info = FocusHarborPalette.InfoDark,
    themeHeaderIconRes = R.drawable.ic_theme_header_dark,
)

private val LightMaterialColorScheme: ColorScheme = lightColorScheme(
    primary = FocusHarborPalette.PrimaryForestLight,
    onPrimary = Color.White,
    primaryContainer = FocusHarborPalette.PrimarySageLight,
    onPrimaryContainer = FocusHarborPalette.PrimaryTextLight,
    secondary = FocusHarborPalette.SecondaryOliveLight,
    onSecondary = Color.White,
    secondaryContainer = FocusHarborPalette.SurfaceVariantLight,
    onSecondaryContainer = FocusHarborPalette.PrimaryTextLight,
    tertiary = FocusHarborPalette.TertiaryMossLight,
    onTertiary = FocusHarborPalette.PrimaryTextLight,
    background = FocusHarborPalette.BackgroundLight,
    onBackground = FocusHarborPalette.PrimaryTextLight,
    surface = FocusHarborPalette.SurfaceLight,
    onSurface = FocusHarborPalette.PrimaryTextLight,
    surfaceVariant = FocusHarborPalette.SurfaceVariantLight,
    onSurfaceVariant = FocusHarborPalette.SecondaryTextLight,
    outline = FocusHarborPalette.OutlineLight,
    error = FocusHarborPalette.ErrorLight,
    onError = Color.White,
)

private val DarkMaterialColorScheme: ColorScheme = darkColorScheme(
    primary = FocusHarborPalette.PrimarySageDark,
    onPrimary = FocusHarborPalette.BackgroundDark,
    primaryContainer = FocusHarborPalette.PrimaryContainerDark,
    onPrimaryContainer = FocusHarborPalette.PrimaryTextDark,
    secondary = FocusHarborPalette.SecondaryOliveDark,
    onSecondary = FocusHarborPalette.BackgroundDark,
    secondaryContainer = FocusHarborPalette.SurfaceVariantDark,
    onSecondaryContainer = FocusHarborPalette.PrimaryTextDark,
    tertiary = FocusHarborPalette.TertiaryMossDark,
    onTertiary = FocusHarborPalette.BackgroundDark,
    background = FocusHarborPalette.BackgroundDark,
    onBackground = FocusHarborPalette.PrimaryTextDark,
    surface = FocusHarborPalette.SurfaceDark,
    onSurface = FocusHarborPalette.PrimaryTextDark,
    surfaceVariant = FocusHarborPalette.SurfaceVariantDark,
    onSurfaceVariant = FocusHarborPalette.SecondaryTextDark,
    outline = FocusHarborPalette.OutlineDark,
    error = FocusHarborPalette.ErrorDark,
    onError = FocusHarborPalette.BackgroundDark,
)

/**
 * Dracula palette (draculatheme.com). Used when the Appearance mode is "dracula".
 * `DraculaPalette.DeepPurple` is a darker purple for filled buttons so light text stays readable.
 */
private object DraculaPalette {
    val Background = Color(0xFF282A36)
    val Surface = Color(0xFF343746)
    val CurrentLine = Color(0xFF44475A)
    val Foreground = Color(0xFFF8F8F2)
    val MutedForeground = Color(0xFFB6BAD0)
    val Comment = Color(0xFF6272A4)
    val Purple = Color(0xFFA897D4)
    val DeepPurple = Color(0xFF5E4F86)
    val Pink = Color(0xFFFF79C6)
    val Green = Color(0xFF50FA7B)
    val Orange = Color(0xFFFFB86C)
    val Red = Color(0xFFFF5555)
    val Cyan = Color(0xFF8BE9FD)
    val Yellow = Color(0xFFF1FA8C)
}

private val DraculaExtendedColors = FocusHarborColors(
    isDark = true,
    primarySage = DraculaPalette.Purple,
    primaryForest = DraculaPalette.DeepPurple,
    forestText = DraculaPalette.Foreground,
    sageText = Color(0xFFBD93F9),
    secondaryOlive = DraculaPalette.Pink,
    tertiaryMoss = DraculaPalette.Cyan,
    background = DraculaPalette.Background,
    surface = DraculaPalette.Surface,
    surfaceVariant = DraculaPalette.CurrentLine,
    elevatedSurface = DraculaPalette.CurrentLine,
    primaryText = DraculaPalette.Foreground,
    secondaryText = DraculaPalette.MutedForeground,
    disabled = DraculaPalette.Comment,
    outline = DraculaPalette.Comment,
    clay = DraculaPalette.Orange,
    softSky = DraculaPalette.Cyan,
    sand = DraculaPalette.Yellow,
    glass = Color(0x94343746),
    glassBorder = Color(0x1AFFFFFF),
    hill1 = Color(0x1AA897D4),
    hill2 = Color(0x245E4F86),
    hill3 = Color(0x6B5E4F86),
    tree = Color(0x33A897D4),
    success = DraculaPalette.Green,
    warning = DraculaPalette.Orange,
    error = DraculaPalette.Red,
    info = DraculaPalette.Cyan,
    themeHeaderIconRes = R.drawable.ic_theme_header_dracula,
)

private val DraculaMaterialColorScheme: ColorScheme = darkColorScheme(
    primary = DraculaPalette.Purple,
    onPrimary = DraculaPalette.Background,
    primaryContainer = DraculaPalette.CurrentLine,
    onPrimaryContainer = DraculaPalette.Foreground,
    secondary = DraculaPalette.Pink,
    onSecondary = DraculaPalette.Background,
    secondaryContainer = DraculaPalette.CurrentLine,
    onSecondaryContainer = DraculaPalette.Foreground,
    tertiary = DraculaPalette.Cyan,
    onTertiary = DraculaPalette.Background,
    background = DraculaPalette.Background,
    onBackground = DraculaPalette.Foreground,
    surface = DraculaPalette.Surface,
    onSurface = DraculaPalette.Foreground,
    surfaceVariant = DraculaPalette.CurrentLine,
    onSurfaceVariant = DraculaPalette.MutedForeground,
    outline = DraculaPalette.Comment,
    error = DraculaPalette.Red,
    onError = DraculaPalette.Background,
)

/**
 * Mocha / Champagne / Burnt Amber themes.
 * Palette: Mocha Brown #5B4632, Champagne Gold #F4D9A0, Burnt Amber #C8792C.
 */
private object MochaPalette {
    val Mocha = Color(0xFF5B4632)
    val Champagne = Color(0xFFF4D9A0)
    val BurntAmber = Color(0xFFC8792C)

    // Champagne (light) variant
    val LightSurface = Color(0xFFFBF1DC)
    val LightSurfaceVariant = Color(0xFFF1E3C0)
    val LightElevated = Color(0xFFFAEBCB)
    val LightMuted = Color(0xFF7A6248)
    val LightDisabled = Color(0xFFA8926F)
    val LightOutline = Color(0xFFCBAE7A)
    val LightAmberText = Color(0xFF8A4F1C)
    val LightAmberDeep = Color(0xFFA8601F)
    val LightGold = Color(0xFFD9A45B)

    // Mocha (dark) variant
    val DarkSurface = Color(0xFF4A3926)
    val DarkSurfaceVariant = Color(0xFF5E4A35)
    val DarkElevated = Color(0xFF634D38)
    val DarkMuted = Color(0xFFD8BF8F)
    val DarkDisabled = Color(0xFF8C7456)
    val DarkOutline = Color(0xFF7A6148)
    val DarkAmberText = Color(0xFFE0A060)
    val DarkGold = Color(0xFFD9A45B)
    val DarkTan = Color(0xFFB8895A)

    val Error = Color(0xFFA8402A)
    val ErrorDark = Color(0xFFE07A5F)
}

private val MochaLightExtendedColors = FocusHarborColors(
    isDark = false,
    primarySage = MochaPalette.BurntAmber,
    primaryForest = MochaPalette.Mocha,
    forestText = MochaPalette.Mocha,
    sageText = MochaPalette.LightAmberText,
    secondaryOlive = MochaPalette.LightAmberDeep,
    tertiaryMoss = MochaPalette.LightGold,
    background = MochaPalette.Champagne,
    surface = MochaPalette.LightSurface,
    surfaceVariant = MochaPalette.LightSurfaceVariant,
    elevatedSurface = MochaPalette.LightElevated,
    primaryText = MochaPalette.Mocha,
    secondaryText = MochaPalette.LightMuted,
    disabled = MochaPalette.LightDisabled,
    outline = MochaPalette.LightOutline,
    clay = MochaPalette.BurntAmber,
    softSky = Color(0xFFB9A27E),
    sand = Color(0xFFE8CB8E),
    glass = Color(0x8CFBF1DC),
    glassBorder = Color(0xB3FFFFFF),
    hill1 = Color(0x61D9A45B),
    hill2 = Color(0x66C8792C),
    hill3 = Color(0x4D5B4632),
    tree = Color(0x615B4632),
    success = Color(0xFF4E7A3A),
    warning = MochaPalette.BurntAmber,
    error = MochaPalette.Error,
    info = Color(0xFF5B7A8A),
    themeHeaderIconRes = R.drawable.ic_theme_header_light,
)

private val MochaDarkExtendedColors = FocusHarborColors(
    isDark = true,
    primarySage = MochaPalette.BurntAmber,
    primaryForest = MochaPalette.BurntAmber,
    forestText = MochaPalette.Champagne,
    sageText = MochaPalette.DarkAmberText,
    secondaryOlive = MochaPalette.DarkGold,
    tertiaryMoss = MochaPalette.DarkTan,
    background = MochaPalette.Mocha,
    surface = MochaPalette.DarkSurface,
    surfaceVariant = MochaPalette.DarkSurfaceVariant,
    elevatedSurface = MochaPalette.DarkElevated,
    primaryText = MochaPalette.Champagne,
    secondaryText = MochaPalette.DarkMuted,
    disabled = MochaPalette.DarkDisabled,
    outline = MochaPalette.DarkOutline,
    clay = MochaPalette.BurntAmber,
    softSky = Color(0xFFB9A27E),
    sand = Color(0xFFD9B878),
    glass = Color(0x94463423),
    glassBorder = Color(0x1AF4D9A0),
    hill1 = Color(0x1AC8792C),
    hill2 = Color(0x24C8792C),
    hill3 = Color(0x4D5B4632),
    tree = Color(0x33F4D9A0),
    success = Color(0xFF9CC483),
    warning = MochaPalette.DarkAmberText,
    error = MochaPalette.ErrorDark,
    info = Color(0xFFB8C9CF),
    themeHeaderIconRes = R.drawable.ic_theme_header_dark,
)

private val MochaLightMaterialColorScheme: ColorScheme = lightColorScheme(
    primary = MochaPalette.Mocha,
    onPrimary = Color.White,
    primaryContainer = MochaPalette.Champagne,
    onPrimaryContainer = MochaPalette.Mocha,
    secondary = MochaPalette.BurntAmber,
    onSecondary = Color.White,
    secondaryContainer = MochaPalette.LightSurfaceVariant,
    onSecondaryContainer = MochaPalette.Mocha,
    tertiary = MochaPalette.LightGold,
    onTertiary = MochaPalette.Mocha,
    background = MochaPalette.Champagne,
    onBackground = MochaPalette.Mocha,
    surface = MochaPalette.LightSurface,
    onSurface = MochaPalette.Mocha,
    surfaceVariant = MochaPalette.LightSurfaceVariant,
    onSurfaceVariant = MochaPalette.LightMuted,
    outline = MochaPalette.LightOutline,
    error = MochaPalette.Error,
    onError = Color.White,
)

private val MochaDarkMaterialColorScheme: ColorScheme = darkColorScheme(
    primary = MochaPalette.BurntAmber,
    onPrimary = Color.White,
    primaryContainer = MochaPalette.Mocha,
    onPrimaryContainer = MochaPalette.Champagne,
    secondary = MochaPalette.DarkGold,
    onSecondary = MochaPalette.Mocha,
    secondaryContainer = MochaPalette.DarkSurfaceVariant,
    onSecondaryContainer = MochaPalette.Champagne,
    tertiary = MochaPalette.DarkTan,
    onTertiary = MochaPalette.Mocha,
    background = MochaPalette.Mocha,
    onBackground = MochaPalette.Champagne,
    surface = MochaPalette.DarkSurface,
    onSurface = MochaPalette.Champagne,
    surfaceVariant = MochaPalette.DarkSurfaceVariant,
    onSurfaceVariant = MochaPalette.DarkMuted,
    outline = MochaPalette.DarkOutline,
    error = MochaPalette.ErrorDark,
    onError = MochaPalette.Mocha,
)

val LocalFocusHarborColors = staticCompositionLocalOf { LightExtendedColors }
val LocalFocusHarborTextTiers = staticCompositionLocalOf {
    buildFocusHarborTextTiers(useBengaliFamily = false)
}
val LocalFocusHarborMetrics = staticCompositionLocalOf { FocusHarborMetrics() }

object FocusHarborTheme {
    val colors: FocusHarborColors
        @Composable get() = LocalFocusHarborColors.current

    val typography: FocusHarborTextTiers
        @Composable get() = LocalFocusHarborTextTiers.current

    val metrics: FocusHarborMetrics
        @Composable get() = LocalFocusHarborMetrics.current
}

/**
 * Root theme driven by `AppPreferences.theme` (`light` / `dark` / `system` / `dracula`) and active language (`en` / `bn` / `system`).
 */
@Composable
fun FocusHarborTheme(
    themeMode: String = "light",
    language: String = "en",
    metrics: FocusHarborMetrics = FocusHarborMetrics(),
    content: @Composable () -> Unit,
) {
    val isDracula = themeMode == "dracula"
    val isMochaLight = themeMode == "mocha_light"
    val isMochaDark = themeMode == "mocha_dark"
    val darkTheme = when (themeMode) {
        "dark", "dracula", "mocha_dark" -> true
        "system" -> isSystemInDarkTheme()
        else -> false
    }

    val isBengali = when (language) {
        "bn" -> true
        "system" -> Locale.getDefault().language.equals("bn", ignoreCase = true)
        else -> false
    }

    val targetLocale = remember(language) {
        when (language) {
            "bn" -> Locale.forLanguageTag("bn")
            "en" -> Locale.ENGLISH
            else -> Locale.getDefault()
        }
    }
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val localizedConfig = remember(baseConfig, targetLocale) {
        Configuration(baseConfig).apply {
            setLocale(targetLocale)
        }
    }
    val localizedContext = remember(baseContext, localizedConfig) {
        val configContext = baseContext.createConfigurationContext(localizedConfig)
        LocalizedContextWrapper(baseContext, configContext.resources)
    }

    val extendedColors = when {
        isDracula -> DraculaExtendedColors
        isMochaLight -> MochaLightExtendedColors
        isMochaDark -> MochaDarkExtendedColors
        darkTheme -> DarkExtendedColors
        else -> LightExtendedColors
    }
    val colorScheme = when {
        isDracula -> DraculaMaterialColorScheme
        isMochaLight -> MochaLightMaterialColorScheme
        isMochaDark -> MochaDarkMaterialColorScheme
        darkTheme -> DarkMaterialColorScheme
        else -> LightMaterialColorScheme
    }
    val textTiers = buildFocusHarborTextTiers(useBengaliFamily = isBengali)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity()
            if (activity != null) {
                val controller = WindowCompat.getInsetsController(activity.window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalFocusHarborColors provides extendedColors,
        LocalFocusHarborTextTiers provides textTiers,
        LocalFocusHarborMetrics provides metrics,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = textTiers.toMaterialTypography(),
            content = content,
        )
    }
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources,
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
