package io.github.lqsymichaelluo.hexeditor

import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.graphics.drawable.DrawerArrowDrawable
import androidx.appcompat.widget.AppCompatImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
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
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch

private val DrawerWidth = 350.dp

@Composable
fun HexEditorScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val fileName = viewModel.currentFileName
    val editor = viewModel.editorState(fileName)
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    val saveDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
        onResult = viewModel::saveDocument
    )
    val openDocument =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.openDocument(uri)
        }

    fun closeDrawer() {
        scope.launch { drawerState.close() }
    }

    fun closeSearch() {
        focusManager.clearFocus()
        keyboard?.hide()
        editor?.closeSearch()
    }

    LaunchedEffect(fileName) {
        if (drawerState.targetValue == DrawerValue.Open) drawerState.close()
    }

    BackHandler(
        enabled = drawerState.isOpen || drawerState.targetValue == DrawerValue.Open,
        onBack = ::closeDrawer
    )
    BackHandler(
        enabled = editor?.searchBarShow == true && drawerState.isClosed &&
                drawerState.targetValue == DrawerValue.Closed,
        onBack = ::closeSearch
    )

    val containerColor =
        MaterialTheme.colorScheme.surfaceContainerHigh

    Scaffold(
        modifier = modifier,
        containerColor = containerColor,
        topBar = {
            EditorTopBar(
                title = if (editor != null) fileName else stringResource(R.string.no_file_warning),
                containerColor = containerColor,
                drawerState = drawerState,
                canSave = editor != null && !viewModel.savingDocument,
                canSearch = editor != null,
                searchOpen = editor?.searchBarShow == true,
                onToggleDrawer = {
                    scope.launch {
                        if (drawerState.isClosed) drawerState.open() else drawerState.close()
                    }
                },
                onSave = {
                    viewModel.prepareSave()?.let { name ->
                        viewModel.launchDocumentPicker(saving = true) { saveDocument.launch(name) }
                    }
                },
                onSearch = {
                    if (editor?.searchBarShow == true) closeSearch() else editor?.openSearch()
                }
            )
        }
    ) { paddingValues ->
        ModalNavigationDrawer(
            modifier = Modifier
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues),
            gesturesEnabled = false,
            drawerState = drawerState,
            drawerContent = {
                EditorDrawer(
                    containerColor = containerColor,
                    fileNames = viewModel.fileList,
                    currentFileName = fileName,
                    onOpen = {
                        if (!viewModel.openingDocument) {
                            viewModel.launchDocumentPicker { openDocument.launch(arrayOf("*/*")) }
                        }
                        closeDrawer()
                    },
                    onCreate = {
                        viewModel.createDocument()
                        closeDrawer()
                    },
                    onSelect = { name ->
                        viewModel.selectDocument(name)
                        closeDrawer()
                    },
                    onClose = viewModel::closeDocument
                )
            }
        ) {
            Column(Modifier.fillMaxSize()) {
                if (viewModel.openingDocument || viewModel.savingDocument) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                key(editor) {
                    if (editor != null) {
                        HexEditor(editor, modifier = Modifier.imePadding())
                    } else if (!viewModel.openingDocument) {
                        EmptyEditor()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorTopBar(
    title: String,
    containerColor: Color,
    drawerState: DrawerState,
    canSave: Boolean,
    canSearch: Boolean,
    searchOpen: Boolean,
    onToggleDrawer: () -> Unit,
    onSave: () -> Unit,
    onSearch: () -> Unit
) {
    val titleModifier = Modifier
    val fileListLabel = stringResource(R.string.filelist)
    val saveLabel = stringResource(R.string.save_as)
    val searchLabel = stringResource(if (searchOpen) R.string.search_close else R.string.search)

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
        title = {
            Text(
                text = title,
                modifier = titleModifier,
                textAlign = TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis
            )
        },
        navigationIcon = {
            EditorToolbarButton(
                label = fileListLabel,
                onClick = onToggleDrawer
            ) {
                DrawerMenuIcon(drawerState)
            }
        },
        actions = {
            TooltipBox(
                positionProvider = rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                tooltip = { PlainTooltip { Text(searchLabel) } },
                state = rememberTooltipState()
            ) {
                EditorToolbarButton(
                    label = searchLabel,
                    enabled = canSearch,
                    onClick = onSearch
                ) {
                    Icon(
                        painterResource(if (searchOpen) R.drawable.ic_close else R.drawable.ic_search),
                        contentDescription = null
                    )
                }
            }
            TooltipBox(
                positionProvider = rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                tooltip = { PlainTooltip { Text(saveLabel) } },
                state = rememberTooltipState()
            ) {
                EditorToolbarButton(
                    label = saveLabel,
                    enabled = canSave,
                    onClick = onSave
                ) {
                    Icon(painterResource(R.drawable.ic_save_as), contentDescription = null)
                }
            }
        }
    )
}

@Composable
private fun EditorToolbarButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val modifier = Modifier.semantics { contentDescription = label }
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
}

@Composable
private fun DrawerMenuIcon(drawerState: DrawerState) {
    val width = with(LocalDensity.current) { DrawerWidth.toPx() }
    val tint = MaterialTheme.colorScheme.onSurface.toArgb()
    AndroidView(
        modifier = Modifier.size(24.dp),
        factory = { context ->
            AppCompatImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(DrawerArrowDrawable(context).apply {
                    isSpinEnabled = false
                    direction = DrawerArrowDrawable.ARROW_DIRECTION_START
                })
            }
        },
        update = { view ->
            val offset = drawerState.currentOffset
            val progress = if (offset.isNaN()) {
                if (drawerState.isOpen) 1f else 0f
            } else {
                (1f + offset / width).coerceIn(0f, 1f)
            }
            (view.drawable as? DrawerArrowDrawable)?.apply {
                color = tint
                this.progress = progress
            }
        }
    )
}

@Composable
private fun EditorDrawer(
    containerColor: Color,
    fileNames: List<String>,
    currentFileName: String,
    onOpen: () -> Unit,
    onCreate: () -> Unit,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit
) {
    var fileToClose by rememberSaveable { mutableStateOf<String?>(null) }
    fileToClose?.takeIf { it in fileNames }?.let { name ->
        DeleteFileDialog(
            fileName = name,
            onConfirm = {
                fileToClose = null
                onClose(name)
            },
            onDismiss = { fileToClose = null }
        )
    }

    ModalDrawerSheet(
        modifier = Modifier
            .width(DrawerWidth)
            .fillMaxHeight(),
        drawerContainerColor = containerColor,
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            item {
                DrawerHeading(stringResource(R.string.option), Modifier.padding(bottom = 4.dp))
            }
            item {
                EditorDrawerAction(
                    stringResource(R.string.open_file_2), R.drawable.ic_open, onOpen
                )
            }
            item {
                EditorDrawerAction(
                    stringResource(R.string.new_file),
                    R.drawable.ic_new,
                    onCreate,
                    Modifier.padding(top = 2.dp)
                )
            }
            if (fileNames.isNotEmpty()) {
                item {
                    DrawerHeading(
                        stringResource(R.string.filelist),
                        Modifier.padding(vertical = 4.dp)
                    )
                }
            }
            items(fileNames, key = { it }) { name ->
                EditorDocumentItem(
                    name = name,
                    isCurrent = name == currentFileName,
                    onClick = { onSelect(name) },
                    onLongClick = { fileToClose = name }
                )
            }
        }
    }
}

