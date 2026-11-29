package com.playbox.app.games.sokoban

import kotlinx.serialization.Serializable

enum class SokobanDirection(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0),
}

enum class SokobanMoveResult {
    WALL,
    BLOCKED,
    WALK,
    PUSH,
}

data class SokobanLevel(
    val name: String,
    val width: Int,
    val height: Int,
    val walls: Set<Int>,
    val targets: Set<Int>,
    val startPlayer: Int,
    val startBoxes: Set<Int>,
) {
    val cellCount: Int get() = width * height

    fun index(row: Int, column: Int): Int = row * width + column

    fun row(index: Int): Int = index / width

    fun column(index: Int): Int = index % width
}

@Serializable
data class SokobanSnapshot(
    val levelIndex: Int,
    val player: Int,
    val boxes: List<Int>,
    val moves: Int,
    val pushes: Int,
    val totalScore: Int,
    val levelName: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val walls: List<Int> = emptyList(),
    val targets: List<Int> = emptyList(),
    val startPlayer: Int = -1,
    val startBoxes: List<Int> = emptyList(),
)

/**
 * 推箱子规则引擎。棋盘坐标以左上角为 (0,0)，方向移动一格。
 */
class SokobanEngine(
    val level: SokobanLevel,
    val levelIndex: Int = 0,
    initialPlayer: Int = level.startPlayer,
    initialBoxes: Set<Int> = level.startBoxes,
    initialMoves: Int = 0,
    initialPushes: Int = 0,
    initialTotalScore: Int = 0,
) {
    private var playerIndex = initialPlayer
    private var boxes = initialBoxes.toMutableSet()
    private var moves = initialMoves
    private var pushes = initialPushes
    private var totalScore = initialTotalScore
    private val history = ArrayDeque<SokobanHistory>()

    val player: Int get() = playerIndex
    val boxPositions: Set<Int> get() = boxes
    val moveCount: Int get() = moves
    val pushCount: Int get() = pushes
    val score: Int get() = totalScore

    val isSolved: Boolean get() = boxes.isNotEmpty() && boxes.all { it in level.targets }
    val boxesOnTargets: Int get() = boxes.count { it in level.targets }

    /**
     * 简单的角落死锁检测：未在目标点上的箱子，如果被两面相邻墙夹在角落，就再也推不出来了。
     * 这不是完整的推箱子死锁判定，但能覆盖最常见、最容易让玩家误以为“本关无解”的情况。
     */
    val hasStuckBox: Boolean
        get() = boxes.any { box ->
            box !in level.targets && isCorner(box)
        }

    private fun isCorner(index: Int): Boolean {
        val row = level.row(index)
        val column = level.column(index)
        val up = row == 0 || index - level.width in level.walls
        val down = row == level.height - 1 || index + level.width in level.walls
        val left = column == 0 || index - 1 in level.walls
        val right = column == level.width - 1 || index + 1 in level.walls
        return (up && left) || (up && right) || (down && left) || (down && right)
    }

    fun move(direction: SokobanDirection): SokobanMoveResult {
        if (isSolved) return SokobanMoveResult.BLOCKED
        val row = level.row(playerIndex) + direction.dy
        val column = level.column(playerIndex) + direction.dx
        if (row !in 0 until level.height || column !in 0 until level.width) {
            return SokobanMoveResult.WALL
        }
        val next = level.index(row, column)
        if (next in level.walls) return SokobanMoveResult.WALL

        val result: SokobanMoveResult
        if (next in boxes) {
            val boxRow = row + direction.dy
            val boxColumn = column + direction.dx
            if (boxRow !in 0 until level.height || boxColumn !in 0 until level.width) {
                return SokobanMoveResult.BLOCKED
            }
            val beyond = level.index(boxRow, boxColumn)
            if (beyond in level.walls || beyond in boxes) return SokobanMoveResult.BLOCKED
            history.addLast(SokobanHistory(playerIndex, boxes.toSet(), moves, pushes))
            boxes.remove(next)
            boxes.add(beyond)
            playerIndex = next
            pushes++
            moves++
            result = SokobanMoveResult.PUSH
        } else {
            history.addLast(SokobanHistory(playerIndex, boxes.toSet(), moves, pushes))
            playerIndex = next
            moves++
            result = SokobanMoveResult.WALK
        }
        return result
    }

    fun undo(): Boolean {
        val previous = history.removeLastOrNull() ?: return false
        playerIndex = previous.player
        boxes = previous.boxes.toMutableSet()
        moves = previous.moves
        pushes = previous.pushes
        return true
    }

    fun reset() {
        playerIndex = level.startPlayer
        boxes = level.startBoxes.toMutableSet()
        moves = 0
        pushes = 0
        history.clear()
    }

    /** 记录过关奖励；由 ViewModel 在关卡完成时调用。 */
    fun addLevelScore(levelScore: Int) {
        totalScore += levelScore
    }

    fun levelScore(): Int {
        val base = 300 + level.startBoxes.size * 180 + level.walls.size * 5
        return (base - moves * 4 - pushes * 6).coerceAtLeast(120)
    }

    fun snapshot(): SokobanSnapshot = SokobanSnapshot(
        levelIndex = levelIndex,
        player = playerIndex,
        boxes = boxes.sorted(),
        moves = moves,
        pushes = pushes,
        totalScore = totalScore,
        levelName = level.name,
        width = level.width,
        height = level.height,
        walls = level.walls.sorted(),
        targets = level.targets.sorted(),
        startPlayer = level.startPlayer,
        startBoxes = level.startBoxes.sorted(),
    )

    companion object {
        fun restore(snapshot: SokobanSnapshot): SokobanEngine? {
            val level = if (snapshot.width > 0 && snapshot.height > 0 && snapshot.startPlayer >= 0) {
                SokobanLevel(
                    name = snapshot.levelName.ifBlank { "已保存的推箱子关卡" },
                    width = snapshot.width,
                    height = snapshot.height,
                    walls = snapshot.walls.toSet(),
                    targets = snapshot.targets.toSet(),
                    startPlayer = snapshot.startPlayer,
                    startBoxes = snapshot.startBoxes.toSet(),
                )
            } else {
                SOKOBAN_CAMPAIGN_LEVELS.getOrNull(snapshot.levelIndex) ?: return null
            }
            if (snapshot.player !in 0 until level.cellCount) return null
            if (snapshot.boxes.any { it !in 0 until level.cellCount }) return null
            if (level.startBoxes.any { it !in 0 until level.cellCount }) return null
            if (level.targets.isEmpty() || level.startBoxes.isEmpty()) return null
            return SokobanEngine(
                level = level,
                levelIndex = snapshot.levelIndex,
                initialPlayer = snapshot.player,
                initialBoxes = snapshot.boxes.toSet(),
                initialMoves = snapshot.moves,
                initialPushes = snapshot.pushes,
                initialTotalScore = snapshot.totalScore,
            )
        }
    }
}

