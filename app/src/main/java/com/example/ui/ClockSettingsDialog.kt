package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ClockSettings
import com.example.data.LauncherFontSettings
import com.example.data.formatClockTimeAndPeriod
import com.example.data.formatTwoDigitSeconds
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive

private const val CLOCK_MIN_DATE_SP = 8f
private const val CLOCK_BASE_DATE_SP = 12f
private const val CLOCK_MIN_SECONDS_SP = 8.5f
private const val CLOCK_BASE_SECONDS_SP = 13f
private const val CLOCK_PERIOD_SP = 12f

@Composable
internal fun ClockDisplayContent(
    time24Text: String,
    clockSettings: ClockSettings,
    dateFlow: StateFlow<String>?,
    screenOnFlow: StateFlow<Boolean>?,
    fontColor: Color,
    textRenderSpec: LauncherTextRenderSpec,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    tagPrefix: String,
    containerModifier: Modifier,
    gestureModifier: Modifier,
    fallbackDateText: String = "",
) {
    if (clockSettings.isDefault) {
        AutoFitEndEllipsisText(
            text = time24Text,
            baseStyle = MaterialTheme.typography.displayLarge,
            color = fontColor,
            textRenderSpec = textRenderSpec,
            minScale = 0.65f,
            contentAlignment = Alignment.CenterStart,
            textMeasurer = textMeasurer,
            modifier = containerModifier,
            textModifier = gestureModifier.testTag("${tagPrefix}clock_text"),
        )
        return
    }

    val collectedDate = if (clockSettings.showDateNearClock && dateFlow != null) {
        dateFlow.collectAsStateWithLifecycle().value
    } else {
        ""
    }
    val resolvedDateText = if (clockSettings.showDateNearClock) {
        collectedDate.ifEmpty { fallbackDateText }
    } else {
        ""
    }
    val showDate = clockSettings.showDateNearClock && resolvedDateText.isNotEmpty()
    val showSeconds = clockSettings.showSeconds
    val hasExtras = showDate || showSeconds
    val formatted = remember(time24Text, clockSettings.is12Hour) {
        formatClockTimeAndPeriod(time24Text, clockSettings.is12Hour)
    }

    val density = LocalDensity.current
    val baseDigitsStyle = MaterialTheme.typography.displayLarge
    val periodBaseStyle = remember(baseDigitsStyle.fontFamily) {
        TextStyle(
            fontFamily = baseDigitsStyle.fontFamily,
            fontSize = CLOCK_PERIOD_SP.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
    val dateBaseStyle = remember(baseDigitsStyle.fontFamily) {
        TextStyle(
            fontFamily = baseDigitsStyle.fontFamily,
            fontSize = CLOCK_BASE_DATE_SP.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Normal,
        )
    }
    val secondsBaseStyle = remember(baseDigitsStyle.fontFamily) {
        TextStyle(
            fontFamily = baseDigitsStyle.fontFamily,
            fontSize = CLOCK_BASE_SECONDS_SP.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Normal,
            fontFeatureSettings = "tnum",
        )
    }

    BoxWithConstraints(
        modifier = containerModifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxWidthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
        val maxHeightPx = if (constraints.hasBoundedHeight) constraints.maxHeight else 0

        val layoutStyles = remember(
            formatted.digitsText,
            formatted.periodLabel,
            showDate,
            resolvedDateText,
            showSeconds,
            maxWidthPx,
            maxHeightPx,
            baseDigitsStyle,
            periodBaseStyle,
            dateBaseStyle,
            secondsBaseStyle,
            textMeasurer,
            density,
        ) {
            val periodGapPx = if (formatted.periodLabel != null) {
                with(density) { 3.dp.roundToPx() }
            } else {
                0
            }
            val periodWidthPx = if (formatted.periodLabel != null) {
                textMeasurer.measure(
                    text = formatted.periodLabel,
                    style = periodBaseStyle,
                    maxLines = 1,
                    softWrap = false,
                ).size.width + periodGapPx
            } else {
                0
            }
            val extrasGapPx = if (hasExtras) with(density) { 6.dp.roundToPx() } else 0

            if (maxWidthPx <= 0) {
                ClockDisplayLayoutStyles(
                    digitsStyle = baseDigitsStyle,
                    periodStyle = periodBaseStyle,
                    dateStyle = dateBaseStyle,
                    secondsStyle = secondsBaseStyle,
                    extrasMaxWidthPx = 0,
                )
            } else if (!hasExtras) {
                val maxDigitsW = (maxWidthPx - periodWidthPx).coerceAtLeast(1)
                val digitsStyle = computeAutoFitTextStyle(
                    text = formatted.digitsText,
                    baseStyle = baseDigitsStyle,
                    maxWidthPx = maxDigitsW,
                    textMeasurer = textMeasurer,
                    minScale = 0.65f,
                    maxHeightPx = maxHeightPx,
                )
                ClockDisplayLayoutStyles(
                    digitsStyle = digitsStyle,
                    periodStyle = periodBaseStyle,
                    dateStyle = dateBaseStyle,
                    secondsStyle = secondsBaseStyle,
                    extrasMaxWidthPx = 0,
                )
            } else {
                val minDateW = if (showDate) {
                    textMeasurer.measure(
                        text = resolvedDateText,
                        style = scaledTextStyle(dateBaseStyle, CLOCK_MIN_DATE_SP / CLOCK_BASE_DATE_SP),
                        maxLines = 1,
                        softWrap = false,
                    ).size.width
                } else {
                    0
                }
                val minSecondsW = if (showSeconds) {
                    textMeasurer.measure(
                        text = ":88",
                        style = scaledTextStyle(secondsBaseStyle, CLOCK_MIN_SECONDS_SP / CLOCK_BASE_SECONDS_SP),
                        maxLines = 1,
                        softWrap = false,
                    ).size.width
                } else {
                    0
                }
                val minExtrasW = maxOf(minDateW, minSecondsW)
                val maxDigitsW = (maxWidthPx - periodWidthPx - extrasGapPx - minExtrasW).coerceAtLeast(1)
                val digitsStyle = computeAutoFitTextStyle(
                    text = formatted.digitsText,
                    baseStyle = baseDigitsStyle,
                    maxWidthPx = maxDigitsW,
                    textMeasurer = textMeasurer,
                    minScale = 0.55f,
                    maxHeightPx = maxHeightPx,
                )
                val actualDigitsW = textMeasurer.measure(
                    text = formatted.digitsText,
                    style = digitsStyle,
                    maxLines = 1,
                    softWrap = false,
                ).size.width
                val availableExtrasW = (maxWidthPx - actualDigitsW - periodWidthPx - extrasGapPx).coerceAtLeast(1)
                val rowSplitHeightPx = if (showDate && showSeconds && maxHeightPx > 0) {
                    ((maxHeightPx - with(density) { 2.dp.roundToPx() }) / 2).coerceAtLeast(1)
                } else {
                    maxHeightPx
                }
                val fittedDateStyle = if (showDate) {
                    computeAutoFitTextStyle(
                        text = resolvedDateText,
                        baseStyle = dateBaseStyle,
                        maxWidthPx = availableExtrasW,
                        textMeasurer = textMeasurer,
                        minScale = CLOCK_MIN_DATE_SP / CLOCK_BASE_DATE_SP,
                        maxHeightPx = rowSplitHeightPx,
                    )
                } else {
                    dateBaseStyle
                }
                val fittedSecondsStyle = if (showSeconds) {
                    computeAutoFitTextStyle(
                        text = ":88",
                        baseStyle = secondsBaseStyle,
                        maxWidthPx = availableExtrasW,
                        textMeasurer = textMeasurer,
                        minScale = CLOCK_MIN_SECONDS_SP / CLOCK_BASE_SECONDS_SP,
                        maxHeightPx = rowSplitHeightPx,
                    )
                } else {
                    secondsBaseStyle
                }
                ClockDisplayLayoutStyles(
                    digitsStyle = digitsStyle,
                    periodStyle = periodBaseStyle,
                    dateStyle = fittedDateStyle,
                    secondsStyle = fittedSecondsStyle,
                    extrasMaxWidthPx = availableExtrasW,
                )
            }
        }

        val extrasMaxWidthModifier = if (layoutStyles.extrasMaxWidthPx > 0) {
            Modifier.widthIn(max = with(density) { layoutStyles.extrasMaxWidthPx.toDp() })
        } else {
            Modifier
        }

        Row(
            modifier = Modifier
                .wrapContentWidth()
                .height(58.dp)
                .then(gestureModifier)
                .testTag("${tagPrefix}clock_text"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LauncherStyledText(
                text = formatted.digitsText,
                style = layoutStyles.digitsStyle,
                color = fontColor,
                textRenderSpec = textRenderSpec,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.testTag("${tagPrefix}clock_digits"),
            )

            val periodLabel = formatted.periodLabel
            if (periodLabel != null) {
                Spacer(modifier = Modifier.width(3.dp))
                LauncherStyledText(
                    text = periodLabel,
                    style = layoutStyles.periodStyle,
                    color = fontColor,
                    textRenderSpec = textRenderSpec,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.testTag("${tagPrefix}clock_period"),
                )
            }

            if (hasExtras) {
                Spacer(modifier = Modifier.width(6.dp))
                Column(
                    modifier = extrasMaxWidthModifier
                        .fillMaxHeight()
                        .testTag("${tagPrefix}clock_extras_column"),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
                ) {
                    if (showDate) {
                        LauncherStyledText(
                            text = resolvedDateText,
                            style = layoutStyles.dateStyle,
                            color = fontColor,
                            textRenderSpec = textRenderSpec,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("${tagPrefix}clock_date"),
                        )
                    }
                    if (showSeconds) {
                        ClockSecondsSlot(
                            secondsStyle = layoutStyles.secondsStyle,
                            fontColor = fontColor,
                            textRenderSpec = textRenderSpec,
                            screenOnFlow = screenOnFlow,
                            interactive = interactive,
                            modifier = Modifier.testTag("${tagPrefix}clock_seconds"),
                        )
                    }
                }
            }
        }
    }
}

private data class ClockDisplayLayoutStyles(
    val digitsStyle: TextStyle,
    val periodStyle: TextStyle,
    val dateStyle: TextStyle,
    val secondsStyle: TextStyle,
    val extrasMaxWidthPx: Int,
)

@Composable
private fun ClockSecondsSlot(
    secondsStyle: TextStyle,
    fontColor: Color,
    textRenderSpec: LauncherTextRenderSpec,
    screenOnFlow: StateFlow<Boolean>?,
    interactive: Boolean,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val isScreenOn by if (screenOnFlow != null) {
        screenOnFlow.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(true) }
    }
    val shouldTick = interactive && isScreenOn && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val initialWallMs = remember { System.currentTimeMillis() }
    val secondsState = remember {
        mutableStateOf(formatTwoDigitSeconds(initialWallMs))
    }
    val lastObservedWallSecState = remember {
        mutableStateOf(initialWallMs / 1000L)
    }

    LaunchedEffect(shouldTick) {
        if (!shouldTick) return@LaunchedEffect
        val entryWallMs = System.currentTimeMillis()
        val entryWallSec = entryWallMs / 1000L
        if (entryWallSec != lastObservedWallSecState.value) {
            lastObservedWallSecState.value = entryWallSec
            secondsState.value = formatTwoDigitSeconds(entryWallMs)
        }
        var lastWallMs = entryWallMs
        var fallbackSec = secondsState.value.toIntOrNull() ?: 0
        while (isActive) {
            val nowWallMs = System.currentTimeMillis()
            val delayMs = (1000L - (nowWallMs % 1000L)).coerceIn(50L, 1000L)
            delay(delayMs)
            val afterWallMs = System.currentTimeMillis()
            if (afterWallMs / 1000L != lastWallMs / 1000L) {
                lastWallMs = afterWallMs
                lastObservedWallSecState.value = afterWallMs / 1000L
                val wallFormatted = formatTwoDigitSeconds(afterWallMs)
                fallbackSec = wallFormatted.toIntOrNull() ?: fallbackSec
                secondsState.value = wallFormatted
            } else {
                fallbackSec = (fallbackSec + 1) % 60
                secondsState.value = fallbackSec.toString().padStart(2, '0')
            }
        }
    }

    ClockSecondsLeafText(
        secondsProvider = { secondsState.value },
        style = secondsStyle,
        color = fontColor,
        textRenderSpec = textRenderSpec,
        modifier = modifier,
    )
}

@Composable
private fun ClockSecondsLeafText(
    secondsProvider: () -> String,
    style: TextStyle,
    color: Color,
    textRenderSpec: LauncherTextRenderSpec,
    modifier: Modifier = Modifier,
) {
    LauncherStyledText(
        text = ":${secondsProvider()}",
        style = style,
        color = color,
        textRenderSpec = textRenderSpec,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = modifier,
    )
}

@Composable
internal fun ClockSettingsDialog(
    settings: ClockSettings,
    fontSettings: LauncherFontSettings,
    clockFlow: StateFlow<String>,
    dateFlow: StateFlow<String>,
    screenOnFlow: StateFlow<Boolean>,
    onToggle12Hour: (Boolean) -> Unit,
    onToggleShowSeconds: (Boolean) -> Unit,
    onToggleShowDateNearClock: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val previewTimeText by clockFlow.collectAsStateWithLifecycle()
    val resolvedPreviewTime = previewTimeText.ifEmpty { "14:25" }
    val previewDateFallback = stringResource(R.string.clock_preview_date_fallback)
    val previewRenderSpec = rememberLauncherTextRenderSpec(
        textStyle = fontSettings.textStyle,
        strength = fontSettings.textStyleStrength,
        fontColor = fontSettings.fontColor,
    )
    val previewTextMeasurer = rememberTextMeasurer(cacheSize = 16)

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
                .testTag("clock_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.clock_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("clock_dialog_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clock_dialog_close"),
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VoidBlack)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("clock_preview_card"),
                ) {
                    ClockDisplayContent(
                        time24Text = resolvedPreviewTime,
                        clockSettings = settings,
                        dateFlow = dateFlow,
                        screenOnFlow = screenOnFlow,
                        fontColor = fontSettings.fontColor,
                        textRenderSpec = previewRenderSpec,
                        textMeasurer = previewTextMeasurer,
                        interactive = true,
                        tagPrefix = "clock_preview_",
                        containerModifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp),
                        gestureModifier = Modifier,
                        fallbackDateText = previewDateFallback,
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                ClockSettingSwitchRow(
                    label = stringResource(R.string.clock_12_hour_label),
                    checked = settings.is12Hour,
                    onCheckedChange = onToggle12Hour,
                    rowTestTag = "clock_switch_12h_row",
                    switchTestTag = "clock_switch_12h",
                )

                ClockSettingSwitchRow(
                    label = stringResource(R.string.clock_show_seconds_label),
                    checked = settings.showSeconds,
                    onCheckedChange = onToggleShowSeconds,
                    rowTestTag = "clock_switch_seconds_row",
                    switchTestTag = "clock_switch_seconds",
                )

                ClockSettingSwitchRow(
                    label = stringResource(R.string.clock_show_date_label),
                    checked = settings.showDateNearClock,
                    onCheckedChange = onToggleShowDateNearClock,
                    rowTestTag = "clock_switch_date_row",
                    switchTestTag = "clock_switch_date",
                )

                Spacer(modifier = Modifier.height(4.dp))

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
                        .holdToActivate(
                            enabled = canReset,
                            shape = RoundedCornerShape(12.dp),
                            onActivate = onReset,
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("clock_reset_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.clock_reset),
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
private fun ClockSettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    rowTestTag: String,
    switchTestTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(VoidBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .holdToActivate(
                shape = RoundedCornerShape(14.dp),
                role = Role.Switch,
                onActivate = { onCheckedChange(!checked) },
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(rowTestTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = PureWhite,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        Switch(
            checked = checked,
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
                    toggleableState = ToggleableState(checked)
                    onClick {
                        onCheckedChange(!checked)
                        true
                    }
                }
                .testTag(switchTestTag),
        )
    }
}
