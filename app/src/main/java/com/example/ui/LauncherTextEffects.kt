package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.example.data.DEFAULT_TEXT_STYLE_STRENGTH
import com.example.data.LauncherTextStyle
import com.example.data.MAX_TEXT_STYLE_STRENGTH
import com.example.data.MIN_TEXT_STYLE_STRENGTH
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidBlack

@Immutable
internal data class TextEffectPaintTier(
    val shadow: Shadow? = null,
    val outlineStroke: Stroke? = null,
)

@Immutable
internal data class LauncherTextRenderSpec(
    val style: LauncherTextStyle = LauncherTextStyle.NONE,
    val outlineColor: Color = VoidBlack,
    val searchFieldShadow: Shadow? = null,
    val compact: TextEffectPaintTier = TextEffectPaintTier(),
    val body: TextEffectPaintTier = TextEffectPaintTier(),
    val display: TextEffectPaintTier = TextEffectPaintTier(),
) {
    fun tierFor(textStyle: TextStyle): TextEffectPaintTier {
        if (style == LauncherTextStyle.NONE) return compact
        val sp = if (textStyle.fontSize != TextUnit.Unspecified) textStyle.fontSize.value else 16f
        return tierForFontSizeSp(sp)
    }

    fun tierForFontSizeSp(fontSizeSp: Float): TextEffectPaintTier {
        if (style == LauncherTextStyle.NONE) return compact
        return when {
            fontSizeSp <= 14.5f -> compact
            fontSizeSp <= 27f -> body
            else -> display
        }
    }

    fun forThinMarker(): LauncherTextRenderSpec = when (style) {
        LauncherTextStyle.NONE -> this
        LauncherTextStyle.OUTLINE -> copy(
            outlineColor = outlineColor.copy(
                alpha = (outlineColor.alpha + 0.16f).coerceIn(0.90f, 1.0f),
            ),
            compact = compact.boostedOutline(1.35f),
            body = body.boostedOutline(1.35f),
            display = display.boostedOutline(1.35f),
        )
        LauncherTextStyle.SHADOW -> copy(
            compact = compact.boostedShadow(alphaBoost = 0.16f, blurScale = 1.15f),
            body = body.boostedShadow(alphaBoost = 0.16f, blurScale = 1.15f),
            display = display.boostedShadow(alphaBoost = 0.16f, blurScale = 1.15f),
        )
        LauncherTextStyle.GLOW -> this
    }

    fun withShadowAlphaScale(alphaScale: Float): LauncherTextRenderSpec {
        val clamped = alphaScale.coerceIn(0f, 1f)
        if (clamped >= 0.999f || style == LauncherTextStyle.NONE || style == LauncherTextStyle.OUTLINE) {
            return this
        }
        return copy(
            searchFieldShadow = searchFieldShadow?.scaledAlpha(clamped),
            compact = compact.scaledShadowAlpha(clamped),
            body = body.scaledShadowAlpha(clamped),
            display = display.scaledShadowAlpha(clamped),
        )
    }

    companion object {
        val None = LauncherTextRenderSpec()
    }
}

private fun TextEffectPaintTier.boostedOutline(widthScale: Float): TextEffectPaintTier {
    val stroke = outlineStroke ?: return this
    return copy(
        outlineStroke = Stroke(
            width = stroke.width * widthScale,
            miter = stroke.miter,
            cap = stroke.cap,
            join = stroke.join,
            pathEffect = stroke.pathEffect,
        ),
    )
}

private fun Shadow.scaledAlpha(scale: Float): Shadow =
    copy(color = color.copy(alpha = (color.alpha * scale).coerceIn(0f, 1f)))

private fun TextEffectPaintTier.scaledShadowAlpha(scale: Float): TextEffectPaintTier {
    val s = shadow ?: return this
    return copy(shadow = s.scaledAlpha(scale))
}

