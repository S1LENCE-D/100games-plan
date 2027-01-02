package com.playbox.app.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 从自定义背景图中提取的三个种子色。
 * 只保存色相/饱和度倾向，具体明度在生成明暗主题时统一控制，保证文字对比度。
 */
internal data class ImageColorSeed(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
)

private data class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

private class HueBucket {
    var weight = 0f
    var red = 0f
    var green = 0f
    var blue = 0f

    fun add(red: Float, green: Float, blue: Float, weight: Float) {
        this.weight += weight
        this.red += red * weight
        this.green += green * weight
        this.blue += blue * weight
    }

    fun averageColor(): Color {
        val safeWeight = max(weight, 0.0001f)
        return Color(red / safeWeight, green / safeWeight, blue / safeWeight)
    }
}

/**
 * 采样图片像素并选出最鲜明的主色、辅助色与点缀色。
 * 纯灰/极暗/极亮图片采用低饱和冷灰色兜底，避免生成不可读的配色。
 */
internal fun extractImageSeed(pixels: IntArray): ImageColorSeed {
    val buckets = Array(24) { HueBucket() }
    var averageRed = 0f
    var averageGreen = 0f
    var averageBlue = 0f
    var opaqueCount = 0
    var vividWeight = 0f

    pixels.forEach { pixel ->
        val alpha = (pixel ushr 24) and 0xFF
        if (alpha < 32) return@forEach
        val red = ((pixel shr 16) and 0xFF) / 255f
        val green = ((pixel shr 8) and 0xFF) / 255f
        val blue = (pixel and 0xFF) / 255f
        averageRed += red
        averageGreen += green
        averageBlue += blue
        opaqueCount += 1

        val hsl = rgbToHsl(red, green, blue)
        if (hsl.saturation < 0.12f || hsl.lightness < 0.08f || hsl.lightness > 0.92f) {
            return@forEach
        }
        // 鲜明且处于中间明度的颜色更能代表图片的情绪色。
        val midLight = (1f - abs(hsl.lightness - 0.5f) * 1.4f).coerceAtLeast(0.15f)
        val weight = 0.2f + hsl.saturation * hsl.saturation * midLight
        val bucket = buckets[(hsl.hue / 15f).toInt().coerceIn(0, 23)]
        bucket.add(red, green, blue, weight)
        vividWeight += weight
    }

    if (opaqueCount == 0 || vividWeight < 0.0001f) {
        val fallbackHsl = if (opaqueCount == 0) {
            Hsl(220f, 0.25f, 0.46f)
        } else {
            val fallback = rgbToHsl(
                averageRed / opaqueCount,
                averageGreen / opaqueCount,
                averageBlue / opaqueCount,
            )
            // 灰度图取冷灰主色，保留背景的明暗倾向。
            Hsl(if (fallback.saturation < 0.08f) 220f else fallback.hue, 0.24f, 0.46f)
        }
        return ImageColorSeed(
            primary = hslToColor(fallbackHsl.hue, fallbackHsl.saturation, fallbackHsl.lightness),
            secondary = hslToColor(fallbackHsl.hue + 32f, 0.16f, 0.52f),
            tertiary = hslToColor(fallbackHsl.hue + 72f, 0.20f, 0.50f),
        )
    }

    val sorted = buckets
        .filter { it.weight > 0f }
        .sortedByDescending { bucket ->
            val hue = bucket.averageColor().toHsl()
            bucket.weight * (0.45f + hue.saturation)
        }
    val primaryBucket = sorted.first()
    val primary = primaryBucket.averageColor()
    val primaryHsl = primary.toHsl()

    fun pickDistinct(excludedHues: List<Float>, minimumDistance: Float): Color? {
        return sorted.firstOrNull { bucket ->
            val hue = bucket.averageColor().toHsl().hue
            excludedHues.all { excluded -> hueDistance(hue, excluded) >= minimumDistance }
        }?.averageColor()
    }

    val secondary = pickDistinct(listOf(primaryHsl.hue), 40f)
        ?: hslToColor(primaryHsl.hue + 38f, primaryHsl.saturation * 0.68f, primaryHsl.lightness)
    val secondaryHsl = secondary.toHsl()
    val tertiary = pickDistinct(listOf(primaryHsl.hue, secondaryHsl.hue), 32f)
        ?: hslToColor(primaryHsl.hue - 58f, primaryHsl.saturation * 0.9f, primaryHsl.lightness)

    return ImageColorSeed(
        primary = primary,
        secondary = secondary,
        tertiary = tertiary,
    )
}

