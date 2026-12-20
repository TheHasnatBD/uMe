package com.lamidaz.ume.core.navigation

sealed class Screen(
    val route: String,
    val title: String,
    val shortLabel: String = title
) {
    data object Feed : Screen("home", "Home", "Home")
    data object Messages : Screen("messages", "Messages", "Chats")
    data object Friends : Screen("friends", "Friends", "Friends")
    data object Notifications : Screen("notifications", "Notifications", "Alerts")
    data object Profile : Screen("profile", "Profile", "Profile")
    data object Settings : Screen("settings", "Settings", "Settings")
    data object EditProfile : Screen("profile/edit", "Edit Profile", "Edit")
    data class UserProfile(val userId: String) : Screen("user/$userId", "Profile", "Profile")

    companion object {
        val compactNavigationItems = listOf(
            Feed,
            Messages,
            Friends,
            Notifications,
            Profile
        )

        val navigationItems = listOf(
            Feed,
            Messages,
            Friends,
            Notifications,
            Profile,
            Settings
        )

        fun fromRoute(rawRoute: String): Screen? {
            val clean = rawRoute
                .trim()
                .removePrefix("#")
                .removePrefix("/")
                .substringBefore("?")
                .trimEnd('/')

            return when {
                clean.isEmpty() || clean == "home" || clean == "feed" -> Feed
                clean == "messages" || clean == "chats" -> Messages
                clean == "friends" -> Friends
                clean == "notifications" || clean == "alerts" -> Notifications
                clean == "profile" -> Profile
                clean == "profile/edit" || clean == "edit_profile" -> EditProfile
                clean == "settings" -> Settings
                clean.startsWith("user/") -> {
                    val uid = clean.removePrefix("user/").trim()
                    if (uid.isNotBlank()) UserProfile(uid) else Feed
                }
                clean.startsWith("user_profile/") -> {
                    val uid = clean.removePrefix("user_profile/").trim()
                    if (uid.isNotBlank()) UserProfile(uid) else Feed
                }
                // Auth routes are handled separately by AuthContainer
                clean == "login" || clean == "signup" || clean == "forgot-password" || clean == "verify-email" -> null
                else -> Feed
            }
        }
    }
}
