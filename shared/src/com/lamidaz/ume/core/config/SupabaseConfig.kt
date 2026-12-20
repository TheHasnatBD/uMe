package com.lamidaz.ume.core.config

import com.lamidaz.ume.core.storage.getSettingsStorage

/**
 * Secure Supabase Configuration Architecture.
 *
 * Credentials are loaded natively from git-ignored SupabaseCredentials.kt.
 */
object SupabaseConstants {
    const val DEFAULT_APP_NAME = "uMe"

    val DEFAULT_SUPABASE_URL = SupabaseCredentials.SUPABASE_URL
    val DEFAULT_SUPABASE_ANON_KEY = SupabaseCredentials.SUPABASE_ANON_KEY
}

data class SupabaseConfig(
    val appName: String = SupabaseConstants.DEFAULT_APP_NAME,
    val supabaseUrl: String = SupabaseConstants.DEFAULT_SUPABASE_URL,
    val anonKey: String = SupabaseConstants.DEFAULT_SUPABASE_ANON_KEY
) {
    val isConfigured: Boolean
        get() = supabaseUrl.isNotBlank() && anonKey.isNotBlank()
}

object SupabaseConfigProvider {
    private val storage by lazy { getSettingsStorage() }

    var config: SupabaseConfig = loadConfig()
        private set

    private fun loadConfig(): SupabaseConfig {
        val savedUrl = storage.getString("supabase_url", SupabaseConstants.DEFAULT_SUPABASE_URL).ifBlank { SupabaseConstants.DEFAULT_SUPABASE_URL }
        val savedKey = storage.getString("supabase_key", SupabaseConstants.DEFAULT_SUPABASE_ANON_KEY).ifBlank { SupabaseConstants.DEFAULT_SUPABASE_ANON_KEY }
        val savedAppName = storage.getString("app_name", SupabaseConstants.DEFAULT_APP_NAME)

        return SupabaseConfig(
            appName = savedAppName,
            supabaseUrl = savedUrl,
            anonKey = savedKey
        )
    }

    fun initialize(url: String, anonKey: String, appName: String = config.appName) {
        val cleanUrl = url.trim()
        val cleanKey = anonKey.trim()
        val cleanName = appName.trim().ifEmpty { SupabaseConstants.DEFAULT_APP_NAME }

        storage.putString("supabase_url", cleanUrl)
        storage.putString("supabase_key", cleanKey)
        storage.putString("app_name", cleanName)

        config = SupabaseConfig(
            appName = cleanName,
            supabaseUrl = cleanUrl,
            anonKey = cleanKey
        )
    }
}
