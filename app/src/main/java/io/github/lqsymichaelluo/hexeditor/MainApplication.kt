package io.github.lqsymichaelluo.hexeditor

import android.app.Application

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
    }
}