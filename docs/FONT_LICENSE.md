# 字体来源与许可

应用内置 [Google Sans Flex](https://fonts.google.com/specimen/Google+Sans+Flex) 可变字体，用于英文、数字与符号；中文等字体未覆盖的字符由系统字体回退。

| 用途 | 文件 | 来源 | 许可 |
|---|---|---|---|
| 应用主字体 | `app/src/main/res/font/google_sans_flex.ttf` | [googlefonts/googlesans-flex](https://github.com/googlefonts/googlesans-flex) / [Google Fonts](https://fonts.google.com/specimen/Google+Sans+Flex) | [SIL Open Font License 1.1](https://openfontlicense.org/) |

- 字体文件 SHA-256：`a9ac770798857d5e8ac593ced42b22e40a7c08cec98319f92b0eccc2783a77ba`
- 许可全文随应用打包：`app/src/main/assets/licenses/google_sans_flex_OFL.txt`
- 未对字体文件做子集化或改名；使用可变字体的 `wght` 轴生成 400 / 500 / 600 / 700 字重。
- 字体本身不包含中日韩字形；应用内的中文仍使用 Android 系统字体回退。若后续需要统一中文字形，应另行引入并记录可再分发的中文字体。
