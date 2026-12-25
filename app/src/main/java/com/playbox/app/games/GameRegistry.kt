package com.playbox.app.games

import com.playbox.app.domain.model.GameId

/**
 * 集中维护当前可玩的游戏，后续会持续扩充此集合。
 */
object GameRegistry {
    private val playableGames: Set<GameId> = setOf(
        GameId.GAME_2048,
        GameId.TETRIS,
        GameId.SNAKE,
        GameId.BREAKOUT,
        GameId.MINESWEEPER,
        GameId.MEMORY,
        GameId.SUDOKU,
        GameId.TIC_TAC_TOE,
        GameId.CONNECT_FOUR,
        GameId.REVERSI,
        GameId.SIMON,
        GameId.FIFTEEN_PUZZLE,
        GameId.REACTION,
        GameId.DINO,
        GameId.BALL_BATTLE,
        GameId.GOMOKU,
        GameId.CHESS,
        GameId.XIANGQI,
        GameId.UNO,
        GameId.DOUDIZHU,
        GameId.LIQUID_SORT,
        GameId.KLOTSKI,
        GameId.WHACK_A_MOLE,
        GameId.EATCAT,
        GameId.CHECKERS,
        GameId.KLONDIKE,
        GameId.NONOGRAM,
        GameId.LIANLIAN,
        GameId.MASTERMIND,
        GameId.POINT24,
        GameId.HANOI,
        GameId.PINBALL,
        GameId.STACK_TOWER,
        GameId.SPIDER,
        GameId.FREECELL,
        GameId.BUBBLE_SHOOTER,
        GameId.MATCH3,
        GameId.DOWN_100,
    )

    fun isPlayable(gameId: GameId): Boolean = gameId in playableGames
}
