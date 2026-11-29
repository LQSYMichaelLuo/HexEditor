package io.github.lqsymichaelluo.hexeditor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.lqsymichaelluo.hexeditor.ui.theme.HexEditorTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HexEditorTheme {
                NavGraph(
                    viewModel = viewModel
                )
            }
        }
    }
}
