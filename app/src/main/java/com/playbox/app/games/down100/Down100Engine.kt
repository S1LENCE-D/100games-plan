package com.playbox.app.games.down100

import kotlin.math.abs
import kotlin.random.Random

/** 平台类型。 */
enum class Down100PlatformType {
    /** 普通平台。 */
    NORMAL,

    /** 向左传送带，站上去会被缓缓带向左侧。 */
    CONVEYOR_LEFT,

    /** 向右传送带。 */
    CONVEYOR_RIGHT,

    /** 弹跳平台，落到上面会被向上弹起。 */
    BOUNCE,

    /** 脆弱平台，踩到后立刻碎裂并继续下落。 */
    FRAGILE,

    /** 尖刺平台，踩到即失败；与安全平台同层、位于远离来路的一侧，越过安全平台太远才会踩到。 */
    SPIKE,
}

/** 单帧内发生的事件，供 ViewModel 触发音效与反馈。 */
enum class Down100Event {
    LANDED,
    BOUNCED,
    PLATFORM_BROKE,
    FLOOR_REACHED,
    CRUSHED,
    FELL,
    SPIKE_HIT,
    VICTORY,
}

/** 本局结束原因。 */
enum class Down100DeathReason {
    NONE,

    /** 漏接平台，掉出屏幕底部。 */
    FELL,

    /** 被上升的平台顶到天花板。 */
    CRUSHED,

    /** 踩到尖刺平台。 */
    SPIKE,
}

/**
 * 一块平台。使用屏幕坐标系（y 向下），[x] 为左边缘，[y] 为上边缘。
 */
data class Down100Platform(
    val id: Int,
    val floor: Int,
    val x: Float,
    val y: Float,
    val width: Float,
    val type: Down100PlatformType,
    val broken: Boolean = false,
) {
    val right: Float get() = x + width
    val centerX: Float get() = x + width * 0.5f
}

/**
 * 是男人就下100层 的纯 Kotlin 引擎。
 *
 * 玩家在竖井中向下踩平台：平台不断向上滚动，玩家左右移动、踩空会继续下落，
 * 掉出底部或被平台顶到天花板即失败；成功踩到第 [TARGET_FLOORS] 层即通关。
 * 引擎不依赖 Android / Compose，给定 [seed] 与相同输入序列时结果完全确定。
 *
 * 坐标：世界宽 [WORLD_WIDTH]、高 [WORLD_HEIGHT]；[playerX] 为玩家中心 x，
 * [playerY] 为玩家脚底 y（玩家碰撞盒为 34 x 42，顶部 = playerY - [PLAYER_HEIGHT]）。
 *
 * 操作：按住 [pressLeft] / [pressRight] 移动，或 [dragTo] 拖动到世界坐标 x。
 */
class Down100Engine(seed: Long = DEFAULT_SEED) {

    private val initialSeed: Long = seed
    private var random: Random = Random(seed)
    private val platformList = mutableListOf<Down100Platform>()

    private var nextPlatformId = 0
    private var nextFloor = 1

    // 生成下一层平台时用于保证落点可达：
    // last* 是最近生成的"主链"平台（安全平台），secondLastCenterX 是它前一块主链平台的中心。
    private var lastCenterX = 0f
    private var lastHalfWidth = 0f
    private var lastType = Down100PlatformType.NORMAL
    private var secondLastCenterX = 0f

    private var groundedPlatformId: Int? = null
    private var dragTargetX: Float? = null

    /** 玩家中心 x。 */
    var playerX: Float = WORLD_WIDTH * 0.5f
        private set

    /** 玩家脚底 y。 */
    var playerY: Float = START_PLATFORM_Y
        private set

    /** 玩家竖直速度（正数向下）。 */
    var velocityY: Float = 0f
        private set

    /** 已下降的层数，也是本局得分（上限 [TARGET_FLOORS]）。 */
    var floors: Int = 0
        private set

    /** 当前平台上升速度，随层数逐渐变快。 */
    var scrollSpeed: Float = BASE_SCROLL_SPEED
        private set

    /** 累计滚动距离，供界面绘制背景刻度。 */
    var scrollDistance: Float = 0f
        private set

    /** 是否正站在平台上。 */
    var isGrounded: Boolean = true
        private set

    /** 当前输入方向：-1 向左，0 不动，1 向右。 */
    var direction: Int = 0
        private set

    var isGameOver: Boolean = false
        private set