private data class SokobanHistory(
    val player: Int,
    val boxes: Set<Int>,
    val moves: Int,
    val pushes: Int,
)

private fun level(name: String, vararg rows: String): SokobanLevel {
    require(rows.isNotEmpty())
    val width = rows.maxOf { it.length }
    require(rows.all { it.length == width }) { "Sokoban level rows must have equal length" }
    val walls = mutableSetOf<Int>()
    val targets = mutableSetOf<Int>()
    var player = -1
    val boxes = mutableSetOf<Int>()
    rows.forEachIndexed { row, line ->
        line.forEachIndexed { column, char ->
            val index = row * width + column
            when (char) {
                '#' -> walls += index
                '.' -> targets += index
                '$' -> boxes += index
                '*' -> { boxes += index; targets += index }
                '@' -> player = index
                '+' -> { player = index; targets += index }
                ' ' -> Unit
                else -> error("Unknown Sokoban tile: $char")
            }
        }
    }
    require(player >= 0) { "Sokoban level needs a player" }
    require(boxes.isNotEmpty()) { "Sokoban level needs a box" }
    return SokobanLevel(name, width, rows.size, walls, targets, player, boxes)
}

val SOKOBAN_LEVELS: List<SokobanLevel> = listOf(
    level(
        "第一关 · 直线",
        "#######",
        "#     #",
        "# @$. #",
        "#     #",
        "#######",
    ),
    level(
        "第二关 · 向上推",
        "#######",
        "#  .  #",
        "#  $  #",
        "#  @  #",
        "#     #",
        "#######",
    ),
    level(
        "第三关 · 转个弯",
        "#######",
        "#     #",
        "# .$  #",
        "#  @  #",
        "#     #",
        "#######",
    ),
    level(
        "第四关 · 绕过墙",
        "########",
        "# .    #",
        "# $ #  #",
        "#   @  #",
        "#      #",
        "########",
    ),
    level(
        "第五关 · 两箱两洞",
        "#########",
        "# .   . #",
        "# $   $ #",
        "#   @   #",
        "#########",
    ),
    level(
        "第六关 · 双排仓库",
        "##########",
        "# .    . #",
        "# $ ## $ #",
        "#   @    #",
        "#        #",
        "##########",
    ),
)

