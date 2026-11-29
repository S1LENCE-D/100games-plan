package com.playbox.app.games.whackamole

import kotlin.random.Random

const val WHACK_DURATION_MILLIS = 45_000L
const val WHACK_COLUMNS = 3
const val WHACK_ROWS = 3
const val WHACK_HOLE_COUNT = WHACK_COLUMNS * WHACK_ROWS

/** 地鼠到点后仍保留的额外命中宽限，避免后期视觉与判定过于严苛。 */
const val WHACK_HIT_GRACE_MILLIS = 150L

data class WhackHit(
    val hit: Boolean,
    val points: Int,
)

/**
 * 打地鼠的纯计时引擎。时间统一由外部传入，便于 UI 动画和 JVM 单测复用。
 * 地鼠在 450ms 后开始出现；间隔与停留时间随剩余时间缩短。
 */
class WhackAMoleEngine(
    private val random: Random = Random.Default,
) {
    private val activeUntil = mutableMapOf<Int, Long>()
    private var nextSpawnAt = 450L
    private var lastSpawnHole = -1

    var elapsedMillis: Long = 0L
        private set
    var score: Int = 0
        private set
    var combo: Int = 0
        private set
    var maxCombo: Int = 0
        private set
    var hits: Int = 0
        private set
    var misses: Int = 0
        private set

    val activeHoles: Set<Int> get() = activeUntil.keys.toSet()
    val timeLeftMillis: Long get() = (WHACK_DURATION_MILLIS - elapsedMillis).coerceAtLeast(0L)
    val isFinished: Boolean get() = elapsedMillis >= WHACK_DURATION_MILLIS
    val accuracy: Float
        get() {
            val taps = hits + misses
            return if (taps == 0) 0f else hits.toFloat() / taps
        }

    fun update(elapsed: Long) {
        val now = elapsed.coerceAtLeast(elapsedMillis).coerceAtMost(WHACK_DURATION_MILLIS)
        elapsedMillis = now
        removeExpired(now)
        var safety = 0
        while (now >= nextSpawnAt && safety < 6) {
            removeExpired(now)
            if (activeUntil.size < 3) {
                val free = (0 until WHACK_HOLE_COUNT).filterNot { it in activeUntil }
                if (free.isNotEmpty()) {
                    val withoutRepeat = free.filterNot { it == lastSpawnHole }
                    val choices = withoutRepeat.ifEmpty { free }
                    val hole = choices[random.nextInt(choices.size)]
                    activeUntil[hole] = nextSpawnAt + upDuration(nextSpawnAt)
                    lastSpawnHole = hole
                }
            }
            nextSpawnAt += spawnInterval(nextSpawnAt)
            safety++
        }
        removeExpired(now)
    }

    fun whack(index: Int, at: Long = elapsedMillis): WhackHit {
        update(at)
        val expiresAt = activeUntil[index]
        if (expiresAt != null && elapsedMillis < expiresAt + WHACK_HIT_GRACE_MILLIS) {
            activeUntil.remove(index)
            combo++
            maxCombo = maxOf(maxCombo, combo)
            hits++
            val points = 10 + (combo - 1).coerceAtMost(10) * 2
            score += points
            return WhackHit(hit = true, points = points)
        }
        combo = 0
        misses++
        return WhackHit(hit = false, points = 0)
    }

    private fun removeExpired(now: Long) {
        val iterator = activeUntil.entries.iterator()
        while (iterator.hasNext()) {
            if (now >= iterator.next().value + WHACK_HIT_GRACE_MILLIS) iterator.remove()
        }
    }

    private fun spawnInterval(at: Long): Long {
        val progress = at.toFloat() / WHACK_DURATION_MILLIS
        return (760L - (progress * 380L).toLong()).coerceIn(380L, 760L)
    }

    private fun upDuration(at: Long): Long {
        val progress = at.toFloat() / WHACK_DURATION_MILLIS
        return (950L - (progress * 250L).toLong()).coerceIn(700L, 950L)
    }
}
