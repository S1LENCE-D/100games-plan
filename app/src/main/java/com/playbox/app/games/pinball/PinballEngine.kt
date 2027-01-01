package com.playbox.app.games.pinball

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** 一颗弹球的连续状态。坐标原点在桌面左上角，y 向下。 */
data class PinballBall(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
)

data class PinballBumper(
    val x: Float,
    val y: Float,
    val radius: Float,
    val points: Int,
)

/** 桌面中部的目标点；全部点亮一轮会提升倍率并首次奖励额外球。 */
data class PinballTarget(
    val x: Float,
    val y: Float,
    val radius: Float,
    val points: Int,
    val lit: Boolean = false,
)

data class PinballSegment(
    val pivotX: Float,
    val pivotY: Float,
    val tipX: Float,
    val tipY: Float,
)

/**
 * 弹球纯逻辑：重力、桌面边界、三个缓冲柱、左右挡板的碰撞与反弹。
 * 固定步长调用 [update]，不依赖 Android 或 Compose，便于单元测试。
 */
class PinballEngine(seed: Long = Random.nextLong()) {

    private val random = Random(seed)
    private val cooldowns = FloatArray(BUMPERS.size)
    private val targetCooldowns = FloatArray(TARGETS.size)

    var ball: PinballBall = PinballBall(50f, 132f, 0f, 0f)
        private set

    var score: Int = 0
        private set

    var ballsLeft: Int = START_BALLS
        private set

    var isRunning: Boolean = false
        private set

    var isGameOver: Boolean = false
        private set

    var leftFlipperActive: Boolean = false
        private set

    var rightFlipperActive: Boolean = false
        private set

    var multiplier: Int = 1
        private set

    var targets: List<PinballTarget> = TARGETS
        private set

    var extraBallAwarded: Boolean = false
        private set

    val bumpers: List<PinballBumper> = BUMPERS

    private var leftAngle: Float = LEFT_REST_ANGLE
    private var rightAngle: Float = RIGHT_REST_ANGLE

    fun startGame() {
        score = 0
        ballsLeft = START_BALLS
        isGameOver = false
        isRunning = true
        multiplier = 1
        targets = TARGETS
        extraBallAwarded = false
        leftFlipperActive = false
        rightFlipperActive = false
        leftAngle = LEFT_REST_ANGLE
        rightAngle = RIGHT_REST_ANGLE
        cooldowns.fill(0f)
        targetCooldowns.fill(0f)
        launchBall()
    }

    fun setFlippers(left: Boolean, right: Boolean) {
        leftFlipperActive = left
        rightFlipperActive = right
    }

    fun leftFlipperSegment(): PinballSegment = segment(
        pivotX = LEFT_PIVOT_X,
        pivotY = PIVOT_Y,
        angle = leftAngle,
    )

    fun rightFlipperSegment(): PinballSegment = segment(
        pivotX = RIGHT_PIVOT_X,
        pivotY = PIVOT_Y,
        angle = rightAngle,
    )

