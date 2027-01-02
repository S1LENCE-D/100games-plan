package com.playbox.app.ui.screens.settings

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.playbox.app.ui.components.AppButton
import com.playbox.app.ui.components.AppButtonVariant
import com.playbox.app.ui.theme.AppSpacing
import com.playbox.app.ui.components.AppTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Full-screen in-app cropper for the global background. The frame is a fixed
 * 9:16 portrait window; the image covers it and can be panned / pinched.
 */
@Composable
fun BackgroundCropDialog(
    uri: Uri,
    onDismiss: () -> Unit,
    onConfirm: (Bitmap) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val context = LocalContext.current
        val density = LocalDensity.current
        var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
        var loading by remember(uri) { mutableStateOf(true) }
        var failed by remember(uri) { mutableStateOf(false) }
        var zoom by remember(uri) { mutableFloatStateOf(1f) }
        var offset by remember(uri) { mutableStateOf(Offset.Zero) }
        var cropFailed by remember(uri) { mutableStateOf(false) }

        LaunchedEffect(uri) {
            loading = true
            failed = false
            bitmap = withContext(Dispatchers.IO) {
                BackgroundImageStore.decodeUri(context, uri)
            }
            loading = false
            failed = bitmap == null
        }
        DisposableEffect(bitmap) {
            val current = bitmap
            onDispose {
                current?.takeIf { !it.isRecycled }?.recycle()
            }
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                AppTopBar(
                    title = { Text("裁剪背景") },
                    onBack = onDismiss,
                    backContentDescription = "取消裁剪",
                    useBackdropBlur = false,
                )
                when {
                    loading -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    failed || bitmap == null -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "无法读取这张图片",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(modifier = Modifier.height(AppSpacing.sm))
                                Text(
                                    text = "请换一张图片重试。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(AppSpacing.lg))
                                AppButton(
                                    onClick = onDismiss,
                                    variant = AppButtonVariant.Tonal,
                                ) {
                                    Text("关闭")
                                }
                            }
                        }
                    }

                    else -> {
                        val image = bitmap ?: return@Column
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = AppSpacing.lg),
                        ) {
                            // Reserve room for the hint and the three action buttons below.
                            val controlsReserve = 108.dp
                            val frameWidth = minOf(
                                maxWidth,
                                (maxHeight - controlsReserve).coerceAtLeast(120.dp) * 9f / 16f,
                            )
                            val frameHeight = frameWidth * 16f / 9f
                            val frameWidthPx = with(density) { frameWidth.toPx() }
                            val frameHeightPx = with(density) { frameHeight.toPx() }
                            val imageBitmap = remember(image) { image.asImageBitmap() }

                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(frameWidth, frameHeight)
                                            .clipToBounds()
                                            .border(
                                                width = 2.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = MaterialTheme.shapes.extraSmall,
                                            )
                                            .pointerInput(image, frameWidthPx, frameHeightPx) {
                                                detectTransformGestures { _, pan, zoomChange, _ ->
                                                    val newZoom = (zoom * zoomChange).coerceIn(1f, 4f)
                                                    val clamped = BackgroundCropMath.clampOffset(
                                                        offsetX = offset.x + pan.x,
                                                        offsetY = offset.y + pan.y,
                                                        frameWidth = frameWidthPx,
                                                        frameHeight = frameHeightPx,
                                                        imageWidth = image.width,
                                                        imageHeight = image.height,
                                                        zoom = newZoom,
                                                    )
                                                    zoom = newZoom
                                                    offset = Offset(clamped.first, clamped.second)
                                                }
                                            },
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val bounds = BackgroundCropMath.drawBounds(
                                                frameWidth = size.width,
                                                frameHeight = size.height,
                                                imageWidth = image.width,
                                                imageHeight = image.height,
                                                zoom = zoom,
                                                offsetX = offset.x,
                                                offsetY = offset.y,
                                            )
                                            drawImage(
                                                image = imageBitmap,
                                                dstOffset = IntOffset(
                                                    bounds[0].roundToInt(),
                                                    bounds[1].roundToInt(),
                                                ),
                                                dstSize = IntSize(
                                                    bounds[2].roundToInt().coerceAtLeast(1),
                                                    bounds[3].roundToInt().coerceAtLeast(1),
                                                ),
                                                filterQuality = FilterQuality.Medium,
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(AppSpacing.sm))
                                Text(
                                    text = "双指缩放，拖动调整位置；背景会裁成 9:16 竖图。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (cropFailed) {
                                    Text(
                                        text = "裁剪失败，请重试。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = AppSpacing.md),
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                                ) {
                                    AppButton(
                                        onClick = {
                                            zoom = 1f
                                            offset = Offset.Zero
                                            cropFailed = false
                                        },
                                        variant = AppButtonVariant.Text,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("重置")
                                    }
                                    AppButton(
                                        onClick = onDismiss,
                                        variant = AppButtonVariant.Tonal,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("取消")
                                    }
                                    AppButton(
                                        onClick = {
                                            val cropped = BackgroundImageStore.cropAndScale(
                                                bitmap = image,
                                                frameWidth = frameWidthPx,
                                                frameHeight = frameHeightPx,
                                                zoom = zoom,
                                                offsetX = offset.x,
                                                offsetY = offset.y,
                                            )
                                            if (cropped == null) {
                                                cropFailed = true
                                            } else {
                                                cropFailed = false
                                                onConfirm(cropped)
                                            }
                                        },
                                        variant = AppButtonVariant.Primary,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("完成")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