    /** 是否通关（到达 [TARGET_FLOORS] 层）。 */
    var isWin: Boolean = false
        private set

    var deathReason: Down100DeathReason = Down100DeathReason.NONE
        private set

    /** 平台快照，按生成顺序排列（大致从上到下）。每次读取都返回新列表。 */
    val platforms: List<Down100Platform> get() = platformList.toList()

    /** 最近一次 [update] 中发生的事件；下一次 [update] 开始时清空。 */
    var events: List<Down100Event> = emptyList()
        private set

    init {
        reset()
    }

    /** 用构造时的 seed 重置整局游戏（结果可复现）。 */
    fun reset() {
        random = Random(initialSeed)
        platformList.clear()
        nextPlatformId = 0
        nextFloor = 1
        groundedPlatformId = null
        dragTargetX = null

        playerX = WORLD_WIDTH * 0.5f
        playerY = START_PLATFORM_Y
        velocityY = 0f
        floors = 0
        scrollSpeed = BASE_SCROLL_SPEED
        scrollDistance = 0f
        isGrounded = true
        direction = 0
        isGameOver = false
        isWin = false
        deathReason = Down100DeathReason.NONE
        events = emptyList()

        val initial = Down100Platform(
            id = nextPlatformId++,
            floor = 0,
            x = (WORLD_WIDTH - INITIAL_PLATFORM_WIDTH) * 0.5f,
            y = START_PLATFORM_Y,
            width = INITIAL_PLATFORM_WIDTH,
            type = Down100PlatformType.NORMAL,
        )
        platformList += initial
        groundedPlatformId = initial.id
        lastCenterX = initial.centerX
        lastHalfWidth = initial.width * 0.5f
        lastType = initial.type
        secondLastCenterX = initial.centerX
        fillPlatforms()
    }

    // region 输入

    /**
     * 设置移动方向：-1 向左、1 向右、0 停止。会清除拖动目标。游戏结束后输入被忽略。
     */
    fun setDirection(direction: Int) {
        if (isGameOver) return
        this.direction = direction.coerceIn(-1, 1)
        dragTargetX = null
    }

    fun pressLeft() = setDirection(-1)

    fun pressRight() = setDirection(1)

    fun releaseDirection() = setDirection(0)

    /**
     * 拖动操控：让玩家以 [PLAYER_SPEED] 朝世界坐标 [worldX] 移动，抵达后停住。
     * 会清除方向输入；手势抬起时调用 [endDrag]。
     */
    fun dragTo(worldX: Float) {
        if (isGameOver) return
        dragTargetX = worldX.coerceIn(PLAYER_HALF_WIDTH, WORLD_WIDTH - PLAYER_HALF_WIDTH)
        direction = 0
    }

    /** 结束拖动操控，玩家保持当前位置。 */
    fun endDrag() {
        dragTargetX = null
    }

    // endregion

    // region 主循环

    /**
     * 推进一帧，[deltaSeconds] 会被限制在 0..[MAX_DELTA] 秒内。
     * 游戏结束后调用为空操作（只清空事件）。
     */
    fun update(deltaSeconds: Float) {
        if (events.isNotEmpty()) events = emptyList()
        if (isGameOver) return
        val dt = deltaSeconds.coerceIn(0f, MAX_DELTA)
        if (dt <= 0f) return

        scrollSpeed = scrollSpeedFor(floors)
        scrollDistance += scrollSpeed * dt

        movePlatforms(dt)
        movePlayerHorizontally(dt)

        val groundedPlatform = groundedPlatformId?.let { id -> platformList.firstOrNull { it.id == id } }
        if (isGrounded) {
            if (groundedPlatform == null || groundedPlatform.broken) {
                isGrounded = false
                groundedPlatformId = null
                velocityY = 0f
            } else {
                // 站在平台上：脚底跟随平台上移，并检查是否走出平台支撑范围。
                playerY = groundedPlatform.y
                if (!supports(groundedPlatform, playerX)) {
                    isGrounded = false
                    groundedPlatformId = null
                    velocityY = 0f
                }
            }
        }

        if (isGrounded) {
            if (playerY - PLAYER_HEIGHT <= CEILING_Y) {
                endGame(Down100DeathReason.CRUSHED, Down100Event.CRUSHED)
            }
        } else {
            applyAirbornePhysics(dt)
        }

        cleanupPlatforms()
        if (isGrounded && platformList.none { it.id == groundedPlatformId }) {
            isGrounded = false
            groundedPlatformId = null
            velocityY = 0f
        }
        if (!isGameOver) fillPlatforms()
    }

