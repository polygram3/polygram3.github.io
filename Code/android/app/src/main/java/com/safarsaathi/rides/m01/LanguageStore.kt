package com.safarsaathi.rides.m01

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LanguageStore {
    private const val KEY = "preferred_language"
    private const val PREFS = "safarsaathi_language"
    val supported = listOf("en", "hi", "as")

    fun current(context: Context): String {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return saved?.takeIf { it in supported }
            ?: Locale.getDefault().language.takeIf { it in supported }
            ?: "en"
    }

    fun save(context: Context, language: String) {
        require(language in supported)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, language).apply()
    }

    fun wrap(base: Context): Context {
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(current(base)))
        return base.createConfigurationContext(configuration)
    }
}
