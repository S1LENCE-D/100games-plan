package com.playbox.app.games.stacktower

import androidx.compose.runtime.Immutable
import kotlin.random.Random

/**
 * 塔身里的一个方块。横坐标与宽度都按游戏区宽度归一化到 0..1，方便 Canvas 直接换算像素。
 */
@Immutable
data class StackBlock(
    val centerX: Float,
    val width: Float,
) {
    val left: Float get() = centerX - width / 2f
    val right: Float get() = centerX + width / 2f
}

/** 一次落块的结果。 */
enum class StackDropResult {
    /** 与塔顶有重叠：切掉悬空部分，放上新方块。 */
    PLACED,

    /** 完全没有重叠：方块坠落，游戏结束。 */
    MISSED,

    /** 游戏已经结束，这次点击被忽略。 */
    IGNORED,
}

/**
 * 最近一次落块的细节，供界面把“被切掉的悬空部分”画成掉落碎片。
 *
 * [PLACED] 时 [placedCenter]/[placedWidth] 是新方块；[MISSED] 时 [placedWidth] 为 0，
 * [sourceCenter] 就是整块坠落的方块。
 */
@Immutable
data class StackDropInfo(
    val result: StackDropResult,
    val sourceCenter: Float,
    val sourceWidth: Float,
    val placedCenter: Float,
    val placedWidth: Float,
) {
    val sourceLeft: Float get() = sourceCenter - sourceWidth / 2f
    val sourceRight: Float get() = sourceCenter + sourceWidth / 2f
    val placedLeft: Float get() = placedCenter - placedWidth / 2f
    val placedRight: Float get() = placedCenter + placedWidth / 2f

    /** 左侧被切掉、应当坠落的宽度。 */
    val leftOverhang: Float get() = (placedLeft - sourceLeft).coerceAtLeast(0f)

    /** 右侧被切掉、应当坠落的宽度。 */
    val rightOverhang: Float get() = (sourceRight - placedRight).coerceAtLeast(0f)
}

/**
 * 叠叠塔的纯 Kotlin 引擎。
 *
 * 玩法：移动方块在塔顶上方左右往返滑动，玩家点击后落下。
 * 与塔顶方块重叠的部分保留并成为新的塔顶，悬空部分被切掉坠落；
 * 完全没有重叠则方块坠落、游戏结束。每叠上一块得 1 分，速度随分数逐渐加快。
 *
 * 所有横向坐标都以游戏区宽度归一化到 0..1，左右边界为 0 与 1。
 * 传入相同 [seed] 的两个引擎会产生完全相同的序列，便于测试。
 */
class StackTowerEngine(seed: Long = Random.nextLong()) {

    private val random = Random(seed)
    private val towerBlocks = mutableListOf<StackBlock>()

    /** 塔身方块，从底座（索引 0）到塔顶（最后一个）。 */
    val blocks: List<StackBlock> get() = towerBlocks.toList()

    /** 当前移动方块的中心横坐标（归一化）。 */
    var movingCenter: Float = BASE_CENTER
        private set

    /** 当前移动方块的宽度（归一化），始终等于当前塔顶宽度。 */
    var movingWidth: Float = BASE_WIDTH
        private set

    /** 移动方向：+1 向右，-1 向左。 */
    var movingDirection: Int = 1
        private set

    /** 已叠上的方块数（不含底座）。 */
    var score: Int = 0
        private set

    /** 当前移动速度，单位：游戏区宽度 / 秒。随 [score] 线性增加，封顶 [MAX_SPEED]。 */
    val speed: Float
        get() = (BASE_SPEED + score * SPEED_STEP).coerceAtMost(MAX_SPEED)

    var isGameOver: Boolean = false
        private set

    /** 落空时整块坠落的方块；未落空时为 null。 */
    var missedBlock: StackBlock? = null
        private set

    /** 最近一次落块的细节；重置后为 null。 */
    var lastDrop: StackDropInfo? = null
        private set

    val movingLeft: Float get() = movingCenter - movingWidth / 2f
    val movingRight: Float get() = movingCenter + movingWidth / 2f

    init {
        reset()
    }