    fun update(delta: Float) {
        if (!isRunning || isGameOver) return
        val dt = delta.coerceIn(0f, 0.04f)
        if (dt == 0f) return

        for (index in cooldowns.indices) {
            cooldowns[index] = (cooldowns[index] - dt).coerceAtLeast(0f)
        }
        for (index in targetCooldowns.indices) {
            targetCooldowns[index] = (targetCooldowns[index] - dt).coerceAtLeast(0f)
        }

        // 挡板按角速度平滑摆动，并保留上一帧的位置做扫掠碰撞；
        // 这样球停在挡板上时按下挡板也能被扫到并弹起，而不是被瞬移的挡板漏掉。
        val oldLeftSegment = leftFlipperSegment()
        val oldRightSegment = rightFlipperSegment()
        val oldLeftAngle = leftAngle
        val oldRightAngle = rightAngle
        leftAngle = approachAngle(
            current = leftAngle,
            target = if (leftFlipperActive) LEFT_ACTIVE_ANGLE else LEFT_REST_ANGLE,
            dt = dt,
        )
        rightAngle = approachAngle(
            current = rightAngle,
            target = if (rightFlipperActive) RIGHT_ACTIVE_ANGLE else RIGHT_REST_ANGLE,
            dt = dt,
        )
        val leftOmega = (leftAngle - oldLeftAngle) / dt
        val rightOmega = (rightAngle - oldRightAngle) / dt

        var x = ball.x
        var y = ball.y
        var vx = ball.vx
        var vy = ball.vy + GRAVITY * dt

        x += vx * dt
        y += vy * dt

        // 左右墙与顶部反弹。
        val leftWall = WALL_X + BALL_RADIUS
        val rightWall = WORLD_WIDTH - WALL_X - BALL_RADIUS
        if (x < leftWall) {
            x = leftWall
            vx = -vx * WALL_RESTITUTION
        } else if (x > rightWall) {
            x = rightWall
            vx = -vx * WALL_RESTITUTION
        }
        val topWall = WALL_X + BALL_RADIUS
        if (y < topWall) {
            y = topWall
            vy = -vy * WALL_RESTITUTION
        }

        val next = PinballBall(x, y, vx, vy)
        val afterBumpers = collideBumpers(next, dt)
        val afterTargets = collideTargets(afterBumpers)
        val afterFlippers = collideFlippers(
            input = afterTargets,
            oldLeft = oldLeftSegment,
            oldRight = oldRightSegment,
            leftOmega = leftOmega,
            rightOmega = rightOmega,
        )
        ball = limitSpeed(afterFlippers)

        if (ball.y > WORLD_HEIGHT + BALL_RADIUS + 2f) {
            loseBall()
        }
    }

    private fun collideBumpers(input: PinballBall, dt: Float): PinballBall {
        var x = input.x
        var y = input.y
        var vx = input.vx
        var vy = input.vy
        bumpers.forEachIndexed { index, bumper ->
            val dx = x - bumper.x
            val dy = y - bumper.y
            val distance = hypot(dx, dy)
            val minimum = bumper.radius + BALL_RADIUS
            if (distance < minimum) {
                val nx = if (distance > 0.001f) dx / distance else 0f
                val ny = if (distance > 0.001f) dy / distance else -1f
                val overlap = minimum - distance
                x += nx * overlap
                y += ny * overlap
                val normalSpeed = vx * nx + vy * ny
                if (normalSpeed < 0f) {
                    vx -= (1f + BUMPER_RESTITUTION) * normalSpeed * nx
                    vy -= (1f + BUMPER_RESTITUTION) * normalSpeed * ny
                }
                if (vx * nx + vy * ny < MIN_BUMPER_SPEED) {
                    vx += nx * MIN_BUMPER_SPEED
                    vy += ny * MIN_BUMPER_SPEED
                }
                if (cooldowns[index] <= 0f) {
                    addScore(bumper.points)
                    cooldowns[index] = BUMPER_COOLDOWN
                }
            }
        }
        return PinballBall(x, y, vx, vy)
    }

    private fun collideTargets(input: PinballBall): PinballBall {
        var x = input.x
        var y = input.y
        var vx = input.vx
        var vy = input.vy
        targets.forEachIndexed { index, target ->
            val dx = x - target.x
            val dy = y - target.y
            val distance = hypot(dx, dy)
            val minimum = target.radius + BALL_RADIUS
            if (distance < minimum) {
                val nx = if (distance > 0.001f) dx / distance else 0f
                val ny = if (distance > 0.001f) dy / distance else -1f
                val overlap = minimum - distance
                x += nx * overlap
                y += ny * overlap
                val normalSpeed = vx * nx + vy * ny
                if (normalSpeed < 0f) {
                    vx -= (1f + TARGET_RESTITUTION) * normalSpeed * nx
                    vy -= (1f + TARGET_RESTITUTION) * normalSpeed * ny
                }
                if (vx * nx + vy * ny < MIN_TARGET_SPEED) {
                    vx += nx * MIN_TARGET_SPEED
                    vy += ny * MIN_TARGET_SPEED
                }
                if (!target.lit && targetCooldowns[index] <= 0f) {
                    addScore(target.points)
                    targetCooldowns[index] = TARGET_COOLDOWN
                    val updated = targets.toMutableList()
                    updated[index] = target.copy(lit = true)
                    if (updated.all { it.lit }) {
                        multiplier = (multiplier + 1).coerceAtMost(MAX_MULTIPLIER)
                        if (!extraBallAwarded) {
                            extraBallAwarded = true
                            ballsLeft += 1
                        }
                        targets = updated.map { it.copy(lit = false) }
                    } else {
                        targets = updated
                    }
                }
            }
        }
        return PinballBall(x, y, vx, vy)
    }

