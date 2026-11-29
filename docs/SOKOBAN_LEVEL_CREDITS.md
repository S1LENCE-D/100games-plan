# 推箱子关卡来源与许可

推箱子主线 12 关中，第 1 关为本项目教学关（单箱直线），第 2–12 关的布局选自 David W. Skinner 的公开领域（public domain）关卡集：

- **Microban**（155 关，入门至中等）：使用第 60、64、77、85、100、104、115、116 关。
- **Sasquatch**（50 关，较难）：使用第 1、2、9 关。

关卡集来源：

- KOReader Sokoban 插件中的文本关卡文件：<https://github.com/kbarni/sokoban.koplugin/tree/master/levels>
- 作者关卡页面：<http://www.sneezingtiger.com/sokoban/levelpics/microbanImages.html>、<http://www.sneezingtiger.com/sokoban/levelpics/sasquatchImages.html>
- 该插件 README 明确标注 Microban 与 Sasquatch 为 **public domain**，作者为 David W. Skinner。

## 本项目所做处理

1. 仅导入 XSB 格式的关卡布局，不复制上游程序的代码。
2. 将不等长行右侧补空格，并在最外圈增加一圈墙，避免棋盘边界外可走。
3. 为适配本项目，关卡名称改为中文主题名；目标点、箱子、玩家和墙体坐标保持不变。
4. 第 12 关之后不再使用固定关卡，改由本项目 `SokobanGenerator` 从已解状态反向拉箱生成，保证可解。

## 许可

上述关卡集按公开领域使用；本项目保留来源与作者信息，便于追溯。若后续替换关卡，应继续在本文件中记录来源、作者和许可。
