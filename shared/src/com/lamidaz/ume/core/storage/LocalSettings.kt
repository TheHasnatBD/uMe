package com.lamidaz.ume.core.storage

interface SettingsStorage {
    fun getString(key: String, defaultValue: String = ""): String
    fun putString(key: String, value: String)
    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean
    fun putBoolean(key: String, value: Boolean)
}

expect fun getSettingsStorage(): SettingsStorage
