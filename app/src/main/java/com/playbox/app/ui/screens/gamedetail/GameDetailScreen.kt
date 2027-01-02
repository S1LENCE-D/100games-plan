package com.playbox.app.ui.screens.gamedetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.playbox.app.AppContainer
import com.playbox.app.ui.components.AppSectionHeader
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.components.AppChip
import com.playbox.app.ui.components.AppTopBar
import com.playbox.app.ui.components.SoftCard
import com.playbox.app.ui.theme.AppContentWidth
import com.playbox.app.ui.theme.AppControlSize
import com.playbox.app.ui.theme.AppScreenContainer
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.domain.model.GameId
import com.playbox.app.domain.model.GameInfo
import com.playbox.app.games.GameRegistry
import com.playbox.app.ui.components.EmptyState
import com.playbox.app.ui.components.GameGlyph
import com.playbox.app.ui.components.HighScoreBadge
import com.playbox.app.ui.components.hasScore
import com.playbox.app.ui.util.TrackScreen
import com.playbox.app.diagnostics.TrackRecomposition
import com.playbox.app.ui.util.ScrollProbe

@Composable
fun GameDetailRouteScreen(
    container: AppContainer,
    gameSlug: String,
    onBack: () -> Unit,
    onStartGame: (GameId) -> Unit,
) {
    val viewModel: GameDetailViewModel = viewModel(
        factory = GameDetailViewModel.factory(
            gameSlug = gameSlug,
            statsRepository = container.gameStatsRepository,
        ),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    TrackScreen("游戏详情")

    LaunchedEffect(viewModel, snackbarHostState) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is GameDetailEvent.FavoriteChanged -> {
                    if (event.isFavorite) {
                        "已收藏《${event.gameName}》"
                    } else {
                        "已取消收藏《${event.gameName}》"
                    }
                }

                GameDetailEvent.OperationFailed -> "操作失败，请稍后再试"
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    GameDetailScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onToggleFavorite = viewModel::toggleFavorite,
        onStartGame = {
            uiState.game?.id?.let(onStartGame)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameDetailScreen(
    uiState: GameDetailUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onStartGame: () -> Unit,
) {
    TrackRecomposition("GameDetailScreen")
    val scrollState = rememberScrollState()
    ScrollProbe(screen = "游戏详情") { scrollState.isScrollInProgress }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TrackRecomposition("GameDetailTopBar")
            AppTopBar(
                title = { Text(text = "游戏详情") },
                onBack = onBack,
                backContentDescription = "返回大厅",
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        TrackRecomposition("GameDetailContent")
        val game = uiState.game
        if (game == null) {
            EmptyState(
                title = "找不到这款游戏",
                message = "它可能已经下架，返回大厅看看其他游戏吧。",
                actionLabel = "返回大厅",
                onAction = onBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                icon = Icons.Filled.SearchOff,
            )
            return@Scaffold
        }

        AppScreenContainer(
            maxWidth = AppContentWidth.Detail,
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Spacer(modifier = Modifier.height(AppSpacing.sm))
            GameHero(
                game = game,
                isFavorite = uiState.isFavorite,
                onToggleFavorite = onToggleFavorite,
            )
            Spacer(modifier = Modifier.height(AppSpacing.xl))
            GameStatsCard(uiState = uiState, game = game)
            Spacer(modifier = Modifier.height(AppSpacing.xl))
            AppSectionHeader(
                title = "玩法规则",
                style = MaterialTheme.typography.titleLarge,
                contentPadding = PaddingValues(bottom = AppSpacing.md),
            )
            SoftCard(
                modifier = Modifier.fillMaxWidth(),
                ) {
                Column(modifier = Modifier.padding(AppSpacing.lg)) {
                    game.rules.forEachIndexed { index, rule ->
                        if (index > 0) {
                            Spacer(modifier = Modifier.height(AppSpacing.md))
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                modifier = Modifier
                                    .padding(top = AppSpacing.sm)
                                    .size(8.dp),
                                shape = MaterialTheme.shapes.extraSmall,
                                color = MaterialTheme.colorScheme.primary,
                                content = {},
                            )
                            Spacer(modifier = Modifier.width(AppSpacing.md))
                            Text(
                                text = rule,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(AppSpacing.xl))
            val isPlayable = GameRegistry.isPlayable(game.id)
            SoftCard(
                modifier = Modifier.fillMaxWidth(),
                ) {
                Column(modifier = Modifier.padding(AppSpacing.lg)) {
                    Text(
                        text = if (isPlayable) "准备开始" else "即将开放",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(AppSpacing.xs))
                    Text(
                        text = if (isPlayable) {
                            "开始后本机最高分会自动保存，随时可以再来一局。"
                        } else {
                            "玩法引擎将在后续阶段接入，先试试已经开放的游戏吧。"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(AppSpacing.lg))
                    AppButton(
                        onClick = onStartGame,
                        variant = AppButtonVariant.Tonal,
                        enabled = isPlayable,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = AppControlSize.minTouch),
                    ) {
                        Text(text = if (isPlayable) "开始游戏" else "游戏即将开放")
                    }
                }
            }
            Spacer(modifier = Modifier.height(AppSpacing.xxxl))
        }
    }
}

@Composable
private fun GameHero(
    game: GameInfo,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        GameGlyph(gameId = game.id, size = 88.dp)
        Spacer(modifier = Modifier.width(AppSpacing.lg))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = game.name,
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            Text(
                text = game.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(AppSpacing.sm))
            Row(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .padding(horizontal = AppSpacing.xs),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = game.category.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                AppChip(
                    label = if (isFavorite) "已收藏" else "收藏",
                    onClick = onToggleFavorite,
                    leadingIcon = if (isFavorite) {
                        Icons.Filled.Favorite
                    } else {
                        Icons.Filled.FavoriteBorder
                    },
                )
            }
        }
    }
}

@Composable
private fun GameStatsCard(
    uiState: GameDetailUiState,
    game: GameInfo,
) {
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        ) {
        Column(modifier = Modifier.padding(AppSpacing.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "本机最高分",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(AppSpacing.sm))
                    HighScoreBadge(game = game, score = uiState.highScore)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "游玩次数",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(AppSpacing.sm))
                    Text(
                        text = "${uiState.playCount} 局",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (uiState.isLoading) {
                Spacer(modifier = Modifier.height(AppSpacing.md))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(AppSpacing.md))
                Text(
                    text = "正在读取本机成绩…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}
