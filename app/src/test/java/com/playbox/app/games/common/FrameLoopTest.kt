package com.playbox.app.games.common

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameLoopTest {

    @Test
    fun `60Hz frame interval rounds to 17ms`() {
        val delta = FrameLoop.frameDeltaMillis(
            previousFrameNanos = 1_000_000_000L,
            frameTimeNanos = 1_016_666_667L,
        )
        assertEquals(17L, delta)
    }

    @Test
    fun `120Hz frame interval rounds to 8ms`() {
        val delta = FrameLoop.frameDeltaMillis(
            previousFrameNanos = 1_000_000_000L,
            frameTimeNanos = 1_008_333_333L,
        )
        assertEquals(8L, delta)
    }

    @Test
    fun `first frame without previous timestamp does not advance`() {
        val delta = FrameLoop.frameDeltaMillis(
            previousFrameNanos = 0L,
            frameTimeNanos = 1_000_000_000L,
        )
        assertEquals(0L, delta)
    }

    @Test
    fun `same or backward timestamp does not advance`() {
        assertEquals(0L, FrameLoop.frameDeltaMillis(1_000_000_000L, 1_000_000_000L))
        assertEquals(0L, FrameLoop.frameDeltaMillis(1_000_000_000L, 999_000_000L))
    }

    @Test
    fun `long stall is clamped to max frame delta`() {
        val delta = FrameLoop.frameDeltaMillis(
            previousFrameNanos = 1_000_000_000L,
            frameTimeNanos = 1_260_000_000L,
        )
        assertEquals(FrameLoop.MAX_FRAME_DELTA_MILLIS, delta)
    }
}
