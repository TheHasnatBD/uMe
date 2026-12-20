package com.lamidaz.ume.core.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.JDialog
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter

@Composable
actual fun rememberImagePicker(
    onImagePicked: (PickedImage?) -> Unit
): () -> Unit {
    val scope = rememberCoroutineScope()
    val currentCallback by rememberUpdatedState(onImagePicked)

    return {
        Thread {
            val selectedFile: File? = pickFileNative() ?: pickFileSwing()
            if (selectedFile != null && selectedFile.exists() && selectedFile.isFile) {
                scope.launch {
                    val picked = withContext(Dispatchers.IO) {
                        try {
                            val bytes = selectedFile.readBytes()
                            if (bytes.isEmpty()) return@withContext null
                            val mime = when (selectedFile.extension.lowercase()) {
                                "png" -> "image/png"
                                "webp" -> "image/webp"
                                else -> "image/jpeg"
                            }
                            PickedImage(
                                bytes = bytes,
                                fileName = selectedFile.name,
                                mimeType = mime,
                                originalSizeBytes = bytes.size
                            )
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    currentCallback(picked)
                }
            } else {
                scope.launch { currentCallback(null) }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }
}

private fun pickFileNative(): File? {
    return try {
        var result: File? = null
        SwingUtilities.invokeAndWait {
            val activeFrame = Frame.getFrames().firstOrNull { it.isShowing }
            val dialog = FileDialog(activeFrame, "Select Photo", FileDialog.LOAD).apply {
                setFilenameFilter { _, name ->
                    val lower = name.lowercase()
                    lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                        lower.endsWith(".png") || lower.endsWith(".webp")
                }
                isVisible = true
            }
            val fileName = dialog.file
            val dir = dialog.directory
            dialog.dispose()
            if (fileName != null && dir != null) {
                result = File(dir, fileName)
            }
        }
        result
    } catch (_: Throwable) {
        null
    }
}

private fun pickFileSwing(): File? {
    return try {
        var result: File? = null
        SwingUtilities.invokeAndWait {
            val parent = JDialog().apply {
                isAlwaysOnTop = true
                setLocationRelativeTo(null)
            }
            val chooser = JFileChooser().apply {
                dialogTitle = "Select Photo"
                fileFilter = FileNameExtensionFilter("Images (JPG, PNG, WebP)", "jpg", "jpeg", "png", "webp")
                isAcceptAllFileFilterUsed = false
            }
            val status = chooser.showOpenDialog(parent)
            if (status == JFileChooser.APPROVE_OPTION) {
                result = chooser.selectedFile
            }
            parent.dispose()
        }
        result
    } catch (_: Throwable) {
        null
    }
}
