package com.playbox.app.games.common

import android.view.Choreographer
import kotlin.math.roundToLong

/**
 * 跟随屏幕刷新（vsync）的实时游戏循环。
 *
 * 每次收到 Choreographer 的帧回调，就把相邻两帧的真实时间差交给 [onFrame] 推进引擎，
 * 代替原来 `delay(16)` + 写死 16ms 的定时循环：
 * - 高刷新率屏幕上更新点和帧边界对齐，不会因为 16ms 落在帧中间而产生抖动；
 * - 掉帧时按真实流逝时间推进，游戏速度不会整体变慢；
 * - 首帧没有上一帧可比较，只记录时间戳，不推进。
 *
 * 只在主线程调用 [start] / [stop]。
 */
class FrameLoop(
    private val onFrame: (deltaMillis: Long) -> Unit,
) {
    private var running = false
    private var lastFrameNanos = 0L

    private val choreographer: Choreographer by lazy(LazyThreadSafetyMode.NONE) {
        Choreographer.getInstance()
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            val deltaMillis = frameDeltaMillis(lastFrameNanos, frameTimeNanos)
            lastFrameNanos = frameTimeNanos
            if (deltaMillis > 0L) {
                onFrame(deltaMillis)
            }
            if (running) {
                choreographer.postFrameCallback(this)
            }
        }
    }

    fun start() {
        if (running) return
        running = true
        lastFrameNanos = 0L
        choreographer.postFrameCallback(frameCallback)
    }

    fun stop() {
        if (!running) return
        running = false
        choreographer.removeFrameCallback(frameCallback)
    }

    companion object {
        /** 一帧间隔的下限，避免异常时间戳推进 0ms 造成空转。 */
        const val MIN_FRAME_DELTA_MILLIS = 1L

        /** 一帧间隔的上限，卡顿很久后恢复时不会一次性推进过长时间。 */
        const val MAX_FRAME_DELTA_MILLIS = 50L

        /**
         * 根据相邻两帧的显示时间戳（纳秒）计算这一帧的毫秒间隔。
         * 首次回调（[previousFrameNanos] 无效）或时间戳倒退时返回 0，表示这一帧不推进。
         */
        fun frameDeltaMillis(previousFrameNanos: Long, frameTimeNanos: Long): Long {
            if (previousFrameNanos <= 0L || frameTimeNanos <= previousFrameNanos) return 0L
            return ((frameTimeNanos - previousFrameNanos) / 1_000_000.0)
                .roundToLong()
                .coerceIn(MIN_FRAME_DELTA_MILLIS, MAX_FRAME_DELTA_MILLIS)
        }
    }
}
