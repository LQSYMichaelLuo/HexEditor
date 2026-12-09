package io.github.lqsymichaelluo.hexeditor

import android.app.Application
import android.os.Build

class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
 
            val savedLanguage = AppFlags.appLanguage.value
            if (systemAppLocales().isEmpty && savedLanguage != AppLanguage.System) {
                applyAppLanguage(this, savedLanguage)
            }
            Prefs.clearSavedAppLanguage()
            AppFlags.appLanguage.value = AppLanguage.fromLocale(systemAppLocales()[0])
        }
    }
}
