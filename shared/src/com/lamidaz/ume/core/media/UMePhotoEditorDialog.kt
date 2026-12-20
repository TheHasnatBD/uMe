package com.lamidaz.ume.core.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lamidaz.ume.core.storage.UserSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

enum class CropPreset(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    SQUARE("1:1", 1f),
    LANDSCAPE_4_3("4:3", 4f / 3f),
    WIDE_16_9("16:9", 16f / 9f),
    PORTRAIT_3_4("3:4", 3f / 4f)
}

private data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

private fun computeCropRect(
    imageRatio: Float,
    targetRatio: Float?,
    panX: Float,
    panY: Float
): NormalizedRect {
    if (targetRatio == null || imageRatio <= 0f || targetRatio <= 0f) {
        return NormalizedRect(0f, 0f, 1f, 1f)
    }

    val cropW: Float
    val cropH: Float
    if (targetRatio > imageRatio) {
        cropW = 1f
        cropH = (imageRatio / targetRatio).coerceIn(0.15f, 1f)
    } else {
        cropH = 1f
        cropW = (targetRatio / imageRatio).coerceIn(0.15f, 1f)
    }

    val maxShiftX = max(0f, 1f - cropW)
    val maxShiftY = max(0f, 1f - cropH)

    val left = (maxShiftX * ((panX.coerceIn(-1f, 1f) + 1f) / 2f)).coerceIn(0f, maxShiftX)
    val top = (maxShiftY * ((panY.coerceIn(-1f, 1f) + 1f) / 2f)).coerceIn(0f, maxShiftY)

    return NormalizedRect(
        left = left,
        top = top,
        right = (left + cropW).coerceIn(0f, 1f),
        bottom = (top + cropH).coerceIn(0f, 1f)
    )
}