/**
 * 用图片种子色生成 Material 3 明暗方案。
 * 主色/辅助色/容器的明度由主题模式控制，on* 色根据背景亮度自动取深/浅，确保对比度。
 */
internal fun imageColorScheme(seed: ImageColorSeed, dark: Boolean): ColorScheme {
    val base = if (dark) BrandDark else BrandLight
    val primaryHsl = seed.primary.toHsl()
    val secondaryHsl = seed.secondary.toHsl()
    val tertiaryHsl = seed.tertiary.toHsl()

    val primarySaturation = primaryHsl.saturation.coerceIn(0.35f, 0.85f)
    val primary = hslToColor(
        primaryHsl.hue,
        primarySaturation,
        if (dark) 0.78f else 0.42f,
    )
    val primaryContainer = hslToColor(
        primaryHsl.hue,
        primaryHsl.saturation.coerceIn(0.30f, 0.75f),
        if (dark) 0.26f else 0.87f,
    )
    val secondary = hslToColor(
        secondaryHsl.hue,
        secondaryHsl.saturation.coerceIn(0.22f, 0.58f),
        if (dark) 0.78f else 0.38f,
    )
    val secondaryContainer = hslToColor(
        secondaryHsl.hue,
        secondaryHsl.saturation.coerceIn(0.18f, 0.48f),
        if (dark) 0.26f else 0.88f,
    )
    val tertiary = hslToColor(
        tertiaryHsl.hue,
        tertiaryHsl.saturation.coerceIn(0.30f, 0.74f),
        if (dark) 0.78f else 0.40f,
    )
    val tertiaryContainer = hslToColor(
        tertiaryHsl.hue,
        tertiaryHsl.saturation.coerceIn(0.26f, 0.65f),
        if (dark) 0.26f else 0.88f,
    )

    val neutralHue = primaryHsl.hue
    val background = hslToColor(
        neutralHue,
        0.07f,
        if (dark) 0.07f else 0.97f,
    )
    val onSurface = hslToColor(neutralHue, 0.05f, if (dark) 0.93f else 0.12f)
    val onSurfaceVariant = hslToColor(neutralHue, 0.06f, if (dark) 0.78f else 0.36f)
    val surfaceVariant = hslToColor(neutralHue, 0.08f, if (dark) 0.29f else 0.90f)
    val outline = hslToColor(neutralHue, 0.08f, if (dark) 0.64f else 0.54f)
    val outlineVariant = hslToColor(neutralHue, 0.08f, if (dark) 0.29f else 0.80f)
    val surfaceContainerLowest = hslToColor(neutralHue, 0.06f, if (dark) 0.04f else 0.98f)
    val surfaceContainerLow = hslToColor(neutralHue, 0.06f, if (dark) 0.08f else 0.96f)
    val surfaceContainer = hslToColor(neutralHue, 0.07f, if (dark) 0.11f else 0.93f)
    val surfaceContainerHigh = hslToColor(neutralHue, 0.07f, if (dark) 0.15f else 0.90f)
    val surfaceContainerHighest = hslToColor(neutralHue, 0.07f, if (dark) 0.19f else 0.86f)

    return base.copy(
        primary = primary,
        onPrimary = contentColorOn(primary),
        primaryContainer = primaryContainer,
        onPrimaryContainer = contentColorOn(primaryContainer),
        inversePrimary = hslToColor(
            primaryHsl.hue,
            primarySaturation,
            if (dark) 0.45f else 0.78f,
        ),
        secondary = secondary,
        onSecondary = contentColorOn(secondary),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = contentColorOn(secondaryContainer),
        tertiary = tertiary,
        onTertiary = contentColorOn(tertiary),
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = contentColorOn(tertiaryContainer),
        background = background,
        onBackground = onSurface,
        surface = background,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = primary,
        inverseSurface = hslToColor(neutralHue, 0.06f, if (dark) 0.90f else 0.18f),
        inverseOnSurface = hslToColor(neutralHue, 0.06f, if (dark) 0.14f else 0.93f),
        outline = outline,
        outlineVariant = outlineVariant,
        surfaceBright = hslToColor(neutralHue, 0.07f, if (dark) 0.25f else 0.98f),
        surfaceDim = hslToColor(neutralHue, 0.07f, if (dark) 0.04f else 0.88f),
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
    )
}

