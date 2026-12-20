package com.lamidaz.ume.core.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.browser.document
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.get
import org.w3c.dom.HTMLInputElement
import org.w3c.files.FileReader
import org.w3c.files.get

@OptIn(ExperimentalWasmJsInterop::class)
@Composable
actual fun rememberImagePicker(
    onImagePicked: (PickedImage?) -> Unit
): () -> Unit {
    val currentCallback by rememberUpdatedState(onImagePicked)

    return {
        try {
            val input = document.createElement("input") as HTMLInputElement
            input.type = "file"
            input.accept = "image/jpeg,image/png,image/webp,image/*"
            input.style.display = "none"

            var handled = false
            fun cleanup() {
                try {
                    input.remove()
                } catch (_: Throwable) {}
            }

            input.onchange = {
                if (!handled) {
                    handled = true
                    val file = input.files?.get(0)
                    if (file == null) {
                        cleanup()
                        currentCallback(null)
                    } else {
                        val fileName = file.name.ifBlank { "photo.jpg" }
                        val mimeType = file.type.ifBlank { "image/jpeg" }
                        val reader = FileReader()
                        reader.onload = {
                            try {
                                val buffer = reader.result as? ArrayBuffer
                                if (buffer != null) {
                                    val int8 = Int8Array(buffer)
                                    val bytes = ByteArray(int8.length) { idx -> int8[idx] }
                                    if (bytes.isNotEmpty()) {
                                        currentCallback(
                                            PickedImage(
                                                bytes = bytes,
                                                fileName = fileName,
                                                mimeType = mimeType,
                                                originalSizeBytes = bytes.size
                                            )
                                        )
                                    } else {
                                        currentCallback(null)
                                    }
                                } else {
                                    currentCallback(null)
                                }
                            } catch (_: Throwable) {
                                currentCallback(null)
                            } finally {
                                cleanup()
                            }
                        }
                        reader.onerror = {
                            cleanup()
                            currentCallback(null)
                        }
                        reader.readAsArrayBuffer(file)
                    }
                }
            }

            input.oncancel = {
                if (!handled) {
                    handled = true
                    cleanup()
                    currentCallback(null)
                }
            }

            document.body?.appendChild(input)
            input.click()
        } catch (_: Throwable) {
            currentCallback(null)
        }
    }
}
