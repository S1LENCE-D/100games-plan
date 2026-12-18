package com.playbox.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.ui.theme.tabularNumbers

/**
 * 应用统一统计项：大号等宽数字 + 说明文字，颜色跟随当前内容色。
 */
@Composable
fun AppStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.tabularNumbers(),
        )
        Spacer(modifier = Modifier.height(AppSpacing.xs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = LocalContentColor.current.copy(alpha = 0.72f),
        )
    }
}
