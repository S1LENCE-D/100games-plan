package com.playbox.app.domain.model

import androidx.compose.runtime.Immutable

enum class AchievementGroup(val label: String) {
    PLAY("游玩"),
    FAVORITE("收藏"),
    EXPLORE("探索"),
    CATEGORY("分区"),
}

private fun categoryCatalogCount(category: GameCategory): Int =
    GameCatalog.all.count { it.category == category }

private fun categoryMasterDescription(category: GameCategory): String = when (category) {
    GameCategory.STRATEGY -> "游玩全部 ${categoryCatalogCount(category)} 款棋牌策略游戏"
    GameCategory.PUZZLE -> "游玩全部 ${categoryCatalogCount(category)} 款益智解谜游戏"
    GameCategory.ARCADE -> "游玩全部 ${categoryCatalogCount(category)} 款街机反应游戏"
    GameCategory.CASUAL -> "游玩全部 ${categoryCatalogCount(category)} 款休闲游戏"
}

enum class Achievement(
    val title: String,
    val description: String,
    val target: Int,
    val group: AchievementGroup,
) {
    FIRST_GAME(
        title = "初次登场",
        description = "完成第一局游戏",
        target = 1,
        group = AchievementGroup.PLAY,
    ),
    FIVE_PLAYS(
        title = "渐入佳境",
        description = "累计完成 5 局游戏",
        target = 5,
        group = AchievementGroup.PLAY,
    ),
    TWENTY_PLAYS(
        title = "乐在其中",
        description = "累计完成 20 局游戏",
        target = 20,
        group = AchievementGroup.PLAY,
    ),
    FIFTY_PLAYS(
        title = "久经沙场",
        description = "累计完成 50 局游戏",
        target = 50,
        group = AchievementGroup.PLAY,
    ),
    HUNDRED_PLAYS(
        title = "百战老将",
        description = "累计完成 100 局游戏",
        target = 100,
        group = AchievementGroup.PLAY,
    ),
    FAVORITE_THREE(
        title = "收藏新手",
        description = "收藏 3 款游戏",
        target = 3,
        group = AchievementGroup.FAVORITE,
    ),
    FAVORITE_TEN(
        title = "收藏达人",
        description = "收藏 10 款游戏",
        target = 10,
        group = AchievementGroup.FAVORITE,
    ),
    FAVORITE_ALL(
        title = "收藏大师",
        description = "收藏全部游戏",
        target = GameCatalog.all.size,
        group = AchievementGroup.FAVORITE,
    ),
    EXPLORER_FIVE(
        title = "多面玩家",
        description = "游玩 5 款不同的游戏",
        target = 5,
        group = AchievementGroup.EXPLORE,
    ),
    EXPLORER_TEN(
        title = "兴趣广泛",
        description = "游玩 10 款不同的游戏",
        target = 10,
        group = AchievementGroup.EXPLORE,
    ),
    EXPLORER_TWENTY(
        title = "游戏达人",
        description = "游玩 20 款不同的游戏",
        target = 20,
        group = AchievementGroup.EXPLORE,
    ),
    EXPLORER_ALL(
        title = "全能玩家",
        description = "游玩全部游戏",
        target = GameCatalog.all.size,
        group = AchievementGroup.EXPLORE,
    ),
    STRATEGY_EXPLORER(
        title = "棋牌常客",
        description = "游玩 5 款棋牌策略游戏",
        target = minOf(5, categoryCatalogCount(GameCategory.STRATEGY)),
        group = AchievementGroup.CATEGORY,
    ),
    PUZZLE_EXPLORER(
        title = "解谜好手",
        description = "游玩 5 款益智解谜游戏",
        target = minOf(5, categoryCatalogCount(GameCategory.PUZZLE)),
        group = AchievementGroup.CATEGORY,
    ),
    ARCADE_EXPLORER(
        title = "街机快手",
        description = "游玩 5 款街机反应游戏",
        target = minOf(5, categoryCatalogCount(GameCategory.ARCADE)),
        group = AchievementGroup.CATEGORY,
    ),
    CASUAL_EXPLORER(
        title = "休闲玩家",
        description = "游玩 5 款休闲游戏",
        target = minOf(5, categoryCatalogCount(GameCategory.CASUAL)),
        group = AchievementGroup.CATEGORY,
    ),
    STRATEGY_MASTER(
        title = "棋牌大师",
        description = categoryMasterDescription(GameCategory.STRATEGY),
        target = categoryCatalogCount(GameCategory.STRATEGY),
        group = AchievementGroup.CATEGORY,
    ),
    PUZZLE_MASTER(
        title = "解谜大师",
        description = categoryMasterDescription(GameCategory.PUZZLE),
        target = categoryCatalogCount(GameCategory.PUZZLE),
        group = AchievementGroup.CATEGORY,
    ),
    ARCADE_MASTER(
        title = "街机大师",
        description = categoryMasterDescription(GameCategory.ARCADE),
        target = categoryCatalogCount(GameCategory.ARCADE),
        group = AchievementGroup.CATEGORY,
    ),
    CASUAL_MASTER(
        title = "休闲大师",
        description = categoryMasterDescription(GameCategory.CASUAL),
        target = categoryCatalogCount(GameCategory.CASUAL),
        group = AchievementGroup.CATEGORY,
    ),
    ;

    fun currentValue(stats: PlayerStats): Int = when (this) {
        FIRST_GAME, FIVE_PLAYS, TWENTY_PLAYS, FIFTY_PLAYS, HUNDRED_PLAYS -> stats.totalPlays
        FAVORITE_THREE, FAVORITE_TEN, FAVORITE_ALL -> stats.favorites.size
        EXPLORER_FIVE, EXPLORER_TEN, EXPLORER_TWENTY, EXPLORER_ALL -> stats.playedGameCount
        STRATEGY_EXPLORER, STRATEGY_MASTER -> stats.playedInCategory(GameCategory.STRATEGY)
        PUZZLE_EXPLORER, PUZZLE_MASTER -> stats.playedInCategory(GameCategory.PUZZLE)
        ARCADE_EXPLORER, ARCADE_MASTER -> stats.playedInCategory(GameCategory.ARCADE)
        CASUAL_EXPLORER, CASUAL_MASTER -> stats.playedInCategory(GameCategory.CASUAL)
    }

    fun progressFor(stats: PlayerStats): AchievementProgress = AchievementProgress(
        achievement = this,
        current = currentValue(stats),
    )
}

@Immutable
data class AchievementProgress(
    val achievement: Achievement,
    val current: Int,
) {
    val target: Int get() = achievement.target
    val isUnlocked: Boolean get() = current >= target
    val fraction: Float get() = (current.toFloat() / target).coerceIn(0f, 1f)
}
