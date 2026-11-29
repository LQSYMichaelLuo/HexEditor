package io.github.lqsymichaelluo.hexeditor

import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.catalog.components.LiquidToggle

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    paddingValues: PaddingValues
) {
    val useLiquidGlass by viewModel.useLiquidGlass
    Box(
        modifier = Modifier
            .fillMaxSize(),
        contentAlignment = Alignment.TopStart
    ) {
        when (useLiquidGlass) {
            true -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(
                        modifier = Modifier.height(
                            paddingValues.calculateTopPadding()
                        )
                    )

                    LiquidSettingsGroupTitle(
                        title = stringResource(R.string.theme)
                    )
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        contents = listOf(
                            {
                                LiquidSettingsSwitchItem(
                                    title = stringResource(R.string.useLiquidGlass),
                                    subtitle = stringResource(R.string.useLiquidGlassDescription),
                                    checked = viewModel.useLiquidGlass.value,
                                    onCheckedChange = {
                                        viewModel.toggleUseLiquidGlass(it)
                                    }
                                )
                            }
                        )
                    )
                    Spacer(
                        modifier = Modifier.height(
                            16.dp
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ){
                        Text(
                            text = stringResource(
                                R.string.version_name
                            ) + getAppVersionName(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(
                        modifier = Modifier.height(124.dp)
                    )
                }
            }

            false -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            top = paddingValues.calculateTopPadding()
                        )
                ) {

                    MaterialSettingsGroupTitle(
                        title = stringResource(R.string.theme)
                    )
                    MaterialCard(
                        contents = listOf(
                            {
                                MaterialSettingsSwitchItem(
                                    title = stringResource(R.string.useLiquidGlass),
                                    subtitle = stringResource(R.string.useLiquidGlassDescription),
                                    checked = viewModel.useLiquidGlass.value,
                                    onCheckedChange = {
                                        viewModel.toggleUseLiquidGlass(it)
                                    }
                                )
                            }
                        )
                    )
                    Spacer(
                        modifier = Modifier.height(
                            16.dp
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ){
                        Text(
                            text = stringResource(
                                R.string.version_name
                            ) + getAppVersionName(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(
                        modifier = Modifier.height(
                            124.dp
                        )
                    )
                }
            }
        }
    }

}

@Composable
fun MaterialSettingsGroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
fun MaterialSettingsSwitchItem(
    title: String,
    subtitle: String?,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    CompositionLocalProvider(
        LocalRippleConfiguration provides RippleConfiguration(
            color = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        ListItem(
            onClick = {
                onCheckedChange(!checked)
            },
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onCheckedChange(!checked)
            },
            shapes = ListItemDefaults.shapes(
                shape = RoundedCornerShape(4.dp),
                pressedShape = RoundedCornerShape(12.dp)
            ),
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            trailingContent = {
                Switch(
                    checked = checked,
                    onCheckedChange = {
                        if (it) {
                            haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                        } else {
                            haptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
                        }
                        onCheckedChange(it)
                    }
                )
            },
            supportingContent = {
                subtitle?.let {
                    Text(
                        text = it
                    )
                }
            },
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceBright
            ),
            elevation = ListItemDefaults.elevation(0.dp),
            content = { Text(title) },
        )
    }
}

@Composable
fun MaterialCard(
    modifier: Modifier = Modifier,
    contents: List<@Composable () -> Unit>
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = 12.dp
            ),
        shape = RoundedCornerShape(
            12.dp
        )
    ) {
        Column(
            modifier = Modifier.background(
                MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            contents.forEachIndexed { index, content ->
                content()
                if (index != contents.lastIndex) {
                    Spacer(
                        modifier = Modifier.height(3.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LiquidSettingsGroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 28.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
fun LiquidSettingsSwitchItem(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    ListItem(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
            .background(Color.Transparent)
            .absolutePadding(0.dp, 0.dp, 0.dp, 0.dp)
            .combinedClickable(
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCheckedChange(!checked)
                },
                onClick = {
                    if (checked) {
                        haptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
                    } else {
                        haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    }
                    onCheckedChange(!checked)
                }),
        trailingContent = {
            LiquidToggle(
                selected = { checked },
                backdrop = rememberLayerBackdrop(),
                onSelect = {
                    if (it) {
                        haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                    } else {
                        haptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
                    }
                    onCheckedChange(it)
                }
            )
        },
        supportingContent = { subtitle?.let { Text(it) } },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent
        ),
        content = { Text(title) },
    )
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    contents: List<@Composable () -> Unit>
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        contents.forEachIndexed { index, content ->
            content()
            if (index != contents.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier
                        .height(1.dp)
                        .padding(horizontal = 16.dp)
                )
            }
        }
    }
}


@Composable
fun getAppVersionName(): String {
    val context = LocalContext.current
    return try {
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        packageInfo.versionName ?: "Unknown"
    } catch (e: PackageManager.NameNotFoundException) {
        e.printStackTrace()
        "Unknown"
    }
}