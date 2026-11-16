package com.example.ui

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val geometrySpecCache = LruCache<String, GeometryGlyphSpec>(512)

internal fun getOrCreateGeometryGlyphSpec(seedKey: String): GeometryGlyphSpec {
    geometrySpecCache.get(seedKey)?.let { return it }
    val generated = generateGeometryGlyphSpec(seedKey)
    geometrySpecCache.put(seedKey, generated)
    return generated
}

internal fun preloadGeometryGlyphSpecs(apps: List<InstalledApp>) {
    for (app in apps) {
        val key = app.seedKey
        if (geometrySpecCache.get(key) == null) {
            geometrySpecCache.put(key, generateGeometryGlyphSpec(key))
        }
    }
}

@Composable
fun HomeAppIcon(
    app: InstalledApp,
    style: HomeIconStyle,
    cachedSystemIcon: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    if (style == HomeIconStyle.SYSTEM && cachedSystemIcon != null) {
        Image(
            bitmap = cachedSystemIcon,
            contentDescription = null,
            modifier = modifier.clip(RoundedCornerShape(5.dp)),
        )
        return
    }

    val linearIcon = remember(app.seedKey) { AppIconMapper.matchedLinearIconOrNull(app) }
    if (linearIcon != null) {
        Icon(
            imageVector = linearIcon,
            contentDescription = null,
            tint = PureWhite,
            modifier = modifier,
        )
        return
    }

    when (style) {
        HomeIconStyle.GEOMETRY,
        HomeIconStyle.SYSTEM -> {
            GeometryGlyph(
                seedKey = app.seedKey,
                modifier = modifier,
            )
        }
        HomeIconStyle.CIRCLE_IN_CIRCLE -> {
            CircleInCircleGlyph(modifier = modifier)
        }
        HomeIconStyle.MONOGRAM -> {
            MonogramGlyph(
                label = app.label,
                modifier = modifier,
            )
        }
    }
}

@Immutable
internal data class GeometryGlyphSpec(
    val outerVariant: Int,
    val innerVariant: Int,
    val dotVariant: Int,
    val orientationSteps: Int,
    val hasSecondaryArc: Boolean,
)

internal fun generateGeometryGlyphSpec(seedKey: String): GeometryGlyphSpec {
    var hash = -0x340d631b7bdddcdbL // FNV-1a 64-bit offset basis
    for (ch in seedKey) {
        hash = hash xor ch.code.toLong()
        hash *= 0x100000001b3L
    }
    // SplitMix64 avalanche so even near-identical package/label pairs produce distinct patterns
    hash = hash xor (hash ushr 30)
    hash *= -0x40a7b892e31b1a47L
    hash = hash xor (hash ushr 27)
    hash *= -0x6b2fb644ecceee15L
    hash = hash xor (hash ushr 31)

    val outer = ((hash ushr 0) and 0xFFL).toInt().mod(6)
    val inner = ((hash ushr 8) and 0xFFL).toInt().mod(6)
    val dot = ((hash ushr 16) and 0xFFL).toInt().mod(5)
    val orientation = ((hash ushr 24) and 0xFFL).toInt().mod(8)
    val secondaryArc = ((hash ushr 32) and 1L) == 1L

    return GeometryGlyphSpec(
        outerVariant = outer,
        innerVariant = inner,
        dotVariant = dot,
        orientationSteps = orientation,
        hasSecondaryArc = secondaryArc,
    )
}

