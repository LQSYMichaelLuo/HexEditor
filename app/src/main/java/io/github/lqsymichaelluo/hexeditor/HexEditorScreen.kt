package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
import android.provider.OpenableColumns
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.graphics.drawable.DrawerArrowDrawable
import androidx.appcompat.widget.AppCompatImageView
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemColors
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults.rememberTooltipPositionProvider
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavHostController
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.catalog.components.LiquidButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

@SuppressLint("LocalContextGetResourceValueCall")
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HexEditorScreen(
    viewModel: MainViewModel,
    rootNavController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val useLiquidGlass = viewModel.useLiquidGlass.value
    val drawerWidth = 350.dp
    val fileName = AppFlags.currentFileName.value
    val drawerState = viewModel.drawerState
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val scope2 = rememberCoroutineScope()
    val scope3 = rememberCoroutineScope()
    val density = LocalDensity.current
    val drawerWidthPx = with(density) { drawerWidth.toPx() }

    fun switchToFile(fileName: String) {
        AppFlags.currentFileName.value = fileName
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope2.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(
                            AppFlags.bytesList[fileName]
                        )
                    }
                }
                Toast.makeText(context, R.string.save_success, Toast.LENGTH_SHORT).show()
            } catch (_: IOException) {
                Toast.makeText(context, R.string.save_fail, Toast.LENGTH_SHORT).show()
            }
        }
    }
    var newFileName by remember { mutableStateOf("") }
    val launcher2 = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) {
                    newFileName = cursor.getString(nameIndex) ?: uri.toString()
                }
            }
        }
        scope3.launch {
            AppFlags.bytesList[newFileName] = withContext(Dispatchers.IO) {
                runCatching { context.readBytesFromUri(uri) }.getOrNull()
            } ?: ByteArray(0)
            if (!AppFlags.fileList.contains(newFileName)) AppFlags.fileList.add(newFileName)
            AppFlags.readyList[newFileName] = true
            viewModel.deleteDialogShow[fileName] = false
            switchToFile(newFileName)
        }
    }

    fun saveFile() {
        launcher.launch(fileName)
    }

    fun deleteFile(fileNameToBeDeleted: String) {
        viewModel.deleteDialogShow[fileNameToBeDeleted] = true
    }

    LaunchedEffect(drawerState, drawerWidthPx) {
        snapshotFlow { drawerState.currentOffset }.map { offset ->
            if (offset.isNaN()) {
                if (drawerState.isOpen) 1f else 0f
            } else {
                ((offset + drawerWidthPx) / drawerWidthPx).coerceIn(0f, 1f)
            }
        }.distinctUntilChanged().collect { viewModel.drawerProgress.floatValue = it }
    }
    BackHandler(enabled = viewModel.drawerProgress.floatValue > 0.1f)
    {
        scope.launch {
            drawerState.close()
        }
    }
    Scaffold(
        modifier = Modifier.background(
            when (useLiquidGlass) {
                true -> Color.Gray.copy(0.04f)
                false -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
        ),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = when (useLiquidGlass) {
                        true -> MaterialTheme.colorScheme.surface
                        false -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ),
                title = {
                    when (useLiquidGlass) {
                        true -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(0.dp, 0.dp)
                                .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                            contentAlignment = Alignment.Center
                        ) {
                            TypewriterText(
                                if (AppFlags.fileList.contains(fileName))
                                    fileName
                                else
                                    stringResource(
                                        R.string.no_file_warning
                                    ),
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis
                            )
                        }

                        false -> TypewriterText(
                            if (AppFlags.fileList.contains(fileName))
                                fileName
                            else
                                stringResource(
                                    R.string.no_file_warning
                                ),
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis
                        )
                    }
                },
                navigationIcon = {
                    when (useLiquidGlass) {
                        true -> LiquidButton(
                            onClick = {
                                scope.launch { drawerState.toggle() }
                            },
                            backdrop = rememberLayerBackdrop(),
                            haveShadow = false,
                            isInteractive = false
                        ) {
                            DrawerMenuIcon(
                                morphProgress = viewModel.drawerProgress.floatValue,
                                rotationAngle = 0f,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        false -> IconButton(onClick = { scope.launch { drawerState.toggle() } }) {
                            DrawerMenuIcon(
                                morphProgress = viewModel.drawerProgress.floatValue,
                                rotationAngle = 0f,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                actions = {
                    TooltipBox(
                        positionProvider = rememberTooltipPositionProvider(
                            TooltipAnchorPosition.Below
                        ), tooltip = {
                            PlainTooltip { Text(stringResource(R.string.save_as)) }
                        }, state = rememberTooltipState()
                    ) {
                        if (useLiquidGlass)
                            LiquidButton(
                                backdrop = rememberLayerBackdrop(),
                                haveShadow = false,
                                isInteractive = false,
                                onClick = {
                                    saveFile()
                                }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_save_as),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        else
                            IconButton(
                                onClick = {
                                    saveFile()
                                }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_save_as),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                    }
                }
            )
        }) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    when (useLiquidGlass) {
                        true -> MaterialTheme.colorScheme.surface
                        false -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                )
        ) {
            ModalNavigationDrawer(
                modifier = Modifier.padding(
                    paddingValues
                ),
                gesturesEnabled = false,
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier
                            .width(drawerWidth)
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    when (useLiquidGlass) {
                                        true -> MaterialTheme.colorScheme.surface
                                        false -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                )
                        ) {
                            Text(
                                stringResource(
                                    R.string.option
                                ),
                                modifier = Modifier.padding(
                                    start = 28.dp
                                ),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(
                                modifier = Modifier.height(
                                    4.dp
                                )
                            )
                            if (useLiquidGlass)
                                LiquidButton(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .padding(horizontal = 12.dp),
                                    backdrop = rememberLayerBackdrop(),
                                    onClick = {
                                        scope.launch {
                                            launcher2.launch(arrayOf("*/*"))
                                            drawerState.close()
                                        }
                                    }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            painterResource(R.drawable.ic_open),
                                            null
                                        )
                                        Spacer(
                                            Modifier.width(12.dp)
                                        )
                                        Text(
                                            stringResource(R.string.open_file_2)
                                        )
                                    }
                                }
                            else
                                NavigationDrawerItem(
                                    label = {
                                        Row {
                                            Icon(
                                                painterResource(R.drawable.ic_open),
                                                null
                                            )
                                            Spacer(
                                                Modifier.width(12.dp)
                                            )
                                            Text(
                                                stringResource(R.string.open_file_2)
                                            )
                                        }
                                    },
                                    selected = false,
                                    onClick = {
                                        scope.launch {
                                            launcher2.launch(arrayOf("*/*"))
                                            drawerState.close()
                                        }
                                    },
                                    colors = NavigationDrawerItemDefaults.colors(
                                        unselectedContainerColor = MaterialTheme.colorScheme.inversePrimary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        unselectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp)
                                )
                            Spacer(
                                modifier.height(2.dp)
                            )
                            if (useLiquidGlass)
                                LiquidButton(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .padding(horizontal = 12.dp),
                                    backdrop = rememberLayerBackdrop(),
                                    onClick = {
                                        scope.launch {
                                            newFileName = "new_file_${System.currentTimeMillis()}"
                                            AppFlags.fileList.add(newFileName)
                                            AppFlags.bytesList[newFileName] = ByteArray(0)
                                            AppFlags.readyList[newFileName] = true
                                            viewModel.deleteDialogShow[fileName] = false
                                            drawerState.close()
                                            switchToFile(newFileName)
                                        }
                                    }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            painterResource(R.drawable.ic_new),
                                            null
                                        )
                                        Spacer(
                                            Modifier.width(12.dp)
                                        )
                                        Text(
                                            stringResource(R.string.new_file)
                                        )
                                    }
                                }
                            else
                                NavigationDrawerItem(
                                    label = {
                                        Row {
                                            Icon(
                                                painterResource(R.drawable.ic_new),
                                                null
                                            )
                                            Spacer(
                                                Modifier.width(12.dp)
                                            )
                                            Text(
                                                stringResource(R.string.new_file)
                                            )
                                        }
                                    },
                                    selected = false,
                                    onClick = {
                                        scope.launch {
                                            newFileName = "new_file_${System.currentTimeMillis()}"
                                            AppFlags.fileList.add(newFileName)
                                            AppFlags.bytesList[newFileName] = ByteArray(0)
                                            AppFlags.readyList[newFileName] = true
                                            viewModel.deleteDialogShow[fileName] = false
                                            drawerState.close()
                                            switchToFile(newFileName)
                                        }
                                    },
                                    colors = NavigationDrawerItemDefaults.colors(
                                        unselectedContainerColor = MaterialTheme.colorScheme.inversePrimary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        unselectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp)
                                )
                            Spacer(
                                modifier.height(4.dp)
                            )
                            if (AppFlags.fileList.isNotEmpty())
                                Text(
                                    stringResource(
                                        R.string.filelist
                                    ),
                                    modifier = Modifier.padding(
                                        start = 28.dp
                                    ),
                                    fontWeight = FontWeight.Bold
                                )
                            Spacer(
                                modifier = Modifier.height(
                                    4.dp
                                )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .verticalScroll(
                                        rememberScrollState()
                                    )
                            ) {
                                AppFlags.fileList.forEachIndexed { _, fileNameToBeSelected ->
                                    if (viewModel.deleteDialogShow[fileNameToBeSelected] == true) {
                                        DeleteFileDialog(
                                            fileName = fileNameToBeSelected,
                                            onConfirm = {
                                                viewModel.deleteDialogShow[fileNameToBeSelected] =
                                                    false
                                                AppFlags.fileList.remove(fileNameToBeSelected)
                                                AppFlags.readyList.remove(fileNameToBeSelected)
                                                AppFlags.bytesList.remove(fileNameToBeSelected)
                                            },
                                            onDismiss = {
                                                viewModel.deleteDialogShow[fileNameToBeSelected] =
                                                    false
                                            }
                                        )
                                    }

                                    if (useLiquidGlass)
                                        LiquidButton(
                                            surfaceColor = if (fileNameToBeSelected == fileName)
                                                MaterialTheme.colorScheme.secondaryContainer
                                            else
                                                Color.Unspecified,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(56.dp)
                                                .padding(
                                                    horizontal = 12.dp,
                                                    vertical = 1.dp
                                                ),
                                            backdrop = rememberLayerBackdrop(),
                                            onClick = {
                                                scope.launch {
                                                    drawerState.close()
                                                    switchToFile(fileNameToBeSelected)
                                                }
                                            }) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(
                                                    painterResource(R.drawable.ic_file),
                                                    null
                                                )
                                                Spacer(
                                                    Modifier.width(12.dp)
                                                )
                                                Text(
                                                    text = fileNameToBeSelected,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.MiddleEllipsis
                                                )
                                            }
                                        }
                                    else
                                        NavigationDrawerItem2(
                                            label = {
                                                Row {
                                                    Icon(
                                                        painterResource(R.drawable.ic_file),
                                                        null
                                                    )
                                                    Spacer(
                                                        Modifier.width(12.dp)
                                                    )
                                                    Text(
                                                        text = fileNameToBeSelected,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.MiddleEllipsis
                                                    )
                                                }
                                            },
                                            selected = fileNameToBeSelected == fileName,
                                            onClick = {
                                                scope.launch {
                                                    drawerState.close()
                                                    switchToFile(fileNameToBeSelected)
                                                }
                                            },
                                            onLongClick = {
                                                deleteFile(fileNameToBeSelected)
                                            },
                                            modifier = Modifier
                                                .padding(horizontal = 12.dp)
                                        )
                                }
                                Spacer(
                                    modifier = Modifier.height(
                                        8.dp
                                    )
                                )
                            }
                        }
                    }
                }) {
                Column {
                    key(fileName) {
                        val state = remember(fileName) {
                            HexEditorState(fileName)
                        }

                        if (AppFlags.fileList.contains(fileName))
                            if (AppFlags.readyList[fileName] == true)
                                HexEditor(
                                    state,
                                    paddingValues = paddingValues
                                )
                            else Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                LoadingIndicator()
                            }
                        else
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_inventory),
                                    contentDescription = null,
                                    modifier = Modifier.size(56.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(
                                    modifier = Modifier.height(36.dp)
                                )
                                Text(
                                    text = "${stringResource(R.string.no_file_warning)}(╥﹏╥)",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                    }
                }
            }
        }
    }
}


