package kz.mybudget.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * Қолданба тілін ауыстыру (kk / ru / en).
 * Таңдалған тіл SharedPreferences-те сақталады, ал Activity
 * attachBaseContext ішінде осы тілмен Context жасайды.
 * Мәтіндер res/values (қазақша), values-ru, values-en файлдарынан алынады.
 */
object LocaleHelper {
    const val KAZAKH = "kk"
    const val RUSSIAN = "ru"
    const val ENGLISH = "en"
    val supported = listOf(KAZAKH, RUSSIAN, ENGLISH)

    private const val PREFS = "my_budget_locale"
    private const val KEY_LANGUAGE = "app_language"

    fun getLanguage(context: Context): String {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, KAZAKH) ?: KAZAKH
        return if (saved in supported) saved else KAZAKH
    }

    fun setLanguage(context: Context, language: String) {
        if (language !in supported) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language)
            .apply()
    }

    /** Таңдалған тілдегі Context қайтарады. */
    fun wrap(context: Context): Context {
        val locale = Locale.forLanguageTag(getLanguage(context))
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList(locale))
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }
}

/** Compose ішіндегі Context-тен Activity-ді табу (тіл ауысқанда recreate үшін). */
fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
