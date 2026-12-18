package com.playbox.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.playbox.app.R

/**
 * 所有字号都来自 Material 3 的语义化 type scale，界面中不直接书写 sp。
 * 英文、数字与符号使用内置的可变字体 Google Sans Flex；中文等缺字由系统字体回退，
 * 保留系统字体缩放能力。动态数字使用 [tabularNumbers] 避免宽度跳动。
 */
internal val AppFontFamily = FontFamily(
    googleSansFont(400),
    googleSansFont(500),
    googleSansFont(600),
    googleSansFont(700),
)

@OptIn(ExperimentalTextApi::class)
private fun googleSansFont(weight: Int) = Font(
    resId = R.font.google_sans_flex,
    weight = FontWeight(weight),
    style = FontStyle.Normal,
    variationSettings = FontVariation.Settings(
        weight = FontWeight(weight),
        style = FontStyle.Normal,
    ),
)

internal val AppTypography = run {
    val base = Typography()
    val family = AppFontFamily
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family),
        displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family),
        headlineLarge = base.headlineLarge.copy(fontFamily = family, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = family, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = family, fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontFamily = family, fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontFamily = family, fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family, fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family),
    )
}
