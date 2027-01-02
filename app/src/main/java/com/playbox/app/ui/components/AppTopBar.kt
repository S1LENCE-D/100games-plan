package com.playbox.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 顶栏操作项。图标以 lambda 传入，兼容 Material 图标和游戏自定义绘制的暂停图标。
 * 超过 3 项时由 [AppTopBar] 自动收进“更多操作”菜单。
 */
data class AppTopBarAction(
    val contentDescription: String,
    val onClick: () -> Unit,
    val icon: @Composable () -> Unit,
    val enabled: Boolean = true,
)

private const val MaxInlineTopBarActions = 2

/** M3 TopAppBar 内容区高度；根层顶栏模糊用它叠加状态栏高度。 */
internal val AppTopBarHeight = 64.dp

/**
 * 顶栏操作分布：不超过 3 项时全部直接展示；超过 3 项时保留前 2 项，其余进入溢出菜单。
 * 单独抽成纯函数，便于测试与后续复用。
 */
internal fun <T> splitTopBarActions(actions: List<T>): Pair<List<T>, List<T>> {
    if (actions.size <= 3) return actions to emptyList()
    return actions.take(MaxInlineTopBarActions) to actions.drop(MaxInlineTopBarActions)
}

/**
 * 应用统一顶栏：标题、可选返回按钮与右侧操作。
 * 返回按钮统一使用 AutoMirrored ArrowBack，调用方只需提供无障碍描述。
 *
 * 传 [actionItems] 时启用溢出菜单；仅传 [actions] lambda 时保持原有自由排版。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = "返回",
    actions: @Composable RowScope.() -> Unit = {},
    actionItems: List<AppTopBarAction>? = null,
    overflowContentDescription: String = "更多操作",
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    TopAppBar(
        title = title,
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
        ),
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = backContentDescription,
                    )
                }
            }
        },
        actions = {
            if (actionItems == null) {
                actions()
            } else {
                val (inlineActions, overflowActions) = splitTopBarActions(actionItems)
                inlineActions.forEach { action ->
                    IconButton(
                        onClick = action.onClick,
                        enabled = action.enabled,
                        modifier = Modifier.semantics {
                            contentDescription = action.contentDescription
                        },
                    ) {
                        action.icon()
                    }
                }
                if (overflowActions.isNotEmpty()) {
                    Box {
                        IconButton(
                            onClick = { overflowExpanded = true },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = overflowContentDescription,
                            )
                        }
                        DropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false },
                        ) {
                            overflowActions.forEach { action ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = action.contentDescription,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    onClick = {
                                        overflowExpanded = false
                                        action.onClick()
                                    },
                                    enabled = action.enabled,
                                    leadingIcon = action.icon,
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

/**
 * 首页品牌顶栏：保留大号品牌标题（headlineSmall），其余页面使用默认 titleLarge 顶栏。
 * 标题单行省略，避免大字体/窄屏下与右侧操作区挤压。
 */
@Composable
fun AppTopBarBrand(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    AppTopBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
        actions = actions,
    )
}