    // endregion

    // region 物理

    private fun movePlatforms(dt: Float) {
        for (index in platformList.indices) {
            val platform = platformList[index]
            // 正常平台随卷轴上升；碎裂的平台向下掉落。
            val deltaY = if (platform.broken) BREAK_FALL_SPEED * dt else -scrollSpeed * dt
            platformList[index] = platform.copy(y = platform.y + deltaY)
        }
    }

    private fun movePlayerHorizontally(dt: Float) {
        val dragTarget = dragTargetX
        val inputDelta = when {
            dragTarget != null -> {
                val diff = dragTarget - playerX
                val maxStep = PLAYER_SPEED * dt
                when {
                    abs(diff) <= maxStep -> diff
                    diff > 0f -> maxStep
                    else -> -maxStep
                }
            }

            direction != 0 -> direction * PLAYER_SPEED * dt
            else -> 0f
        }
        val carry = if (isGrounded) conveyorSpeed() * dt else 0f
        playerX = (playerX + inputDelta + carry)
            .coerceIn(PLAYER_HALF_WIDTH, WORLD_WIDTH - PLAYER_HALF_WIDTH)
    }

    private fun conveyorSpeed(): Float {
        val platform = groundedPlatformId
            ?.let { id -> platformList.firstOrNull { it.id == id } }
            ?: return 0f
        return when (platform.type) {
            Down100PlatformType.CONVEYOR_LEFT -> -CONVEYOR_SPEED
            Down100PlatformType.CONVEYOR_RIGHT -> CONVEYOR_SPEED
            else -> 0f
        }
    }

    private fun applyAirbornePhysics(dt: Float) {
        velocityY = (velocityY + GRAVITY * dt).coerceAtMost(MAX_FALL_SPEED)
        val previousFeet = playerY
        playerY += velocityY * dt

        if (velocityY < 0f && playerY - PLAYER_HEIGHT < CEILING_Y) {
            // 弹跳时撞到天花板：贴住顶部并开始下落（不算挤压）。
            playerY = CEILING_Y + PLAYER_HEIGHT
            velocityY = 0f
        }

        if (velocityY > 0f) {
            val landing = findLandingPlatform(previousFeet, playerY, dt)
            if (landing != null) {
                handleLanding(landing)
            }
        }

        if (!isGameOver && !isGrounded && playerY >= WORLD_HEIGHT) {
            endGame(Down100DeathReason.FELL, Down100Event.FELL)
        }
    }

    /**
     * 找到本帧与玩家脚底相交、且横向可站的最高平台。
     *
     * 平台本帧向上移动了 scrollSpeed*dt，玩家脚底从 [previousFeet] 落到 [newFeet]，
     * 因此要用"帧初平台位置 = 帧末位置 + scrollSpeed*dt"与帧初脚底比较、帧末位置与帧末脚底比较，
     * 才能覆盖平台和玩家相向运动、在帧中间交错而过的情形（否则会漏接平台）。
     */
    private fun findLandingPlatform(previousFeet: Float, newFeet: Float, dt: Float): Down100Platform? {
        val platformRise = scrollSpeed * dt
        var best: Down100Platform? = null
        for (platform in platformList) {
            if (platform.broken) continue
            if (platform.y > MAX_LANDING_Y) continue
            // 帧初平台顶还在玩家脚底下方（或刚好平齐）。
            if (platform.y + platformRise < previousFeet - LANDING_TOLERANCE) continue
            // 帧末平台顶已经升到玩家新脚底上方（或刚好平齐）。
            if (platform.y > newFeet + LANDING_TOLERANCE) continue
            if (!supports(platform, playerX)) continue
            if (best == null || platform.y < best.y) best = platform
        }
        return best
    }

