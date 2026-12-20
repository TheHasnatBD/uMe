package com.lamidaz.ume.features.auth.data

import com.lamidaz.ume.core.config.SupabaseConfigProvider
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

object SupabaseClientProvider {
    private var cachedInstance: SupabaseClient? = null
    private var lastUrl: String = ""
    private var lastKey: String = ""

    val client: SupabaseClient?
        get() {
            val config = SupabaseConfigProvider.config
            if (!config.isConfigured) return null

            if (cachedInstance == null || lastUrl != config.supabaseUrl || lastKey != config.anonKey) {
                try {
                    lastUrl = config.supabaseUrl
                    lastKey = config.anonKey
                    cachedInstance = createSupabaseClient(
                        supabaseUrl = config.supabaseUrl,
                        supabaseKey = config.anonKey
                    ) {
                        install(Auth)
                        install(Postgrest)
                        install(Storage)
                    }
                } catch (_: Throwable) {
                    cachedInstance = null
                }
            }
            return cachedInstance
        }
}
