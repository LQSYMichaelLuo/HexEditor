package io.github.lqsymichaelluo.hexeditor

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        AppFlags.useLiquidGlass.value = sp.getBoolean("useLiquidGlass", false)
    }

    fun setUseLiquidGlass(value: Boolean) {
        sp.edit { putBoolean("useLiquidGlass", value) }
    }

}