package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
import android.content.Context
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.lqsymichaelluo.hexeditor.structure.template.ManagedTemplate
import io.github.lqsymichaelluo.hexeditor.structure.template.TemplateParseException
import io.github.lqsymichaelluo.hexeditor.structure.template.TemplateRepository
import io.github.lqsymichaelluo.hexeditor.structure.template.TemplateStorageException
import io.github.lqsymichaelluo.hexeditor.structure.template.TemplateStorageIssue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private data class TemplateDraft(
    val fileName: String,
    val content: String,
    val existing: Boolean = false
)

private data class TemplateChange(val template: ManagedTemplate, val restore: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateManagerScreen(onBack: () -> Unit, readManual: () -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { TemplateRepository(context) }
    val scope = rememberCoroutineScope()
    val haptics = rememberEditorHaptics()
    val layoutDirection = LocalLayoutDirection.current
    var templates by remember { mutableStateOf<List<ManagedTemplate>>(emptyList()) }
    var draft by remember { mutableStateOf<TemplateDraft?>(null) }
    var pendingChange by remember { mutableStateOf<TemplateChange?>(null) }
    var pendingExport by remember { mutableStateOf<ManagedTemplate?>(null) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val defaultName = "new_template.json"
    val defaultTitle = stringResource(R.string.template_new_name)

    @SuppressLint("LocalContextGetResourceValueCall")
    fun runOperation(operation: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                operation()
            } catch (e: IOException) {
                error = context.templateError(e)
                haptics.reject()
            } catch (_: SecurityException) {
                error = context.getString(R.string.template_io_error)
                haptics.reject()
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(repository) {
        try {
            templates = repository.loadAllTemplates()
        } catch (e: IOException) {
            error = context.templateError(e)
        } finally {
            busy = false
        }
    }

    val importTemplate =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) runOperation {
                val name = withContext(Dispatchers.IO) {
                    context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )
                        ?.use { if (it.moveToFirst()) it.getString(0) else null }
                }
                val content =
                    repository.readImportedContent { context.contentResolver.openInputStream(uri) }
                draft = TemplateDraft(name ?: defaultName, content)
            }
        }
    val exportTemplate =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            val template = pendingExport
            pendingExport = null
            if (uri != null && template != null) runOperation {
                val content = repository.getRawContent(template.fileName)
                withContext(Dispatchers.IO) {
                    (context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException())
                        .bufferedWriter().use { it.write(content) }
                }
                haptics.confirm()
            }
        }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.template_manager)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                painterResource(R.drawable.baseline_arrow_back_24),
                                stringResource(R.string.back)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    actions = {
                        TemplateActionButton(
                            iconRes = R.drawable.ic_explode,
                            labelRes = R.string.template_manager_manual_tip,
                            enabled = true,
                            tooltipPosition = TooltipAnchorPosition.Below
                        ) {
                            readManual()
                        }
                        TemplateActionButton(
                            iconRes = R.drawable.ic_open,
                            labelRes = R.string.template_import,
                            enabled = !busy,
                            tooltipPosition = TooltipAnchorPosition.Below
                        ) {
                            importTemplate.launch(
                                arrayOf(
                                    "application/json",
                                    "text/*",
                                    "application/octet-stream"
                                )
                            )
                        }
                        TemplateActionButton(
                            iconRes = R.drawable.ic_add,
                            labelRes = R.string.template_new,
                            enabled = !busy,
                            tooltipPosition = TooltipAnchorPosition.Below
                        ) {
                            draft = TemplateDraft(defaultName, newTemplateJson(defaultTitle))
                        }
                    }
                )
            }
        ) { padding ->
            val list: List<@Composable () -> Unit> = templates.mapIndexed { _, template ->
                {
                    MaterialListItem(
                        title = template.template?.name ?: template.fileName,
                        subtitle = if (template.isBuiltIn)
                            stringResource(R.string.template_bundled_file, template.fileName)
                        else
                            template.fileName,
                        additionalContent = if (template.error != null) {
                            {
                                Text(
                                    stringResource(R.string.template_invalid),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        } else null,
                        trailingContent = {
                            Row {
                                TemplateActionButton(
                                    iconRes = R.drawable.ic_edit,
                                    labelRes = R.string.template_edit,
                                    enabled = !busy
                                ) {
                                    runOperation {
                                        draft = TemplateDraft(
                                            template.fileName,
                                            repository.getRawContent(template.fileName),
                                            existing = true
                                        )
                                    }
                                }
                                TemplateActionButton(
                                    iconRes = R.drawable.ic_save_as,
                                    labelRes = R.string.template_export,
                                    enabled = !busy
                                ) {
                                    pendingExport = template
                                    exportTemplate.launch(template.fileName)
                                }
                                if (!template.isBuiltIn || template.isModified) {
                                    TemplateActionButton(
                                        iconRes = if (template.isBuiltIn) R.drawable.ic_undo else R.drawable.ic_delete_filled,
                                        labelRes = if (template.isBuiltIn) R.string.template_restore else R.string.delete,
                                        enabled = !busy
                                    ) {
                                        pendingChange =
                                            TemplateChange(template, restore = template.isBuiltIn)
                                    }
                                }
                            }
                        }
                    )
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = padding.calculateTopPadding(),
                        start = padding.calculateStartPadding(
                            layoutDirection
                        ),
                        end = padding.calculateEndPadding(
                            layoutDirection
                        ),
                    )
                    .background(MaterialTheme.colorScheme.surfaceContainer),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    SelectionContainer(modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text(
                            stringResource(R.string.template_data_directory, repository.path),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (busy) LinearProgressIndicator(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                    if (!busy && templates.isEmpty()) {
                        Text(stringResource(R.string.template_empty), Modifier.padding(top = 8.dp))
                    }
                }
                item {
                    MaterialCard(
                        modifier = Modifier,
                        contents = list
                    )
                }
                item {
                    Spacer(
                        modifier = Modifier.height(
                            padding.calculateBottomPadding()
                        )
                    )
                }
            }
        }

    }

    draft?.let { initial ->
        TemplateEditorDialog(initial, repository, onDismiss = { draft = null }, onSaved = {
            draft = null
            runOperation { templates = repository.loadAllTemplates() }
        })
    }

    pendingChange?.let { change ->
        val action = if (change.restore) R.string.template_restore else R.string.delete
        AlertDialog(
            onDismissRequest = { pendingChange = null },
            title = { Text(stringResource(action)) },
            text = {
                Text(
                    stringResource(
                        if (change.restore) R.string.template_restore_prompt else R.string.delete_warning_content_1,
                        change.template.fileName
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingChange = null
                    runOperation {
                        if (change.restore) repository.resetTemplate(change.template.fileName)
                        else repository.deleteTemplate(change.template.fileName)
                        templates = repository.loadAllTemplates()
                        haptics.confirm()
                    }
                }) { Text(stringResource(action)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingChange = null
                }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text(stringResource(R.string.template_manager)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    error = null
                }) { Text(stringResource(R.string.confirm)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplateActionButton(
    @DrawableRes iconRes: Int,
    @StringRes labelRes: Int,
    enabled: Boolean,
    tooltipPosition: TooltipAnchorPosition = TooltipAnchorPosition.Above,
    onClick: () -> Unit
) {
    val label = stringResource(labelRes)
    val tooltipState = rememberTooltipState()
    val haptics = rememberEditorHaptics()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(tooltipPosition),
        tooltip = { PlainTooltip { Text(label) } },
        state = tooltipState
    ) {
        IconButton(
            enabled = enabled,
            onClick = {
                tooltipState.dismiss()
                haptics.tick()
                onClick()
            }
        ) {
            Icon(painterResource(iconRes), contentDescription = label)
        }
    }
}

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
private fun TemplateEditorDialog(
    initial: TemplateDraft,
    repository: TemplateRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = rememberEditorHaptics()
    var fileName by remember(initial) { mutableStateOf(initial.fileName) }
    var content by remember(initial) { mutableStateOf(initial.content) }
    var error by remember(initial) { mutableStateOf<String?>(null) }
    var saving by remember(initial) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(if (initial.existing) R.string.template_edit else R.string.template_new)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it; error = null },
                    label = { Text(stringResource(R.string.template_file_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                    readOnly = initial.existing
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it; error = null },
                    label = { Text(stringResource(R.string.template_json_content)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 300.dp),
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                    enabled = !saving
                )
                error?.let {
                    SelectionContainer {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !saving && fileName.isNotBlank() && content.isNotBlank(), onClick = {
                saving = true
                error = null
                scope.launch {
                    try {
                        repository.saveTemplate(fileName, content, replace = initial.existing)
                        haptics.confirm()
                        onSaved()
                    } catch (e: TemplateParseException) {
                        error = context.getString(R.string.template_json_error, e.message.orEmpty())
                        haptics.reject()
                    } catch (e: IOException) {
                        error = context.templateError(e)
                        haptics.reject()
                    } finally {
                        saving = false
                    }
                }
            }) {
                if (saving) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Text(stringResource(R.string.template_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !saving
            ) { Text(stringResource(R.string.cancel)) }
        }
    )
}

private fun Context.templateError(error: IOException): String = getString(
    when ((error as? TemplateStorageException)?.issue) {
        TemplateStorageIssue.NAME -> R.string.template_invalid_file_name
        TemplateStorageIssue.EXISTS -> R.string.template_file_exists
        TemplateStorageIssue.TOO_LARGE -> R.string.template_too_large
        null -> R.string.template_io_error
    }
)

private fun newTemplateJson(title: String): String = """
    {
      "name": "$title",
      "root": {
        "name": "Root",
        "fields": [
          { "kind": "scalar", "name": "Field", "type": "u8" }
        ]
      }
    }
""".trimIndent()
