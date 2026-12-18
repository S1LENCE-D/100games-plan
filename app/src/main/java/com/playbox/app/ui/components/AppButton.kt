package com.playbox.app.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.playbox.app.ui.theme.AppControlSize

enum class AppButtonVariant {
    Primary,
    Secondary,
    Tonal,
    Text,
}

/**
 * 应用统一按钮：按语义选择主按钮、次按钮、 tonal 按钮或文字按钮，
 * 默认保证 48dp 最小触摸高度，并统一 Material 3 的内容内边距与颜色。
 * 游戏内带图标/自定义排版的按钮通过 content 传入，与页面按钮共用同一套外观与触控规范。
 */
@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: AppButtonVariant = AppButtonVariant.Primary,
    minHeight: Dp = AppControlSize.minTouch,
    contentPadding: PaddingValues? = null,
    colors: ButtonColors? = null,
    shape: Shape? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val resolvedPadding = contentPadding ?: if (variant == AppButtonVariant.Text) {
        ButtonDefaults.TextButtonContentPadding
    } else {
        ButtonDefaults.ContentPadding
    }
    val resolvedColors = colors ?: when (variant) {
        AppButtonVariant.Primary -> ButtonDefaults.buttonColors()
        AppButtonVariant.Secondary -> ButtonDefaults.outlinedButtonColors()
        AppButtonVariant.Tonal -> ButtonDefaults.filledTonalButtonColors()
        AppButtonVariant.Text -> ButtonDefaults.textButtonColors()
    }
    val resolvedShape = shape ?: when (variant) {
        AppButtonVariant.Primary -> ButtonDefaults.shape
        AppButtonVariant.Secondary -> ButtonDefaults.outlinedShape
        AppButtonVariant.Tonal -> ButtonDefaults.filledTonalShape
        AppButtonVariant.Text -> ButtonDefaults.textShape
    }
    val resolvedModifier = modifier.heightIn(min = minHeight)
    when (variant) {
        AppButtonVariant.Primary -> Button(
            onClick = onClick,
            modifier = resolvedModifier,
            enabled = enabled,
            colors = resolvedColors,
            contentPadding = resolvedPadding,
            shape = resolvedShape,
            content = content,
        )

        AppButtonVariant.Secondary -> OutlinedButton(
            onClick = onClick,
            modifier = resolvedModifier,
            enabled = enabled,
            colors = resolvedColors,
            contentPadding = resolvedPadding,
            shape = resolvedShape,
            content = content,
        )

        AppButtonVariant.Tonal -> FilledTonalButton(
            onClick = onClick,
            modifier = resolvedModifier,
            enabled = enabled,
            colors = resolvedColors,
            contentPadding = resolvedPadding,
            shape = resolvedShape,
            content = content,
        )

        AppButtonVariant.Text -> TextButton(
            onClick = onClick,
            modifier = resolvedModifier,
            enabled = enabled,
            colors = resolvedColors,
            contentPadding = resolvedPadding,
            shape = resolvedShape,
            content = content,
        )
    }
}