@Composable
fun DrawerMenuIcon(
    morphProgress: Float, rotationAngle: Float, tint: Color, modifier: Modifier = Modifier
) {
    AndroidView(modifier = modifier.size(24.dp), factory = { context ->
        AppCompatImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(
                DrawerArrowDrawable(context).apply {
                    color = tint.toArgb()
                    isSpinEnabled = false
                    direction = DrawerArrowDrawable.ARROW_DIRECTION_START
                })
        }
    }, update = { view ->
        (view.drawable as? DrawerArrowDrawable)?.apply {
            color = tint.toArgb()
            progress = morphProgress.coerceIn(0f, 1f)
        }
        view.rotation = rotationAngle
    })
}


suspend fun DrawerState.toggle() {
    if (isClosed) open() else close()
}

@Composable
fun DeleteFileDialog(
    fileName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                painter = painterResource(
                    R.drawable.ic_warning
                ),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = stringResource(
                    R.string.delete_warning_title
                ),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(
                        R.string.delete_warning_content_1,
                        fileName
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(
                        R.string.delete_warning_content_2
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(
                    stringResource(
                        R.string.confirm
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(
                        R.string.cancel
                    )
                )
            }
        }
    )
}

@Composable
private fun SelectableSurfaceBox(
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(
                color = if (selected)
                    MaterialTheme.colorScheme.secondaryContainer
                else
                    Color.Transparent,
                shape = CircleShape
            )
            .clip(CircleShape)
            .semantics { this.selected = selected }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        content()
    }
}

