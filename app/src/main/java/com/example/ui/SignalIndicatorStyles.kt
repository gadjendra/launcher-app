package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.IndicatorPaletteColors
import com.example.data.SignalIndicatorStyle
import com.example.data.indicatorColorForPercent
import com.example.ui.theme.DimTrack
import com.example.ui.theme.PureWhite

@Composable
internal fun CellularStyledSignalIndicator(
    style: SignalIndicatorStyle,
    signalPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
) {
    when (style) {
        SignalIndicatorStyle.DEFAULT,
        SignalIndicatorStyle.STEPS,
        -> SignalStepsCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(20.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.BAR -> SignalHorizontalBarCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            showBorder = true,
            modifier = modifier
                .width(30.dp)
                .height(6.dp),
        )

        SignalIndicatorStyle.SEGMENTS_4 -> SignalSegmentsCanvas(
            segmentCount = 4,
            percentState = signalPercentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(30.dp)
                .height(7.dp),
        )

        SignalIndicatorStyle.SEGMENTS_5 -> SignalSegmentsCanvas(
            segmentCount = 5,
            percentState = signalPercentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(34.dp)
                .height(7.dp),
        )

        SignalIndicatorStyle.DOTS_5 -> SignalDotsCanvas(
            dotCount = 5,
            percentState = signalPercentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(34.dp)
                .height(10.dp),
        )

        SignalIndicatorStyle.VERTICAL_BAR -> SignalVerticalBarCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(10.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.ARCS -> SignalArcsCanvas(
            percentState = signalPercentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(22.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.SLASHES -> SignalSlashesCanvas(
            slashCount = 5,
            percentState = signalPercentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(30.dp)
                .height(14.dp),
        )
    }
}

@Composable
internal fun WifiStyledSignalIndicator(
    style: SignalIndicatorStyle,
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
) {
    when (style) {
        SignalIndicatorStyle.DEFAULT -> SignalHorizontalBarCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            showBorder = false,
            modifier = modifier
                .widthIn(max = 96.dp)
                .fillMaxWidth()
                .height(5.dp),
        )

        SignalIndicatorStyle.BAR -> SignalHorizontalBarCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            showBorder = true,
            modifier = modifier
                .widthIn(max = 96.dp)
                .fillMaxWidth()
                .height(5.dp),
        )

        SignalIndicatorStyle.SEGMENTS_4 -> SignalSegmentsCanvas(
            segmentCount = 4,
            percentState = percentState,
            paletteColors = paletteColors,
            modifier = modifier
                .widthIn(max = 96.dp)
                .fillMaxWidth()
                .height(7.dp),
        )

        SignalIndicatorStyle.SEGMENTS_5 -> SignalSegmentsCanvas(
            segmentCount = 5,
            percentState = percentState,
            paletteColors = paletteColors,
            modifier = modifier
                .widthIn(max = 96.dp)
                .fillMaxWidth()
                .height(7.dp),
        )

        SignalIndicatorStyle.STEPS -> SignalStepsCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(24.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.DOTS_5 -> SignalDotsCanvas(
            dotCount = 5,
            percentState = percentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(56.dp)
                .height(10.dp),
        )

        SignalIndicatorStyle.VERTICAL_BAR -> SignalVerticalBarCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(10.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.ARCS -> SignalArcsCanvas(
            percentState = percentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(22.dp)
                .height(16.dp),
        )

        SignalIndicatorStyle.SLASHES -> SignalSlashesCanvas(
            slashCount = 5,
            percentState = percentState,
            paletteColors = paletteColors,
            modifier = modifier
                .width(44.dp)
                .height(14.dp),
        )
    }
}

@Composable
internal fun SignalStylePreviewThumbnail(
    style: SignalIndicatorStyle,
    percent: Int,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
) {
    val percentState = rememberUpdatedState(percent.coerceIn(0, 100).toFloat())
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        when (style) {
            SignalIndicatorStyle.DEFAULT -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    SignalStepsCanvas(
                        percentState = percentState,
                        paletteColors = paletteColors,
                        modifier = Modifier
                            .width(18.dp)
                            .height(13.dp),
                    )
                    SignalHorizontalBarCanvas(
                        percentState = percentState,
                        paletteColors = paletteColors,
                        showBorder = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                    )
                }
            }

            SignalIndicatorStyle.BAR -> SignalHorizontalBarCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                showBorder = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .height(6.dp),
            )

            SignalIndicatorStyle.SEGMENTS_4 -> SignalSegmentsCanvas(
                segmentCount = 4,
                percentState = percentState,
                paletteColors = paletteColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .height(7.dp),
            )

            SignalIndicatorStyle.SEGMENTS_5 -> SignalSegmentsCanvas(
                segmentCount = 5,
                percentState = percentState,
                paletteColors = paletteColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .height(7.dp),
            )

            SignalIndicatorStyle.STEPS -> SignalStepsCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                modifier = Modifier
                    .width(26.dp)
                    .height(20.dp),
            )

            SignalIndicatorStyle.DOTS_5 -> SignalDotsCanvas(
                dotCount = 5,
                percentState = percentState,
                paletteColors = paletteColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .height(9.dp),
            )

            SignalIndicatorStyle.VERTICAL_BAR -> SignalVerticalBarCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                modifier = Modifier
                    .width(10.dp)
                    .height(26.dp),
            )

            SignalIndicatorStyle.ARCS -> SignalArcsCanvas(
                percentState = percentState,
                paletteColors = paletteColors,
                modifier = Modifier.size(26.dp),
            )

            SignalIndicatorStyle.SLASHES -> SignalSlashesCanvas(
                slashCount = 5,
                percentState = percentState,
                paletteColors = paletteColors,
                modifier = Modifier
                    .width(34.dp)
                    .height(16.dp),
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
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val radiusPx = size.height * 0.5f
            val trackRadius = CornerRadius(radiusPx, radiusPx)
            val borderStroke = if (showBorder) Stroke(width = 0.85.dp.toPx()) else null
            val borderColor = PureWhite.copy(alpha = 0.22f)
            onDrawBehind {
                drawRoundRect(
                    color = DimTrack,
                    size = size,
                    cornerRadius = trackRadius,
                )
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val fraction = currentPercent / 100f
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
) {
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

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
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
            }
        },
    )
}

