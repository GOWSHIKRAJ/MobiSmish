package com.mobismish.app

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit

/**
 * The language of the app's own screens and notifications. Android 13 and later can store a
 * language for each app; on older versions MobiSmish keeps the choice itself.
 */
object AppLanguage {
    /** Follow the language of the phone. */
    const val PHONE = ""

    /** Each language is shown by its own name, so that people can always find theirs. */
    val names = mapOf("en" to "English", "hi" to "हिन्दी", "ta" to "தமிழ்", "te" to "తెలుగు")

    private const val KEY = "language"
    private val androidStoresIt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun current(context: Context): String =
        if (androidStoresIt) {
            val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
            locales.get(0)?.language?.takeIf(names::containsKey) ?: PHONE
        } else {
            settings(context).getString(KEY, PHONE) ?: PHONE
        }

    fun set(activity: Activity, code: String) {
        if (androidStoresIt) {
            // Android recreates the activity.
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                LocaleList.forLanguageTags(code)
        } else {
            settings(activity).edit(commit = true) { putString(KEY, code) }
            activity.recreate()
        }
        activity.mobiSmish.notifier.createChannels()
    }

    /** A context whose texts are in the chosen language. */
    fun wrap(context: Context): Context {
        val code = if (androidStoresIt) PHONE else current(context)
        if (code == PHONE) return context
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocales(LocaleList.forLanguageTags(code))
        return context.createConfigurationContext(configuration)
    }

    private fun settings(context: Context) =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
}