@Composable
private fun DrawerHeading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier.padding(start = 28.dp), fontWeight = FontWeight.Bold)
}

@Composable
private fun EditorDrawerAction(
    label: String,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val buttonModifier = modifier.padding(horizontal = 12.dp)
    val colors = MaterialTheme.colorScheme
    NavigationDrawerItem(
        label = { DrawerLabel(label, icon) },
        selected = false,
        onClick = onClick,
        modifier = buttonModifier,
        colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = colors.inversePrimary,
            unselectedTextColor = colors.onPrimaryContainer
        )
    )
}

@Composable
private fun EditorDocumentItem(
    name: String,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val background = if (isCurrent) colors.secondaryContainer else Color.Transparent
    val modifier = Modifier
        .padding(horizontal = 12.dp)
        .fillMaxWidth()
        .semantics { selected = isCurrent }

    Row(
        modifier
            .heightIn(min = 56.dp)
            .clip(CircleShape)
            .background(background)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, role = Role.Tab)
            .padding(start = 16.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val foreground = if (isCurrent) colors.onSecondaryContainer else colors.onSurfaceVariant
        CompositionLocalProvider(LocalContentColor provides foreground) {
            DrawerLabel(name, R.drawable.ic_file)
        }
    }
}

@Composable
private fun DrawerLabel(text: String, icon: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Text(text, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
    }
}

@Composable
private fun EmptyEditor() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(
            painterResource(R.drawable.ic_inventory),
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = color
        )
        Spacer(Modifier.height(36.dp))
        Text(
            stringResource(R.string.no_file_warning),
            style = MaterialTheme.typography.titleLarge,
            color = color
        )
    }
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
                painterResource(R.drawable.ic_warning),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                stringResource(R.string.delete_warning_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.delete_warning_content_1, fileName),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    stringResource(R.string.delete_warning_content_2),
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
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
