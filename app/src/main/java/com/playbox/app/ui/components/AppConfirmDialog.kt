package com.playbox.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 应用统一确认弹窗：标题 + 说明 + 取消/确认动作。
 * 破坏性操作使用错误色确认按钮。
 */
@Composable
fun AppConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "取消",
    icon: ImageVector? = null,
    destructive: Boolean = false,
) {
    val iconVector = icon
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = if (iconVector != null) {
            {
                Icon(
                    imageVector = iconVector,
                    contentDescription = null,
                )
            }
        } else {
            null
        },
        title = { Text(text = title) },
        text = { Text(text = text) },
        confirmButton = {
            AppButton(
                onClick = onConfirm,
                variant = AppButtonVariant.Text,
                colors = if (destructive) {
                    ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    )
                } else {
                    null
                },
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            AppButton(
                onClick = onDismiss,
                variant = AppButtonVariant.Text,
            ) {
                Text(text = dismissLabel)
            }
        },
    )
}
