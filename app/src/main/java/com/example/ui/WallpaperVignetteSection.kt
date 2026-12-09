package com.example.ui

import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.RadialGradient
import android.graphics.Shader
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VignetteSettings
import com.example.data.VignetteShape
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val INV_SQRT_2 = 0.70710677f

private val VignettePresetColorArgbs = intArrayOf(
    0xFF000000.toInt(), // Чёрный (по умолчанию)
    0xFF08142C.toInt(), // Тёмно-синий
    0xFF230E36.toInt(), // Фиолетовый
    0xFF3A0B14.toInt(), // Бордовый
    0xFF2B190B.toInt(), // Сепия
)

@Composable
internal fun VignetteOverlay(
    vignette: VignetteSettings,
    modifier: Modifier = Modifier,
    testTagName: String = "launcher_vignette_overlay",
) {
    if (!vignette.enabled || vignette.strength <= 0.001f) {
        return
    }

    Box(
        modifier = modifier
            .testTag(testTagName)
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val cx = w * (0.5f + vignette.centerX.coerceIn(VignetteSettings.MIN_CENTER, VignetteSettings.MAX_CENTER))
                val cy = h * (0.5f + vignette.centerY.coerceIn(VignetteSettings.MIN_CENTER, VignetteSettings.MAX_CENTER))

                val rx: Float
                val ry: Float
                if (vignette.shape == VignetteShape.CIRCLE) {
                    val cornerRadius = hypot(w * 0.5f, h * 0.5f).coerceAtLeast(1f)
                    rx = cornerRadius
                    ry = cornerRadius
                } else {
                    rx = (w * INV_SQRT_2).coerceAtLeast(1f)
                    ry = (h * INV_SQRT_2).coerceAtLeast(1f)
                }

                val strength = vignette.strength.coerceIn(0f, 1f)
                val sizeNorm = vignette.size.coerceIn(VignetteSettings.MIN_SIZE, VignetteSettings.MAX_SIZE)
                val softness = vignette.softness.coerceIn(VignetteSettings.MIN_SOFTNESS, VignetteSettings.MAX_SOFTNESS)

                // Softness expands transition width symmetrically around sizeNorm without ever producing a hard rim
                val halfSpread = (0.04f + softness * 0.56f) * 0.5f
                val clearStop = (sizeNorm * (1f - softness * 0.45f) - halfSpread * 0.35f).coerceIn(0f, 0.88f)
                val endStop = (clearStop + (1f - clearStop) * (0.18f + softness * 0.82f))
                    .coerceIn((clearStop + 0.06f).coerceAtMost(1f), 1.0f)

                val baseRed = AndroidColor.red(vignette.colorArgb)
                val baseGreen = AndroidColor.green(vignette.colorArgb)
                val baseBlue = AndroidColor.blue(vignette.colorArgb)
                fun colorAt(alphaFactor: Float): Int {
                    val alphaInt = ((strength * alphaFactor) * 255f).roundToInt().coerceIn(0, 255)
                    return AndroidColor.argb(alphaInt, baseRed, baseGreen, baseBlue)
                }

                val midT1 = clearStop + (endStop - clearStop) * 0.25f
                val midT2 = clearStop + (endStop - clearStop) * 0.50f
                val midT3 = clearStop + (endStop - clearStop) * 0.75f

                // Smoothstep stops avoid visible gradient banding on low-bit-depth screens
                val stops = floatArrayOf(0f, clearStop, midT1, midT2, midT3, endStop, 1.0f)
                val colors = intArrayOf(
                    colorAt(0f),
                    colorAt(0f),
                    colorAt(0.156f),
                    colorAt(0.500f),
                    colorAt(0.844f),
                    colorAt(1.0f),
                    colorAt(1.0f),
                )

                val baseUnitRadius = 100f
                val gradient = RadialGradient(
                    0f,
                    0f,
                    baseUnitRadius,
                    colors,
                    stops,
                    Shader.TileMode.CLAMP,
                )
                val matrix = Matrix().apply {
                    setScale(rx / baseUnitRadius, ry / baseUnitRadius)
                    postTranslate(cx, cy)
                }
                gradient.setLocalMatrix(matrix)
                val shaderBrush = ShaderBrush(gradient)

                onDrawBehind {
                    drawRect(brush = shaderBrush)
                }
            },
    )
}