@Composable
internal fun GeometryGlyph(
    seedKey: String,
    modifier: Modifier = Modifier,
) {
    val spec = remember(seedKey) { getOrCreateGeometryGlyphSpec(seedKey) }
    Spacer(
        modifier = modifier.drawWithCache {
            val dim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokePx = (dim * (1.8f / 24f)).coerceAtLeast(1.2f)
            val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val outerR = dim * 0.37f
            val innerR = dim * 0.16f
            val baseAngleDeg = spec.orientationSteps * 45f
            val arcTopLeft = Offset(center.x - outerR, center.y - outerR)
            val arcSize = Size(outerR * 2f, outerR * 2f)

            val outerPolygonPath = when (spec.outerVariant) {
                3 -> buildPolygonPath(
                    sides = 4,
                    center = center,
                    radius = outerR,
                    startAngleDeg = if (spec.orientationSteps % 2 == 0) 45f else 0f,
                )
                4 -> buildPolygonPath(
                    sides = 3,
                    center = center,
                    radius = outerR * 1.04f,
                    startAngleDeg = baseAngleDeg - 90f,
                )
                else -> null
            }
            val outerChordP1 = if (spec.outerVariant !in 0..4) {
                polarPoint(center, outerR * 0.92f, baseAngleDeg + 170f)
            } else {
                Offset.Zero
            }
            val outerChordP2 = if (spec.outerVariant !in 0..4) {
                polarPoint(center, outerR * 0.92f, baseAngleDeg - 70f)
            } else {
                Offset.Zero
            }

            val orbitalCenter = if (spec.innerVariant == 1) {
                polarPoint(center, outerR * 0.42f, baseAngleDeg + 45f)
            } else {
                Offset.Zero
            }
            val radialP1 = if (spec.innerVariant == 2) {
                polarPoint(center, outerR * 0.72f, baseAngleDeg)
            } else {
                Offset.Zero
            }
            val radialP2 = if (spec.innerVariant == 2) {
                polarPoint(center, outerR * 0.42f, baseAngleDeg + 180f)
            } else {
                Offset.Zero
            }
            val chevronPath = if (spec.innerVariant == 3) {
                val tip = polarPoint(center, outerR * 0.36f, baseAngleDeg)
                val arm1 = polarPoint(center, outerR * 0.56f, baseAngleDeg + 135f)
                val arm2 = polarPoint(center, outerR * 0.56f, baseAngleDeg - 135f)
                Path().apply {
                    moveTo(arm1.x, arm1.y)
                    lineTo(tip.x, tip.y)
                    lineTo(arm2.x, arm2.y)
                }
            } else {
                null
            }
            val crossA1 = if (spec.innerVariant == 4) polarPoint(center, outerR * 0.45f, baseAngleDeg) else Offset.Zero
            val crossA2 = if (spec.innerVariant == 4) polarPoint(center, outerR * 0.45f, baseAngleDeg + 180f) else Offset.Zero
            val crossB1 = if (spec.innerVariant == 4) polarPoint(center, outerR * 0.36f, baseAngleDeg + 90f) else Offset.Zero
            val crossB2 = if (spec.innerVariant == 4) polarPoint(center, outerR * 0.36f, baseAngleDeg - 90f) else Offset.Zero
            val innerArcR = outerR * 0.52f
            val innerArcTopLeft = Offset(center.x - innerArcR, center.y - innerArcR)
            val innerArcSize = Size(innerArcR * 2f, innerArcR * 2f)
            val innerArcStartAngle = baseAngleDeg + if (spec.hasSecondaryArc) 60f else 150f

            val dotR = (dim * 0.068f).coerceAtLeast(1.2f)
            val dotP1 = when (spec.dotVariant) {
                0, 3 -> center
                1 -> polarPoint(center, outerR, baseAngleDeg - 45f)
                2 -> polarPoint(center, outerR * 0.62f, baseAngleDeg + 90f)
                else -> polarPoint(center, (outerR + innerR) * 0.45f, baseAngleDeg + 30f)
            }
            val dotP2 = when (spec.dotVariant) {
                2 -> polarPoint(center, outerR * 0.62f, baseAngleDeg - 90f)
                3 -> polarPoint(center, outerR, baseAngleDeg + 135f)
                else -> Offset.Zero
            }

            onDrawBehind {
                drawCachedOuterGeometry(
                    outerVariant = spec.outerVariant,
                    center = center,
                    outerR = outerR,
                    baseAngleDeg = baseAngleDeg,
                    arcTopLeft = arcTopLeft,
                    arcSize = arcSize,
                    polygonPath = outerPolygonPath,
                    chordP1 = outerChordP1,
                    chordP2 = outerChordP2,
                    stroke = stroke,
                )
                drawCachedInnerGeometry(
                    innerVariant = spec.innerVariant,
                    center = center,
                    innerR = innerR,
                    orbitalCenter = orbitalCenter,
                    radialP1 = radialP1,
                    radialP2 = radialP2,
                    chevronPath = chevronPath,
                    crossA1 = crossA1,
                    crossA2 = crossA2,
                    crossB1 = crossB1,
                    crossB2 = crossB2,
                    innerArcTopLeft = innerArcTopLeft,
                    innerArcSize = innerArcSize,
                    innerArcStartAngle = innerArcStartAngle,
                    stroke = stroke,
                )
                drawCachedGeometryDots(
                    dotVariant = spec.dotVariant,
                    dotR = dotR,
                    dotP1 = dotP1,
                    dotP2 = dotP2,
                )
            }
        },
    )
}

