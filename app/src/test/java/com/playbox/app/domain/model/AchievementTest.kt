package com.playbox.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementTest {
    @Test
    fun `achievement list is grouped and includes category progress`() {
        assertEquals(20, Achievement.entries.size)
        assertEquals(20, AchievementGroup.entries.sumOf { group ->
            Achievement.entries.count { it.group == group }
        })
        assertEquals(8, Achievement.entries.count { it.group == AchievementGroup.CATEGORY })
    }

    @Test
    fun `category counts match the current catalog`() {
        GameCategory.entries.forEach { category ->
            assertEquals(
                GameCatalog.all.count { it.category == category },
                Achievement.entries.first { it.name == "${category.name}_MASTER" }.target,
            )
            assertEquals(
                minOf(5, GameCatalog.all.count { it.category == category }),
                Achievement.entries.first { it.name == "${category.name}_EXPLORER" }.target,
            )
        }
    }

    @Test
    fun `play counts drive play achievements`() {
        val stats = PlayerStats(playCounts = mapOf(GameId.CHESS to 4, GameId.GAME_2048 to 3))
        assertTrue(Achievement.FIRST_GAME.progressFor(stats).isUnlocked)
        assertTrue(Achievement.FIVE_PLAYS.progressFor(stats).isUnlocked)
        assertFalse(Achievement.TWENTY_PLAYS.progressFor(stats).isUnlocked)
        assertEquals(7, Achievement.FIVE_PLAYS.currentValue(stats))
        assertEquals(2, stats.playedGameCount)
    }

    @Test
    fun `favorite and category achievements use distinct counts`() {
        val strategyGames = GameCatalog.all.filter { it.category == GameCategory.STRATEGY }.take(5)
        val stats = PlayerStats(
            favorites = setOf(GameId.CHESS, GameId.GAME_2048),
            playCounts = strategyGames.associate { it.id to 1 },
        )
        assertEquals(2, Achievement.FAVORITE_THREE.currentValue(stats))
        assertEquals(5, Achievement.STRATEGY_EXPLORER.currentValue(stats))
        assertTrue(Achievement.STRATEGY_EXPLORER.progressFor(stats).isUnlocked)
        assertFalse(Achievement.STRATEGY_MASTER.progressFor(stats).isUnlocked)
        assertEquals(0, stats.playedInCategory(GameCategory.CASUAL))
    }

    @Test
    fun `all-game achievements target the full catalog`() {
        val allIds = GameCatalog.all.map { it.id }
        val stats = PlayerStats(
            favorites = allIds.toSet(),
            playCounts = allIds.associateWith { 1 },
        )
        assertTrue(Achievement.FAVORITE_ALL.progressFor(stats).isUnlocked)
        assertTrue(Achievement.EXPLORER_ALL.progressFor(stats).isUnlocked)
        assertEquals(GameCatalog.all.size, Achievement.EXPLORER_ALL.currentValue(stats))
        assertEquals(1f, Achievement.EXPLORER_ALL.progressFor(stats).fraction)
    }
}
