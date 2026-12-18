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
import com.playbox.app.games.connectfour.CONNECT_FOUR_COLUMNS
import com.playbox.app.games.connectfour.CONNECT_FOUR_RED
import com.playbox.app.games.connectfour.CONNECT_FOUR_ROWS
import com.playbox.app.games.nearby.NearbyConnectFourUiState
import com.playbox.app.games.nearby.NearbyUiState
import com.playbox.app.ui.theme.GameColors

@Composable
internal fun NearbyConnectFourContent(
    state: NearbyUiState,
    onColumn: (Int) -> Unit,
    onNext: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val game = state.connectFour
    val localPlayer = if (state.isHost) CONNECT_FOUR_RED else 2
    val localTurn = !game.isGameOver && game.currentPlayer == localPlayer
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val boardHeight = (LocalConfiguration.current.screenHeightDp.dp - 150.dp).coerceAtLeast(180.dp)
    val boardWidth = (boardHeight * 7f / 6f).coerceAtMost(LocalConfiguration.current.screenWidthDp.dp * 0.58f)
    val info = "你执${if (localPlayer == CONNECT_FOUR_RED) "红" else "黄"}，点击列投放棋子。"

    if (landscape) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(boardWidth)
                    .clip(GameShapes.Board)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                ConnectFourOnlineBoard(state, localTurn, onColumn, Modifier.fillMaxSize())
            }
            Column(modifier = Modifier.weight(1f)) {
                InfoCard(title = "联机四子棋", message = info)
                Spacer(modifier = Modifier.height(8.dp))
                ConnectFourStatus(game, localPlayer, localTurn, state.isHost, onNext)
                AppButton(variant = AppButtonVariant.Text, onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) {
                    Text("退出游戏")
                }
            }
        }
        return
    }

    InfoCard(title = "联机四子棋", message = info)
    Spacer(modifier = Modifier.height(12.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(7f / 6f)
            .clip(GameShapes.Board)
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        ConnectFourOnlineBoard(state, localTurn, onColumn, Modifier.fillMaxSize())
    }
    Spacer(modifier = Modifier.height(12.dp))
    ConnectFourStatus(game, localPlayer, localTurn, state.isHost, onNext)
    AppButton(variant = AppButtonVariant.Text, onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) {
        Text("退出游戏")
    }
}

@Composable
private fun ConnectFourStatus(
    game: NearbyConnectFourUiState,
    localPlayer: Int,
    localTurn: Boolean,
    isHost: Boolean,
    onNext: () -> Unit,
) {
    val message = when {
        game.isDraw -> "平局"
        game.winner == localPlayer -> "你赢了"
        game.winner != 0 -> "对方赢了"
        localTurn -> "轮到你落子"
        else -> "等待对方落子"
    }
    Text(
        text = message,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = if (game.isGameOver) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
    )
    Text(
        text = "已落 ${game.board.count { it != 0 }} 手",
        style = MaterialTheme.typography.bodySmall,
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
private fun ConnectFourOnlineBoard(
    state: NearbyUiState,
    enabled: Boolean,
    onColumn: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val game = state.connectFour
    val boardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val holeColor = MaterialTheme.colorScheme.background
    val accent = MaterialTheme.colorScheme.tertiary
    Canvas(
        modifier = modifier.pointerInput(enabled, game.board) {
            detectTapGestures { offset ->
                if (!enabled) return@detectTapGestures
                val column = (offset.x / (size.width / CONNECT_FOUR_COLUMNS)).toInt()
                    .coerceIn(0, CONNECT_FOUR_COLUMNS - 1)
                onColumn(column)
            }
        },
    ) {
        drawRoundRect(color = boardColor, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.035f))
        val cellWidth = size.width / CONNECT_FOUR_COLUMNS
        val cellHeight = size.height / CONNECT_FOUR_ROWS
        val radius = minOf(cellWidth, cellHeight) * 0.36f
        for (row in 0 until CONNECT_FOUR_ROWS) {
            for (column in 0 until CONNECT_FOUR_COLUMNS) {
                val center = Offset((column + 0.5f) * cellWidth, (row + 0.5f) * cellHeight)
                drawCircle(color = holeColor, radius = radius, center = center)
                val player = game.board.getOrElse(row * CONNECT_FOUR_COLUMNS + column) { 0 }
                if (player == 0) continue
                val discColor = if (player == CONNECT_FOUR_RED) GameColors.ConnectFourRed else GameColors.ConnectFourYellow
                drawCircle(color = Color.Black.copy(alpha = 0.24f), radius = radius, center = Offset(center.x + 1.5f, center.y + 2.5f))
                drawCircle(color = discColor, radius = radius * 0.93f, center = center)
                drawCircle(color = Color.White.copy(alpha = 0.2f), radius = radius * 0.48f, center = Offset(center.x - radius * 0.22f, center.y - radius * 0.24f))
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = radius * 0.93f,
                    center = center,
                    style = Stroke(1.2f),
                )
            }
        }
        game.lastMove?.let { move ->
            val center = Offset((move.column + 0.5f) * cellWidth, (move.row + 0.5f) * cellHeight)
            drawCircle(color = accent, radius = radius * 0.2f, center = center)
        }
        game.winningCells.forEach { index ->
            val row = index / CONNECT_FOUR_COLUMNS
            val column = index % CONNECT_FOUR_COLUMNS
            drawCircle(
                color = accent,
                radius = radius * 1.08f,
                center = Offset((column + 0.5f) * cellWidth, (row + 0.5f) * cellHeight),
                style = Stroke(radius * 0.16f),
            )
        }
    }
}
