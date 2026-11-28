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
}