    private fun collideFlippers(
        input: PinballBall,
        oldLeft: PinballSegment,
        oldRight: PinballSegment,
        leftOmega: Float,
        rightOmega: Float,
    ): PinballBall {
        var x = input.x
        var y = input.y
        var vx = input.vx
        var vy = input.vy
        val nearFlippers = y > PIVOT_Y - FLIPPER_REACH
        if (!nearFlippers) return input

        val flippers = listOf(
            Triple(leftFlipperSegment(), oldLeft, leftFlipperActive) to leftOmega,
            Triple(rightFlipperSegment(), oldRight, rightFlipperActive) to rightOmega,
        )
        for ((segments, omega) in flippers) {
            val (newSegment, oldSegment, active) = segments
            val newClosest = closestPointOnSegment(x, y, newSegment)
            val oldClosest = closestPointOnSegment(x, y, oldSegment)
            val newDistance = hypot(x - newClosest.x, y - newClosest.y)
            val oldDistance = hypot(x - oldClosest.x, y - oldClosest.y)
            val useOld = oldDistance < newDistance
            val segment = if (useOld) oldSegment else newSegment
            val closest = if (useOld) oldClosest else newClosest
            val distance = if (useOld) oldDistance else newDistance
            val minimum = BALL_RADIUS + FLIPPER_THICKNESS
            val contactMargin = if (active) FLIPPER_CONTACT_MARGIN else 0f
            if (distance >= minimum + contactMargin) continue
            val dx = x - closest.x
            val dy = y - closest.y
            val nx = if (distance > 0.001f) dx / distance else 0f
            val ny = if (distance > 0.001f) dy / distance else 1f
            val overlap = minimum - distance
            if (overlap > 0f) {
                x += nx * overlap
                y += ny * overlap
            }
            // 挡板表面接触点的速度：v = ω × r。
            val rX = closest.x - segment.pivotX
            val rY = closest.y - segment.pivotY
            val surfaceVx = -omega * rY
            val surfaceVy = omega * rX
            val normalSpeed = (vx - surfaceVx) * nx + (vy - surfaceVy) * ny
            if (normalSpeed < 0f) {
                vx -= (1f + FLIPPER_RESTITUTION) * normalSpeed * nx
                vy -= (1f + FLIPPER_RESTITUTION) * normalSpeed * ny
            }
            if (active) {
                vy = vy.coerceAtMost(-FLIPPER_ACTIVE_LIFT)
                if (segment.pivotX < WORLD_WIDTH / 2f) vx += FLIPPER_ACTIVE_X else vx -= FLIPPER_ACTIVE_X
            }
        }
        return PinballBall(x, y, vx, vy)
    }

    private fun addScore(points: Int) {
        score += points * multiplier
    }

    private fun limitSpeed(input: PinballBall): PinballBall {
        val speed = hypot(input.vx, input.vy)
        if (speed <= MAX_BALL_SPEED || speed <= 0.001f) return input
        val factor = MAX_BALL_SPEED / speed
        return input.copy(vx = input.vx * factor, vy = input.vy * factor)
    }

    private fun approachAngle(current: Float, target: Float, dt: Float): Float {
        val difference = target - current
        val maxStep = FLIPPER_ANGULAR_SPEED * dt
        return if (kotlin.math.abs(difference) <= maxStep) {
            target
        } else {
            current + if (difference > 0f) maxStep else -maxStep
        }
    }

    private fun loseBall() {
        ballsLeft -= 1
        if (ballsLeft <= 0) {
            ballsLeft = 0
            isRunning = false
            isGameOver = true
        } else {
            launchBall()
        }
    }

    private fun launchBall() {
        val x = WORLD_WIDTH / 2f + random.nextFloat() * 6f - 3f
        val vx = random.nextFloat() * 24f - 12f
        val vy = -LAUNCH_SPEED - random.nextFloat() * 8f
        ball = PinballBall(x, 130f, vx, vy)
    }

