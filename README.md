# 100Games Plan · 100游戏计划

<p align="center">
  <img src="docs/screenshots/promo.png" alt="100Games Plan 宣传横幅" width="100%" />
</p>

[下载最新版 APK](https://github.com/S1LENCE-D/100games-plan/releases/latest)

100Games Plan 是一款使用 Kotlin + Jetpack Compose + Material 3 构建的原生 Android 小游戏合集。大部分游戏使用 Compose Canvas、手势与协程实现；「吃掉小猫猫」是本地打包的离线网页音游，通过 WebView 集成并由原生层读取网页得分与 CPS。

项目预计收录 **100 个有意思的小游戏**。如果遇到问题、想推荐游戏，或者有新的玩法点子，欢迎多提 [Issues](https://github.com/S1LENCE-D/100games-plan/issues)。

## 当前内容

- 附近联机：通过蓝牙 BLE 发现附近设备，支持石头剪子布、井字棋、四子棋、黑白棋、五子棋、国际象棋、中国象棋、UNO、斗地主、小球对对碰、虚拟轮盘和 3–6 人数字炸弹，并显示实时信号质量。
- 推箱子主线 12 关：第 1 关教学，第 2–12 关参考公开领域 Microban / Sasquatch 关卡，通关后自动生成后续关卡
- 已可玩：2048、俄罗斯方块、贪吃蛇、打砖块、扫雷、记忆翻牌、数独、井字棋、四子棋、黑白棋、西蒙说、推箱子、华容道、打地鼠、数字华容道、反应力挑战、谷歌小恐龙、小球对对碰、五子棋、国际象棋、中国象棋、UNO、斗地主、彩液分瓶、吃掉小猫猫（本地网页版）
- 首页搜索，按棋牌策略、益智解谜、街机反应与休闲分区浏览
- 2048、数独、四子棋、黑白棋、五子棋、国际象棋、中国象棋、彩液分瓶、推箱子、华容道支持手动存档与下次继续
- 收藏、最近游玩、最高分、成就与随机开一局
- 游戏音效与震动反馈；棋类、棋子、卡牌操作使用真实录音，打地鼠使用 CC0 贴图
- 首次进入教程，之后可直接开局
- 得分与最高分展示在屏幕顶部
- 贪吃蛇可自定义滑动/按键、按键左右手位置与大小
- 可在设置中关闭预见性返回手势
- Material 3 主题、自定义调色板、深色/浅色与动态取色
- 完全离线，游戏数据保存在本机

## 技术栈

- Kotlin
- Jetpack Compose
- Material 3
- MVVM + UDF
- Navigation Compose
- DataStore

更多小游戏会持续加入。

## 制作

- 音效与图像来源及许可：[docs/AUDIO_CREDITS.md](docs/AUDIO_CREDITS.md)
- 推箱子关卡来源与许可：[docs/SOKOBAN_LEVEL_CREDITS.md](docs/SOKOBAN_LEVEL_CREDITS.md)
- 作者：@Eartecd
- 图标设计：@Anonymity_v
- 灵感策划：@十八阶
