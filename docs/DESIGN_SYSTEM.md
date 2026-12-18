# 设计系统

适用版本：100Games Plan V1.35 设计系统
目标：让新页面默认使用同一套颜色、字体、间距、控件和响应式规则，减少重复配方与页面间漂移。

## 1. 基础原则

- 以 Material 3 为基线：语义颜色、字号、圆角、交互状态都优先使用 `MaterialTheme` 和共享组件。
- 深色主题优先保证低眩光；浅色主题不使用纯白页面，通过 `softenedLightSurfaces()` 降低整体明度。
- 页面结构先复用组件，再写布局；不要把颜色、字号、间距直接写死在单个页面。
- 不删除品牌调色板；不改变游戏规则；游戏棋盘/卡牌内部的识别色允许独立于主题。
- 新代码审查时优先看：是否用了 token、是否用了共享组件、是否破坏 48dp 触控与 WCAG AA 对比度。

## 2. 颜色

### 2.1 主题调色板

`AppColorPalette` 提供 5 套颜色，每套有浅色/深色方案：

| 调色板 | 种子色 | 用途 |
|---|---|---|
| `BRAND` | `#6750A4` | 默认品牌紫 |
| `OCEAN` | `#0061A4` | 蓝色系 |
| `FOREST` | `#386A20` | 绿色系 |
| `SUNSET` | `#9A4600` | 橙棕色系 |
| `BERRY` | `#8E4585` | 莓果紫红 |

- 默认开启动态取色（Android 12+），跟随系统壁纸；关闭或系统不支持时使用上面五套手写方案。
- 用户在设置页点选自定义调色板时，会同时关闭动态取色，让所选色板立即生效。
- 调色板预览色块必须使用实际 `lightScheme()/darkScheme()` 的主/次/第三色，不另造一套示意色。
- 浅色方案由 `ColorScheme.softenedLightSurfaces()` 统一降低页面/卡片明度；不要在页面里再次修改 `background`。

### 2.2 状态色与游戏色

- `AppStatusColors` / `LocalAppStatusColors`：成功、警告、危险容器与文本色；容器/内容组合需 ≥ 4.5:1。状态组件只使用这组语义色，不直接用 `Color.Red` 等。
- `GameColors`：棋盘、棋子、卡牌、彩液等固定识别色。本地与附近联机必须引用同一组 token，避免同一玩法两套配色。
- `GameColors` 不随主题/动态取色变化；暗色棋盘上的文字/棋子要单独保证可读性。

### 2.3 约束

- 除 `ui/theme/Color.kt`、`ui/theme/GameColors.kt`、`ui/theme/StatusColors.kt` 外，页面和游戏不应新增散落的 `Color(0x...)`。
- 新增状态色先加入 `StatusColors.kt` 并补对比度单测；新增游戏识别色先加入 `GameColors.kt`。
- 需要透明度时使用 `copy(alpha = ...)` 基于语义色派生，不新增灰色常量。

## 3. 字体与排版

- 应用内置 Google Sans Flex 可变字体（OFL 1.1）：`app/src/main/res/font/google_sans_flex.ttf`。
- `AppTypography` 是唯一的 Material 字号入口：英文、数字、符号使用 `AppFontFamily`（400/500/600/700），中文等缺字回退系统字体。
- 字号全部来自 `MaterialTheme.typography` 的语义级别：`headlineSmall`（品牌标题）、`titleLarge`（页面/卡片标题）、`titleMedium`、`bodyMedium`、`bodySmall`、`labelLarge` 等；界面中不直接写 `sp`。
- 动态数字（分数、计时、步数、计数）加 `Modifier.tabularNumbers()`，避免变化时宽度跳动。
- 游戏内特殊排版（记分牌、卡牌、棋盘内文字）集中在 `GameTextStyles`；仍应通过 `AppFontFamily` 或明确的游戏字体策略，不散落字体声明。
- 字体许可与来源见 [FONT_LICENSE.md](FONT_LICENSE.md)。

## 4. 间距、触控与圆角

### 4.1 间距 `AppSpacing`

