package com.playbox.app.ui.screens.settings

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Pure geometry for the background cropper. Keeping this arithmetic independent of
 * Android views lets us unit-test the "cover + pan + zoom" contract on the JVM.
 */
internal data class BackgroundCropRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

internal object BackgroundCropMath {
    fun coverScale(frameWidth: Float, frameHeight: Float, imageWidth: Int, imageHeight: Int): Float {
        require(imageWidth > 0 && imageHeight > 0) { "Image dimensions must be positive" }
        return max(frameWidth / imageWidth, frameHeight / imageHeight)
    }

    /** Maximum absolute pan on each axis, in frame pixels, for the given zoom. */
    fun maxOffset(
        frameWidth: Float,
        frameHeight: Float,
        imageWidth: Int,
        imageHeight: Int,
        zoom: Float,
    ): Pair<Float, Float> {
        val scale = coverScale(frameWidth, frameHeight, imageWidth, imageHeight) * zoom.coerceAtLeast(1f)
        return Pair(
            ((imageWidth * scale - frameWidth) / 2f).coerceAtLeast(0f),
            ((imageHeight * scale - frameHeight) / 2f).coerceAtLeast(0f),
        )
    }

    fun clampOffset(
        offsetX: Float,
        offsetY: Float,
        frameWidth: Float,
        frameHeight: Float,
        imageWidth: Int,
        imageHeight: Int,
        zoom: Float,
    ): Pair<Float, Float> {
        val max = maxOffset(frameWidth, frameHeight, imageWidth, imageHeight, zoom)
        return Pair(
            offsetX.coerceIn(-max.first, max.first),
            offsetY.coerceIn(-max.second, max.second),
        )
    }

    /** Source pixels covered by the crop frame after cover-scale, zoom and pan. */
    fun sourceRect(
        frameWidth: Float,
        frameHeight: Float,
        imageWidth: Int,
        imageHeight: Int,
        zoom: Float,
        offsetX: Float,
        offsetY: Float,
    ): BackgroundCropRect {
        val scale = coverScale(frameWidth, frameHeight, imageWidth, imageHeight) * zoom.coerceAtLeast(1f)
        val contentWidth = imageWidth * scale
        val contentHeight = imageHeight * scale
        val clamped = clampOffset(offsetX, offsetY, frameWidth, frameHeight, imageWidth, imageHeight, zoom)
        val drawLeft = (frameWidth - contentWidth) / 2f + clamped.first
        val drawTop = (frameHeight - contentHeight) / 2f + clamped.second

        val rawLeft = (-drawLeft / scale).coerceIn(0f, (imageWidth - 1).toFloat())
        val rawTop = (-drawTop / scale).coerceIn(0f, (imageHeight - 1).toFloat())
        val rawRight = ((frameWidth - drawLeft) / scale).coerceIn(rawLeft + 1f, imageWidth.toFloat())
        val rawBottom = ((frameHeight - drawTop) / scale).coerceIn(rawTop + 1f, imageHeight.toFloat())

        val left = floor(rawLeft).toInt().coerceIn(0, imageWidth - 1)
        val top = floor(rawTop).toInt().coerceIn(0, imageHeight - 1)
        val right = ceil(rawRight).toInt().coerceIn(left + 1, imageWidth)
        val bottom = ceil(rawBottom).toInt().coerceIn(top + 1, imageHeight)
        return BackgroundCropRect(
            left = left,
            top = top,
            width = right - left,
            height = bottom - top,
        )
    }

    /** Draw destination for [sourceRect] within the crop frame (used by the preview canvas). */
    fun drawBounds(
        frameWidth: Float,
        frameHeight: Float,
        imageWidth: Int,
        imageHeight: Int,
        zoom: Float,
        offsetX: Float,
        offsetY: Float,
    ): FloatArray {
        val scale = coverScale(frameWidth, frameHeight, imageWidth, imageHeight) * zoom.coerceAtLeast(1f)
        val contentWidth = imageWidth * scale
        val contentHeight = imageHeight * scale
        val clamped = clampOffset(offsetX, offsetY, frameWidth, frameHeight, imageWidth, imageHeight, zoom)
        val left = (frameWidth - contentWidth) / 2f + clamped.first
        val top = (frameHeight - contentHeight) / 2f + clamped.second
        return floatArrayOf(left, top, contentWidth, contentHeight)
    }
}
