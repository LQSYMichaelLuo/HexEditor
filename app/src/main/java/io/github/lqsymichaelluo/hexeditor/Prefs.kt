package io.github.lqsymichaelluo.hexeditor

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit
import com.materialkolor.PaletteStyle

object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        AppFlags.themeMode.value =
            ThemeMode.valueOf(sp.getString("themeMode", ThemeMode.Auto.name) ?: ThemeMode.Auto.name)
        AppFlags.dynamicColor.value =
            sp.getBoolean("dynamicColor", true)
        AppFlags.seedColor.longValue =
            sp.getLong("seedColor", 0xFF888888)
        AppFlags.paletteStyle.value =
            (sp.getString("paletteStyle", "TonalSpot") ?: "TonalSpot").toPaletteStyle()
    }

    fun setThemeMode(value: ThemeMode) {
        sp.edit { putString("themeMode", value.name) }
    }

    fun setDynamicColor(value: Boolean) {
        sp.edit { putBoolean("dynamicColor", value) }
    }

    fun setThemeColor(value: Long) {
        sp.edit { putLong("seedColor", value) }
    }

    fun setPaletteStyle(value: PaletteStyle) {
        sp.edit { putString("paletteStyle", value.toStyleKey()) }
    }

    fun PaletteStyle.toStyleKey(): String = when (this) {
        PaletteStyle.TonalSpot -> "TonalSpot"
        PaletteStyle.Neutral -> "Neutral"
        PaletteStyle.Vibrant -> "Vibrant"
        PaletteStyle.Expressive -> "Expressive"
        PaletteStyle.Rainbow -> "Rainbow"
        PaletteStyle.FruitSalad -> "FruitSalad"
        PaletteStyle.Monochrome -> "Monochrome"
        PaletteStyle.Fidelity -> "Fidelity"
        PaletteStyle.Content -> "Content"
        is PaletteStyle.Cmf -> "Cmf:${tertiarySeedColor?.toHexString()}"
    }

    fun String.toPaletteStyle(): PaletteStyle = when {
        this == "Neutral" -> PaletteStyle.Neutral
        this == "Vibrant" -> PaletteStyle.Vibrant
        this == "Expressive" -> PaletteStyle.Expressive
        this == "Rainbow" -> PaletteStyle.Rainbow
        this == "FruitSalad" -> PaletteStyle.FruitSalad
        this == "Monochrome" -> PaletteStyle.Monochrome
        this == "Fidelity" -> PaletteStyle.Fidelity
        this == "Content" -> PaletteStyle.Content
        else -> PaletteStyle.TonalSpot
    }

    fun Color.toHexString(includeAlpha: Boolean = false): String {
        val argb = toArgb()
        return if (includeAlpha) {
            "#%08X".format(argb)
        } else {
            "#%06X".format(argb and 0xFFFFFF)
        }
    }
}