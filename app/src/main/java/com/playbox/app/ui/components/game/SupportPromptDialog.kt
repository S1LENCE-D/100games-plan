package com.playbox.app.ui.components.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.playbox.app.ui.components.AppDialog
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.theme.AppSpacing

/**
 * 游戏时长达到阈值后、退出游戏时显示的自愿支持提示。
 * “暂不，退出本局”退出本局并在 7 天内不再提示；“我已支持，关闭提醒”永久关闭提示。
 * “继续游戏”只关闭弹窗。
 */
@Composable
fun SupportPromptDialog(
    onSupport: () -> Unit,
    onNotNow: () -> Unit,
    onAlreadySupported: () -> Unit,
    onContinuePlaying: () -> Unit,
) {
    AppDialog(
        onDismissRequest = onContinuePlaying,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "玩了一会儿，支持一下？",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "如果这些游戏给你带来了一点快乐，可以请作者喝杯咖啡。捐赠完全自愿，不影响任何游戏功能。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        AppButton(
            onClick = onSupport,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("去支持作者")
        }
        AppButton(
            onClick = onContinuePlaying,
            variant = AppButtonVariant.Secondary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("继续游戏")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            AppButton(
                onClick = onNotNow,
                variant = AppButtonVariant.Text,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "暂不，退出本局",
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
            AppButton(
                onClick = onAlreadySupported,
                variant = AppButtonVariant.Text,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "我已支持，关闭提醒",
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
        Text(
            text = "暂不，退出本局：7 天内不再提醒。\n我已支持，关闭提醒：永久关闭。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