/**
 * 解码背景图并生成对应主题。背景图已经裁剪为 9:16，采样到约 64~120px 边即可。
 */
internal fun imageColorSchemeForFile(path: String, dark: Boolean): ColorScheme? {
    if (path.isBlank()) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        var sampleSize = 1
        while (
            bounds.outWidth / (sampleSize * 2) >= 64 &&
            bounds.outHeight / (sampleSize * 2) >= 64
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeFile(path, options) ?: return@runCatching null
        try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            imageColorScheme(extractImageSeed(pixels), dark)
        } finally {
            bitmap.recycle()
        }
    }.getOrNull()
}

private val OnLightContent = ImageOnLightContent
private val OnDarkContent = ImageOnDarkContent

private fun contentColorOn(background: Color): Color {
    val backgroundLuminance = background.luminance()
    val lightContrast = (max(backgroundLuminance, OnLightContent.luminance()) + 0.05f) /
        (min(backgroundLuminance, OnLightContent.luminance()) + 0.05f)
    val darkContrast = (max(backgroundLuminance, OnDarkContent.luminance()) + 0.05f) /
        (min(backgroundLuminance, OnDarkContent.luminance()) + 0.05f)
    return if (lightContrast >= darkContrast) OnLightContent else OnDarkContent
}

private fun hueDistance(first: Float, second: Float): Float {
    val difference = abs(first - second) % 360f
    return min(difference, 360f - difference)
}

private fun rgbToHsl(red: Float, green: Float, blue: Float): Hsl {
    val maximum = max(red, max(green, blue))
    val minimum = min(red, min(green, blue))
    val lightness = (maximum + minimum) / 2f
    val delta = maximum - minimum
    if (delta < 0.0001f) return Hsl(0f, 0f, lightness)

    val saturation = delta / (1f - abs(2f * lightness - 1f)).coerceAtLeast(0.0001f)
    val hue = when (maximum) {
        red -> ((green - blue) / delta + if (green < blue) 6f else 0f) * 60f
        green -> ((blue - red) / delta + 2f) * 60f
        else -> ((red - green) / delta + 4f) * 60f
    }
    return Hsl(((hue % 360f) + 360f) % 360f, saturation.coerceIn(0f, 1f), lightness)
}

private fun Color.toHsl(): Hsl = rgbToHsl(red, green, blue)

private fun hslToColor(hue: Float, saturation: Float, lightness: Float): Color {
    val normalizedHue = ((hue % 360f) + 360f) % 360f
    val safeSaturation = saturation.coerceIn(0f, 1f)
    val safeLightness = lightness.coerceIn(0f, 1f)
    val chroma = (1f - abs(2f * safeLightness - 1f)) * safeSaturation
    val hueSector = normalizedHue / 60f
    val intermediate = chroma * (1f - abs(hueSector % 2f - 1f))
    val (redPrime, greenPrime, bluePrime) = when {
        hueSector < 1f -> Triple(chroma, intermediate, 0f)
        hueSector < 2f -> Triple(intermediate, chroma, 0f)
        hueSector < 3f -> Triple(0f, chroma, intermediate)
        hueSector < 4f -> Triple(0f, intermediate, chroma)
        hueSector < 5f -> Triple(intermediate, 0f, chroma)
        else -> Triple(chroma, 0f, intermediate)
    }
    val match = safeLightness - chroma / 2f
    return Color(redPrime + match, greenPrime + match, bluePrime + match)
}
