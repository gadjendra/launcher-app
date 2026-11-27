package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DEFAULT_TEXT_STYLE_STRENGTH
import com.example.data.LauncherFontCategory
import com.example.data.LauncherFontOption
import com.example.data.LauncherFontSettings
import com.example.data.LauncherTextStyle
import com.example.data.MAX_ALPHABET_TEXT_SIZE_SP
import com.example.data.MAX_ALPHABET_TOUCH_WIDTH_DP
import com.example.data.MAX_TEXT_STYLE_STRENGTH
import com.example.data.MIN_ALPHABET_TEXT_SIZE_SP
import com.example.data.MIN_ALPHABET_TOUCH_WIDTH_DP
import com.example.data.MIN_TEXT_STYLE_STRENGTH
import com.example.ui.theme.BatteryHighGreen
import com.example.ui.theme.BatteryLowRed
import com.example.ui.theme.BatteryMediumYellow
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack

private val FontColorSwatchesRow1 = listOf(
    PureWhite,
    Color(0xFFFEF3C7),
    Color(0xFFE0F2FE),
    Color(0xFFA1A1AA),
    BatteryHighGreen,
    Color(0xFFA3E635),
    Color(0xFF2DD4BF),
)

private val FontColorSwatchesRow2 = listOf(
    Color(0xFF38BDF8),
    Color(0xFF3B82F6),
    Color(0xFFA855F7),
    Color(0xFFEC4899),
    BatteryLowRed,
    Color(0xFFFB923C),
    BatteryMediumYellow,
)

internal const val MIN_FONT_COLOR_BRIGHTNESS = 0.20f