| token | 值 | 典型用途 |
|---|---:|---|
| `xxs` | 2dp | 图标/徽章内部微调 |
| `xs` | 4dp | 紧邻文字、小分隔 |
| `sm` | 8dp | 行内元素、紧凑间隔 |
| `md` | 12dp | 默认控件间距 |
| `lg` | 16dp | 卡片内边距、页面边距（手机） |
| `xl` | 20dp | 中等区块间距 |
| `xxl` | 24dp | 页面/弹窗大间距 |
| `xxxl` | 32dp | 大屏页边距、强调区块 |

页面布局的 padding、间隔优先使用 `AppSpacing`；棋盘/卡牌内部的几何尺寸可以留在游戏内。

### 4.2 触控 `AppControlSize`

| token | 值 | 用途 |
|---|---:|---|
| `minTouch` | 48dp | 可点击元素的最小高度/点击区 |
| `primaryAction` | 56dp | 页面主操作按钮 |
| `listRow` | 64dp | 设置行、列表行 |

- 小卡牌/小图标等可点击元素也要保证至少 48dp 的命中区域；纯展示的小卡牌不受此限制。
- 图标按钮必须提供 `contentDescription`，或由相邻文字承担语义。

### 4.3 圆角 `AppShapes`

`extraSmall 8dp / small 12dp / medium 16dp / large 20dp / extraLarge 28dp`。
卡片统一 `large`，弹窗统一 `extraLarge`，按钮默认使用 Material 3 对应形状；非游戏域的 16dp/20dp 面板优先引用 `MaterialTheme.shapes.medium/large`，不要直接写 `RoundedCornerShape(16.dp/20.dp)`。

游戏与联机棋盘域使用 `GameShapes`（`ui/theme/GameShapes.kt`）：`CardTiny 6 / Card 10 / CardLarge 12 / PanelSmall 14 / Panel 16 / PanelLarge 18 / Board 20 / BoardLarge 22 / Control 24 / Pad 28`。卡牌、面板、棋盘、点击垫按语义引用，不再散落静态 `RoundedCornerShape(...)`；随格子尺寸变化的动态圆角（拼图块、图标）仍按尺寸计算。`DesignTokenGuardTest` 会拦截 theme 之外的静态圆角数值。

## 5. 层级与动效

### 5.1 层级 `AppElevation`

| token | 值 | 用途 |
|---|---:|---|
| `flat` | 0dp | 普通卡片 |
| `subtle` | 1dp | 游戏内容面板/底栏 |
| `raised` | 2dp | 普通抬升元素 |
| `statusBar` | 3dp | 游戏内状态/记分栏 |
| `modal` | 6dp | 弹窗、结算/暂停面板 |
| `active` | 8dp | 需要强调的激活态游戏控件 |

- 页面内容卡片以 `AppCard` 的“无阴影 + 1dp 描边”为准，不要每个页面自己造卡片阴影。
- 弹窗/结算层级使用 `modal`；不要随手写 4/6/8 的硬编码 elevation。

### 5.2 动效 `AppMotion` / `GameMotion`

- `AppMotion`：`INSTANT 90 / FAST 120 / QUICK 140 / ENTER 160 / NORMAL 180 / SCREEN_FADE 200 / NAV 220 / SLOW 240 / EMPHASIZED 420`（毫秒）；标准缓动 `standardEasing`，退出 `exitEasing`。
- `GameMotion`：`HIT 150 / SPAWN 620`，用于玩法手感相关的节奏。
- 页面/组件状态变化使用 `AppMotion`；游戏规则自带的落子、消除、出现节奏可在游戏内定义，但不再新增无名的魔法数字时长。

## 6. 响应式布局

### 6.1 断点 `AppBreakpoints`

| 断点 | 宽度 | 说明 |
|---|---:|---|
| `Compact` | <600dp | 手机竖屏，单列/两列卡片 |
| `Medium` | 600–899dp | 小屏平板/横屏，三列卡片、更宽容器 |
| `Expanded` | ≥1200dp | 大屏/平板横屏，五列卡片、内容居中限宽 |

