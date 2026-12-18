package com.playbox.app.ui.theme

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 全局响应式断点，避免各页面各自写 600/900/1200。 */
object AppBreakpoints {
    const val Compact = 600
    const val Medium = 900
    const val Expanded = 1200
}

/** 统一页面最大内容宽度。 */
object AppContentWidth {
    val Settings = 760.dp
    val Detail = 840.dp
    val Lobby = 1200.dp
}

/**
 * 首页网格列数：compact 宽度两列；其余宽度按 900/1200 两档细分。
 * 单独抽成纯函数便于测试，也避免页面重复写断点组合。
 */
fun appGridColumns(widthDp: Int, compact: Boolean): Int = when {
    compact -> 2
    widthDp < AppBreakpoints.Medium -> 3
    widthDp < AppBreakpoints.Expanded -> 4
    else -> 5
}

/** 页面水平内边距：compact 手机使用 20dp，其余宽度使用 24dp。 */
fun appHorizontalPadding(compact: Boolean): Dp =
    if (compact) AppSpacing.lg else AppSpacing.xxl

/**
 * 页面容器：居中限制最大宽度，并在手机/大屏间切换统一页边距。
 * [scrollState] 不为空时启用纵向滚动，设置页和详情页共用。
 */
@Composable
fun AppScreenContainer(
    maxWidth: Dp,
    modifier: Modifier = Modifier,
    scrollState: ScrollState? = null,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    horizontalPadding: Dp = appHorizontalPadding(isCompactAppWidth()),
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .fillMaxHeight()
                .then(if (scrollState != null) Modifier.verticalScroll(scrollState) else Modifier)
                .padding(horizontal = horizontalPadding),
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}
