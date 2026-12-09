package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.BatteryIndicatorStyle
import com.example.data.IndicatorPaletteColors
import com.example.data.LauncherTextStyle
import com.example.data.indicatorColorForPercent
import com.example.ui.theme.DimTrack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal fun litStepCount(percent: Float, totalSteps: Int): Int {
    if (totalSteps <= 0 || percent <= 0f) return 0
    return ((percent.coerceIn(0f, 100f) * totalSteps) / 100f)
        .toInt()
        .coerceIn(1, totalSteps)
}

@Composable
internal fun BatteryStyledIndicator(
    style: BatteryIndicatorStyle,
    percent: Int,
    isCharging: Boolean,
    paletteColors: IndicatorPaletteColors,
    fontFamily: FontFamily,
    isMonospace: Boolean,
    fontColor: Color,
    modifier: Modifier = Modifier,
    screenOnFlow: StateFlow<Boolean>? = null,
    isScrubbingFlow: StateFlow<Boolean>? = null,
    disableAnimations: Boolean = false,
    isPreview: Boolean = false,
    tagPrefix: String = "",
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val displayedPercent = percent.coerceIn(0, 100)
    val description = stringResource(R.string.battery_ring_description, displayedPercent)

    val animatedPercentState: State<Float> = if (disableAnimations || isPreview) {
        rememberUpdatedState(displayedPercent.toFloat())
    } else {
        animateFloatAsState(
            targetValue = displayedPercent.toFloat(),
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
            label = "battery_level_sweep",
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val isScreenOn by if (!isPreview && screenOnFlow != null) {
        screenOnFlow.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(true) }
    }
    val isScrubbing by if (!isPreview && isScrubbingFlow != null) {
        isScrubbingFlow.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(false) }
    }
    val shouldPulse = !isPreview &&
        !disableAnimations &&
        !isScrubbing &&
        isCharging &&
        isScreenOn &&
        lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

    val indicatorAlpha = remember { Animatable(1f) }
    val boltAlpha = remember { Animatable(1f) }
    val percentAlpha = remember { Animatable(1f) }

    LaunchedEffect(shouldPulse) {
        if (shouldPulse) {
            indicatorAlpha.snapTo(1f)
            boltAlpha.snapTo(1f)
            percentAlpha.snapTo(1f)
            launch {
                indicatorAlpha.animateTo(
                    targetValue = 0.45f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 800, easing = EaseInOutSine),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(0, StartOffsetType.FastForward),
                    ),
                )
            }
            launch {
                boltAlpha.animateTo(
                    targetValue = 0.38f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 450, easing = EaseInOutSine),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(180, StartOffsetType.FastForward),
                    ),
                )
            }
            launch {
                percentAlpha.animateTo(
                    targetValue = 0.55f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 650, easing = EaseInOutSine),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(410, StartOffsetType.FastForward),
                    ),
                )
            }
        } else {
            indicatorAlpha.snapTo(1f)
            boltAlpha.snapTo(1f)
            percentAlpha.snapTo(1f)
        }
    }

    val baseTitleLarge = MaterialTheme.typography.titleLarge
    val standardPercentStyle = remember(baseTitleLarge, fontFamily, isMonospace) {
        baseTitleLarge.copy(
            fontFamily = fontFamily,
            fontSize = if (isMonospace) 18.sp else 21.sp,
            lineHeight = if (isMonospace) 22.sp else 26.sp,
            fontWeight = FontWeight.Normal,
        )
    }
    val compactPercentStyle = remember(baseTitleLarge, fontFamily, isMonospace) {
        baseTitleLarge.copy(
            fontFamily = fontFamily,
            fontSize = if (isMonospace) 15.sp else 17.sp,
            lineHeight = if (isMonospace) 19.sp else 21.sp,
            fontWeight = FontWeight.Normal,
        )
    }
    val largeDigitsStyle = remember(baseTitleLarge, fontFamily, isMonospace) {
        baseTitleLarge.copy(
            fontFamily = fontFamily,
            fontSize = if (isMonospace) 24.sp else 29.sp,
            lineHeight = if (isMonospace) 28.sp else 33.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
    val miniPercentStyle = remember(baseTitleLarge, fontFamily, isMonospace) {
        baseTitleLarge.copy(
            fontFamily = fontFamily,
            fontSize = if (isMonospace) 9.sp else 10.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
    val miniLargeDigitsStyle = remember(baseTitleLarge, fontFamily, isMonospace) {
        baseTitleLarge.copy(
            fontFamily = fontFamily,
            fontSize = if (isMonospace) 11.sp else 13.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }

    val staticVisuals = disableAnimations || isPreview
    val containerModifier = if (isPreview) {
        modifier
    } else {
        modifier
            .size(96.dp)
            .semantics { contentDescription = description }
    }

    when (style) {
        BatteryIndicatorStyle.RING -> {
            RingBatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else standardPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.LIQUID_LEVEL -> {
            LiquidLevelBatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else standardPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.HORIZONTAL_BAR -> {
            HorizontalBarBatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else standardPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.SEGMENTS_10 -> {
            Segments10BatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else standardPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.VERTICAL_BAR -> {
            VerticalBarBatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else compactPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.DOTS_10 -> {
            Dots10BatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else standardPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.RAYS_20 -> {
            Rays20BatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else compactPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.HONEYCOMB_12 -> {
            Honeycomb12BatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else compactPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.LEVEL_DIGITS -> {
            LevelDigitsBatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                textStyle = if (isPreview) miniLargeDigitsStyle else largeDigitsStyle,
                isCharging = !isPreview && isCharging,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.CUBE -> {
            CubeBatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else standardPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.MOON -> {
            MoonBatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else standardPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }

        BatteryIndicatorStyle.VORTEX -> {
            VortexBatteryContent(
                modifier = containerModifier,
                displayedPercent = displayedPercent,
                animatedPercentState = animatedPercentState,
                paletteColors = paletteColors,
                fontColor = fontColor,
                textStyle = if (isPreview) miniPercentStyle else standardPercentStyle,
                isCharging = !isPreview && isCharging,
                indicatorAlpha = indicatorAlpha,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
            )
        }
    }
}

@Composable
private fun BatteryPercentLabel(
    displayedPercent: Int,
    textStyle: TextStyle,
    fontColor: Color,
    isCharging: Boolean,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    inlineBolt: Boolean = false,
    maxWidthDp: androidx.compose.ui.unit.Dp = 64.dp,
    boltSizeDp: androidx.compose.ui.unit.Dp = 16.dp,
) {
    if (isPreview) {
        Text(
            text = "$displayedPercent%",
            style = textStyle,
            color = fontColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
        return
    }
    val hasOutlineText = textRenderSpec.style == LauncherTextStyle.OUTLINE
    val effectivePercentAlpha = if (staticVisuals) 1f else percentAlpha.value.coerceIn(0f, 1f)
    val percentTextColor = if (hasOutlineText) {
        fontColor
    } else {
        fontColor.copy(alpha = (fontColor.alpha * effectivePercentAlpha).coerceIn(0f, 1f))
    }
    val percentRenderSpec = if (hasOutlineText) {
        textRenderSpec
    } else {
        textRenderSpec.withShadowAlphaScale(effectivePercentAlpha)
    }
    val percentTextModifier = if (hasOutlineText) {
        Modifier
            .graphicsLayer { alpha = if (staticVisuals) 1f else percentAlpha.value }
            .testTag("${tagPrefix}battery_percent_text")
    } else {
        Modifier.testTag("${tagPrefix}battery_percent_text")
    }
    if (inlineBolt) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            AutoFitEndEllipsisText(
                text = "$displayedPercent%",
                baseStyle = textStyle,
                color = percentTextColor,
                textRenderSpec = percentRenderSpec,
                textAlign = TextAlign.Center,
                contentAlignment = Alignment.Center,
                minScale = 0.60f,
                modifier = Modifier.widthIn(max = maxWidthDp),
                textModifier = percentTextModifier,
            )
            if (isCharging) {
                Spacer(modifier = Modifier.width(2.dp))
                OutlinedVectorIcon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = PureWhite,
                    textRenderSpec = textRenderSpec,
                    baseOutlineDp = 0.85.dp,
                    modifier = Modifier
                        .size(boltSizeDp)
                        .graphicsLayer { alpha = if (staticVisuals) 1f else boltAlpha.value }
                        .testTag("${tagPrefix}battery_charging_bolt"),
                )
            }
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AutoFitEndEllipsisText(
                text = "$displayedPercent%",
                baseStyle = textStyle,
                color = percentTextColor,
                textRenderSpec = percentRenderSpec,
                textAlign = TextAlign.Center,
                contentAlignment = Alignment.Center,
                minScale = 0.60f,
                modifier = Modifier.widthIn(max = maxWidthDp),
                textModifier = percentTextModifier,
            )
            if (isCharging) {
                OutlinedVectorIcon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = PureWhite,
                    textRenderSpec = textRenderSpec,
                    baseOutlineDp = 0.85.dp,
                    modifier = Modifier
                        .size(boltSizeDp)
                        .graphicsLayer { alpha = if (staticVisuals) 1f else boltAlpha.value }
                        .testTag("${tagPrefix}battery_charging_bolt"),
                )
            }
        }
    }
}

@Composable
private fun RingBatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        if (isPreview) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val strokePx = size.minDimension * 0.082f
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(inset, inset)
                        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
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
                        }
                    },
            )
        } else {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val strokePx = 6.dp.toPx()
                        val baseRimPx = 1.6.dp.toPx()
                        val inset = strokePx / 2f + 1.4.dp.toPx()
                        val arcSize = Size(
                            width = (size.width - inset * 2f).coerceAtLeast(1f),
                            height = (size.height - inset * 2f).coerceAtLeast(1f),
                        )
                        val topLeft = Offset(inset, inset)
                        val trackStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                        onDrawBehind {
                            val graphicStyle = graphicStyleState.value
                            if (graphicStyle.hasOutline) {
                                val rimExtra = (baseRimPx * graphicStyle.outlineWidthMultiplier).coerceIn(1.2f, 3.2f)
                                val outerStroke = Stroke(width = strokePx + rimExtra, cap = StrokeCap.Round)
                                drawArc(
                                    color = graphicStyle.outlineColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = outerStroke,
                                )
                                drawArc(
                                    color = Color.Transparent,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = trackStroke,
                                    blendMode = BlendMode.Clear,
                                )
                            }
                            drawArc(
                                color = graphicStyle.unfilledStrokeColor.copy(alpha = 0.28f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = trackStroke,
                            )
                        }
                    },
            )
        }

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                .drawWithCache {
                    val strokePx = if (isPreview) size.minDimension * 0.082f else 6.dp.toPx()
                    val inset = if (isPreview) strokePx / 2f else strokePx / 2f + 1.4.dp.toPx()
                    val arcSize = Size(
                        width = (size.width - inset * 2f).coerceAtLeast(1f),
                        height = (size.height - inset * 2f).coerceAtLeast(1f),
                    )
                    val topLeft = Offset(inset, inset)
                    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    val baseRimPx = 1.6.dp.toPx()
                    onDrawBehind {
                        val currentPercent = animatedPercentState.value.coerceIn(0f, 100f)
                        val sweep = 360f * (currentPercent / 100f)
                        if (sweep > 0f) {
                            val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                            if (!isPreview) {
                                val graphicStyle = graphicStyleState.value
                                val rimExtra = (baseRimPx * graphicStyle.outlineWidthMultiplier).coerceIn(1.2f, 3.2f)
                                val outerStroke = Stroke(width = strokePx + rimExtra, cap = StrokeCap.Round)
                                val glowColor = graphicStyle.glowColor
                                if (glowColor != null) {
                                    drawArc(
                                        color = glowColor,
                                        startAngle = -90f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokePx + rimExtra + 2.dp.toPx(), cap = StrokeCap.Round),
                                    )
                                }
                                val shadowOffset = graphicStyle.shadowOffset
                                val shadowColor = graphicStyle.shadowColor
                                if (shadowOffset != null && shadowColor != null) {
                                    translate(
                                        left = shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                                        top = shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                                    ) {
                                        drawArc(
                                            color = shadowColor,
                                            startAngle = -90f,
                                            sweepAngle = sweep,
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = outerStroke,
                                        )
                                    }
                                }
                                if (graphicStyle.hasOutline) {
                                    drawArc(
                                        color = graphicStyle.outlineColor,
                                        startAngle = -90f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = outerStroke,
                                    )
                                }
                            }
                            drawArc(
                                color = activeColor,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke,
                            )
                        }
                    }
                },
        )
        BatteryPercentLabel(
            displayedPercent = displayedPercent,
            textStyle = textStyle,
            fontColor = fontColor,
            isCharging = isCharging,
            percentAlpha = percentAlpha,
            boltAlpha = boltAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            tagPrefix = tagPrefix,
            textRenderSpec = textRenderSpec,
        )
    }
}

@Composable
private fun LiquidLevelBatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Box(
        modifier = modifier.drawWithCache {
            val minDim = size.minDimension
            val outerStrokePx = (minDim * 0.022f).coerceAtLeast(1.dp.toPx())
            val outerInset = outerStrokePx * 0.5f
            val outerSize = Size(size.width - outerStrokePx, size.height - outerStrokePx)
            val outerTopLeft = Offset(outerInset, outerInset)
            val outerStroke = Stroke(width = outerStrokePx)
            val outerContourColor = PureWhite.copy(alpha = 0.28f)
            val innerInset = outerStrokePx + minDim * 0.045f
            val innerDiameter = (minDim - innerInset * 2f).coerceAtLeast(1f)
            val innerCenter = Offset(size.width * 0.5f, size.height * 0.5f)
            val innerRadius = innerDiameter * 0.5f
            onDrawBehind {
                if (isPreview) {
                    drawArc(
                        color = outerContourColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerSize,
                        style = outerStroke,
                    )
                    drawCircle(
                        color = DimTrack,
                        radius = innerRadius,
                        center = innerCenter,
                    )
                } else {
                    val graphicStyle = graphicStyleState.value
                    val darkContourPx = (outerStrokePx * graphicStyle.outlineWidthMultiplier).coerceIn(1.1.dp.toPx(), 2.4.dp.toPx())
                    val darkContourStroke = Stroke(width = darkContourPx)
                    val safeOuterInset = darkContourPx * 0.5f
                    val safeOuterSize = Size(
                        width = (size.width - darkContourPx).coerceAtLeast(1f),
                        height = (size.height - darkContourPx).coerceAtLeast(1f),
                    )
                    val shadowOffset = graphicStyle.shadowOffset
                    val shadowColor = graphicStyle.shadowColor
                    if (shadowOffset != null && shadowColor != null) {
                        translate(
                            left = shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                            top = shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                        ) {
                            drawArc(
                                color = shadowColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(safeOuterInset, safeOuterInset),
                                size = safeOuterSize,
                                style = darkContourStroke,
                            )
                        }
                    }
                    drawCircle(
                        color = graphicStyle.unfilledFillColor,
                        radius = innerRadius,
                        center = innerCenter,
                    )
                    drawCircle(
                        color = graphicStyle.unfilledStrokeColor,
                        radius = innerRadius,
                        center = innerCenter,
                        style = outerStroke,
                    )
                    if (graphicStyle.hasOutline) {
                        drawCircle(
                            color = graphicStyle.outlineColor,
                            radius = innerRadius,
                            center = innerCenter,
                            style = darkContourStroke,
                        )
                        drawArc(
                            color = graphicStyle.outlineColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(safeOuterInset, safeOuterInset),
                            size = safeOuterSize,
                            style = darkContourStroke,
                        )
                    }
                    drawArc(
                        color = graphicStyle.unfilledStrokeColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(safeOuterInset, safeOuterInset),
                        size = safeOuterSize,
                        style = Stroke(width = (outerStrokePx * 0.75f).coerceAtLeast(0.8f)),
                    )
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                .drawWithCache {
                    val minDim = size.minDimension
                    val outerStrokePx = (minDim * 0.022f).coerceAtLeast(1.dp.toPx())
                    val innerInset = outerStrokePx + minDim * 0.045f
                    val innerLeft = (size.width - minDim) * 0.5f + innerInset
                    val innerTop = (size.height - minDim) * 0.5f + innerInset
                    val innerDiameter = (minDim - innerInset * 2f).coerceAtLeast(1f)
                    val innerBottom = innerTop + innerDiameter
                    val innerRight = innerLeft + innerDiameter
                    val waterlinePx = (minDim * 0.015f).coerceAtLeast(1f)
                    val lineHighlight = PureWhite.copy(alpha = 0.42f)
                    val innerCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                    val innerRadius = innerDiameter * 0.5f
                    val clipCirclePath = Path().apply {
                        addOval(Rect(innerLeft, innerTop, innerRight, innerBottom))
                    }
                    onDrawBehind {
                        val currentPercent = animatedPercentState.value.coerceIn(0f, 100f)
                        if (currentPercent > 0f) {
                            val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                            val fillH = innerDiameter * (currentPercent / 100f)
                            val waterTop = (innerBottom - fillH).coerceIn(innerTop, innerBottom)
                            clipPath(clipCirclePath) {
                                drawRect(
                                    color = activeColor,
                                    topLeft = Offset(innerLeft, waterTop),
                                    size = Size(innerDiameter, innerBottom - waterTop),
                                )
                                if (currentPercent < 99.5f) {
                                    drawLine(
                                        color = lineHighlight,
                                        start = Offset(innerLeft, waterTop),
                                        end = Offset(innerRight, waterTop),
                                        strokeWidth = waterlinePx,
                                    )
                                }
                            }
                            if (!isPreview) {
                                val graphicStyle = graphicStyleState.value
                                if (graphicStyle.hasOutline) {
                                    val rimPx = (outerStrokePx * graphicStyle.outlineWidthMultiplier).coerceIn(1.dp.toPx(), 2.dp.toPx())
                                    drawCircle(
                                        color = graphicStyle.outlineColor,
                                        radius = innerRadius,
                                        center = innerCenter,
                                        style = Stroke(width = rimPx),
                                    )
                                }
                            }
                        }
                    }
                },
        )
        Box(
            modifier = if (isPreview) {
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(VoidBlack.copy(alpha = 0.52f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            } else {
                Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            },
            contentAlignment = Alignment.Center,
        ) {
            BatteryPercentLabel(
                displayedPercent = displayedPercent,
                textStyle = textStyle,
                fontColor = fontColor,
                isCharging = isCharging,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
                maxWidthDp = 56.dp,
                boltSizeDp = 14.dp,
            )
        }
    }
}


@Composable
private fun HorizontalBarBatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    Column(
        modifier = modifier.padding(horizontal = if (isPreview) 2.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BatteryPercentLabel(
            displayedPercent = displayedPercent,
            textStyle = textStyle,
            fontColor = fontColor,
            isCharging = isCharging,
            percentAlpha = percentAlpha,
            boltAlpha = boltAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            tagPrefix = tagPrefix,
            textRenderSpec = textRenderSpec,
            inlineBolt = true,
            maxWidthDp = 82.dp,
            boltSizeDp = 15.dp,
        )
        Spacer(modifier = Modifier.height(if (isPreview) 5.dp else 10.dp))
        HorizontalPillBarCanvas(
            animatedPercentState = animatedPercentState,
            paletteColors = paletteColors,
            indicatorAlpha = indicatorAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            textRenderSpec = textRenderSpec,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isPreview) 8.dp else 14.dp),
        )
    }
}

@Composable
private fun HorizontalPillBarCanvas(
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    indicatorAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    textRenderSpec: LauncherTextRenderSpec,
    modifier: Modifier = Modifier,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Box(
        modifier = modifier.drawWithCache {
            val radiusPx = size.height * 0.5f
            val corner = CornerRadius(radiusPx, radiusPx)
            val borderPx = 1.dp.toPx()
            val borderStroke = Stroke(width = borderPx)
            val borderColor = PureWhite.copy(alpha = 0.24f)
            val baseContourPx = 1.25.dp.toPx()
            onDrawBehind {
                if (isPreview) {
                    drawRoundRect(
                        color = DimTrack,
                        size = size,
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        color = borderColor,
                        size = size,
                        cornerRadius = corner,
                        style = borderStroke,
                    )
                } else {
                    val graphicStyle = graphicStyleState.value
                    val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(1.0.dp.toPx(), 2.4.dp.toPx())
                    val inset = contourPx * 0.5f
                    val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                    val contourSize = Size(
                        width = (size.width - contourPx).coerceAtLeast(1f),
                        height = (size.height - contourPx).coerceAtLeast(1f),
                    )
                    val contourCorner = CornerRadius((radiusPx - inset).coerceAtLeast(0f))
                    val shadowOffset = graphicStyle.shadowOffset
                    val shadowColor = graphicStyle.shadowColor
                    if (shadowOffset != null && shadowColor != null) {
                        translate(
                            left = shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                            top = shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                        ) {
                            drawRoundRect(
                                color = shadowColor,
                                topLeft = Offset(inset, inset),
                                size = contourSize,
                                cornerRadius = contourCorner,
                                style = contourStroke,
                            )
                        }
                    }
                    drawRoundRect(
                        color = graphicStyle.unfilledFillColor,
                        size = size,
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        color = graphicStyle.unfilledStrokeColor,
                        topLeft = Offset(inset, inset),
                        size = contourSize,
                        cornerRadius = contourCorner,
                        style = borderStroke,
                    )
                    if (graphicStyle.hasOutline) {
                        drawRoundRect(
                            color = graphicStyle.outlineColor,
                            topLeft = Offset(inset, inset),
                            size = contourSize,
                            cornerRadius = contourCorner,
                            style = contourStroke,
                        )
                    }
                }
            }
        },
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                .drawWithCache {
                    val padPx = (size.height * 0.14f).coerceAtLeast(1f)
                    val innerW = (size.width - padPx * 2f).coerceAtLeast(0f)
                    val innerH = (size.height - padPx * 2f).coerceAtLeast(1f)
                    val innerRadius = innerH * 0.5f
                    val innerTopLeft = Offset(padPx, padPx)
                    val haloPad = padPx * 0.5f
                    val haloRadius = (size.height * 0.5f)
                    val haloTopLeft = Offset(haloPad, 0f)
                    val baseRimPx = 0.9.dp.toPx()
                    onDrawBehind {
                        val currentPercent = animatedPercentState.value.coerceIn(0f, 100f)
                        val fraction = currentPercent / 100f
                        if (fraction > 0f && innerW > 0f) {
                            val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                            val fillW = (innerW * fraction).coerceAtLeast(minOf(innerH, innerW))
                            val fillR = minOf(innerRadius, fillW * 0.5f)
                            val corner = CornerRadius(fillR, fillR)
                            if (isPreview) {
                                val haloW = (size.width * fraction).coerceAtLeast(minOf(size.height, size.width))
                                drawRoundRect(
                                    color = activeColor.copy(alpha = 0.20f),
                                    topLeft = haloTopLeft,
                                    size = Size(haloW.coerceAtMost(size.width), size.height),
                                    cornerRadius = CornerRadius(minOf(haloRadius, haloW * 0.5f)),
                                )
                                drawRoundRect(
                                    color = activeColor,
                                    topLeft = innerTopLeft,
                                    size = Size(fillW, innerH),
                                    cornerRadius = corner,
                                )
                            } else {
                                val graphicStyle = graphicStyleState.value
                                val glowColor = graphicStyle.glowColor
                                if (glowColor != null) {
                                    val haloW = (size.width * fraction).coerceAtLeast(minOf(size.height, size.width))
                                    drawRoundRect(
                                        color = glowColor,
                                        topLeft = haloTopLeft,
                                        size = Size(haloW.coerceAtMost(size.width), size.height),
                                        cornerRadius = CornerRadius(minOf(haloRadius, haloW * 0.5f)),
                                    )
                                }
                                drawRoundRect(
                                    color = activeColor,
                                    topLeft = innerTopLeft,
                                    size = Size(fillW, innerH),
                                    cornerRadius = corner,
                                )
                                if (graphicStyle.hasOutline) {
                                    val rimPx = (baseRimPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.8f, 1.8f)
                                    drawRoundRect(
                                        color = graphicStyle.outlineColor,
                                        topLeft = innerTopLeft,
                                        size = Size(fillW, innerH),
                                        cornerRadius = corner,
                                        style = Stroke(width = rimPx),
                                    )
                                }
                            }
                        }
                    }
                },
        )
    }
}

@Composable
private fun Segments10BatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Column(
        modifier = modifier.padding(horizontal = if (isPreview) 2.dp else 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BatteryPercentLabel(
            displayedPercent = displayedPercent,
            textStyle = textStyle,
            fontColor = fontColor,
            isCharging = isCharging,
            percentAlpha = percentAlpha,
            boltAlpha = boltAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            tagPrefix = tagPrefix,
            textRenderSpec = textRenderSpec,
            inlineBolt = true,
            maxWidthDp = 82.dp,
            boltSizeDp = 15.dp,
        )
        Spacer(modifier = Modifier.height(if (isPreview) 5.dp else 10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isPreview) 14.dp else 24.dp)
                .drawWithCache {
                    val count = 10
                    val gap = (size.width * 0.032f).coerceAtLeast(1.dp.toPx())
                    val segW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
                    val radius = CornerRadius(segW * 0.42f, segW * 0.42f)
                    val topLefts = Array(count) { i -> Offset(i * (segW + gap), 0f) }
                    val segSize = Size(segW, size.height)
                    val baseContourPx = 1.05.dp.toPx()
                    val innerRimStroke = Stroke(width = 0.7.dp.toPx())
                    onDrawBehind {
                        if (isPreview) {
                            for (i in 0 until count) {
                                drawRoundRect(
                                    color = DimTrack,
                                    topLeft = topLefts[i],
                                    size = segSize,
                                    cornerRadius = radius,
                                )
                            }
                        } else {
                            val graphicStyle = graphicStyleState.value
                            val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.85f, 2.0f)
                            val inset = contourPx * 0.5f
                            val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                            val contourSize = Size((segW - contourPx).coerceAtLeast(1f), (size.height - contourPx).coerceAtLeast(1f))
                            val contourRadius = CornerRadius((radius.x - inset).coerceAtLeast(0f))
                            for (i in 0 until count) {
                                val contourTopLeft = Offset(topLefts[i].x + inset, inset)
                                drawRoundRect(
                                    color = graphicStyle.unfilledFillColor,
                                    topLeft = topLefts[i],
                                    size = segSize,
                                    cornerRadius = radius,
                                )
                                drawRoundRect(
                                    color = graphicStyle.unfilledStrokeColor,
                                    topLeft = contourTopLeft,
                                    size = contourSize,
                                    cornerRadius = contourRadius,
                                    style = innerRimStroke,
                                )
                                if (graphicStyle.hasOutline) {
                                    drawRoundRect(
                                        color = graphicStyle.outlineColor,
                                        topLeft = contourTopLeft,
                                        size = contourSize,
                                        cornerRadius = contourRadius,
                                        style = contourStroke,
                                    )
                                }
                            }
                        }
                    }
                },
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                    .drawWithCache {
                        val count = 10
                        val gap = (size.width * 0.032f).coerceAtLeast(1.dp.toPx())
                        val segW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
                        val radius = CornerRadius(segW * 0.42f, segW * 0.42f)
                        val topLefts = Array(count) { i -> Offset(i * (segW + gap), 0f) }
                        val segSize = Size(segW, size.height)
                        val baseContourPx = 1.05.dp.toPx()
                        onDrawBehind {
                            val currentPercent = animatedPercentState.value.coerceIn(0f, 100f)
                            val lit = litStepCount(currentPercent, count)
                            if (lit > 0) {
                                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                                if (isPreview) {
                                    for (i in 0 until lit) {
                                        drawRoundRect(
                                            color = activeColor,
                                            topLeft = topLefts[i],
                                            size = segSize,
                                            cornerRadius = radius,
                                        )
                                    }
                                } else {
                                    val graphicStyle = graphicStyleState.value
                                    val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.85f, 2.0f)
                                    val inset = contourPx * 0.5f
                                    val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                                    val contourSize = Size((segW - contourPx).coerceAtLeast(1f), (size.height - contourPx).coerceAtLeast(1f))
                                    val contourRadius = CornerRadius((radius.x - inset).coerceAtLeast(0f))
                                    val glowColor = graphicStyle.glowColor
                                    for (i in 0 until lit) {
                                        val contourTopLeft = Offset(topLefts[i].x + inset, inset)
                                        if (glowColor != null) {
                                            drawRoundRect(
                                                color = glowColor,
                                                topLeft = topLefts[i],
                                                size = segSize,
                                                cornerRadius = radius,
                                                style = Stroke(width = contourPx + 1.5.dp.toPx()),
                                            )
                                        }
                                        drawRoundRect(
                                            color = activeColor,
                                            topLeft = topLefts[i],
                                            size = segSize,
                                            cornerRadius = radius,
                                        )
                                        if (graphicStyle.hasOutline) {
                                            drawRoundRect(
                                                color = graphicStyle.outlineColor,
                                                topLeft = contourTopLeft,
                                                size = contourSize,
                                                cornerRadius = contourRadius,
                                                style = contourStroke,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
            )
        }
    }
}

@Composable
private fun VerticalBarBatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Row(
        modifier = modifier.padding(horizontal = if (isPreview) 2.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .width(if (isPreview) 9.dp else 16.dp)
                .height(if (isPreview) 36.dp else 76.dp)
                .drawWithCache {
                    val radiusPx = size.width * 0.5f
                    val corner = CornerRadius(radiusPx, radiusPx)
                    val borderStroke = Stroke(width = 1.dp.toPx())
                    val borderColor = PureWhite.copy(alpha = 0.28f)
                    val baseContourPx = 1.25.dp.toPx()
                    onDrawBehind {
                        if (isPreview) {
                            drawRoundRect(
                                color = DimTrack,
                                size = size,
                                cornerRadius = corner,
                            )
                            drawRoundRect(
                                color = borderColor,
                                size = size,
                                cornerRadius = corner,
                                style = borderStroke,
                            )
                        } else {
                            val graphicStyle = graphicStyleState.value
                            val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(1.0.dp.toPx(), 2.4.dp.toPx())
                            val inset = contourPx * 0.5f
                            val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                            val contourSize = Size((size.width - contourPx).coerceAtLeast(1f), (size.height - contourPx).coerceAtLeast(1f))
                            val contourCorner = CornerRadius((radiusPx - inset).coerceAtLeast(0f))
                            val shadowOffset = graphicStyle.shadowOffset
                            val shadowColor = graphicStyle.shadowColor
                            if (shadowOffset != null && shadowColor != null) {
                                translate(
                                    left = shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                                    top = shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                                ) {
                                    drawRoundRect(
                                        color = shadowColor,
                                        topLeft = Offset(inset, inset),
                                        size = contourSize,
                                        cornerRadius = contourCorner,
                                        style = contourStroke,
                                    )
                                }
                            }
                            drawRoundRect(
                                color = graphicStyle.unfilledFillColor,
                                size = size,
                                cornerRadius = corner,
                            )
                            drawRoundRect(
                                color = graphicStyle.unfilledStrokeColor,
                                topLeft = Offset(inset, inset),
                                size = contourSize,
                                cornerRadius = contourCorner,
                                style = borderStroke,
                            )
                            if (graphicStyle.hasOutline) {
                                drawRoundRect(
                                    color = graphicStyle.outlineColor,
                                    topLeft = Offset(inset, inset),
                                    size = contourSize,
                                    cornerRadius = contourCorner,
                                    style = contourStroke,
                                )
                            }
                        }
                    }
                },
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                    .drawWithCache {
                        val padPx = (size.width * 0.16f).coerceAtLeast(1f)
                        val innerW = (size.width - padPx * 2f).coerceAtLeast(1f)
                        val innerH = (size.height - padPx * 2f).coerceAtLeast(1f)
                        val innerRadius = innerW * 0.5f
                        val innerBottom = size.height - padPx
                        val baseRimPx = 0.9.dp.toPx()
                        onDrawBehind {
                            val currentPercent = animatedPercentState.value.coerceIn(0f, 100f)
                            val fraction = currentPercent / 100f
                            if (fraction > 0f) {
                                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                                val fillH = (innerH * fraction).coerceAtLeast(minOf(innerW, innerH))
                                val topY = (innerBottom - fillH).coerceAtLeast(padPx)
                                val fillCorner = CornerRadius(minOf(innerRadius, fillH * 0.5f))
                                if (isPreview) {
                                    drawRoundRect(
                                        color = activeColor.copy(alpha = 0.18f),
                                        topLeft = Offset(0f, (topY - padPx).coerceAtLeast(0f)),
                                        size = Size(size.width, (fillH + padPx * 2f).coerceAtMost(size.height)),
                                        cornerRadius = CornerRadius(size.width * 0.5f),
                                    )
                                    drawRoundRect(
                                        color = activeColor,
                                        topLeft = Offset(padPx, topY),
                                        size = Size(innerW, innerBottom - topY),
                                        cornerRadius = fillCorner,
                                    )
                                } else {
                                    val graphicStyle = graphicStyleState.value
                                    val glowColor = graphicStyle.glowColor
                                    if (glowColor != null) {
                                        drawRoundRect(
                                            color = glowColor,
                                            topLeft = Offset(0f, (topY - padPx).coerceAtLeast(0f)),
                                            size = Size(size.width, (fillH + padPx * 2f).coerceAtMost(size.height)),
                                            cornerRadius = CornerRadius(size.width * 0.5f),
                                        )
                                    }
                                    drawRoundRect(
                                        color = activeColor,
                                        topLeft = Offset(padPx, topY),
                                        size = Size(innerW, innerBottom - topY),
                                        cornerRadius = fillCorner,
                                    )
                                    if (graphicStyle.hasOutline) {
                                        val rimPx = (baseRimPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.8f, 1.8f)
                                        drawRoundRect(
                                            color = graphicStyle.outlineColor,
                                            topLeft = Offset(padPx, topY),
                                            size = Size(innerW, innerBottom - topY),
                                            cornerRadius = fillCorner,
                                            style = Stroke(width = rimPx),
                                        )
                                    }
                                }
                            }
                        }
                    },
            )
        }
        Spacer(modifier = Modifier.width(if (isPreview) 4.dp else 8.dp))
        BatteryPercentLabel(
            displayedPercent = displayedPercent,
            textStyle = textStyle,
            fontColor = fontColor,
            isCharging = isCharging,
            percentAlpha = percentAlpha,
            boltAlpha = boltAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            tagPrefix = tagPrefix,
            textRenderSpec = textRenderSpec,
            maxWidthDp = 62.dp,
            boltSizeDp = 15.dp,
        )
    }
}


@Composable
private fun Dots10BatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Column(
        modifier = modifier.padding(horizontal = if (isPreview) 1.dp else 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BatteryPercentLabel(
            displayedPercent = displayedPercent,
            textStyle = textStyle,
            fontColor = fontColor,
            isCharging = isCharging,
            percentAlpha = percentAlpha,
            boltAlpha = boltAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            tagPrefix = tagPrefix,
            textRenderSpec = textRenderSpec,
            inlineBolt = true,
            maxWidthDp = 82.dp,
            boltSizeDp = 15.dp,
        )
        Spacer(modifier = Modifier.height(if (isPreview) 6.dp else 12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isPreview) 8.dp else 14.dp)
                .drawWithCache {
                    val count = 10
                    val stepX = size.width / count
                    val radius = (minOf(stepX * 0.34f, size.height * 0.36f)).coerceAtLeast(1f)
                    val cy = size.height * 0.5f
                    val centers = Array(count) { i -> Offset(stepX * (i + 0.5f), cy) }
                    val baseContourPx = 1.0.dp.toPx()
                    val innerRimStroke = Stroke(width = 0.7.dp.toPx())
                    onDrawBehind {
                        if (isPreview) {
                            for (i in 0 until count) {
                                drawCircle(
                                    color = DimTrack,
                                    radius = radius,
                                    center = centers[i],
                                )
                            }
                        } else {
                            val graphicStyle = graphicStyleState.value
                            val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.85f, 2.0f)
                            val contourStroke = Stroke(width = contourPx)
                            val contourR = (radius - contourPx * 0.5f).coerceAtLeast(0.8f)
                            for (i in 0 until count) {
                                drawCircle(
                                    color = graphicStyle.unfilledFillColor,
                                    radius = radius,
                                    center = centers[i],
                                )
                                drawCircle(
                                    color = graphicStyle.unfilledStrokeColor,
                                    radius = contourR,
                                    center = centers[i],
                                    style = innerRimStroke,
                                )
                                if (graphicStyle.hasOutline) {
                                    drawCircle(
                                        color = graphicStyle.outlineColor,
                                        radius = contourR,
                                        center = centers[i],
                                        style = contourStroke,
                                    )
                                }
                            }
                        }
                    }
                },
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                    .drawWithCache {
                        val count = 10
                        val stepX = size.width / count
                        val radius = (minOf(stepX * 0.34f, size.height * 0.36f)).coerceAtLeast(1f)
                        val haloRadius = radius * 1.45f
                        val cy = size.height * 0.5f
                        val centers = Array(count) { i -> Offset(stepX * (i + 0.5f), cy) }
                        val baseContourPx = 1.0.dp.toPx()
                        onDrawBehind {
                            val currentPercent = animatedPercentState.value.coerceIn(0f, 100f)
                            val lit = litStepCount(currentPercent, count)
                            if (lit > 0) {
                                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                                if (isPreview) {
                                    for (i in 0 until lit) {
                                        drawCircle(
                                            color = activeColor.copy(alpha = 0.22f),
                                            radius = haloRadius,
                                            center = centers[i],
                                        )
                                        drawCircle(
                                            color = activeColor,
                                            radius = radius,
                                            center = centers[i],
                                        )
                                    }
                                } else {
                                    val graphicStyle = graphicStyleState.value
                                    val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.85f, 2.0f)
                                    val contourStroke = Stroke(width = contourPx)
                                    val contourR = (radius - contourPx * 0.5f).coerceAtLeast(0.8f)
                                    val glowColor = graphicStyle.glowColor
                                    for (i in 0 until lit) {
                                        if (glowColor != null) {
                                            drawCircle(
                                                color = glowColor,
                                                radius = haloRadius,
                                                center = centers[i],
                                            )
                                        }
                                        drawCircle(
                                            color = activeColor,
                                            radius = radius,
                                            center = centers[i],
                                        )
                                        if (graphicStyle.hasOutline) {
                                            drawCircle(
                                                color = graphicStyle.outlineColor,
                                                radius = contourR,
                                                center = centers[i],
                                                style = contourStroke,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
            )
        }
    }
}

@Composable
private fun LevelDigitsBatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    textStyle: TextStyle,
    isCharging: Boolean,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    val digitsColor = indicatorColorForPercent(animatedPercentState.value, paletteColors)
    Box(
        modifier = modifier.padding(horizontal = if (isPreview) 2.dp else 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        BatteryPercentLabel(
            displayedPercent = displayedPercent,
            textStyle = textStyle,
            fontColor = digitsColor,
            isCharging = isCharging,
            percentAlpha = percentAlpha,
            boltAlpha = boltAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            tagPrefix = tagPrefix,
            textRenderSpec = textRenderSpec,
            inlineBolt = true,
            maxWidthDp = 88.dp,
            boltSizeDp = 16.dp,
        )
    }
}

@Composable
private fun CubeBatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    Column(
        modifier = modifier.padding(horizontal = if (isPreview) 2.dp else 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BatteryPercentLabel(
            displayedPercent = displayedPercent,
            textStyle = textStyle,
            fontColor = fontColor,
            isCharging = isCharging,
            percentAlpha = percentAlpha,
            boltAlpha = boltAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            tagPrefix = tagPrefix,
            textRenderSpec = textRenderSpec,
            inlineBolt = true,
            maxWidthDp = 82.dp,
            boltSizeDp = 15.dp,
        )
        Spacer(modifier = Modifier.height(if (isPreview) 3.dp else 6.dp))
        SignalCubeCanvas(
            percentState = animatedPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = Modifier
                .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                .size(if (isPreview) 22.dp else 42.dp),
        )
    }
}

@Composable
private fun MoonBatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    Column(
        modifier = modifier.padding(horizontal = if (isPreview) 2.dp else 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BatteryPercentLabel(
            displayedPercent = displayedPercent,
            textStyle = textStyle,
            fontColor = fontColor,
            isCharging = isCharging,
            percentAlpha = percentAlpha,
            boltAlpha = boltAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            tagPrefix = tagPrefix,
            textRenderSpec = textRenderSpec,
            inlineBolt = true,
            maxWidthDp = 82.dp,
            boltSizeDp = 15.dp,
        )
        Spacer(modifier = Modifier.height(if (isPreview) 3.dp else 6.dp))
        SignalMoonCanvas(
            percentState = animatedPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = Modifier
                .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                .size(if (isPreview) 22.dp else 42.dp),
        )
    }
}

@Composable
private fun VortexBatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    Column(
        modifier = modifier.padding(horizontal = if (isPreview) 2.dp else 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BatteryPercentLabel(
            displayedPercent = displayedPercent,
            textStyle = textStyle,
            fontColor = fontColor,
            isCharging = isCharging,
            percentAlpha = percentAlpha,
            boltAlpha = boltAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            tagPrefix = tagPrefix,
            textRenderSpec = textRenderSpec,
            inlineBolt = true,
            maxWidthDp = 82.dp,
            boltSizeDp = 15.dp,
        )
        Spacer(modifier = Modifier.height(if (isPreview) 3.dp else 6.dp))
        SignalVortexCanvas(
            percentState = animatedPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = Modifier
                .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                .size(if (isPreview) 22.dp else 42.dp),
        )
    }
}

@Composable
private fun Rays20BatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        if (isPreview) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val rayCount = 20
                        val minDim = size.minDimension
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val innerR = minDim * 0.34f
                        val outerR = minDim * 0.46f
                        val strokePx = minDim * 0.052f
                        val starts = Array(rayCount) { Offset.Zero }
                        val ends = Array(rayCount) { Offset.Zero }
                        for (i in 0 until rayCount) {
                            val angleRad = (-90.0 + i * (360.0 / rayCount)) * (PI / 180.0)
                            val cosA = cos(angleRad).toFloat()
                            val sinA = sin(angleRad).toFloat()
                            starts[i] = Offset(cx + cosA * innerR, cy + sinA * innerR)
                            ends[i] = Offset(cx + cosA * outerR, cy + sinA * outerR)
                        }
                        onDrawBehind {
                            for (i in 0 until rayCount) {
                                drawLine(
                                    color = DimTrack,
                                    start = starts[i],
                                    end = ends[i],
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    },
            )
        } else {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val rayCount = 20
                        val minDim = size.minDimension
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val innerR = minDim * 0.34f
                        val outerR = minDim * 0.46f
                        val strokePx = 3.dp.toPx()
                        val baseRimPx = 1.5.dp.toPx()
                        val starts = Array(rayCount) { Offset.Zero }
                        val ends = Array(rayCount) { Offset.Zero }
                        for (i in 0 until rayCount) {
                            val angleRad = (-90.0 + i * (360.0 / rayCount)) * (PI / 180.0)
                            val cosA = cos(angleRad).toFloat()
                            val sinA = sin(angleRad).toFloat()
                            starts[i] = Offset(cx + cosA * innerR, cy + sinA * innerR)
                            ends[i] = Offset(cx + cosA * outerR, cy + sinA * outerR)
                        }
                        onDrawBehind {
                            val graphicStyle = graphicStyleState.value
                            val rimExtra = (baseRimPx * graphicStyle.outlineWidthMultiplier).coerceIn(1.2f, 2.8f)
                            val outerWidth = strokePx + rimExtra
                            for (i in 0 until rayCount) {
                                if (graphicStyle.hasOutline) {
                                    drawLine(
                                        color = graphicStyle.outlineColor,
                                        start = starts[i],
                                        end = ends[i],
                                        strokeWidth = outerWidth,
                                        cap = StrokeCap.Round,
                                    )
                                    drawLine(
                                        color = Color.Transparent,
                                        start = starts[i],
                                        end = ends[i],
                                        strokeWidth = strokePx,
                                        cap = StrokeCap.Round,
                                        blendMode = BlendMode.Clear,
                                    )
                                }
                                drawLine(
                                    color = graphicStyle.unfilledStrokeColor,
                                    start = starts[i],
                                    end = ends[i],
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    },
            )
        }
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                .drawWithCache {
                    val rayCount = 20
                    val minDim = size.minDimension
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val innerR = minDim * 0.34f
                    val outerR = minDim * 0.46f
                    val strokePx = if (isPreview) minDim * 0.052f else 3.dp.toPx()
                    val haloStrokePx = strokePx * 1.8f
                    val baseRimPx = 1.5.dp.toPx()
                    val starts = Array(rayCount) { Offset.Zero }
                    val ends = Array(rayCount) { Offset.Zero }
                    for (i in 0 until rayCount) {
                        val angleRad = (-90.0 + i * (360.0 / rayCount)) * (PI / 180.0)
                        val cosA = cos(angleRad).toFloat()
                        val sinA = sin(angleRad).toFloat()
                        starts[i] = Offset(cx + cosA * innerR, cy + sinA * innerR)
                        ends[i] = Offset(cx + cosA * outerR, cy + sinA * outerR)
                    }
                    onDrawBehind {
                        val currentPercent = animatedPercentState.value.coerceIn(0f, 100f)
                        val lit = litStepCount(currentPercent, rayCount)
                        if (lit > 0) {
                            val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                            if (isPreview) {
                                val haloColor = activeColor.copy(alpha = 0.18f)
                                for (i in 0 until lit) {
                                    drawLine(
                                        color = haloColor,
                                        start = starts[i],
                                        end = ends[i],
                                        strokeWidth = haloStrokePx,
                                        cap = StrokeCap.Round,
                                    )
                                    drawLine(
                                        color = activeColor,
                                        start = starts[i],
                                        end = ends[i],
                                        strokeWidth = strokePx,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            } else {
                                val graphicStyle = graphicStyleState.value
                                val rimExtra = (baseRimPx * graphicStyle.outlineWidthMultiplier).coerceIn(1.2f, 2.8f)
                                val outerWidth = strokePx + rimExtra
                                val glowColor = graphicStyle.glowColor
                                for (i in 0 until lit) {
                                    if (glowColor != null) {
                                        drawLine(
                                            color = glowColor,
                                            start = starts[i],
                                            end = ends[i],
                                            strokeWidth = haloStrokePx,
                                            cap = StrokeCap.Round,
                                        )
                                    }
                                    if (graphicStyle.hasOutline) {
                                        drawLine(
                                            color = graphicStyle.outlineColor,
                                            start = starts[i],
                                            end = ends[i],
                                            strokeWidth = outerWidth,
                                            cap = StrokeCap.Round,
                                        )
                                    }
                                    drawLine(
                                        color = activeColor,
                                        start = starts[i],
                                        end = ends[i],
                                        strokeWidth = strokePx,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }
                        }
                    }
                },
        )
        BatteryPercentLabel(
            displayedPercent = displayedPercent,
            textStyle = textStyle,
            fontColor = fontColor,
            isCharging = isCharging,
            percentAlpha = percentAlpha,
            boltAlpha = boltAlpha,
            staticVisuals = staticVisuals,
            isPreview = isPreview,
            tagPrefix = tagPrefix,
            textRenderSpec = textRenderSpec,
            maxWidthDp = 56.dp,
            boltSizeDp = 14.dp,
        )
    }
}

@Composable
private fun Honeycomb12BatteryContent(
    modifier: Modifier,
    displayedPercent: Int,
    animatedPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textStyle: TextStyle,
    isCharging: Boolean,
    indicatorAlpha: Animatable<Float, *>,
    percentAlpha: Animatable<Float, *>,
    boltAlpha: Animatable<Float, *>,
    staticVisuals: Boolean,
    isPreview: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Box(
        modifier = modifier.drawWithCache {
            val cellCount = 12
            val hexPaths = buildHoneycomb12Paths(size.width, size.height)
            val baseContourPx = 1.05.dp.toPx()
            val innerRimStroke = Stroke(width = 0.65.dp.toPx(), join = StrokeJoin.Round)
            onDrawBehind {
                if (isPreview) {
                    for (i in 0 until cellCount) {
                        drawPath(path = hexPaths[i], color = DimTrack)
                    }
                } else {
                    val graphicStyle = graphicStyleState.value
                    val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.85f, 2.0f)
                    val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                    for (i in 0 until cellCount) {
                        drawPath(path = hexPaths[i], color = graphicStyle.unfilledFillColor)
                        if (graphicStyle.hasOutline) {
                            drawPath(path = hexPaths[i], color = graphicStyle.outlineColor, style = contourStroke)
                        }
                        drawPath(path = hexPaths[i], color = graphicStyle.unfilledStrokeColor, style = innerRimStroke)
                    }
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (staticVisuals) 1f else indicatorAlpha.value }
                .drawWithCache {
                    val cellCount = 12
                    val hexPaths = buildHoneycomb12Paths(size.width, size.height)
                    val baseContourPx = 1.05.dp.toPx()
                    onDrawBehind {
                        val currentPercent = animatedPercentState.value.coerceIn(0f, 100f)
                        val lit = litStepCount(currentPercent, cellCount)
                        if (lit > 0) {
                            val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                            if (isPreview) {
                                for (i in 0 until lit) {
                                    drawPath(path = hexPaths[i], color = activeColor)
                                }
                            } else {
                                val graphicStyle = graphicStyleState.value
                                val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.85f, 2.0f)
                                val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                                val glowColor = graphicStyle.glowColor
                                for (i in 0 until lit) {
                                    if (glowColor != null) {
                                        drawPath(
                                            path = hexPaths[i],
                                            color = glowColor,
                                            style = Stroke(width = contourPx + 1.5.dp.toPx(), join = StrokeJoin.Round),
                                        )
                                    }
                                    drawPath(path = hexPaths[i], color = activeColor)
                                    if (graphicStyle.hasOutline) {
                                        drawPath(path = hexPaths[i], color = graphicStyle.outlineColor, style = contourStroke)
                                    }
                                }
                            }
                        }
                    }
                },
        )
        Box(
            modifier = if (isPreview) {
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(VoidBlack.copy(alpha = 0.78f))
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            } else {
                Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            },
            contentAlignment = Alignment.Center,
        ) {
            BatteryPercentLabel(
                displayedPercent = displayedPercent,
                textStyle = textStyle,
                fontColor = fontColor,
                isCharging = isCharging,
                percentAlpha = percentAlpha,
                boltAlpha = boltAlpha,
                staticVisuals = staticVisuals,
                isPreview = isPreview,
                tagPrefix = tagPrefix,
                textRenderSpec = textRenderSpec,
                maxWidthDp = 52.dp,
                boltSizeDp = 14.dp,
            )
        }
    }
}

internal fun buildHoneycomb12Paths(width: Float, height: Float): Array<Path> {
    val minDim = minOf(width, height)
    val cx = width * 0.5f
    val cy = height * 0.5f
    val hexRadius = minDim * 0.114f
    val gap = minDim * 0.018f
    val sqrt3 = sqrt(3f)
    val innerDist = sqrt3 * hexRadius + gap
    val outerDist = sqrt3 * innerDist

    // Flat-top hexagon rosette: indices 0..5 = inner ring around center, 6..11 = outer edge cells.
    // As charge drops, cells extinguish in reverse order (11 down to 0) -> from outer edge toward center.
    val innerAnglesDeg = floatArrayOf(-90f, -30f, 30f, 90f, 150f, 210f)
    val outerAnglesDeg = floatArrayOf(-60f, 0f, 60f, 120f, 180f, 240f)

    return Array(12) { idx ->
        val (dist, deg) = if (idx < 6) {
            innerDist to innerAnglesDeg[idx]
        } else {
            outerDist to outerAnglesDeg[idx - 6]
        }
        val rad = deg * (PI / 180.0)
        val hx = cx + cos(rad).toFloat() * dist
        val hy = cy + sin(rad).toFloat() * dist
        Path().apply {
            for (v in 0 until 6) {
                val va = (v * 60.0) * (PI / 180.0)
                val vx = hx + cos(va).toFloat() * hexRadius
                val vy = hy + sin(va).toFloat() * hexRadius
                if (v == 0) moveTo(vx, vy) else lineTo(vx, vy)
            }
            close()
        }
    }
}
