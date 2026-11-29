package io.github.lqsymichaelluo.hexeditor

import android.app.Application
import android.widget.Toast
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val context = app

    val useLiquidGlass get() = AppFlags.useLiquidGlass
    val deleteDialogShow = mutableStateMapOf<String, Boolean>()
    val deleteDialogShow2 = mutableStateMapOf<String, Boolean>()
    val sheetShow = mutableStateOf(false)
    val drawerState = DrawerState(initialValue = DrawerValue.Closed)
    val drawerProgress = mutableFloatStateOf(0f)

    fun toggleUseLiquidGlass(useLiquidGlass: Boolean) {
        AppFlags.useLiquidGlass.value = useLiquidGlass
        Prefs.setUseLiquidGlass(useLiquidGlass)
    }

    fun print(content:Any){
        Toast.makeText(
            context,
            content.toString(),
            Toast.LENGTH_SHORT
        ).show()
    }
}