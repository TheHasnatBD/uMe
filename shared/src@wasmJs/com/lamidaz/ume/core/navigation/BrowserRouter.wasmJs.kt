package com.lamidaz.ume.core.navigation

import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.events.Event

actual object BrowserRouter {

    private var lastPushedPath: String = ""

    actual fun currentRoute(): String {
        return try {
            val hash = window.location.hash.trim()
            if (hash.startsWith("#/")) {
                // Support old hash links gracefully and upgrade them cleanly
                hash.removePrefix("#")
            } else {
                val path = window.location.pathname.trim()
                if (path.isBlank() || path == "/") "/home" else path
            }
        } catch (_: Throwable) {
            "/home"
        }
    }

    actual fun navigate(route: String, title: String, replace: Boolean) {
        try {
            val normalized = "/" + route.trim().removePrefix("#").removePrefix("/")
            document.title = "$title — uMe"

            val currentFull = window.location.pathname + window.location.hash
            if (currentFull == normalized) {
                lastPushedPath = normalized
                return
            }

            lastPushedPath = normalized
            if (replace) {
                window.history.replaceState(null, "", normalized)
            } else {
                window.history.pushState(null, "", normalized)
            }
        } catch (_: Throwable) {}
    }

    actual fun observeRouteChanges(onRouteChanged: (String) -> Unit): () -> Unit {
        val listener: (Event) -> Unit = {
            try {
                val path = window.location.pathname.trim().ifBlank { "/home" }
                if (path != lastPushedPath) {
                    lastPushedPath = path
                    onRouteChanged(if (path == "/") "/home" else path)
                }
            } catch (_: Throwable) {}
        }

        return try {
            window.addEventListener("popstate", listener)
            val cleanup: () -> Unit = {
                try {
                    window.removeEventListener("popstate", listener)
                } catch (_: Throwable) {}
            }
            cleanup
        } catch (_: Throwable) {
            {}
        }
    }
}
