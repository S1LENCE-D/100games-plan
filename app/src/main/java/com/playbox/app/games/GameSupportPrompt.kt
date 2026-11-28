package com.playbox.app.games

const val SUPPORT_PROMPT_AFTER_MILLIS = 5 * 60 * 1000L
const val SUPPORT_PROMPT_COOLDOWN_MILLIS = 7L * 24 * 60 * 60 * 1000L

fun shouldShowSupportPrompt(playedMillis: Long, alreadyShown: Boolean): Boolean =
    !alreadyShown && playedMillis >= SUPPORT_PROMPT_AFTER_MILLIS

/**
 * 支持提示每周最多一次；时间戳为 0 表示从未提示过。
 * 设备时间回拨时不弹提示，避免反复触发。
 */
fun isSupportPromptCooldownElapsed(
    nowMillis: Long,
    lastShownAtMillis: Long,
): Boolean {
    if (lastShownAtMillis <= 0L) return true
    if (nowMillis < lastShownAtMillis) return false
    return nowMillis - lastShownAtMillis >= SUPPORT_PROMPT_COOLDOWN_MILLIS
}