@Composable
internal fun FontSettingsDialog(
    settings: LauncherFontSettings,
    onSelectFont: (LauncherFontOption) -> Unit,
    onUpdateFontColor: (Color, Boolean) -> Unit,
    onSelectTextStyle: (LauncherTextStyle) -> Unit = {},
    onUpdateTextStyleStrength: (Float, Boolean) -> Unit = { _, _ -> },
    onReset: () -> Unit,
    onUpdateAlphabetSettings: (Float?, Float?, Boolean) -> Unit = { _, _, _ -> },
    onResetAlphabet: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val strictFonts = remember {
        LauncherFontOption.entries.filter { it.category == LauncherFontCategory.STRICT }
    }
    val consoleFonts = remember {
        LauncherFontOption.entries.filter { it.category == LauncherFontCategory.CONSOLE }
    }

    val initialHsv = remember {
        FloatArray(3).also { out ->
            android.graphics.Color.colorToHSV(settings.fontColor.toArgb(), out)
        }
    }
    var editedHue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
    var editedSat by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0f, 1f)) }
    var editedBrightness by remember {
        mutableFloatStateOf(initialHsv[2].coerceIn(MIN_FONT_COLOR_BRIGHTNESS, 1f))
    }
    var lastEmittedColorArgb by remember { mutableIntStateOf(settings.fontColor.toArgb()) }

    val externalArgb = settings.fontColor.toArgb()
    if (externalArgb != lastEmittedColorArgb) {
        val nextHsv = FloatArray(3)
        android.graphics.Color.colorToHSV(externalArgb, nextHsv)
        editedHue = nextHsv[0].coerceIn(0f, 360f)
        editedSat = nextHsv[1].coerceIn(0f, 1f)
        editedBrightness = nextHsv[2].coerceIn(MIN_FONT_COLOR_BRIGHTNESS, 1f)
        lastEmittedColorArgb = externalArgb
    }
    val currentHue = editedHue
    val currentSat = editedSat
    val currentBrightness = editedBrightness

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
                .testTag("font_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.font_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("font_dialog_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("font_dialog_close"),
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
            FontPreviewCard(
                settings = settings,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("font_preview_card"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            FontOptionChip(
                option = LauncherFontOption.DEFAULT,
                selected = settings.fontOption == LauncherFontOption.DEFAULT,
                onClick = { onSelectFont(LauncherFontOption.DEFAULT) },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.font_category_strict),
                style = MaterialTheme.typography.labelMedium,
                color = MutedSilver,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FontOptionGrid(
                options = strictFonts,
                selectedOption = settings.fontOption,
                onSelect = onSelectFont,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.font_category_console),
                style = MaterialTheme.typography.labelMedium,
                color = MutedSilver,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FontOptionGrid(
                options = consoleFonts,
                selectedOption = settings.fontOption,
                onSelect = onSelectFont,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VoidBlack)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.font_color_section),
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftWhite,
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(settings.fontColor)
                            .border(1.dp, PureWhite.copy(alpha = 0.35f), CircleShape),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                ColorSwatchRow(
                    swatches = FontColorSwatchesRow1,
                    selectedColor = settings.fontColor,
                    rowOffset = 0,
                    tagPrefix = "font_color_swatch_",
                    onSelect = { color ->
                        onUpdateFontColor(color, true)
                    },
                )
                Spacer(modifier = Modifier.height(6.dp))
                ColorSwatchRow(
                    swatches = FontColorSwatchesRow2,
                    selectedColor = settings.fontColor,
                    rowOffset = FontColorSwatchesRow1.size,
                    tagPrefix = "font_color_swatch_",
                    onSelect = { color ->
                        onUpdateFontColor(color, true)
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))

                val hueLabel = stringResource(R.string.font_color_hue)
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
                val hueThumbColor = remember(currentHue, currentSat) {
                    Color.hsv(
                        hue = currentHue.coerceIn(0f, 357f),
                        saturation = if (currentSat < 0.15f) 0.90f else currentSat,
                        value = 0.96f,
                    )
                }
                fun emitHue(newHue: Float, persistNow: Boolean) {
                    val coercedHue = newHue.coerceIn(0f, 360f)
                    val nextSat = if (editedSat < 0.15f) 0.85f else editedSat
                    editedHue = coercedHue
                    editedSat = nextSat
                    val picked = Color.hsv(
                        hue = coercedHue.coerceIn(0f, 357f),
                        saturation = nextSat,
                        value = editedBrightness,
                    )
                    lastEmittedColorArgb = picked.toArgb()
                    onUpdateFontColor(picked, persistNow)
                }
                ColorGradientSlider(
                    value = currentHue,
                    valueRange = 0f..360f,
                    gradientBrush = hueBrush,
                    thumbColor = hueThumbColor,
                    contentDescription = hueLabel,
                    onValueChange = { newHue -> emitHue(newHue, persistNow = false) },
                    onValueChangeFinished = { finalHue -> emitHue(finalHue, persistNow = true) },
                    modifier = Modifier.testTag("font_hue_slider"),
                )

                Spacer(modifier = Modifier.height(4.dp))

                val brightnessLabel = stringResource(R.string.font_color_brightness)
                Text(
                    text = brightnessLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSilver,
                )
                Spacer(modifier = Modifier.height(2.dp))
                val fullBrightnessPreview = remember(currentHue, currentSat) {
                    Color.hsv(
                        hue = currentHue.coerceIn(0f, 357f),
                        saturation = currentSat,
                        value = 1f,
                    )
                }
                val minBrightnessPreview = remember(currentHue, currentSat) {
                    Color.hsv(
                        hue = currentHue.coerceIn(0f, 357f),
                        saturation = currentSat,
                        value = MIN_FONT_COLOR_BRIGHTNESS,
                    )
                }
                val brightnessBrush = remember(minBrightnessPreview, fullBrightnessPreview) {
                    Brush.horizontalGradient(
                        listOf(minBrightnessPreview, fullBrightnessPreview),
                    )
                }
                fun emitBrightness(newBrightness: Float, persistNow: Boolean) {
                    val coercedBrightness = newBrightness.coerceIn(MIN_FONT_COLOR_BRIGHTNESS, 1f)
                    editedBrightness = coercedBrightness
                    val picked = Color.hsv(
                        hue = editedHue.coerceIn(0f, 357f),
                        saturation = editedSat,
                        value = coercedBrightness,
                    )
                    lastEmittedColorArgb = picked.toArgb()
                    onUpdateFontColor(picked, persistNow)
                }
                ColorGradientSlider(
                    value = currentBrightness,
                    valueRange = MIN_FONT_COLOR_BRIGHTNESS..1f,
                    gradientBrush = brightnessBrush,
                    thumbColor = settings.fontColor,
                    contentDescription = brightnessLabel,
                    onValueChange = { newBrightness -> emitBrightness(newBrightness, persistNow = false) },
                    onValueChangeFinished = { finalBrightness -> emitBrightness(finalBrightness, persistNow = true) },
                    modifier = Modifier.testTag("font_brightness_slider"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextStyleEffectSection(
                selectedStyle = settings.textStyle,
                strength = settings.textStyleStrength,
                onSelectStyle = onSelectTextStyle,
                onStrengthChange = onUpdateTextStyleStrength,
            )

            Spacer(modifier = Modifier.height(10.dp))

            val canReset = !settings.isDefault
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
                    .clickable(enabled = canReset, onClick = onReset)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("font_reset_button"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.font_reset),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (canReset) SoftWhite else MutedSilver.copy(alpha = 0.45f),
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            AlphabetSettingsSection(
                settings = settings,
                onUpdateAlphabetSettings = onUpdateAlphabetSettings,
                onResetAlphabet = onResetAlphabet,
            )
            }
        }
    }
}

