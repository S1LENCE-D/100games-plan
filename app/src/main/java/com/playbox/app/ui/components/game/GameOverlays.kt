package com.playbox.app.ui.components.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.playbox.app.feedback.FeedbackController
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.components.AppIconBadge
import com.playbox.app.ui.components.AppConfirmDialog
import com.playbox.app.ui.theme.AppControlSize
import com.playbox.app.ui.theme.AppElevation
import com.playbox.app.ui.theme.AppMotion
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.ui.theme.tabularNumbers

@Composable
fun GameReadyOverlay(
    title: String,
    description: String,
    onStart: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    startLabel: String = "开始游戏",
    showTutorial: Boolean = true,
    options: @Composable ColumnScope.() -> Unit = {},
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.42f)),
            contentAlignment = Alignment.Center,
        ) {
            ElevatedCard(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.xxl)
                    .heightIn(max = (maxHeight * 0.92f).coerceAtLeast(200.dp)),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = AppElevation.modal),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(AppSpacing.xxl),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    if (showTutorial) {
                        Spacer(modifier = Modifier.height(AppSpacing.sm))
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(if (showTutorial) AppSpacing.xl else AppSpacing.md))
                    options()
                    Spacer(modifier = Modifier.height(AppSpacing.xxl))
                    AppButton(
                        onClick = {
                            FeedbackController.tap()
                            onStart()
                        },
                        variant = AppButtonVariant.Tonal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = AppControlSize.primaryAction),
                    ) {
                        Text(text = startLabel)
                    }
                    AppButton(
                        onClick = {
                            FeedbackController.tap()
                            onDismissRequest()
                        },
                        variant = AppButtonVariant.Text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = AppControlSize.minTouch),
                    ) {
                        Text(text = "返回大厅")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> GameSegmentedOptions(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = {
                    FeedbackController.tap()
                    onSelect(option)
                },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = options.size,
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = AppControlSize.minTouch),
                icon = {},
                label = {
                    Text(
                        text = label(option),
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

@Composable
fun GameOptionSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(
                value = checked,
                onValueChange = { checked ->
                    FeedbackController.tap()
                    onCheckedChange(checked)
                },
                role = Role.Switch,
            )
            .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.size(AppSpacing.md))
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
fun GamePauseOverlay(
    visible: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExitRequest: () -> Unit,
    onHelpRequest: (() -> Unit)? = null,
) {
    if (!visible) return

    Dialog(
        onDismissRequest = onExitRequest,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        var appeared by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { appeared = true }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.52f)),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(
                visible = appeared,
                enter = fadeIn(animationSpec = tween(AppMotion.ENTER)) +
                    scaleIn(
                        animationSpec = tween(AppMotion.NORMAL, easing = AppMotion.standardEasing),
                        initialScale = 0.96f,
                    ),
                exit = fadeOut(animationSpec = tween(AppMotion.FAST)) +
                    scaleOut(animationSpec = tween(AppMotion.FAST), targetScale = 0.98f),
            ) {
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.xxxl)
                        .widthIn(max = 480.dp)
                        .heightIn(max = (maxHeight * 0.92f).coerceAtLeast(200.dp)),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = AppElevation.modal),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(AppSpacing.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "已暂停",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.sm))
                        Text(
                            text = "休息一下，准备好后继续。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.xxl))
                        AppButton(
                            onClick = {
                                FeedbackController.tap()
                                onResume()
                            },
                            variant = AppButtonVariant.Tonal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = AppControlSize.primaryAction),
                        ) {
                            Text(text = "继续游戏")
                        }
                        if (onHelpRequest != null) {
                            AppButton(
                                onClick = {
                                    FeedbackController.tap()
                                    onHelpRequest()
                                },
                                variant = AppButtonVariant.Text,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = AppControlSize.minTouch),
                            ) {
                                Text(text = "玩法详情")
                            }
                        }
                        Spacer(modifier = Modifier.height(AppSpacing.xs))
                        AppButton(
                            onClick = {
                                FeedbackController.tap()
                                onRestart()
                            },
                            variant = AppButtonVariant.Text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = AppControlSize.minTouch),
                        ) {
                            Text(text = "重新开始")
                        }
                        AppButton(
                            onClick = {
                                FeedbackController.tap()
                                onExitRequest()
                            },
                            variant = AppButtonVariant.Text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = AppControlSize.minTouch),
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Text(text = "退出本局")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GameResultDialog(
    gameName: String,
    score: Int,
    bestScore: Int,
    isNewRecord: Boolean,
    onReplay: () -> Unit,
    onExit: () -> Unit,
    scoreLabel: String = "本局得分",
    scoreSuffix: String = "",
    details: List<String> = emptyList(),
    extraActionLabel: String? = null,
    onExtraAction: (() -> Unit)? = null,
    replayLabel: String = "再来一局",
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(AppSpacing.xxl),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(animationSpec = tween(AppMotion.NAV)) +
                    scaleIn(
                        animationSpec = tween(AppMotion.SLOW, easing = AppMotion.standardEasing),
                        initialScale = 0.86f,
                    ),
                exit = fadeOut(animationSpec = tween(AppMotion.QUICK)) +
                    scaleOut(animationSpec = tween(AppMotion.QUICK), targetScale = 0.92f),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .heightIn(max = maxHeight.coerceAtLeast(200.dp)),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = AppElevation.modal,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(AppSpacing.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AppIconBadge(
                            icon = Icons.Filled.Star,
                            size = 60.dp,
                            iconSize = 28.dp,
                            containerColor = if (isNewRecord) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (isNewRecord) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.lg))
                        Text(
                            text = if (isNewRecord) "新纪录！" else "本局结束",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.xs))
                        Text(
                            text = gameName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.xl))
                        Text(
                            text = scoreLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$score$scoreSuffix",
                            style = MaterialTheme.typography.displaySmall.tabularNumbers(),
                        )
                        if (details.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(AppSpacing.sm))
                            details.forEach { detail ->
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(AppSpacing.md))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(AppSpacing.md))
                        Text(
                            text = "本机最高分 $bestScore$scoreSuffix",
                            style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.xxl))
                        if (extraActionLabel != null && onExtraAction != null) {
                            AppButton(
                                onClick = {
                                    FeedbackController.tap()
                                    onExtraAction()
                                },
                                variant = AppButtonVariant.Secondary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = AppControlSize.minTouch),
                            ) {
                                Text(text = extraActionLabel)
                            }
                            Spacer(modifier = Modifier.height(AppSpacing.sm))
                        }
                        AppButton(
                            onClick = {
                                FeedbackController.tap()
                                onReplay()
                            },
                            variant = AppButtonVariant.Tonal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = AppControlSize.minTouch),
                        ) {
                            Text(text = replayLabel)
                        }
                        Spacer(modifier = Modifier.height(AppSpacing.xs))
                        AppButton(
                            onClick = {
                                FeedbackController.tap()
                                onExit()
                            },
                            variant = AppButtonVariant.Text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = AppControlSize.minTouch),
                        ) {
                            Text(text = "返回大厅")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExitGameConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    autoSave: Boolean = false,
) {
    AppConfirmDialog(
        title = "退出本局？",
        text = if (autoSave) {
            "退出时会自动保存当前进度，下次进入可恢复。"
        } else {
            "当前局尚未完成的进度不会保存。"
        },
        confirmLabel = "退出",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        icon = Icons.Filled.Warning,
        destructive = true,
    )
}
