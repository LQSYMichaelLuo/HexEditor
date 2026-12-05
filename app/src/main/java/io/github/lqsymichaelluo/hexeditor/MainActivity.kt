package io.github.lqsymichaelluo.hexeditor

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import io.github.lqsymichaelluo.hexeditor.ui.theme.HexEditorTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HexEditorTheme(
                darkTheme = when (AppFlags.themeMode.value) {
                    ThemeMode.Dark -> true
                    ThemeMode.Light -> false
                    else -> isSystemInDarkTheme()
                },
                dynamicColor = AppFlags.dynamicColor.value
            ) {
                NavGraph(
                    viewModel = viewModel
                )
            }
        }
        viewModel.openExternalDocument(intent, initial = true)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.openExternalDocument(intent)
    }
}
