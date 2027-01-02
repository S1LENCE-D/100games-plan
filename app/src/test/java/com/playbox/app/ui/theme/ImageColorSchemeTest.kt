package com.playbox.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageColorSchemeTest {
    @Test
    fun extractImageSeedPrefersVividColors() {
        val pixels = IntArray(48) { index ->
            when {
                index < 28 -> 0xFFFF3B30.toInt() // vivid red
                index < 40 -> 0xFF2F7DFF.toInt() // blue
                else -> 0xFF2ECC71.toInt() // green
            }
        }
        val seed = extractImageSeed(pixels)
        val redHue = hueOf(seed.primary)
        val blueHue = hueOf(seed.secondary)
        assertTrue("primary should come from red pixels, hue=$redHue", redHue < 25f || redHue > 335f)
        assertTrue("secondary should be a distinct cool hue, hue=$blueHue", blueHue in 180f..250f)
    }

    @Test
    fun grayscaleImageFallsBackToReadableNeutralScheme() {
        val pixels = IntArray(64) { index ->
            val value = if (index % 2 == 0) 0xFF303030.toInt() else 0xFFD0D0D0.toInt()
            0xFF000000.toInt() or (value and 0x00FFFFFF)
        }
        val seed = extractImageSeed(pixels)
        assertTrue(seed.primary.toHslForTest().saturation < 0.5f)
        assertSchemeContrast("gray/light", imageColorScheme(seed, dark = false).softenedLightSurfaces())
        assertSchemeContrast("gray/dark", imageColorScheme(seed, dark = true))
    }

    @Test
    fun imageSchemesMeetWcagContrastForRepresentativeSeeds() {
        val seeds = listOf(
            ImageColorSeed(
                primary = Color(0xFFFF3B30),
                secondary = Color(0xFF2F7DFF),
                tertiary = Color(0xFF2ECC71),
            ),
            ImageColorSeed(
                primary = Color(0xFFFFD60A),
                secondary = Color(0xFF8E8E93),
                tertiary = Color(0xFFBF5AF2),
            ),
            ImageColorSeed(
                primary = Color(0xFF30B0C7),
                secondary = Color(0xFF5E5CE6),
                tertiary = Color(0xFFFF9F0A),
            ),
        )
        seeds.forEachIndexed { index, seed ->
            assertSchemeContrast("image$index/light", imageColorScheme(seed, dark = false).softenedLightSurfaces())
            assertSchemeContrast("image$index/dark", imageColorScheme(seed, dark = true))
        }
    }

    @Test
    fun extractedPrimaryAndSecondaryAreDistinct() {
        val pixels = IntArray(64) { index ->
            when {
                index < 40 -> 0xFFE53935.toInt()
                index < 52 -> 0xFF1E88E5.toInt()
                else -> 0xFF43A047.toInt()
            }
        }
        val seed = extractImageSeed(pixels)
        val primaryHue = hueOf(seed.primary)
        val secondaryHue = hueOf(seed.secondary)
        val difference = kotlin.math.abs(primaryHue - secondaryHue)
        assertTrue("primary and secondary should differ", minOf(difference, 360f - difference) >= 35f)
    }

    private fun assertSchemeContrast(name: String, scheme: ColorScheme) {
        listOf(
            "onBackground/background" to (scheme.onBackground to scheme.background),
            "onSurface/surface" to (scheme.onSurface to scheme.surface),
            "onSurfaceVariant/surface" to (scheme.onSurfaceVariant to scheme.surface),
            "onPrimary/primary" to (scheme.onPrimary to scheme.primary),
            "onSecondary/secondary" to (scheme.onSecondary to scheme.secondary),
            "onTertiary/tertiary" to (scheme.onTertiary to scheme.tertiary),
            "onPrimaryContainer/primaryContainer" to
                (scheme.onPrimaryContainer to scheme.primaryContainer),
            "onSecondaryContainer/secondaryContainer" to
                (scheme.onSecondaryContainer to scheme.secondaryContainer),
            "onTertiaryContainer/tertiaryContainer" to
                (scheme.onTertiaryContainer to scheme.tertiaryContainer),
        ).forEach { (role, colors) ->
            val first = colors.second.luminance()
            val second = colors.first.luminance()
            val ratio = (maxOf(first, second) + 0.05f) / (minOf(first, second) + 0.05f)
            assertTrue("$name/$role contrast $ratio is below WCAG AA 4.5", ratio >= 4.5f)
        }
    }

    private fun hueOf(color: Color): Float {
        val red = color.red
        val green = color.green
        val blue = color.blue
        val maximum = maxOf(red, green, blue)
        val minimum = minOf(red, green, blue)
        val delta = maximum - minimum
        if (delta < 0.0001f) return 0f
        val hue = when (maximum) {
            red -> ((green - blue) / delta + if (green < blue) 6f else 0f) * 60f
            green -> ((blue - red) / delta + 2f) * 60f
            else -> ((red - green) / delta + 4f) * 60f
        }
        return ((hue % 360f) + 360f) % 360f
    }

    private fun Color.toHslForTest(): HslForTest {
        val maximum = maxOf(red, green, blue)
        val minimum = minOf(red, green, blue)
        val lightness = (maximum + minimum) / 2f
        val delta = maximum - minimum
        val saturation = if (delta < 0.0001f) 0f else delta / (1f - kotlin.math.abs(2f * lightness - 1f))
        return HslForTest(saturation)
    }

    private data class HslForTest(val saturation: Float)
}
