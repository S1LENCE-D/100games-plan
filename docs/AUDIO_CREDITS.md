# 音效来源与许可

本项目的棋类、棋子和卡牌操作音效使用以下 CC0 录音，经裁剪、淡入淡出与峰值归一化后打包为 44.1 kHz / 16-bit 单声道 WAV。其余提示音仍为项目内生成的合成音。

| 用途 | 源文件 | 作者 / 来源 | 许可 | 处理 |
| --- | --- | --- | --- | --- |
| 国际象棋、中国象棋落子 | `Piece Placement.mp3` | el_boss，[Freesound 546119](https://freesound.org/s/546119/) | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 截取 111 ms，峰值归一化至 -4.2 dBFS |
| 国际象棋、中国象棋吃子 | `Piece Capture.mp3` | el_boss，[Freesound 546120](https://freesound.org/s/546120/) | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 截取 231 ms，峰值归一化至 -3.4 dBFS |
| 五子棋落子 | `GoStoneSounds.ogg` | billhails2，[Freesound 588317](https://freesound.org/s/588317/) | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 取第一枚 Yunzi 棋子落在木盘上的 222 ms，峰值归一化至 -4.4 dBFS |
| 四子棋、黑白棋落子 | `Item Drop_Plastic 002.wav` | mjvilches，[Freesound 361660](https://freesound.org/s/361660/) | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 截取塑料碰撞起音 148 ms，峰值归一化至 -4.4 dBFS |
| UNO、斗地主出牌 | `Audio/card-place-1.ogg` | Kenney，[Casino Audio](https://kenney.nl/assets/casino-audio) | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 截取单次放牌 210 ms，峰值归一化至 -5.7 dBFS |

## 处理说明

- 全部转换为 44.1 kHz、16-bit、单声道。
- 使用 2 ms 淡入和 20 ms 淡出，避免截断爆音。
- 峰值控制在 -3.4 至 -5.7 dBFS，配合 `FeedbackController` 中的音量参数使用。
- 处理后文件 SHA-256：

```text
feedback_chess_move.wav    d92342ff868bade61a6614803628d862a4206aa9a7be488e24795c331ed55122
feedback_chess_capture.wav 86b63586e5cde88eada4806c9e3c9dc00b1265e5c0c7c11c65fcb67eeed393a3
feedback_stone_place.wav   a47b4d9b8c9e04bf99af62261a1193cbaad20df8b9feebe6463c43e1cf810437
feedback_disc_drop.wav     a774268a0c586c2af1c198c015a84dac02d8bcd99e250b7532dc1b4ee5334f1e
feedback_card.wav          fdc5e25ab7654bdaa831eeab3d063a61d122d712c89f54ab58940d4ca18ffcaf
```

- 处理脚本仅用于本次资源制作，不随仓库分发。

## 许可说明

上述音效均为 CC0 1.0，可商用、可修改、无需署名。此处保留作者与来源信息，便于追溯和替换。Kenney 的素材包页面同时标注 CC0；如后续替换素材，应继续保留来源与许可记录。

## 图像素材（打地鼠）

| 用途 | 文件 | 作者 / 来源 | 许可 | 处理 |
| --- | --- | --- | --- | --- |
| 地鼠 | `whack_mole.png` | Openclipart，[Cartoon Mole #168496](https://openclipart.org/detail/168496/cartoon-mole) | [CC0 1.0 / Public Domain](https://creativecommons.org/publicdomain/zero/1.0/) | 裁去透明边缘，缩放至 480 px 高 |
| 洞口 | `whack_hole.png` | Kenney，[Rolling Ball Assets](https://kenney.nl/assets/rolling-ball-assets) | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 从 96×96 放大到 256×256 |

处理后文件 SHA-256：

```text
whack_mole.png  04e7316c35f04f1233bfbc49aaf0041ca46cf16b4a1d7fbadc94c2b263b5c270
whack_hole.png  1b02007fe5008a35c93a831abdb929ee155b8feaa4cb038211015ad553507146
```
