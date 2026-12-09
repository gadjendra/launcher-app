package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.IndicatorPaletteColors
import com.example.data.SignalIndicatorStyle
import com.example.data.indicatorColorForPercent
import com.example.ui.theme.AshGray
import com.example.ui.theme.DimTrack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidBlack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val DimOutlineColor = AshGray.copy(alpha = 0.65f)

internal fun signalDiscreteStep(percent: Float): Int {
    val clamped = percent.coerceIn(0f, 100f)
    return if (clamped <= 0f) 0 else (clamped / 25f).roundToInt().coerceIn(1, 4)
}

internal val SIGNAL_ICON_COLUMN_WIDTH = 16.dp
internal val SIGNAL_COLUMN_GAP = 8.dp
internal val SIGNAL_HORIZONTAL_BAR_MAX_WIDTH = 96.dp
internal val SIGNAL_RIGHT_LABEL_MIN_WIDTH = 44.dp
internal val SIGNAL_CLASSIC_BAR_HEIGHT = 5.dp
internal val SIGNAL_SEGMENTS_BAR_HEIGHT = 7.dp
internal val SIGNAL_DOTS_BAR_HEIGHT = 10.dp
internal val SIGNAL_SLASHES_BAR_HEIGHT = 14.dp
internal val SIGNAL_COMPACT_SQUARE_SIZE = 20.dp

internal fun computeSharedSignalBarWidth(availableRowWidth: Dp): Dp {
    val availableForBar = (
        availableRowWidth -
            SIGNAL_ICON_COLUMN_WIDTH -
            SIGNAL_COLUMN_GAP -
            SIGNAL_COLUMN_GAP -
            SIGNAL_RIGHT_LABEL_MIN_WIDTH
        ).coerceAtLeast(32.dp)
    return minOf(SIGNAL_HORIZONTAL_BAR_MAX_WIDTH, availableForBar)
}

internal fun cellularIndicatorWidth(style: SignalIndicatorStyle, barWidth: Dp): Dp = when (style) {
    SignalIndicatorStyle.CLASSIC,
    SignalIndicatorStyle.SEGMENTS_4,
    SignalIndicatorStyle.DOTS_5,
    SignalIndicatorStyle.SLASHES -> barWidth
    SignalIndicatorStyle.STEPS -> 20.dp
    SignalIndicatorStyle.ARCS -> 22.dp
    SignalIndicatorStyle.VERTICAL_BAR -> 10.dp
    SignalIndicatorStyle.CUBE,
    SignalIndicatorStyle.MOON,
    SignalIndicatorStyle.VORTEX,
    SignalIndicatorStyle.HONEYCOMB -> SIGNAL_COMPACT_SQUARE_SIZE
    SignalIndicatorStyle.DIGITS -> 0.dp
}

internal fun wifiIndicatorWidth(style: SignalIndicatorStyle, barWidth: Dp): Dp = when (style) {
    SignalIndicatorStyle.CLASSIC,
    SignalIndicatorStyle.SEGMENTS_4,
    SignalIndicatorStyle.DOTS_5,
    SignalIndicatorStyle.SLASHES -> barWidth
    SignalIndicatorStyle.STEPS -> 24.dp
    SignalIndicatorStyle.ARCS -> 22.dp
    SignalIndicatorStyle.VERTICAL_BAR -> 10.dp
    SignalIndicatorStyle.CUBE,
    SignalIndicatorStyle.MOON,
    SignalIndicatorStyle.VORTEX,
    SignalIndicatorStyle.HONEYCOMB -> SIGNAL_COMPACT_SQUARE_SIZE
    SignalIndicatorStyle.DIGITS -> 0.dp
}

internal fun computeSharedSignalIndicatorSlotWidth(
    availableRowWidth: Dp,
    mobileStyle: SignalIndicatorStyle,
    wifiStyle: SignalIndicatorStyle,
): Dp {
    val barWidth = computeSharedSignalBarWidth(availableRowWidth)
    return maxOf(
        cellularIndicatorWidth(mobileStyle, barWidth),
        wifiIndicatorWidth(wifiStyle, barWidth),
    )
}

internal fun computeSharedPercentColumnStartX(
    availableRowWidth: Dp,
    mobileStyle: SignalIndicatorStyle,
    wifiStyle: SignalIndicatorStyle,
): Dp {
    val slotWidth = computeSharedSignalIndicatorSlotWidth(
        availableRowWidth = availableRowWidth,
        mobileStyle = mobileStyle,
        wifiStyle = wifiStyle,
    )
    return if (slotWidth > 0.dp) {
        SIGNAL_ICON_COLUMN_WIDTH + SIGNAL_COLUMN_GAP + slotWidth + SIGNAL_COLUMN_GAP
    } else {
        SIGNAL_ICON_COLUMN_WIDTH + SIGNAL_COLUMN_GAP
    }
}

internal fun cellularLeadingIconColor(
    percent: Float,
    inactiveColor: Color,
): Color = if (percent.coerceIn(0f, 100f) > 0f) PureWhite else inactiveColor

@Composable
internal fun CellularSignalIconGlyph(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    @Suppress("UNUSED_VARIABLE")
    val unusedPalette = paletteColors
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Spacer(
        modifier = modifier
            .size(SIGNAL_ICON_COLUMN_WIDTH)
            .drawWithCache {
                val padX = 1.5.dp.toPx()
                val padY = 2.dp.toPx()
                val drawW = (size.width - padX * 2f).coerceAtLeast(4f)
                val drawH = (size.height - padY * 2f).coerceAtLeast(4f)
                val barCount = 4
                val gap = 1.5.dp.toPx()
                val barW = ((drawW - gap * (barCount - 1)) / barCount).coerceAtLeast(1f)
                val corner = CornerRadius(barW * 0.45f, barW * 0.45f)
                val bottomY = size.height - padY
                val barTopLefts = Array(barCount) { i ->
                    val frac = (i + 1) / barCount.toFloat()
                    val h = drawH * (0.30f + 0.70f * frac)
                    Offset(padX + i * (barW + gap), bottomY - h)
                }
                val barSizes = Array(barCount) { i ->
                    val frac = (i + 1) / barCount.toFloat()
                    Size(barW, drawH * (0.30f + 0.70f * frac))
                }
                val baseContourPx = 1.6.dp.toPx()
                onDrawBehind {
                    val glyphColor = cellularLeadingIconColor(
                        percent = percentState.value,
                        inactiveColor = inactiveColor,
                    )
                    if (!isPreview) {
                        val graphicStyle = graphicStyleState.value
                        val outlineStroke = Stroke(
                            width = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(1.2f, 3.2f),
                            join = StrokeJoin.Round,
                            cap = StrokeCap.Round,
                        )
                        val shadowOffset = graphicStyle.shadowOffset
                        val shadowColor = graphicStyle.shadowColor
                        if (shadowOffset != null && shadowColor != null) {
                            translate(
                                left = shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                                top = shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                            ) {
                                for (i in 0 until barCount) {
                                    drawRoundRect(
                                        color = shadowColor,
                                        topLeft = barTopLefts[i],
                                        size = barSizes[i],
                                        cornerRadius = corner,
                                        style = outlineStroke,
                                    )
                                }
                            }
                        }
                        val glowColor = graphicStyle.glowColor
                        if (glowColor != null) {
                            val glowStroke = Stroke(
                                width = outlineStroke.width + 1.5.dp.toPx(),
                                join = StrokeJoin.Round,
                                cap = StrokeCap.Round,
                            )
                            for (i in 0 until barCount) {
                                drawRoundRect(
                                    color = glowColor,
                                    topLeft = barTopLefts[i],
                                    size = barSizes[i],
                                    cornerRadius = corner,
                                    style = glowStroke,
                                )
                            }
                        }
                        if (graphicStyle.hasOutline) {
                            for (i in 0 until barCount) {
                                drawRoundRect(
                                    color = graphicStyle.outlineColor,
                                    topLeft = barTopLefts[i],
                                    size = barSizes[i],
                                    cornerRadius = corner,
                                    style = outlineStroke,
                                )
                            }
                        }
                    }
                    for (i in 0 until barCount) {
                        drawRoundRect(
                            color = glyphColor,
                            topLeft = barTopLefts[i],
                            size = barSizes[i],
                            cornerRadius = corner,
                        )
                    }
                }
            },
    )
}