private fun TextEffectPaintTier.boostedShadow(
    alphaBoost: Float,
    blurScale: Float,
): TextEffectPaintTier {
    val s = shadow ?: return this
    return copy(
        shadow = s.copy(
            color = s.color.copy(alpha = (s.color.alpha + alphaBoost).coerceIn(0f, 0.98f)),
            blurRadius = s.blurRadius * blurScale,
        ),
    )
}

internal fun buildLauncherTextRenderSpec(
    textStyle: LauncherTextStyle,
    strength: Float,
    fontColor: Color,
    density: Density,
): LauncherTextRenderSpec {
    if (textStyle == LauncherTextStyle.NONE) {
        return LauncherTextRenderSpec.None
    }
    val s = strength.coerceIn(MIN_TEXT_STYLE_STRENGTH, MAX_TEXT_STYLE_STRENGTH)
    return with(density) {
        when (textStyle) {
            LauncherTextStyle.NONE -> LauncherTextRenderSpec.None

            LauncherTextStyle.SHADOW -> {
                val alpha = (0.52f + 0.42f * s).coerceIn(0f, 0.94f)
                val shadowColor = VoidBlack.copy(alpha = alpha)
                fun tier(scale: Float): TextEffectPaintTier {
                    val shift = ((1.0f + 2.2f * s) * scale).dp.toPx()
                    val blur = ((1.8f + 4.8f * s) * scale).dp.toPx()
                    return TextEffectPaintTier(
                        shadow = Shadow(
                            color = shadowColor,
                            offset = Offset(shift, shift),
                            blurRadius = blur,
                        ),
                    )
                }
                val compactTier = tier(0.65f)
                LauncherTextRenderSpec(
                    style = LauncherTextStyle.SHADOW,
                    searchFieldShadow = compactTier.shadow,
                    compact = compactTier,
                    body = tier(1.0f),
                    display = tier(1.35f),
                )
            }

            LauncherTextStyle.GLOW -> {
                val alpha = (0.45f + 0.50f * s).coerceIn(0f, 0.95f)
                val glowColor = fontColor.copy(alpha = alpha)
                fun tier(scale: Float): TextEffectPaintTier {
                    val blur = ((3.5f + 11.5f * s) * scale).dp.toPx()
                    return TextEffectPaintTier(
                        shadow = Shadow(
                            color = glowColor,
                            offset = Offset.Zero,
                            blurRadius = blur,
                        ),
                    )
                }
                val compactTier = tier(0.60f)
                LauncherTextRenderSpec(
                    style = LauncherTextStyle.GLOW,
                    searchFieldShadow = compactTier.shadow,
                    compact = compactTier,
                    body = tier(1.0f),
                    display = tier(1.40f),
                )
            }

            LauncherTextStyle.OUTLINE -> {
                val outlineAlpha = (0.72f + 0.28f * s).coerceIn(0f, 1.0f)
                val outlineColor = VoidBlack.copy(alpha = outlineAlpha)
                fun tier(scale: Float): TextEffectPaintTier {
                    val widthPx = ((1.1f + 2.9f * s) * scale).dp.toPx().coerceAtLeast(1.2f)
                    return TextEffectPaintTier(
                        outlineStroke = Stroke(
                            width = widthPx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
                val baseCompact = tier(0.68f)
                val compactStroke = baseCompact.outlineStroke
                val compactTier = if (compactStroke != null) {
                    baseCompact.copy(
                        outlineStroke = Stroke(
                            width = compactStroke.width.coerceAtLeast(1.5f),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                } else {
                    baseCompact
                }
                val searchBlurPx = (1.6f + 2.6f * s).dp.toPx()
                LauncherTextRenderSpec(
                    style = LauncherTextStyle.OUTLINE,
                    outlineColor = outlineColor,
                    searchFieldShadow = Shadow(
                        color = outlineColor,
                        offset = Offset.Zero,
                        blurRadius = searchBlurPx,
                    ),
                    compact = compactTier,
                    body = tier(0.95f),
                    display = tier(1.35f),
                )
            }
        }
    }
}

@Composable
internal fun rememberLauncherTextRenderSpec(
    textStyle: LauncherTextStyle,
    strength: Float = DEFAULT_TEXT_STYLE_STRENGTH,
    fontColor: Color,
): LauncherTextRenderSpec {
    val density = LocalDensity.current
    return remember(textStyle, strength, fontColor, density) {
        buildLauncherTextRenderSpec(
            textStyle = textStyle,
            strength = strength,
            fontColor = fontColor,
            density = density,
        )
    }
}

@Composable
internal fun LauncherStyledText(
    text: String,
    style: TextStyle,
    color: Color,
    textRenderSpec: LauncherTextRenderSpec,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    contentAlignment: Alignment = Alignment.CenterStart,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val tier = textRenderSpec.tierFor(style)
    val fillStyle = remember(style, tier.shadow) {
        if (tier.shadow != null) style.copy(shadow = tier.shadow) else style
    }
    val outlineStroke = tier.outlineStroke
    if (outlineStroke == null) {
        Text(
            text = text,
            style = fillStyle,
            color = color,
            textAlign = textAlign,
            maxLines = maxLines,
            softWrap = softWrap,
            overflow = overflow,
            modifier = modifier,
        )
    } else {
        val strokeStyle = remember(style, outlineStroke) {
            style.copy(drawStyle = outlineStroke, shadow = null)
        }
        var latestLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
        Box(
            modifier = modifier.semantics {
                this.text = AnnotatedString(text)
                getTextLayoutResult { resultList ->
                    val layoutResult = latestLayoutResult ?: return@getTextLayoutResult false
                    resultList.add(layoutResult)
                    true
                }
            },
            contentAlignment = contentAlignment,
        ) {
            Text(
                text = text,
                style = strokeStyle,
                color = textRenderSpec.outlineColor,
                textAlign = textAlign,
                maxLines = maxLines,
                softWrap = softWrap,
                overflow = overflow,
                modifier = Modifier.clearAndSetSemantics {},
            )
            Text(
                text = text,
                style = fillStyle,
                color = color,
                textAlign = textAlign,
                maxLines = maxLines,
                softWrap = softWrap,
                overflow = overflow,
                onTextLayout = { latestLayoutResult = it },
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Immutable
internal data class GraphicOutlineStyle(
    val hasOutline: Boolean,
    val outlineColor: Color,
    val outlineWidthMultiplier: Float,
    val unfilledFillColor: Color,
    val unfilledStrokeColor: Color,
    val shadowOffset: Offset? = null,
    val shadowColor: Color? = null,
    val glowColor: Color? = null,
)

internal fun resolveGraphicOutlineStyle(
    textRenderSpec: LauncherTextRenderSpec,
): GraphicOutlineStyle {
    val compactStroke = textRenderSpec.compact.outlineStroke
    val compactShadow = textRenderSpec.compact.shadow
    return when (textRenderSpec.style) {
        LauncherTextStyle.NONE -> GraphicOutlineStyle(
            hasOutline = false,
            outlineColor = Color.Transparent,
            outlineWidthMultiplier = 1.0f,
            unfilledFillColor = PureWhite.copy(alpha = 0.16f),
            unfilledStrokeColor = PureWhite.copy(alpha = 0.40f),
        )

        LauncherTextStyle.OUTLINE -> {
            val strengthFactor = if (compactStroke != null) {
                (compactStroke.width / 3.0f).coerceIn(1.1f, 1.65f)
            } else {
                1.25f
            }
            GraphicOutlineStyle(
                hasOutline = true,
                outlineColor = textRenderSpec.outlineColor.copy(
                    alpha = textRenderSpec.outlineColor.alpha.coerceAtLeast(0.84f),
                ),
                outlineWidthMultiplier = strengthFactor,
                unfilledFillColor = PureWhite.copy(alpha = 0.16f),
                unfilledStrokeColor = PureWhite.copy(alpha = 0.44f),
            )
        }

        LauncherTextStyle.SHADOW -> GraphicOutlineStyle(
            hasOutline = false,
            outlineColor = Color.Transparent,
            outlineWidthMultiplier = 1.0f,
            unfilledFillColor = PureWhite.copy(alpha = 0.16f),
            unfilledStrokeColor = PureWhite.copy(alpha = 0.40f),
            shadowOffset = compactShadow?.offset ?: Offset(2f, 2f),
            shadowColor = (compactShadow?.color ?: VoidBlack.copy(alpha = 0.75f)).let { c ->
                c.copy(alpha = (c.alpha * 0.72f).coerceIn(0.35f, 0.85f))
            },
        )

        LauncherTextStyle.GLOW -> GraphicOutlineStyle(
            hasOutline = false,
            outlineColor = Color.Transparent,
            outlineWidthMultiplier = 1.0f,
            unfilledFillColor = PureWhite.copy(alpha = 0.16f),
            unfilledStrokeColor = PureWhite.copy(alpha = 0.42f),
            glowColor = (compactShadow?.color ?: PureWhite.copy(alpha = 0.55f)).let { c ->
                c.copy(alpha = (c.alpha * 0.42f).coerceIn(0.20f, 0.52f))
            },
        )
    }
}

@Composable
internal fun OutlinedVectorIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    textRenderSpec: LauncherTextRenderSpec,
    modifier: Modifier = Modifier,
    baseOutlineDp: Dp = 0.9.dp,
) {
    val painter = rememberVectorPainter(image = imageVector)
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    val tintState = rememberUpdatedState(tint)
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Spacer(
        modifier = modifier
            .then(semanticsModifier)
            .drawWithCache {
                val basePx = baseOutlineDp.toPx()
                val maxShadowOffsetPx = 2.5.dp.toPx()
                onDrawBehind {
                    val graphicStyle = graphicStyleState.value
                    val currentTint = tintState.value
                    val r = (basePx * graphicStyle.outlineWidthMultiplier).coerceIn(0.8f, 2.8f)
                    val diag = r * 0.7071f
                    val tintFilter = ColorFilter.tint(currentTint)

                    val glowColor = graphicStyle.glowColor
                    if (glowColor != null) {
                        val glowFilter = ColorFilter.tint(glowColor)
                        val glowR = r * 1.6f
                        for (dx in floatArrayOf(-glowR, glowR)) {
                            translate(left = dx, top = 0f) {
                                with(painter) { draw(size = size, colorFilter = glowFilter) }
                            }
                        }
                        for (dy in floatArrayOf(-glowR, glowR)) {
                            translate(left = 0f, top = dy) {
                                with(painter) { draw(size = size, colorFilter = glowFilter) }
                            }
                        }
                    }

                    val rawShadowOffset = graphicStyle.shadowOffset
                    val shadowColor = graphicStyle.shadowColor
                    if (rawShadowOffset != null && shadowColor != null) {
                        val sx = rawShadowOffset.x.coerceIn(0.5f, maxShadowOffsetPx)
                        val sy = rawShadowOffset.y.coerceIn(0.5f, maxShadowOffsetPx)
                        val shadowFilter = ColorFilter.tint(shadowColor)
                        translate(left = sx, top = sy) {
                            with(painter) { draw(size = size, colorFilter = shadowFilter) }
                        }
                    }

                    if (graphicStyle.hasOutline) {
                        val outlineFilter = ColorFilter.tint(graphicStyle.outlineColor)
                        val outlineOffsets = arrayOf(
                            Offset(-r, 0f),
                            Offset(r, 0f),
                            Offset(0f, -r),
                            Offset(0f, r),
                            Offset(-diag, -diag),
                            Offset(diag, -diag),
                            Offset(-diag, diag),
                            Offset(diag, diag),
                        )
                        for (offset in outlineOffsets) {
                            translate(left = offset.x, top = offset.y) {
                                with(painter) { draw(size = size, colorFilter = outlineFilter) }
                            }
                        }
                    }
                    with(painter) {
                        draw(size = size, colorFilter = tintFilter)
                    }
                }
            },
    )
}