private class VignetteDraftHolder(var current: VignetteSettings)

@Composable
internal fun WallpaperVignetteSection(
    vignette: VignetteSettings,
    hasWallpaper: Boolean,
    isBusy: Boolean,
    onVignetteChange: (VignetteSettings, Boolean) -> Unit,
    onResetVignette: () -> Unit,
) {
    val canToggle = hasWallpaper && !isBusy
    val controlsEnabled = canToggle && vignette.enabled

    val draft = remember { VignetteDraftHolder(vignette) }
    SideEffect { draft.current = vignette }

    var lastEmittedColorArgb by remember { mutableIntStateOf(vignette.colorArgb) }
    var editedHue by remember {
        mutableFloatStateOf(
            FloatArray(3).let { hsv ->
                AndroidColor.colorToHSV(vignette.colorArgb, hsv)
                hsv[0].coerceIn(0f, 360f)
            },
        )
    }
    if (vignette.colorArgb != lastEmittedColorArgb) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(vignette.colorArgb, hsv)
        editedHue = hsv[0].coerceIn(0f, 360f)
        lastEmittedColorArgb = vignette.colorArgb
    }
    val currentHue = editedHue

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .holdToActivate(
                    enabled = canToggle,
                    shape = RoundedCornerShape(12.dp),
                    role = Role.Switch,
                    onActivate = {
                        val next = draft.current.copy(enabled = !vignette.enabled)
                        draft.current = next
                        onVignetteChange(next, true)
                    },
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = stringResource(R.string.vignette_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (canToggle) PureWhite else MutedSilver.copy(alpha = 0.5f),
                )
                Text(
                    text = stringResource(R.string.vignette_enable),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (canToggle) MutedSilver else MutedSilver.copy(alpha = 0.45f),
                )
            }
            Switch(
                checked = vignette.enabled,
                enabled = canToggle,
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
                        toggleableState = ToggleableState(vignette.enabled)
                        if (!canToggle) {
                            disabled()
                        } else {
                            onClick {
                                val next = draft.current.copy(enabled = !vignette.enabled)
                                draft.current = next
                                onVignetteChange(next, true)
                                true
                            }
                        }
                    }
                    .testTag("vignette_enable_switch"),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        VignetteSliderRow(
            label = stringResource(R.string.vignette_strength),
            valueText = "${(vignette.strength * 100f).roundToInt()}%",
            value = vignette.strength,
            valueRange = VignetteSettings.MIN_STRENGTH..VignetteSettings.MAX_STRENGTH,
            enabled = controlsEnabled,
            onValueChange = {
                val next = draft.current.copy(strength = it)
                draft.current = next
                onVignetteChange(next, false)
            },
            onValueChangeFinished = { finalStrength ->
                val next = draft.current.copy(strength = finalStrength)
                draft.current = next
                onVignetteChange(next, true)
            },
            testTag = "vignette_strength_slider",
        )

        Spacer(modifier = Modifier.height(4.dp))

        VignetteSliderRow(
            label = stringResource(R.string.vignette_size),
            valueText = "${(vignette.size * 100f).roundToInt()}%",
            value = vignette.size,
            valueRange = VignetteSettings.MIN_SIZE..VignetteSettings.MAX_SIZE,
            enabled = controlsEnabled,
            onValueChange = {
                val next = draft.current.copy(size = it)
                draft.current = next
                onVignetteChange(next, false)
            },
            onValueChangeFinished = { finalSize ->
                val next = draft.current.copy(size = finalSize)
                draft.current = next
                onVignetteChange(next, true)
            },
            testTag = "vignette_size_slider",
        )

        Spacer(modifier = Modifier.height(4.dp))

        VignetteSliderRow(
            label = stringResource(R.string.vignette_softness),
            valueText = "${(vignette.softness * 100f).roundToInt()}%",
            value = vignette.softness,
            valueRange = VignetteSettings.MIN_SOFTNESS..VignetteSettings.MAX_SOFTNESS,
            enabled = controlsEnabled,
            onValueChange = {
                val next = draft.current.copy(softness = it)
                draft.current = next
                onVignetteChange(next, false)
            },
            onValueChangeFinished = { finalSoftness ->
                val next = draft.current.copy(softness = finalSoftness)
                draft.current = next
                onVignetteChange(next, true)
            },
            testTag = "vignette_softness_slider",
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.vignette_shape),
            style = MaterialTheme.typography.bodyMedium,
            color = if (controlsEnabled) SoftWhite else MutedSilver.copy(alpha = 0.5f),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VignetteShapeChip(
                label = stringResource(R.string.vignette_shape_oval),
                selected = vignette.shape == VignetteShape.OVAL,
                enabled = controlsEnabled,
                onClick = {
                    val next = draft.current.copy(shape = VignetteShape.OVAL)
                    draft.current = next
                    onVignetteChange(next, true)
                },
                testTag = "vignette_shape_oval",
                modifier = Modifier.weight(1f),
            )
            VignetteShapeChip(
                label = stringResource(R.string.vignette_shape_circle),
                selected = vignette.shape == VignetteShape.CIRCLE,
                enabled = controlsEnabled,
                onClick = {
                    val next = draft.current.copy(shape = VignetteShape.CIRCLE)
                    draft.current = next
                    onVignetteChange(next, true)
                },
                testTag = "vignette_shape_circle",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        VignetteSliderRow(
            label = stringResource(R.string.vignette_center_x),
            valueText = formatSignedPercent(vignette.centerX),
            value = vignette.centerX,
            valueRange = VignetteSettings.MIN_CENTER..VignetteSettings.MAX_CENTER,
            enabled = controlsEnabled,
            showCenterTick = true,
            onValueChange = {
                val next = draft.current.copy(centerX = it)
                draft.current = next
                onVignetteChange(next, false)
            },
            onValueChangeFinished = { finalCenterX ->
                val next = draft.current.copy(centerX = finalCenterX)
                draft.current = next
                onVignetteChange(next, true)
            },
            testTag = "vignette_center_x_slider",
        )

        Spacer(modifier = Modifier.height(4.dp))

        VignetteSliderRow(
            label = stringResource(R.string.vignette_center_y),
            valueText = formatSignedPercent(vignette.centerY),
            value = vignette.centerY,
            valueRange = VignetteSettings.MIN_CENTER..VignetteSettings.MAX_CENTER,
            enabled = controlsEnabled,
            showCenterTick = true,
            onValueChange = {
                val next = draft.current.copy(centerY = it)
                draft.current = next
                onVignetteChange(next, false)
            },
            onValueChangeFinished = { finalCenterY ->
                val next = draft.current.copy(centerY = finalCenterY)
                draft.current = next
                onVignetteChange(next, true)
            },
            testTag = "vignette_center_y_slider",
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.vignette_color),
                style = MaterialTheme.typography.bodyMedium,
                color = if (controlsEnabled) SoftWhite else MutedSilver.copy(alpha = 0.5f),
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(vignette.colorArgb))
                    .border(1.dp, PureWhite.copy(alpha = if (controlsEnabled) 0.7f else 0.3f), CircleShape)
                    .testTag("vignette_color_preview"),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VignettePresetColorArgbs.forEachIndexed { index, swatchArgb ->
                val isSelected = vignette.colorArgb == swatchArgb
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .holdToActivate(
                            enabled = controlsEnabled,
                            shape = CircleShape,
                            onActivate = {
                                val next = draft.current.copy(colorArgb = swatchArgb)
                                draft.current = next
                                onVignetteChange(next, true)
                            },
                        )
                        .testTag("vignette_color_swatch_$index"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 32.dp else 28.dp)
                            .clip(CircleShape)
                            .background(Color(swatchArgb))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = when {
                                    !controlsEnabled -> HairlineBorder.copy(alpha = 0.4f)
                                    isSelected -> PureWhite
                                    else -> HairlineBorder
                                },
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        val vignetteHueBrush = remember {
            Brush.horizontalGradient(
                listOf(
                    Color(0xFF470C0C),
                    Color(0xFF47470C),
                    Color(0xFF0C470C),
                    Color(0xFF0C4747),
                    Color(0xFF0C0C47),
                    Color(0xFF470C47),
                    Color(0xFF470C0C),
                ),
            )
        }
        val vignetteHueThumb = remember(currentHue) {
            Color.hsv(hue = currentHue.coerceIn(0f, 357f), saturation = 0.80f, value = 0.50f)
        }
        fun emitVignetteHue(hue: Float, persistNow: Boolean) {
            val coercedHue = hue.coerceIn(0f, 360f)
            editedHue = coercedHue
            val darkTintedColor = AndroidColor.HSVToColor(
                floatArrayOf(coercedHue.coerceIn(0f, 357f), 0.80f, 0.28f),
            )
            lastEmittedColorArgb = darkTintedColor
            val next = draft.current.copy(colorArgb = darkTintedColor)
            draft.current = next
            onVignetteChange(next, persistNow)
        }
        VignetteSliderRow(
            label = stringResource(R.string.vignette_hue),
            valueText = "${currentHue.roundToInt()}°",
            value = currentHue,
            valueRange = 0f..360f,
            enabled = controlsEnabled,
            gradientBrush = vignetteHueBrush,
            thumbColor = vignetteHueThumb,
            onValueChange = { hue -> emitVignetteHue(hue, persistNow = false) },
            onValueChangeFinished = { finalHue -> emitVignetteHue(finalHue, persistNow = true) },
            testTag = "vignette_hue_slider",
        )

        Spacer(modifier = Modifier.height(10.dp))

        val isDefaultVignette = vignette == VignetteSettings()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurface)
                .border(
                    width = 1.dp,
                    color = if (canToggle && !isDefaultVignette) HairlineBorder else HairlineBorder.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                )
                .holdToActivate(
                    enabled = canToggle && !isDefaultVignette,
                    shape = RoundedCornerShape(12.dp),
                    onActivate = onResetVignette,
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("vignette_reset_button"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.vignette_reset),
                style = MaterialTheme.typography.titleMedium,
                color = if (canToggle && !isDefaultVignette) SoftWhite else MutedSilver.copy(alpha = 0.45f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatSignedPercent(value: Float): String {
    val pct = (value * 100f).roundToInt()
    return if (pct > 0) "+$pct%" else "$pct%"
}

@Composable
private fun VignetteShapeChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (selected) ObsidianSurfaceVariant else ObsidianSurface
    val borderColor = when {
        !enabled -> HairlineBorder.copy(alpha = 0.45f)
        selected -> PureWhite.copy(alpha = 0.55f)
        else -> HairlineBorder
    }
    val textColor = when {
        !enabled -> MutedSilver.copy(alpha = 0.45f)
        selected -> PureWhite
        else -> MutedSilver
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .holdToActivate(
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                onActivate = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VignetteSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    testTag: String,
    gradientBrush: Brush? = null,
    thumbColor: Color = PureWhite,
    showCenterTick: Boolean = false,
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
                color = if (enabled) SoftWhite else MutedSilver.copy(alpha = 0.5f),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) MutedSilver else MutedSilver.copy(alpha = 0.4f),
            )
        }
        AppTouchSlider(
            value = value,
            valueRange = valueRange,
            contentDescription = label,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            gradientBrush = gradientBrush,
            thumbColor = thumbColor,
            showCenterTick = showCenterTick,
            modifier = Modifier.testTag(testTag),
        )
    }
}
