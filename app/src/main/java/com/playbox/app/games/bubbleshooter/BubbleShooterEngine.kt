package com.playbox.app.games.bubbleshooter

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 六边形错位网格中的一格。
 * 偶数行有 [BubbleShooterEngine.COLUMNS] 格，奇数行少一格并向右错开半格。
 */
data class BubbleCell(val row: Int, val col: Int)

/** 棋盘坐标系（x 向右、y 向下，单位为泡泡半径）中的一个点。 */
data class AimPoint(val x: Float, val y: Float)

/** 正在飞行中的泡泡。 */
data class Projectile(
    val x: Float,
    val y: Float,
    val angle: Float,
    val color: Int,
)

/** 一次射击落地后的结算结果，便于界面反馈与测试。 */
data class ShotOutcome(
    val attached: BubbleCell?,
    val popped: List<BubbleCell>,
    val fallen: List<BubbleCell>,
    val scoreGained: Int,
    val clearedBoard: Boolean,
)

/** 引擎对外暴露的只读快照。 */
data class BubbleShooterSnapshot(
    val rows: List<List<Int?>>,
    val currentColor: Int,
    val nextColor: Int,
    val aimAngle: Float,
    val projectile: Projectile?,
    val score: Int,
    val shotsFired: Int,
    val poppedCount: Int,
    val fallenCount: Int,
    val isGameOver: Boolean,
    val isCleared: Boolean,
)

/**
 * 泡泡龙纯逻辑引擎：错位网格、瞄准、飞行、吸附、同色消除、悬空掉落与胜负判定。
 * 不依赖 Android 或 Compose，全部随机由种子驱动，可确定性测试。
 *
 * 坐标约定：泡泡半径 = 1，偶数行格心 x = 1 + 2 * col，奇数行 x = 2 + 2 * col，
 * 行距为 sqrt(3)，因此相邻泡泡恰好相切。
 */
