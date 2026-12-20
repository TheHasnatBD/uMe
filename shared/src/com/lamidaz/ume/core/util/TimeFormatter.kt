package com.lamidaz.ume.core.util

import com.lamidaz.ume.core.config.AppConstants
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
fun formatRelativeTime(isoTimestamp: String?): String {
    if (isoTimestamp.isNullOrBlank()) return ""
    return try {
        val instant = Instant.parse(isoTimestamp)
        val now = Clock.System.now()
        val diffSeconds = (now - instant).inWholeSeconds.coerceAtLeast(0L)
        when {
            diffSeconds < 60 -> "Just now"
            diffSeconds < 3600 -> "${diffSeconds / 60}m ago"
            diffSeconds < 86400 -> "${diffSeconds / 3600}h ago"
            diffSeconds < 604800 -> "${diffSeconds / 86400}d ago"
            else -> "${diffSeconds / 604800}w ago"
        }
    } catch (_: Throwable) {
        ""
    }
}

@OptIn(ExperimentalTime::class)
fun parseEpochMillis(isoTimestamp: String?): Long {
    if (isoTimestamp.isNullOrBlank()) return 0L
    return try {
        Instant.parse(isoTimestamp).toEpochMilliseconds()
    } catch (_: Throwable) {
        0L
    }
}

/**
 * Determines whether a user is genuinely online right now using both `is_online`
 * and recency of `last_seen`, so closed tabs/dropped connections stop showing "Online".
 */
@OptIn(ExperimentalTime::class)
fun isUserCurrentlyOnline(isOnlineFlag: Boolean, lastSeenIso: String?): Boolean {
    if (!isOnlineFlag) return false
    if (lastSeenIso.isNullOrBlank()) return false
    return try {
        val lastSeen = Instant.parse(lastSeenIso)
        val elapsedSeconds = (Clock.System.now() - lastSeen).inWholeSeconds
        elapsedSeconds in -60..AppConstants.Timing.ONLINE_THRESHOLD_SECONDS
    } catch (_: Throwable) {
        false
    }
}

/**
 * Produces a human-friendly presence string like "Online", "Active 5m ago", or "Offline".
 */
fun formatLastActive(isOnlineFlag: Boolean, lastSeenIso: String?): String {
    if (isUserCurrentlyOnline(isOnlineFlag, lastSeenIso)) {
        return AppConstants.Labels.ONLINE_NOW
    }
    val relative = formatRelativeTime(lastSeenIso)
    return if (relative.isNotBlank()) {
        if (relative == "Just now") "Active just now" else "Active $relative"
    } else {
        AppConstants.Labels.OFFLINE
    }
}

/**
 * Formats a chat message epoch timestamp into the user's exact local time (e.g. "1:24 PM").
 */
@OptIn(ExperimentalTime::class)
fun formatMessageTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return try {
        val tz = TimeZone.currentSystemDefault()
        val msgInstant = Instant.fromEpochMilliseconds(epochMillis)
        val local = msgInstant.toLocalDateTime(tz)
        val hour24 = local.hour
        val minute = local.minute
        val amPm = if (hour24 >= 12) "PM" else "AM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val minStr = if (minute < 10) "0$minute" else "$minute"
        val clockStr = "$hour12:$minStr $amPm"
        val diffSeconds = (Clock.System.now() - msgInstant).inWholeSeconds.coerceAtLeast(0L)
        when {
            diffSeconds < 86400 -> clockStr
            diffSeconds < 604800 -> "${diffSeconds / 86400}d ago • $clockStr"
            else -> "${local.date} • $clockStr"
        }
    } catch (_: Throwable) {
        ""
    }
}
