package com.playbox.app.games.sokoban

import kotlin.random.Random

/**
 * Generates harder Sokoban levels by running the game backwards from a solved state.
 *
 * Every level starts with all boxes on targets and repeatedly "pulls" a box one cell
 * towards the player. Reversing that recorded sequence is a valid solution, so the
 * generated level is solvable by construction.
 */
object SokobanGenerator {
    private data class ReversePull(
        val player: Int,
        val boxFrom: Int,
    )

    fun generate(levelIndex: Int, random: Random = Random.Default): SokobanLevel {
        val index = levelIndex.coerceAtLeast(0)
        repeat(120) {
            generateOnce(index, random)?.let { return it }
        }
        // A fixed fallback keeps the game playable if a tiny random board is exhausted.
        return SOKOBAN_LEVELS[index % SOKOBAN_LEVELS.size].copy(name = "自动关卡 ${index + 1}")
    }

    private fun generateOnce(index: Int, random: Random): SokobanLevel? {
        val tier = (index / 3).coerceAtMost(5)
        val width = 7 + tier
        val height = 7 + tier
        val boxCount = when (tier) {
            0 -> 2
            1 -> 3
            2 -> 3
            3 -> 4
            4 -> 5
            else -> 6
        }
        val wallCount = 2 + tier * 3
        val pulls = 14 + tier * 10

        val border = buildSet {
            for (column in 0 until width) {
                add(column)
                add((height - 1) * width + column)
            }
            for (row in 0 until height) {
                add(row * width)
                add(row * width + width - 1)
            }
        }
        val floor = (0 until width * height).filterNot { it in border }.toMutableSet()
        if (floor.size < boxCount + 8) return null

        val walls = mutableSetOf<Int>()
        val wallCandidates = floor.toList().shuffled(random)
        for (candidate in wallCandidates) {
            if (walls.size >= wallCount) break
            // Keep the tiny boards from becoming a one-cell maze.
            if (candidate % width !in 1 until width - 1) continue
            walls += candidate
        }
        floor.removeAll(walls)
        if (floor.size < boxCount + 2) return null

        val targets = floor.shuffled(random).take(boxCount).toSet()
        if (targets.size != boxCount) return null
        val boxes = targets.toMutableSet()

        val playerNeighbours = targets
            .flatMap { neighbours(it, width, height) }
            .filter { it in floor && it !in boxes && it !in targets }
            .distinct()
        if (playerNeighbours.isEmpty()) return null
        var player = playerNeighbours.random(random)

        fun walkPlayer(steps: Int) {
            repeat(steps) {
                val options = neighbours(player, width, height).filter { it in floor && it !in boxes }
                if (options.isEmpty()) return
                player = options.random(random)
            }
        }

        fun ensurePlayerOffTarget(): Boolean {
            repeat(12) {
                if (player !in targets) return true
                val options = neighbours(player, width, height).filter { it in floor && it !in boxes }
                if (options.isEmpty()) return false
                player = options.random(random)
            }
            return player !in targets
        }

        fun availablePulls(): List<ReversePull> {
            val row = player / width
            val column = player % width
            return buildList {
                for (direction in SokobanDirection.entries) {
                    val boxRow = row + direction.dy
                    val boxColumn = column + direction.dx
                    val backRow = row - direction.dy
                    val backColumn = column - direction.dx
                    if (boxRow !in 0 until height || boxColumn !in 0 until width) continue
                    if (backRow !in 0 until height || backColumn !in 0 until width) continue
                    val boxFrom = boxRow * width + boxColumn
                    val back = backRow * width + backColumn
                    if (boxFrom !in boxes) continue
                    if (back !in floor || back in boxes) continue
                    add(ReversePull(back, boxFrom))
                }
            }
        }

        fun applyPull(pull: ReversePull) {
            boxes.remove(pull.boxFrom)
            boxes += player
            player = pull.player
        }

        repeat(pulls) {
            walkPlayer(random.nextInt(3) + 1)
            if (!ensurePlayerOffTarget()) return null
            val candidates = availablePulls()
            if (candidates.isEmpty()) return@repeat
            applyPull(candidates.random(random))
        }

        // Every box must start off a target; otherwise the player sees boxes that
        // are already solved. Keep pulling until the board has no pre-placed box.
        var repair = 0
        while (boxes.any { it in targets } && repair < 200) {
            walkPlayer(random.nextInt(3) + 1)
            if (!ensurePlayerOffTarget()) return null
            val candidates = availablePulls()
            if (candidates.isEmpty()) return null
            applyPull(candidates.random(random))
            repair++
        }

        if (boxes.any { it in targets }) return null
        return SokobanLevel(
            name = "自动关卡 ${index + 1}",
            width = width,
            height = height,
            walls = walls,
            targets = targets,
            startPlayer = player,
            startBoxes = boxes,
        )
    }

    private fun neighbours(index: Int, width: Int, height: Int): List<Int> {
        val row = index / width
        val column = index % width
        return buildList {
            if (row > 0) add(index - width)
            if (row < height - 1) add(index + width)
            if (column > 0) add(index - 1)
            if (column < width - 1) add(index + 1)
        }
    }
}

/**
 * 12 关公开领域精选关卡之后，自动生成后续关卡。
 */
object SokobanCampaign {
    const val LEVEL_COUNT = 12

    fun levelAt(levelIndex: Int, random: Random = Random.Default): SokobanLevel {
        val index = levelIndex.coerceAtLeast(0)
        return SOKOBAN_CAMPAIGN_LEVELS.getOrNull(index)
            ?: SokobanGenerator.generate(index, random)
    }
}