class BubbleShooterEngine(
    seed: Long = System.nanoTime(),
    private val colorCount: Int = DEFAULT_COLOR_COUNT,
    private val initialRows: Int = INITIAL_ROWS,
) {
    private var currentSeed: Long = seed
    private var random: Random = Random(seed)
    private val grid: Array<Array<Int?>> = Array(ROWS) { row -> arrayOfNulls<Int>(cellsInRow(row)) }

    var score: Int = 0
        private set
    var shotsFired: Int = 0
        private set
    var poppedCount: Int = 0
        private set
    var fallenCount: Int = 0
        private set
    var currentColor: Int = 0
        private set
    var nextColor: Int = 0
        private set
    var aimAngle: Float = 0f
        private set
    var projectile: Projectile? = null
        private set

    /** 固定步长累计器：把任意帧间隔拆成完整的 1/120 秒步，保证预瞄与实际落点一致。 */
    private var stepAccumulator: Float = 0f

    var lastOutcome: ShotOutcome? = null
        private set
    var isGameOver: Boolean = false
        private set
    var isCleared: Boolean = false
        private set

    init {
        require(colorCount in MIN_COLOR_COUNT..MAX_COLOR_COUNT) {
            "colorCount 必须在 $MIN_COLOR_COUNT..$MAX_COLOR_COUNT 之间"
        }
        require(initialRows in 0..MAX_INITIAL_ROWS) {
            "initialRows 必须在 0..$MAX_INITIAL_ROWS 之间"
        }
        reset(seed = seed)
    }

    // ---------------------------------------------------------------- 重置与初始化

    /** 重置整局。默认复用当前种子与初始行数，因此 [reset] 可复现同一棋盘。 */
    fun reset(seed: Long = currentSeed, fillRows: Int = initialRows) {
        currentSeed = seed
        random = Random(seed)
        val rowsToFill = fillRows.coerceIn(0, MAX_INITIAL_ROWS)
        score = 0
        shotsFired = 0
        poppedCount = 0
        fallenCount = 0
        aimAngle = 0f
        projectile = null
        stepAccumulator = 0f
        lastOutcome = null
        isGameOver = false
        isCleared = false
        for (row in 0 until ROWS) {
            for (col in grid[row].indices) {
                grid[row][col] = null
            }
        }
        for (row in 0 until rowsToFill) {
            for (col in grid[row].indices) {
                grid[row][col] = random.nextInt(colorCount)
            }
        }
        currentColor = pickColor()
        nextColor = pickColor()
    }

    private fun loadRows(rows: List<List<Int?>>) {
        for (row in 0 until ROWS) {
            for (col in grid[row].indices) {
                val value = rows.getOrNull(row)?.getOrNull(col)
                grid[row][col] = if (value != null && value in 0 until colorCount) value else null
            }
        }
    }

    private fun pickColor(): Int {
        val present = BooleanArray(colorCount)
        var any = false
        for (row in 0 until ROWS) {
            for (col in grid[row].indices) {
                val color = grid[row][col] ?: continue
                if (color in 0 until colorCount) {
                    present[color] = true
                    any = true
                }
            }
        }
        if (!any) return random.nextInt(colorCount)
        val candidates = present.indices.filter { present[it] }
        return candidates[random.nextInt(candidates.size)]
    }

    // ---------------------------------------------------------------- 网格几何与查询

    /** 某格的六邻格（仅返回棋盘内合法格）；顺序固定：左、右、左上、右上、左下、右下。 */
    fun neighbors(row: Int, col: Int): List<BubbleCell> {
        if (!isValidCell(row, col)) return emptyList()
        val offsets = if (row % 2 == 0) EVEN_ROW_NEIGHBOR_OFFSETS else ODD_ROW_NEIGHBOR_OFFSETS
        val result = ArrayList<BubbleCell>(6)
        for (offset in offsets) {
            val neighborRow = row + offset[0]
            val neighborCol = col + offset[1]
            if (isValidCell(neighborRow, neighborCol)) {
                result.add(BubbleCell(neighborRow, neighborCol))
            }
        }
        return result
    }

    /** 返回 [origin] 所在同色连通块（含自身）；空格或非法格返回空列表。不会修改棋盘。 */
    fun findCluster(origin: BubbleCell): List<BubbleCell> = findCluster(origin.row, origin.col)

    /** 返回 (row, col) 所在同色连通块（含自身）；空格或非法格返回空列表。不会修改棋盘。 */
    fun findCluster(row: Int, col: Int): List<BubbleCell> {
        if (!isValidCell(row, col)) return emptyList()
        val color = grid[row][col] ?: return emptyList()
        val visited = Array(ROWS) { BooleanArray(cellsInRow(it)) }
        val cluster = ArrayList<BubbleCell>()
        val queue = ArrayDeque<BubbleCell>()
        visited[row][col] = true
        queue.add(BubbleCell(row, col))
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            cluster.add(cell)
            for (neighbor in neighbors(cell.row, cell.col)) {
                if (visited[neighbor.row][neighbor.col]) continue
                if (grid[neighbor.row][neighbor.col] != color) continue
                visited[neighbor.row][neighbor.col] = true
                queue.add(neighbor)
            }
        }
        return cluster
    }

    /** 移除 [origin] 所在同色连通块；数量不足 [MIN_MATCH] 时不消除并返回空列表。 */
    fun popCluster(origin: BubbleCell): List<BubbleCell> {
        if (!isValidCell(origin.row, origin.col)) return emptyList()
        if (grid[origin.row][origin.col] == null) return emptyList()
        val cluster = findCluster(origin.row, origin.col)
        if (cluster.size < MIN_MATCH) return emptyList()
        for (cell in cluster) {
            grid[cell.row][cell.col] = null
        }
        return cluster
    }

    /** 返回所有与顶行不连通的悬空泡泡（不修改棋盘）。 */
    fun findFloating(): List<BubbleCell> {
        val visited = Array(ROWS) { BooleanArray(cellsInRow(it)) }
        val queue = ArrayDeque<BubbleCell>()
        for (col in 0 until cellsInRow(0)) {
            if (grid[0][col] != null) {
                visited[0][col] = true
                queue.add(BubbleCell(0, col))
            }
        }
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            for (neighbor in neighbors(cell.row, cell.col)) {
                if (visited[neighbor.row][neighbor.col]) continue
                if (grid[neighbor.row][neighbor.col] == null) continue
                visited[neighbor.row][neighbor.col] = true
                queue.add(neighbor)
            }
        }
        val floating = ArrayList<BubbleCell>()
        for (row in 0 until ROWS) {
            for (col in grid[row].indices) {
                if (grid[row][col] != null && !visited[row][col]) {
                    floating.add(BubbleCell(row, col))
                }
            }
        }
        return floating
    }

    /** 移除并返回所有悬空泡泡（不处理得分，得分由落点结算累加）。 */
    fun removeFloating(): List<BubbleCell> {
        val floating = findFloating()
        for (cell in floating) {
            grid[cell.row][cell.col] = null
        }
        return floating
    }

    /** 读取某格颜色；非法格或空格返回 null。 */
    fun colorAt(row: Int, col: Int): Int? = if (isValidCell(row, col)) grid[row][col] else null

    /** 在空格放置一颗指定颜色的泡泡；非法格、越界颜色或已占用时返回 false。不会触发消除。 */
    fun attach(cell: BubbleCell, color: Int): Boolean {
        if (!isValidCell(cell.row, cell.col)) return false
        if (color !in 0 until colorCount) return false
        if (grid[cell.row][cell.col] != null) return false
        grid[cell.row][cell.col] = color
        return true
    }

    /**
     * 寻找飞行泡泡在 (x, y) 处应吸附的格子：在“顶行或与已占用格相邻”的空格中取距离最近者。
     * 距离相同时按行、列顺序取先出现者，保证确定性。棋盘已满时返回 null。
     */
    fun findAttachCell(x: Float, y: Float): BubbleCell? {
        var best: BubbleCell? = null
        var bestDistance = Float.MAX_VALUE
        for (row in 0 until ROWS) {
            for (col in 0 until cellsInRow(row)) {
                if (grid[row][col] != null) continue
                val anchored = row == 0 || neighbors(row, col).any { grid[it.row][it.col] != null }
                if (!anchored) continue
                val dx = x - cellCenterX(row, col)
                val dy = y - cellCenterY(row)
                val distance = dx * dx + dy * dy
                if (distance < bestDistance - ATTACH_TIE_EPSILON) {
                    bestDistance = distance
                    best = BubbleCell(row, col)
                }
            }
        }
        return best
    }

    // ---------------------------------------------------------------- 瞄准与射击

    /** 朝棋盘坐标中的目标点瞄准；角度被限制在竖直方向左右各 [MAX_AIM_RADIANS] 内。 */
    fun aimAt(targetX: Float, targetY: Float) {
        if (isGameOver || projectile != null) return
        val dx = targetX - SHOOTER_X
        val up = (SHOOTER_Y - targetY).coerceAtLeast(MIN_AIM_UP)
        aimAngle = atan2(dx, up).coerceIn(-MAX_AIM_RADIANS, MAX_AIM_RADIANS)
    }

    /** 直接设置瞄准角（0 为正上方，正值偏右，单位为弧度）。 */
    fun setAimAngle(angle: Float) {
        if (isGameOver || projectile != null) return
        aimAngle = angle.coerceIn(-MAX_AIM_RADIANS, MAX_AIM_RADIANS)
    }

    /** 发射当前泡泡；已有泡泡在飞行或本局结束时返回 false。 */
    fun shoot(): Boolean {
        if (isGameOver || projectile != null) return false
        projectile = Projectile(
            x = SHOOTER_X,
            y = SHOOTER_Y,
            angle = aimAngle,
            color = currentColor,
        )
        shotsFired += 1
        lastOutcome = null
        stepAccumulator = 0f
        return true
    }

    /**
     * 推进飞行中的泡泡。内部按 1/120 秒固定步长推进，碰撞或触顶时立即吸附并完成结算，
     * 返回时 [projectile] 为 null。没有泡泡在飞行时为空操作。
     *
     * 传入的帧间隔只会被累计并按完整固定步消费（余量留到下一帧），因此无论调用方
     * 以 16ms、10ms 还是任意分片调用，泡泡的飞行轨迹都与 [previewAim] 逐帧一致。
     */
    fun advance(deltaSeconds: Float) {
        if (isGameOver || projectile == null) return
        stepAccumulator += deltaSeconds.coerceIn(0f, MAX_ADVANCE_SECONDS)
        while (true) {
            val current = projectile ?: break
            if (stepAccumulator < FIXED_STEP_SECONDS) break
            stepAccumulator -= FIXED_STEP_SECONDS
            advanceProjectile(current, FIXED_STEP_SECONDS)
            if (projectile == null) {
                // 已吸附落地：丢弃本帧剩余的累计时间。
                stepAccumulator = 0f
                break
            }
        }
    }

    private fun advanceProjectile(current: Projectile, step: Float) {
        var x = current.x + sin(current.angle) * PROJECTILE_SPEED * step
        var y = current.y - cos(current.angle) * PROJECTILE_SPEED * step
        var angle = current.angle
        if (x < BUBBLE_RADIUS) {
            x = 2f * BUBBLE_RADIUS - x
            angle = -angle
        }
        if (x > GRID_WIDTH - BUBBLE_RADIUS) {
            x = 2f * (GRID_WIDTH - BUBBLE_RADIUS) - x
            angle = -angle
        }
        val hit = y <= BUBBLE_RADIUS || collides(x, y)
        if (!hit) {
            projectile = current.copy(x = x, y = y, angle = angle)
            return
        }
        projectile = null
        val cell = findAttachCell(x, y)
        if (cell == null) {
            // 棋盘已经没有任何可吸附的空位，直接判负。
            isGameOver = true
            lastOutcome = ShotOutcome(
                attached = null,
                popped = emptyList(),
                fallen = emptyList(),
                scoreGained = 0,
                clearedBoard = false,
            )
            return
        }
        land(cell, current.color)
    }

    private fun collides(x: Float, y: Float): Boolean {
        for (row in 0 until ROWS) {
            for (col in grid[row].indices) {
                if (grid[row][col] == null) continue
                val dx = x - cellCenterX(row, col)
                val dy = y - cellCenterY(row)
                if (dx * dx + dy * dy < COLLISION_DISTANCE_SQUARED) return true
            }
        }
        return false
    }

    /** 泡泡落地：吸附、同色消除、悬空掉落、计分、胜负判定并补下一颗。 */
    private fun land(cell: BubbleCell, color: Int) {
        grid[cell.row][cell.col] = color
        var popped: List<BubbleCell> = emptyList()
        var fallen: List<BubbleCell> = emptyList()
        var gained = 0

        val cluster = findCluster(cell.row, cell.col)
        if (cluster.size >= MIN_MATCH) {
            popped = popCluster(cell)
            poppedCount += popped.size
            gained += popped.size * POINTS_PER_POPPED
            fallen = removeFloating()
            if (fallen.isNotEmpty()) {
                fallenCount += fallen.size
                gained += fallen.size * POINTS_PER_FALLEN
            }
        }

        val cleared = isBoardEmpty()
        val crowded = hasDangerousBubble()
        if (cleared) {
            isCleared = true
            isGameOver = true
            gained += CLEAR_BONUS
        } else if (crowded) {
            isGameOver = true
        }
        score += gained
        lastOutcome = ShotOutcome(
            attached = cell,
            popped = popped,
            fallen = fallen,
            scoreGained = gained,
            clearedBoard = cleared,
        )
        if (!isGameOver) {
            currentColor = nextColor
            nextColor = pickColor()
            aimAngle = 0f
        }
    }

    private fun isBoardEmpty(): Boolean {
        for (row in 0 until ROWS) {
            for (col in grid[row].indices) {
                if (grid[row][col] != null) return false
            }
        }
        return true
    }

    private fun hasDangerousBubble(): Boolean {
        for (row in DEATH_ROW until ROWS) {
            for (col in grid[row].indices) {
                if (grid[row][col] != null) return true
            }
        }
        return false
    }

    // ---------------------------------------------------------------- 预瞄与快照

    /**
     * 预测当前瞄准角度的飞行轨迹（含撞墙反弹与最终吸附格心），供瞄准辅助线使用。
     * 与真实飞行共用同一套碰撞、吸附规则；本局结束或泡泡在飞行中时返回空列表。
     */
    fun previewAim(): List<AimPoint> {
        if (isGameOver || projectile != null) return emptyList()
        val points = ArrayList<AimPoint>()
        points.add(AimPoint(SHOOTER_X, SHOOTER_Y))
        var x = SHOOTER_X
        var y = SHOOTER_Y
        var angle = aimAngle
        var iterations = 0
        while (iterations < PREVIEW_MAX_STEPS) {
            iterations += 1
            x += sin(angle) * PROJECTILE_SPEED * FIXED_STEP_SECONDS
            y -= cos(angle) * PROJECTILE_SPEED * FIXED_STEP_SECONDS
            if (x < BUBBLE_RADIUS) {
                x = 2f * BUBBLE_RADIUS - x
                angle = -angle
            }
            if (x > GRID_WIDTH - BUBBLE_RADIUS) {
                x = 2f * (GRID_WIDTH - BUBBLE_RADIUS) - x
                angle = -angle
            }
            if (iterations % PREVIEW_SAMPLE_EVERY == 0) {
                points.add(AimPoint(x, y))
            }
            if (y <= BUBBLE_RADIUS || collides(x, y)) {
                val cell = findAttachCell(x, y)
                if (cell != null) {
                    points.add(AimPoint(cellCenterX(cell.row, cell.col), cellCenterY(cell.row)))
                } else {
                    points.add(AimPoint(x, y))
                }
                break
            }
        }
        return points
    }

    /** 只读快照，用于 UI 渲染与测试比较。 */
    fun snapshot(): BubbleShooterSnapshot = BubbleShooterSnapshot(
        rows = grid.map { row -> row.toList() },
        currentColor = currentColor,
        nextColor = nextColor,
        aimAngle = aimAngle,
        projectile = projectile,
        score = score,
        shotsFired = shotsFired,
        poppedCount = poppedCount,
        fallenCount = fallenCount,
        isGameOver = isGameOver,
        isCleared = isCleared,
    )

    companion object {
        const val COLUMNS = 10
        const val ROWS = 13
        const val DEATH_ROW = 12
        const val INITIAL_ROWS = 5
        const val MIN_COLOR_COUNT = 2
        const val MAX_COLOR_COUNT = 10
        const val DEFAULT_COLOR_COUNT = 5
        const val MIN_MATCH = 3
        const val POINTS_PER_POPPED = 10
        const val POINTS_PER_FALLEN = 20
        const val CLEAR_BONUS = 100
        const val BUBBLE_RADIUS = 1f
        const val GRID_WIDTH = 20f
        const val PLAYFIELD_HEIGHT = 28f
        const val SHOOTER_X = 10f
        const val SHOOTER_Y = 26.5f
        const val PROJECTILE_SPEED = 46f

        private const val MAX_INITIAL_ROWS = DEATH_ROW - 1
        private const val FIXED_STEP_SECONDS = 1f / 120f
        private const val MAX_ADVANCE_SECONDS = 5f
        private const val MIN_AIM_UP = 0.5f
        private const val ATTACH_TIE_EPSILON = 1e-4f
        private const val PREVIEW_MAX_STEPS = 900
        private const val PREVIEW_SAMPLE_EVERY = 5
        private const val COLLISION_DISTANCE_SQUARED = 4f

        /** 相邻两行的行距，使相邻泡泡恰好相切。 */
        val ROW_PITCH: Float = sqrt(3.0).toFloat()

        /** 底部警戒线：泡泡落到该行（含）以下即本局结束。 */
        val DEATH_LINE_Y: Float = 1f + DEATH_ROW * ROW_PITCH

        /** 瞄准角上限：竖直方向左右各 75 度。 */
        val MAX_AIM_RADIANS: Float = (75.0 * PI / 180.0).toFloat()

        private val EVEN_ROW_NEIGHBOR_OFFSETS: Array<IntArray> = arrayOf(
            intArrayOf(0, -1),
            intArrayOf(0, 1),
            intArrayOf(-1, -1),
            intArrayOf(-1, 0),
            intArrayOf(1, -1),
            intArrayOf(1, 0),
        )

        private val ODD_ROW_NEIGHBOR_OFFSETS: Array<IntArray> = arrayOf(
            intArrayOf(0, -1),
            intArrayOf(0, 1),
            intArrayOf(-1, 0),
            intArrayOf(-1, 1),
            intArrayOf(1, 0),
            intArrayOf(1, 1),
        )

        /** 某行的合法格数：偶数行 10 格，奇数行 9 格。 */
        fun cellsInRow(row: Int): Int = if (row % 2 == 0) COLUMNS else COLUMNS - 1

        fun isValidCell(row: Int, col: Int): Boolean = row in 0 until ROWS && col in 0 until cellsInRow(row)

        /** 格心横坐标（世界单位）。 */
        fun cellCenterX(row: Int, col: Int): Float = 1f + col * 2f + (row % 2) * 1f

        /** 格心纵坐标（世界单位）。 */
        fun cellCenterY(row: Int): Float = 1f + row * ROW_PITCH

        /**
         * 用指定棋盘构造引擎（主要供测试与自定义关卡使用）。
         * 未提供的行视为空行；非法颜色会被忽略。
         */
        fun fromRows(
            rows: List<List<Int?>>,
            seed: Long = 0L,
            colorCount: Int = DEFAULT_COLOR_COUNT,
            currentColor: Int = 0,
            nextColor: Int = 1,
        ): BubbleShooterEngine {
            val engine = BubbleShooterEngine(seed = seed, colorCount = colorCount, initialRows = 0)
            engine.loadRows(rows)
            engine.currentColor = currentColor.coerceIn(0, colorCount - 1)
            engine.nextColor = nextColor.coerceIn(0, colorCount - 1)
            engine.lastOutcome = null
            return engine
        }
    }
}
