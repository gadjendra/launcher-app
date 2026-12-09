package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.LauncherTextStyle
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack

internal val GlyphFontColorArgbKey = SemanticsPropertyKey<Int>("GlyphFontColorArgb")
internal val GlyphTextStyleKey = SemanticsPropertyKey<LauncherTextStyle>("GlyphTextStyle")

internal fun formatOrdinalMarker(indexZeroBased: Int): String {
    val oneBased = (indexZeroBased + 1).coerceAtLeast(1)
    return if (oneBased < 10) "0$oneBased" else oneBased.toString()
}

internal fun formatAppDisplayLabel(label: String, style: HomeIconStyle): String =
    if (style == HomeIconStyle.BRACKETS) "[ $label ]" else label

internal fun HomeIconStyle.hasLeadingSlot(): Boolean =
    this != HomeIconStyle.BRACKETS && this != HomeIconStyle.TEXT_ONLY

internal fun homeLeadingSlotWidthDp(style: HomeIconStyle, isPopup: Boolean): Dp = when (style) {
    HomeIconStyle.SYSTEM,
    HomeIconStyle.CIRCLE_IN_CIRCLE,
    HomeIconStyle.MONOGRAM -> if (isPopup) 32.dp else 22.dp
    HomeIconStyle.DASH,
    HomeIconStyle.DOT,
    HomeIconStyle.COLOR_DOT,
    HomeIconStyle.ACCENT_LINE -> 26.dp
    HomeIconStyle.NUMBER -> if (isPopup) 32.dp else 38.dp
    HomeIconStyle.BRACKETS,
    HomeIconStyle.TEXT_ONLY -> 0.dp
}

internal fun homeLeadingSpacerDp(style: HomeIconStyle, isPopup: Boolean): Dp = when (style) {
    HomeIconStyle.SYSTEM,
    HomeIconStyle.CIRCLE_IN_CIRCLE,
    HomeIconStyle.MONOGRAM -> if (isPopup) 14.dp else 12.dp
    HomeIconStyle.DASH,
    HomeIconStyle.DOT,
    HomeIconStyle.COLOR_DOT,
    HomeIconStyle.ACCENT_LINE,
    HomeIconStyle.NUMBER -> if (isPopup) 12.dp else 10.dp
    HomeIconStyle.BRACKETS,
    HomeIconStyle.TEXT_ONLY -> 0.dp
}

@Composable
fun HomeAppIcon(
    app: InstalledApp,
    style: HomeIconStyle,
    cachedSystemIcon: ImageBitmap?,
    modifier: Modifier = Modifier,
    isPopup: Boolean = false,
) {
    HomeAppIconStyled(
        app = app,
        style = style,
        cachedSystemIcon = cachedSystemIcon,
        modifier = modifier,
        isPopup = isPopup,
    )
}

@Composable
internal fun HomeAppIconStyled(
    app: InstalledApp,
    style: HomeIconStyle,
    cachedSystemIcon: ImageBitmap?,
    modifier: Modifier = Modifier,
    isPopup: Boolean = false,
    fontColor: Color = PureWhite,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    if (style == HomeIconStyle.SYSTEM) {
        if (cachedSystemIcon != null) {
            Image(
                bitmap = cachedSystemIcon,
                contentDescription = null,
                modifier = modifier.clip(RoundedCornerShape(if (isPopup) 7.dp else 5.dp)),
            )
            return
        }
        val fallbackIcon = remember(app.seedKey) { AppIconMapper.iconFor(app) }
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            OutlinedVectorIcon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = PureWhite,
                textRenderSpec = textRenderSpec,
                baseOutlineDp = 0.85.dp,
                modifier = Modifier.size(if (isPopup) 28.dp else 22.dp),
            )
        }
        return
    }

    val linearIcon = remember(app.seedKey) { AppIconMapper.matchedLinearIconOrNull(app) }
    val glyphModifier = if (isPopup) Modifier.size(26.dp) else Modifier.size(22.dp)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (linearIcon != null) {
            OutlinedVectorIcon(
                imageVector = linearIcon,
                contentDescription = null,
                tint = PureWhite,
                textRenderSpec = textRenderSpec,
                baseOutlineDp = 0.85.dp,
                modifier = glyphModifier,
            )
        } else {
            when (style) {
                HomeIconStyle.CIRCLE_IN_CIRCLE -> CircleInCircleGlyph(
                    modifier = glyphModifier,
                    fontColor = fontColor,
                    textRenderSpec = textRenderSpec,
                )
                HomeIconStyle.MONOGRAM -> MonogramGlyph(
                    label = app.label,
                    modifier = glyphModifier,
                    fontColor = fontColor,
                    textRenderSpec = textRenderSpec,
                )
                else -> Unit
            }
        }
    }
}

