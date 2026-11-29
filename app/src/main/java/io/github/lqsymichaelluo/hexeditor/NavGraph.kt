package io.github.lqsymichaelluo.hexeditor

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

const val hex_editor_id = "hex_editor/{file_name}"

@Composable
fun NavGraph(
    viewModel: MainViewModel,
) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = "main"
    ) {
        composable("main") {
            MainScreen(
                viewModel = viewModel,
                rootNavController = navController
            )
        }
        composable(hex_editor_id) {
            val fileName = it.arguments?.getString("file_name")!!
            if (!AppFlags.isEditorOpened.value) {
                AppFlags.isEditorOpened.value = true
                AppFlags.currentFileName.value = fileName
            }
            HexEditorScreen(
                viewModel = viewModel,
                rootNavController = navController
            )
        }
    }
}