@Composable
private fun NavigationDrawerItem2(
    label: @Composable () -> Unit,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    icon: (@Composable () -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
    colors: NavigationDrawerItemColors = NavigationDrawerItemDefaults.colors(),
) {
    SelectableSurfaceBox(
        selected = selected,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier =
            modifier
                .semantics { role = Role.Tab }
                .heightIn(min = 56.dp)
                .fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                val iconColor = colors.iconColor(selected).value
                CompositionLocalProvider(LocalContentColor provides iconColor, content = icon)
                Spacer(Modifier.width(12.dp))
            }
            Box(Modifier.weight(1f)) {
                val labelColor = colors.textColor(selected).value
                CompositionLocalProvider(LocalContentColor provides labelColor, content = label)
            }
            if (badge != null) {
                Spacer(Modifier.width(12.dp))
                val badgeColor = colors.badgeColor(selected).value
                CompositionLocalProvider(LocalContentColor provides badgeColor, content = badge)
            }
        }
    }
}

@Composable
fun TypewriterText(
    targetText: String,
    modifier: Modifier = Modifier,
    typingInterval: Long = 3L,
    deletingInterval: Long = 2L,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    var displayedText by remember { mutableStateOf("") }

    LaunchedEffect(targetText) {
        while (displayedText.isNotEmpty()) {
            delay(deletingInterval.milliseconds)
            displayedText = displayedText.dropLast(1)
        }

        for (endIndex in 1..targetText.length) {
            delay(typingInterval.milliseconds)
            displayedText = targetText.substring(0, endIndex)
        }
    }

    Text(
        text = displayedText,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style,
    )
}