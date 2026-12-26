package io.github.lqsymichaelluo.hexeditor

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

internal const val HEX_EDITOR_ROUTE = "hex_editor"

@Composable
fun NavGraph(
    viewModel: MainViewModel,
) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = "main",
        predictivePopExitTransition = {
            fadeOut()
        },
        predictivePopEnterTransition = {
            fadeIn()
        }
    ) {
        composable("main") {
            MainScreen(
                viewModel = viewModel,
                rootNavController = navController
            )
        }
        composable(HEX_EDITOR_ROUTE) {
            HexEditorScreen(viewModel = viewModel)
        }
        composable("acknowledgements") {
            AcknowledgementsScreen(
                onBack = dropUnlessResumed {
                    navController.popBackStack()
                }
            )
        }
        composable("templates") {
            TemplateManagerScreen(
                onBack = dropUnlessResumed {
                    navController.popBackStack()
                },
                readManual = {
                    navController.navigate("templates_manual")
                }
            )
        }
        composable("templates_manual") {
            StructureTemplateManualScreen(
                onBack = dropUnlessResumed {
                    navController.popBackStack()
                }
            )
        }
    }
    LaunchedEffect(viewModel.openEditorRequested) {
        if (viewModel.takeOpenEditorRequest() && navController.currentDestination?.route != HEX_EDITOR_ROUTE) {
            navController.navigate(HEX_EDITOR_ROUTE)
        }
    }
}
