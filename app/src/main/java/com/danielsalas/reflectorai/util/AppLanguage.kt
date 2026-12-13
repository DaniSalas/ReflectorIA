package com.danielsalas.reflectorai.util

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

data class LanguageOption(val tag: String, val label: String)

object AppLanguage {
    val options = listOf(
        LanguageOption("", "Automático (teléfono)"),
        LanguageOption("ca", "Català"),
        LanguageOption("es-MX", "Español (México)"),
        LanguageOption("es-AR", "Español (Argentina)"),
        LanguageOption("en", "English"),
        LanguageOption("fr", "Français"),
        LanguageOption("de", "Deutsch"),
        LanguageOption("ko", "한국어")
    )

    fun selectedTag(): String = AppCompatDelegate.getApplicationLocales().toLanguageTags()

    fun currentLocaleTag(): String =
        selectedTag().ifBlank { Locale.getDefault().toLanguageTag() }

    fun speechLocaleTag(): String = when {
        currentLocaleTag().startsWith("ca") -> "ca-ES"
        currentLocaleTag().startsWith("en") -> "en-US"
        currentLocaleTag().startsWith("fr") -> "fr-FR"
        currentLocaleTag().startsWith("de") -> "de-DE"
        currentLocaleTag().startsWith("ko") -> "ko-KR"
        else -> currentLocaleTag()
    }

    fun currentLocale(): Locale = Locale.forLanguageTag(currentLocaleTag())

    fun setLanguage(tag: String) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    fun labelFor(tag: String): String = options.firstOrNull { it.tag == tag }?.label
        ?: options.first().label
}
