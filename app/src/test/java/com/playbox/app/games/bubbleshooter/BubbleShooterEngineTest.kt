package com.playbox.app.games.bubbleshooter

import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BubbleShooterEngineTest {

    @Test
    fun neighborGeometryMatchesOffsetHexGrid() {
        val engine = BubbleShooterEngine(seed = 1L, initialRows = 0)

        assertEquals(10, BubbleShooterEngine.cellsInRow(0))
        assertEquals(9, BubbleShooterEngine.cellsInRow(1))

        // 偶数行：左上/左下有效，右上/右下越界。
        assertEquals(listOf(BubbleCell(0, 1), BubbleCell(1, 0)), engine.neighbors(0, 0))
        // 奇数行：左上/右上有效，左下/右下越界。
        assertEquals(
            listOf(
                BubbleCell(1, 1),
                BubbleCell(0, 0),
                BubbleCell(0, 1),
                BubbleCell(2, 0),
                BubbleCell(2, 1),
            ),
            engine.neighbors(1, 0),
        )
        // 偶数行中部：贴顶导致两个上方邻格越界，其余四格齐全。
        assertEquals(
            listOf(BubbleCell(0, 3), BubbleCell(0, 5), BubbleCell(1, 3), BubbleCell(1, 4)),
            engine.neighbors(0, 4),
        )
        // 奇数行右边界：右侧与右下越界。
        assertEquals(
            listOf(
                BubbleCell(1, 7),
                BubbleCell(0, 8),
                BubbleCell(0, 9),
                BubbleCell(2, 8),
                BubbleCell(2, 9),
            ),
            engine.neighbors(1, 8),
        )
        // 底部两行与最右列的非对称边界。
        assertEquals(
            listOf(BubbleCell(2, 1), BubbleCell(1, 0), BubbleCell(3, 0)),
            engine.neighbors(2, 0),
        )
        assertEquals(listOf(BubbleCell(0, 8), BubbleCell(1, 8)), engine.neighbors(0, 9))
        assertEquals(listOf(BubbleCell(12, 8), BubbleCell(11, 8)), engine.neighbors(12, 9))
        assertTrue(engine.neighbors(13, 0).isEmpty())
        assertTrue(engine.neighbors(1, 9).isEmpty())

        // 邻居关系对称，且任意相邻格心距离都是 2（恰好相切）。
        for (row in 0 until BubbleShooterEngine.ROWS) {
            for (col in 0 until BubbleShooterEngine.cellsInRow(row)) {
                val cell = BubbleCell(row, col)
                for (neighbor in engine.neighbors(row, col)) {
                    assertTrue(
                        "$neighbor 应是 $cell 的邻居",
                        cell in engine.neighbors(neighbor.row, neighbor.col),
                    )
                    val dx = BubbleShooterEngine.cellCenterX(row, col) -
                        BubbleShooterEngine.cellCenterX(neighbor.row, neighbor.col)
                    val dy = BubbleShooterEngine.cellCenterY(row) -
                        BubbleShooterEngine.cellCenterY(neighbor.row)
                    assertEquals(2.0, sqrt(dx * dx + dy * dy).toDouble(), 0.001)
                }
            }
        }
    }

    @Test
    fun matchThreePopsAndScores() {
        val engine = BubbleShooterEngine.fromRows(
            rows = rowsOf(0 to listOf(0, 0, null, null, null, null, null, 2)),
            colorCount = 3,
            currentColor = 0,
            nextColor = 1,
        )

        // 连通块识别：两颗同色 0 相连成块，孤立的 2 单独成块。
        assertEquals(listOf(BubbleCell(0, 0), BubbleCell(0, 1)), engine.findCluster(0, 0))
        assertEquals(listOf(BubbleCell(0, 7)), engine.findCluster(0, 7))

        engine.aimAt(5f, 1f)
        assertTrue(engine.shoot())
        engine.advance(4f)

        val outcome = requireNotNull(engine.lastOutcome) { "射击落地后应产生结算结果" }
        assertEquals(BubbleCell(0, 2), outcome.attached)
        assertEquals(3, outcome.popped.size)
        assertTrue(outcome.fallen.isEmpty())
        assertEquals(30, outcome.scoreGained)
        assertEquals(30, engine.score)
        assertEquals(3, engine.poppedCount)
        assertEquals(0, engine.fallenCount)
        assertFalse(engine.isGameOver)
        assertFalse(engine.isCleared)
        assertNull(engine.colorAt(0, 0))
        assertNull(engine.colorAt(0, 1))
        assertNull(engine.colorAt(0, 2))
        assertEquals(2, engine.colorAt(0, 7))
        // 下一颗从场上仍存在的颜色（只剩 2）中抽取，当前泡泡换成原定的下一颗。
        assertEquals(1, engine.currentColor)
        assertEquals(2, engine.nextColor)
        assertEquals(1, engine.shotsFired)
    }

    @Test
    fun noMatchKeepsAttachedBubble() {
        val engine = BubbleShooterEngine.fromRows(
            rows = rowsOf(0 to listOf(0, 1, null, null, null, null, null, 2)),
            colorCount = 3,
            currentColor = 0,
            nextColor = 1,
        )
        engine.aimAt(5f, 1f)
        assertTrue(engine.shoot())
        engine.advance(4f)

        val outcome = requireNotNull(engine.lastOutcome) { "射击落地后应产生结算结果" }
        assertEquals(BubbleCell(0, 2), outcome.attached)
        assertTrue(outcome.popped.isEmpty())
        assertTrue(outcome.fallen.isEmpty())
        assertEquals(0, outcome.scoreGained)
        assertEquals(0, engine.score)
        assertEquals(0, engine.poppedCount)
        assertEquals(0, engine.fallenCount)
        // 只吸附一颗，不触发消除或掉落。
        assertEquals(0, engine.colorAt(0, 2))
        assertEquals(1, engine.colorAt(0, 1))
        assertEquals(2, engine.colorAt(0, 7))
        assertFalse(engine.isGameOver)
        assertEquals(1, engine.currentColor)
        assertTrue(engine.nextColor in 0..2)
    }

    @Test
    fun floatingBubblesFallAfterPop() {
        val engine = BubbleShooterEngine.fromRows(
            rows = rowsOf(
                0 to listOf(0, 0, null, null, null, null, null, null, 2),
                1 to listOf(1),
            ),
            colorCount = 3,
            currentColor = 0,
            nextColor = 1,
        )
        assertTrue(engine.findFloating().isEmpty())

        engine.aimAt(5f, 1f)
        assertTrue(engine.shoot())
        engine.advance(4f)

        val outcome = requireNotNull(engine.lastOutcome) { "射击落地后应产生结算结果" }
        assertEquals(BubbleCell(0, 2), outcome.attached)
        assertEquals(3, outcome.popped.size)
        // 第 1 行第 0 列只连着被消除的两颗，失去顶部支撑后掉落。
        assertEquals(listOf(BubbleCell(1, 0)), outcome.fallen)
        // 3 颗消除 = 30 分，1 颗掉落 = 20 分。
        assertEquals(50, outcome.scoreGained)
        assertEquals(50, engine.score)
        assertEquals(3, engine.poppedCount)
        assertEquals(1, engine.fallenCount)
        assertNull(engine.colorAt(1, 0))
        // 顶行的 2 始终连着顶部，不参与掉落。
        assertEquals(2, engine.colorAt(0, 8))
        assertTrue(engine.findFloating().isEmpty())
        assertFalse(engine.isGameOver)
        assertEquals(1, engine.currentColor)
        assertEquals(2, engine.nextColor)
    }

    @Test
    fun bubbleReachingBottomRowEndsGame() {
        val engine = BubbleShooterEngine.fromRows(
            rows = rowsOf(
                10 to List<Int?>(10) { 1 },
                11 to List<Int?>(9) { 1 },
            ),
            colorCount = 3,
            currentColor = 0,
            nextColor = 1,
        )
        assertFalse(engine.isGameOver)

        // 竖直向上发射：撞到第 11 行后吸附到第 12 行（警戒行）中间的格子。
        engine.aimAt(10f, 23f)
        assertTrue(engine.shoot())
        engine.advance(4f)

        val outcome = requireNotNull(engine.lastOutcome) { "射击落地后应产生结算结果" }
        assertEquals(BubbleCell(12, 4), outcome.attached)
        assertTrue(outcome.popped.isEmpty())
        assertTrue(outcome.fallen.isEmpty())
        assertEquals(0, outcome.scoreGained)
        assertTrue(engine.isGameOver)
        assertFalse(engine.isCleared)
        assertEquals(0, engine.score)
        assertEquals(1, engine.shotsFired)
        // 结束后不再接受发射或瞄准。
        assertFalse(engine.shoot())
        engine.aimAt(0f, 0f)
        assertEquals(0.0, engine.aimAngle.toDouble(), 0.0)
        assertNull(engine.projectile)
    }

    @Test
    fun clearingBoardAwardsBonusAndEndsGame() {
        val engine = BubbleShooterEngine.fromRows(
            rows = rowsOf(0 to listOf(0, 0)),
            colorCount = 3,
            currentColor = 0,
            nextColor = 1,
        )
        engine.aimAt(5f, 1f)
        assertTrue(engine.shoot())
        engine.advance(4f)

        val outcome = requireNotNull(engine.lastOutcome) { "射击落地后应产生结算结果" }
        assertEquals(BubbleCell(0, 2), outcome.attached)
        assertEquals(3, outcome.popped.size)
        assertTrue(outcome.fallen.isEmpty())
        assertTrue(outcome.clearedBoard)
        // 3 颗消除 = 30 分，清空奖励 = 100 分。
        assertEquals(130, outcome.scoreGained)
        assertEquals(130, engine.score)
        assertEquals(3, engine.poppedCount)
        assertTrue(engine.isCleared)
        assertTrue(engine.isGameOver)
        assertNull(engine.colorAt(0, 2))
        assertTrue(engine.findFloating().isEmpty())
        assertFalse(engine.shoot())
        assertTrue(engine.previewAim().isEmpty())
    }

    @Test
    fun previewMatchesActualLanding() {
        val engine = BubbleShooterEngine.fromRows(
            rows = rowsOf(0 to listOf(0, 0, null, null, null, null, null, 2)),
            colorCount = 3,
            currentColor = 0,
            nextColor = 1,
        )

        // 瞄准角被限制在竖直方向左右 75 度以内。
        engine.aimAt(-100f, 27f)
        assertEquals(-BubbleShooterEngine.MAX_AIM_RADIANS.toDouble(), engine.aimAngle.toDouble(), 1e-6)
        engine.aimAt(100f, 27f)
        assertEquals(BubbleShooterEngine.MAX_AIM_RADIANS.toDouble(), engine.aimAngle.toDouble(), 1e-6)

        engine.aimAt(5f, 1f)
        val preview = engine.previewAim()
        assertTrue(preview.size >= 2)
        assertEquals(
            AimPoint(BubbleShooterEngine.SHOOTER_X, BubbleShooterEngine.SHOOTER_Y),
            preview.first(),
        )
        // 预瞄折线终点应为预计吸附格（第 0 行第 2 列）的格心。
        assertEquals(AimPoint(5f, 1f), preview.last())

        assertTrue(engine.shoot())
        // 按屏幕帧循环的 16ms 分片推进：固定步长累计器必须保证落点与预瞄完全一致。
        var frames = 0
        while (engine.projectile != null && frames < 600) {
            engine.advance(0.016f)
            frames += 1
        }
        assertNull(engine.projectile)
        assertEquals(BubbleCell(0, 2), requireNotNull(engine.lastOutcome).attached)

        // 再来一发带左墙反弹的：预瞄终点格与真实吸附格仍应一致。
        engine.aimAt(0f, 11f)
        val bouncePreview = engine.previewAim()
        assertTrue(bouncePreview.size >= 2)
        val target = bouncePreview.last()
        val targetRow = Math.round((target.y - 1f) / BubbleShooterEngine.ROW_PITCH)
        val targetCol = Math.round((target.x - 1f - (targetRow % 2)) / 2f)
        assertEquals(
            BubbleShooterEngine.cellCenterX(targetRow, targetCol).toDouble(),
            target.x.toDouble(),
            1e-3,
        )
        assertEquals(
            BubbleShooterEngine.cellCenterY(targetRow).toDouble(),
            target.y.toDouble(),
            1e-3,
        )
        assertTrue(engine.shoot())
        frames = 0
        while (engine.projectile != null && frames < 600) {
            engine.advance(0.016f)
            frames += 1
        }
        assertEquals(
            BubbleCell(targetRow, targetCol),
            requireNotNull(engine.lastOutcome).attached,
        )
    }

    @Test
    fun seededEngineIsDeterministicAndResetRestoresBoard() {
        val first = BubbleShooterEngine(seed = 20250607L)
        val second = BubbleShooterEngine(seed = 20250607L)

        assertEquals(first.snapshot(), second.snapshot())
        val initialRows = first.snapshot().rows
        val initialCurrent = first.currentColor
        val initialNext = first.nextColor
        assertEquals(5, initialRows.count { row -> row.any { it != null } })

        val targets = listOf(3f to 9f, 6f to 8f, 12f to 9f, 15f to 7f)
        for ((targetX, targetY) in targets) {
            first.aimAt(targetX, targetY)
            second.aimAt(targetX, targetY)
            assertEquals(first.aimAngle.toDouble(), second.aimAngle.toDouble(), 1e-6)
            assertEquals(first.previewAim(), second.previewAim())
            assertTrue(first.shoot())
            assertTrue(second.shoot())
            first.advance(4f)
            second.advance(4f)
            assertEquals(first.snapshot(), second.snapshot())
        }
        assertEquals(4, first.shotsFired)
        assertTrue(first.snapshot().rows.flatten().any { it != null } || first.isCleared)

        // reset 默认复用同一种子与初始行数，应完整复现开局。
        first.reset()
        assertEquals(initialRows, first.snapshot().rows)
        assertEquals(initialCurrent, first.currentColor)
        assertEquals(initialNext, first.nextColor)
        assertEquals(0, first.score)
        assertEquals(0, first.shotsFired)
        assertEquals(0, first.poppedCount)
        assertEquals(0, first.fallenCount)
        assertFalse(first.isGameOver)
        assertFalse(first.isCleared)
        assertNull(first.projectile)
        assertNull(first.lastOutcome)
    }

    @Test
    fun fallingBubbles_progressThenExpire() {
        val bubbles = listOf(
            FallingBubble(id = 1, row = 2, col = 3, color = 4),
            FallingBubble(id = 2, row = 5, col = 1, color = 0),
        )
        val halfway = advanceFallingBubbles(bubbles, BUBBLE_FALL_DURATION_MILLIS / 2)
        assertEquals(2, halfway.size)
        assertEquals(0.5f, halfway.first().progress, 0.01f)

        val after = advanceFallingBubbles(halfway, BUBBLE_FALL_DURATION_MILLIS / 2)
        assertTrue(after.isEmpty())
        assertTrue(advanceFallingBubbles(emptyList(), 100L).isEmpty())
    }

    private fun rowsOf(vararg entries: Pair<Int, List<Int?>>): List<List<Int?>> {
        val rows = MutableList(BubbleShooterEngine.ROWS) { emptyList<Int?>() }
        for ((row, colors) in entries) {
            rows[row] = colors
        }
        return rows
    }
}
