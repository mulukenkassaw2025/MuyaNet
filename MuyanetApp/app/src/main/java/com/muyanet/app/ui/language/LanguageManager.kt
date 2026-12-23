package com.muyanet.app.ui.language

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.LocaleList
import androidx.compose.runtime.compositionLocalOf
import java.util.Locale

enum class AppLanguage(val code: String, val displayLabel: String) {
    ENGLISH("en", "Eng"),
    AMHARIC("am", "አማ")
}

private const val PREFS_NAME = "muyanet_prefs"
private const val KEY_LANGUAGE = "app_language"

object LanguageManager {

    fun getSavedLanguage(context: Context): AppLanguage {
        val code = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code)
        return AppLanguage.entries.firstOrNull { it.code == code } ?: AppLanguage.ENGLISH
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language.code)
            .apply()
    }

    /**
     * Apply the saved locale to the given context. Call this in Activity.attachBaseContext.
     */
    fun applyLocale(context: Context): Context {
        val language = getSavedLanguage(context)
        val locale = Locale(language.code)
        Locale.setDefault(locale)
        val config = context.resources.configuration.apply {
            setLocale(locale)
            setLocales(LocaleList(locale))
        }
        return context.createConfigurationContext(config)
    }

    /**
     * Change language and restart the activity to apply it.
     */
    fun changeLanguage(activity: Activity, language: AppLanguage) {
        setLanguage(activity, language)
        val intent = activity.intent?.apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: Intent(activity, activity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activity.startActivity(intent)
        activity.finish()
    }
}

/** CompositionLocal so any composable can read/change the language without prop drilling. */
val LocalAppLanguage = compositionLocalOf { AppLanguage.ENGLISH }
