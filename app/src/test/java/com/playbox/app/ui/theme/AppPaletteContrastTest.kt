package com.playbox.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.playbox.app.domain.model.AppColorPalette
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 每个自定义调色板在明暗主题下，文字与容器的前景/背景组合均需达到 WCAG AA 4.5:1。
 * 浅色方案使用实际渲染时的 softenedLightSurfaces()，避免测试与实际界面不一致。
 */
class AppPaletteContrastTest {
    @Test
    fun textPairsMeetWcagAaForEveryPaletteAndTheme() {
        AppColorPalette.entries.forEach { palette ->
            assertScheme("${palette.name.lowercase()}/light", palette.lightScheme().softenedLightSurfaces())
            assertScheme("${palette.name.lowercase()}/dark", palette.darkScheme())
        }
    }

    private fun assertScheme(name: String, scheme: ColorScheme) {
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
            "onError/error" to (scheme.onError to scheme.error),
            "onErrorContainer/errorContainer" to
                (scheme.onErrorContainer to scheme.errorContainer),
        ).forEach { (pair, colors) ->
            assertContrast(name, pair, colors.first, colors.second)
        }
    }

    private fun assertContrast(
        scheme: String,
        role: String,
        content: Color,
        container: Color,
    ) {
        val first = container.luminance()
        val second = content.luminance()
        val ratio = (maxOf(first, second) + 0.05f) / (minOf(first, second) + 0.05f)
        assertTrue(
            "$scheme/$role contrast $ratio is below WCAG AA 4.5",
            ratio >= 4.5f,
        )
    }
}
