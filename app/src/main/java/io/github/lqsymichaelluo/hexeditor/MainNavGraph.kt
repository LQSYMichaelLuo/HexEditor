package io.github.lqsymichaelluo.hexeditor

import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable

@Composable
fun MainNavGraph(
    modifier: Modifier = Modifier,
    viewModel: MainViewModel,
    navController: NavHostController,
    paddingValues: PaddingValues,
    rootNavController: NavHostController
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        modifier = modifier,
        enterTransition = {
            when (initialState.destination.route) {
                Screen.Home.route -> {
                    slideInHorizontally(
                        initialOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(300)
                    )
                }

                else -> {
                    slideInHorizontally(
                        initialOffsetX = { fullWidth -> -fullWidth },
                        animationSpec = tween(300)
                    )
                }
            }
        },
        exitTransition = {
            when (targetState.destination.route) {
                Screen.Settings.route -> {
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> -fullWidth },
                        animationSpec = tween(300)
                    )
                }

                else -> {
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(300)
                    )
                }
            }
        },
        predictivePopEnterTransition = {
            when (initialState.destination.route) {
                Screen.Home.route -> {
                    slideInHorizontally(
                        initialOffsetX = { fullWidth -> fullWidth }
                    )
                }

                else -> {
                    slideInHorizontally(
                        initialOffsetX = { fullWidth -> -fullWidth }
                    )
                }
            }
        },
        predictivePopExitTransition = {
            when (targetState.destination.route) {
                Screen.Settings.route -> {
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> -fullWidth }
                    )
                }

                else -> {
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> fullWidth }
                    )
                }
            }
        }
    ) {
        composable(
            route = Screen.Home.route
        ) {
            HomeScreen(
                viewModel = viewModel,
                rootNavController = rootNavController
            )
        }
        composable(
            route = Screen.Settings.route
        ) {
            SettingsScreen(
                viewModel = viewModel,
                paddingValues = paddingValues,
                openAcknowledgementsScreen = {
                    rootNavController.navigate("acknowledgements")
                },
                openTemplateManagerScreen = {
                    rootNavController.navigate("templates")
                }
            )
        }
    }
}
