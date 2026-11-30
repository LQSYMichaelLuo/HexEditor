package io.github.lqsymichaelluo.hexeditor

import android.content.pm.PackageManager
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Button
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.catalog.components.LiquidButton
import com.kyant.backdrop.catalog.components.LiquidToggle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    paddingValues: PaddingValues,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val useLiquidGlass by viewModel.useLiquidGlass
    var cleanEnabled by remember { mutableStateOf(true) }
    var cacheSize by remember { mutableLongStateOf(0L) }
    val haptics = LocalHapticFeedback.current
    suspend fun refreshCacheSize() {
        cacheSize = withContext(Dispatchers.IO) { CacheManager.getCacheSize(context) }
    }
    LaunchedEffect(Unit) {
        refreshCacheSize()
    }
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
                        title = stringResource(R.string.storage)
                    )
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        contents = listOf(
                            {
                                LiquidListItem(
                                    title = stringResource(R.string.clean_cache_title),
                                    subtitle = stringResource(R.string.clean_cache_text),
                                    trailingContent = {
                                        LiquidButton(
                                            backdrop = rememberLayerBackdrop(),
                                            modifier = Modifier.weight(1f),
                                            surfaceColor = if (cleanEnabled)
                                                Color.Unspecified
                                            else
                                                MaterialTheme.colorScheme.surfaceBright,
                                            onClick = {
                                                if (cleanEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                                    scope.launch {
                                                        withContext(Dispatchers.IO) {
                                                            CacheManager.clearCache(context)
                                                        }
                                                    }
                                                }
                                                cleanEnabled = false
                                            },
                                            isInteractive = false
                                        ) {
                                            Text(
                                                text = if (cleanEnabled)
                                                    stringResource(R.string.clean)
                                                else stringResource(
                                                    R.string.cleaned
                                                ) + " " + CacheManager.formatSize(cacheSize),
                                                style = MaterialTheme.typography.titleSmallEmphasized
                                            )
                                        }
                                    }
                                )
                            }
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
                    LiquidSettingsGroupTitle(
                        title = stringResource(R.string.about)
                    )
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        contents = listOf(
                            {
                                LiquidListItem(
                                    title = stringResource(R.string.github_tip),
                                    subtitle = "Apache License 2.0",
                                    onClick = {
                                        val intent = CustomTabsIntent.Builder()
                                            .setShowTitle(true)
                                            .build()
                                        intent.launchUrl(
                                            context,
                                            "https://github.com/LQSYMichaelLuo/HexEditor".toUri()
                                        )
                                    },
                                    onLongClick = {
                                        viewModel.openAssetLicense()
                                    }
                                )
                            },
                            {
                                LiquidListItem(
                                    title = stringResource(R.string.version_name),
                                    subtitle = getAppVersionName()
                                )
                            }
                        )
                    )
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
                        title = stringResource(R.string.storage)
                    )
                    MaterialCard(
                        contents = listOf(
                            {
                                MaterialListItem(
                                    title = stringResource(R.string.clean_cache_title),
                                    subtitle = stringResource(R.string.clean_cache_text),
                                    trailingContent = {
                                        Button(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                                scope.launch {
                                                    withContext(Dispatchers.IO) {
                                                        CacheManager.clearCache(context)
                                                    }
                                                }
                                                cleanEnabled = false
                                            },
                                            enabled = cleanEnabled
                                        ) {
                                            Text(
                                                text = if (cleanEnabled)
                                                    stringResource(R.string.clean)
                                                else stringResource(
                                                    R.string.cleaned
                                                ) + " " + CacheManager.formatSize(cacheSize)
                                            )
                                        }
                                    }
                                )
                            }
                        )
                    )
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
                    MaterialSettingsGroupTitle(
                        title = stringResource(R.string.about)
                    )
                    MaterialCard(
                        contents = listOf(
                            {
                                MaterialListItem(
                                    title = stringResource(R.string.github_tip),
                                    subtitle = "Apache License 2.0",
                                    onClick = {
                                        val intent = CustomTabsIntent.Builder()
                                            .setShowTitle(true)
                                            .build()
                                        intent.launchUrl(
                                            context,
                                            "https://github.com/LQSYMichaelLuo/HexEditor".toUri()
                                        )
                                    },
                                    onLongClick = {
                                        viewModel.openAssetLicense()
                                    }
                                )
                            },
                            {
                                MaterialListItem(
                                    title = stringResource(R.string.version_name),
                                    subtitle = getAppVersionName()
                                )
                            }
                        )
                    )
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
fun MaterialListItem(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val haptics = LocalHapticFeedback.current
    CompositionLocalProvider(
        LocalRippleConfiguration provides RippleConfiguration(
            color = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        ListItem(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            },
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongClick()
            },
            shapes = ListItemDefaults.shapes(
                shape = RoundedCornerShape(4.dp),
                pressedShape = RoundedCornerShape(12.dp)
            ),
            trailingContent = trailingContent,
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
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
fun LiquidListItem(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String?,
    trailingContent: @Composable (() -> Unit)? = null,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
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
                    onLongClick()
                },
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onClick()
                }),
        supportingContent = { subtitle?.let { Text(it) } },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent
        ),
        trailingContent = trailingContent,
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