package com.playbox.app.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing

/**
 * Shared motion durations in milliseconds. Game-specific animation can
 * use [GameMotion] or define a duration next to the game when the motion is
 * part of the game rules.
 */
object AppMotion {
    const val INSTANT = 90
    const val FAST = 120
    const val QUICK = 140
    const val ENTER = 160
    const val NORMAL = 180
    const val SCREEN_FADE = 200
    const val NAV = 220
    const val SLOW = 240
    const val EMPHASIZED = 420

    val standardEasing = FastOutSlowInEasing
    val exitEasing = LinearOutSlowInEasing
}

/** Gameplay-specific timings that are part of the game's feel. */
object GameMotion {
    const val HIT = 150
    const val SPAWN = 620
}
