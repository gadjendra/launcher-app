package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.example.data.DEFAULT_TEXT_STYLE_STRENGTH
import com.example.data.LauncherTextStyle
import com.example.data.MAX_TEXT_STYLE_STRENGTH
import com.example.data.MIN_TEXT_STYLE_STRENGTH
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

    companion object {
        val None = LauncherTextRenderSpec()
    }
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
                val compactTier = tier(0.55f)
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
        Box(contentAlignment = contentAlignment) {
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
                modifier = modifier,
            )
        }
    }
}
