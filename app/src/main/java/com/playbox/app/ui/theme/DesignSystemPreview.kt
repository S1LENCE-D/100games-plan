package com.playbox.app.ui.theme

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.playbox.app.domain.model.AppColorPalette
import com.playbox.app.domain.model.ThemeMode
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.components.AppCard
import com.playbox.app.ui.components.AppChip
import com.playbox.app.ui.components.AppIconBadge
import com.playbox.app.ui.components.AppListRow
import com.playbox.app.ui.components.AppRadioRow
import com.playbox.app.ui.components.AppSectionHeader
import com.playbox.app.ui.components.AppSegmentedControl
import com.playbox.app.ui.components.AppStatusBanner
import com.playbox.app.ui.components.AppStatusPill
import com.playbox.app.ui.components.AppSwitchRow
import com.playbox.app.ui.components.AppTextField
import com.playbox.app.ui.components.AppTopBar
import com.playbox.app.ui.components.AppTopBarAction
import com.playbox.app.ui.components.AppTopBarBrand

/**
 * 设计系统组件画廊，仅供 Android Studio Preview 使用。
 * 覆盖浅色/深色、1.3x/2.0x 字体缩放、360dp 手机与 600dp 平板。
 */
@Composable
private fun DesignSystemGallery(darkTheme: Boolean) {
    HundredGamesTheme(
        themeMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
        dynamicColor = false,
        colorPalette = AppColorPalette.BRAND,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                AppTopBarBrand(
                    title = "100Games Plan",
                    actions = {
                        IconButton(onClick = {}) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "打开设置",
                            )
                        }
                    },
                )
                Column(
                    modifier = Modifier.padding(AppSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
                ) {
                    AppSectionHeader(title = "卡片与徽章", count = 3)
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(AppSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                            ) {
                                AppIconBadge(
                                    icon = Icons.Filled.Star,
                                    contentDescription = null,
                                )
                                Column {
                                    Text(
                                        text = "统一卡片",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = "无阴影、1dp 描边、大圆角",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            AppStatusPill(
                                label = "网络良好",
                                icon = Icons.Filled.Wifi,
                                trailingText = "-58 dBm",
                                containerColor = LocalAppStatusColors.current.successContainer,
                                contentColor = LocalAppStatusColors.current.onSuccessContainer,
                            )
                        }
                    }
                    AppStatusBanner(
                        text = "附近房间已关闭，请重新创建或加入。",
                        containerColor = LocalAppStatusColors.current.dangerContainer,
                        contentColor = LocalAppStatusColors.current.onDangerContainer,
                    )

                    AppSectionHeader(title = "按钮")
                    AppButton(
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                        variant = AppButtonVariant.Primary,
                    ) {
                        Text("主操作")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        AppButton(
                            onClick = {},
                            modifier = Modifier.weight(1f),
                            variant = AppButtonVariant.Secondary,
                        ) {
                            Text("次操作")
                        }
                        AppButton(
                            onClick = {},
                            modifier = Modifier.weight(1f),
                            variant = AppButtonVariant.Tonal,
                        ) {
                            Text("柔化")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        AppButton(
                            onClick = {},
                            modifier = Modifier.weight(1f),
                            variant = AppButtonVariant.Text,
                        ) {
                            Text("文字按钮")
                        }
                        AppButton(
                            onClick = {},
                            modifier = Modifier.weight(1f),
                            enabled = false,
                        ) {
                            Text("不可用")
                        }
                    }

                    AppSectionHeader(title = "输入框")
                    var query by remember { mutableStateOf("") }
                    AppTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = "搜索游戏",
                        placeholder = "搜索游戏、玩法或分区",
                        leadingIcon = Icons.Filled.Search,
                        supportingText = { Text("支持名称、玩法与分类") },
                    )

                    AppSectionHeader(title = "分段筛选")
                    var filter by remember { mutableStateOf("全部") }
                    AppSegmentedControl(
                        options = listOf("全部", "收藏", "最近玩过"),
                        selectedOption = filter,
                        onOptionSelected = { filter = it },
                        optionLabel = { it },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    AppSectionHeader(title = "设置行")
                    var soundEnabled by remember { mutableStateOf(true) }
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        AppSwitchRow(
                            title = "音效",
                            description = "按钮、落子与胜利提示音",
                            checked = soundEnabled,
                            onCheckedChange = { soundEnabled = it },
                        )
                        AppRadioRow(
                            title = "跟随系统",
                            description = "自动使用系统深浅色",
                            selected = true,
                            onClick = {},
                        )
                    }

                    AppSectionHeader(title = "标签与列表行")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        AppChip(
                            label = "已收藏",
                            onClick = {},
                            leadingIcon = Icons.Filled.Star,
                        )
                        AppChip(
                            label = "收藏",
                            onClick = {},
                        )
                    }
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        AppListRow(
                            title = "本机最高分",
                            description = "自动保存在本机",
                            trailing = { Text("1024") },
                        )
                        AppListRow(
                            title = "游玩次数",
                            trailing = { Text("12 局") },
                        )
                    }

                    AppSectionHeader(title = "顶栏溢出")
                    AppTopBar(
                        title = { Text("更多操作") },
                        onBack = {},
                        actionItems = listOf(
                            AppTopBarAction(
                                contentDescription = "保存游戏",
                                onClick = {},
                                icon = { Icon(Icons.Filled.Save, contentDescription = null) },
                            ),
                            AppTopBarAction(
                                contentDescription = "查看玩法说明",
                                onClick = {},
                                icon = { Icon(Icons.Filled.Info, contentDescription = null) },
                            ),
                            AppTopBarAction(
                                contentDescription = "收藏",
                                onClick = {},
                                icon = { Icon(Icons.Filled.Star, contentDescription = null) },
                            ),
                            AppTopBarAction(
                                contentDescription = "设置",
                                onClick = {},
                                icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                            ),
                        ),
                    )
                }
            }
        }
    }
}

@Preview(name = "Design System · Light · 360dp", widthDp = 360, heightDp = 900, showBackground = true)
@Composable
private fun DesignSystemLightPreview() {
    DesignSystemGallery(darkTheme = false)
}

@Preview(
    name = "Design System · Dark · 360dp",
    widthDp = 360,
    heightDp = 900,
    showBackground = true,
    uiMode = UI_MODE_NIGHT_YES,
)
@Composable
private fun DesignSystemDarkPreview() {
    DesignSystemGallery(darkTheme = true)
}

@Preview(
    name = "Design System · Light · Font 1.3x",
    widthDp = 360,
    heightDp = 900,
    fontScale = 1.3f,
    showBackground = true,
)
@Composable
private fun DesignSystemFontScale13Preview() {
    DesignSystemGallery(darkTheme = false)
}

@Preview(
    name = "Design System · Light · Font 2.0x",
    widthDp = 360,
    heightDp = 900,
    fontScale = 2.0f,
    showBackground = true,
)
@Composable
private fun DesignSystemFontScale20Preview() {
    DesignSystemGallery(darkTheme = false)
}

@Preview(name = "Design System · Light · 600dp", widthDp = 600, heightDp = 1000, showBackground = true)
@Composable
private fun DesignSystemTabletPreview() {
    DesignSystemGallery(darkTheme = false)
}