    private fun handleLanding(platform: Down100Platform) {
        playerY = platform.y
        velocityY = 0f
        isGrounded = false
        groundedPlatformId = null
        events = events + Down100Event.LANDED

        when (platform.type) {
            Down100PlatformType.SPIKE -> {
                endGame(Down100DeathReason.SPIKE, Down100Event.SPIKE_HIT)
            }

            Down100PlatformType.FRAGILE -> {
                breakPlatform(platform)
                events = events + Down100Event.PLATFORM_BROKE
                updateFloor(platform)
            }

            Down100PlatformType.BOUNCE -> {
                velocityY = -BOUNCE_VELOCITY
                events = events + Down100Event.BOUNCED
                updateFloor(platform)
            }

            Down100PlatformType.NORMAL,
            Down100PlatformType.CONVEYOR_LEFT,
            Down100PlatformType.CONVEYOR_RIGHT,
            -> {
                isGrounded = true
                groundedPlatformId = platform.id
                updateFloor(platform)
                if (!isGameOver && playerY - PLAYER_HEIGHT <= CEILING_Y) {
                    // 落点已经贴到天花板：下一帧会被挤扁，这里立即结算。
                    endGame(Down100DeathReason.CRUSHED, Down100Event.CRUSHED)
                }
            }
        }
    }

    private fun breakPlatform(platform: Down100Platform) {
        val index = platformList.indexOfFirst { it.id == platform.id }
        if (index >= 0) {
            platformList[index] = platformList[index].copy(broken = true)
        }
    }

    private fun supports(platform: Down100Platform, centerX: Float): Boolean =
        centerX >= platform.x - EDGE_GRACE && centerX <= platform.right + EDGE_GRACE

    // endregion

    // region 计分与结算

    private fun updateFloor(platform: Down100Platform) {
        val reached = platform.floor.coerceAtMost(TARGET_FLOORS)
        if (reached > floors) {
            floors = reached
            scrollSpeed = scrollSpeedFor(floors)
            events = events + Down100Event.FLOOR_REACHED
            if (floors >= TARGET_FLOORS) {
                isGameOver = true
                isWin = true
                deathReason = Down100DeathReason.NONE
                velocityY = 0f
                isGrounded = false
                groundedPlatformId = null
                direction = 0
                dragTargetX = null
                events = events + Down100Event.VICTORY
            }
        }
    }

    private fun endGame(reason: Down100DeathReason, event: Down100Event) {
        if (isGameOver) return
        isGameOver = true
        isWin = false
        deathReason = reason
        velocityY = 0f
        isGrounded = false
        groundedPlatformId = null
        direction = 0
        dragTargetX = null
        events = events + event
    }

    // endregion

    // region 平台生成

    private fun fillPlatforms() {
        // 以当前最下方（最后生成）的主链平台为基准，保证屏幕下方始终有足够的前瞻平台。
        while (platformList.isNotEmpty() && platformList.last().y < WORLD_HEIGHT + SPAWN_LOOKAHEAD) {
            spawnNextPlatform()
        }
    }

    private fun spawnNextPlatform() {
        val floor = nextFloor++
        val difficulty = (floor.toFloat() / TARGET_FLOORS).coerceIn(0f, 1f)
        // 少量层会额外出现一块同层尖刺平台（位于安全平台远离来路的一侧）。
        val hazardRoll = random.nextFloat()
        val hasSpike = floor >= SPIKE_MIN_FLOOR && hazardRoll < spikeChance(floor)

        val type = if (hasSpike) Down100PlatformType.NORMAL else pickType(floor)
        // 弹跳平台及其下一块平台都收窄，保证弹跳后落点一定能与弹跳平台错开。
        var width = lerp(MIN_PLATFORM_WIDTH, MAX_PLATFORM_WIDTH, random.nextFloat())
        if (type == Down100PlatformType.BOUNCE) width = width.coerceAtMost(BOUNCE_MAX_WIDTH)
        if (lastType == Down100PlatformType.BOUNCE) width = width.coerceAtMost(AFTER_BOUNCE_MAX_WIDTH)
        val halfWidth = width * 0.5f
        val minCenter = halfWidth + WALL_MARGIN
        val maxCenter = WORLD_WIDTH - halfWidth - WALL_MARGIN

        val minGap = lerp(GAP_MIN_START, GAP_MIN_END, difficulty)
        val maxGap = lerp(GAP_MAX_START, GAP_MAX_END, difficulty)
        val baselineY = platformList.lastOrNull()?.y ?: START_PLATFORM_Y
        val y = baselineY + lerp(minGap, maxGap, random.nextFloat())

        val center = when {
            // 弹跳平台之后的平台放在弹跳平台的一侧，两者支撑范围互不重叠，
            // 这样玩家弹起后朝新平台移动就能安全离开弹跳平台、不会反复弹回。
            lastType == Down100PlatformType.BOUNCE ->
                pickCenterAfterBounce(minCenter, maxCenter, halfWidth)

            // 脆弱平台踩碎后玩家会继续下落，下一块平台必须落在近处。
            lastType == Down100PlatformType.FRAGILE ->
                (lastCenterX + (random.nextFloat() * 2f - 1f) * FRAGILE_NEXT_STEP)
                    .coerceIn(minCenter, maxCenter)

            else -> (lastCenterX + (random.nextFloat() * 2f - 1f) * MAX_CENTER_STEP)
                .coerceIn(minCenter, maxCenter)
        }
        val safeX = center - halfWidth

        if (hasSpike) {
            val spikeHalf = randomSpikeWidth() * 0.5f
            // 尖刺放在远离上一块平台的一侧，避免落在玩家从上一块平台到安全平台的必经之路上。
            val side = if (center >= lastCenterX) 1f else -1f
            val spikeCenter = center + side * (halfWidth + SPIKE_GAP + spikeHalf)
            val spikeFits = spikeCenter - spikeHalf >= WALL_MARGIN &&
                spikeCenter + spikeHalf <= WORLD_WIDTH - WALL_MARGIN
            if (spikeFits) {
                platformList += Down100Platform(
                    id = nextPlatformId++,
                    floor = floor,
                    x = spikeCenter - spikeHalf,
                    y = y,
                    width = spikeHalf * 2f,
                    type = Down100PlatformType.SPIKE,
                )
            }
        }

        platformList += Down100Platform(
            id = nextPlatformId++,
            floor = floor,
            x = safeX,
            y = y,
            width = width,
            type = type,
        )

        secondLastCenterX = lastCenterX
        lastCenterX = center
        lastHalfWidth = halfWidth
        lastType = type
    }