- 已引入 Material 3 `material3-window-size-class`（BOM 管理，1.3.1）。`MainActivity` 在 Compose 根节点计算并通过 `LocalAppWindowSize` 提供；Preview 没有 Activity 时回退到 `LocalConfiguration`，不崩溃。
- `isCompactAppWidth()` 是页面判断 compact 宽度的唯一入口；`AppScreenContainer`、首页页边距、`GameStatusCell` 字号档位都使用它。
- 首页网格列数仍使用 `appGridColumns(widthDp, compact)` 的 900/1200 细分；Material 的 `WindowSizeClass` 只提供 600/840 两档，因此用 `AppBreakpoints` 表达 900/1200 的细粒度。新页面不要自行写 600/900/1200 数字。

### 6.2 页面容器与宽度 `AppScreenContainer` / `AppContentWidth`

| 页面 | 最大宽度 |
|---|---:|
| 设置 | `760dp` |
| 游戏详情 | `840dp` |
| 附近联机/大厅 | `1200dp` |

- 内容页面统一放进 `AppScreenContainer`，居中并限制最大宽度；手机页边距 16dp，≥600dp 提升到 24dp。
- 首页、游戏内布局使用各自的响应式网格/列；首页卡片列数按 360/600/900/1200 断点切换。
- 弹窗最大宽度 420dp、最大高度 92% 屏高；内容可滚动，大字体不溢出。

### 6.3 顶栏

- 普通页面使用 `AppTopBar`：`titleLarge`、可选返回、右侧 actions。
- 首页使用 `AppTopBarBrand`：保留 `headlineSmall` 品牌大标题，单行省略，右侧放设置等操作。
- 顶栏动作 ≤3 个时全部内联；超过 3 个时保留前 2 个，其余自动收进 `MoreVert` 溢出菜单。需要溢出的页面使用 `AppTopBar(actionItems = listOf(AppTopBarAction(...)))`；`actions` lambda 仍保留给简单页面。`GameScaffold` 的保存/帮助/暂停已改用 actionItems。

## 7. 共享组件

| 组件 | 文件 | 使用场景 |
|---|---|---|
| `AppCard` | `ui/components/AppCard.kt` | 页面内容卡片；`SoftCard`/`GameCard` 由此派生 |
| `AppSectionHeader` | `ui/components/AppSectionHeader.kt` | 首页/设置/详情分区标题与数量 |
| `AppButton` | `ui/components/AppButton.kt` | Primary/Secondary/Tonal/Text 四类语义按钮，统一 48dp 与形状 |
| `AppTextField` | `ui/components/AppTextField.kt` | 搜索、房间名等输入；默认大圆角 |
| `AppSegmentedControl` | `ui/components/AppSegmentedControl.kt` | 单行单选分段控件；首页“全部/收藏/最近玩过” |
| `AppChip` | `ui/components/AppChip.kt` | 收藏等轻量标签/筛选按钮；单行省略、统一图标尺寸 |
| `AppListRow` | `ui/components/AppListRow.kt` | 设置/信息列表行布局；标题、说明、前置/尾部内容 |
| `AppDialog` | `ui/components/AppDialog.kt` | 自定义内容说明/支持弹窗；92% 高度 + 滚动 |
| `AppConfirmDialog` | `ui/components/AppConfirmDialog.kt` | 确认/破坏性操作确认框 |
| `AppSwitchRow` / `AppRadioRow` | `ui/components/AppSettingRows.kt` | 设置页整行开关/单选，64dp 命中，内部复用 `AppListRow` |
| `AppStatusPill` | `ui/components/AppStatusPill.kt` | 紧凑连接质量/实时状态 |
| `AppStatusBanner` | `ui/components/AppStatusBanner.kt` | 错误/提示横幅 |
| `AppIconBadge` | `ui/components/AppIconBadge.kt` | 圆形图标徽章（作者、关于、玩家条目） |
| `AppTopBar` / `AppTopBarBrand` / `AppTopBarAction` | `ui/components/AppTopBar.kt` | 页面顶栏；首页使用品牌变体；超过 3 个动作自动溢出 |
| `AppScreenContainer` | `ui/theme/Layout.kt` | 居中限宽 + 统一页边距 + 可选滚动 |
| `EmptyState` | `ui/components/EmptyState.kt` | 搜索/收藏/最近/全部空态，支持图标 |
| `GameScaffold` | `ui/components/game/GameScaffold.kt` | 游戏内状态栏、记分、帮助/暂停/结算壳 |

