package com.lamidaz.ume.core.navigation

/**
 * Platform-aware URL router.
 * On Web (wasmJs), syncs navigation state with clean History API URLs (e.g. /home, /messages,
 * /profile/edit, /user/<id>), browser Back/Forward buttons, and tab title.
 * Safe no-op on native platforms (Android, iOS, Desktop).
 */
expect object BrowserRouter {
    fun currentRoute(): String
    fun navigate(route: String, title: String, replace: Boolean = false)
    fun observeRouteChanges(onRouteChanged: (String) -> Unit): () -> Unit
}
