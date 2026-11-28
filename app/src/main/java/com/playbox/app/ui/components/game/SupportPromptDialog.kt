package com.playbox.app.ui.components.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 游戏时长达到阈值后、退出游戏时显示的自愿支持提示。
 * “继续游戏”只关闭弹窗；“暂不并退出”和“去支持”都会离开当前对局。
 */
@Composable
fun SupportPromptDialog(
    onSupport: () -> Unit,
    onDeclineAndExit: () -> Unit,
    onContinuePlaying: () -> Unit,
) {
    Dialog(
        onDismissRequest = onContinuePlaying,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    Button(
                        onClick = onSupport,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("去支持作者")
                    }
                    TextButton(
                        onClick = onDeclineAndExit,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("暂不，退出游戏")
                    }
                    TextButton(
                        onClick = onContinuePlaying,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("继续游戏")
                    }
                }
            }
        }
    }
}