@Composable
private fun AlphabetSettingsSection(
    settings: LauncherFontSettings,
    onUpdateAlphabetSettings: (Float?, Float?, Boolean) -> Unit,
    onResetAlphabet: () -> Unit,
) {
    val onLetterSizeChange = remember(onUpdateAlphabetSettings) {
        { newSize: Float -> onUpdateAlphabetSettings(newSize, null, false) }
    }
    val onLetterSizeFinish = remember(onUpdateAlphabetSettings) {
        { finalSize: Float -> onUpdateAlphabetSettings(finalSize, null, true) }
    }
    val onTouchWidthChange = remember(onUpdateAlphabetSettings) {
        { newWidth: Float -> onUpdateAlphabetSettings(null, newWidth, false) }
    }
    val onTouchWidthFinish = remember(onUpdateAlphabetSettings) {
        { finalWidth: Float -> onUpdateAlphabetSettings(null, finalWidth, true) }
    }

    val letterSizeValueText = remember(settings.alphabetTextSizeSp) {
        val roundedHalf = kotlin.math.round(settings.alphabetTextSizeSp * 10f) / 10f
        if (kotlin.math.abs(roundedHalf - kotlin.math.round(roundedHalf)) < 0.05f) {
            "${kotlin.math.round(roundedHalf).toInt()} sp"
        } else {
            String.format(java.util.Locale.US, "%.1f sp", roundedHalf)
        }
    }
    val touchWidthValueText = remember(settings.alphabetTouchWidthDp) {
        "${kotlin.math.round(settings.alphabetTouchWidthDp).toInt()} dp"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VoidBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("alphabet_settings_section"),
    ) {
        Text(
            text = stringResource(R.string.alphabet_section_title),
            style = MaterialTheme.typography.labelMedium,
            color = SoftWhite,
        )

        Spacer(modifier = Modifier.height(10.dp))

        val letterSizeLabel = stringResource(R.string.alphabet_letter_size_label)
        AlphabetSliderRow(
            label = letterSizeLabel,
            valueText = letterSizeValueText,
            value = settings.alphabetTextSizeSp,
            valueRange = MIN_ALPHABET_TEXT_SIZE_SP..MAX_ALPHABET_TEXT_SIZE_SP,
            onValueChange = onLetterSizeChange,
            onValueChangeFinished = onLetterSizeFinish,
            testTag = "alphabet_letter_size_slider",
            valueTestTag = "alphabet_letter_size_value",
        )

        Spacer(modifier = Modifier.height(6.dp))

        val touchWidthLabel = stringResource(R.string.alphabet_touch_width_label)
        AlphabetSliderRow(
            label = touchWidthLabel,
            valueText = touchWidthValueText,
            value = settings.alphabetTouchWidthDp,
            valueRange = MIN_ALPHABET_TOUCH_WIDTH_DP..MAX_ALPHABET_TOUCH_WIDTH_DP,
            onValueChange = onTouchWidthChange,
            onValueChangeFinished = onTouchWidthFinish,
            testTag = "alphabet_touch_width_slider",
            valueTestTag = "alphabet_touch_width_value",
        )

        Spacer(modifier = Modifier.height(8.dp))

        val canResetAlphabet = !settings.isAlphabetDefault
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurface)
                .border(
                    width = 1.dp,
                    color = if (canResetAlphabet) HairlineBorder else HairlineBorder.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                )
                .clickable(enabled = canResetAlphabet, onClick = onResetAlphabet)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("alphabet_reset_button"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.alphabet_reset),
                style = MaterialTheme.typography.titleMedium,
                color = if (canResetAlphabet) SoftWhite else MutedSilver.copy(alpha = 0.45f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AlphabetSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    testTag: String,
    valueTestTag: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = SoftWhite,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSilver,
                modifier = Modifier.testTag(valueTestTag),
            )
        }
        AppTouchSlider(
            value = value,
            valueRange = valueRange,
            contentDescription = label,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun TextStyleEffectSection(
    selectedStyle: LauncherTextStyle,
    strength: Float,
    onSelectStyle: (LauncherTextStyle) -> Unit,
    onStrengthChange: (Float, Boolean) -> Unit,
) {
    val isEffectActive = selectedStyle != LauncherTextStyle.NONE
    val strengthPercentText = remember(strength) {
        "${kotlin.math.round(strength.coerceIn(MIN_TEXT_STYLE_STRENGTH, MAX_TEXT_STYLE_STRENGTH) * 100f).toInt()}%"
    }
    val onSliderChange = remember(onStrengthChange) {
        { value: Float -> onStrengthChange(value, false) }
    }
    val onSliderFinish = remember(onStrengthChange) {
        { value: Float -> onStrengthChange(value, true) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VoidBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("font_text_style_section"),
    ) {
        Text(
            text = stringResource(R.string.font_text_style_section),
            style = MaterialTheme.typography.labelMedium,
            color = SoftWhite,
        )
        Spacer(modifier = Modifier.height(8.dp))

        LauncherTextStyle.entries.chunked(2).forEachIndexed { rowIdx, pair ->
            if (rowIdx > 0) {
                Spacer(modifier = Modifier.height(6.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pair.forEach { style ->
                    val label = when (style) {
                        LauncherTextStyle.NONE -> stringResource(R.string.font_text_style_none)
                        LauncherTextStyle.SHADOW -> stringResource(R.string.font_text_style_shadow)
                        LauncherTextStyle.GLOW -> stringResource(R.string.font_text_style_glow)
                        LauncherTextStyle.OUTLINE -> stringResource(R.string.font_text_style_outline)
                    }
                    val selected = selectedStyle == style
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) ObsidianSurfaceVariant else VoidBlack.copy(alpha = 0.5f))
                            .border(
                                width = 1.dp,
                                color = if (selected) PureWhite.copy(alpha = 0.65f) else HairlineBorder,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onSelectStyle(style) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("font_text_style_${style.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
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
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) PureWhite else SoftWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val strengthLabel = stringResource(R.string.font_text_style_strength_label)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = strengthLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isEffectActive) SoftWhite else MutedSilver.copy(alpha = 0.45f),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            )
            Text(
                text = strengthPercentText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isEffectActive) MutedSilver else MutedSilver.copy(alpha = 0.45f),
                modifier = Modifier.testTag("font_text_style_strength_value"),
            )
        }
        AppTouchSlider(
            value = strength,
            valueRange = MIN_TEXT_STYLE_STRENGTH..MAX_TEXT_STYLE_STRENGTH,
            contentDescription = strengthLabel,
            enabled = isEffectActive,
            onValueChange = onSliderChange,
            onValueChangeFinished = onSliderFinish,
            modifier = Modifier.testTag("font_text_style_strength_slider"),
        )
    }
}

@Composable
private fun FontPreviewCard(
    settings: LauncherFontSettings,
    modifier: Modifier = Modifier,
) {
    val previewFamily = settings.fontOption.fontFamily
    val previewColor = settings.fontColor
    val isDefault = settings.fontOption == LauncherFontOption.DEFAULT
    val textRenderSpec = rememberLauncherTextRenderSpec(
        textStyle = settings.textStyle,
        strength = settings.textStyleStrength,
        fontColor = previewColor,
    )
    val timeStyle = remember(previewFamily, isDefault) {
        androidx.compose.ui.text.TextStyle(
            fontFamily = previewFamily,
            fontWeight = if (isDefault) FontWeight.Light else FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = 36.sp,
            lineHeight = 40.sp,
        )
    }
    val dateWeatherStyle = remember(previewFamily) {
        androidx.compose.ui.text.TextStyle(
            fontFamily = previewFamily,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
    }
    val appsStyle = remember(previewFamily) {
        androidx.compose.ui.text.TextStyle(
            fontFamily = previewFamily,
            fontWeight = FontWeight.Bold,
            fontStyle = FontStyle.Normal,
            fontSize = 18.sp,
            lineHeight = 24.sp,
        )
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(VoidBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        LauncherStyledText(
            text = stringResource(R.string.font_preview_time),
            style = timeStyle,
            color = previewColor,
            textRenderSpec = textRenderSpec,
            maxLines = 1,
            modifier = Modifier.testTag("font_preview_time"),
        )
        Spacer(modifier = Modifier.height(2.dp))
        LauncherStyledText(
            text = stringResource(R.string.font_preview_date_weather),
            style = dateWeatherStyle,
            color = previewColor.copy(alpha = 0.90f),
            textRenderSpec = textRenderSpec,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        LauncherStyledText(
            text = stringResource(R.string.font_preview_apps),
            style = appsStyle,
            color = previewColor,
            textRenderSpec = textRenderSpec,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("font_preview_apps"),
        )
    }
}

@Composable
private fun FontOptionGrid(
    options: List<LauncherFontOption>,
    selectedOption: LauncherFontOption,
    onSelect: (LauncherFontOption) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pair.forEach { option ->
                    FontOptionChip(
                        option = option,
                        selected = selectedOption == option,
                        onClick = { onSelect(option) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FontOptionChip(
    option: LauncherFontOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ObsidianSurfaceVariant else VoidBlack.copy(alpha = 0.5f))
            .border(
                width = 1.dp,
                color = if (selected) PureWhite.copy(alpha = 0.65f) else HairlineBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("font_option_${option.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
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
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = option.displayName,
            fontFamily = option.fontFamily,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            color = if (selected) PureWhite else SoftWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ColorSwatchRow(
    swatches: List<Color>,
    selectedColor: Color,
    rowOffset: Int,
    tagPrefix: String,
    onSelect: (Color) -> Unit,
    columns: Int = 7,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val swatchShape = RoundedCornerShape(8.dp)
        val innerSelectedShape = RoundedCornerShape(5.dp)
        swatches.forEachIndexed { idx, swatch ->
            val isSelected = swatch.toArgb() == selectedColor.toArgb()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(swatchShape)
                    .clickable { onSelect(swatch) }
                    .testTag("$tagPrefix${rowOffset + idx}"),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(swatchShape)
                            .border(2.dp, PureWhite, swatchShape)
                            .padding(3.dp)
                            .clip(innerSelectedShape)
                            .background(swatch),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(swatchShape)
                            .background(swatch)
                            .border(1.dp, PureWhite.copy(alpha = 0.25f), swatchShape),
                    )
                }
            }
        }
        repeat((columns - swatches.size).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
internal fun ColorGradientSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    gradientBrush: Brush,
    thumbColor: Color,
    contentDescription: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (Float) -> Unit = {},
) {
    AppTouchSlider(
        value = value,
        valueRange = valueRange,
        contentDescription = contentDescription,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier,
        enabled = enabled,
        gradientBrush = gradientBrush,
        thumbColor = thumbColor,
    )
}

@Composable
internal fun AppTouchSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    contentDescription: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    gradientBrush: Brush? = null,
    thumbColor: Color = PureWhite,
    showCenterTick: Boolean = false,
) {
    val clampedExternal = value.coerceIn(valueRange.start, valueRange.endInclusive)
    var isDragging by remember { mutableStateOf(false) }
    var localValue by remember { mutableFloatStateOf(clampedExternal) }
    var lastSyncedExternal by remember { mutableFloatStateOf(clampedExternal) }

    if (!isDragging && clampedExternal != lastSyncedExternal) {
        lastSyncedExternal = clampedExternal
        localValue = clampedExternal
    }

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)

    val displayValue = localValue.coerceIn(valueRange.start, valueRange.endInclusive)
    val rangeSpan = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val normalized = ((displayValue - valueRange.start) / rangeSpan).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .progressSemantics(displayValue, valueRange, steps = 0)
            .semantics {
                this.contentDescription = contentDescription
                if (enabled) {
                    setProgress { targetValue ->
                        val coerced = targetValue.coerceIn(currentRange.start, currentRange.endInclusive)
                        localValue = coerced
                        lastSyncedExternal = coerced
                        currentOnValueChange(coerced)
                        currentOnValueChangeFinished(coerced)
                        true
                    }
                } else {
                    disabled()
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val thumbRadiusPx = if (gradientBrush != null) 10.dp.toPx() else 9.dp.toPx()
                fun xToValue(x: Float): Float {
                    val usableSpan = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
                    val fraction = ((x - thumbRadiusPx) / usableSpan).coerceIn(0f, 1f)
                    return currentRange.start + fraction * (currentRange.endInclusive - currentRange.start)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    val initialValue = xToValue(down.position.x)
                    localValue = initialValue
                    currentOnValueChange(initialValue)
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val activePointer = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            event.changes.forEach { it.consume() }
                            if (activePointer != null && activePointer.pressed) {
                                val nextValue = xToValue(activePointer.position.x)
                                localValue = nextValue
                                currentOnValueChange(nextValue)
                            }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        isDragging = false
                        lastSyncedExternal = localValue
                        currentOnValueChangeFinished(localValue)
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val isGradient = gradientBrush != null
            val thumbRadiusPx = if (isGradient) 10.dp.toPx() else 9.dp.toPx()
            val usableSpan = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
            val thumbCenterX = thumbRadiusPx + normalized * usableSpan
            val centerY = size.height / 2f
            val thumbCenter = Offset(thumbCenterX, centerY)

            if (gradientBrush != null) {
                val trackHeightPx = 22.dp.toPx()
                val trackTop = centerY - trackHeightPx / 2f
                val trackCorner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

                drawRoundRect(
                    brush = gradientBrush,
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeightPx),
                    cornerRadius = trackCorner,
                )
                drawRoundRect(
                    color = PureWhite.copy(alpha = if (enabled) 0.25f else 0.10f),
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeightPx),
                    cornerRadius = trackCorner,
                    style = Stroke(width = 1.dp.toPx()),
                )

                val effectiveThumbColor = if (enabled) thumbColor else MutedSilver.copy(alpha = 0.4f)
                drawCircle(
                    color = VoidBlack.copy(alpha = 0.80f),
                    radius = thumbRadiusPx,
                    center = thumbCenter,
                )
                drawCircle(
                    color = if (enabled) PureWhite else MutedSilver.copy(alpha = 0.45f),
                    radius = 8.5.dp.toPx(),
                    center = thumbCenter,
                )
                drawCircle(
                    color = effectiveThumbColor,
                    radius = 5.5.dp.toPx(),
                    center = thumbCenter,
                )
            } else {
                val trackHeightPx = 6.dp.toPx()
                val trackTop = centerY - trackHeightPx / 2f
                val trackCorner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

                drawRoundRect(
                    color = if (enabled) HairlineBorder else HairlineBorder.copy(alpha = 0.4f),
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeightPx),
                    cornerRadius = trackCorner,
                )
                val activeWidth = thumbCenterX.coerceIn(0f, size.width)
                if (activeWidth > 0f) {
                    drawRoundRect(
                        color = if (enabled) PureWhite else MutedSilver.copy(alpha = 0.25f),
                        topLeft = Offset(0f, trackTop),
                        size = Size(activeWidth, trackHeightPx),
                        cornerRadius = trackCorner,
                    )
                }
                if (showCenterTick) {
                    val midX = size.width * 0.5f
                    drawLine(
                        color = PureWhite.copy(alpha = if (enabled) 0.45f else 0.2f),
                        start = Offset(midX, centerY - 6.dp.toPx()),
                        end = Offset(midX, centerY + 6.dp.toPx()),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                }

                drawCircle(
                    color = VoidBlack.copy(alpha = 0.75f),
                    radius = thumbRadiusPx,
                    center = thumbCenter,
                )
                drawCircle(
                    color = if (enabled) PureWhite else MutedSilver.copy(alpha = 0.35f),
                    radius = 7.5.dp.toPx(),
                    center = thumbCenter,
                )
            }
        }
    }
}