    /**
     * 弹跳平台之后的落点：放在弹跳平台靠近"来路"的一侧，与弹跳平台中心的距离为
     * 两者半宽之和再加 [BOUNCE_SUPPORT_GAP]，保证两块平台的支撑范围（含边缘宽容）不重叠，
     * 玩家弹起后朝新平台移动时不会再次落回弹跳平台。靠墙放不下时换到另一侧。
     */
    private fun pickCenterAfterBounce(minCenter: Float, maxCenter: Float, halfWidth: Float): Float {
        val step = lastHalfWidth + halfWidth + BOUNCE_SUPPORT_GAP
        val side = if (secondLastCenterX >= lastCenterX) 1f else -1f
        val preferred = lastCenterX + side * step
        if (preferred in minCenter..maxCenter) return preferred
        return (lastCenterX - side * step).coerceIn(minCenter, maxCenter)
    }

    private fun pickType(floor: Int): Down100PlatformType {
        if (floor <= 1 || floor >= TARGET_FLOORS) return Down100PlatformType.NORMAL
        val roll = random.nextFloat()
        return when {
            floor < 6 -> when {
                roll < 0.80f -> Down100PlatformType.NORMAL
                roll < 0.90f -> Down100PlatformType.CONVEYOR_LEFT
                else -> Down100PlatformType.CONVEYOR_RIGHT
            }

            floor < 14 -> when {
                roll < 0.56f -> Down100PlatformType.NORMAL
                roll < 0.68f -> Down100PlatformType.CONVEYOR_LEFT
                roll < 0.80f -> Down100PlatformType.CONVEYOR_RIGHT
                roll < 0.92f -> Down100PlatformType.BOUNCE
                else -> Down100PlatformType.FRAGILE
            }

            else -> when {
                roll < 0.44f -> Down100PlatformType.NORMAL
                roll < 0.58f -> Down100PlatformType.CONVEYOR_LEFT
                roll < 0.72f -> Down100PlatformType.CONVEYOR_RIGHT
                roll < 0.86f -> Down100PlatformType.BOUNCE
                else -> Down100PlatformType.FRAGILE
            }
        }
    }

    private fun randomSpikeWidth(): Float = 36f + random.nextFloat() * 16f

    private fun spikeChance(floor: Int): Float =
        (0.06f + 0.06f * (floor.toFloat() / TARGET_FLOORS)).coerceIn(0f, 0.12f)

    private fun cleanupPlatforms() {
        platformList.removeAll { platform ->
            // 已完全滚出屏幕上方的平台回收；碎裂后掉出底部的平台也回收。
            platform.y + PLATFORM_HEIGHT < -PLATFORM_CLEANUP_MARGIN ||
                (platform.broken && platform.y > WORLD_HEIGHT + PLATFORM_CLEANUP_MARGIN)
        }
    }

    // endregion

