package com.playbox.app.games.pinball

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinballEngineTest {

    @Test
    fun startGame_resetsScoreAndBalls() {
        val engine = PinballEngine(seed = 7L)
        engine.startGame()

        assertTrue(engine.isRunning)
        assertFalse(engine.isGameOver)
        assertEquals(0, engine.score)
        assertEquals(PinballEngine.START_BALLS, engine.ballsLeft)
        assertTrue(engine.ball.y < 140f)
    }

    @Test
    fun wallCollision_bouncesBallBackIntoTable() {
        val engine = PinballEngine(seed = 1L)
        engine.startGame()
        engine.setBallForTest(x = 4.8f, y = 80f, vx = -50f, vy = 0f)
        engine.update(0.016f)

        assertTrue(engine.ball.vx > 0f)
        assertTrue(engine.ball.x >= PinballEngine.WALL_X + PinballEngine.BALL_RADIUS)
    }

    @Test
    fun bumperHit_scoresPoints() {
        val engine = PinballEngine(seed = 1L)
        engine.startGame()
        val bumper = engine.bumpers.first()
        engine.setBallForTest(
            x = bumper.x,
            y = bumper.y - bumper.radius - PinballEngine.BALL_RADIUS + 0.5f,
            vx = 0f,
            vy = 30f,
        )
        engine.update(0.016f)

        assertEquals(bumper.points, engine.score)
        assertTrue(engine.ball.vy < 0f)
    }

    @Test
    fun activeFlipper_kicksBallUpward() {
        val engine = PinballEngine(seed = 1L)
        engine.startGame()
        engine.setFlippers(left = true, right = false)
        engine.setBallForTest(x = 31f, y = 144.5f, vx = 0f, vy = 80f)
        engine.update(0.016f)

        assertTrue("挡板应把球向上弹起，实际 vy=${engine.ball.vy}", engine.ball.vy < 0f)
    }

    @Test
    fun restingBall_getsKickedWhenFlipperIsPressed() {
        val engine = PinballEngine(seed = 1L)
        engine.startGame()
        // 左挡板 rest 段上方、刚好贴在挡板上的位置。
        engine.setBallForTest(x = 32.7f, y = 145.4f, vx = 0f, vy = 0f)
        engine.setFlippers(left = true, right = false)
        engine.update(0.016f)

        assertTrue("停在挡板上的球应在按下时被弹起，实际 vy=${engine.ball.vy}", engine.ball.vy < 0f)
        assertTrue(engine.leftFlipperSegment().tipY < 153f)
    }

    @Test
    fun targetHit_lightsTargetAndScores() {
        val engine = PinballEngine(seed = 1L)
        engine.startGame()
        val target = engine.targets.first()
        engine.setBallForTest(
            x = target.x,
            y = target.y + target.radius + PinballEngine.BALL_RADIUS - 0.5f,
            vx = 0f,
            vy = -30f,
        )
        engine.update(0.016f)

        assertTrue(engine.targets.first().lit)
        assertEquals(target.points, engine.score)
    }

    @Test
    fun completingTargetBank_raisesMultiplierAndAwardsExtraBallOnce() {
        val engine = PinballEngine(seed = 1L)
        engine.startGame()
        val target = engine.targets[2]
        engine.setTargetsForTest(listOf(true, true, false))
        engine.setBallForTest(
            x = target.x,
            y = target.y + target.radius + PinballEngine.BALL_RADIUS - 0.5f,
            vx = 0f,
            vy = -30f,
        )
        engine.update(0.016f)

        assertEquals(2, engine.multiplier)
        assertTrue(engine.targets.none { it.lit })
        assertTrue(engine.extraBallAwarded)
        assertEquals(PinballEngine.START_BALLS + 1, engine.ballsLeft)

        engine.setTargetsForTest(listOf(true, true, false))
        engine.setBallForTest(
            x = target.x,
            y = target.y + target.radius + PinballEngine.BALL_RADIUS - 0.5f,
            vx = 0f,
            vy = -30f,
        )
        engine.update(0.016f)

        assertEquals(3, engine.multiplier)
        assertEquals(PinballEngine.START_BALLS + 1, engine.ballsLeft)
    }

    @Test
    fun multiplier_appliesToBumperPoints() {
        val engine = PinballEngine(seed = 1L)
        engine.startGame()
        engine.setMultiplierForTest(3)
        val bumper = engine.bumpers.first()
        engine.setBallForTest(
            x = bumper.x,
            y = bumper.y - bumper.radius - PinballEngine.BALL_RADIUS + 0.5f,
            vx = 0f,
            vy = 30f,
        )
        engine.update(0.016f)

        assertEquals(bumper.points * 3, engine.score)
    }

    @Test
    fun drainingLastBall_endsGame() {
        val engine = PinballEngine(seed = 1L)
        engine.startGame()
        engine.setBallsLeftForTest(1)
        engine.setBallForTest(x = 50f, y = 170f, vx = 0f, vy = 20f)
        engine.update(0.016f)

        assertTrue(engine.isGameOver)
        assertFalse(engine.isRunning)
        assertEquals(0, engine.ballsLeft)
    }

    @Test
    fun drainingBallWithLivesLeft_launchesNewBall() {
        val engine = PinballEngine(seed = 3L)
        engine.startGame()
        engine.setBallsLeftForTest(2)
        engine.setBallForTest(x = 50f, y = 170f, vx = 0f, vy = 20f)
        engine.update(0.016f)

        assertFalse(engine.isGameOver)
        assertTrue(engine.isRunning)
        assertEquals(1, engine.ballsLeft)
        assertTrue(engine.ball.y < 140f)
    }

    @Test
    fun sameSeedAndInputs_produceSameBallState() {
        val first = PinballEngine(seed = 99L)
        val second = PinballEngine(seed = 99L)
        first.startGame()
        second.startGame()
        repeat(120) {
            first.setFlippers(left = it % 20 < 6, right = it % 20 in 10..15)
            second.setFlippers(left = it % 20 < 6, right = it % 20 in 10..15)
            first.update(0.016f)
            second.update(0.016f)
        }

        assertEquals(first.ball, second.ball)
        assertEquals(first.score, second.score)
        assertEquals(first.ballsLeft, second.ballsLeft)
    }
}
