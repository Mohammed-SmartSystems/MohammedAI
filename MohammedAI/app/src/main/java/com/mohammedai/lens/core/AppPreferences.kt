package com.mohammedai.lens.core

import android.content.Context
import android.content.SharedPreferences
import com.mohammedai.lens.BuildConfig

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("mohammed_ai_prefs", Context.MODE_PRIVATE)

    var backendUrl: String
        get() = prefs.getString(KEY_BACKEND_URL, BuildConfig.DEFAULT_BACKEND_URL)
            ?.trim()?.trimEnd('/') ?: BuildConfig.DEFAULT_BACKEND_URL
        set(value) {
            prefs.edit().putString(KEY_BACKEND_URL, value.trim().trimEnd('/')).apply()
        }

    var preferredLanguage: String
        get() = prefs.getString(KEY_LANG, "ar") ?: "ar"
        set(value) {
            prefs.edit().putString(KEY_LANG, value).apply()
        }

    companion object {
        private const val KEY_BACKEND_URL = "backend_url"
        private const val KEY_LANG = "preferred_lang"
    }
}
