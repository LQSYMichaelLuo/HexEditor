package io.github.lqsymichaelluo.hexeditor

import android.net.Uri
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import com.materialkolor.PaletteStyle

object AppFlags {
    val themeMode = mutableStateOf(ThemeMode.Auto)
    val dynamicColor = mutableStateOf(false)
    val seedColor = mutableLongStateOf(0xFF06B6D4)
    val paletteStyle = mutableStateOf<PaletteStyle>(PaletteStyle.TonalSpot)
    val fontSize = mutableIntStateOf(12)
    val startShowByte = mutableIntStateOf(0x20)
    val stopShowByte = mutableIntStateOf(0x7E)
    val appLanguage = mutableStateOf(AppLanguage.System)
    val showControlChar = mutableStateOf(false)
}

data class SharedData(
    val uris: List<Uri> = emptyList(),
    val text: String? = null,
    val action: String? = null
)
