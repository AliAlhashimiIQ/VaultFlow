package com.example.prefs

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import java.util.Locale

/** Settings that belong to this phone, not to the money: they are needed before the database opens. */
class AppPrefs(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("vaultflow", Context.MODE_PRIVATE)

    /** "en", "ar", or empty to follow the phone. */
    var language: String
        get() = prefs.getString("language", "").orEmpty()
        set(value) = prefs.edit().putString("language", value).apply()

    var lockEnabled: Boolean
        get() = prefs.getBoolean("lock", false)
        set(value) = prefs.edit().putBoolean("lock", value).apply()

    var reminderEnabled: Boolean
        get() = prefs.getBoolean("reminder", false)
        set(value) = prefs.edit().putBoolean("reminder", value).apply()

    var reminderHour: Int
        get() = prefs.getInt("reminder_hour", 21)
        set(value) = prefs.edit().putInt("reminder_hour", value).apply()

    /** Last answer from Google Play, so Pro keeps working offline. */
    var ownedInStore: Boolean
        get() = prefs.getBoolean("owned_store", false)
        set(value) = prefs.edit().putBoolean("owned_store", value).apply()

    var trialEndSeen: Boolean
        get() = prefs.getBoolean("trial_end_seen", false)
        set(value) = prefs.edit().putBoolean("trial_end_seen", value).apply()

    companion object {
        /** Applies the in-app language on every Android version, widget and notifications included. */
        fun localized(base: Context): Context {
            val language = AppPrefs(base).language.ifEmpty { base.resources.configuration.locales[0].language }
            // Iraqi month names, and Western digits so that every number in the app matches the keypad.
            if (language != "ar" && AppPrefs(base).language.isEmpty()) return base
            val locale = if (language == "ar") Locale.forLanguageTag("ar-IQ-u-nu-latn") else Locale.forLanguageTag(language)
            val config = Configuration(base.resources.configuration)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            return base.createConfigurationContext(config)
        }
    }
}

val Context.isArabic: Boolean get() = resources.configuration.locales[0].language == "ar"