/**
 * 主线 12 关。关卡地图选自 David W. Skinner 的公开领域关卡集
 * Microban（#59/#60/#85/#104/#115/#64/#77/#100/#116）和 Sasquatch（#1/#2/#9）。
 * 仅导入关卡布局，未复制上游代码；来源与处理方式见 docs/SOKOBAN_LEVEL_CREDITS.md。
 */
val SOKOBAN_CAMPAIGN_LEVELS: List<SokobanLevel> = listOf(
    level(
        "第 1 关 · 入门仓库",
        "###############",
        "############# #",
        "##          # #",
        "## ####### @###",
        "## #         ##",
        "## #  $   #  ##",
        "## $$ #####  ##",
        "####  # # ...##",
        "#  #### #    ##",
        "#       #######",
        "###############",
    ),
    level(
        "第 2 关 · 回形走廊",
        "############",
        "# ##########",
        "# #       ##",
        "###@##### ##",
        "##  #   # ##",
        "##  #   $.##",
        "##  ##$##.##",
        "###$##  #.##",
        "##   $  #.##",
        "##   #  ####",
        "#########  #",
        "############",
    ),
    level(
        "第 3 关 · 三箱迷阵",
        "#############",
        "#       #####",
        "# #######  ##",
        "# # $      ##",
        "# #   $ $  ##",
        "# # #########",
        "### # .  #  #",
        "##  # #  #  #",
        "##  @ . ##  #",
        "### # # #   #",
        "# #   . #   #",
        "# #######   #",
        "#############",
    ),
    level(
        "第 4 关 · 双层货架",
        "###########",
        "#    ######",
        "######   ##",
        "##    $  ##",
        "##  $#$#@##",
        "#### #   ##",
        "#  # ... ##",
        "#  ###  ###",
        "#    #  # #",
        "#    #### #",
        "###########",
    ),
    level(
        "第 5 关 · 横向仓库",
        "##############",
        "#    #####   #",
        "######   #####",
        "##     #    ##",
        "##  #.....  ##",
        "###  ## # ####",
        "# #$$@$$$ #  #",
        "# #     ###  #",
        "# #######    #",
        "##############",
    ),
    level(
        "第 6 关 · 转角货道",
        "############",
        "# ######   #",
        "###    #   #",
        "##   $ #   #",
        "##  $$ #   #",
        "#### .######",
        "#  ##.# @ ##",
        "#   #.  $ ##",
        "#   #. #####",
        "#   ####   #",
        "############",
    ),
    level(
        "第 7 关 · 窄门",
        "#############",
        "########### #",
        "## @ .... # #",
        "##   ####$###",
        "### #  $ $ ##",
        "# # $      ##",
        "# #   #######",
        "# #####     #",
        "#############",
    ),
    level(
        "第 8 关 · 小仓",
        "##########",
        "######## #",
        "## @#  # #",
        "##.$   # #",
        "##. # $###",
        "##.$#   ##",
        "##. # $ ##",
        "##  #   ##",
        "##########",
        "##########",
    ),
    level(
        "第 9 关 · 并排货箱",
        "############",
        "#     ######",
        "#   ###   ##",
        "#####.....##",
        "## @$$$$$ ##",
        "##     # ###",
        "######   # #",
        "#    ##### #",
        "############",
    ),
    level(
        "第 10 关 · 老仓库",
        "#############",
        "#   ###     #",
        "#  ## # #####",
        "# ##  ###  ##",
        "### $      ##",
        "##   @$ #  ##",
        "#### $###  ##",
        "#  #  #..  ##",
        "# ## ##.# ###",
        "# #      ## #",
        "# #     ##  #",
        "# #######   #",
        "#############",
    ),
    level(
        "第 11 关 · 分岔走廊",
        "###########",
        "# ## ######",
        "### ## . ##",
        "## ## $. ##",
        "# ## $   ##",
        "### $@ ####",
        "## $  ##  #",
        "##.. ## ###",
        "##   # ## #",
        "###### #  #",
        "###########",
    ),
    level(
        "第 12 关 · 终点仓",
        "###########",
        "###########",
        "##. .    ##",
        "##.$. .  ##",
        "### ###@ ##",
        "# #  $  ###",
        "# # $$ ## #",
        "# #  $ #  #",
        "# #  ###  #",
        "# ####    #",
        "###########",
    ),
)
