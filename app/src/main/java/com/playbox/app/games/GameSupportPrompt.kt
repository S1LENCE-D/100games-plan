package com.playbox.app.games

const val SUPPORT_PROMPT_AFTER_MILLIS = 5 * 60 * 1000L

fun shouldShowSupportPrompt(playedMillis: Long, alreadyShown: Boolean): Boolean =
    !alreadyShown && playedMillis >= SUPPORT_PROMPT_AFTER_MILLIS