    internal fun setBallForTest(x: Float, y: Float, vx: Float, vy: Float) {
        ball = PinballBall(x, y, vx, vy)
    }

    internal fun setBallsLeftForTest(count: Int) {
        ballsLeft = count
    }

    internal fun setTargetsForTest(lit: List<Boolean>) {
        targets = TARGETS.mapIndexed { index, target ->
            target.copy(lit = lit.getOrElse(index) { false })
        }
        targetCooldowns.fill(0f)
    }

    internal fun setMultiplierForTest(value: Int) {
        multiplier = value.coerceIn(1, MAX_MULTIPLIER)
    }

    companion object {
        const val WORLD_WIDTH = 100f
        const val WORLD_HEIGHT = 160f
        const val BALL_RADIUS = 2.2f
        const val START_BALLS = 3
        const val WALL_X = 2.5f
        private const val GRAVITY = 92f
        private const val LAUNCH_SPEED = 96f
        private const val WALL_RESTITUTION = 0.92f
        private const val BUMPER_RESTITUTION = 0.18f
        private const val MIN_BUMPER_SPEED = 32f
        private const val BUMPER_COOLDOWN = 0.18f
        private const val TARGET_RESTITUTION = 0.26f
        private const val MIN_TARGET_SPEED = 26f
        private const val TARGET_COOLDOWN = 0.24f
        private const val TARGET_POINTS = 50
        const val MAX_MULTIPLIER = 5
        private const val FLIPPER_LENGTH = 20f
        private const val FLIPPER_THICKNESS = 2.3f
        private const val FLIPPER_REACH = 13f
        private const val FLIPPER_RESTITUTION = 0.12f
        private const val FLIPPER_ACTIVE_LIFT = 38f
        private const val FLIPPER_ACTIVE_X = 12f
        private const val FLIPPER_ANGULAR_SPEED = 20f
        private const val FLIPPER_CONTACT_MARGIN = 0.8f
        private const val MAX_BALL_SPEED = 190f

        private const val PIVOT_Y = 146f
        private const val LEFT_PIVOT_X = 22f
        private const val RIGHT_PIVOT_X = 78f
        private const val LEFT_REST_ANGLE = 0.38f
        private const val LEFT_ACTIVE_ANGLE = -0.44f
        private const val RIGHT_REST_ANGLE = PI.toFloat() - 0.38f
        private const val RIGHT_ACTIVE_ANGLE = PI.toFloat() + 0.44f

        val BUMPERS = listOf(
            PinballBumper(x = 27f, y = 54f, radius = 7.5f, points = 100),
            PinballBumper(x = 73f, y = 54f, radius = 7.5f, points = 100),
            PinballBumper(x = 50f, y = 30f, radius = 8.5f, points = 150),
        )

        val TARGETS = listOf(
            PinballTarget(x = 22f, y = 104f, radius = 4.4f, points = TARGET_POINTS),
            PinballTarget(x = 50f, y = 111f, radius = 4.4f, points = TARGET_POINTS),
            PinballTarget(x = 78f, y = 104f, radius = 4.4f, points = TARGET_POINTS),
        )

        private fun segment(pivotX: Float, pivotY: Float, angle: Float): PinballSegment =
            PinballSegment(
                pivotX = pivotX,
                pivotY = pivotY,
                tipX = pivotX + cos(angle) * FLIPPER_LENGTH,
                tipY = pivotY + sin(angle) * FLIPPER_LENGTH,
            )

        private fun closestPointOnSegment(x: Float, y: Float, segment: PinballSegment): PinballBall {
            val ax = segment.pivotX
            val ay = segment.pivotY
            val bx = segment.tipX
            val by = segment.tipY
            val dx = bx - ax
            val dy = by - ay
            val lengthSquared = dx * dx + dy * dy
            val t = if (lengthSquared <= 0.0001f) {
                0f
            } else {
                (((x - ax) * dx + (y - ay) * dy) / lengthSquared).coerceIn(0f, 1f)
            }
            return PinballBall(ax + dx * t, ay + dy * t, 0f, 0f)
        }
    }
}