    /**
     * 推进 [deltaSeconds] 秒：移动方块按当前速度滑动，碰到边界就反弹。
     * 单次最多推进 [MAX_STEP_SECONDS]，避免卡顿后瞬移；游戏结束后不再移动。
     */
    fun advance(deltaSeconds: Float) {
        if (isGameOver || deltaSeconds <= 0f) return
        val step = deltaSeconds.coerceAtMost(MAX_STEP_SECONDS)
        val minCenter = movingWidth / 2f
        val maxCenter = 1f - movingWidth / 2f
        if (maxCenter <= minCenter) {
            movingCenter = BASE_CENTER
            return
        }
        var next = movingCenter + movingDirection * speed * step
        var guard = 0
        while ((next < minCenter || next > maxCenter) && guard < 4) {
            if (next < minCenter) {
                next = minCenter + (minCenter - next)
                movingDirection = 1
            } else {
                next = maxCenter - (next - maxCenter)
                movingDirection = -1
            }
            guard++
        }
        movingCenter = next.coerceIn(minCenter, maxCenter)
    }

    /**
     * 在当前位置落下方块。
     *
     * @return [StackDropResult.PLACED] 成功叠上；[StackDropResult.MISSED] 落空并结束；
     * [StackDropResult.IGNORED] 游戏已结束。
     */
    fun drop(): StackDropResult {
        if (isGameOver) return StackDropResult.IGNORED
        val top = towerBlocks.last()
        val sourceCenter = movingCenter
        val sourceWidth = movingWidth
        val sourceLeft = sourceCenter - sourceWidth / 2f
        val sourceRight = sourceCenter + sourceWidth / 2f
        val overlapLeft = maxOf(sourceLeft, top.left)
        val overlapRight = minOf(sourceRight, top.right)
        val overlapWidth = overlapRight - overlapLeft
        if (overlapWidth <= 0f) {
            missedBlock = StackBlock(sourceCenter, sourceWidth)
            isGameOver = true
            lastDrop = StackDropInfo(
                result = StackDropResult.MISSED,
                sourceCenter = sourceCenter,
                sourceWidth = sourceWidth,
                placedCenter = sourceCenter,
                placedWidth = 0f,
            )
            return StackDropResult.MISSED
        }
        val placed = StackBlock(
            centerX = (overlapLeft + overlapRight) / 2f,
            width = overlapWidth,
        )
        towerBlocks.add(placed)
        score = towerBlocks.size - 1
        lastDrop = StackDropInfo(
            result = StackDropResult.PLACED,
            sourceCenter = sourceCenter,
            sourceWidth = sourceWidth,
            placedCenter = placed.centerX,
            placedWidth = placed.width,
        )
        spawnMovingBlock(placed.width)
        return StackDropResult.PLACED
    }

    /** 重新开始：恢复底座、清空得分与落块信息，随机数流继续向后走。 */
    fun reset() {
        towerBlocks.clear()
        towerBlocks.add(StackBlock(BASE_CENTER, BASE_WIDTH))
        score = 0
        isGameOver = false
        missedBlock = null
        lastDrop = null
        spawnMovingBlock(BASE_WIDTH)
    }

    private fun spawnMovingBlock(width: Float) {
        movingWidth = width
        if (random.nextBoolean()) {
            movingCenter = width / 2f
            movingDirection = 1
        } else {
            movingCenter = 1f - width / 2f
            movingDirection = -1
        }
    }

    companion object {
        /** 底座宽度（占游戏区宽度的比例）。 */
        const val BASE_WIDTH = 0.56f

        /** 底座中心（以及游戏区水平中心）。 */
        const val BASE_CENTER = 0.5f

        /** 初始移动速度（游戏区宽度 / 秒）。 */
        const val BASE_SPEED = 0.58f

        /** 每叠上一块增加的速度。 */
        const val SPEED_STEP = 0.05f

        /** 速度上限。 */
        const val MAX_SPEED = 1.65f

        /** 单次 [advance] 最多推进的秒数，避免卡顿后移动方块瞬移或穿墙。 */
        const val MAX_STEP_SECONDS = 0.1f
    }
}
