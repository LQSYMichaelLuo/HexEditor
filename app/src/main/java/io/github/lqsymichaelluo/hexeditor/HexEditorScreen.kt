package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.graphics.drawable.DrawerArrowDrawable
import androidx.appcompat.widget.AppCompatImageView
import androidx.compose.animation.core.animate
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipDefaults.rememberTooltipPositionProvider
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.lqsymichaelluo.hexeditor.CacheManager.formatSize
import io.github.lqsymichaelluo.hexeditor.structure.template.ManagedTemplate
import io.github.lqsymichaelluo.hexeditor.structure.template.TemplateRepository
import io.github.lqsymichaelluo.hexeditor.structure.ui.FileStructureSheet
import io.github.lqsymichaelluo.hexeditor.structure.ui.TemplatePickerDialog
import io.github.lqsymichaelluo.hexeditor.structure.ui.structureWarningText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import android.view.KeyEvent as AndroidKeyEvent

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
    val context = LocalContext.current

    val templateRepository = remember { TemplateRepository(context) }
    var availableTemplates by remember { mutableStateOf<List<ManagedTemplate>>(emptyList()) }
    var showTemplatePicker by remember { mutableStateOf(false) }
    var loadingTemplates by remember { mutableStateOf(false) }
    val structureHaptics = rememberEditorHaptics()
    var structureJob by remember { mutableStateOf<Job?>(null) }

    var analysisResult by remember { mutableStateOf<FileAnalysisResult?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var showOpenPathDialog by rememberSaveable { mutableStateOf(false) }
    val pasteRequestState = remember(editor) { mutableStateOf<PasteRequest?>(null) }
    var drawerBackProgress by remember { mutableFloatStateOf(0f) }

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

    fun closeGoTo() {
        focusManager.clearFocus()
        keyboard?.hide()
        editor?.closeGoTo()
    }

    fun closeQuickSelect() {
        focusManager.clearFocus()
        keyboard?.hide()
        editor?.closeQuickSelect()
    }

    LaunchedEffect(showTemplatePicker, editor, fileName) {
        if (showTemplatePicker && editor != null) {
            availableTemplates = try {
                editor.rankTemplates(templateRepository.loadAllTemplates(), fileName)
            } catch (_: java.io.IOException) {
                emptyList()
            } finally {
                loadingTemplates = false
            }
        }
    }

    LaunchedEffect(fileName) {
        structureJob?.cancel()
        if (drawerState.targetValue == DrawerValue.Open) drawerState.close()
        analysisResult = null
        isAnalyzing = false
        editor?.clearStructureAnalysis()
    }

    val clipboardActions = editor?.let { rememberHexClipboardActions(it, pasteRequestState) }
    val keyHandlerState = rememberUpdatedState<(AndroidKeyEvent) -> Boolean> { event ->
        handleEditorKeyEvent(
            event = event,
            editor = editor,
            viewModel = viewModel,
            scope = scope,
            saveDocument = { name -> saveDocument.launch(name) },
            closeSearch = ::closeSearch,
            closeGoTo = ::closeGoTo,
            closeQuickSelect = ::closeQuickSelect,
            clipboardActions = clipboardActions,
            onStructure = {
                if (showTemplatePicker) showTemplatePicker = false else {
                    loadingTemplates = true
                    showTemplatePicker = true
                }
            },
            onAnalytics = {
                if (analysisResult != null) analysisResult = null
                else if (editor != null && !isAnalyzing) scope.launch {
                    isAnalyzing = true
                    try {
                        analysisResult = editor.analyzeFile()
                    } catch (_: Exception) {
                    } finally {
                        isAnalyzing = false
                    }
                }
            }
        )
    }
    val activity = context as? MainActivity
    DisposableEffect(activity, editor) {
        activity?.editorKeyHandler = { event -> keyHandlerState.value(event) }
        onDispose { activity?.editorKeyHandler = null }
    }

    PredictiveBackHandler(
        enabled = drawerState.isOpen || drawerState.targetValue == DrawerValue.Open
    ) { progressFlow ->
        try {
            progressFlow.collectLatest { event ->
                drawerBackProgress = event.progress
            }
            closeDrawer()
        } catch (_: CancellationException) {
            scope.launch {
                animate(drawerBackProgress, 0f) { value, _ ->
                    drawerBackProgress = value
                }
            }
        }
    }

    LaunchedEffect(drawerState.isClosed) {
        if (drawerState.isClosed) drawerBackProgress = 0f
    }
    BackHandler(
        enabled = editor?.searchBarShow == true && drawerState.isClosed &&
                drawerState.targetValue == DrawerValue.Closed,
        onBack = ::closeSearch
    )
    BackHandler(
        enabled = editor?.goToBarShow == true && drawerState.isClosed &&
                drawerState.targetValue == DrawerValue.Closed,
        onBack = ::closeGoTo
    )
    BackHandler(
        enabled = editor?.quickSelectBarShow == true && drawerState.isClosed &&
                drawerState.targetValue == DrawerValue.Closed,
        onBack = ::closeQuickSelect
    )
    BackHandler(enabled = isAnalyzing, onBack = { })

    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Scaffold(
        modifier = modifier,
        containerColor = containerColor,
        topBar = {
            EditorTopBar(
                title = if (editor != null) fileName else stringResource(R.string.no_file_warning),
                containerColor = containerColor,
                drawerState = drawerState,
                drawerBackProgress = drawerBackProgress,
                canSave = editor != null && !viewModel.savingDocument,
                canSearch = editor != null,
                searchOpen = editor?.searchBarShow == true,
                isAnalyzing = isAnalyzing,
                editor = editor,
                onToggleDrawer = {
                    scope.launch {
                        if (drawerState.isClosed) drawerState.open() else drawerState.close()
                    }
                },
                onSave = {
                    viewModel.prepareSave()?.let { name ->
                        viewModel.launchDocumentPicker(saving = true) { saveDocument.launch(name) }
                    }
                    closeDrawer()
                },
                onSearch = {
                    if (editor?.searchBarShow == true) closeSearch() else editor?.openSearch()
                    closeDrawer()
                },
                onAnalytics = {
                    if (editor != null && !isAnalyzing) {
                        scope.launch {
                            isAnalyzing = true
                            try {
                                analysisResult = editor.analyzeFile()
                            } catch (_: Exception) {
                            } finally {
                                isAnalyzing = false
                            }
                        }
                    }
                    closeDrawer()
                },
                onStructure = {
                    loadingTemplates = true
                    showTemplatePicker = true
                    closeDrawer()
                },
                onGoto = {
                    editor?.openGoTo()
                    closeDrawer()
                },
                onQuickSelect = {
                    editor?.openQuickSelect()
                    closeDrawer()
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
            scrimColor = MaterialTheme.colorScheme.scrim.copy(
                alpha = 0.32f * (1f - drawerBackProgress)
            ),
            drawerContent = {
                val drawerWidthPx = with(LocalDensity.current) { DrawerWidth.toPx() }
                EditorDrawer(
                    containerColor = containerColor,
                    fileNames = viewModel.fileList,
                    currentFileName = fileName,
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = -drawerWidthPx * drawerBackProgress
                        }
                        .clip(RoundedCornerShape(28.dp * drawerBackProgress)),
                    onOpen = {
                        if (!viewModel.openingDocument) {
                            viewModel.launchDocumentPicker { openDocument.launch(arrayOf("*/*")) }
                        }
                        closeDrawer()
                    },
                    onOpenByPath = { showOpenPathDialog = true },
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
                        HexEditor(
                            editor,
                            modifier = Modifier.imePadding(),
                            pasteRequestState = pasteRequestState
                        )
                    } else if (!viewModel.openingDocument) {
                        EmptyEditor()
                    }
                }
            }
        }
    }

    if (showOpenPathDialog) {
        OpenPathDialog(
            onDismiss = { showOpenPathDialog = false },
            onConfirm = { path ->
                showOpenPathDialog = false
                closeDrawer()
                viewModel.openPath(path)
            }
        )
    }

    if (showTemplatePicker) {
        TemplatePickerDialog(
            templates = availableTemplates,
            loading = loadingTemplates,
            onSelect = { template ->
                showTemplatePicker = false
                structureJob = scope.launch {
                    editor?.analyzeFileStructure(template)
                    when {
                        editor?.structureAnalysisError != null -> structureHaptics.reject()
                        editor?.fileStructureAnalysis != null -> structureHaptics.confirm()
                    }
                }
            },
            onDismiss = { showTemplatePicker = false }
        )
    }

    if (editor != null && editor.showStructureSheet && editor.fileStructureAnalysis != null) {
        LaunchedEffect(Unit) {
            focusManager.clearFocus()
            keyboard?.hide()
        }

        FileStructureSheet(
            analysis = editor.fileStructureAnalysis!!,
            onNodeClick = { node ->
                if (editor.selectStructureNode(node)) structureHaptics.tick()
            },
            onDismissRequest = {
                editor.closeStructureSheet()
            }
        )
    }

    editor?.structureAnalysisError?.let { error ->
        AlertDialog(
            onDismissRequest = { editor.clearStructureAnalysis() },
            title = { Text(stringResource(R.string.structure_error)) },
            text = { Text(structureWarningText(error)) },
            confirmButton = {
                TextButton(onClick = { editor.clearStructureAnalysis() }) {
                    Text(stringResource(R.string.confirm))
                }
            }
        )
    }

    analysisResult?.let { result ->
        FileAnalysisDialog(
            result = result,
            onDismiss = { analysisResult = null }
        )
    }

    if (isAnalyzing) {
        AnalysisLoadingDialog(R.string.analyzing)
    }
    if (editor?.isAnalyzingStructure == true) {
        AnalysisLoadingDialog(R.string.analyzing_real, onCancel = { structureJob?.cancel() })
    }
}