private fun DrawScope.drawCachedOuterGeometry(
    outerVariant: Int,
    center: Offset,
    outerR: Float,
    baseAngleDeg: Float,
    arcTopLeft: Offset,
    arcSize: Size,
    polygonPath: Path?,
    chordP1: Offset,
    chordP2: Offset,
    stroke: Stroke,
) {
    when (outerVariant) {
        0 -> {
            drawCircle(
                color = PureWhite,
                radius = outerR,
                center = center,
                style = stroke,
            )
        }
        1 -> {
            drawArc(
                color = PureWhite,
                startAngle = baseAngleDeg,
                sweepAngle = 250f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = stroke,
            )
        }
        2 -> {
            drawArc(
                color = PureWhite,
                startAngle = baseAngleDeg,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = stroke,
            )
            drawArc(
                color = PureWhite,
                startAngle = baseAngleDeg + 180f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = stroke,
            )
        }
        3, 4 -> {
            if (polygonPath != null) {
                drawPath(path = polygonPath, color = PureWhite, style = stroke)
            }
        }
        else -> {
            drawArc(
                color = PureWhite,
                startAngle = baseAngleDeg - 45f,
                sweepAngle = 190f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = stroke,
            )
            drawLine(
                color = PureWhite,
                start = chordP1,
                end = chordP2,
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawCachedInnerGeometry(
    innerVariant: Int,
    center: Offset,
    innerR: Float,
    orbitalCenter: Offset,
    radialP1: Offset,
    radialP2: Offset,
    chevronPath: Path?,
    crossA1: Offset,
    crossA2: Offset,
    crossB1: Offset,
    crossB2: Offset,
    innerArcTopLeft: Offset,
    innerArcSize: Size,
    innerArcStartAngle: Float,
    stroke: Stroke,
) {
    when (innerVariant) {
        0 -> {
            drawCircle(
                color = PureWhite,
                radius = innerR,
                center = center,
                style = stroke,
            )
        }
        1 -> {
            drawCircle(
                color = PureWhite,
                radius = innerR * 0.85f,
                center = orbitalCenter,
                style = stroke,
            )
        }
        2 -> {
            drawLine(
                color = PureWhite,
                start = radialP1,
                end = radialP2,
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
        }
        3 -> {
            if (chevronPath != null) {
                drawPath(path = chevronPath, color = PureWhite, style = stroke)
            }
        }
        4 -> {
            drawLine(color = PureWhite, start = crossA1, end = crossA2, strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color = PureWhite, start = crossB1, end = crossB2, strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
        else -> {
            drawArc(
                color = PureWhite,
                startAngle = innerArcStartAngle,
                sweepAngle = 155f,
                useCenter = false,
                topLeft = innerArcTopLeft,
                size = innerArcSize,
                style = stroke,
            )
        }
    }
}

private fun DrawScope.drawCachedGeometryDots(
    dotVariant: Int,
    dotR: Float,
    dotP1: Offset,
    dotP2: Offset,
) {
    when (dotVariant) {
        0, 1, 4 -> {
            drawCircle(color = PureWhite, radius = dotR, center = dotP1)
        }
        2, 3 -> {
            drawCircle(color = PureWhite, radius = dotR * 0.9f, center = dotP1)
            drawCircle(color = PureWhite, radius = dotR * 0.9f, center = dotP2)
        }
    }
}

private fun buildPolygonPath(
    sides: Int,
    center: Offset,
    radius: Float,
    startAngleDeg: Float,
): Path {
    val path = Path()
    val step = 360f / sides
    for (i in 0 until sides) {
        val pt = polarPoint(center, radius, startAngleDeg + i * step)
        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
    }
    path.close()
    return path
}

private fun polarPoint(center: Offset, radius: Float, angleDeg: Float): Offset {
    val rad = angleDeg * (PI / 180.0)
    return Offset(
        x = center.x + (radius * cos(rad)).toFloat(),
        y = center.y + (radius * sin(rad)).toFloat(),
    )
}

@Composable
internal fun CircleInCircleGlyph(
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val dim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokePx = (dim * (1.8f / 24f)).coerceAtLeast(1.2f)
            val stroke = Stroke(width = strokePx)
            val outerR = dim * 0.39f
            val innerR = (dim * 0.13f).coerceAtLeast(1.6f)
            onDrawBehind {
                drawCircle(
                    color = PureWhite,
                    radius = outerR,
                    center = center,
                    style = stroke,
                )
                drawCircle(
                    color = PureWhite,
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
) {
    val monogramChar = remember(label) {
        label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    }
    val density = LocalDensity.current
    val letterFontSize = remember(density) {
        with(density) { 10.5.dp.toSp() }
    }
    Box(
        modifier = modifier.drawWithCache {
            val dim = size.minDimension
            val strokePx = (dim * (1.65f / 24f)).coerceAtLeast(1.1f)
            val stroke = Stroke(width = strokePx)
            val radius = dim * 0.43f
            val center = Offset(size.width / 2f, size.height / 2f)
            onDrawBehind {
                drawCircle(
                    color = PureWhite,
                    radius = radius,
                    center = center,
                    style = stroke,
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = monogramChar,
            color = PureWhite,
            fontSize = letterFontSize,
            lineHeight = letterFontSize,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.testTag("home_monogram_char"),
        )
    }
}

@Composable
internal fun homeIconStyleDisplayName(style: HomeIconStyle): String = when (style) {
    HomeIconStyle.GEOMETRY -> stringResource(R.string.icon_style_geometry)
    HomeIconStyle.CIRCLE_IN_CIRCLE -> stringResource(R.string.icon_style_circle_in_circle)
    HomeIconStyle.MONOGRAM -> stringResource(R.string.icon_style_monogram)
    HomeIconStyle.SYSTEM -> stringResource(R.string.icon_style_system)
}

@Composable
internal fun IconStylePickerDialog(
    selectedStyle: HomeIconStyle,
    onSelectStyle: (HomeIconStyle) -> Unit,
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
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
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

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconStyleOptionRow(
                    style = HomeIconStyle.GEOMETRY,
                    title = stringResource(R.string.icon_style_geometry),
                    description = stringResource(R.string.icon_style_geometry_desc),
                    isSelected = selectedStyle == HomeIconStyle.GEOMETRY,
                    onClick = { onSelectStyle(HomeIconStyle.GEOMETRY) },
                    testTag = "icon_style_option_geometry",
                )
                IconStyleOptionRow(
                    style = HomeIconStyle.CIRCLE_IN_CIRCLE,
                    title = stringResource(R.string.icon_style_circle_in_circle),
                    description = stringResource(R.string.icon_style_circle_desc),
                    isSelected = selectedStyle == HomeIconStyle.CIRCLE_IN_CIRCLE,
                    onClick = { onSelectStyle(HomeIconStyle.CIRCLE_IN_CIRCLE) },
                    testTag = "icon_style_option_circle_in_circle",
                )
                IconStyleOptionRow(
                    style = HomeIconStyle.MONOGRAM,
                    title = stringResource(R.string.icon_style_monogram),
                    description = stringResource(R.string.icon_style_monogram_desc),
                    isSelected = selectedStyle == HomeIconStyle.MONOGRAM,
                    onClick = { onSelectStyle(HomeIconStyle.MONOGRAM) },
                    testTag = "icon_style_option_monogram",
                )
                IconStyleOptionRow(
                    style = HomeIconStyle.SYSTEM,
                    title = stringResource(R.string.icon_style_system),
                    description = stringResource(R.string.icon_style_system_desc),
                    isSelected = selectedStyle == HomeIconStyle.SYSTEM,
                    onClick = { onSelectStyle(HomeIconStyle.SYSTEM) },
                    testTag = "icon_style_option_system",
                )
            }
        }
    }
}

@Composable
private fun IconStyleOptionRow(
    style: HomeIconStyle,
    title: String,
    description: String,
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
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (style) {
            HomeIconStyle.GEOMETRY -> GeometryGlyph(
                seedKey = "preview_geometry_sample",
                modifier = Modifier.size(22.dp),
            )
            HomeIconStyle.CIRCLE_IN_CIRCLE -> CircleInCircleGlyph(
                modifier = Modifier.size(22.dp),
            )
            HomeIconStyle.MONOGRAM -> MonogramGlyph(
                label = "А",
                modifier = Modifier.size(22.dp),
            )
            HomeIconStyle.SYSTEM -> Icon(
                imageVector = Icons.Outlined.Apps,
                contentDescription = null,
                tint = PureWhite,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isSelected) PureWhite else SoftWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MutedSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isSelected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = PureWhite,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
