package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidBlack

internal const val HOLD_MS = 450L
internal const val SLIDER_IDLE_EMIT_MS = 250L

internal val HoldArmedKey = SemanticsPropertyKey<Boolean>("HoldArmed")

internal fun Modifier.holdToActivate(
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(12.dp),
    role: Role? = null,
    onClickLabel: String? = null,
    onActivate: () -> Unit,
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnActivate by rememberUpdatedState(onActivate)
    var isArmed by remember { mutableStateOf(false) }

    this
        .drawWithContent {
            drawContent()
            if (isArmed) {
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(
                    outline = outline,
                    color = PureWhite.copy(alpha = 0.18f),
                )
                drawOutline(
                    outline = outline,
                    color = PureWhite.copy(alpha = 0.92f),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
        .semantics(mergeDescendants = true) {
            this[HoldArmedKey] = isArmed
            if (role != null) {
                this.role = role
            }
            if (!enabled) {
                disabled()
            } else {
                onClick(label = onClickLabel) {
                    currentOnActivate()
                    true
                }
            }
        }
        .pointerInput(Unit) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!currentEnabled) return@awaitEachGesture
                val downPosition = down.position
                var cancelled = false
                val waitOutcome = withTimeoutOrNull(HOLD_MS) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pressedCount = event.changes.count { it.pressed }
                        val active = event.changes.firstOrNull { it.id == down.id }
                        if (active == null || !active.pressed || active.isConsumed || pressedCount > 1) {
                            cancelled = true
                            break
                        }
                        if ((active.position - downPosition).getDistance() > touchSlop) {
                            cancelled = true
                            break
                        }
                    }
                }
                if (cancelled || waitOutcome != null || !currentEnabled) {
                    return@awaitEachGesture
                }
                isArmed = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnActivate()
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                } finally {
                    isArmed = false
                }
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
    val haptic = LocalHapticFeedback.current
    val clampedExternal = value.coerceIn(valueRange.start, valueRange.endInclusive)
    var isDragging by remember { mutableStateOf(false) }
    var isArmed by remember { mutableStateOf(false) }
    var localValue by remember { mutableFloatStateOf(clampedExternal) }
    var lastSyncedExternal by remember { mutableFloatStateOf(clampedExternal) }

    if (!isDragging && clampedExternal != lastSyncedExternal) {
        lastSyncedExternal = clampedExternal
        localValue = clampedExternal
    }

    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .progressSemantics(clampedExternal, valueRange, steps = 0)
            .semantics {
                this[HoldArmedKey] = isArmed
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
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                val thumbRadiusPx = if (gradientBrush != null) 10.dp.toPx() else 9.dp.toPx()
                fun xToValue(x: Float): Float {
                    val usableSpan = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
                    val fraction = ((x - thumbRadiusPx) / usableSpan).coerceIn(0f, 1f)
                    return currentRange.start + fraction * (currentRange.endInclusive - currentRange.start)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentEnabled) return@awaitEachGesture
                    val downPosition = down.position
                    var latestPosition = downPosition
                    var cancelled = false
                    val waitOutcome = withTimeoutOrNull(HOLD_MS) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressedCount = event.changes.count { it.pressed }
                            val active = event.changes.firstOrNull { it.id == down.id }
                            if (active == null || !active.pressed || active.isConsumed || pressedCount > 1) {
                                cancelled = true
                                break
                            }
                            if ((active.position - downPosition).getDistance() > touchSlop) {
                                cancelled = true
                                break
                            }
                            latestPosition = active.position
                        }
                    }
                    if (cancelled || waitOutcome != null || !currentEnabled) {
                        return@awaitEachGesture
                    }

                    isArmed = true
                    isDragging = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val initialValue = xToValue(latestPosition.x)
                    localValue = initialValue
                    var lastEmittedValue = initialValue
                    currentOnValueChange(initialValue)
                    try {
                        var idleTimerActive = true
                        while (true) {
                            val event = if (idleTimerActive) {
                                withTimeoutOrNull(SLIDER_IDLE_EMIT_MS) {
                                    awaitPointerEvent(PointerEventPass.Main)
                                }
                            } else {
                                awaitPointerEvent(PointerEventPass.Main)
                            }
                            if (event == null) {
                                if (localValue != lastEmittedValue) {
                                    lastEmittedValue = localValue
                                    currentOnValueChange(localValue)
                                }
                                idleTimerActive = false
                                continue
                            }
                            idleTimerActive = true
                            val changes = event.changes
                            var activePointer: PointerInputChange? = null
                            var anyPressed = false
                            for (i in 0 until changes.size) {
                                val change = changes[i]
                                if (change.id == down.id) {
                                    activePointer = change
                                }
                                if (change.pressed) {
                                    anyPressed = true
                                }
                                change.consume()
                            }
                            if (activePointer == null && changes.isNotEmpty()) {
                                activePointer = changes[0]
                            }
                            if (activePointer != null && activePointer.pressed) {
                                localValue = xToValue(activePointer.position.x)
                            }
                            if (!anyPressed) {
                                break
                            }
                        }
                    } finally {
                        isArmed = false
                        isDragging = false
                        if (localValue != lastEmittedValue) {
                            lastEmittedValue = localValue
                            currentOnValueChange(localValue)
                        }
                        lastSyncedExternal = localValue
                        currentOnValueChangeFinished(localValue)
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val range = currentRange
            val rangeSpan = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
            val displayValue = localValue.coerceIn(range.start, range.endInclusive)
            val normalized = ((displayValue - range.start) / rangeSpan).coerceIn(0f, 1f)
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
                    color = when {
                        !enabled -> PureWhite.copy(alpha = 0.10f)
                        isArmed -> PureWhite.copy(alpha = 0.72f)
                        else -> PureWhite.copy(alpha = 0.25f)
                    },
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeightPx),
                    cornerRadius = trackCorner,
                    style = Stroke(width = if (isArmed) 1.5.dp.toPx() else 1.dp.toPx()),
                )

                val effectiveThumbColor = if (enabled) thumbColor else MutedSilver.copy(alpha = 0.4f)
                if (isArmed) {
                    drawCircle(
                        color = PureWhite.copy(alpha = 0.28f),
                        radius = 16.dp.toPx(),
                        center = thumbCenter,
                    )
                }
                drawCircle(
                    color = VoidBlack.copy(alpha = 0.80f),
                    radius = if (isArmed) 13.dp.toPx() else thumbRadiusPx,
                    center = thumbCenter,
                )
                drawCircle(
                    color = if (enabled) PureWhite else MutedSilver.copy(alpha = 0.45f),
                    radius = if (isArmed) 11.5.dp.toPx() else 8.5.dp.toPx(),
                    center = thumbCenter,
                )
                drawCircle(
                    color = effectiveThumbColor,
                    radius = if (isArmed) 7.5.dp.toPx() else 5.5.dp.toPx(),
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

                if (isArmed) {
                    drawCircle(
                        color = PureWhite.copy(alpha = 0.28f),
                        radius = 16.dp.toPx(),
                        center = thumbCenter,
                    )
                }
                drawCircle(
                    color = VoidBlack.copy(alpha = 0.75f),
                    radius = if (isArmed) 13.dp.toPx() else thumbRadiusPx,
                    center = thumbCenter,
                )
                drawCircle(
                    color = if (enabled) PureWhite else MutedSilver.copy(alpha = 0.35f),
                    radius = if (isArmed) 11.dp.toPx() else 7.5.dp.toPx(),
                    center = thumbCenter,
                )
            }
        }
    }
}
