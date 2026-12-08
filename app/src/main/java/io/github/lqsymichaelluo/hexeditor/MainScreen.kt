package io.github.lqsymichaelluo.hexeditor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    rootNavController: NavHostController
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()

    val sheetShow = viewModel.sheetShow
    val currentRoute = navBackStackEntry?.destination?.route
    val currentTitle = when (currentRoute) {
        Screen.Home.route -> stringResource(R.string.app_name)
        Screen.Settings.route -> stringResource(R.string.settings)
        else -> ""
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val currentPaddingValues = WindowInsets.safeDrawing.asPaddingValues()
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(
                        scrollBehavior.nestedScrollConnection
                    ),
                floatingActionButton = {
                    AnimatedVisibility(
                        visible = currentRoute == Screen.Home.route && viewModel.fileList.isNotEmpty(),
                        enter = scaleIn(tween(300)),
                        exit = scaleOut(tween(300)),
                    ) {

                        FloatingActionButton(onClick = {
                            sheetShow.value = true
                        }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_open_drawer),
                                contentDescription = null
                            )
                        }
                    }
                },
                topBar = {
                    AnimatedContent(
                        targetState = currentTitle,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(600)) togetherWith
                                    fadeOut(animationSpec = tween(600))
                        }
                    ) { targetText ->
                        when (currentRoute) {
                            Screen.Home.route -> {
                                TopAppBar(
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    title = {
                                        Text(
                                            text = targetText
                                        )
                                    }
                                )
                            }

                            Screen.Settings.route -> {
                                LargeTopAppBar(
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    title = {
                                        Text(
                                            text = targetText
                                        )
                                    },
                                    scrollBehavior = scrollBehavior
                                )
                            }
                        }
                    }
                },
                bottomBar = {
                    MaterialBottomBar(
                        navController,
                        currentPaddingValues
                    )
                }
            ) { paddingValues ->
                val layoutDirection = LocalLayoutDirection.current
                MainNavGraph(
                    viewModel = viewModel,
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.surfaceContainer
                        )
                        .padding(
                            start = paddingValues.calculateStartPadding(layoutDirection),
                            end = paddingValues.calculateEndPadding(layoutDirection)
                        ),
                    navController = navController,
                    paddingValues = paddingValues,
                    rootNavController = rootNavController
                )
            }
        }

        FileListSheet(
            viewModel = viewModel,
            rootNavController = rootNavController,
            modifier = Modifier.padding(
                start = currentPaddingValues.calculateStartPadding(
                    LocalLayoutDirection.current
                ),
                end = currentPaddingValues.calculateEndPadding(
                    LocalLayoutDirection.current
                )
            )
        )
    }
}

@Composable
fun MaterialBottomBar(
    navController: NavHostController,
    currentPaddingValues: PaddingValues
) {
    val screens = listOf(Screen.Home, Screen.Settings)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val layoutDirection = LocalLayoutDirection.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = currentPaddingValues.calculateStartPadding(layoutDirection),
                end = currentPaddingValues.calculateEndPadding(layoutDirection),
                bottom = currentPaddingValues.calculateBottomPadding() + 24.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(56.dp)
                .width((76 * 2).dp)
                .shadow(8.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceBright),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            screens.forEach { screen ->
                AddItem(
                    screen = screen,
                    currentDestination = currentDestination,
                    navController = navController
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RowScope.AddItem(
    screen: Screen,
    currentDestination: NavDestination?,
    navController: NavHostController
) {
    val haptics = LocalHapticFeedback.current
    val isSelected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides 0.dp
    ) {
        NavigationBarItem(
            modifier = Modifier
                .padding(0.dp)
                .width(24.dp)
                .clip(CircleShape),
            selected = isSelected,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                navController.navigate(screen.route) {
                    launchSingleTop = true
                    restoreState = true
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                }
            },
            icon = {
                val tooltipState = rememberTooltipState()
                TooltipBox(
                    modifier = Modifier
                        .wrapContentSize()
                        .padding(0.dp)
                        .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                        TooltipAnchorPosition.Above
                    ),
                    tooltip = {
                        PlainTooltip {
                            Text(text = stringResource(id = screen.title))
                        }
                    },
                    state = tooltipState
                ) {
                    Icon(
                        painter = painterResource(id = screen.icon),
                        contentDescription = stringResource(id = screen.title)
                    )
                }
            },
            label = null,
            alwaysShowLabel = false
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileListSheet(
    viewModel: MainViewModel,
    rootNavController: NavController,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(
            SheetValue.Hidden,
            SheetValue.PartiallyExpanded,
            SheetValue.Expanded
        )
    )
    var fileToClose by rememberSaveable { mutableStateOf<String?>(null) }

    if (viewModel.sheetShow.value) {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        ModalBottomSheet(
            modifier = modifier,
            onDismissRequest = { viewModel.sheetShow.value = false },
            sheetState = sheetState,
            contentWindowInsets = { BottomSheetDefaults.modalWindowInsets }
        ) {
            OpenDocumentList(
                files = viewModel.fileList,
                onSelect = { name ->
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    scope.launch { sheetState.hide() }
                    viewModel.sheetShow.value = false
                    viewModel.selectDocument(name)
                    rootNavController.navigate(HEX_EDITOR_ROUTE)
                },
                onClose = { fileToClose = it }
            )
            fileToClose?.takeIf { it in viewModel.fileList }?.let { name ->
                DeleteFileDialog(
                    fileName = name,
                    onConfirm = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        fileToClose = null
                        viewModel.closeDocument(name)
                    },
                    onDismiss = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        fileToClose = null
                    }
                )
            }
        }
    }
}

@Composable
private fun OpenDocumentList(
    files: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onClose: ((String) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    LazyColumn(modifier.fillMaxWidth()) {
        item {
            Text(
                text = stringResource(R.string.choose_opened_file),
                style = MaterialTheme.typography.titleMedium,
                color = Color.Unspecified,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .padding(vertical = 4.dp, horizontal = 16.dp)
            )
        }
        items(files, key = { it }) { name ->
            val onClick = { onSelect(name) }
            val onLongClick = onClose?.let {  close -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                close(name)
            } }
            OpenDocumentRow(name, onClick, onLongClick)
        }
    }
}

@Composable
private fun OpenDocumentRow(
    name: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    ListItem(
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        leadingContent = { Icon(painterResource(R.drawable.ic_file), contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        elevation = ListItemDefaults.elevation(),
        content = { Text(name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) }
    )
}
