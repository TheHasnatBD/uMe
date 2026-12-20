package com.lamidaz.ume.core.config

/**
 * Centralized application constants for uMe.
 * Keep all app-wide defaults, table/bucket names, limits, polling intervals,
 * validation rules, storage keys, and route identifiers here.
 */
object AppConstants {

    object AppInfo {
        const val NAME = "uMe"
        const val VERSION = "1.0.0"
        const val TAGLINE = "Connect, share moments, and chat with the people who matter most."
        const val BRAND_COLOR_HEX = "#8C52FF"
    }

    object DatabaseTables {
        const val PROFILES = "profiles"
        const val FRIENDSHIPS = "friendships"
        const val POSTS = "posts"
        const val LIKES = "likes"
        const val COMMENTS = "comments"
        const val CONVERSATIONS = "conversations"
        const val CONVERSATION_PARTICIPANTS = "conversation_participants"
        const val MESSAGES = "messages"
        const val MESSAGE_REACTIONS = "message_reactions"
        const val NOTIFICATIONS = "notifications"
        const val NOTIFICATION_PREFERENCES = "notification_preferences"
        const val USER_PUSH_TOKENS = "user_push_tokens"
    }

    object Storage {
        const val MEDIA_BUCKET = "ume-media"
        const val FOLDER_AVATARS = "avatars"
        const val FOLDER_POSTS = "posts"
        const val FOLDER_MESSAGES = "messages"
    }

    object Timing {
        const val CHAT_MESSAGE_POLL_MS = 1200L
        const val CONVERSATION_LIST_POLL_MS = 2500L
        const val BADGE_REFRESH_SECONDS = 8L
        const val PRESENCE_HEARTBEAT_SECONDS = 30L
        /** A user is treated as online only if `is_online = true` and `last_seen` is within this window. */
        const val ONLINE_THRESHOLD_SECONDS = 90L
    }

    object Limits {
        const val FEED_PAGE_SIZE = 20
        const val SEARCH_USERS_LIMIT = 50L
        const val NOTIFICATIONS_LIMIT = 40L
        const val CHAT_HISTORY_LIMIT = 40L
        const val IMAGE_CACHE_MAX_ENTRIES = 80
        const val MAX_BADGE_DISPLAY = 99
        const val BIO_MAX_LENGTH = 160
        const val USERNAME_MIN_LENGTH = 3
        const val PASSWORD_MIN_LENGTH = 6
    }

    object MediaDefaults {
        const val AVATAR_MAX_DIMENSION = 512
        const val AVATAR_INITIAL_QUALITY = 82
        const val AVATAR_MAX_BYTES = 160 * 1024

        const val POST_MAX_DIMENSION = 1280
        const val POST_INITIAL_QUALITY = 78
        const val POST_MAX_BYTES = 420 * 1024

        const val MESSAGE_MAX_DIMENSION = 1080
        const val MESSAGE_INITIAL_QUALITY = 75
        const val MESSAGE_MAX_BYTES = 320 * 1024
    }

    object SettingsKeys {
        const val THEME_MODE = "pref_theme_mode"
        const val UPLOAD_QUALITY = "pref_upload_quality"
        const val SHOW_ONLINE_STATUS = "pref_show_online"
        const val ALLOW_FRIEND_REQUESTS = "pref_allow_friend_requests"
        const val ENTER_TO_SEND = "pref_enter_to_send"
    }

    object Routes {
        const val HOME = "home"
        const val MESSAGES = "messages"
        const val FRIENDS = "friends"
        const val NOTIFICATIONS = "notifications"
        const val PROFILE = "profile"
        const val EDIT_PROFILE = "profile/edit"
        const val SETTINGS = "settings"
        const val USER_PREFIX = "user/"
        const val LOGIN = "login"
        const val SIGN_UP = "signup"
        const val FORGOT_PASSWORD = "forgot-password"
        const val VERIFY_EMAIL = "verify-email"
    }

    object Labels {
        const val DEFAULT_MEMBER_NAME = "Member"
        const val DEFAULT_USERNAME = "member"
        const val ONLINE_NOW = "Online"
        const val OFFLINE = "Offline"
    }
}
