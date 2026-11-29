package io.github.lqsymichaelluo.hexeditor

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.catalog.components.LiquidButton

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    rootNavController: NavHostController
) {
    val useLiquidGlass = viewModel.useLiquidGlass.value

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.openDocument(uri, showEditor = true)
    }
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
            CircularProgressIndicator()
            return@Box
        }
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
