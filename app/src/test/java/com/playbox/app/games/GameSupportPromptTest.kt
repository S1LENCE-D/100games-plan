package com.playbox.app.games

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSupportPromptTest {
    @Test
    fun `does not prompt before five minutes`() {
        assertFalse(shouldShowSupportPrompt(SUPPORT_PROMPT_AFTER_MILLIS - 1, alreadyShown = false))
    }

    @Test
    fun `prompts at five minutes`() {
        assertTrue(shouldShowSupportPrompt(SUPPORT_PROMPT_AFTER_MILLIS, alreadyShown = false))
    }

    @Test
    fun `prompts only once per session`() {
        assertFalse(shouldShowSupportPrompt(SUPPORT_PROMPT_AFTER_MILLIS * 2, alreadyShown = true))
    }

    @Test
    fun `allows prompt when never shown`() {
        assertTrue(isSupportPromptCooldownElapsed(nowMillis = 1_000L, lastShownAtMillis = 0L))
    }

    @Test
    fun `blocks prompt during the weekly cooldown`() {
        val now = 10L * 24 * 60 * 60 * 1000
        assertFalse(isSupportPromptCooldownElapsed(now, now - 24L * 60 * 60 * 1000))
    }

    @Test
    fun `allows next prompt after seven days`() {
        val now = 20L * 24 * 60 * 60 * 1000
        assertTrue(isSupportPromptCooldownElapsed(now, now - SUPPORT_PROMPT_COOLDOWN_MILLIS))
    }

    @Test
    fun `blocks prompt when clock moved backwards`() {
        assertFalse(isSupportPromptCooldownElapsed(nowMillis = 1_000L, lastShownAtMillis = 2_000L))
    }
}
