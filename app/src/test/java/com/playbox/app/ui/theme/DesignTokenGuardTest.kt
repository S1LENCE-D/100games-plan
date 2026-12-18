package com.playbox.app.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 防止设计令牌回退：发现散落的颜色、字号、动效时长或层级数值时直接给出文件列表。
 * 这些规则与 docs/DESIGN_SYSTEM.md 的“约束”一致；新增令牌时请先修改白名单。
 */
class DesignTokenGuardTest {
    private val sourceRoot: File by lazy {
        listOf(
            File("src/main/java/com/playbox/app"),
            File("app/src/main/java/com/playbox/app"),
        ).firstOrNull { it.isDirectory }
            ?: error("Unable to locate app source root from ${File(".").absolutePath}")
    }

    private val sourceFiles: List<File> by lazy {
        sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()
    }

    private fun relativePath(file: File): String =
        file.relativeTo(sourceRoot).invariantSeparatorsPath

    private fun violations(regex: Regex, allow: (String) -> Boolean = { false }): List<String> =
        sourceFiles.mapNotNull { file ->
            val path = relativePath(file)
            if (allow(path)) {
                null
            } else {
                val first = regex.find(file.readText())?.value
                if (first != null) "$path: $first" else null
            }
        }.sorted()

    @Test
    fun rawOpaqueColorsStayInThemeTokenFiles() {
        val allowed = setOf(
            "ui/theme/Color.kt",
            "ui/theme/GameColors.kt",
            "ui/theme/StatusColors.kt",
        )
        val found = violations(Regex("""Color\(0x[0-9A-Fa-f]+\)""")) { it in allowed }
        assertTrue(
            "Raw Color(0x...) found outside Color.kt/GameColors.kt/StatusColors.kt: $found",
            found.isEmpty(),
        )
    }

    @Test
    fun rawSpSizesStayInThemePackage() {
        val found = violations(Regex("""\b\d+(?:\.\d+)?\.sp\b""")) { it.startsWith("ui/theme/") }
        assertTrue(
            "Raw .sp found outside ui/theme/: $found",
            found.isEmpty(),
        )
    }

    @Test
    fun numericMotionDurationsUseAppMotionTokens() {
        val found = violations(Regex("""tween\(\s*\d"""))
        assertTrue(
            "Numeric tween(...) found outside AppMotion/GameMotion tokens: $found",
            found.isEmpty(),
        )
    }

    @Test
    fun numericTonalElevationUsesAppElevationTokens() {
        val found = violations(Regex("""tonalElevation\s*=\s*\d"""))
        assertTrue(
            "Numeric tonalElevation found outside AppElevation tokens: $found",
            found.isEmpty(),
        )
    }

    @Test
    fun staticRoundedCornersUseThemeShapeTokens() {
        val found = violations(Regex("""RoundedCornerShape\(\s*\d""")) { it.startsWith("ui/theme/") }
        assertTrue(
            "Static RoundedCornerShape(...) found outside AppShapes/GameShapes: $found",
            found.isEmpty(),
        )
    }
}
