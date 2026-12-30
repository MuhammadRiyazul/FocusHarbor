package com.focusharbor.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.data.repository.PrototypeDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAndIconsTest {

    @Test
    fun paletteHexTokensMatchUiSpec() {
        assertEquals(Color(0xFF78947B), FocusHarborPalette.PrimarySageLight)
        assertEquals(Color(0xFF405D46), FocusHarborPalette.PrimaryForestLight)
        assertEquals(Color(0xFF6B7552), FocusHarborPalette.SecondaryOliveLight)
        assertEquals(Color(0xFFA3AD88), FocusHarborPalette.TertiaryMossLight)
        assertEquals(Color(0xFFF5F3E9), FocusHarborPalette.BackgroundLight)
        assertEquals(Color(0xFFE8E2D3), FocusHarborPalette.SurfaceLight)
        assertEquals(Color(0xFFE8EDE2), FocusHarborPalette.SurfaceVariantLight)
        assertEquals(Color(0xFF344139), FocusHarborPalette.PrimaryTextLight)
        assertEquals(Color(0xFF566656), FocusHarborPalette.SecondaryTextLight)
        assertEquals(Color(0xFFA5AAA2), FocusHarborPalette.DisabledLight)
        assertEquals(Color(0xFFD5DCCF), FocusHarborPalette.OutlineLight)
        assertEquals(Color(0xFFB58B70), FocusHarborPalette.ClayLight)
        assertEquals(Color(0xFFA8C3C0), FocusHarborPalette.SoftSkyLight)
        assertEquals(Color(0xFFD7C7A7), FocusHarborPalette.SandLight)

        assertEquals(Color(0xFFA6B99D), FocusHarborPalette.PrimarySageDark)
        assertEquals(Color(0xFF1B2B21), FocusHarborPalette.BackgroundDark)
        assertEquals(Color(0xFF26392C), FocusHarborPalette.SurfaceDark)
        assertEquals(Color(0xFF304535), FocusHarborPalette.ElevatedSurfaceDark)
        assertEquals(Color(0xFF35483A), FocusHarborPalette.SurfaceVariantDark)
        assertEquals(Color(0xFFF1F0E6), FocusHarborPalette.PrimaryTextDark)
        assertEquals(Color(0xFFB8C2B3), FocusHarborPalette.SecondaryTextDark)
        assertEquals(Color(0xFF526352), FocusHarborPalette.OutlineDark)

        assertEquals(Color(0xFF0F9459), FocusHarborPalette.WaveAccentGreen)
        assertEquals(Color(0xFFFFFFFF), FocusHarborPalette.ProtectionOffShieldGlyph)
        assertEquals(Color(0xFFB54743), FocusHarborPalette.ProtectionOffShieldBackground)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        val (hi, lo) = if (la >= lb) la to lb else lb to la
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun lightThemeTextAndIconPairsMeetWcagContrast() {
        // WCAG AA: 4.5:1 for normal text.
        val olive = FocusHarborPalette.SecondaryOliveLight
        assertTrue(contrast(Color.White, olive) >= 4.5)

        val secondaryText = FocusHarborPalette.SecondaryTextLight
        listOf(
            FocusHarborPalette.BackgroundLight,
            FocusHarborPalette.SurfaceLight,
            FocusHarborPalette.SurfaceVariantLight,
            FocusHarborPalette.ElevatedSurfaceLight,
        ).forEach { surface ->
            assertTrue(contrast(secondaryText, surface) >= 4.5)
        }

        // The Protection OFF glyph is the key warning, so it must be clearly readable.
        assertTrue(
            contrast(
                FocusHarborPalette.ProtectionOffShieldGlyph,
                FocusHarborPalette.ProtectionOffShieldBackground,
            ) >= 4.5,
        )
    }

    @Test
    fun typographyScaleMatchesPrototypeAppCssOnePxPerSp() {
        val tiers = buildFocusHarborTextTiers(useBengaliFamily = false)

        assertEquals(15.sp, tiers.body.fontSize)
        assertEquals(26.sp, tiers.h1.fontSize)
        assertEquals(21.sp, tiers.h2.fontSize)
        assertEquals(16.sp, tiers.h3.fontSize)
        assertEquals(13.sp, tiers.sm.fontSize)
        assertEquals(11.5.sp, tiers.xs.fontSize)
        assertEquals(12.sp, tiers.sub.fontSize)
        assertEquals(11.5.sp, tiers.desc.fontSize)
        assertEquals(11.sp, tiers.focusHubDesc.fontSize)
        assertEquals(14.sp, tiers.btn.fontSize)
        assertEquals(10.5.sp, tiers.tab.fontSize)
        assertEquals(12.5.sp, tiers.chip.fontSize)
        assertEquals(13.sp, tiers.focusHubCardTitle.fontSize)
        assertEquals(13.5.sp, tiers.hubCardTitle.fontSize)
        assertEquals(15.5.sp, tiers.profileCardTitle.fontSize)
        assertEquals(70.sp, tiers.lockScreenTime.fontSize)
        assertEquals(60.sp, tiers.lockScreenTimeAod.fontSize)
        assertEquals(46.sp, tiers.strictFocusTimeLeft.fontSize)
        assertEquals(12.sp, tiers.statusRow.fontSize)
        assertEquals(listOf(12f, 11.5f, 11f, 10.5f), STATUS_ROW_SHRINK_STEPS_SP)
        assertEquals(10.5.sp, tiers.statusRowAtSize(9f).fontSize)

        val material = tiers.toMaterialTypography()
        assertEquals(26.sp, material.headlineLarge.fontSize)
        assertEquals(21.sp, material.headlineMedium.fontSize)
        assertEquals(16.sp, material.headlineSmall.fontSize)
        assertEquals(15.sp, material.bodyLarge.fontSize)
        assertEquals(10.5.sp, material.labelSmall.fontSize)
    }

    @Test
    fun bottomNavAndGlassMetricsMatchAppCss() {
        val metrics = FocusHarborMetrics()
        assertEquals(18.dp, metrics.glassCornerRadius)
        assertEquals(18.dp, metrics.glassBlurRadius)
        assertEquals(1.3f, metrics.glassSaturation, 0.001f)

        assertEquals(18.dp, metrics.bottomNavCornerRadius)
        assertEquals(66.dp, metrics.bottomNavHeight)
        assertEquals(14.dp, metrics.bottomNavHorizontalMargin)
        assertEquals(20.dp, metrics.bottomNavBottomMargin)
        assertEquals(22.dp, metrics.bottomNavBlurRadius)
        assertEquals(1.5f, metrics.bottomNavSaturation, 0.001f)
        assertEquals(1.dp, metrics.bottomNavBorderWidth)
        assertEquals(12.dp, metrics.bottomNavShadowElevation)
    }

    @Test
    fun allFeatureAndWaveSoundIconsExistInBundledRegistry() {
        val keys = FocusHarborIcons.allKeys()
        // 172 prototype unique glyphs + vertical-video (D-115) + arrow-down-to-line (D-113) = 174 total keys.
        assertEquals(174, keys.size)
        assertEquals("vertical-video", FocusHarborIcons.REELS_SHORTS)
        assertEquals("arrow-down-to-line", FocusHarborIcons.WAVE_QURAN_DOWNLOAD)
        assertEquals("mdi-sprout", FocusHarborIcons.CALM_SPACE)
        assertEquals("wind", FocusHarborIcons.CALM_BREATHING)
        val sprout = IconVectorRegistry.paths.getValue("mdi-sprout").single()
        assertTrue("D-107 MDI sprout is filled", sprout.isFilled)
        assertFalse("D-107 MDI sprout has no outline stroke", sprout.hasStroke)

        val featureIcons = listOf(
            FocusHarborIcons.NAV_HOME,
            FocusHarborIcons.NAV_FOCUS,
            FocusHarborIcons.NAV_STUDY,
            FocusHarborIcons.NAV_WAVE,
            FocusHarborIcons.NAV_SETTINGS,
            FocusHarborIcons.FOCUS_PROFILE,
            FocusHarborIcons.REELS_SHORTS,
            FocusHarborIcons.APP_BLOCKER,
            FocusHarborIcons.CALM_SPACE,
            FocusHarborIcons.CALM_BREATHING,
            FocusHarborIcons.CALM_GROUNDING,
            FocusHarborIcons.PANIC_MODE,
            FocusHarborIcons.KEEP_ME_OUT,
            FocusHarborIcons.LOCK_MY_PHONE,
            FocusHarborIcons.LOCK_SCREEN_LOCK,
            FocusHarborIcons.LOCK_MY_PHONE_KEY,
            FocusHarborIcons.STRICT_FOCUS,
            FocusHarborIcons.HONESTY_REMINDER,
            FocusHarborIcons.MINDFUL_SCROLL,
            FocusHarborIcons.STUDY_MODE,
            FocusHarborIcons.CLOCK,
            FocusHarborIcons.QUICK_FIX,
            FocusHarborIcons.TUTORIAL,
            FocusHarborIcons.POMODORO,
            FocusHarborIcons.REPORTS,
            FocusHarborIcons.PROTECTION_ON,
            FocusHarborIcons.PROTECTION_OFF,
            FocusHarborIcons.ACTION_BACK,
            FocusHarborIcons.ACTION_CHECK,
            FocusHarborIcons.STATE_WARNING,
            FocusHarborIcons.SETUP_DNS,
            FocusHarborIcons.SETUP_OVERLAY,
            FocusHarborIcons.SETUP_ACCESSIBILITY,
            FocusHarborIcons.TRENDING_DOWN,
            FocusHarborIcons.TRENDING_UP,
            FocusHarborIcons.WAVE_QURAN_DOWNLOAD,
        )
        featureIcons.forEach { key ->
            assertTrue("Missing feature icon key: $key", key in keys)
        }

        assertEquals(60, FocusHarborIcons.WAVE_SOUND_ICONS.size)
        FocusHarborIcons.WAVE_SOUND_ICONS.forEach { (soundId, iconKey) ->
            assertTrue("Missing Wave sound icon '$iconKey' for '$soundId'", iconKey in keys)
        }
        PrototypeDefaults.NOISE_BRIEFS.keys.forEach { noiseId ->
            assertTrue("Missing noise icon for $noiseId", noiseId in FocusHarborIcons.WAVE_SOUND_ICONS)
        }
    }
}