@Composable
fun UMePhotoEditorDialog(
    rawBytes: ByteArray,
    target: MediaUploadTarget,
    confirmText: String = "Use Photo",
    onConfirm: (CompressedImage, ImageBitmap?) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var rotationDegrees by remember { mutableIntStateOf(0) }
    var selectedPreset by remember { mutableStateOf(CropPreset.ORIGINAL) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    var rotatedPreviewBytes by remember(rawBytes) { mutableStateOf<CompressedImage?>(null) }
    var previewBitmap by remember(rawBytes) { mutableStateOf<ImageBitmap?>(null) }
    var isRenderingPreview by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }

    val qualityPref = UserSettingsStore.current.uploadQuality
    val maxDim = (target.maxDimension * qualityPref.scaleFactor).roundToInt().coerceIn(480, 1600)
    val initQuality = (target.initialQuality + qualityPref.qualityDelta).coerceIn(48, 90)
    val maxBytes = (target.maxBytes * qualityPref.scaleFactor).roundToInt().coerceIn(100 * 1024, 700 * 1024)

    LaunchedEffect(rawBytes, rotationDegrees) {
        isRenderingPreview = true
        val preview = withContext(Dispatchers.Default) {
            transformAndCompressImage(
                bytes = rawBytes,
                rotationDegrees = rotationDegrees,
                cropLeft = 0f,
                cropTop = 0f,
                cropRight = 1f,
                cropBottom = 1f,
                maxDimension = maxDim,
                initialQuality = initQuality,
                maxBytes = maxBytes
            )
        }
        val bmp = withContext(Dispatchers.Default) {
            decodeImageBitmap(preview.bytes)
        }
        rotatedPreviewBytes = preview
        previewBitmap = bmp
        panX = 0f
        panY = 0f
        isRenderingPreview = false
    }

    val naturalRatio = remember(previewBitmap, rotatedPreviewBytes) {
        val w = previewBitmap?.width ?: rotatedPreviewBytes?.width ?: 4
        val h = previewBitmap?.height ?: rotatedPreviewBytes?.height ?: 3
        if (h > 0) (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.4f) else 1f
    }

    val cropRect = remember(naturalRatio, selectedPreset, panX, panY) {
        computeCropRect(naturalRatio, selectedPreset.ratio, panX, panY)
    }

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 540.dp)
                .fillMaxHeight(0.92f)
                .padding(vertical = 8.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Pinned Modern Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 14.dp, top = 16.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Edit Photo",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val sizeInfo = rotatedPreviewBytes
                        if (sizeInfo != null && !isRenderingPreview) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                val savings = if (sizeInfo.savingsPercent > 0) {
                                    " • ${sizeInfo.savingsPercent}% smaller"
                                } else ""
                                Text(
                                    text = "${formatFileSize(sizeInfo.originalSizeBytes)} → ${formatFileSize(sizeInfo.compressedSizeBytes)}$savings",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isExporting,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Scrollable body so bottom Cancel / Use Photo buttons are ALWAYS visible on any screen height
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 12.dp)
                ) {
                // Studio Dark Preview Canvas dynamically matching the image's natural aspect ratio
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0E0B16))
                        .padding(12.dp)
                        .heightIn(min = 140.dp, max = 300.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (isRenderingPreview || bmp == null) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp)
                        )
                    } else {
                        BoxWithConstraints(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val maxW = maxWidth
                            val maxH = maxHeight.coerceAtMost(352.dp)
                            val desiredH = maxW / naturalRatio
                            val imgSizeModifier = if (desiredH <= maxH) {
                                Modifier.width(maxW).aspectRatio(naturalRatio)
                            } else {
                                Modifier.height(maxH).aspectRatio(naturalRatio)
                            }

                            Box(
                                modifier = imgSizeModifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .pointerInput(selectedPreset, naturalRatio) {
                                        if (selectedPreset.ratio != null) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val w = size.width.toFloat().coerceAtLeast(1f)
                                                val h = size.height.toFloat().coerceAtLeast(1f)
                                                panX = (panX + (dragAmount.x / w) * 2.2f).coerceIn(-1f, 1f)
                                                panY = (panY + (dragAmount.y / h) * 2.2f).coerceIn(-1f, 1f)
                                            }
                                        }
                                    }
                            ) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Edit preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (selectedPreset.ratio != null) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val maskColor = Color.Black.copy(alpha = 0.58f)
                                        val l = cropRect.left * size.width
                                        val t = cropRect.top * size.height
                                        val r = cropRect.right * size.width
                                        val b = cropRect.bottom * size.height

                                        if (t > 0f) drawRect(maskColor, Offset.Zero, Size(size.width, t))
                                        if (b < size.height) drawRect(maskColor, Offset(0f, b), Size(size.width, size.height - b))
                                        if (l > 0f) drawRect(maskColor, Offset(0f, t), Size(l, b - t))
                                        if (r < size.width) drawRect(maskColor, Offset(r, t), Size(size.width - r, b - t))

                                        // Border
                                        drawRect(
                                            color = Color.White.copy(alpha = 0.9f),
                                            topLeft = Offset(l, t),
                                            size = Size(r - l, b - t),
                                            style = Stroke(width = 2.5f)
                                        )

                                        // Rule-of-thirds gridlines
                                        val gridColor = Color.White.copy(alpha = 0.35f)
                                        val thirdW = (r - l) / 3f
                                        val thirdH = (b - t) / 3f
                                        drawLine(gridColor, Offset(l + thirdW, t), Offset(l + thirdW, b), 1f)
                                        drawLine(gridColor, Offset(l + thirdW * 2, t), Offset(l + thirdW * 2, b), 1f)
                                        drawLine(gridColor, Offset(l, t + thirdH), Offset(r, t + thirdH), 1f)
                                        drawLine(gridColor, Offset(l, t + thirdH * 2), Offset(r, t + thirdH * 2), 1f)

                                        // Crisp corner handles
                                        val cornerLen = minOf(22f, (r - l) * 0.22f, (b - t) * 0.22f)
                                        val strokeW = 5.5f
                                        val c = Color.White
                                        drawLine(c, Offset(l, t), Offset(l + cornerLen, t), strokeW, cap = StrokeCap.Round)
                                        drawLine(c, Offset(l, t), Offset(l, t + cornerLen), strokeW, cap = StrokeCap.Round)
                                        drawLine(c, Offset(r, t), Offset(r - cornerLen, t), strokeW, cap = StrokeCap.Round)
                                        drawLine(c, Offset(r, t), Offset(r, t + cornerLen), strokeW, cap = StrokeCap.Round)
                                        drawLine(c, Offset(l, b), Offset(l + cornerLen, b), strokeW, cap = StrokeCap.Round)
                                        drawLine(c, Offset(l, b), Offset(l, b - cornerLen), strokeW, cap = StrokeCap.Round)
                                        drawLine(c, Offset(r, b), Offset(r - cornerLen, b), strokeW, cap = StrokeCap.Round)
                                        drawLine(c, Offset(r, b), Offset(r, b - cornerLen), strokeW, cap = StrokeCap.Round)
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedPreset.ratio != null) {
                    Text(
                        text = "Drag photo to reposition the crop frame",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Spacious Rotate Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EditorToolButton(
                        label = "Rotate Left",
                        enabled = !isRenderingPreview && !isExporting,
                        onClick = { rotationDegrees = (rotationDegrees - 90 + 360) % 360 },
                        modifier = Modifier.weight(1f),
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.RotateLeft,
                                contentDescription = "Rotate left",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    )
                    EditorToolButton(
                        label = "Rotate Right",
                        enabled = !isRenderingPreview && !isExporting,
                        onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                        modifier = Modifier.weight(1f),
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                                contentDescription = "Rotate right",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Modern Crop Ratio Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Crop,
                            contentDescription = "Crop ratio",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    CropPreset.entries.forEach { preset ->
                        val selected = selectedPreset == preset
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isExporting) {
                                    selectedPreset = preset
                                    panX = 0f
                                    panY = 0f
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                } // End scrollable body

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Pinned Generous, Modern Action Buttons (50dp height — always visible!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isExporting,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                isExporting = true
                                val finalImage = withContext(Dispatchers.Default) {
                                    transformAndCompressImage(
                                        bytes = rawBytes,
                                        rotationDegrees = rotationDegrees,
                                        cropLeft = cropRect.left,
                                        cropTop = cropRect.top,
                                        cropRight = cropRect.right,
                                        cropBottom = cropRect.bottom,
                                        maxDimension = maxDim,
                                        initialQuality = initQuality,
                                        maxBytes = maxBytes
                                    )
                                }
                                val finalBitmap = withContext(Dispatchers.Default) {
                                    decodeImageBitmap(finalImage.bytes)
                                }
                                isExporting = false
                                onConfirm(finalImage, finalBitmap)
                            }
                        },
                        enabled = !isRenderingPreview && !isExporting,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(50.dp)
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Optimizing...",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = confirmText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorToolButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.78f else 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            icon()
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
