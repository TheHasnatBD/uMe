package com.lamidaz.ume.core.storage

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Properties

class AndroidSettingsStorage : SettingsStorage {
    private val file: File by lazy {
        val storageDir = File(System.getProperty("java.io.tmpdir") ?: ".", "ume")
        if (!storageDir.exists()) storageDir.mkdirs()
        File(storageDir, "ume_settings.properties")
    }

    private val properties = Properties()

    init {
        load()
    }

    private fun load() {
        try {
            if (file.exists()) {
                FileInputStream(file).use { properties.load(it) }
            }
        } catch (_: Throwable) {}
    }

    private fun save() {
        try {
            FileOutputStream(file).use { properties.store(it, "uMe Android Settings") }
        } catch (_: Throwable) {}
    }

    override fun getString(key: String, defaultValue: String): String {
        return properties.getProperty(key, defaultValue)
    }

    override fun putString(key: String, value: String) {
        properties.setProperty(key, value)
        save()
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        return properties.getProperty(key, defaultValue.toString()).toBoolean()
    }

    override fun putBoolean(key: String, value: Boolean) {
        properties.setProperty(key, value.toString())
        save()
    }
}

actual fun getSettingsStorage(): SettingsStorage = AndroidSettingsStorage()
