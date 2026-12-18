package com.playbox.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStatusColorsTest {
    @Test
    fun statusPairsMeetWcagAaForNormalText() {
        listOf(
            "light" to LightAppStatusColors,
            "dark" to DarkAppStatusColors,
        ).forEach { (name, colors) ->
            assertContrast(name, "success", colors.successContainer, colors.onSuccessContainer)
            assertContrast(name, "warning", colors.warningContainer, colors.onWarningContainer)
            assertContrast(name, "danger", colors.dangerContainer, colors.onDangerContainer)
        }
    }

    private fun assertContrast(
        scheme: String,
        role: String,
        container: Color,
        content: Color,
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