### 组件规则

- 页面按钮统一用 `AppButton`；游戏内带图标/自定义内容也通过 `content` 传入，不再直接构造 Material `Button`。
- 设置/列表的整行开关、单选优先用 `AppSwitchRow`/`AppRadioRow`；不要把可点击区域缩小到控件本身。
- 状态提示优先 `AppStatusPill`（紧凑、胶囊）或 `AppStatusBanner`（整行说明）；错误文本不要直接写红色。
- 弹窗优先 `AppDialog`/`AppConfirmDialog`；不要重新手写一套圆角/高度/滚动逻辑。
- 游戏辅助面板（准备/帮助/暂停/结算）属于游戏壳，统一通过 `GameScaffold`/`GameOverlays`，页面不要自行堆叠。

## 8. 无障碍与验收

- 正文/背景、主按钮、状态容器文字达到 WCAG AA 4.5:1；状态色由 `AppStatusColorsTest` 覆盖，五套调色板明暗由 `AppPaletteContrastTest` 覆盖。
- 所有主要点击目标 ≥48dp；图标按钮提供可理解的 `contentDescription` 或相邻文本。
- 支持系统字体放大：关键页面/弹窗在 1.3x、2.0x 下可滚动且按钮不溢出。
- 触控/手势操作保留可发现的文字与按钮路径；不依赖颜色作为唯一状态线索。
- 真机检查按 [VISUAL_QA_CHECKLIST.md](VISUAL_QA_CHECKLIST.md) 执行；未实际验证的项目保持未勾选。

## 9. Compose Preview 与测试

- 画廊：`app/src/main/java/com/playbox/app/ui/theme/DesignSystemPreview.kt`，包含浅色/深色、1.3x/2.0x 字体、360dp 手机与 600dp 平板预览。
- 在 Android Studio 打开该文件即可查看组件组合；预览使用关闭动态取色的 `BRAND` 调色板，便于稳定对比。
- 预览仅用于开发检查，不替代真机验证；当前 `debugImplementation` 已加入 `ui-tooling`。
- 相关单测：
  - `app/src/test/java/com/playbox/app/ui/theme/AppStatusColorsTest.kt`
  - `app/src/test/java/com/playbox/app/ui/theme/AppPaletteContrastTest.kt`
  - `app/src/test/java/com/playbox/app/ui/theme/AppTypographyTest.kt`
  - `app/src/test/java/com/playbox/app/ui/theme/AppLayoutTest.kt`：首页列数与 compact/展开页边距。
  - `app/src/test/java/com/playbox/app/ui/components/AppTopBarActionsTest.kt`：顶栏动作内联/溢出分配。
  - `app/src/test/java/com/playbox/app/ui/theme/DesignTokenGuardTest.kt`：防止 `Color(0x...)`、`.sp`、数字 `tween()`、数字 `tonalElevation`、静态 `RoundedCornerShape(...)` 脱离 token 白名单。
- 常用命令：`./gradlew :app:compileDebugKotlin`、`./gradlew :app:testDebugUnitTest`、`./gradlew :app:lintDebug`。

## 10. 已知边界

- `WindowSizeClass` 已接入；Material 只提供 600/840 两档，900/1200 细粒度仍由 `AppBreakpoints` 管理，文档与测试覆盖两者边界。
- 游戏棋盘/卡牌/彩液等几何尺寸保留在玩法内；静态圆角已统一为 `GameShapes`，随格子尺寸变化的动态圆角仍按尺寸计算。
- 顶栏自动溢出已实现；当前实际页面均 ≤3 个动作，溢出菜单由组件测试与 4 动作预览覆盖，尚未在真机触发。
- Compose Preview 与对比度单测不能替代 TalkBack、横屏/导航栏遮挡、动态取色和大字体真机抽查。
- 新页面如果必须突破以上规则，在 PR/提交说明中写明原因与替代验证。
