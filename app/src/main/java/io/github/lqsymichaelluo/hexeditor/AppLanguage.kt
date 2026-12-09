package io.github.lqsymichaelluo.hexeditor

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

enum class AppLanguage(val tag: String, val nativeName: String) {
    System(tag = "", nativeName = "System"),
    English(tag = "en", nativeName = "English"),
    ChineseSimplified(tag = "zh-Hans", nativeName = "简体中文（大陆）"),
    ChineseHongKong(tag = "zh-Hant-HK", nativeName = "繁體中文（香港）"),
    ChineseMacao(tag = "zh-Hant-MO", nativeName = "繁體中文（澳門）"),
    ChineseTaiwan(tag = "zh-Hant-TW", nativeName = "繁體中文（台灣）");

    companion object {
        fun fromStored(name: String?): AppLanguage =
            entries.firstOrNull { it.name == name } ?: System

        internal fun fromLocale(locale: Locale?): AppLanguage = when (locale?.language) {
            "en" -> English
            "zh" -> when (locale.country) {
                "HK" -> ChineseHongKong
                "MO" -> ChineseMacao
                "TW" -> ChineseTaiwan
                else -> if (locale.script == "Hant") ChineseTaiwan else ChineseSimplified
            }
            else -> System
        }
    }
}

internal fun applyAppLanguage(context: Context, language: AppLanguage) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val manager = context.getSystemService(LocaleManager::class.java) ?: return
        manager.applicationLocales = LocaleList.forLanguageTags(language.tag)
    } else {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun Context.systemAppLocales(): LocaleList =
    getSystemService(LocaleManager::class.java)?.applicationLocales ?: LocaleList.getEmptyLocaleList()

internal fun Context.getAppString(id: Int): String {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return getString(id)
    val language = AppFlags.appLanguage.value
    if (language == AppLanguage.System) return getString(id)
    val configuration = Configuration()
    configuration.setLocales(LocaleList.forLanguageTags(language.tag))
    return createConfigurationContext(configuration).getString(id)
}
