package io.github.lqsymichaelluo.hexeditor

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf

object AppFlags {
    val useLiquidGlass = mutableStateOf(false)

    //val bytes = mutableStateOf(ByteArray(0))
    val fileList = mutableStateListOf<String>()
    val bytesList = mutableStateMapOf<String, ByteArray>()
    val readyList = mutableStateMapOf<String, Boolean>()
    val currentFileName = mutableStateOf("NULL.txt")
    val isEditorOpened = mutableStateOf(false)
}