@Composable
private fun AnalysisLoadingDialog(
    stringR: Int,
    onCancel: (() -> Unit)? = null
) {
    Dialog(
        onDismissRequest = { onCancel?.invoke() },
        properties = DialogProperties(
            dismissOnBackPress = onCancel != null,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Row(
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 3.dp
                    )
                    Text(
                        text = stringResource(stringR),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                if (onCancel != null) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.padding(end = 8.dp, bottom = 8.dp)
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        }
    }
}

@SuppressLint("PrivateResource")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorTopBar(
    title: String,
    containerColor: Color,
    drawerState: DrawerState,
    drawerBackProgress: Float,
    canSave: Boolean,
    canSearch: Boolean,
    searchOpen: Boolean,
    isAnalyzing: Boolean,
    editor: HexEditorState?,
    onToggleDrawer: () -> Unit,
    onSave: () -> Unit,
    onSearch: () -> Unit,
    onAnalytics: () -> Unit,
    onStructure: () -> Unit,
    onGoto: () -> Unit,
    onQuickSelect: () -> Unit
) {
    val titleModifier = Modifier
    val fileListLabel = stringResource(R.string.filelist)
    val undoLabel = stringResource(R.string.undo)
    val redoLabel = stringResource(R.string.redo)
    val saveLabel = stringResource(R.string.save_as)
    val searchLabel = stringResource(if (searchOpen) R.string.search_close else R.string.search)
    val analyticsLabel = stringResource(R.string.analytics)
    val gotoLabel = stringResource(R.string.addressing)
    val structureLabel = stringResource(R.string.structure_analysis)
    val selectorLabel = stringResource(R.string.quick_select)
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val isCompactScreen = !windowSizeClass.isWidthAtLeastBreakpoint(600)
    val visibleCount = if (isCompactScreen) 3 else 6

    val allActions = listOf(
        TopBarAction(
            label = searchLabel,
            enabled = canSearch,
            onClick = onSearch,
            iconRes = if (searchOpen) R.drawable.ic_close else R.drawable.ic_search
        ),
        TopBarAction(
            label = undoLabel,
            enabled = editor?.canUndo == true,
            onClick = { editor?.undo() },
            iconRes = R.drawable.ic_undo
        ),
        TopBarAction(
            label = redoLabel,
            enabled = editor?.canRedo == true,
            onClick = { editor?.redo() },
            iconRes = R.drawable.ic_redo
        ),
        TopBarAction(
            label = gotoLabel,
            enabled = canSearch,
            onClick = onGoto,
            iconRes = R.drawable.ic_goto
        ),
        TopBarAction(
            label = selectorLabel,
            enabled = canSearch,
            onClick = onQuickSelect,
            iconRes = R.drawable.ic_quick_select
        ),
        TopBarAction(
            label = saveLabel,
            enabled = canSave,
            onClick = onSave,
            iconRes = R.drawable.ic_save_as
        ),
        TopBarAction(
            label = analyticsLabel,
            enabled = !isAnalyzing,
            onClick = onAnalytics,
            iconRes = R.drawable.ic_analytics
        ),
        TopBarAction(
            label = structureLabel,
            enabled = editor != null && !editor.isAnalyzingStructure,
            onClick = onStructure,
            iconRes = R.drawable.ic_structure_tree
        )
    )

    val visibleActions = allActions.take(visibleCount)
    val overflowActions = allActions.drop(visibleCount)

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
        title = {
            TooltipBox(
                positionProvider =
                    rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                tooltip = {
                    PlainTooltip(
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Assertive
                            paneTitle = title
                        },
                        caretShape = TooltipDefaults.caretShape(),
                    ) {
                        Text(title)
                    }
                },
                state = rememberTooltipState(),
            ) {
                Text(
                    text = title,
                    modifier = titleModifier,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis
                )
            }
        },
        navigationIcon = {
            EditorToolbarButton(
                label = fileListLabel,
                onClick = onToggleDrawer
            ) {
                DrawerMenuIcon(drawerState, drawerBackProgress)
            }
        },
        actions = {
            visibleActions.forEach { action ->
                TooltipBox(
                    positionProvider = rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                    tooltip = { PlainTooltip { Text(action.label) } },
                    state = rememberTooltipState()
                ) {
                    EditorToolbarButton(
                        label = action.label,
                        enabled = action.enabled,
                        onClick = action.onClick
                    ) {
                        Icon(
                            painterResource(action.iconRes),
                            contentDescription = action.label
                        )
                    }
                }
            }

            if (overflowActions.isNotEmpty()) {
                DragToOpenMenu(
                    items = overflowActions,
                    onItemSelected = { if (it.enabled) it.onClick() },
                    modifier = Modifier.clip(CircleShape),
                    triggerContent = {
                        TooltipBox(
                            positionProvider = rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                            tooltip = { PlainTooltip { Text(stringResource(R.string.more_options)) } },
                            state = rememberTooltipState()
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_more),
                                contentDescription = null,
                                modifier = Modifier.padding(6.dp)
                            )
                        }
                    },
                    itemContent = { action, _ ->
                        val contentColor = if (action.enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painterResource(action.iconRes),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = contentColor
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(text = action.label, color = contentColor)
                        }
                    }
                )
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
    val haptic = rememberEditorHaptics()
    val modifier = Modifier.semantics { contentDescription = label }
    IconButton(
        onClick = {
            haptic.tick()
            onClick()
        },
        modifier = modifier,
        enabled = enabled,
        content = content
    )
}

