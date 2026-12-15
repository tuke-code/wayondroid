package com.hexadecinull.vineos

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import java.util.Locale

/** Language of Wayondroid's own interface. */
enum class AppLanguage { System, Chinese, English }

/** The app language lives in SharedPreferences so an Activity can read it before it is created. */
object AppLanguageStore {
    private const val PREFS = "app-language"
    private const val KEY = "language"

    fun get(context: Context): AppLanguage {
        val value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return runCatching { AppLanguage.valueOf(value.orEmpty()) }.getOrDefault(AppLanguage.System)
    }

    fun set(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, language.name).apply()
    }

    /** The concrete language in use: System resolves against the phone's language. */
    fun effective(context: Context): AppLanguage {
        val chosen = get(context)
        if (chosen != AppLanguage.System) return chosen
        return if (Resources.getSystem().configuration.locales[0].language.startsWith("zh")) {
            AppLanguage.Chinese
        } else {
            AppLanguage.English
        }
    }

    /** A context whose resources use the chosen language. */
    fun wrap(context: Context): Context {
        val locale = when (get(context)) {
            AppLanguage.System -> return context
            AppLanguage.Chinese -> Locale.SIMPLIFIED_CHINESE
            AppLanguage.English -> Locale.ENGLISH
        }
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        return context.createConfigurationContext(configuration)
    }

    fun needsRecreate(context: Context): Boolean {
        val actual = context.resources.configuration.locales[0].language
        val expected = when (get(context)) {
            AppLanguage.System -> Resources.getSystem().configuration.locales[0].language
            AppLanguage.Chinese -> "zh"
            AppLanguage.English -> "en"
        }
        return actual != expected
    }
}

fun Context.appLocalized(): Context = AppLanguageStore.wrap(this)

fun Context.appString(@StringRes id: Int, vararg args: Any): String = appLocalized().getString(id, *args)

/** A screen that was created before the language changed rebuilds itself when it resumes. */
fun Activity.recreateIfLanguageChanged(): Boolean {
    if (!AppLanguageStore.needsRecreate(this)) return false
    recreate()
    return true
}
