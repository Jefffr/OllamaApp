package org.canalweb.ollamaapp.utils

import java.util.Locale

object AppLanguage {
    private val SUPPORTED = setOf("en", "fr", "es", "de")
    private var systemLanguage: String = Locale.getDefault().language

    fun init() {
        systemLanguage = Locale.getDefault().language
    }

    fun resolve(preference: String): String {
        if (preference != "system") return preference
        return if (systemLanguage in SUPPORTED) systemLanguage else "en"
    }

    fun displayName(code: String): String = when (code) {
        "en" -> "English"
        "fr" -> "Français"
        "es" -> "Español (no UI)"
        "de" -> "Deutsch (no UI)"
        else -> "English"
    }
}
