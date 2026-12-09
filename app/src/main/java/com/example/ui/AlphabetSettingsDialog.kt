package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.LauncherFontSettings
import com.example.data.MAX_ALPHABET_TEXT_SIZE_SP
import com.example.data.MAX_ALPHABET_TOUCH_WIDTH_DP
import com.example.data.MIN_ALPHABET_TEXT_SIZE_SP
import com.example.data.MIN_ALPHABET_TOUCH_WIDTH_DP
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

@Composable
internal fun AlphabetSettingsDialog(
    settings: LauncherFontSettings,
    onUpdateAlphabetSettings: (Float?, Float?, Boolean) -> Unit,
    onToggleAlphabetVibration: (Boolean) -> Unit = {},
    onResetAlphabet: () -> Unit,
    onDismiss: () -> Unit,
) {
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
                .testTag("alphabet_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.alphabet_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("alphabet_dialog_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("alphabet_dialog_close"),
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
                AlphabetSettingsSection(
                    settings = settings,
                    onUpdateAlphabetSettings = onUpdateAlphabetSettings,
                    onToggleAlphabetVibration = onToggleAlphabetVibration,
                    onResetAlphabet = onResetAlphabet,
                    showTitle = false,
                )
            }
        }
    }
}

@Composable
internal fun AlphabetSettingsSection(
    settings: LauncherFontSettings,
    onUpdateAlphabetSettings: (Float?, Float?, Boolean) -> Unit,
    onToggleAlphabetVibration: (Boolean) -> Unit = {},
    onResetAlphabet: () -> Unit,
    showTitle: Boolean = true,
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
        val roundedHalf = round(settings.alphabetTextSizeSp * 10f) / 10f
        if (abs(roundedHalf - round(roundedHalf)) < 0.05f) {
            "${round(roundedHalf).toInt()} sp"
        } else {
            String.format(Locale.US, "%.1f sp", roundedHalf)
        }
    }
    val touchWidthValueText = remember(settings.alphabetTouchWidthDp) {
        "${round(settings.alphabetTouchWidthDp).toInt()} dp"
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
        if (showTitle) {
            Text(
                text = stringResource(R.string.alphabet_section_title),
                style = MaterialTheme.typography.labelMedium,
                color = SoftWhite,
            )

            Spacer(modifier = Modifier.height(10.dp))
        }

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

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .holdToActivate(
                    shape = RoundedCornerShape(10.dp),
                    role = Role.Switch,
                    onActivate = { onToggleAlphabetVibration(!settings.alphabetVibrationEnabled) },
                )
                .padding(vertical = 4.dp)
                .testTag("alphabet_vibration_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.alphabet_vibration_label),
                style = MaterialTheme.typography.bodyMedium,
                color = SoftWhite,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            )
            Switch(
                checked = settings.alphabetVibrationEnabled,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = VoidBlack,
                    checkedTrackColor = PureWhite,
                    uncheckedThumbColor = SoftWhite,
                    uncheckedTrackColor = ObsidianSurfaceVariant,
                    uncheckedBorderColor = HairlineBorder,
                ),
                modifier = Modifier
                    .semantics(mergeDescendants = true) {
                        role = Role.Switch
                        toggleableState = ToggleableState(settings.alphabetVibrationEnabled)
                        onClick {
                            onToggleAlphabetVibration(!settings.alphabetVibrationEnabled)
                            true
                        }
                    }
                    .testTag("alphabet_vibration_switch"),
            )
        }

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
                .holdToActivate(
                    enabled = canResetAlphabet,
                    shape = RoundedCornerShape(12.dp),
                    onActivate = onResetAlphabet,
                )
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