    companion object {
        /** 竖井世界宽度。 */
        const val WORLD_WIDTH = 360f

        /** 竖井世界高度。 */
        const val WORLD_HEIGHT = 640f

        /** 通关层数，也是最高得分。 */
        const val TARGET_FLOORS = 100

        /** 玩家碰撞盒宽度。 */
        const val PLAYER_WIDTH = 34f

        /** 玩家碰撞盒半宽（用于左右边界与水平居中）。 */
        const val PLAYER_HALF_WIDTH = PLAYER_WIDTH * 0.5f

        /** 玩家碰撞盒高度。 */
        const val PLAYER_HEIGHT = 42f

        /** 平台厚度。 */
        const val PLATFORM_HEIGHT = 12f

        /** 玩家水平速度（世界单位/秒）。 */
        const val PLAYER_SPEED = 270f

        /** 重力加速度（世界单位/秒²）。 */
        const val GRAVITY = 1200f

        /** 最大下落速度。 */
        const val MAX_FALL_SPEED = 850f

        /** 初始平台上升速度。 */
        const val BASE_SCROLL_SPEED = 165f

        /** 每下降一层提升的上升速度。 */
        const val SPEED_PER_FLOOR = 0.42f

        /** 平台上升速度上限。 */
        const val MAX_SCROLL_SPEED = 210f

        /** 弹跳平台向上的初速度。 */
        const val BOUNCE_VELOCITY = 430f

        /** 传送带速度。 */
        const val CONVEYOR_SPEED = 68f

        /** 碎裂平台向下掉落速度。 */
        const val BREAK_FALL_SPEED = 260f

        /** 开局平台（第 0 层）的高度。 */
        const val START_PLATFORM_Y = 320f

        /** 开局平台宽度。 */
        const val INITIAL_PLATFORM_WIDTH = 128f

        /** 下落判定时允许玩家中心探出平台边缘的宽容距离。 */
        const val EDGE_GRACE = 6f

        /** 单帧最大时间步长，防止卡顿导致穿透。 */
        const val MAX_DELTA = 0.05f

        /** 平台宽度范围。 */
        const val MIN_PLATFORM_WIDTH = 68f
        const val MAX_PLATFORM_WIDTH = 112f

        /** 连续两块主链平台中心的最大横向偏移。 */
        const val MAX_CENTER_STEP = 86f

        /** 脆弱平台之后下一块平台的最大横向偏移。 */
        const val FRAGILE_NEXT_STEP = 28f

        /** 弹跳平台之后落点与弹跳平台支撑范围之间的最小间隙（含两侧边缘宽容）。 */
        const val BOUNCE_SUPPORT_GAP = 20f

        /** 弹跳平台的最大宽度。 */
        const val BOUNCE_MAX_WIDTH = 76f

        /** 弹跳平台之后下一块平台的最大宽度。 */
        const val AFTER_BOUNCE_MAX_WIDTH = 72f

        /** 尖刺平台与同层安全平台之间的水平间距。 */
        const val SPIKE_GAP = 20f

        /** 从第几层开始可能出现尖刺。 */
        const val SPIKE_MIN_FLOOR = 12

        /** 平台与竖井左右墙壁的最小间距。 */
        const val WALL_MARGIN = 28f

        /** 平台之间的垂直间距范围（随层数略微收紧）。 */
        const val GAP_MIN_START = 64f
        const val GAP_MAX_START = 86f
        const val GAP_MIN_END = 60f
        const val GAP_MAX_END = 80f

        /** 屏幕下方预生成平台的前瞻距离。 */
        const val SPAWN_LOOKAHEAD = 64f

        /** 最多允许落到的高度（再往下即判定掉出屏幕）。 */
        const val MAX_LANDING_Y = WORLD_HEIGHT - 2f

        /** 碰撞容差。 */
        const val LANDING_TOLERANCE = 0.5f

        /** 天花板 y 坐标。 */
        const val CEILING_Y = 0f

        /** 清理屏幕外平台时的额外余量。 */
        const val PLATFORM_CLEANUP_MARGIN = 80f

        /** 测试与默认构造使用的固定随机种子。 */
        const val DEFAULT_SEED = 20260625L

        private fun scrollSpeedFor(floors: Int): Float =
            (BASE_SCROLL_SPEED + floors * SPEED_PER_FLOOR).coerceAtMost(MAX_SCROLL_SPEED)

        private fun lerp(start: Float, stop: Float, fraction: Float): Float =
            start + (stop - start) * fraction
    }
}
