package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.ShortNavigationBarDefaults.contentColor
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.catalog.Block
import com.kyant.backdrop.catalog.components.LiquidBottomTab
import com.kyant.backdrop.catalog.components.LiquidBottomTabs
import com.kyant.backdrop.catalog.components.LiquidButton
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlinx.coroutines.launch

@SuppressLint("UnusedContentLambdaTargetStateParameter")
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    rootNavController: NavHostController
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val useLiquidGlass = viewModel.useLiquidGlass.value
    val sheetShow = viewModel.sheetShow
    val currentRoute = navBackStackEntry?.destination?.route
    val currentTitle = when (currentRoute) {
        Screen.Home.route -> stringResource(R.string.app_name)
        Screen.Settings.route -> stringResource(R.string.settings)
        else -> ""
    }
    val tabBackdrop = rememberLayerBackdrop()
    val mainContentBackdrop = rememberLayerBackdrop()
    val fileListBackdrop = rememberLayerBackdrop()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val liquidScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val currentPaddingValues = WindowInsets.safeDrawing.asPaddingValues()
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(fileListBackdrop)
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(
                        when (useLiquidGlass) {
                            false -> scrollBehavior.nestedScrollConnection
                            true -> liquidScrollBehavior.nestedScrollConnection
                        }
                    )
                    .layerBackdrop(tabBackdrop),
                floatingActionButton = {
                    AnimatedVisibility(
                        visible = currentRoute == Screen.Home.route && !AppFlags.fileList.isEmpty(),
                        enter = scaleIn(tween(300)),
                        exit = scaleOut(tween(300)),
                    ) {
                        if (useLiquidGlass)
                            LiquidButton(
                                backdrop = rememberLayerBackdrop(),
                                modifier = Modifier
                                    .width(
                                        64.dp
                                    )
                                    .height(
                                        64.dp
                                    ),
                                onClick = {
                                    AppFlags.isEditorOpened.value = false
                                    sheetShow.value = true
                                }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_open_drawer),
                                    contentDescription = null
                                )
                            }
                        else
                            FloatingActionButton(onClick = {
                                AppFlags.isEditorOpened.value = false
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
                    when (useLiquidGlass) {
                        true -> {
                            AnimatedContent(
                                targetState = currentTitle,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(300)) togetherWith
                                            fadeOut(animationSpec = tween(300))
                                }
                            ) { targetText ->
                                when (currentRoute) {
                                    Screen.Home.route -> {
                                        CompositionLocalProvider(
                                            LocalLayoutDirection provides LayoutDirection.Rtl
                                        ) {
                                            TopAppBar(
                                                title = {
                                                    CompositionLocalProvider(
                                                        LocalLayoutDirection provides LayoutDirection.Ltr
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text(
                                                                text = targetText,
                                                                modifier = Modifier.align(Alignment.Center)
                                                            )
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }

                                    Screen.Settings.route -> {
                                        CompositionLocalProvider(
                                            LocalLayoutDirection provides LayoutDirection.Rtl
                                        ) {
                                            LargeTopAppBar(
                                                modifier = Modifier.drawBackdrop(
                                                    backdrop = mainContentBackdrop,
                                                    shape = { RoundedCornerShape(0.dp) },
                                                    shadow = null,
                                                    highlight = null,
                                                    effects = {
                                                        vibrancy()
                                                        blur(
                                                            8f.dp.toPx(),
                                                            TileMode.Mirror
                                                        )
                                                        lens(24f.dp.toPx(), 24f.dp.toPx())
                                                    }
                                                ),
                                                colors = TopAppBarDefaults.topAppBarColors(
                                                    containerColor = MaterialTheme.colorScheme.surface,
                                                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                                                ),
                                                title = {
                                                    CompositionLocalProvider(
                                                        LocalLayoutDirection provides LayoutDirection.Ltr
                                                    ) {

                                                        Box(
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text(
                                                                text = targetText,
                                                                modifier = Modifier.align(Alignment.Center)
                                                            )
                                                        }
                                                    }
                                                },
                                                scrollBehavior = liquidScrollBehavior
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        false -> {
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
                        }
                    }
                },
                bottomBar = {
                    when (useLiquidGlass) {
                        true -> {
                            Spacer(Modifier.height(100.dp))
                        }

                        false -> {
                            MaterialBottomBar(
                                navController,
                                currentPaddingValues
                            )
                        }
                    }
                }
            ) { paddingValues ->
                //currentPaddingValues = paddingValues
                AnimatedContent(
                    targetState = useLiquidGlass,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(600)) togetherWith
                                fadeOut(animationSpec = tween(600))
                    }
                ) {
                    MainNavGraph(
                        viewModel = viewModel,
                        modifier = Modifier
                            .layerBackdrop(mainContentBackdrop)
                            .background(
                                color = when (useLiquidGlass) {
                                    true -> MaterialTheme.colorScheme.surface
                                    false -> MaterialTheme.colorScheme.surfaceContainer
                                }
                            )
                            .padding(
                                start = paddingValues.calculateLeftPadding(
                                    layoutDirection = LocalLayoutDirection.current
                                ),
                                end = paddingValues.calculateRightPadding(
                                    layoutDirection = LocalLayoutDirection.current
                                )
                            ),
                        navController = navController,
                        paddingValues = paddingValues,
                        rootNavController = rootNavController
                    )
                }
            }
            if (useLiquidGlass) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(currentPaddingValues)
                ) {
                    LiquidBottomBar(
                        tabBackdrop = tabBackdrop,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .width((128 * 2).dp),
                        navController = navController
                    )
                }
            }
        }
        if (useLiquidGlass)
            LiquidFileListSheet(
                viewModel = viewModel,
                rootNavController = rootNavController,
                backdrop = fileListBackdrop,
                modifier = Modifier.padding(
                    start = currentPaddingValues.calculateStartPadding(
                        LocalLayoutDirection.current
                    ),
                    end = currentPaddingValues.calculateEndPadding(
                        LocalLayoutDirection.current
                    )
                )
            )
        else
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

@Composable
fun LiquidBottomBar(
    navController: NavHostController,
    tabBackdrop: LayerBackdrop,
    modifier: Modifier = Modifier
) {
    val screens = listOf(
        Screen.Home,
        Screen.Settings
    )

    val haptics = LocalHapticFeedback.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Block {
        val initialIndex = screens.indexOfFirst { screen ->
            currentDestination?.hierarchy?.any { it.route == screen.route } == true
        }.coerceAtLeast(0)

        var selectedTabIndex by rememberSaveable { mutableIntStateOf(initialIndex) }

        LaunchedEffect(currentDestination) {
            val newIndex = screens.indexOfFirst { screen ->
                currentDestination?.hierarchy?.any { it.route == screen.route } == true
            }
            if (newIndex >= 0 && newIndex != selectedTabIndex) {
                selectedTabIndex = newIndex
            }
        }
        LiquidBottomTabs(
            selectedTabIndex = { selectedTabIndex },
            onTabSelected = { index ->
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                selectedTabIndex = index
                navController.navigate(screens[index].route) {
                    launchSingleTop = true
                    restoreState = true
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                }
            },
            backdrop = tabBackdrop,
            tabsCount = screens.size,
            modifier = modifier
                .padding(
                    horizontal = 36f.dp,
                    vertical = 36f.dp
                )
        ) {
            screens.forEachIndexed { index, screen ->
                LiquidBottomTab({
                    selectedTabIndex = index
                    navController.navigate(screen.route) {
                        launchSingleTop = true
                        restoreState = true
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                    }
                }) {
                    Box(
                        Modifier
                            .size(28f.dp)
                            .paint(
                                painter = painterResource(id = screen.icon),
                                colorFilter = ColorFilter.tint(
                                    if (isSystemInDarkTheme())
                                        Color.White
                                    else
                                        Color.Black
                                )
                            )
                    )
                    BasicText(
                        stringResource(id = screen.title),
                        style = TextStyle(contentColor, 12f.sp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileListSheet(
    viewModel: MainViewModel,
    rootNavController: NavController,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(
            SheetValue.Hidden,
            SheetValue.PartiallyExpanded,
            SheetValue.Expanded,
        ),
    )
    fun deleteFile(fileNameToBeDeleted: String) {
        viewModel.deleteDialogShow2[fileNameToBeDeleted] = true
    }
    if (viewModel.sheetShow.value) {
        ModalBottomSheet(
            modifier = modifier,
            onDismissRequest = { viewModel.sheetShow.value = false },
            sheetState = sheetState,
            contentWindowInsets = { BottomSheetDefaults.modalWindowInsets },
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    Text(
                        stringResource(
                            R.string.choose_opened_file
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(
                            vertical = 4.dp,
                            horizontal = 16.dp
                        )
                    )
                }
                items(items = AppFlags.fileList, key = { it }) {
                    if (viewModel.deleteDialogShow2[it] == true) {
                        DeleteFileDialog(
                            fileName = it,
                            onConfirm = {
                                viewModel.deleteDialogShow2[it] =
                                    false
                                AppFlags.fileList.remove(it)
                                AppFlags.readyList.remove(it)
                                AppFlags.bytesList.remove(it)
                            },
                            onDismiss = {
                                viewModel.deleteDialogShow2[it] =
                                    false
                            })
                    }
                    ListItem(
                        modifier = Modifier.combinedClickable(
                            onClick = {
                                scope.launch {
                                    sheetState.hide()
                                }
                                viewModel.sheetShow.value = false
                                rootNavController.navigate("hex_editor/${it}")
                            },
                            onLongClick = {
                                deleteFile(it)
                            }
                        ),
                        leadingContent = {
                            Icon(
                                painterResource(R.drawable.ic_file),
                                null
                            )
                        },
                        colors = ListItemDefaults.colors(
                            containerColor = Color.Transparent
                        ),
                        elevation = ListItemDefaults.elevation(),
                        content = {
                            Text(
                                text = it,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis
                            )
                        },
                    )
                }
            }
        }
    }
}


@Composable
fun LiquidFileListSheet(
    viewModel: MainViewModel,
    rootNavController: NavController,
    backdrop: Backdrop,
    modifier: Modifier = Modifier
) {
    LiquidBottomSheet(
        visible = viewModel.sheetShow.value,
        onDismissRequest = { viewModel.sheetShow.value = false },
        backdrop = backdrop,
        modifier = modifier
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
        ) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.choose_opened_file),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.Center)
                            .padding(
                                vertical = 4.dp,
                                horizontal = 16.dp
                            )
                    )
                }
            }

            items(items = AppFlags.fileList, key = { it }) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color.Transparent
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp)
                        .clip(CircleShape)
                ) {
                    ListItem(
                        modifier = Modifier
                            .combinedClickable(
                                onClick = {
                                    viewModel.sheetShow.value = false
                                    rootNavController.navigate("hex_editor/${it}")
                                }
                            ),
                        leadingContent = {
                            Icon(
                                painter = painterResource(R.drawable.ic_file),
                                contentDescription = null
                            )
                        },
                        colors = ListItemDefaults.colors(
                            containerColor = Color.Transparent
                        ),
                        elevation = ListItemDefaults.elevation(),
                        content = {
                            Text(
                                text = it,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis
                            )
                        },
                    )
                }
            }

        }
    }
}