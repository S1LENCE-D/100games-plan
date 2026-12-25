package com.playbox.app.games.stacktower

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StackTowerEngineTest {

    @Test
    fun `new engine starts with a base block and a moving block at an edge`() {
        val engine = StackTowerEngine(seed = 1L)

        assertEquals(1, engine.blocks.size)
        val base = engine.blocks.first()
        assertEquals(StackTowerEngine.BASE_CENTER, base.centerX, 0f)
        assertEquals(StackTowerEngine.BASE_WIDTH, base.width, 0f)

        assertEquals(0, engine.score)
        assertFalse(engine.isGameOver)
        assertEquals(StackTowerEngine.BASE_SPEED, engine.speed, 0f)
        assertNull(engine.lastDrop)
        assertNull(engine.missedBlock)

        // 初始移动方块宽度等于底座宽度，紧贴左边界或右边界出生，方向朝向场内。
        assertEquals(StackTowerEngine.BASE_WIDTH, engine.movingWidth, 0f)
        assertTrue(engine.movingDirection == 1 || engine.movingDirection == -1)
        val expectedCenter = if (engine.movingDirection == 1) {
            engine.movingWidth / 2f
        } else {
            1f - engine.movingWidth / 2f
        }
        assertEquals(expectedCenter, engine.movingCenter, 0f)
        // 初始位置与底座有充足重叠。
        assertTrue(engine.movingLeft < base.right - 0.2f)
        assertTrue(engine.movingRight > base.left + 0.2f)
    }

    @Test
    fun `drop at spawn edge keeps the overlap and slices off the overhang`() {
        val engine = StackTowerEngine(seed = 11L)
        val base = engine.blocks.last()
        val sourceCenter = engine.movingCenter
        val sourceWidth = engine.movingWidth

        val result = engine.drop()

        assertEquals(StackDropResult.PLACED, result)
        assertEquals(2, engine.blocks.size)
        assertEquals(1, engine.score)
        assertFalse(engine.isGameOver)
        assertNull(engine.missedBlock)

        // 从边界落下时重叠宽度 = 1.5 * 底座宽 - 0.5 = 0.34。
        val placed = engine.blocks.last()
        val expectedWidth = 1.5f * StackTowerEngine.BASE_WIDTH - 0.5f
        assertEquals(expectedWidth, placed.width, 1e-4f)
        assertTrue(placed.width < base.width)

        // 新方块与底座贴边：落在左侧保留底座右边缘，落在右侧保留底座左边缘。
        val drop = requireNotNull(engine.lastDrop)
        assertEquals(StackDropResult.PLACED, drop.result)
        assertEquals(sourceCenter, drop.sourceCenter, 0f)
        assertEquals(sourceWidth, drop.sourceWidth, 0f)
        assertEquals(placed.centerX, drop.placedCenter, 0f)
        assertEquals(placed.width, drop.placedWidth, 0f)
        assertEquals(sourceWidth - placed.width, drop.leftOverhang + drop.rightOverhang, 1e-4f)
        assertTrue(drop.leftOverhang + drop.rightOverhang > 0.2f)
        if (sourceCenter < 0.5f) {
            assertEquals(base.left, placed.left, 1e-4f)
            assertTrue(drop.leftOverhang > 0f)
            assertEquals(0f, drop.rightOverhang, 1e-4f)
        } else {
            assertEquals(base.right, placed.right, 1e-4f)
            assertTrue(drop.rightOverhang > 0f)
            assertEquals(0f, drop.leftOverhang, 1e-4f)
        }

        // 下一个移动方块宽度等于新塔顶宽度，并从边界重新出发。
        assertEquals(placed.width, engine.movingWidth, 0f)
        assertTrue(engine.movingCenter >= engine.movingWidth / 2f - 1e-4f)
        assertTrue(engine.movingCenter <= 1f - engine.movingWidth / 2f + 1e-4f)
    }

    @Test
    fun `perfectly aligned drop keeps almost the whole block`() {
        val engine = StackTowerEngine(seed = 5L)
        val sourceWidth = engine.movingWidth

        engine.advanceToCenter(0.5f)
        val result = engine.drop()

        assertEquals(StackDropResult.PLACED, result)
        assertEquals(1, engine.score)
        val placed = engine.blocks.last()
        assertEquals(0.5f, placed.centerX, 0.002f)
        assertEquals(sourceWidth, placed.width, 0.005f)
        assertTrue(placed.width >= StackTowerEngine.BASE_WIDTH - 0.005f)

        val drop = requireNotNull(engine.lastDrop)
        assertEquals(StackDropResult.PLACED, drop.result)
        assertEquals(sourceWidth - placed.width, drop.leftOverhang + drop.rightOverhang, 1e-4f)
        assertTrue(drop.leftOverhang + drop.rightOverhang <= 0.005f)
        // 对齐后塔顶宽度几乎不变，下一块仍在原宽度上滑动。
        assertEquals(sourceWidth, engine.movingWidth, 0.005f)
    }

    @Test
    fun `thin overlap shrinks the tower to the intersecting slice`() {
        val engine = StackTowerEngine(seed = 21L)
        // 先在出生点立即落下，把塔顶缩窄并推向一侧。
        assertEquals(StackDropResult.PLACED, engine.drop())
        val top = engine.blocks.last()
        assertTrue(top.width < StackTowerEngine.BASE_WIDTH)

        // 滑到与塔顶同侧（偏窄一侧）的边界再落下，只保留很薄的重叠部分。
        val edgeCenter = if (top.centerX < 0.5f) engine.movingWidth / 2f else 1f - engine.movingWidth / 2f
        engine.advanceToCenter(edgeCenter, tolerance = 0.001f)

        val sourceCenter = engine.movingCenter
        val sourceWidth = engine.movingWidth
        val overlapLeft = maxOf(sourceCenter - sourceWidth / 2f, top.left)
        val overlapRight = minOf(sourceCenter + sourceWidth / 2f, top.right)
        val expectedWidth = overlapRight - overlapLeft
        assertTrue("expected a positive overlap but was $expectedWidth", expectedWidth > 0f)
        assertTrue("expected a thin slice but was $expectedWidth", expectedWidth < top.width * 0.6f)

        val result = engine.drop()

        assertEquals(StackDropResult.PLACED, result)
        val placed = engine.blocks.last()
        assertEquals((overlapLeft + overlapRight) / 2f, placed.centerX, 1e-4f)
        assertEquals(expectedWidth, placed.width, 1e-4f)
        assertEquals(2, engine.score)
        assertEquals(3, engine.blocks.size)
        val drop = requireNotNull(engine.lastDrop)
        assertEquals(StackDropResult.PLACED, drop.result)
        assertEquals(sourceWidth - expectedWidth, drop.leftOverhang + drop.rightOverhang, 1e-4f)
        assertTrue(drop.leftOverhang + drop.rightOverhang > 0f)
    }

    @Test
    fun `missing the tower ends the game and ignores further input`() {
        val engine = StackTowerEngine(seed = 77L)

        engine.forceMiss()

        assertEquals(1, engine.score)
        assertTrue(engine.isGameOver)
        assertEquals(2, engine.blocks.size)
        val missed = requireNotNull(engine.missedBlock)
        assertEquals(engine.movingWidth, missed.width, 0f)
        assertEquals(engine.movingCenter, missed.centerX, 0f)
        val top = engine.blocks.last()
        assertTrue(missed.right <= top.left + 1e-4f || missed.left >= top.right - 1e-4f)

        val drop = requireNotNull(engine.lastDrop)
        assertEquals(StackDropResult.MISSED, drop.result)
        assertEquals(0f, drop.placedWidth, 0f)
        assertEquals(missed.width, drop.sourceWidth, 0f)

        // 游戏结束后：时间不再推进、点击被忽略、塔身与分数保持不变。
        val center = engine.movingCenter
        val blocks = engine.blocks
        engine.advance(5f)
        assertEquals(center, engine.movingCenter, 0f)
        assertEquals(StackDropResult.IGNORED, engine.drop())
        assertEquals(blocks, engine.blocks)
        assertEquals(1, engine.score)
        assertTrue(engine.isGameOver)
    }

    @Test
    fun `reset restores a fresh playable tower after a miss`() {
        val engine = StackTowerEngine(seed = 2024L)
        engine.forceMiss()
        assertTrue(engine.isGameOver)
        assertEquals(1, engine.score)

        engine.reset()

        assertEquals(1, engine.blocks.size)
        val base = engine.blocks.first()
        assertEquals(StackTowerEngine.BASE_CENTER, base.centerX, 0f)
        assertEquals(StackTowerEngine.BASE_WIDTH, base.width, 0f)
        assertEquals(0, engine.score)
        assertEquals(StackTowerEngine.BASE_SPEED, engine.speed, 0f)
        assertFalse(engine.isGameOver)
        assertNull(engine.missedBlock)
        assertNull(engine.lastDrop)
        assertEquals(StackTowerEngine.BASE_WIDTH, engine.movingWidth, 0f)
        assertTrue(engine.movingCenter >= engine.movingWidth / 2f)
        assertTrue(engine.movingCenter <= 1f - engine.movingWidth / 2f)
        assertTrue(engine.movingDirection == 1 || engine.movingDirection == -1)

        // 重置后可以直接再开一局，并再次落空。
        engine.forceMiss()
        assertEquals(1, engine.score)
        assertTrue(engine.isGameOver)
        assertEquals(2, engine.blocks.size)
    }

    @Test
    fun `speed grows with every placed block and caps at the maximum`() {
        val engine = StackTowerEngine(seed = 31L)
        assertEquals(StackTowerEngine.BASE_SPEED, engine.speed, 0f)
        var previousSpeed = engine.speed
        val rounds = 24

        repeat(rounds) { index ->
            engine.advanceToCenter(engine.blocks.last().centerX, tolerance = 0.002f)
            assertEquals(StackDropResult.PLACED, engine.drop())

            assertEquals(index + 1, engine.score)
            val expected = (StackTowerEngine.BASE_SPEED + engine.score * StackTowerEngine.SPEED_STEP)
                .coerceAtMost(StackTowerEngine.MAX_SPEED)
            assertEquals(expected, engine.speed, 1e-4f)
            assertTrue(engine.speed >= previousSpeed)
            previousSpeed = engine.speed
        }

        assertEquals(StackTowerEngine.MAX_SPEED, engine.speed, 1e-4f)
        assertTrue(engine.speed > StackTowerEngine.BASE_SPEED)
        assertEquals(rounds + 1, engine.blocks.size)
        assertFalse(engine.isGameOver)
    }

    @Test
    fun `same seed produces an identical sequence`() {
        val first = StackTowerEngine(seed = 20240607L)
        val second = StackTowerEngine(seed = 20240607L)

        runScript(first)
        runScript(second)

        assertEquals(first.blocks, second.blocks)
        assertEquals(first.score, second.score)
        assertEquals(first.isGameOver, second.isGameOver)
        assertEquals(first.movingCenter, second.movingCenter, 0f)
        assertEquals(first.movingWidth, second.movingWidth, 0f)
        assertEquals(first.movingDirection, second.movingDirection)
        assertEquals(first.speed, second.speed, 0f)
        assertEquals(first.lastDrop, second.lastDrop)
        assertEquals(first.missedBlock, second.missedBlock)
        assertTrue(first.score >= 1)
        assertEquals(first.score + 1, first.blocks.size)
    }

    /** 反复推进并落块；无论中途是否落空，两次执行必须得到完全一致的状态。 */
    private fun runScript(engine: StackTowerEngine) {
        repeat(4) { round ->
            engine.advance(0.25f + round * 0.07f)
            engine.drop()
        }
    }

    /**
     * 以 1ms 为步长推进，直到移动方块中心进入 [targetX] ± [tolerance]。
     * 每步都检查方块仍在游戏区边界内，顺便验证反弹不会越界。
     */
    private fun StackTowerEngine.advanceToCenter(
        targetX: Float,
        tolerance: Float = 0.002f,
        maxSteps: Int = 20_000,
    ) {
        var steps = 0
        while (steps++ < maxSteps && abs(movingCenter - targetX) > tolerance) {
            advance(0.001f)
            assertInsideField()
        }
        assertTrue(
            "moving block did not reach $targetX within $maxSteps steps (center=$movingCenter)",
            abs(movingCenter - targetX) <= tolerance,
        )
    }

    /**
     * 先立即落下一块把塔顶缩窄并推向一侧，再把移动方块滑到与塔顶完全错开的位置落下，
     * 制造一次必定落空。
     */
    private fun StackTowerEngine.forceMiss() {
        if (score == 0) {
            assertEquals(StackDropResult.PLACED, drop())
        }
        val top = blocks.last()
        var steps = 0
        while (steps++ < 20_000) {
            val left = movingCenter - movingWidth / 2f
            val right = movingCenter + movingWidth / 2f
            if (right <= top.left || left >= top.right) break
            advance(0.001f)
            assertInsideField()
        }
        assertEquals(StackDropResult.MISSED, drop())
    }

    private fun StackTowerEngine.assertInsideField() {
        val half = movingWidth / 2f
        assertTrue("movingCenter=$movingCenter is outside [ $half, ${1f - half} ]", movingCenter >= half - 1e-4f)
        assertTrue("movingCenter=$movingCenter is outside [ $half, ${1f - half} ]", movingCenter <= 1f - half + 1e-4f)
    }
}
