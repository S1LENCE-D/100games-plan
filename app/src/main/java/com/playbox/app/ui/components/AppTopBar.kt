package com.playbox.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.playbox.app.ui.theme.LocalAppDarkTheme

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

/**
 * 顶栏毛玻璃所需的背景信息：当前全局背景位图与根容器尺寸。
 * 由根导航容器提供，顶栏内部据此绘制与根背景对齐的模糊副本。
 */
internal data class AppTopBarBackdrop(
    val bitmap: Bitmap,
    val rootWidth: Dp,
    val rootHeight: Dp,
)

internal val LocalAppTopBarBackdrop = staticCompositionLocalOf<AppTopBarBackdrop?> { null }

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
    useBackdropBlur: Boolean = true,
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    val backdrop = LocalAppTopBarBackdrop.current
    Box(modifier = modifier.fillMaxWidth()) {
        if (useBackdropBlur && backdrop != null) {
            AppTopBarBackdropLayer(
                backdrop = backdrop,
                modifier = Modifier.matchParentSize(),
            )
        }
        TopAppBar(
            title = title,
            modifier = Modifier.fillMaxWidth(),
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


/**
 * 顶栏毛玻璃层：模糊背景副本与遮罩在顶栏自身范围内绘制，
 * 位于页面内容之上、顶栏标题与按钮之下；遮罩自上而下渐隐，使模糊强度向顶栏底部递减。
 */
@Composable
private fun AppTopBarBackdropLayer(
    backdrop: AppTopBarBackdrop,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Black,
                            0.55f to Color.Black.copy(alpha = 0.78f),
                            1f to Color.Transparent,
                        ),
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        Image(
            bitmap = backdrop.bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .requiredSize(backdrop.rootWidth, backdrop.rootHeight)
                .blur(
                    radius = 24.dp,
                    edgeTreatment = BlurredEdgeTreatment.Unbounded,
                ),
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
        )
        val scrimAlpha = if (LocalAppDarkTheme.current) 0.46f else 0.34f
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = scrimAlpha)),
        )
    }
}
