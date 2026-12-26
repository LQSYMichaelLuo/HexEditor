package io.github.lqsymichaelluo.hexeditor

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberRangeSliderState
import androidx.compose.material3.rememberSliderState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.dynamicColorScheme
import io.github.lqsymichaelluo.hexeditor.Prefs.toStyleKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@SuppressLint("LocalContextGetResourceValueCall", "UnusedContentLambdaTargetStateParameter")
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    paddingValues: PaddingValues,
    openAcknowledgementsScreen: () -> Unit,
    openTemplateManagerScreen: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cleanEnabled by remember { mutableStateOf(true) }
    var cacheSize by remember { mutableLongStateOf(0L) }
    val haptics = LocalHapticFeedback.current
    var showKeyboardShortcuts by remember { mutableStateOf(false) }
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
                                        else "${
                                            stringResource(
                                                R.string.cleaned
                                            )
                                        } ${
                                            CacheManager.formatSize(cacheSize)
                                        }"
                                    )
                                }
                            },
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        CacheManager.clearCache(context)
                                    }
                                }
                                cleanEnabled = false
                            },
                            longClickEqualToClick = true
                        )
                    },
                    {
                        MaterialListItem(
                            title = stringResource(R.string.template_manager),
                            subtitle = stringResource(R.string.template_manager_tip),
                            onClick = openTemplateManagerScreen,
                            longClickEqualToClick = true
                        )
                    }
                )
            )
            MaterialSettingsGroupTitle(
                title = stringResource(R.string.editor_config)
            )
            MaterialCard(
                contents = listOf(
                    {
                        MaterialListItem(
                            title = stringResource(R.string.font_size),
                            subtitle = stringResource(R.string.font_size_tip),
                            additionalContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val sliderState = rememberSliderState(
                                        value = AppFlags.fontSize.intValue.toFloat(),
                                        trackRange = 8f..24f,
                                        steps = 15
                                    )
                                    Slider(
                                        state = sliderState,
                                        onValueChange = {
                                            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                            viewModel.toggleFontSize(it.roundToInt())
                                            sliderState.value = it
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(
                                        modifier = Modifier.width(8.dp)
                                    )
                                    Text(
                                        AppFlags.fontSize.intValue.toString() + "sp",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = AppFlags.fontSize.intValue.sp
                                        )
                                    )
                                }
                            }
                        )
                    },
                    {
                        MaterialListItem(
                            title = stringResource(R.string.character_display_range),
                            subtitle = stringResource(R.string.character_display_range_tip),
                            additionalContent = {
                                val state = rememberRangeSliderState(
                                    startValue = AppFlags.startShowByte.intValue.toFloat(),
                                    endValue = AppFlags.stopShowByte.intValue.toFloat(),
                                    trackRange = 0x00.toFloat()..0xFF.toFloat(),
                                    steps = 255
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "0x${
                                            (AppFlags.startShowByte.intValue and 0xFF).toString(
                                                16
                                            ).padStart(2, '0').uppercase()
                                        }(${
                                            if (AppFlags.showControlChar.value) AppFlags.startShowByte.intValue.toByte()
                                                .toAsciiDisplay() else AppFlags.startShowByte.intValue.toChar()
                                        })",
                                        maxLines = 1
                                    )
                                    RangeSlider(
                                        state = state,
                                        onValueChange = {
                                            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                            viewModel.toggleStartShowByte(it.start.roundToInt())
                                            viewModel.toggleStopShowByte(it.endInclusive.roundToInt())
                                            state.startValue = it.start
                                            state.endValue = it.endInclusive
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "0x${
                                            (AppFlags.stopShowByte.intValue and 0xFF).toString(
                                                16
                                            ).padStart(2, '0').uppercase()
                                        }(${
                                            if (AppFlags.showControlChar.value) AppFlags.stopShowByte.intValue.toByte()
                                                .toAsciiDisplay() else AppFlags.stopShowByte.intValue.toChar()
                                        })"
                                    )
                                }
                            }
                        )
                    },
                    {
                        MaterialListItem(
                            title = stringResource(R.string.show_control_char),
                            subtitle = stringResource(R.string.show_control_char_tip),
                            trailingContent = {
                                Switch(
                                    checked = AppFlags.showControlChar.value,
                                    onCheckedChange = {
                                        haptics.performHapticFeedback(
                                            HapticFeedbackType.Confirm
                                        )
                                        viewModel.toggleShowControlChar(it)
                                    }
                                )
                            },
                            onClick = {
                                viewModel.toggleShowControlChar(!AppFlags.showControlChar.value)
                            },
                            longClickEqualToClick = true
                        )
                    },
                    {
                        MaterialListItem(
                            title = stringResource(R.string.keyboard_shortcuts_title),
                            subtitle = stringResource(R.string.keyboard_shortcuts_summary),
                            onClick = { showKeyboardShortcuts = true },
                            longClickEqualToClick = true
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
                        MaterialListItem(
                            title = stringResource(R.string.theme_mode),
                            subtitle = stringResource(R.string.theme_mode_tip),
                            additionalContent = {
                                val context = LocalContext.current
                                val options = ThemeMode.entries
                                val selectedMode = AppFlags.themeMode.value

                                Row(
                                    modifier = Modifier
                                        .animateContentSize(
                                            alignment = Alignment.CenterStart,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ),
                                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    options.forEachIndexed { index, mode ->
                                        val isSelected = selectedMode == mode
                                        val iconResId = when (mode) {
                                            ThemeMode.Light -> if (isSelected) R.drawable.ic_light else R.drawable.ic_sun_outline
                                            ThemeMode.Dark -> if (isSelected) R.drawable.ic_dark else R.drawable.ic_night_outline
                                            ThemeMode.Auto -> if (isSelected) R.drawable.ic_auto_filled else R.drawable.ic_auto
                                        }
                                        val titleResId = when (mode) {
                                            ThemeMode.Light -> R.string.light_mode
                                            ThemeMode.Dark -> R.string.dark_mode
                                            ThemeMode.Auto -> R.string.adaptive_mode
                                        }
                                        val label = context.getString(titleResId)

                                        ToggleButton(
                                            checked = isSelected,
                                            onCheckedChange = {
                                                haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                                                viewModel.toggleThemeMode(mode)
                                            },
                                            shapes = when (index) {
                                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                                options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                            },
                                            contentPadding = PaddingValues(
                                                horizontal = 16.dp,
                                                vertical = 12.dp
                                            )
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = iconResId),
                                                    contentDescription = null
                                                )
                                                AnimatedVisibility(
                                                    visible = isSelected,
                                                    enter = expandHorizontally() + fadeIn(),
                                                    exit = shrinkHorizontally() + fadeOut()
                                                ) {
                                                    Row {
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = label,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    },
                    {
                        MaterialListItem(
                            title = stringResource(R.string.app_language),
                            subtitle = stringResource(R.string.app_language_tip),
                            trailingContent = {
                                LanguagePicker(
                                    selected = AppFlags.appLanguage.value,
                                    onSelect = {
                                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                        viewModel.toggleAppLanguage(it)
                                    }
                                )
                            }
                        )
                    },
                    {
                        MaterialListItem(
                            title = stringResource(R.string.dynamic_color),
                            subtitle = stringResource(R.string.dynamic_color_tip),
                            trailingContent = {
                                Switch(
                                    checked = AppFlags.dynamicColor.value,
                                    onCheckedChange = {
                                        haptics.performHapticFeedback(
                                            HapticFeedbackType.Confirm
                                        )
                                        viewModel.toggleDynamic(it)
                                    }
                                )
                            },
                            onClick = {
                                viewModel.toggleDynamic(!AppFlags.dynamicColor.value)
                            },
                            longClickEqualToClick = true
                        )
                        AnimatedVisibility(
                            visible = !AppFlags.dynamicColor.value
                        ) {
                            Column {
                                Spacer(
                                    modifier = Modifier.height(3.dp)
                                )
                                MaterialListItem(
                                    title = stringResource(R.string.theme_color),
                                    subtitle = stringResource(R.string.theme_color_tip),
                                    additionalContent = {
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),

                                            ) {
                                            val colors = listOf(
                                                0xFF6750A4,
                                                0xFF4A6CF7,
                                                0xFF1A237E,
                                                0xFF8B5CF6,
                                                0xFF9558B2,
                                                0xFF1B6EF3,
                                                0xFF0277BD,
                                                0xFF06B6D4,
                                                0xFF006B5E,
                                                0xFF00BFA5,
                                                0xFF52B788,
                                                0xFF2E7D32,
                                                0xFF10B981,
                                                0xFF15803D,
                                                0xFFCAF543,
                                                0xFFE0A422,
                                                0xFFB23C17,
                                                0xFFE65100,
                                                0xFF8D6E63,
                                                0xFFB33B15,
                                                0xFFEC4899,
                                                0xFFAD1457,
                                                0xFFF43F5E,
                                                0xFF6B7280,
                                                0xFF455A64,
                                                0xFF7F6289
                                            )
                                            colors.forEachIndexed { _, colorInt ->
                                                item(colorInt) {
                                                    val colorScheme = dynamicColorScheme(
                                                        seedColor = Color(colorInt),
                                                        isDark = when (AppFlags.themeMode.value) {
                                                            ThemeMode.Dark -> true
                                                            ThemeMode.Light -> false
                                                            else -> isSystemInDarkTheme()
                                                        }
                                                    )
                                                    Button(
                                                        onClick = {
                                                            haptics.performHapticFeedback(
                                                                HapticFeedbackType.Confirm
                                                            )
                                                            viewModel.toggleThemeColor(
                                                                colorInt
                                                            )
                                                        },
                                                        modifier = Modifier.size(28.dp),
                                                        shape = CircleShape,
                                                        contentPadding = PaddingValues(0.dp),
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = colorScheme.primary,
                                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                                        ),
                                                        content = {
                                                            AnimatedVisibility(
                                                                visible = AppFlags.seedColor.longValue == colorInt,
                                                                enter = fadeIn() + scaleIn(),
                                                                exit = fadeOut() + scaleOut()
                                                            ) {
                                                                Icon(
                                                                    painter = painterResource(R.drawable.ic_check),
                                                                    contentDescription = null
                                                                )
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                )
                                Spacer(
                                    modifier = Modifier.height(3.dp)
                                )
                                MaterialListItem(
                                    title = stringResource(R.string.palette_style),
                                    subtitle = stringResource(R.string.palette_style_tip),
                                    trailingContent = {
                                        PaletteStylePicker(
                                            selectedStyle = AppFlags.paletteStyle.value,
                                            onSelect = {
                                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                                viewModel.togglePaletteStyle(it)
                                            }
                                        )
                                    }
                                )
                            }
                        }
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
                            title = stringResource(R.string.acknowledgements_list),
                            subtitle = stringResource(R.string.acknowledgements_tip),
                            onClick = openAcknowledgementsScreen,
                            longClickEqualToClick = true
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
                    paddingValues.calculateBottomPadding() + 24.dp
                )
            )
        }
    }

    if (showKeyboardShortcuts) {
        AlertDialog(
            onDismissRequest = { showKeyboardShortcuts = false },
            title = { Text(stringResource(R.string.keyboard_shortcuts_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KEYBOARD_SHORTCUTS.forEach { ShortcutRow(it) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    showKeyboardShortcuts = false
                }) { Text(stringResource(R.string.confirm)) }
            }
        )
    }
}

private data class ShortcutItem(val desc: Int, val keys: List<String>)

private val KEYBOARD_SHORTCUTS = listOf(
    ShortcutItem(R.string.shortcut_hex_input, listOf("0–9", "A–F")),
    ShortcutItem(R.string.shortcut_move_cursor, listOf("←", "→", "↑", "↓")),
    ShortcutItem(R.string.shortcut_extend_selection, listOf("Shift", "Arrow")),
    ShortcutItem(R.string.shortcut_select_all, listOf("Ctrl", "A")),
    ShortcutItem(R.string.shortcut_backspace, listOf("Backspace")),
    ShortcutItem(R.string.shortcut_delete, listOf("Delete")),
    ShortcutItem(R.string.shortcut_undo, listOf("Ctrl", "Z")),
    ShortcutItem(R.string.shortcut_redo, listOf("Ctrl", "Y")),
    ShortcutItem(R.string.insert_behind, listOf("Ctrl", "I")),
    ShortcutItem(R.string.insert_front, listOf("Ctrl", "Shift", "I")),
    ShortcutItem(R.string.shortcut_save_as, listOf("Ctrl", "S")),
    ShortcutItem(R.string.shortcut_zero_fill, listOf("Ctrl", "0")),
    ShortcutItem(R.string.shortcut_search, listOf("Ctrl", "F")),
    ShortcutItem(R.string.shortcut_copy, listOf("Ctrl", "C")),
    ShortcutItem(R.string.shortcut_paste, listOf("Ctrl", "V")),
    ShortcutItem(R.string.shortcut_goto, listOf("Ctrl", "G")),
    ShortcutItem(R.string.shortcut_quick_select, listOf("Ctrl", "Q")),
    ShortcutItem(R.string.shortcut_structure, listOf("Ctrl", "T")),
    ShortcutItem(R.string.shortcut_statistics, listOf("Ctrl", "R"))
)

@Composable
private fun ShortcutRow(item: ShortcutItem) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(item.desc),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            modifier = Modifier.padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item.keys.forEach { KeyChip(it) }
        }
    }
}

@Composable
private fun KeyChip(key: String) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .clip(
                RoundedCornerShape(6.dp)
            )
            .clickable(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                }
            )
    ) {
        Text(
            text = key,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
fun MaterialListItem(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null,
    additionalContent: @Composable (() -> Unit)? = null,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    longClickEqualToClick: Boolean = false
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
                if (longClickEqualToClick) onClick()
                else onLongClick()
            },
            shapes = ListItemDefaults.shapes(
                shape = RoundedCornerShape(4.dp),
                pressedShape = RoundedCornerShape(12.dp)
            ),
            trailingContent = trailingContent,
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            supportingContent = {
                Column {
                    subtitle?.let {
                        Text(
                            text = it
                        )
                    }
                    additionalContent?.let {
                        Spacer(
                            modifier = Modifier.height(6.dp)
                        )
                        it()
                    }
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
fun getAppVersionName(): String {
    val context = LocalContext.current
    val unknown = stringResource(R.string.unknown_value)
    return try {
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        packageInfo.versionName ?: unknown
    } catch (_: PackageManager.NameNotFoundException) {
        unknown
    }
}

private val PaletteStyles = listOf(
    PaletteStyle.TonalSpot, PaletteStyle.Neutral, PaletteStyle.Vibrant,
    PaletteStyle.Expressive, PaletteStyle.Rainbow, PaletteStyle.FruitSalad,
    PaletteStyle.Monochrome, PaletteStyle.Fidelity, PaletteStyle.Content
)

@Composable
private fun PaletteStylePicker(selectedStyle: PaletteStyle, onSelect: (PaletteStyle) -> Unit) {
    DragToOpenMenu(
        items = PaletteStyles,
        onItemSelected = { style -> onSelect(style) },
        modifier = Modifier.clip(CircleShape),
        triggerContent = {
            Row(
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedStyle.toStyleKey(),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    painterResource(R.drawable.baseline_keyboard_arrow_down_24),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        itemContent = { style, _ ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = style.toStyleKey(),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                if (style == selectedStyle) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null
                    )
                }
            }
        }
    )
}

@Composable
private fun LanguagePicker(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    val systemLabel = stringResource(R.string.adaptive_mode)
    fun labelOf(language: AppLanguage): String =
        if (language == AppLanguage.System) systemLabel else language.nativeName

    DragToOpenMenu(
        items = AppLanguage.entries,
        onItemSelected = { language -> onSelect(language) },
        modifier = Modifier.clip(CircleShape),
        triggerContent = {
            Row(
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = labelOf(selected),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    painterResource(R.drawable.baseline_keyboard_arrow_down_24),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        itemContent = { language, _ ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = labelOf(language),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                if (language == selected) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null
                    )
                }
            }
        }
    )
}
