package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.BatteryIndicatorStyle
import com.example.data.IndicatorColorSettings
import com.example.data.IndicatorPaletteColors
import com.example.data.IndicatorPalettePreset
import com.example.data.SignalIndicatorStyle
import com.example.data.indicatorColorForPercent
import kotlin.math.roundToInt
import com.example.ui.theme.BatteryHighGreen
import com.example.ui.theme.BatteryLowRed
import com.example.ui.theme.BatteryMediumYellow
import com.example.ui.theme.DimTrack
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack

private val CustomSwatchesRow1 = listOf(
    PureWhite,
    Color(0xFFA1A1AA),
    Color(0xFF52525B),
    BatteryHighGreen,
    Color(0xFFA3E635),
    Color(0xFF2DD4BF),
    Color(0xFF38BDF8),
)

private val CustomSwatchesRow2 = listOf(
    Color(0xFF3B82F6),
    Color(0xFFA855F7),
    Color(0xFFEC4899),
    BatteryLowRed,
    Color(0xFFB91C1C),
    Color(0xFFFB923C),
    BatteryMediumYellow,
)

@Composable
internal fun IndicatorColorsDialog(
    settings: IndicatorColorSettings,
    realBatteryPercent: Int = 100,
    previewPercentOverride: Int? = null,
    onPreviewPercentChange: (Int?, Boolean) -> Unit = { _, _ -> },
    realWifiPercent: Int = 100,
    wifiPreviewPercentOverride: Int? = null,
    onWifiPreviewPercentChange: (Int?, Boolean) -> Unit = { _, _ -> },
    realMobilePercent: Int = 100,
    mobilePreviewPercentOverride: Int? = null,
    onMobilePreviewPercentChange: (Int?, Boolean) -> Unit = { _, _ -> },
    fontFamily: FontFamily = FontFamily.Default,
    isMonospace: Boolean = false,
    fontColor: Color = PureWhite,
    onSelectPreset: (IndicatorPalettePreset) -> Unit,
    onUpdateCustomColors: (IndicatorPaletteColors, Boolean) -> Unit,
    onResetToClassic: () -> Unit,
    onSelectBatteryStyle: (BatteryIndicatorStyle) -> Unit = {},
    onSelectWifiStyle: (SignalIndicatorStyle) -> Unit = {},
    onSelectMobileSignalStyle: (SignalIndicatorStyle) -> Unit = {},
    onDismiss: () -> Unit,
) {
    var editingSlot by remember { mutableIntStateOf(0) } // 0 = high, 1 = medium, 2 = low
    val activeColors = settings.activeColors
    val initialBatteryPreview = remember { realBatteryPercent.coerceIn(0, 100) }
    val initialWifiPreview = remember { realWifiPercent.coerceIn(0, 100) }
    val initialMobilePreview = remember { realMobilePercent.coerceIn(0, 100) }
    val effectivePreviewPercent = (
        previewPercentOverride ?: settings.batteryPreviewPercent ?: initialBatteryPreview
        ).coerceIn(0, 100)
    val effectiveWifiPreviewPercent = (
        wifiPreviewPercentOverride ?: settings.wifiPreviewPercent ?: initialWifiPreview
        ).coerceIn(0, 100)
    val effectiveMobilePreviewPercent = (
        mobilePreviewPercentOverride ?: settings.mobilePreviewPercent ?: initialMobilePreview
        ).coerceIn(0, 100)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag("indicator_colors_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.indicator_colors_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("indicator_colors_dialog_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("indicator_colors_dialog_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_dialog),
                        tint = SoftWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                BatteryStyleSelectionSection(
                    selectedStyle = settings.batteryStyle,
                    previewPercent = effectivePreviewPercent,
                    palette = activeColors,
                    fontFamily = fontFamily,
                    isMonospace = isMonospace,
                    fontColor = fontColor,
                    onPreviewPercentChange = onPreviewPercentChange,
                    onSelectStyle = onSelectBatteryStyle,
                )

                Spacer(modifier = Modifier.height(14.dp))

                SignalStyleSelectionSection(
                    selectedWifiStyle = settings.wifiStyle,
                    selectedMobileStyle = settings.mobileSignalStyle,
                    wifiPreviewPercent = effectiveWifiPreviewPercent,
                    mobilePreviewPercent = effectiveMobilePreviewPercent,
                    palette = activeColors,
                    onWifiPreviewPercentChange = onWifiPreviewPercentChange,
                    onMobilePreviewPercentChange = onMobilePreviewPercentChange,
                    onSelectWifiStyle = onSelectWifiStyle,
                    onSelectMobileStyle = onSelectMobileSignalStyle,
                )

                Spacer(modifier = Modifier.height(14.dp))

                IndicatorPalettePreviewCard(
                    palette = activeColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("indicator_preview_card"),
                )

                Spacer(modifier = Modifier.height(12.dp))

                IndicatorPalettePreset.entries.forEach { preset ->
                    val isSelected = settings.selectedPreset == preset
                    val displayColors = if (preset == IndicatorPalettePreset.CUSTOM) {
                        settings.customColors
                    } else {
                        preset.colors
                    }
                    PalettePresetRow(
                        title = presetTitle(preset),
                        colors = displayColors,
                        selected = isSelected,
                        onClick = { onSelectPreset(preset) },
                        testTag = "indicator_palette_${preset.id}",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (settings.selectedPreset == IndicatorPalettePreset.CUSTOM) {
                    Spacer(modifier = Modifier.height(4.dp))
                    CustomIndicatorColorsEditor(
                        colors = settings.customColors,
                        editingSlot = editingSlot,
                        onSelectSlot = { editingSlot = it },
                        onColorPicked = { pickedColor, persistNow ->
                            val updated = when (editingSlot) {
                                0 -> settings.customColors.copy(high = pickedColor)
                                1 -> settings.customColors.copy(medium = pickedColor)
                                else -> settings.customColors.copy(low = pickedColor)
                            }
                            onUpdateCustomColors(updated, persistNow)
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                } else {
                    Spacer(modifier = Modifier.height(4.dp))
                }

                val canReset = settings.selectedPreset != IndicatorPalettePreset.CLASSIC
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianSurface)
                        .border(
                            width = 1.dp,
                            color = if (canReset) HairlineBorder else HairlineBorder.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .holdToActivate(
                            enabled = canReset,
                            shape = RoundedCornerShape(12.dp),
                            onActivate = onResetToClassic,
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("indicator_reset_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.indicator_colors_reset),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (canReset) SoftWhite else MutedSilver.copy(alpha = 0.45f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BatteryStyleQuickDialog(
    settings: IndicatorColorSettings,
    realBatteryPercent: Int = 100,
    previewPercentOverride: Int? = null,
    onPreviewPercentChange: (Int?, Boolean) -> Unit = { _, _ -> },
    fontFamily: FontFamily = FontFamily.Default,
    isMonospace: Boolean = false,
    fontColor: Color = PureWhite,
    onSelectBatteryStyle: (BatteryIndicatorStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeColors = settings.activeColors
    val initialBatteryPreview = remember { realBatteryPercent.coerceIn(0, 100) }
    val effectivePreviewPercent = (
        previewPercentOverride ?: settings.batteryPreviewPercent ?: initialBatteryPreview
        ).coerceIn(0, 100)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag("battery_quick_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.battery_quick_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("battery_quick_dialog_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("battery_quick_dialog_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_dialog),
                        tint = SoftWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                BatteryStyleSelectionSection(
                    selectedStyle = settings.batteryStyle,
                    previewPercent = effectivePreviewPercent,
                    palette = activeColors,
                    fontFamily = fontFamily,
                    isMonospace = isMonospace,
                    fontColor = fontColor,
                    onPreviewPercentChange = onPreviewPercentChange,
                    onSelectStyle = onSelectBatteryStyle,
                    showHeader = false,
                )
            }
        }
    }
}

@Composable
internal fun SignalStyleQuickDialog(
    settings: IndicatorColorSettings,
    realWifiPercent: Int = 100,
    wifiPreviewPercentOverride: Int? = null,
    onWifiPreviewPercentChange: (Int?, Boolean) -> Unit = { _, _ -> },
    realMobilePercent: Int = 100,
    mobilePreviewPercentOverride: Int? = null,
    onMobilePreviewPercentChange: (Int?, Boolean) -> Unit = { _, _ -> },
    onSelectWifiStyle: (SignalIndicatorStyle) -> Unit,
    onSelectMobileSignalStyle: (SignalIndicatorStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeColors = settings.activeColors
    val initialWifiPreview = remember { realWifiPercent.coerceIn(0, 100) }
    val initialMobilePreview = remember { realMobilePercent.coerceIn(0, 100) }
    val effectiveWifiPreviewPercent = (
        wifiPreviewPercentOverride ?: settings.wifiPreviewPercent ?: initialWifiPreview
        ).coerceIn(0, 100)
    val effectiveMobilePreviewPercent = (
        mobilePreviewPercentOverride ?: settings.mobilePreviewPercent ?: initialMobilePreview
        ).coerceIn(0, 100)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag("signal_quick_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.signal_quick_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("signal_quick_dialog_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("signal_quick_dialog_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_dialog),
                        tint = SoftWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                SignalStyleSelectionSection(
                    selectedWifiStyle = settings.wifiStyle,
                    selectedMobileStyle = settings.mobileSignalStyle,
                    wifiPreviewPercent = effectiveWifiPreviewPercent,
                    mobilePreviewPercent = effectiveMobilePreviewPercent,
                    palette = activeColors,
                    onWifiPreviewPercentChange = onWifiPreviewPercentChange,
                    onMobilePreviewPercentChange = onMobilePreviewPercentChange,
                    onSelectWifiStyle = onSelectWifiStyle,
                    onSelectMobileStyle = onSelectMobileSignalStyle,
                    showHeader = false,
                )
            }
        }
    }
}

@Composable
private fun BatteryStyleSelectionSection(
    selectedStyle: BatteryIndicatorStyle,
    previewPercent: Int,
    palette: IndicatorPaletteColors,
    fontFamily: FontFamily,
    isMonospace: Boolean,
    fontColor: Color,
    onPreviewPercentChange: (Int?, Boolean) -> Unit,
    onSelectStyle: (BatteryIndicatorStyle) -> Unit,
    showHeader: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VoidBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("battery_style_section"),
    ) {
        if (showHeader) {
            Text(
                text = stringResource(R.string.battery_style_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite,
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        val rows = remember { BatteryIndicatorStyle.entries.chunked(3) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("battery_style_grid"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rows.forEach { rowStyles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowStyles.forEach { style ->
                        val isSelected = selectedStyle == style
                        BatteryStyleGridTile(
                            style = style,
                            title = batteryStyleTitle(style),
                            previewPercent = previewPercent,
                            palette = palette,
                            fontFamily = fontFamily,
                            isMonospace = isMonospace,
                            fontColor = fontColor,
                            selected = isSelected,
                            onClick = { onSelectStyle(style) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat((3 - rowStyles.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val previewLabel = stringResource(R.string.battery_preview_level_label)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = previewLabel,
                style = MaterialTheme.typography.bodySmall,
                color = SoftWhite,
            )
            Text(
                text = "$previewPercent%",
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite,
                modifier = Modifier.testTag("battery_preview_level_value"),
            )
        }
        AppTouchSlider(
            value = previewPercent.toFloat(),
            valueRange = 0f..100f,
            contentDescription = previewLabel,
            thumbColor = indicatorColorForPercent(previewPercent, palette),
            onValueChange = { raw ->
                onPreviewPercentChange(raw.roundToInt().coerceIn(0, 100), false)
            },
            onValueChangeFinished = { raw ->
                onPreviewPercentChange(raw.roundToInt().coerceIn(0, 100), true)
            },
            modifier = Modifier.testTag("battery_preview_level_slider"),
        )
    }
}

@Composable
private fun BatteryStyleGridTile(
    style: BatteryIndicatorStyle,
    title: String,
    previewPercent: Int,
    palette: IndicatorPaletteColors,
    fontFamily: FontFamily,
    isMonospace: Boolean,
    fontColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 76.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ObsidianSurfaceVariant else ObsidianSurface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) PureWhite.copy(alpha = 0.72f) else HairlineBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .holdToActivate(
                shape = RoundedCornerShape(12.dp),
                onActivate = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag("battery_style_${style.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BatteryStyledIndicator(
            style = style,
            percent = previewPercent,
            isCharging = false,
            paletteColors = palette,
            fontFamily = fontFamily,
            isMonospace = isMonospace,
            fontColor = fontColor,
            disableAnimations = true,
            isPreview = true,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) PureWhite else SoftWhite,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun batteryStyleTitle(style: BatteryIndicatorStyle): String = when (style) {
    BatteryIndicatorStyle.RING -> stringResource(R.string.battery_style_ring)
    BatteryIndicatorStyle.LIQUID_LEVEL -> stringResource(R.string.battery_style_liquid_level)
    BatteryIndicatorStyle.HORIZONTAL_BAR -> stringResource(R.string.battery_style_horizontal_bar)
    BatteryIndicatorStyle.SEGMENTS_10 -> stringResource(R.string.battery_style_segments_10)
    BatteryIndicatorStyle.VERTICAL_BAR -> stringResource(R.string.battery_style_vertical_bar)
    BatteryIndicatorStyle.DOTS_10 -> stringResource(R.string.battery_style_dots_10)
    BatteryIndicatorStyle.RAYS_20 -> stringResource(R.string.battery_style_rays_20)
    BatteryIndicatorStyle.HONEYCOMB_12 -> stringResource(R.string.battery_style_honeycomb_12)
    BatteryIndicatorStyle.LEVEL_DIGITS -> stringResource(R.string.battery_style_digits)
    BatteryIndicatorStyle.CUBE -> stringResource(R.string.battery_style_cube)
    BatteryIndicatorStyle.MOON -> stringResource(R.string.battery_style_moon)
    BatteryIndicatorStyle.VORTEX -> stringResource(R.string.battery_style_vortex)
}

@Composable
private fun SignalStyleSelectionSection(
    selectedWifiStyle: SignalIndicatorStyle,
    selectedMobileStyle: SignalIndicatorStyle,
    wifiPreviewPercent: Int,
    mobilePreviewPercent: Int,
    palette: IndicatorPaletteColors,
    onWifiPreviewPercentChange: (Int?, Boolean) -> Unit,
    onMobilePreviewPercentChange: (Int?, Boolean) -> Unit,
    onSelectWifiStyle: (SignalIndicatorStyle) -> Unit,
    onSelectMobileStyle: (SignalIndicatorStyle) -> Unit,
    showHeader: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VoidBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("signal_style_section"),
    ) {
        if (showHeader) {
            Text(
                text = stringResource(R.string.signal_style_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite,
            )

            Spacer(modifier = Modifier.height(10.dp))
        }

        SignalStyleSubsection(
            title = stringResource(R.string.signal_wifi_section_title),
            styles = SignalIndicatorStyle.wifiStyles,
            selectedStyle = selectedWifiStyle,
            previewPercent = wifiPreviewPercent,
            palette = palette,
            dimZeroPercent = false,
            onPreviewPercentChange = onWifiPreviewPercentChange,
            onSelectStyle = onSelectWifiStyle,
            sectionTag = "wifi_style_section",
            gridTag = "wifi_style_grid",
            sliderTag = "wifi_preview_level_slider",
            valueTag = "wifi_preview_level_value",
            tileTagPrefix = "wifi_style_",
        )

        HorizontalDivider(
            color = HairlineBorder,
            modifier = Modifier.padding(vertical = 12.dp),
        )

        SignalStyleSubsection(
            title = stringResource(R.string.signal_mobile_section_title),
            styles = SignalIndicatorStyle.mobileStyles,
            selectedStyle = selectedMobileStyle,
            previewPercent = mobilePreviewPercent,
            palette = palette,
            dimZeroPercent = true,
            onPreviewPercentChange = onMobilePreviewPercentChange,
            onSelectStyle = onSelectMobileStyle,
            sectionTag = "mobile_style_section",
            gridTag = "mobile_style_grid",
            sliderTag = "mobile_preview_level_slider",
            valueTag = "mobile_preview_level_value",
            tileTagPrefix = "mobile_style_",
        )
    }
}

@Composable
private fun SignalStyleSubsection(
    title: String,
    styles: List<SignalIndicatorStyle>,
    selectedStyle: SignalIndicatorStyle,
    previewPercent: Int,
    palette: IndicatorPaletteColors,
    dimZeroPercent: Boolean,
    onPreviewPercentChange: (Int?, Boolean) -> Unit,
    onSelectStyle: (SignalIndicatorStyle) -> Unit,
    sectionTag: String,
    gridTag: String,
    sliderTag: String,
    valueTag: String,
    tileTagPrefix: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(sectionTag),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = PureWhite,
        )

        Spacer(modifier = Modifier.height(8.dp))

        val rows = remember(styles) { styles.chunked(3) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(gridTag),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rows.forEach { rowStyles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowStyles.forEach { style ->
                        val isSelected = selectedStyle == style
                        SignalStyleGridTile(
                            style = style,
                            title = signalStyleTitle(style),
                            previewPercent = previewPercent,
                            palette = palette,
                            dimZeroPercent = dimZeroPercent,
                            selected = isSelected,
                            onClick = { onSelectStyle(style) },
                            tileTag = "$tileTagPrefix${style.id}",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat((3 - rowStyles.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val previewLabel = stringResource(R.string.signal_preview_level_label)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = previewLabel,
                style = MaterialTheme.typography.bodySmall,
                color = SoftWhite,
            )
            Text(
                text = "$previewPercent%",
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite,
                modifier = Modifier.testTag(valueTag),
            )
        }
        AppTouchSlider(
            value = previewPercent.toFloat(),
            valueRange = 0f..100f,
            contentDescription = "$title: $previewLabel",
            thumbColor = indicatorColorForPercent(previewPercent, palette),
            onValueChange = { raw ->
                onPreviewPercentChange(raw.roundToInt().coerceIn(0, 100), false)
            },
            onValueChangeFinished = { raw ->
                onPreviewPercentChange(raw.roundToInt().coerceIn(0, 100), true)
            },
            modifier = Modifier.testTag(sliderTag),
        )
    }
}

@Composable
private fun SignalStyleGridTile(
    style: SignalIndicatorStyle,
    title: String,
    previewPercent: Int,
    palette: IndicatorPaletteColors,
    dimZeroPercent: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    tileTag: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 68.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ObsidianSurfaceVariant else ObsidianSurface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) PureWhite.copy(alpha = 0.72f) else HairlineBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .holdToActivate(
                shape = RoundedCornerShape(12.dp),
                onActivate = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag(tileTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SignalStylePreviewThumbnail(
            style = style,
            percent = previewPercent,
            paletteColors = palette,
            dimZeroPercent = dimZeroPercent,
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) PureWhite else SoftWhite,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun signalStyleTitle(style: SignalIndicatorStyle): String = when (style) {
    SignalIndicatorStyle.CLASSIC -> stringResource(R.string.signal_style_classic)
    SignalIndicatorStyle.SEGMENTS_4 -> stringResource(R.string.signal_style_segments_4)
    SignalIndicatorStyle.STEPS -> stringResource(R.string.signal_style_steps)
    SignalIndicatorStyle.DOTS_5 -> stringResource(R.string.signal_style_dots_5)
    SignalIndicatorStyle.VERTICAL_BAR -> stringResource(R.string.signal_style_vertical_bar)
    SignalIndicatorStyle.ARCS -> stringResource(R.string.signal_style_arcs)
    SignalIndicatorStyle.SLASHES -> stringResource(R.string.signal_style_slashes)
    SignalIndicatorStyle.DIGITS -> stringResource(R.string.signal_style_digits)
    SignalIndicatorStyle.CUBE -> stringResource(R.string.signal_style_cube)
    SignalIndicatorStyle.MOON -> stringResource(R.string.signal_style_moon)
    SignalIndicatorStyle.VORTEX -> stringResource(R.string.signal_style_vortex)
    SignalIndicatorStyle.HONEYCOMB -> stringResource(R.string.signal_style_honeycomb)
}

@Composable
private fun presetTitle(preset: IndicatorPalettePreset): String = when (preset) {
    IndicatorPalettePreset.CLASSIC -> stringResource(R.string.indicator_palette_classic)
    IndicatorPalettePreset.COOL -> stringResource(R.string.indicator_palette_cool)
    IndicatorPalettePreset.NEON -> stringResource(R.string.indicator_palette_neon)
    IndicatorPalettePreset.AMBER -> stringResource(R.string.indicator_palette_amber)
    IndicatorPalettePreset.MONO -> stringResource(R.string.indicator_palette_mono)
    IndicatorPalettePreset.CUSTOM -> stringResource(R.string.indicator_palette_custom)
}

@Composable
private fun IndicatorPalettePreviewCard(
    palette: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(VoidBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PreviewLevelSample(
                label = stringResource(R.string.indicator_level_high),
                percent = 90,
                bars = 4,
                color = indicatorColorForPercent(90, palette),
                showTrafficArrows = true,
            )
            PreviewLevelSample(
                label = stringResource(R.string.indicator_level_medium),
                percent = 50,
                bars = 2,
                color = indicatorColorForPercent(50, palette),
                showTrafficArrows = false,
            )
            PreviewLevelSample(
                label = stringResource(R.string.indicator_level_low),
                percent = 15,
                bars = 1,
                color = indicatorColorForPercent(15, palette),
                showTrafficArrows = false,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.indicator_preview_caption),
            style = MaterialTheme.typography.labelSmall,
            color = MutedSilver,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PreviewLevelSample(
    label: String,
    percent: Int,
    bars: Int,
    color: Color,
    showTrafficArrows: Boolean,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Mini battery ring
            Box(
                modifier = Modifier.size(30.dp),
                contentAlignment = Alignment.Center,
            ) {
                Spacer(
                    modifier = Modifier
                        .size(30.dp)
                        .drawWithCache {
                            val strokePx = 3.dp.toPx()
                            val inset = strokePx / 2f
                            val topLeft = Offset(inset, inset)
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                            val sweep = 360f * (percent / 100f)
                            onDrawBehind {
                                drawArc(
                                    color = DimTrack,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = stroke,
                                )
                                drawArc(
                                    color = color,
                                    startAngle = -90f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = stroke,
                                )
                            }
                        },
                )
                Text(
                    text = "$percent",
                    style = MaterialTheme.typography.labelSmall,
                    color = PureWhite,
                )
            }

            // Mini cellular bars + optional active traffic arrows
            Spacer(
                modifier = Modifier
                    .width(if (showTrafficArrows) 30.dp else 16.dp)
                    .height(14.dp)
                    .drawWithCache {
                        val barAreaW = 14.dp.toPx()
                        val gap = 1.5.dp.toPx()
                        val barW = (barAreaW - gap * 3f) / 4f
                        val corner = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                        val barTopLefts = Array(4) { i ->
                            val hFrac = (i + 1) / 4f
                            val barH = size.height * (0.3f + 0.7f * hFrac)
                            Offset(i * (barW + gap), size.height - barH)
                        }
                        val barSizes = Array(4) { i ->
                            val hFrac = (i + 1) / 4f
                            Size(barW, size.height * (0.3f + 0.7f * hFrac))
                        }

                        val startX = 18.dp.toPx()
                        val arrowW = 11.dp.toPx()
                        val strokePx = 1.5.dp.toPx()
                        val stroke = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        val upX = startX + arrowW * 0.28f
                        val downX = startX + arrowW * 0.72f
                        val upStart = Offset(upX, size.height * 0.85f)
                        val upEnd = Offset(upX, size.height * 0.15f)
                        val downStart = Offset(downX, size.height * 0.15f)
                        val downEnd = Offset(downX, size.height * 0.85f)
                        val upHead = if (showTrafficArrows) {
                            Path().apply {
                                moveTo(startX + arrowW * 0.08f, size.height * 0.36f)
                                lineTo(upX, size.height * 0.15f)
                                lineTo(startX + arrowW * 0.48f, size.height * 0.36f)
                            }
                        } else {
                            null
                        }
                        val downHead = if (showTrafficArrows) {
                            Path().apply {
                                moveTo(startX + arrowW * 0.52f, size.height * 0.64f)
                                lineTo(downX, size.height * 0.85f)
                                lineTo(startX + arrowW * 0.92f, size.height * 0.64f)
                            }
                        } else {
                            null
                        }

                        onDrawBehind {
                            for (i in 0 until 4) {
                                drawRoundRect(
                                    color = if (i < bars) color else DimTrack,
                                    topLeft = barTopLefts[i],
                                    size = barSizes[i],
                                    cornerRadius = corner,
                                )
                            }
                            if (showTrafficArrows && upHead != null && downHead != null) {
                                drawLine(
                                    color = color,
                                    start = upStart,
                                    end = upEnd,
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round,
                                )
                                drawPath(path = upHead, color = color, style = stroke)
                                drawLine(
                                    color = color,
                                    start = downStart,
                                    end = downEnd,
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round,
                                )
                                drawPath(path = downHead, color = color, style = stroke)
                            }
                        }
                    },
            )
        }

        // Mini Wi-Fi bar
        Spacer(
            modifier = Modifier
                .width(56.dp)
                .height(4.dp)
                .drawWithCache {
                    val r = size.height / 2f
                    val trackCorner = CornerRadius(r, r)
                    val fillW = size.width * (percent / 100f)
                    val fillSize = Size(fillW, size.height)
                    val fillR = minOf(r, fillW / 2f)
                    val fillCorner = CornerRadius(fillR, fillR)
                    onDrawBehind {
                        drawRoundRect(
                            color = DimTrack,
                            size = size,
                            cornerRadius = trackCorner,
                        )
                        drawRoundRect(
                            color = color,
                            size = fillSize,
                            cornerRadius = fillCorner,
                        )
                    }
                },
        )

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SoftWhite,
        )
    }
}

@Composable
private fun PalettePresetRow(
    title: String,
    colors: IndicatorPaletteColors,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ObsidianSurfaceVariant else VoidBlack.copy(alpha = 0.5f))
            .border(
                width = 1.dp,
                color = if (selected) PureWhite.copy(alpha = 0.55f) else HairlineBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .holdToActivate(
                shape = RoundedCornerShape(12.dp),
                onActivate = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (selected) 2.dp else 1.5.dp,
                        color = if (selected) PureWhite else MutedSilver,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) PureWhite else SoftWhite,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ColorDot(color = colors.high, sizeDp = 14)
            ColorDot(color = colors.medium, sizeDp = 14)
            ColorDot(color = colors.low, sizeDp = 14)
        }
    }
}

@Composable
private fun ColorDot(
    color: Color,
    sizeDp: Int,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, PureWhite.copy(alpha = 0.25f), CircleShape),
    )
}

@Composable
private fun CustomIndicatorColorsEditor(
    colors: IndicatorPaletteColors,
    editingSlot: Int,
    onSelectSlot: (Int) -> Unit,
    onColorPicked: (Color, Boolean) -> Unit,
) {
    val activeSlotColor = when (editingSlot) {
        0 -> colors.high
        1 -> colors.medium
        else -> colors.low
    }
    var lastEmittedSlot by remember { mutableIntStateOf(editingSlot) }
    var lastEmittedSlotArgb by remember { mutableIntStateOf(activeSlotColor.toArgb()) }
    var editedHue by remember {
        mutableFloatStateOf(
            FloatArray(3).let { hsv ->
                android.graphics.Color.colorToHSV(activeSlotColor.toArgb(), hsv)
                hsv[0].coerceIn(0f, 360f)
            },
        )
    }

    val currentSlotArgb = activeSlotColor.toArgb()
    if (editingSlot != lastEmittedSlot || currentSlotArgb != lastEmittedSlotArgb) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(currentSlotArgb, hsv)
        editedHue = hsv[0].coerceIn(0f, 360f)
        lastEmittedSlot = editingSlot
        lastEmittedSlotArgb = currentSlotArgb
    }
    val hueValue = editedHue

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VoidBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("indicator_custom_editor"),
    ) {
        // 3 level slot tabs: Полный / Средний / Низкий
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CustomSlotChip(
                label = stringResource(R.string.indicator_level_high),
                color = colors.high,
                selected = editingSlot == 0,
                onClick = { onSelectSlot(0) },
                testTag = "custom_slot_high",
                modifier = Modifier.weight(1f),
            )
            CustomSlotChip(
                label = stringResource(R.string.indicator_level_medium),
                color = colors.medium,
                selected = editingSlot == 1,
                onClick = { onSelectSlot(1) },
                testTag = "custom_slot_medium",
                modifier = Modifier.weight(1f),
            )
            CustomSlotChip(
                label = stringResource(R.string.indicator_level_low),
                color = colors.low,
                selected = editingSlot == 2,
                onClick = { onSelectSlot(2) },
                testTag = "custom_slot_low",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Curated swatches in two clean 7-column rounded-square rows
        ColorSwatchRow(
            swatches = CustomSwatchesRow1,
            selectedColor = activeSlotColor,
            rowOffset = 0,
            tagPrefix = "custom_swatch_",
            onSelect = { color -> onColorPicked(color, true) },
        )
        Spacer(modifier = Modifier.height(6.dp))
        ColorSwatchRow(
            swatches = CustomSwatchesRow2,
            selectedColor = activeSlotColor,
            rowOffset = CustomSwatchesRow1.size,
            tagPrefix = "custom_swatch_",
            onSelect = { color -> onColorPicked(color, true) },
        )

        Spacer(modifier = Modifier.height(10.dp))

        val hueLabel = stringResource(R.string.indicator_custom_hue)
        Text(
            text = hueLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MutedSilver,
        )
        Spacer(modifier = Modifier.height(2.dp))
        val hueBrush = remember {
            Brush.horizontalGradient(
                listOf(
                    Color(0xFFFF0000),
                    Color(0xFFFFFF00),
                    Color(0xFF00FF00),
                    Color(0xFF00FFFF),
                    Color(0xFF0000FF),
                    Color(0xFFFF00FF),
                    Color(0xFFFF0000),
                ),
            )
        }
        val hueThumbColor = remember(hueValue) {
            Color.hsv(hue = hueValue.coerceIn(0f, 357f), saturation = 0.90f, value = 0.96f)
        }
        fun emitCustomHue(newHue: Float, persistNow: Boolean) {
            val coercedHue = newHue.coerceIn(0f, 360f)
            editedHue = coercedHue
            val picked = Color.hsv(hue = coercedHue.coerceIn(0f, 357f), saturation = 0.90f, value = 0.96f)
            lastEmittedSlot = editingSlot
            lastEmittedSlotArgb = picked.toArgb()
            onColorPicked(picked, persistNow)
        }
        ColorGradientSlider(
            value = hueValue.coerceIn(0f, 360f),
            valueRange = 0f..360f,
            gradientBrush = hueBrush,
            thumbColor = hueThumbColor,
            contentDescription = hueLabel,
            onValueChange = { newHue -> emitCustomHue(newHue, persistNow = false) },
            onValueChangeFinished = { finalHue -> emitCustomHue(finalHue, persistNow = true) },
            modifier = Modifier.testTag("custom_hue_slider"),
        )
    }
}

@Composable
private fun CustomSlotChip(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ObsidianSurfaceVariant else ObsidianSurface)
            .border(
                width = 1.dp,
                color = if (selected) PureWhite.copy(alpha = 0.65f) else HairlineBorder,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        ColorDot(color = color, sizeDp = 12)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) PureWhite else SoftWhite,
            textAlign = TextAlign.Center,
        )
    }
}


