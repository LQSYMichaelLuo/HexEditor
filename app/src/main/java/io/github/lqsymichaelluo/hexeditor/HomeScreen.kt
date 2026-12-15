package io.github.lqsymichaelluo.hexeditor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    rootNavController: NavHostController
) {
    val haptics = LocalHapticFeedback.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.openDocument(uri, showEditor = true)
    }
    var showOpenPathDialog by rememberSaveable { mutableStateOf(false) }

    fun openFile() {
        viewModel.launchDocumentPicker { launcher.launch(arrayOf("*/*")) }
    }

    fun newFile() {
        viewModel.createDocument()
        rootNavController.navigate(HEX_EDITOR_ROUTE)
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (viewModel.openingDocument) {
            OpeningIndicator(viewModel)
            return@Box
        }

        Column {
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    openFile()
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_open),
                        contentDescription = null
                    )
                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )
                    Text(
                        stringResource(R.string.open_file).uppercase()
                    )
                }
            }
            Spacer(
                modifier = Modifier.height(12.dp)
            )
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    showOpenPathDialog = true
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit_outlined),
                        contentDescription = null
                    )
                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )
                    Text(
                        stringResource(R.string.open_by_path).uppercase()
                    )
                }
            }
            Spacer(
                modifier = Modifier.height(12.dp)
            )
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    newFile()
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_new),
                        contentDescription = null
                    )
                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )
                    Text(
                        stringResource(R.string.new_file).uppercase()
                    )
                }
            }
        }
    }

    if (showOpenPathDialog) {
        OpenPathDialog(
            onDismiss = { showOpenPathDialog = false },
            onConfirm = { path ->
                showOpenPathDialog = false
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                viewModel.openPath(path)
            }
        )
    }
}

@Composable
private fun OpeningIndicator(viewModel: MainViewModel) {
    val progress = viewModel.openingProgress
    val loaded = viewModel.openingLoadedBytes
    val total = viewModel.openingTotalBytes
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (progress != null) {
            Text(text = "${(progress * 100).toInt()} %")
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            CircularProgressIndicator()
        }
        if (loaded > 0L) {
            Text(
                text = if (total > 0L) {
                    "${CacheManager.formatSize(loaded)} / ${CacheManager.formatSize(total)}"
                } else {
                    CacheManager.formatSize(loaded)
                }
            )
        }
        TextButton(onClick = viewModel::cancelOpening) {
            Text(stringResource(R.string.cancel))
        }
    }
}
