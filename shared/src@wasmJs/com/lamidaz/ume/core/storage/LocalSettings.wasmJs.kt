package com.lamidaz.ume.core.storage

import kotlinx.browser.localStorage

class WasmSettingsStorage : SettingsStorage {
    override fun getString(key: String, defaultValue: String): String {
        return try {
            val item = localStorage.getItem(key)
            if (!item.isNullOrBlank()) item else defaultValue
        } catch (_: Throwable) {
            defaultValue
        }
    }

    override fun putString(key: String, value: String) {
        try {
            localStorage.setItem(key, value)
        } catch (_: Throwable) {}
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        return try {
            localStorage.getItem(key)?.toBoolean() ?: defaultValue
        } catch (_: Throwable) {
            defaultValue
        }
    }

    override fun putBoolean(key: String, value: Boolean) {
        try {
            localStorage.setItem(key, value.toString())
        } catch (_: Throwable) {}
    }
}

actual fun getSettingsStorage(): SettingsStorage = WasmSettingsStorage()