@Composable
internal fun CellularStyledSignalIndicator(
    style: SignalIndicatorStyle,
    signalPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    barWidth: Dp = SIGNAL_HORIZONTAL_BAR_MAX_WIDTH,
    displayedPercent: Int = signalPercentState.value.roundToInt().coerceIn(0, 100),
    isSignalLost: Boolean = displayedPercent <= 0,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    when (style) {
        SignalIndicatorStyle.CLASSIC -> SignalHorizontalBarCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            showBorder = false,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(barWidth)
                .height(SIGNAL_CLASSIC_BAR_HEIGHT),
        )

        SignalIndicatorStyle.STEPS -> SignalStepsCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(20.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.ARCS -> SignalArcsCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(22.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.SEGMENTS_4 -> SignalSegmentsCanvas(
            segmentCount = 4,
            percentState = signalPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(barWidth)
                .height(SIGNAL_SEGMENTS_BAR_HEIGHT),
        )

        SignalIndicatorStyle.DOTS_5 -> SignalDotsCanvas(
            dotCount = 5,
            percentState = signalPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(barWidth)
                .height(SIGNAL_DOTS_BAR_HEIGHT),
        )

        SignalIndicatorStyle.VERTICAL_BAR -> SignalVerticalBarCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(10.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.SLASHES -> SignalSlashesCanvas(
            slashCount = 5,
            percentState = signalPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(barWidth)
                .height(SIGNAL_SLASHES_BAR_HEIGHT),
        )

        SignalIndicatorStyle.DIGITS -> {
            val clampedPercent = displayedPercent.coerceIn(0, 100)
            val textColor = if (isSignalLost || clampedPercent <= 0) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                indicatorColorForPercent(signalPercentState.value, paletteColors)
            }
            LauncherStyledText(
                text = "$clampedPercent%",
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                textRenderSpec = textRenderSpec,
                maxLines = 1,
                softWrap = false,
                modifier = modifier
                    .widthIn(min = 20.dp)
                    .wrapContentHeight(Alignment.CenterVertically),
            )
        }

        SignalIndicatorStyle.CUBE -> SignalCubeCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier.size(SIGNAL_COMPACT_SQUARE_SIZE),
        )

        SignalIndicatorStyle.MOON -> SignalMoonCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier.size(SIGNAL_COMPACT_SQUARE_SIZE),
        )

        SignalIndicatorStyle.VORTEX -> SignalVortexCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier.size(SIGNAL_COMPACT_SQUARE_SIZE),
        )

        SignalIndicatorStyle.HONEYCOMB -> SignalHoneycombCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier.size(SIGNAL_COMPACT_SQUARE_SIZE),
        )
    }
}

@Composable
internal fun WifiStyledSignalIndicator(
    style: SignalIndicatorStyle,
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    barWidth: Dp = SIGNAL_HORIZONTAL_BAR_MAX_WIDTH,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    when (style) {
        SignalIndicatorStyle.CLASSIC -> SignalHorizontalBarCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            showBorder = false,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(barWidth)
                .height(SIGNAL_CLASSIC_BAR_HEIGHT),
        )

        SignalIndicatorStyle.SEGMENTS_4 -> SignalSegmentsCanvas(
            segmentCount = 4,
            percentState = percentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(barWidth)
                .height(SIGNAL_SEGMENTS_BAR_HEIGHT),
        )

        SignalIndicatorStyle.STEPS -> SignalStepsCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(24.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.DOTS_5 -> SignalDotsCanvas(
            dotCount = 5,
            percentState = percentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(barWidth)
                .height(SIGNAL_DOTS_BAR_HEIGHT),
        )

        SignalIndicatorStyle.VERTICAL_BAR -> SignalVerticalBarCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(10.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.ARCS -> SignalArcsCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(22.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.SLASHES -> SignalSlashesCanvas(
            slashCount = 5,
            percentState = percentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier
                .width(barWidth)
                .height(SIGNAL_SLASHES_BAR_HEIGHT),
        )

        SignalIndicatorStyle.DIGITS -> {
            val pct = percentState.value.roundToInt().coerceIn(0, 100)
            LauncherStyledText(
                text = "$pct%",
                style = MaterialTheme.typography.labelMedium,
                color = indicatorColorForPercent(percentState.value, paletteColors),
                textRenderSpec = textRenderSpec,
                maxLines = 1,
                softWrap = false,
                modifier = modifier.wrapContentHeight(Alignment.CenterVertically),
            )
        }

        SignalIndicatorStyle.CUBE -> SignalCubeCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier.size(SIGNAL_COMPACT_SQUARE_SIZE),
        )

        SignalIndicatorStyle.MOON -> SignalMoonCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier.size(SIGNAL_COMPACT_SQUARE_SIZE),
        )

        SignalIndicatorStyle.VORTEX -> SignalVortexCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier.size(SIGNAL_COMPACT_SQUARE_SIZE),
        )

        SignalIndicatorStyle.HONEYCOMB -> SignalHoneycombCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            textRenderSpec = textRenderSpec,
            isPreview = isPreview,
            modifier = modifier.size(SIGNAL_COMPACT_SQUARE_SIZE),
        )
    }
}

@Composable
internal fun SignalStylePreviewThumbnail(
    style: SignalIndicatorStyle,
    percent: Int,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    dimZeroPercent: Boolean = false,
) {
    val percentState = rememberUpdatedState(percent.coerceIn(0, 100).toFloat())
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        when (style) {
            SignalIndicatorStyle.CLASSIC -> SignalHorizontalBarCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                showBorder = false,
                isPreview = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .height(5.dp),
            )

            SignalIndicatorStyle.SEGMENTS_4 -> SignalSegmentsCanvas(
                segmentCount = 4,
                percentState = percentState,
                paletteColors = paletteColors,
                isPreview = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .height(7.dp),
            )

            SignalIndicatorStyle.STEPS -> SignalStepsCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                isPreview = true,
                modifier = Modifier
                    .width(26.dp)
                    .height(20.dp),
            )

            SignalIndicatorStyle.DOTS_5 -> SignalDotsCanvas(
                dotCount = 5,
                percentState = percentState,
                paletteColors = paletteColors,
                isPreview = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .height(9.dp),
            )

            SignalIndicatorStyle.VERTICAL_BAR -> SignalVerticalBarCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                isPreview = true,
                modifier = Modifier
                    .width(10.dp)
                    .height(26.dp),
            )

            SignalIndicatorStyle.ARCS -> SignalArcsCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                isPreview = true,
                modifier = Modifier.size(26.dp),
            )

            SignalIndicatorStyle.SLASHES -> SignalSlashesCanvas(
                slashCount = 5,
                percentState = percentState,
                paletteColors = paletteColors,
                isPreview = true,
                modifier = Modifier
                    .width(34.dp)
                    .height(16.dp),
            )

            SignalIndicatorStyle.DIGITS -> {
                val clamped = percent.coerceIn(0, 100)
                val color = if (dimZeroPercent && clamped <= 0) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    indicatorColorForPercent(clamped, paletteColors)
                }
                Text(
                    text = "$clamped%",
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            SignalIndicatorStyle.CUBE -> SignalCubeCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                isPreview = true,
                modifier = Modifier.size(24.dp),
            )

            SignalIndicatorStyle.MOON -> SignalMoonCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                isPreview = true,
                modifier = Modifier.size(24.dp),
            )

            SignalIndicatorStyle.VORTEX -> SignalVortexCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                isPreview = true,
                modifier = Modifier.size(22.dp),
            )

            SignalIndicatorStyle.HONEYCOMB -> SignalHoneycombCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                isPreview = true,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
