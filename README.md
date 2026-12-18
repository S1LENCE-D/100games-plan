# 100Games Plan · 100游戏计划

<p align="center">
  <img src="docs/screenshots/promo.png" alt="100Games Plan 宣传横幅" width="100%" />
</p>

[下载最新版 APK](https://github.com/S1LENCE-D/100games-plan/releases/latest)

当前版本：**V1.35**

100Games Plan 是一款使用 Kotlin + Jetpack Compose + Material 3 构建的原生 Android 小游戏合集。大部分游戏使用 Compose Canvas、手势与协程实现；「吃掉小猫猫」是本地打包的离线网页音游，通过 WebView 集成并由原生层读取网页得分与 CPS。

项目预计收录 **100 个有意思的小游戏**。如果遇到问题、想推荐游戏，或者有新的玩法点子，欢迎多提 [Issues](https://github.com/S1LENCE-D/100games-plan/issues)。

## V1.35 新增内容

- 内置 Google Sans 字体，中文字符回退系统字体
- 设计系统升级：统一字体、颜色、间距、圆角、动效、阴影与状态色
- 自适应窗口布局：支持手机、平板与折叠屏，列表列数与内容宽度随窗口调整
- 主要操作保持至少 48dp 触控高度，新增统一顶栏与溢出菜单、按钮、输入框、对话框、分段筛选、芯片、设置行与状态标签
- 支持弹窗每周最多显示一次，可永久关闭；提示文案与按钮更清晰
- 调色板设置支持实际主题预览，选择调色板后自动关闭动态取色

## 当前内容

- 附近联机：通过蓝牙 BLE 发现附近设备，支持石头剪子布、井字棋、四子棋、黑白棋、五子棋、国际象棋、中国象棋、UNO、斗地主、小球对对碰、虚拟轮盘和 3–6 人数字炸弹，并显示实时信号质量。
- 已可玩：2048、俄罗斯方块、贪吃蛇、打砖块、扫雷、记忆翻牌、数独、井字棋、四子棋、黑白棋、西蒙说、华容道、打地鼠、数字华容道、反应力挑战、谷歌小恐龙、小球对对碰、五子棋、国际象棋、中国象棋、UNO、斗地主、彩液分瓶、吃掉小猫猫（本地网页版）
- 首页搜索，按棋牌策略、益智解谜、街机反应与休闲分区浏览
- 2048、数独、四子棋、黑白棋、五子棋、国际象棋、中国象棋、彩液分瓶、华容道支持手动存档与下次继续
- 收藏、最近游玩、最高分、成就与随机开一局
- 游戏音效与震动反馈；棋类、棋子、卡牌操作使用真实录音，打地鼠使用 CC0 贴图
- 首次进入教程，之后可直接开局
- 得分与最高分展示在屏幕顶部
- 贪吃蛇可自定义滑动/按键、按键左右手位置与大小
- 可在设置中关闭预见性返回手势
- 游玩超过 5 分钟后退出会提示支持，每周最多一次，可永久关闭
- Material 3 主题、内置 Google Sans 字体、自定义调色板、深色/浅色与动态取色；支持平板与折叠屏自适应布局
- 完全离线，游戏数据保存在本机

## 技术栈

- Kotlin
- Jetpack Compose
- Material 3
- MVVM + UDF
- Navigation Compose
- DataStore
- 设计系统：Design Tokens、共享组件与响应式布局

更多小游戏会持续加入。

## 制作

- 音效与图像来源及许可：[docs/AUDIO_CREDITS.md](docs/AUDIO_CREDITS.md)
- 字体来源与许可：[docs/FONT_LICENSE.md](docs/FONT_LICENSE.md)
- 设计系统与组件规范：[docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md)
- 作者：@Eartecd
- 图标设计：@Anonymity_v
- 灵感策划：@十八阶
