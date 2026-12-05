package io.github.lqsymichaelluo.hexeditor

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import com.materialkolor.PaletteStyle

object AppFlags {
    val themeMode = mutableStateOf(ThemeMode.Auto)
    val dynamicColor = mutableStateOf(false)
    val seedColor = mutableLongStateOf(0xFF888888)
    val paletteStyle = mutableStateOf<PaletteStyle>(PaletteStyle.TonalSpot)
}
