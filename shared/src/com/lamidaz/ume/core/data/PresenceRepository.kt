package com.lamidaz.ume.core.data

import com.lamidaz.ume.core.config.AppConstants
import com.lamidaz.ume.features.auth.data.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Keeps the signed-in user's `is_online` and `last_seen` columns updated in `public.profiles`.
 */
object PresenceRepository {

    @OptIn(ExperimentalTime::class)
    suspend fun updatePresence(isOnline: Boolean) {
        val client = SupabaseClientProvider.client ?: return
        val currentUser = client.auth.currentUserOrNull() ?: return
        val nowIso = Clock.System.now().toString()

        try {
            client.postgrest[AppConstants.DatabaseTables.PROFILES].update(
                buildJsonObject {
                    put("is_online", isOnline)
                    put("last_seen", nowIso)
                }
            ) {
                filter {
                    eq("id", currentUser.id)
                }
            }
        } catch (_: Throwable) {
            // Best-effort heartbeat; will retry on next interval
        }
    }
}