@Composable
private fun DrawerMenuIcon(
    drawerState: DrawerState,
    predictiveBackProgress: Float = 0f
) {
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
            val drawerProgress = if (offset.isNaN()) {
                if (drawerState.isOpen) 1f else 0f
            } else {
                (1f + offset / width).coerceIn(0f, 1f)
            }
            val progress = (drawerProgress * (1f - predictiveBackProgress)).coerceIn(0f, 1f)
            (view.drawable as? DrawerArrowDrawable)?.apply {
                color = tint
                this.progress = progress
            }
        }
    )
}

@Composable
private fun EditorDrawer(
    modifier: Modifier = Modifier,
    containerColor: Color,
    fileNames: List<String>,
    currentFileName: String,
    onOpen: () -> Unit,
    onOpenByPath: () -> Unit,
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
        modifier = modifier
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
                    stringResource(R.string.open_file), R.drawable.ic_open, onOpen
                )
            }
            item {
                EditorDrawerAction(
                    stringResource(R.string.open_by_path),
                    R.drawable.ic_edit_outlined,
                    onOpenByPath,
                    Modifier.padding(top = 2.dp)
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
    val haptic = rememberEditorHaptics()
    val buttonModifier = modifier.padding(horizontal = 12.dp)
    val colors = MaterialTheme.colorScheme
    NavigationDrawerItem(
        label = { DrawerLabel(label, icon) },
        selected = false,
        onClick = {
            haptic.tick()
            onClick()
        },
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
    val haptic = rememberEditorHaptics()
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
            .combinedClickable(
                onClick = {
                    haptic.tick()
                    onClick()
                },
                onLongClick = {
                    haptic.threshold()
                    onLongClick()
                },
                role = Role.Tab
            )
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
    val haptic = rememberEditorHaptics()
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
                onClick = {
                    haptic.threshold()
                    onConfirm()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptic.tick()
                onDismiss()
            }) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun FileAnalysisDialog(
    result: FileAnalysisResult,
    onDismiss: () -> Unit
) {
    val haptic = rememberEditorHaptics()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.analytics_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnalysisRow(stringResource(R.string.file_size), formatSize(result.size))
                AnalysisRow(stringResource(R.string.estimated_type), result.detectedType)
                HorizontalDivider()

                AnalysisRow(
                    stringResource(R.string.printable_char),
                    "${(result.asciiRatio * 100).format(2)} %"
                )
                AnalysisRow(
                    stringResource(R.string.null_byte_ratio),
                    "${(result.zeroCount.toDouble() / result.size * 100).format(2)} %"
                )
                AnalysisRow(
                    stringResource(R.string.ff_byte_ratio),
                    "${(result.ffCount.toDouble() / result.size * 100).format(2)} %"
                )
                HorizontalDivider()

                AnalysisRow(stringResource(R.string.info_entropy), result.entropy.format(4))
                Text(
                    text = if (result.entropy > 7.5) stringResource(R.string.coe_tip)
                    else if (result.entropy < 1.0) stringResource(R.string.aobod_tip)
                    else stringResource(R.string.ndd_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (result.topBytes.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        stringResource(R.string.mfb_tip),
                        style = MaterialTheme.typography.titleSmall
                    )
                    result.topBytes.forEach { [b, count] ->
                        val percent = (count.toDouble() / result.size * 100)
                        Text(
                            text = "0x${
                                b.toString(16).uppercase().padStart(2, '0')
                            } : ${percent.format(2)}%",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                haptic.tick()
                onDismiss()
            }) { Text(stringResource(R.string.close)) }
        }
    )
}

@Composable
private fun AnalysisRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
    }
}

