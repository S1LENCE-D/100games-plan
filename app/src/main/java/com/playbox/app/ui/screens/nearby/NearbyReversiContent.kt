package com.playbox.app.ui.screens.nearby

import com.playbox.app.ui.theme.GameShapes

import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.playbox.app.games.nearby.NearbyReversiUiState
import com.playbox.app.games.nearby.NearbyUiState
import com.playbox.app.games.reversi.REVERSI_BLACK
import com.playbox.app.games.reversi.REVERSI_EMPTY
import com.playbox.app.games.reversi.REVERSI_SIZE
import com.playbox.app.games.reversi.REVERSI_WHITE
import com.playbox.app.ui.theme.GameColors

@Composable
internal fun NearbyReversiContent(
    state: NearbyUiState,
    onCell: (Int) -> Unit,
    onNext: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val game = state.reversi
    val localPlayer = if (state.isHost) REVERSI_BLACK else REVERSI_WHITE
    val localTurn = !game.isGameOver && game.currentPlayer == localPlayer
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val boardSize = (LocalConfiguration.current.screenHeightDp.dp - 145.dp).coerceAtLeast(180.dp)
    val info = "你执${if (localPlayer == REVERSI_BLACK) "黑" else "白"}，夹住对方棋子即可翻转。"

    if (landscape) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(boardSize)
                    .clip(GameShapes.Board)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                ReversiOnlineBoard(state, localTurn, onCell, Modifier.fillMaxSize())
            }
            Column(modifier = Modifier.weight(1f)) {
                InfoCard(title = "联机黑白棋", message = info)
                Spacer(modifier = Modifier.height(8.dp))
                ReversiStatus(game, localPlayer, localTurn, state.isHost, onNext)
                AppButton(variant = AppButtonVariant.Text, onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) {
                    Text("退出游戏")
                }
            }
        }
        return
    }

    InfoCard(title = "联机黑白棋", message = info)
    Spacer(modifier = Modifier.height(12.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(GameShapes.Board)
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        ReversiOnlineBoard(state, localTurn, onCell, Modifier.fillMaxSize())
    }
    Spacer(modifier = Modifier.height(12.dp))
    ReversiStatus(game, localPlayer, localTurn, state.isHost, onNext)
    AppButton(variant = AppButtonVariant.Text, onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) {
        Text("退出游戏")
    }
}

@Composable
private fun ReversiStatus(
    game: NearbyReversiUiState,
    localPlayer: Int,
    localTurn: Boolean,
    isHost: Boolean,
    onNext: () -> Unit,
) {
    val message = when {
        game.isGameOver && game.winner == 0 -> "平局"
        game.isGameOver && game.winner == localPlayer -> "你赢了"
        game.isGameOver -> "对方赢了"
        game.passedPlayer == localPlayer -> "你无子可下，已跳过一回合"
        game.passedPlayer != 0 -> "对方无子可下，跳过一回合"
        localTurn -> "轮到你落子"
        else -> "等待对方落子"
    }
    Text(
        text = message,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = if (game.isGameOver) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = "黑 ${game.blackCount} · 白 ${game.whiteCount}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    if (game.isGameOver) {
        Spacer(modifier = Modifier.height(8.dp))
        if (isHost) {
            AppButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text("下一轮") }
        } else {
            Text(
                text = "等待房主开始下一轮",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ReversiOnlineBoard(
    state: NearbyUiState,
    enabled: Boolean,
    onCell: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val game = state.reversi
    val boardColor = GameColors.ReversiFelt
    val lineColor = Color.Black.copy(alpha = 0.35f)
    val accent = MaterialTheme.colorScheme.tertiary
    Canvas(
        modifier = modifier.pointerInput(enabled, game.board) {
            detectTapGestures { offset ->
                if (!enabled) return@detectTapGestures
                val cell = size.width / REVERSI_SIZE
                val column = (offset.x / cell).toInt().coerceIn(0, REVERSI_SIZE - 1)
                val row = (offset.y / cell).toInt().coerceIn(0, REVERSI_SIZE - 1)
                onCell(row * REVERSI_SIZE + column)
            }
        },
    ) {
        drawRect(boardColor)
        val cell = size.width / REVERSI_SIZE
        for (index in 0..REVERSI_SIZE) {
            drawLine(lineColor, Offset(index * cell, 0f), Offset(index * cell, size.height), 1f)
            drawLine(lineColor, Offset(0f, index * cell), Offset(size.width, index * cell), 1f)
        }
        val legal = if (enabled) {
            game.board.indices.filter { index ->
                game.board[index] == REVERSI_EMPTY && flipsFor(game.board, index, game.currentPlayer).isNotEmpty()
            }
        } else emptyList()
        for (row in 0 until REVERSI_SIZE) {
            for (column in 0 until REVERSI_SIZE) {
                val index = row * REVERSI_SIZE + column
                val center = Offset((column + 0.5f) * cell, (row + 0.5f) * cell)
                if (index in legal) {
                    drawCircle(accent.copy(alpha = 0.55f), radius = cell * 0.12f, center = center)
                }
                val player = game.board.getOrElse(index) { REVERSI_EMPTY }
                if (player == REVERSI_EMPTY) continue
                val radius = cell * 0.38f
                drawCircle(Color.Black.copy(alpha = 0.22f), radius, Offset(center.x + 1.2f, center.y + 2f))
                drawCircle(
                    if (player == REVERSI_BLACK) GameColors.ReversiBlack else GameColors.ReversiWhite,
                    radius,
                    center,
                )
                drawCircle(
                    Color.White.copy(alpha = if (player == REVERSI_BLACK) 0.16f else 0.45f),
                    radius * 0.5f,
                    Offset(center.x - radius * 0.25f, center.y - radius * 0.28f),
                )
            }
        }
        game.lastMove?.let { index ->
            val row = index / REVERSI_SIZE
            val column = index % REVERSI_SIZE
            drawCircle(
                accent,
                radius = cell * 0.44f,
                center = Offset((column + 0.5f) * cell, (row + 0.5f) * cell),
                style = Stroke(2.5f),
            )
        }
    }
}

private fun flipsFor(board: List<Int>, index: Int, player: Int): List<Int> {
    if (index !in board.indices || board[index] != REVERSI_EMPTY) return emptyList()
    val row = index / REVERSI_SIZE
    val column = index % REVERSI_SIZE
    val opponent = if (player == REVERSI_BLACK) REVERSI_WHITE else REVERSI_BLACK
    val result = mutableListOf<Int>()
    for (dr in -1..1) {
        for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            val line = mutableListOf<Int>()
            var r = row + dr
            var c = column + dc
            while (r in 0 until REVERSI_SIZE && c in 0 until REVERSI_SIZE) {
                val at = r * REVERSI_SIZE + c
                if (board[at] == opponent) {
                    line += at
                } else {
                    if (board[at] == player && line.isNotEmpty()) result += line
                    break
                }
                r += dr
                c += dc
            }
        }
    }
    return result
}
