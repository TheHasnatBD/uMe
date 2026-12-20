package com.lamidaz.ume.core.navigation

actual object BrowserRouter {
    actual fun currentRoute(): String = "/home"
    actual fun navigate(route: String, title: String, replace: Boolean) {}
    actual fun observeRouteChanges(onRouteChanged: (String) -> Unit): () -> Unit = {}
}