internal fun SignalHorizontalBarCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    showBorder: Boolean,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Spacer(
        modifier = modifier.drawWithCache {
            val radiusPx = size.height * 0.5f
            val trackRadius = CornerRadius(radiusPx, radiusPx)
            val borderStroke = if (showBorder) Stroke(width = 0.85.dp.toPx()) else null
            val borderColor = PureWhite.copy(alpha = 0.22f)
            val baseContourPx = 1.05.dp.toPx()
            val innerRimStroke = Stroke(width = 0.7.dp.toPx())
            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val fraction = currentPercent / 100f
                if (isPreview) {
                    drawRoundRect(
                        color = DimTrack,
                        size = size,
                        cornerRadius = trackRadius,
                    )
                    if (fraction > 0f) {
                        val fillWidth = (size.width * fraction).coerceAtLeast(1f)
                        val fillRadiusPx = minOf(radiusPx, fillWidth * 0.5f)
                        drawRoundRect(
                            color = indicatorColorForPercent(currentPercent, paletteColors),
                            size = Size(width = fillWidth, height = size.height),
                            cornerRadius = CornerRadius(fillRadiusPx, fillRadiusPx),
                        )
                    }
                    if (borderStroke != null) {
                        drawRoundRect(
                            color = borderColor,
                            size = size,
                            cornerRadius = trackRadius,
                            style = borderStroke,
                        )
                    }
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.9f, 2.2f)
                val contourInset = contourPx * 0.5f
                val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                val contourSize = Size(
                    width = (size.width - contourPx).coerceAtLeast(1f),
                    height = (size.height - contourPx).coerceAtLeast(1f),
                )
                val contourRadius = CornerRadius((radiusPx - contourInset).coerceAtLeast(0f))

                val shadowOffset = graphicStyle.shadowOffset
                val shadowColor = graphicStyle.shadowColor
                if (shadowOffset != null && shadowColor != null) {
                    translate(
                        left = shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                        top = shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                    ) {
                        drawRoundRect(
                            color = shadowColor,
                            topLeft = Offset(contourInset, contourInset),
                            size = contourSize,
                            cornerRadius = contourRadius,
                            style = contourStroke,
                        )
                    }
                }

                drawRoundRect(
                    color = graphicStyle.unfilledFillColor,
                    size = size,
                    cornerRadius = trackRadius,
                )
                drawRoundRect(
                    color = graphicStyle.unfilledStrokeColor,
                    topLeft = Offset(contourInset, contourInset),
                    size = contourSize,
                    cornerRadius = contourRadius,
                    style = innerRimStroke,
                )

                if (fraction > 0f) {
                    val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                    val fillWidth = (size.width * fraction).coerceAtLeast(1f)
                    val fillRadiusPx = minOf(radiusPx, fillWidth * 0.5f)
                    val glowColor = graphicStyle.glowColor
                    if (glowColor != null) {
                        drawRoundRect(
                            color = glowColor,
                            size = Size(width = fillWidth, height = size.height),
                            cornerRadius = CornerRadius(fillRadiusPx, fillRadiusPx),
                            style = Stroke(width = contourPx + 1.8.dp.toPx()),
                        )
                    }
                    drawRoundRect(
                        color = activeColor,
                        size = Size(width = fillWidth, height = size.height),
                        cornerRadius = CornerRadius(fillRadiusPx, fillRadiusPx),
                    )
                    if (graphicStyle.hasOutline && fraction < 0.99f) {
                        val fillContourW = (fillWidth - contourPx).coerceAtLeast(1f)
                        drawRoundRect(
                            color = graphicStyle.outlineColor,
                            topLeft = Offset(contourInset, contourInset),
                            size = Size(width = fillContourW, height = contourSize.height),
                            cornerRadius = CornerRadius(minOf(contourRadius.x, fillContourW * 0.5f)),
                            style = contourStroke,
                        )
                    }
                }

                if (graphicStyle.hasOutline) {
                    drawRoundRect(
                        color = graphicStyle.outlineColor,
                        topLeft = Offset(contourInset, contourInset),
                        size = contourSize,
                        cornerRadius = contourRadius,
                        style = contourStroke,
                    )
                }
            }
        },
    )
}

@Composable
private fun SignalSegmentsCanvas(
    segmentCount: Int,
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Spacer(
        modifier = modifier.drawWithCache {
            val count = segmentCount.coerceAtLeast(1)
            val gap = (size.width * 0.045f).coerceIn(1.5.dp.toPx(), 3.dp.toPx())
            val segWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
            val cornerPx = minOf(size.height * 0.38f, segWidth * 0.38f)
            val segCorner = CornerRadius(cornerPx, cornerPx)
            val segSize = Size(segWidth, size.height)
            val segLefts = FloatArray(count) { i -> i * (segWidth + gap) }
            val segTopLefts = Array(count) { i -> Offset(segLefts[i], 0f) }
            val stepPercent = 100f / count
            val baseContourPx = 1.05.dp.toPx()
            val innerRimStroke = Stroke(width = 0.7.dp.toPx())

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                if (isPreview) {
                    for (i in 0 until count) {
                        drawRoundRect(
                            color = DimTrack,
                            topLeft = segTopLefts[i],
                            size = segSize,
                            cornerRadius = segCorner,
                        )
                        val fillFraction = ((currentPercent - i * stepPercent) / stepPercent).coerceIn(0f, 1f)
                        if (fillFraction > 0f) {
                            val fillW = (segWidth * fillFraction).coerceAtLeast(1f)
                            val fillCorner = minOf(cornerPx, fillW * 0.5f)
                            drawRoundRect(
                                color = activeColor,
                                topLeft = segTopLefts[i],
                                size = Size(fillW, size.height),
                                cornerRadius = CornerRadius(fillCorner, fillCorner),
                            )
                        }
                    }
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.9f, 2.2f)
                val contourInset = contourPx * 0.5f
                val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                val contourSegW = (segWidth - contourPx).coerceAtLeast(1f)
                val contourSegH = (size.height - contourPx).coerceAtLeast(1f)
                val contourSegSize = Size(contourSegW, contourSegH)
                val contourCorner = CornerRadius((cornerPx - contourInset).coerceAtLeast(0f))

                for (i in 0 until count) {
                    val segTopLeft = segTopLefts[i]
                    val contourTopLeft = Offset(segTopLeft.x + contourInset, contourInset)
                    val shadowOffset = graphicStyle.shadowOffset
                    val shadowColor = graphicStyle.shadowColor
                    if (shadowOffset != null && shadowColor != null) {
                        translate(
                            left = shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                            top = shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                        ) {
                            drawRoundRect(
                                color = shadowColor,
                                topLeft = contourTopLeft,
                                size = contourSegSize,
                                cornerRadius = contourCorner,
                                style = contourStroke,
                            )
                        }
                    }

                    drawRoundRect(
                        color = graphicStyle.unfilledFillColor,
                        topLeft = segTopLeft,
                        size = segSize,
                        cornerRadius = segCorner,
                    )
                    drawRoundRect(
                        color = graphicStyle.unfilledStrokeColor,
                        topLeft = contourTopLeft,
                        size = contourSegSize,
                        cornerRadius = contourCorner,
                        style = innerRimStroke,
                    )

                    val fillFraction = ((currentPercent - i * stepPercent) / stepPercent).coerceIn(0f, 1f)
                    if (fillFraction > 0f) {
                        val fillW = (segWidth * fillFraction).coerceAtLeast(1f)
                        val fillCorner = minOf(cornerPx, fillW * 0.5f)
                        val glowColor = graphicStyle.glowColor
                        if (glowColor != null) {
                            drawRoundRect(
                                color = glowColor,
                                topLeft = segTopLeft,
                                size = Size(fillW, size.height),
                                cornerRadius = CornerRadius(fillCorner, fillCorner),
                                style = Stroke(width = contourPx + 1.6.dp.toPx()),
                            )
                        }
                        drawRoundRect(
                            color = activeColor,
                            topLeft = segTopLeft,
                            size = Size(fillW, size.height),
                            cornerRadius = CornerRadius(fillCorner, fillCorner),
                        )
                    }

                    if (graphicStyle.hasOutline) {
                        drawRoundRect(
                            color = graphicStyle.outlineColor,
                            topLeft = contourTopLeft,
                            size = contourSegSize,
                            cornerRadius = contourCorner,
                            style = contourStroke,
                        )
                    }
                }
            }
        },
    )
}

