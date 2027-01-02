package com.playbox.app.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundCropMathTest {
    private val frameWidth = 540f
    private val frameHeight = 960f

    @Test
    fun `cover scale fills the 9 by 16 frame`() {
        assertEquals(0.5f, BackgroundCropMath.coverScale(frameWidth, frameHeight, 1080, 1920), 0.0001f)
        assertEquals(0.96f, BackgroundCropMath.coverScale(frameWidth, frameHeight, 1000, 1000), 0.0001f)
        assertEquals(0.96f, BackgroundCropMath.coverScale(frameWidth, frameHeight, 1920, 1000), 0.0001f)
    }

    @Test
    fun `portrait image has no pan room and zoom adds pan room`() {
        val noZoom = BackgroundCropMath.maxOffset(frameWidth, frameHeight, 1080, 1920, 1f)
        assertEquals(0f, noZoom.first, 0.0001f)
        assertEquals(0f, noZoom.second, 0.0001f)

        val zoomed = BackgroundCropMath.maxOffset(frameWidth, frameHeight, 1080, 1920, 2f)
        assertEquals(270f, zoomed.first, 0.0001f)
        assertEquals(480f, zoomed.second, 0.0001f)
    }

    @Test
    fun `offsets are clamped to the cover content`() {
        val clamped = BackgroundCropMath.clampOffset(
            offsetX = 1000f,
            offsetY = -1000f,
            frameWidth = frameWidth,
            frameHeight = frameHeight,
            imageWidth = 1000,
            imageHeight = 1000,
            zoom = 1f,
        )
        assertEquals(210f, clamped.first, 0.0001f)
        assertEquals(0f, clamped.second, 0.0001f)
    }

    @Test
    fun `source rect covers the frame and stays inside the bitmap`() {
        val portrait = BackgroundCropMath.sourceRect(frameWidth, frameHeight, 1080, 1920, 1f, 0f, 0f)
        assertEquals(BackgroundCropRect(0, 0, 1080, 1920), portrait)

        val square = BackgroundCropMath.sourceRect(frameWidth, frameHeight, 1000, 1000, 1f, 0f, 0f)
        assertEquals(218, square.left)
        assertEquals(0, square.top)
        assertEquals(564, square.width)
        assertEquals(1000, square.height)
        assertTrue(square.left >= 0 && square.top >= 0)
        assertTrue(square.left + square.width <= 1000)
        assertTrue(square.top + square.height <= 1000)
    }

    @Test
    fun `draw bounds and source rect remain consistent under pan and zoom`() {
        val bounds = BackgroundCropMath.drawBounds(frameWidth, frameHeight, 1000, 1000, 2f, 100f, 50f)
        assertEquals(-590f, bounds[0], 0.0001f)
        assertEquals(-430f, bounds[1], 0.0001f)
        assertEquals(1920f, bounds[2], 0.0001f)
        assertEquals(1920f, bounds[3], 0.0001f)

        val rect = BackgroundCropMath.sourceRect(frameWidth, frameHeight, 1000, 1000, 2f, 100f, 50f)
        assertTrue(rect.width in 1..1000)
        assertTrue(rect.height in 1..1000)
        assertTrue(rect.left + rect.width <= 1000)
        assertTrue(rect.top + rect.height <= 1000)
    }
}