@Composable
internal fun HomeAppLeadingMarker(
    app: InstalledApp,
    style: HomeIconStyle,
    itemIndex: Int,
    cachedSystemIcon: ImageBitmap?,
    cachedAppColor: Color?,
    fontColor: Color,
    markerTextStyle: TextStyle,
    isPopup: Boolean,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val thinMarkerSpec = remember(textRenderSpec) {
        textRenderSpec.forThinMarker()
    }
    val boldMarkerStyle = remember(markerTextStyle) {
        markerTextStyle.copy(fontWeight = FontWeight.Bold)
    }
    val dotMarkerStyle = remember(boldMarkerStyle) {
        if (boldMarkerStyle.fontSize != TextUnit.Unspecified) {
            boldMarkerStyle.copy(fontSize = (boldMarkerStyle.fontSize.value * 1.15f).sp)
        } else {
            boldMarkerStyle
        }
    }
    when (style) {
        HomeIconStyle.SYSTEM,
        HomeIconStyle.CIRCLE_IN_CIRCLE,
        HomeIconStyle.MONOGRAM -> {
            HomeAppIconStyled(
                app = app,
                style = style,
                cachedSystemIcon = cachedSystemIcon,
                isPopup = isPopup,
                fontColor = fontColor,
                textRenderSpec = textRenderSpec,
                modifier = modifier,
            )
        }
        HomeIconStyle.DASH -> {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                LauncherStyledText(
                    text = "—",
                    style = boldMarkerStyle,
                    color = fontColor,
                    textRenderSpec = thinMarkerSpec,
                    contentAlignment = Alignment.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        HomeIconStyle.DOT -> {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                LauncherStyledText(
                    text = "•",
                    style = dotMarkerStyle,
                    color = fontColor,
                    textRenderSpec = thinMarkerSpec,
                    contentAlignment = Alignment.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        HomeIconStyle.NUMBER -> {
            val numberText = remember(itemIndex) { formatOrdinalMarker(itemIndex) }
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                LauncherStyledText(
                    text = numberText,
                    style = boldMarkerStyle,
                    color = fontColor,
                    textRenderSpec = thinMarkerSpec,
                    contentAlignment = Alignment.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        HomeIconStyle.COLOR_DOT -> {
            val dotColor = cachedAppColor ?: fontColor
            val dotSize = if (isPopup) 9.dp else 10.dp
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(dotSize)) {
                    drawCircle(color = dotColor)
                }
            }
        }
        HomeIconStyle.ACCENT_LINE -> {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                LauncherStyledText(
                    text = "|",
                    style = boldMarkerStyle,
                    color = fontColor,
                    textRenderSpec = thinMarkerSpec,
                    contentAlignment = Alignment.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        HomeIconStyle.BRACKETS,
        HomeIconStyle.TEXT_ONLY -> Unit
    }
}

@Composable
internal fun CircleInCircleGlyph(
    modifier: Modifier = Modifier,
    fontColor: Color = PureWhite,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    Spacer(
        modifier = modifier
            .semantics {
                this[GlyphFontColorArgbKey] = fontColor.toArgb()
                this[GlyphTextStyleKey] = textRenderSpec.style
            }
            .drawWithCache {
                val dim = size.minDimension
                val center = Offset(size.width / 2f, size.height / 2f)
                val strokePx = (dim * (1.8f / 24f)).coerceAtLeast(1.2f)
                val stroke = Stroke(width = strokePx)
                val outerR = dim * 0.39f
                val innerR = (dim * 0.13f).coerceAtLeast(1.6f)
                val effectStyle = textRenderSpec.style
                val outlineStroke = textRenderSpec.compact.outlineStroke
                val shadow = textRenderSpec.compact.shadow
                val backingPadPx = if (outlineStroke != null) {
                    outlineStroke.width.coerceAtLeast(strokePx * 0.9f)
                } else {
                    0f
                }
                val outerOutlineStroke = if (effectStyle == LauncherTextStyle.OUTLINE && backingPadPx > 0f) {
                    Stroke(width = strokePx + backingPadPx)
                } else {
                    null
                }
                val shadowStroke = if (effectStyle == LauncherTextStyle.SHADOW && shadow != null) {
                    Stroke(width = strokePx + (dim * 0.04f).coerceAtLeast(1f))
                } else {
                    null
                }
                val glowStroke = if (effectStyle == LauncherTextStyle.GLOW && shadow != null) {
                    Stroke(width = strokePx + (dim * 0.12f).coerceAtLeast(2f))
                } else {
                    null
                }
                onDrawBehind {
                    when (effectStyle) {
                        LauncherTextStyle.OUTLINE -> {
                            if (outerOutlineStroke != null) {
                                drawCircle(
                                    color = textRenderSpec.outlineColor,
                                    radius = outerR,
                                    center = center,
                                    style = outerOutlineStroke,
                                )
                            }
                            if (backingPadPx > 0f) {
                                drawCircle(
                                    color = textRenderSpec.outlineColor,
                                    radius = innerR + backingPadPx * 0.5f,
                                    center = center,
                                )
                            }
                        }
                        LauncherTextStyle.SHADOW -> {
                            if (shadow != null && shadowStroke != null) {
                                val shadowCenter = center + shadow.offset
                                val shadowColor = shadow.color.copy(
                                    alpha = (shadow.color.alpha * 0.78f).coerceIn(0f, 0.92f),
                                )
                                drawCircle(
                                    color = shadowColor,
                                    radius = outerR,
                                    center = shadowCenter,
                                    style = shadowStroke,
                                )
                                drawCircle(
                                    color = shadowColor,
                                    radius = innerR + (dim * 0.02f),
                                    center = shadowCenter,
                                )
                            }
                        }
                        LauncherTextStyle.GLOW -> {
                            if (shadow != null && glowStroke != null) {
                                val glowColor = shadow.color.copy(
                                    alpha = (shadow.color.alpha * 0.40f).coerceIn(0f, 0.50f),
                                )
                                drawCircle(
                                    color = glowColor,
                                    radius = outerR,
                                    center = center,
                                    style = glowStroke,
                                )
                                drawCircle(
                                    color = glowColor,
                                    radius = innerR + (dim * 0.06f),
                                    center = center,
                                )
                            }
                        }
                        LauncherTextStyle.NONE -> Unit
                    }
                    drawCircle(
                        color = fontColor,
                        radius = outerR,
                        center = center,
                        style = stroke,
                    )
                    drawCircle(
                        color = fontColor,
                        radius = innerR,
                        center = center,
                    )
                }
            },
    )
}

@Composable
internal fun MonogramGlyph(
    label: String,
    modifier: Modifier = Modifier,
    fontColor: Color = PureWhite,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val monogramChar = remember(label) {
        label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    }
    val density = LocalDensity.current
    val letterFontSize = remember(density) {
        with(density) { 10.5.dp.toSp() }
    }
    val letterStyle = remember(letterFontSize) {
        TextStyle(
            fontSize = letterFontSize,
            lineHeight = letterFontSize,
            fontWeight = FontWeight.Medium,
        )
    }
    Box(
        modifier = modifier
            .semantics {
                this[GlyphFontColorArgbKey] = fontColor.toArgb()
                this[GlyphTextStyleKey] = textRenderSpec.style
            }
            .drawWithCache {
                val dim = size.minDimension
                val strokePx = (dim * (1.65f / 24f)).coerceAtLeast(1.1f)
                val stroke = Stroke(width = strokePx)
                val radius = dim * 0.43f
                val center = Offset(size.width / 2f, size.height / 2f)
                val effectStyle = textRenderSpec.style
                val outlineStroke = textRenderSpec.compact.outlineStroke
                val shadow = textRenderSpec.compact.shadow
                val backingPadPx = if (outlineStroke != null) {
                    outlineStroke.width.coerceAtLeast(strokePx * 0.9f)
                } else {
                    0f
                }
                val outerOutlineStroke = if (effectStyle == LauncherTextStyle.OUTLINE && backingPadPx > 0f) {
                    Stroke(width = strokePx + backingPadPx)
                } else {
                    null
                }
                val shadowStroke = if (effectStyle == LauncherTextStyle.SHADOW && shadow != null) {
                    Stroke(width = strokePx + (dim * 0.04f).coerceAtLeast(1f))
                } else {
                    null
                }
                val glowStroke = if (effectStyle == LauncherTextStyle.GLOW && shadow != null) {
                    Stroke(width = strokePx + (dim * 0.12f).coerceAtLeast(2f))
                } else {
                    null
                }
                onDrawBehind {
                    when (effectStyle) {
                        LauncherTextStyle.OUTLINE -> {
                            if (outerOutlineStroke != null) {
                                drawCircle(
                                    color = textRenderSpec.outlineColor,
                                    radius = radius,
                                    center = center,
                                    style = outerOutlineStroke,
                                )
                            }
                        }
                        LauncherTextStyle.SHADOW -> {
                            if (shadow != null && shadowStroke != null) {
                                drawCircle(
                                    color = shadow.color.copy(
                                        alpha = (shadow.color.alpha * 0.78f).coerceIn(0f, 0.92f),
                                    ),
                                    radius = radius,
                                    center = center + shadow.offset,
                                    style = shadowStroke,
                                )
                            }
                        }
                        LauncherTextStyle.GLOW -> {
                            if (shadow != null && glowStroke != null) {
                                drawCircle(
                                    color = shadow.color.copy(
                                        alpha = (shadow.color.alpha * 0.40f).coerceIn(0f, 0.50f),
                                    ),
                                    radius = radius,
                                    center = center,
                                    style = glowStroke,
                                )
                            }
                        }
                        LauncherTextStyle.NONE -> Unit
                    }
                    drawCircle(
                        color = fontColor,
                        radius = radius,
                        center = center,
                        style = stroke,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        LauncherStyledText(
            text = monogramChar,
            style = letterStyle,
            color = fontColor,
            textRenderSpec = textRenderSpec,
            contentAlignment = Alignment.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.testTag("home_monogram_char"),
        )
    }
}

@Composable
internal fun homeIconStyleDisplayName(style: HomeIconStyle): String = when (style) {
    HomeIconStyle.SYSTEM -> stringResource(R.string.icon_style_system)
    HomeIconStyle.CIRCLE_IN_CIRCLE -> stringResource(R.string.icon_style_circle_in_circle)
    HomeIconStyle.MONOGRAM -> stringResource(R.string.icon_style_monogram)
    HomeIconStyle.DASH -> stringResource(R.string.icon_style_dash)
    HomeIconStyle.DOT -> stringResource(R.string.icon_style_dot)
    HomeIconStyle.BRACKETS -> stringResource(R.string.icon_style_brackets)
    HomeIconStyle.NUMBER -> stringResource(R.string.icon_style_number)
    HomeIconStyle.COLOR_DOT -> stringResource(R.string.icon_style_color_dot)
    HomeIconStyle.ACCENT_LINE -> stringResource(R.string.icon_style_accent_line)
    HomeIconStyle.TEXT_ONLY -> stringResource(R.string.icon_style_text_only)
}

@Composable
internal fun IconStylePickerDialog(
    selectedStyle: HomeIconStyle,
    fontFamily: FontFamily = FontFamily.Default,
    fontColor: Color = PureWhite,
    onSelectStyle: (HomeIconStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val sampleName = stringResource(R.string.icon_style_preview_sample)
    val scrollState = rememberScrollState()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("icon_style_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.icon_style_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite,
                    modifier = Modifier.testTag("icon_style_dialog_title"),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("icon_style_dialog_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_dialog),
                        tint = SoftWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(scrollState)
                    .testTag("icon_style_options_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (style in HomeIconStyle.entries) {
                    IconStyleOptionRow(
                        style = style,
                        title = homeIconStyleDisplayName(style),
                        sampleName = sampleName,
                        fontFamily = fontFamily,
                        fontColor = fontColor,
                        isSelected = selectedStyle == style,
                        onClick = { onSelectStyle(style) },
                        testTag = "icon_style_option_${style.storageValue}",
                    )
                }
            }
        }
    }
}

@Composable
private fun IconStyleOptionRow(
    style: HomeIconStyle,
    title: String,
    sampleName: String,
    fontFamily: FontFamily,
    fontColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bgColor = if (isSelected) ObsidianSurfaceVariant else ObsidianSurface
    val borderColor = remember(isSelected) {
        if (isSelected) PureWhite.copy(alpha = 0.5f) else HairlineBorder
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .holdToActivate(
                shape = RoundedCornerShape(12.dp),
                onActivate = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = if (isSelected) PureWhite else SoftWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        IconStyleMiniPreview(
            style = style,
            sampleName = sampleName,
            fontFamily = fontFamily,
            fontColor = fontColor,
        )
        if (isSelected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = PureWhite,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun IconStyleMiniPreview(
    style: HomeIconStyle,
    sampleName: String,
    fontFamily: FontFamily,
    fontColor: Color,
) {
    val previewStyle = remember(fontFamily) {
        TextStyle(
            fontFamily = fontFamily,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Normal,
        )
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(VoidBlack.copy(alpha = 0.55f))
            .border(1.dp, HairlineBorder.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (style) {
            HomeIconStyle.SYSTEM -> {
                Icon(
                    imageVector = Icons.Outlined.Apps,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            HomeIconStyle.CIRCLE_IN_CIRCLE -> {
                CircleInCircleGlyph(modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
            }
            HomeIconStyle.MONOGRAM -> {
                MonogramGlyph(
                    label = sampleName,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            HomeIconStyle.DASH -> {
                Text(
                    text = "—",
                    style = previewStyle,
                    color = fontColor,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            HomeIconStyle.DOT -> {
                Text(
                    text = "•",
                    style = previewStyle,
                    color = fontColor,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            HomeIconStyle.NUMBER -> {
                Text(
                    text = "01",
                    style = previewStyle,
                    color = fontColor,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            HomeIconStyle.COLOR_DOT -> {
                Canvas(modifier = Modifier.size(7.dp)) {
                    drawCircle(color = PreviewAccentDotColor)
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            HomeIconStyle.ACCENT_LINE -> {
                Text(
                    text = "|",
                    style = previewStyle,
                    color = fontColor,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            HomeIconStyle.BRACKETS,
            HomeIconStyle.TEXT_ONLY -> Unit
        }
        Text(
            text = formatAppDisplayLabel(sampleName, style),
            style = previewStyle,
            color = fontColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private val PreviewAccentDotColor = Color(0xFF4ADE80)