private fun Double.format(decimals: Int): String =
    String.format(Locale.US, "%.${decimals}f", this)

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${kb.format(2)} KB"
    val mb = kb / 1024.0
    if (mb < 1024) return "${mb.format(2)} MB"
    val gb = mb / 1024.0
    return "${gb.format(2)} GB"
}

data class TopBarAction(
    val label: String,
    val enabled: Boolean,
    val onClick: () -> Unit,
    val iconRes: Int
)

private fun handleEditorKeyEvent(
    event: AndroidKeyEvent,
    editor: HexEditorState?,
    viewModel: MainViewModel,
    scope: CoroutineScope,
    saveDocument: (String) -> Unit,
    closeSearch: () -> Unit,
    closeGoTo: () -> Unit,
    closeQuickSelect: () -> Unit,
    clipboardActions: HexClipboardActions?,
    onStructure: () -> Unit,
    onAnalytics: () -> Unit
): Boolean {
    if (event.action != AndroidKeyEvent.ACTION_DOWN || editor == null) return false

    val ctrl = event.isCtrlPressed || event.isMetaPressed
    val shift = event.isShiftPressed
    val isClipboardShortcut = ctrl && event.keyCode in setOf(
        AndroidKeyEvent.KEYCODE_C,
        AndroidKeyEvent.KEYCODE_V,
        AndroidKeyEvent.KEYCODE_X,
        AndroidKeyEvent.KEYCODE_0
    )

    if (isClipboardShortcut &&
        (editor.searchBarShow || editor.goToBarShow || editor.quickSelectBarShow)
    ) return false

    val isInputPanelOpen =
        editor.searchBarShow || editor.goToBarShow || editor.quickSelectBarShow
    val isInputPanelShortcut = ctrl && event.keyCode in setOf(
        AndroidKeyEvent.KEYCODE_F,
        AndroidKeyEvent.KEYCODE_G,
        AndroidKeyEvent.KEYCODE_Q
    )
    if (isInputPanelOpen && !isInputPanelShortcut) return false

    val cursor = editor.cursor
    val columns = editor.viewport?.columns ?: 16

    return when {
        event.keyCode == AndroidKeyEvent.KEYCODE_BACK -> false
        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_S -> {
            viewModel.prepareSave()
                ?.let { name -> viewModel.launchDocumentPicker(saving = true) { saveDocument(name) } }
            true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_Z && shift -> {
            scope.launch { editor.redo() }; true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_Z -> {
            scope.launch { editor.undo() }; true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_Y -> {
            scope.launch { editor.redo() }; true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_F && editor.searchBarShow -> {
            closeSearch()
            true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_F -> {
            if (editor.searchBarShow) closeSearch() else editor.openSearch()
            true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_C -> {
            clipboardActions?.copy?.invoke(); true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_V -> {
            clipboardActions?.paste?.invoke(); true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_X -> {
            clipboardActions?.cut?.invoke(); true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_G && editor.goToBarShow -> {
            closeGoTo(); true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_G -> {
            editor.openGoTo(); true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_Q && editor.quickSelectBarShow -> {
            closeQuickSelect(); true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_Q -> {
            editor.openQuickSelect(); true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_T -> {
            onStructure(); true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_R -> {
            onAnalytics(); true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_A -> {
            if (editor.size > 0) {
                editor.select(0); editor.extendRange(editor.size - 1)
            }
            true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_0 -> {
            clipboardActions?.zerofill?.invoke(); true
        }

        ctrl && shift && event.keyCode == AndroidKeyEvent.KEYCODE_I -> {
            clipboardActions?.insertBefore?.invoke(); true
        }

        ctrl && event.keyCode == AndroidKeyEvent.KEYCODE_I -> {
            clipboardActions?.insertBehind?.invoke(); true
        }

        cursor != null && event.keyCode in setOf(
            AndroidKeyEvent.KEYCODE_DPAD_LEFT,
            AndroidKeyEvent.KEYCODE_DPAD_RIGHT,
            AndroidKeyEvent.KEYCODE_DPAD_UP,
            AndroidKeyEvent.KEYCODE_DPAD_DOWN
        ) -> {
            val delta = when (event.keyCode) {
                AndroidKeyEvent.KEYCODE_DPAD_LEFT -> -1L
                AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> 1L
                AndroidKeyEvent.KEYCODE_DPAD_UP -> -columns.toLong()
                else -> columns.toLong()
            }
            val target = (cursor.offset + delta).coerceIn(0L, (editor.size - 1).coerceAtLeast(0L))
            if (shift) editor.extendRange(target) else editor.select(target)
            true
        }

        cursor != null && event.keyCode == AndroidKeyEvent.KEYCODE_DEL && editor.size > 0 -> {
            val range = cursor.range
            if (range.first != range.last) scope.launch {
                editor.deleteBytes(
                    range.first..minOf(
                        range.last,
                        editor.size - 1
                    )
                )
            }
            else if (cursor.offset > 0) scope.launch { editor.deleteBytes(cursor.offset - 1..<cursor.offset) }
            true
        }

        cursor != null && event.keyCode == AndroidKeyEvent.KEYCODE_FORWARD_DEL && editor.size > 0 -> {
            val range = cursor.range
            val target = if (range.first != range.last) range else cursor.offset..cursor.offset
            if (target.first < editor.size) scope.launch {
                editor.deleteBytes(
                    target.first..minOf(
                        target.last,
                        editor.size - 1
                    )
                )
            }
            true
        }

        !ctrl && !shift && !event.isAltPressed -> event.unicodeChar.toChar().uppercaseChar()
            .digitToIntOrNull(16)?.let { digit ->
                scope.launch { editor.typeDigit(digit) }
                true
            } ?: false

        else -> false
    }
}
