package com.playbox.app.games.whackamole

enum class WhackPhase { READY, RUNNING, PAUSED, FINISHED }

data class WhackAMoleUiState(
    val phase: WhackPhase = WhackPhase.READY,
    val elapsedMillis: Long = 0L,
    val score: Int = 0,
    val combo: Int = 0,
    val hits: Int = 0,
    val misses: Int = 0,
    val maxCombo: Int = 0,
    val activeHoles: Set<Int> = emptySet(),
    val hitHole: Int? = null,
    val hitPoints: Int = 0,
    val showResult: Boolean = false,
    val isNewRecord: Boolean = false,
) {
    val timeLeftMillis: Long get() = (WHACK_DURATION_MILLIS - elapsedMillis).coerceAtLeast(0L)
    val timeLeftSeconds: Int get() = ((timeLeftMillis + 999L) / 1000L).toInt()
    val progress: Float get() = (elapsedMillis.toFloat() / WHACK_DURATION_MILLIS).coerceIn(0f, 1f)
    val accuracyPercent: Int
        get() {
            val taps = hits + misses
            return if (taps == 0) 0 else (hits * 100f / taps).toInt()
        }
    val isRunning: Boolean get() = phase == WhackPhase.RUNNING
    val isPaused: Boolean get() = phase == WhackPhase.PAUSED
    val hasStarted: Boolean get() = phase != WhackPhase.READY
}
