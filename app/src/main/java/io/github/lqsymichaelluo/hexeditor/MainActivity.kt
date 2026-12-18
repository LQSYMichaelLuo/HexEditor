package io.github.lqsymichaelluo.hexeditor

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import io.github.lqsymichaelluo.hexeditor.ui.theme.HexEditorTheme
import io.github.lumkit.io.LintFileConfiguration
import io.github.lumkit.io.data.IoModel
import io.github.lumkit.io.data.LintFileConfig

class MainActivity : AppCompatActivity() {
    internal var editorKeyHandler: ((KeyEvent) -> Boolean)? = null
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return editorKeyHandler?.invoke(event) == true || super.dispatchKeyEvent(event)
    }

    private val viewModel: MainViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            applyAppLanguage(newBase, AppFlags.appLanguage.value)
        }
        super.attachBaseContext(newBase)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ShizukuManager.init()
        LintFileConfiguration.instance.init(
            this,
            LintFileConfig(ioModel = IoModel.SHIZUKU)
        )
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

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AppFlags.appLanguage.value = AppLanguage.fromLocale(systemAppLocales()[0])
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.openExternalDocument(intent)
    }

    override fun onDestroy() {
        LintFileConfiguration.instance.destroy()
        ShizukuManager.destroy()
        super.onDestroy()
    }
}