@Composable
internal fun SignalStepsCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
) {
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

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)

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
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val count = dotCount.coerceAtLeast(1)
            val stepX = size.width / count
            val radius = minOf(stepX * 0.34f, size.height * 0.44f).coerceAtLeast(1f)
            val cy = size.height * 0.5f
            val centers = Array(count) { i -> Offset(stepX * (i + 0.5f), cy) }
            val stepPercent = 100f / count

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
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
            }
        },
    )
}

@Composable
private fun SignalVerticalBarCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
) {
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

            onDrawBehind {
                drawRoundRect(
                    color = DimTrack,
                    topLeft = barTopLeft,
                    size = barSize,
                    cornerRadius = corner,
                )
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val fraction = currentPercent / 100f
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
            }
        },
    )
}

@Composable
private fun SignalArcsCanvas(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier.drawWithCache {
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

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)

                // Tier 0: base dot (0..25%)
                drawCircle(color = DimTrack, radius = dotRadius, center = dotCenter)
                val dotFill = (currentPercent / 25f).coerceIn(0f, 1f)
                if (dotFill > 0f) {
                    drawCircle(
                        color = activeColor.copy(alpha = dotFill),
                        radius = dotRadius,
                        center = dotCenter,
                    )
                }

                // Tiers 1..3: 3 fan arcs (25..50, 50..75, 75..100)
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
) {
    Spacer(
        modifier = modifier.drawWithCache {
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

            onDrawBehind {
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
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
            }
        },
    )
}
