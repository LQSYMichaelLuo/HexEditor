package io.github.lqsymichaelluo.hexeditor

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.catalog.components.LiquidButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    rootNavController: NavHostController
) {
    val useLiquidGlass = viewModel.useLiquidGlass.value

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var bytes by remember { mutableStateOf<ByteArray?>(null) }
    var loading by remember { mutableStateOf(false) }
    var fileName by remember { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        loading = true
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) {
                    fileName = cursor.getString(nameIndex) ?: uri.toString()
                }
            }
        }
        scope.launch {
            bytes = withContext(Dispatchers.IO) {
                runCatching { context.readBytesFromUri(uri) }.getOrNull()
            }
            if (!AppFlags.fileList.contains(fileName)) AppFlags.fileList.add(fileName)
            AppFlags.bytesList[fileName] = bytes ?: ByteArray(0)
            AppFlags.readyList[fileName] = true
            viewModel.deleteDialogShow[fileName] = false
            loading = false
            rootNavController.navigate("hex_editor/$fileName")
        }
    }
    fun openFile() {
        AppFlags.isEditorOpened.value = false
        launcher.launch(arrayOf("*/*"))
    }
    fun newFile() {
        AppFlags.isEditorOpened.value = false
        val newFileName = "new_file_${System.currentTimeMillis()}"
        AppFlags.fileList.add(newFileName)
        AppFlags.bytesList[newFileName] = ByteArray(0)
        AppFlags.readyList[newFileName] = true
        viewModel.deleteDialogShow[fileName] = false
        rootNavController.navigate("hex_editor/${newFileName}")
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when (useLiquidGlass) {
            false -> {
                Column {
                    Button(
                        onClick = {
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

            true -> {
                Column {
                    LiquidButton(
                        onClick = {
                            openFile()
                        },
                        backdrop = rememberLayerBackdrop {}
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
                    Spacer(
                        modifier = Modifier.height(16.dp)
                    )
                    LiquidButton(
                        onClick = {
                            newFile()
                        },
                        backdrop = rememberLayerBackdrop {}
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
    }
}