@Composable
internal fun SignalStepsCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Spacer(
        modifier = modifier.drawWithCache {
            val barCount = 4
            val gap = 2.dp.toPx()
            val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1f)
            val cornerPx = minOf(1.5.dp.toPx(), barWidth * 0.5f)
            val trackCorner = CornerRadius(cornerPx, cornerPx)
            val stepPercent = 100f / barCount
            val barHeights = FloatArray(barCount) { i ->
                val heightFraction = (i + 1) / barCount.toFloat()
                size.height * (0.3f + 0.7f * heightFraction)
            }
            val barLefts = FloatArray(barCount) { i -> i * (barWidth + gap) }
            val barTopLefts = Array(barCount) { i ->
                Offset(barLefts[i], size.height - barHeights[i])
            }
            val barSizes = Array(barCount) { i -> Size(barWidth, barHeights[i]) }
            val baseContourPx = 1.0.dp.toPx()
            val innerRimStroke = Stroke(width = 0.65.dp.toPx())

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                if (isPreview) {
                    for (i in 0 until barCount) {
                        drawRoundRect(
                            color = DimTrack,
                            topLeft = barTopLefts[i],
                            size = barSizes[i],
                            cornerRadius = trackCorner,
                        )

                        val fillFraction = ((currentPercent - i * stepPercent) / stepPercent).coerceIn(0f, 1f)
                        if (fillFraction > 0f) {
                            val filledHeight = barHeights[i] * fillFraction
                            val filledTop = size.height - filledHeight
                            val fillCornerPx = minOf(cornerPx, filledHeight * 0.5f)
                            drawRoundRect(
                                color = activeColor,
                                topLeft = Offset(barLefts[i], filledTop),
                                size = Size(barWidth, filledHeight),
                                cornerRadius = CornerRadius(fillCornerPx, fillCornerPx),
                            )
                        }
                    }
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.85f, 2.0f)
                val contourInset = contourPx * 0.5f
                val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                val contourBarW = (barWidth - contourPx).coerceAtLeast(1f)
                val contourCorner = CornerRadius((cornerPx - contourInset).coerceAtLeast(0f))

                for (i in 0 until barCount) {
                    val contourTopLeft = Offset(barTopLefts[i].x + contourInset, barTopLefts[i].y + contourInset)
                    val contourBarSize = Size(contourBarW, (barHeights[i] - contourPx).coerceAtLeast(1f))

                    val shadowOffset = graphicStyle.shadowOffset
                    val shadowColor = graphicStyle.shadowColor
                    if (shadowOffset != null && shadowColor != null) {
                        translate(
                            left = shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                            top = shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                        ) {
                            drawRoundRect(
                                color = shadowColor,
                                topLeft = contourTopLeft,
                                size = contourBarSize,
                                cornerRadius = contourCorner,
                                style = contourStroke,
                            )
                        }
                    }

                    drawRoundRect(
                        color = graphicStyle.unfilledFillColor,
                        topLeft = barTopLefts[i],
                        size = barSizes[i],
                        cornerRadius = trackCorner,
                    )
                    drawRoundRect(
                        color = graphicStyle.unfilledStrokeColor,
                        topLeft = contourTopLeft,
                        size = contourBarSize,
                        cornerRadius = contourCorner,
                        style = innerRimStroke,
                    )

                    val fillFraction = ((currentPercent - i * stepPercent) / stepPercent).coerceIn(0f, 1f)
                    if (fillFraction > 0f) {
                        val filledHeight = barHeights[i] * fillFraction
                        val filledTop = size.height - filledHeight
                        val fillCornerPx = minOf(cornerPx, filledHeight * 0.5f)
                        val glowColor = graphicStyle.glowColor
                        if (glowColor != null) {
                            drawRoundRect(
                                color = glowColor,
                                topLeft = Offset(barLefts[i], filledTop),
                                size = Size(barWidth, filledHeight),
                                cornerRadius = CornerRadius(fillCornerPx, fillCornerPx),
                                style = Stroke(width = contourPx + 1.4.dp.toPx()),
                            )
                        }
                        drawRoundRect(
                            color = activeColor,
                            topLeft = Offset(barLefts[i], filledTop),
                            size = Size(barWidth, filledHeight),
                            cornerRadius = CornerRadius(fillCornerPx, fillCornerPx),
                        )
                    }

                    if (graphicStyle.hasOutline) {
                        drawRoundRect(
                            color = graphicStyle.outlineColor,
                            topLeft = contourTopLeft,
                            size = contourBarSize,
                            cornerRadius = contourCorner,
                            style = contourStroke,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun SignalDotsCanvas(
    dotCount: Int,
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Spacer(
        modifier = modifier.drawWithCache {
            val count = dotCount.coerceAtLeast(1)
            val stepX = size.width / count
            val radius = minOf(stepX * 0.34f, size.height * 0.44f).coerceAtLeast(1f)
            val cy = size.height * 0.5f
            val centers = Array(count) { i -> Offset(stepX * (i + 0.5f), cy) }
            val stepPercent = 100f / count
            val baseContourPx = 1.05.dp.toPx()
            val innerRimStroke = Stroke(width = 0.7.dp.toPx())

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                if (isPreview) {
                    for (i in 0 until count) {
                        drawCircle(
                            color = DimTrack,
                            radius = radius,
                            center = centers[i],
                        )
                        val fillFraction = ((currentPercent - i * stepPercent) / stepPercent).coerceIn(0f, 1f)
                        if (fillFraction > 0f) {
                            val activeRadius = radius * (0.48f + 0.52f * fillFraction)
                            val activeAlpha = (0.42f + 0.58f * fillFraction).coerceIn(0f, 1f)
                            drawCircle(
                                color = activeColor.copy(alpha = activeAlpha),
                                radius = activeRadius,
                                center = centers[i],
                            )
                        }
                    }
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.9f, 2.2f)
                val contourStroke = Stroke(width = contourPx)
                val contourRadius = (radius - contourPx * 0.5f).coerceAtLeast(0.8f)

                for (i in 0 until count) {
                    val shadowOffset = graphicStyle.shadowOffset
                    val shadowColor = graphicStyle.shadowColor
                    if (shadowOffset != null && shadowColor != null) {
                        drawCircle(
                            color = shadowColor,
                            radius = contourRadius,
                            center = centers[i] + Offset(
                                shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                                shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                            ),
                            style = contourStroke,
                        )
                    }

                    drawCircle(
                        color = graphicStyle.unfilledFillColor,
                        radius = radius,
                        center = centers[i],
                    )
                    drawCircle(
                        color = graphicStyle.unfilledStrokeColor,
                        radius = contourRadius,
                        center = centers[i],
                        style = innerRimStroke,
                    )

                    val fillFraction = ((currentPercent - i * stepPercent) / stepPercent).coerceIn(0f, 1f)
                    if (fillFraction > 0f) {
                        val activeRadius = radius * (0.48f + 0.52f * fillFraction)
                        val activeAlpha = (0.50f + 0.50f * fillFraction).coerceIn(0f, 1f)
                        val glowColor = graphicStyle.glowColor
                        if (glowColor != null) {
                            drawCircle(
                                color = glowColor,
                                radius = (activeRadius + 1.2.dp.toPx()).coerceAtMost(radius * 1.3f),
                                center = centers[i],
                            )
                        }
                        drawCircle(
                            color = activeColor.copy(alpha = activeAlpha),
                            radius = activeRadius,
                            center = centers[i],
                        )
                    }

                    if (graphicStyle.hasOutline) {
                        drawCircle(
                            color = graphicStyle.outlineColor,
                            radius = contourRadius,
                            center = centers[i],
                            style = contourStroke,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun SignalVerticalBarCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Spacer(
        modifier = modifier.drawWithCache {
            val barWidth = minOf(size.width, 6.dp.toPx()).coerceAtLeast(2f)
            val barLeft = (size.width - barWidth) * 0.5f
            val barTopLeft = Offset(barLeft, 0f)
            val barSize = Size(barWidth, size.height)
            val radiusPx = barWidth * 0.5f
            val corner = CornerRadius(radiusPx, radiusPx)
            val borderStroke = Stroke(width = 0.85.dp.toPx())
            val borderColor = PureWhite.copy(alpha = 0.22f)
            val baseContourPx = 1.05.dp.toPx()

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val fraction = currentPercent / 100f
                if (isPreview) {
                    drawRoundRect(
                        color = DimTrack,
                        topLeft = barTopLeft,
                        size = barSize,
                        cornerRadius = corner,
                    )
                    if (fraction > 0f) {
                        val fillH = (size.height * fraction).coerceAtLeast(1f)
                        val fillTop = size.height - fillH
                        val fillCornerPx = minOf(radiusPx, fillH * 0.5f)
                        drawRoundRect(
                            color = indicatorColorForPercent(currentPercent, paletteColors),
                            topLeft = Offset(barLeft, fillTop),
                            size = Size(barWidth, fillH),
                            cornerRadius = CornerRadius(fillCornerPx, fillCornerPx),
                        )
                    }
                    drawRoundRect(
                        color = borderColor,
                        topLeft = barTopLeft,
                        size = barSize,
                        cornerRadius = corner,
                        style = borderStroke,
                    )
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.9f, 2.2f)
                val contourInset = contourPx * 0.5f
                val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                val contourTopLeft = Offset(barLeft + contourInset, contourInset)
                val contourSize = Size(
                    width = (barWidth - contourPx).coerceAtLeast(1f),
                    height = (size.height - contourPx).coerceAtLeast(1f),
                )
                val contourRadius = CornerRadius((radiusPx - contourInset).coerceAtLeast(0f))

                val shadowOffset = graphicStyle.shadowOffset
                val shadowColor = graphicStyle.shadowColor
                if (shadowOffset != null && shadowColor != null) {
                    translate(
                        left = shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                        top = shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                    ) {
                        drawRoundRect(
                            color = shadowColor,
                            topLeft = contourTopLeft,
                            size = contourSize,
                            cornerRadius = contourRadius,
                            style = contourStroke,
                        )
                    }
                }

                drawRoundRect(
                    color = graphicStyle.unfilledFillColor,
                    topLeft = barTopLeft,
                    size = barSize,
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = graphicStyle.unfilledStrokeColor,
                    topLeft = contourTopLeft,
                    size = contourSize,
                    cornerRadius = contourRadius,
                    style = borderStroke,
                )

                if (fraction > 0f) {
                    val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                    val fillH = (size.height * fraction).coerceAtLeast(1f)
                    val fillTop = size.height - fillH
                    val fillCornerPx = minOf(radiusPx, fillH * 0.5f)
                    val glowColor = graphicStyle.glowColor
                    if (glowColor != null) {
                        drawRoundRect(
                            color = glowColor,
                            topLeft = Offset(barLeft, fillTop),
                            size = Size(barWidth, fillH),
                            cornerRadius = CornerRadius(fillCornerPx, fillCornerPx),
                            style = Stroke(width = contourPx + 1.5.dp.toPx()),
                        )
                    }
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(barLeft, fillTop),
                        size = Size(barWidth, fillH),
                        cornerRadius = CornerRadius(fillCornerPx, fillCornerPx),
                    )
                }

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
        },
    )
}

@Composable
private fun SignalArcsCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    val layerModifier = if (isPreview) {
        modifier
    } else {
        modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    }
    Spacer(
        modifier = layerModifier.drawWithCache {
            val strokePx = minOf(size.minDimension * 0.14f, 2.2.dp.toPx()).coerceAtLeast(1.2f)
            val arcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            val originX = size.width * 0.5f
            val originY = size.height - strokePx * 0.9f
            val dotRadius = strokePx * 0.72f
            val dotCenter = Offset(originX, originY)

            val maxR = minOf(size.height - strokePx * 1.4f, size.width * 0.64f).coerceAtLeast(4f)
            val arcRadii = floatArrayOf(maxR * 0.40f, maxR * 0.70f, maxR)
            val arcTopLefts = Array(3) { i ->
                val r = arcRadii[i]
                Offset(originX - r, originY - r)
            }
            val arcSizes = Array(3) { i ->
                val d = arcRadii[i] * 2f
                Size(d, d)
            }
            val baseRimPx = 1.4.dp.toPx()

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)

                if (isPreview) {
                    drawCircle(color = DimTrack, radius = dotRadius, center = dotCenter)
                    val dotFill = (currentPercent / 25f).coerceIn(0f, 1f)
                    if (dotFill > 0f) {
                        drawCircle(
                            color = activeColor.copy(alpha = dotFill),
                            radius = dotRadius,
                            center = dotCenter,
                        )
                    }
                    for (i in 0 until 3) {
                        drawArc(
                            color = DimTrack,
                            startAngle = -135f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = arcTopLefts[i],
                            size = arcSizes[i],
                            style = arcStroke,
                        )
                        val tierStart = (i + 1) * 25f
                        val arcFill = ((currentPercent - tierStart) / 25f).coerceIn(0f, 1f)
                        if (arcFill > 0f) {
                            drawArc(
                                color = activeColor.copy(alpha = arcFill),
                                startAngle = -135f,
                                sweepAngle = 90f,
                                useCenter = false,
                                topLeft = arcTopLefts[i],
                                size = arcSizes[i],
                                style = arcStroke,
                            )
                        }
                    }
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val rimExtra = (baseRimPx * graphicStyle.outlineWidthMultiplier).coerceIn(1.1f, 2.8f)
                val outerArcStroke = Stroke(width = strokePx + rimExtra, cap = StrokeCap.Round)
                val clearArcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                val outerDotRadius = dotRadius + rimExtra * 0.5f

                // Unfilled outlined channel (dark border only in OUTLINE mode; light rim always)
                if (graphicStyle.hasOutline) {
                    drawCircle(color = graphicStyle.outlineColor, radius = outerDotRadius, center = dotCenter)
                    drawCircle(color = Color.Transparent, radius = dotRadius, center = dotCenter, blendMode = BlendMode.Clear)
                }
                drawCircle(color = graphicStyle.unfilledStrokeColor, radius = dotRadius, center = dotCenter)

                for (i in 0 until 3) {
                    if (graphicStyle.hasOutline) {
                        drawArc(
                            color = graphicStyle.outlineColor,
                            startAngle = -135f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = arcTopLefts[i],
                            size = arcSizes[i],
                            style = outerArcStroke,
                        )
                        drawArc(
                            color = Color.Transparent,
                            startAngle = -135f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = arcTopLefts[i],
                            size = arcSizes[i],
                            style = clearArcStroke,
                            blendMode = BlendMode.Clear,
                        )
                    }
                    drawArc(
                        color = graphicStyle.unfilledStrokeColor,
                        startAngle = -135f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = arcTopLefts[i],
                        size = arcSizes[i],
                        style = arcStroke,
                    )
                }

                val dotFill = (currentPercent / 25f).coerceIn(0f, 1f)
                if (dotFill > 0f) {
                    val glowColor = graphicStyle.glowColor
                    if (glowColor != null) {
                        drawCircle(color = glowColor, radius = outerDotRadius + 1.dp.toPx(), center = dotCenter)
                    }
                    drawCircle(
                        color = activeColor.copy(alpha = dotFill),
                        radius = dotRadius,
                        center = dotCenter,
                    )
                }

                for (i in 0 until 3) {
                    val tierStart = (i + 1) * 25f
                    val arcFill = ((currentPercent - tierStart) / 25f).coerceIn(0f, 1f)
                    if (arcFill > 0f) {
                        val glowColor = graphicStyle.glowColor
                        if (glowColor != null) {
                            drawArc(
                                color = glowColor,
                                startAngle = -135f,
                                sweepAngle = 90f,
                                useCenter = false,
                                topLeft = arcTopLefts[i],
                                size = arcSizes[i],
                                style = outerArcStroke,
                            )
                        }
                        drawArc(
                            color = activeColor.copy(alpha = arcFill),
                            startAngle = -135f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = arcTopLefts[i],
                            size = arcSizes[i],
                            style = arcStroke,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun SignalSlashesCanvas(
    slashCount: Int,
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    val layerModifier = if (isPreview) {
        modifier
    } else {
        modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    }
    Spacer(
        modifier = layerModifier.drawWithCache {
            val count = slashCount.coerceAtLeast(1)
            val strokePx = minOf(size.height * 0.20f, 2.5.dp.toPx()).coerceAtLeast(1.3f)
            val halfStroke = strokePx * 0.5f
            val slantDx = minOf(size.height * 0.34f, size.width / (count * 2.2f)).coerceAtLeast(2f)
            val usableW = (size.width - strokePx - slantDx).coerceAtLeast(1f)
            val stepX = if (count > 1) usableW / (count - 1) else 0f
            val topY = halfStroke
            val bottomY = (size.height - halfStroke).coerceAtLeast(topY + 1f)
            val dy = topY - bottomY

            val starts = Array(count) { i ->
                Offset(halfStroke + i * stepX, bottomY)
            }
            val ends = Array(count) { i ->
                Offset(halfStroke + i * stepX + slantDx, topY)
            }
            val stepPercent = 100f / count
            val baseRimPx = 1.5.dp.toPx()

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                if (isPreview) {
                    for (i in 0 until count) {
                        val s = starts[i]
                        val e = ends[i]
                        drawLine(
                            color = DimTrack,
                            start = s,
                            end = e,
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round,
                        )
                        val fillFraction = ((currentPercent - i * stepPercent) / stepPercent).coerceIn(0f, 1f)
                        if (fillFraction > 0f) {
                            drawLine(
                                color = activeColor,
                                start = s,
                                end = Offset(s.x + slantDx * fillFraction, s.y + dy * fillFraction),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val rimExtra = (baseRimPx * graphicStyle.outlineWidthMultiplier).coerceIn(1.2f, 2.8f)
                val outerWidth = strokePx + rimExtra

                for (i in 0 until count) {
                    val s = starts[i]
                    val e = ends[i]
                    val shadowOffset = graphicStyle.shadowOffset
                    val shadowColor = graphicStyle.shadowColor
                    if (shadowOffset != null && shadowColor != null) {
                        val off = Offset(
                            shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                            shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                        )
                        drawLine(
                            color = shadowColor,
                            start = s + off,
                            end = e + off,
                            strokeWidth = outerWidth,
                            cap = StrokeCap.Round,
                        )
                    }
                    if (graphicStyle.hasOutline) {
                        drawLine(
                            color = graphicStyle.outlineColor,
                            start = s,
                            end = e,
                            strokeWidth = outerWidth,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = Color.Transparent,
                            start = s,
                            end = e,
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round,
                            blendMode = BlendMode.Clear,
                        )
                    }
                    drawLine(
                        color = graphicStyle.unfilledStrokeColor,
                        start = s,
                        end = e,
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                    )

                    val fillFraction = ((currentPercent - i * stepPercent) / stepPercent).coerceIn(0f, 1f)
                    if (fillFraction > 0f) {
                        val activeEnd = Offset(s.x + slantDx * fillFraction, s.y + dy * fillFraction)
                        val glowColor = graphicStyle.glowColor
                        if (glowColor != null) {
                            drawLine(
                                color = glowColor,
                                start = s,
                                end = activeEnd,
                                strokeWidth = outerWidth + 1.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                        drawLine(
                            color = activeColor,
                            start = s,
                            end = activeEnd,
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        },
    )
}

@Composable
internal fun SignalCubeCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Spacer(
        modifier = modifier.drawWithCache {
            val outlineStrokePx = minOf(size.minDimension * 0.08f, 1.5.dp.toPx()).coerceAtLeast(1.1f)
            val seamStrokePx = minOf(size.minDimension * 0.07f, 1.3.dp.toPx()).coerceAtLeast(1.0f)
            val outlineStroke = Stroke(width = outlineStrokePx, join = StrokeJoin.Round, cap = StrokeCap.Round)
            val seamStroke = Stroke(width = seamStrokePx, join = StrokeJoin.Round, cap = StrokeCap.Round)
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val radius = (size.minDimension * 0.5f - outlineStrokePx * 0.75f).coerceAtLeast(3f)
            val cos30 = 0.8660254f
            val dx = radius * cos30
            val dy = radius * 0.5f

            val top = Offset(cx, cy - radius)
            val topRight = Offset(cx + dx, cy - dy)
            val bottomRight = Offset(cx + dx, cy + dy)
            val bottom = Offset(cx, cy + radius)
            val bottomLeft = Offset(cx - dx, cy + dy)
            val topLeft = Offset(cx - dx, cy - dy)
            val center = Offset(cx, cy)

            val outerHex = Path().apply {
                moveTo(top.x, top.y)
                lineTo(topRight.x, topRight.y)
                lineTo(bottomRight.x, bottomRight.y)
                lineTo(bottom.x, bottom.y)
                lineTo(bottomLeft.x, bottomLeft.y)
                lineTo(topLeft.x, topLeft.y)
                close()
            }
            val topFace = Path().apply {
                moveTo(top.x, top.y)
                lineTo(topRight.x, topRight.y)
                lineTo(center.x, center.y)
                lineTo(topLeft.x, topLeft.y)
                close()
            }
            val leftFace = Path().apply {
                moveTo(topLeft.x, topLeft.y)
                lineTo(center.x, center.y)
                lineTo(bottom.x, bottom.y)
                lineTo(bottomLeft.x, bottomLeft.y)
                close()
            }
            val rightFace = Path().apply {
                moveTo(center.x, center.y)
                lineTo(topRight.x, topRight.y)
                lineTo(bottomRight.x, bottomRight.y)
                lineTo(bottom.x, bottom.y)
                close()
            }
            val seamColor = VoidBlack.copy(alpha = 0.88f)

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val step = signalDiscreteStep(currentPercent)
                if (isPreview) {
                    if (step == 0) {
                        drawPath(path = outerHex, color = DimOutlineColor, style = outlineStroke)
                        return@onDrawBehind
                    }

                    val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                    when (step) {
                        1 -> {
                            drawPath(path = topFace, color = DimTrack)
                            drawPath(path = rightFace, color = DimTrack)
                            drawPath(path = leftFace, color = activeColor)
                            drawPath(path = outerHex, color = DimOutlineColor, style = outlineStroke)
                        }

                        2 -> {
                            drawPath(path = topFace, color = DimTrack)
                            drawPath(path = leftFace, color = activeColor)
                            drawPath(path = rightFace, color = activeColor)
                            drawPath(path = outerHex, color = DimOutlineColor, style = outlineStroke)
                        }

                        3 -> {
                            val dimFill = activeColor.copy(alpha = 0.58f)
                            drawPath(path = topFace, color = dimFill)
                            drawPath(path = leftFace, color = dimFill)
                            drawPath(path = rightFace, color = dimFill)
                        }

                        else -> {
                            drawPath(path = topFace, color = activeColor)
                            drawPath(path = leftFace, color = activeColor)
                            drawPath(path = rightFace, color = activeColor)
                        }
                    }

                    drawLine(color = seamColor, start = center, end = topLeft, strokeWidth = seamStroke.width, cap = StrokeCap.Round)
                    drawLine(color = seamColor, start = center, end = topRight, strokeWidth = seamStroke.width, cap = StrokeCap.Round)
                    drawLine(color = seamColor, start = center, end = bottom, strokeWidth = seamStroke.width, cap = StrokeCap.Round)
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val scaledOutlinePx = (outlineStrokePx * graphicStyle.outlineWidthMultiplier).coerceIn(outlineStrokePx, 3.dp.toPx())
                val scaledOutlineStroke = Stroke(width = scaledOutlinePx, join = StrokeJoin.Round, cap = StrokeCap.Round)
                val lightRimStroke = Stroke(width = (outlineStrokePx * 0.7f).coerceAtLeast(0.8f), join = StrokeJoin.Round, cap = StrokeCap.Round)

                val shadowOffset = graphicStyle.shadowOffset
                val shadowColor = graphicStyle.shadowColor
                if (shadowOffset != null && shadowColor != null) {
                    translate(
                        left = shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                        top = shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                    ) {
                        drawPath(path = outerHex, color = shadowColor, style = scaledOutlineStroke)
                    }
                }
                val glowColor = graphicStyle.glowColor
                if (glowColor != null && step > 0) {
                    drawPath(
                        path = outerHex,
                        color = glowColor,
                        style = Stroke(width = scaledOutlinePx + 1.5.dp.toPx(), join = StrokeJoin.Round),
                    )
                }

                if (step == 0) {
                    drawPath(path = outerHex, color = graphicStyle.unfilledFillColor)
                    if (graphicStyle.hasOutline) {
                        drawPath(path = outerHex, color = graphicStyle.outlineColor, style = scaledOutlineStroke)
                    }
                    drawPath(path = outerHex, color = graphicStyle.unfilledStrokeColor, style = lightRimStroke)
                    return@onDrawBehind
                }

                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                when (step) {
                    1 -> {
                        drawPath(path = topFace, color = graphicStyle.unfilledFillColor)
                        drawPath(path = rightFace, color = graphicStyle.unfilledFillColor)
                        drawPath(path = leftFace, color = activeColor)
                    }

                    2 -> {
                        drawPath(path = topFace, color = graphicStyle.unfilledFillColor)
                        drawPath(path = leftFace, color = activeColor)
                        drawPath(path = rightFace, color = activeColor)
                    }

                    3 -> {
                        val dimFill = activeColor.copy(alpha = 0.58f)
                        drawPath(path = topFace, color = dimFill)
                        drawPath(path = leftFace, color = dimFill)
                        drawPath(path = rightFace, color = dimFill)
                    }

                    else -> {
                        drawPath(path = topFace, color = activeColor)
                        drawPath(path = leftFace, color = activeColor)
                        drawPath(path = rightFace, color = activeColor)
                    }
                }

                if (graphicStyle.hasOutline) {
                    drawPath(path = outerHex, color = graphicStyle.outlineColor, style = scaledOutlineStroke)
                }
                if (step <= 2 || !graphicStyle.hasOutline) {
                    drawPath(path = outerHex, color = graphicStyle.unfilledStrokeColor, style = lightRimStroke)
                }
                val effectiveSeam = if (graphicStyle.hasOutline) {
                    graphicStyle.outlineColor.copy(alpha = graphicStyle.outlineColor.alpha.coerceAtLeast(0.84f))
                } else {
                    graphicStyle.unfilledStrokeColor
                }
                drawLine(color = effectiveSeam, start = center, end = topLeft, strokeWidth = seamStroke.width, cap = StrokeCap.Round)
                drawLine(color = effectiveSeam, start = center, end = topRight, strokeWidth = seamStroke.width, cap = StrokeCap.Round)
                drawLine(color = effectiveSeam, start = center, end = bottom, strokeWidth = seamStroke.width, cap = StrokeCap.Round)
            }
        },
    )
}

internal fun buildSignalMoonPhasePath(
    step: Int,
    cx: Float,
    cy: Float,
    radius: Float,
): Path? {
    val circleRect = Rect(cx - radius, cy - radius, cx + radius, cy + radius)
    return when (step) {
        1 -> {
            val crescentRx = radius * 0.54f
            val crescentInnerRect = Rect(cx - crescentRx, cy - radius, cx + crescentRx, cy + radius)
            Path().apply {
                moveTo(cx, cy - radius)
                arcTo(circleRect, startAngleDegrees = -90f, sweepAngleDegrees = 180f, forceMoveTo = false)
                arcTo(crescentInnerRect, startAngleDegrees = 90f, sweepAngleDegrees = -180f, forceMoveTo = false)
                close()
            }
        }

        2 -> {
            Path().apply {
                moveTo(cx, cy - radius)
                arcTo(circleRect, startAngleDegrees = -90f, sweepAngleDegrees = 180f, forceMoveTo = false)
                lineTo(cx, cy - radius)
                close()
            }
        }

        3 -> {
            val gibbousRx = radius * 0.50f
            val gibbousInnerRect = Rect(cx - gibbousRx, cy - radius, cx + gibbousRx, cy + radius)
            Path().apply {
                moveTo(cx, cy - radius)
                arcTo(circleRect, startAngleDegrees = -90f, sweepAngleDegrees = 180f, forceMoveTo = false)
                arcTo(gibbousInnerRect, startAngleDegrees = 90f, sweepAngleDegrees = 180f, forceMoveTo = false)
                close()
            }
        }

        else -> null
    }
}

@Composable
internal fun SignalMoonCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Spacer(
        modifier = modifier.drawWithCache {
            val strokePx = minOf(size.minDimension * 0.08f, 1.5.dp.toPx()).coerceAtLeast(1.1f)
            val outlineStroke = Stroke(width = strokePx)
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val center = Offset(cx, cy)
            val radius = (size.minDimension * 0.5f - strokePx * 0.75f).coerceAtLeast(3f)
            val crescentPath = buildSignalMoonPhasePath(1, cx, cy, radius)!!
            val halfPath = buildSignalMoonPhasePath(2, cx, cy, radius)!!
            val gibbousPath = buildSignalMoonPhasePath(3, cx, cy, radius)!!

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val step = signalDiscreteStep(currentPercent)
                if (isPreview) {
                    if (step == 0) {
                        drawCircle(color = DimOutlineColor, radius = radius, center = center, style = outlineStroke)
                        return@onDrawBehind
                    }

                    val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                    when (step) {
                        1 -> {
                            drawCircle(color = DimTrack, radius = radius, center = center)
                            drawPath(path = crescentPath, color = activeColor)
                            drawCircle(color = DimOutlineColor, radius = radius, center = center, style = outlineStroke)
                        }

                        2 -> {
                            drawCircle(color = DimTrack, radius = radius, center = center)
                            drawPath(path = halfPath, color = activeColor)
                            drawCircle(color = DimOutlineColor, radius = radius, center = center, style = outlineStroke)
                        }

                        3 -> {
                            drawCircle(color = DimTrack, radius = radius, center = center)
                            drawPath(path = gibbousPath, color = activeColor)
                            drawCircle(color = DimOutlineColor, radius = radius, center = center, style = outlineStroke)
                        }

                        else -> {
                            drawCircle(color = activeColor, radius = radius, center = center)
                        }
                    }
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val scaledStrokePx = (strokePx * graphicStyle.outlineWidthMultiplier).coerceIn(strokePx, 2.8.dp.toPx())
                val darkRingStroke = Stroke(width = scaledStrokePx)
                val lightRimStroke = Stroke(width = (strokePx * 0.7f).coerceAtLeast(0.8f))

                val shadowOffset = graphicStyle.shadowOffset
                val shadowColor = graphicStyle.shadowColor
                if (shadowOffset != null && shadowColor != null) {
                    drawCircle(
                        color = shadowColor,
                        radius = radius,
                        center = center + Offset(
                            shadowOffset.x.coerceIn(0.5f, 2.dp.toPx()),
                            shadowOffset.y.coerceIn(0.5f, 2.dp.toPx()),
                        ),
                        style = darkRingStroke,
                    )
                }
                val glowColor = graphicStyle.glowColor
                if (glowColor != null && step > 0) {
                    drawCircle(
                        color = glowColor,
                        radius = radius,
                        center = center,
                        style = Stroke(width = scaledStrokePx + 1.4.dp.toPx()),
                    )
                }

                if (step == 0) {
                    drawCircle(color = graphicStyle.unfilledFillColor, radius = radius, center = center)
                    if (graphicStyle.hasOutline) {
                        drawCircle(color = graphicStyle.outlineColor, radius = radius, center = center, style = darkRingStroke)
                    }
                    drawCircle(color = graphicStyle.unfilledStrokeColor, radius = radius, center = center, style = lightRimStroke)
                    return@onDrawBehind
                }

                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                when (step) {
                    1 -> {
                        drawCircle(color = graphicStyle.unfilledFillColor, radius = radius, center = center)
                        drawPath(path = crescentPath, color = activeColor)
                        if (graphicStyle.hasOutline) {
                            drawCircle(color = graphicStyle.outlineColor, radius = radius, center = center, style = darkRingStroke)
                        }
                        drawCircle(color = graphicStyle.unfilledStrokeColor, radius = radius, center = center, style = lightRimStroke)
                    }

                    2 -> {
                        drawCircle(color = graphicStyle.unfilledFillColor, radius = radius, center = center)
                        drawPath(path = halfPath, color = activeColor)
                        if (graphicStyle.hasOutline) {
                            drawCircle(color = graphicStyle.outlineColor, radius = radius, center = center, style = darkRingStroke)
                        }
                        drawCircle(color = graphicStyle.unfilledStrokeColor, radius = radius, center = center, style = lightRimStroke)
                    }

                    3 -> {
                        drawCircle(color = graphicStyle.unfilledFillColor, radius = radius, center = center)
                        drawPath(path = gibbousPath, color = activeColor)
                        if (graphicStyle.hasOutline) {
                            drawCircle(color = graphicStyle.outlineColor, radius = radius, center = center, style = darkRingStroke)
                        }
                        drawCircle(color = graphicStyle.unfilledStrokeColor, radius = radius, center = center, style = lightRimStroke)
                    }

                    else -> {
                        drawCircle(color = activeColor, radius = radius, center = center)
                        if (graphicStyle.hasOutline) {
                            drawCircle(color = graphicStyle.outlineColor, radius = radius, center = center, style = darkRingStroke)
                        }
                    }
                }
            }
        },
    )
}

internal const val SIGNAL_VORTEX_MAX_TURNS = 2.6f

internal fun signalVortexActiveTurns(percent: Float): Float {
    val clamped = percent.coerceIn(0f, 100f)
    return when {
        clamped <= 0f -> 0f
        clamped <= 25f -> (clamped / 25f) * 1.0f
        clamped <= 50f -> 1.0f + ((clamped - 25f) / 25f) * 0.7f
        clamped <= 75f -> 1.7f + ((clamped - 50f) / 25f) * 0.5f
        else -> 2.2f + ((clamped - 75f) / 25f) * 0.4f
    }
}

internal data class VortexStrokeParams(
    val strokePx: Float,
    val dotRadiusPx: Float,
    val maxRadiusPx: Float,
    val radialPitchPx: Float,
)

internal fun computeSignalVortexStrokeParams(
    minDimensionPx: Float,
    strokeCapLimitPx: Float,
): VortexStrokeParams {
    val strokePx = minOf(strokeCapLimitPx, minDimensionPx * 0.074f).coerceAtLeast(1.1f)
    val dotRadiusPx = strokePx * 0.68f
    val maxRadiusPx = (minDimensionPx * 0.5f - strokePx * 0.55f).coerceAtLeast(3f)
    val radialPitchPx = maxRadiusPx / SIGNAL_VORTEX_MAX_TURNS
    return VortexStrokeParams(
        strokePx = strokePx,
        dotRadiusPx = dotRadiusPx,
        maxRadiusPx = maxRadiusPx,
        radialPitchPx = radialPitchPx,
    )
}

internal fun computeSignalVortexPoints(
    cx: Float,
    cy: Float,
    maxRadius: Float,
    startTurn: Float,
    endTurn: Float,
    samplesPerTurn: Int = 96,
): List<Offset> {
    if (endTurn <= startTurn) return emptyList()
    val span = endTurn - startTurn
    val steps = (span * samplesPerTurn).roundToInt().coerceAtLeast(8)
    return List(steps + 1) { index ->
        val turn = startTurn + span * (index / steps.toFloat())
        val radius = maxRadius * (turn / SIGNAL_VORTEX_MAX_TURNS)
        val angleRad = (-PI * 0.5) + turn * (2.0 * PI)
        Offset(
            x = cx + (radius * cos(angleRad)).toFloat(),
            y = cy + (radius * sin(angleRad)).toFloat(),
        )
    }
}

internal fun buildSignalVortexPath(
    cx: Float,
    cy: Float,
    maxRadius: Float,
    startTurn: Float,
    endTurn: Float,
    samplesPerTurn: Int = 96,
): Path? {
    val points = computeSignalVortexPoints(
        cx = cx,
        cy = cy,
        maxRadius = maxRadius,
        startTurn = startTurn,
        endTurn = endTurn,
        samplesPerTurn = samplesPerTurn,
    )
    if (points.size < 2) return null
    return Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
            lineTo(points[i].x, points[i].y)
        }
    }
}

@Composable
internal fun SignalVortexCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    val layerModifier = if (isPreview) {
        modifier
    } else {
        modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    }
    Spacer(
        modifier = layerModifier.drawWithCache {
            val params = computeSignalVortexStrokeParams(
                minDimensionPx = size.minDimension,
                strokeCapLimitPx = 1.8.dp.toPx(),
            )
            val stroke = Stroke(
                width = params.strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val center = Offset(cx, cy)
            val baseRimPx = 1.4.dp.toPx()

            var cachedPercent = Float.NaN
            var cachedActivePath: Path? = null
            var cachedInactivePath: Path? = null

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                if (isPreview) {
                    if (currentPercent <= 0f) {
                        drawCircle(
                            color = DimOutlineColor,
                            radius = params.dotRadiusPx,
                            center = center,
                        )
                        return@onDrawBehind
                    }

                    if (currentPercent != cachedPercent) {
                        cachedPercent = currentPercent
                        val activeTurns = signalVortexActiveTurns(currentPercent)
                        cachedInactivePath = if (activeTurns < SIGNAL_VORTEX_MAX_TURNS) {
                            buildSignalVortexPath(
                                cx = cx,
                                cy = cy,
                                maxRadius = params.maxRadiusPx,
                                startTurn = activeTurns,
                                endTurn = SIGNAL_VORTEX_MAX_TURNS,
                            )
                        } else {
                            null
                        }
                        cachedActivePath = if (activeTurns > 0f) {
                            buildSignalVortexPath(
                                cx = cx,
                                cy = cy,
                                maxRadius = params.maxRadiusPx,
                                startTurn = 0f,
                                endTurn = activeTurns,
                            )
                        } else {
                            null
                        }
                    }

                    val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                    cachedInactivePath?.let { path ->
                        drawPath(path = path, color = DimTrack, style = stroke)
                    }
                    cachedActivePath?.let { path ->
                        drawPath(path = path, color = activeColor, style = stroke)
                    }
                    drawCircle(
                        color = activeColor,
                        radius = params.dotRadiusPx,
                        center = center,
                    )
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val rimExtra = (baseRimPx * graphicStyle.outlineWidthMultiplier).coerceIn(1.0f, 2.5f)
                val outerStroke = Stroke(
                    width = params.strokePx + rimExtra,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val outerDotRadius = params.dotRadiusPx + rimExtra * 0.5f

                if (currentPercent <= 0f) {
                    if (graphicStyle.hasOutline) {
                        drawCircle(color = graphicStyle.outlineColor, radius = outerDotRadius, center = center)
                        drawCircle(color = Color.Transparent, radius = params.dotRadiusPx, center = center, blendMode = BlendMode.Clear)
                    }
                    drawCircle(color = graphicStyle.unfilledStrokeColor, radius = params.dotRadiusPx, center = center)
                    return@onDrawBehind
                }

                if (currentPercent != cachedPercent) {
                    cachedPercent = currentPercent
                    val activeTurns = signalVortexActiveTurns(currentPercent)
                    cachedInactivePath = if (activeTurns < SIGNAL_VORTEX_MAX_TURNS) {
                        buildSignalVortexPath(
                            cx = cx,
                            cy = cy,
                            maxRadius = params.maxRadiusPx,
                            startTurn = activeTurns,
                            endTurn = SIGNAL_VORTEX_MAX_TURNS,
                        )
                    } else {
                        null
                    }
                    cachedActivePath = if (activeTurns > 0f) {
                        buildSignalVortexPath(
                            cx = cx,
                            cy = cy,
                            maxRadius = params.maxRadiusPx,
                            startTurn = 0f,
                            endTurn = activeTurns,
                        )
                    } else {
                        null
                    }
                }

                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                cachedInactivePath?.let { path ->
                    if (graphicStyle.hasOutline) {
                        drawPath(path = path, color = graphicStyle.outlineColor, style = outerStroke)
                        drawPath(path = path, color = Color.Transparent, style = stroke, blendMode = BlendMode.Clear)
                    }
                    drawPath(path = path, color = graphicStyle.unfilledStrokeColor, style = stroke)
                }
                cachedActivePath?.let { path ->
                    val glowColor = graphicStyle.glowColor
                    if (glowColor != null) {
                        drawPath(
                            path = path,
                            color = glowColor,
                            style = Stroke(
                                width = params.strokePx + rimExtra + 1.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                    if (graphicStyle.hasOutline) {
                        drawPath(path = path, color = graphicStyle.outlineColor, style = outerStroke)
                    }
                    drawPath(path = path, color = activeColor, style = stroke)
                }
                if (graphicStyle.hasOutline) {
                    drawCircle(color = graphicStyle.outlineColor, radius = outerDotRadius, center = center)
                }
                drawCircle(color = activeColor, radius = params.dotRadiusPx, center = center)
            }
        },
    )
}

@Composable
internal fun SignalHoneycombCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    isPreview: Boolean = false,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    Spacer(
        modifier = modifier.drawWithCache {
            val cellCount = 12
            val hexPaths = buildHoneycomb12Paths(size.width, size.height)
            val baseContourPx = 0.85.dp.toPx()
            val innerRimStroke = Stroke(width = 0.55.dp.toPx(), join = StrokeJoin.Round)
            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val lit = litStepCount(currentPercent, cellCount)
                if (isPreview) {
                    for (i in 0 until cellCount) {
                        drawPath(path = hexPaths[i], color = DimTrack)
                    }
                    if (lit > 0) {
                        val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
                        for (i in 0 until lit) {
                            drawPath(path = hexPaths[i], color = activeColor)
                        }
                    }
                    return@onDrawBehind
                }

                val graphicStyle = graphicStyleState.value
                val contourPx = (baseContourPx * graphicStyle.outlineWidthMultiplier).coerceIn(0.75f, 1.8f)
                val contourStroke = Stroke(width = contourPx, join = StrokeJoin.Round)
                val activeColor = if (lit > 0) indicatorColorForPercent(currentPercent, paletteColors) else null
                for (i in 0 until cellCount) {
                    val isLit = i < lit && activeColor != null
                    if (isLit) {
                        drawPath(path = hexPaths[i], color = activeColor!!)
                        if (graphicStyle.hasOutline) {
                            drawPath(path = hexPaths[i], color = graphicStyle.outlineColor, style = contourStroke)
                        }
                    } else {
                        drawPath(path = hexPaths[i], color = graphicStyle.unfilledFillColor)
                        if (graphicStyle.hasOutline) {
                            drawPath(path = hexPaths[i], color = graphicStyle.outlineColor, style = contourStroke)
                        }
                        drawPath(path = hexPaths[i], color = graphicStyle.unfilledStrokeColor, style = innerRimStroke)
                    }
                }
            }
        },
    )
}

