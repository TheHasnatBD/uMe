package com.lamidaz.ume

import androidx.compose.ui.window.ComposeViewport
import com.lamidaz.ume.core.components.UMeKeyboardBridge
import com.lamidaz.ume.core.components.UMeNavKey
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.events.KeyboardEvent

fun main() {
    // NOTE: We intentionally do NOT block the browser's "contextmenu" event so
    // native right-click Copy / Paste / Inspect / Reload always work on Web.

    // Forward navigation keys to UMeKeyboardBridge when not typing inside a text field.
    // Never touch Ctrl/Cmd/Alt shortcuts so Ctrl+C, Ctrl+V, Ctrl+X, Ctrl+A, Ctrl+Z always work.
    window.addEventListener(
        type = "keydown",
        callback = { event ->
            val keyEvent = event as? KeyboardEvent ?: return@addEventListener
            if (keyEvent.ctrlKey || keyEvent.metaKey || keyEvent.altKey) return@addEventListener
            if (UMeKeyboardBridge.isTextInputFocused) return@addEventListener

            val tag = document.activeElement?.tagName?.lowercase()
            if (tag == "input" || tag == "textarea") return@addEventListener

            val mapped = when (keyEvent.key) {
                "ArrowDown" -> UMeNavKey.DOWN
                "ArrowUp" -> UMeNavKey.UP
                "PageDown" -> UMeNavKey.PAGE_DOWN
                "PageUp" -> UMeNavKey.PAGE_UP
                "Home" -> UMeNavKey.HOME
                "End" -> UMeNavKey.END
                "Escape" -> UMeNavKey.ESCAPE
                else -> null
            }
            if (mapped != null) {
                UMeKeyboardBridge.dispatch(mapped)
            }
        }
    )

    ComposeViewport {
        App()
    }

    // Remove the HTML splash after the first animation frame so mobile browsers
    // don't flash a blank white frame while Compose/Skiko finishes mounting.
    window.requestAnimationFrame {
        val splash = document.getElementById("loading-indicator")
        splash?.classList?.add("splash-hidden")
        window.setTimeout({
            document.getElementById("loading-indicator")?.remove()
            null
        }, 200)
    }
}
