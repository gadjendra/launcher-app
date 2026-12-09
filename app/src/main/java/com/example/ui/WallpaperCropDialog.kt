package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DeviceStatus
import com.example.data.DeviceStatusStreams
import com.example.data.WallpaperCropMode
import com.example.data.WallpaperCropTransform
import com.example.data.WallpaperSettings
import com.example.data.computeCropBaseSize
import com.example.data.computeFillScaleRelativeToFit
import com.example.data.normalizeCropTransformForEditor
import com.example.data.resolveSystemScreenSizePx
import com.example.model.InstalledApp
import com.example.ui.theme.BatteryHighGreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.launcherTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val PRECISE_MOTION_FACTOR = 0.25f
private const val FINE_ZOOM_STEP = 0.005f
private const val HOLD_REPEAT_INITIAL_DELAY_MS = 380L
private const val HOLD_REPEAT_INTERVAL_MS = 55L
private const val CONTROLS_FADE_OUT_MS = 100
private const val CONTROLS_FADE_IN_MS = 150
private const val CONTROLS_RESTORE_DELAY_MS = 300L
private const val TEMPLATE_TOUCH_ALPHA = 0.40f

internal val CropControlsAlphaKey = SemanticsPropertyKey<Float>("CropControlsAlpha")
internal val CropTemplateAlphaKey = SemanticsPropertyKey<Float>("CropTemplateAlpha")

@Immutable
data class WallpaperCropSession(
    val bitmap: ImageBitmap,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val fromPendingSource: Boolean,
    val initialTransform: WallpaperCropTransform,
)

@Composable
internal fun WallpaperCropDialog(
    session: WallpaperCropSession,
    wallpaperSettings: WallpaperSettings = WallpaperSettings(),
    hostScreenSizePx: IntSize = IntSize.Zero,
    systemBarsPadding: PaddingValues = PaddingValues(0.dp),
    uiState: LauncherUiState = LauncherUiState(),
    statusStreams: DeviceStatusStreams? = null,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap? = { null },
    getCachedAppColor: (InstalledApp) -> Color? = { null },
    isApplying: Boolean = false,
    onConfirm: (transform: WallpaperCropTransform, targetWidthPx: Int, targetHeightPx: Int) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemScreenSize = remember(context) { resolveSystemScreenSizePx(context) }
    val screenW = (if (hostScreenSizePx.width > 0) hostScreenSizePx.width else systemScreenSize.first)
        .coerceAtLeast(1)
    val screenH = (if (hostScreenSizePx.height > 0) hostScreenSizePx.height else systemScreenSize.second)
        .coerceAtLeast(1)
    val screenAspectRatio = (screenW.toFloat() / screenH.toFloat()).coerceIn(0.25f, 4.0f)

    val fillScaleRelativeToFit = remember(screenW, screenH, session.sourceWidth, session.sourceHeight) {
        computeFillScaleRelativeToFit(
            frameWidth = screenW.toFloat(),
            frameHeight = screenH.toFloat(),
            sourceWidth = session.sourceWidth.toFloat(),
            sourceHeight = session.sourceHeight.toFloat(),
        )
    }

    val startTransform = remember(session, screenW, screenH) {
        normalizeCropTransformForEditor(
            saved = session.initialTransform,
            frameWidth = screenW.toFloat(),
            frameHeight = screenH.toFloat(),
            sourceWidth = session.sourceWidth.toFloat(),
            sourceHeight = session.sourceHeight.toFloat(),
        )
    }

    var mode by remember(session) { mutableStateOf(startTransform.mode) }
    var scale by remember(session) { mutableFloatStateOf(startTransform.scale) }
    var offsetNormX by remember(session) { mutableFloatStateOf(startTransform.offsetNormX) }
    var offsetNormY by remember(session) { mutableFloatStateOf(startTransform.offsetNormY) }
    var showTemplate by remember(session) { mutableStateOf(true) }
    var showCrosshair by remember(session) { mutableStateOf(true) }
    var preciseMode by remember(session) { mutableStateOf(false) }
    var isToolsExpanded by remember(session) { mutableStateOf(false) }

    var isImageTouched by remember(session) { mutableStateOf(false) }
    var controlsVisible by remember(session) { mutableStateOf(true) }

    LaunchedEffect(isImageTouched, controlsVisible) {
        if (!isImageTouched && !controlsVisible) {
            val startMs = withFrameMillis { it }
            while (withFrameMillis { it } - startMs < CONTROLS_RESTORE_DELAY_MS) {
                // Wait until 300 ms have elapsed after lifting the finger
            }
            controlsVisible = true
        }
    }

    val controlsAlpha by animateFloatAsState(
        targetValue = if (controlsVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (controlsVisible) CONTROLS_FADE_IN_MS else CONTROLS_FADE_OUT_MS,
        ),
        label = "crop_controls_alpha",
    )
    val templateAlpha by animateFloatAsState(
        targetValue = if (isImageTouched) TEMPLATE_TOUCH_ALPHA else 1f,
        animationSpec = tween(
            durationMillis = if (isImageTouched) CONTROLS_FADE_OUT_MS else CONTROLS_FADE_IN_MS,
        ),
        label = "crop_template_alpha",
    )

    val currentPreciseMode by rememberUpdatedState(preciseMode)

    val topPadDp = systemBarsPadding.calculateTopPadding()
    val startPadDp = systemBarsPadding.calculateStartPadding(layoutDirection)
    val endPadDp = systemBarsPadding.calculateEndPadding(layoutDirection)
    val ringCenterNorm = remember(screenW, screenH, density, topPadDp, startPadDp, endPadDp, layoutDirection) {
        val ringRadiusPx = with(density) { 48.dp.toPx() }
        val startInsetPx = with(density) { (startPadDp + 20.dp).toPx() }
        val endInsetPx = with(density) { (endPadDp + 20.dp).toPx() }
        val topInsetPx = with(density) { (topPadDp + 18.dp).toPx() }
        val ringCenterX = if (layoutDirection == LayoutDirection.Rtl) {
            startInsetPx + ringRadiusPx
        } else {
            screenW.toFloat() - endInsetPx - ringRadiusPx
        }
        val ringCenterY = topInsetPx + ringRadiusPx
        Offset(
            x = (ringCenterX / screenW.toFloat()).coerceIn(0f, 1f),
            y = (ringCenterY / screenH.toFloat()).coerceIn(0f, 1f),
        )
    }

    val imageColorFilter = remember(
        wallpaperSettings.brightness,
        wallpaperSettings.saturation,
        wallpaperSettings.contrast,
    ) {
        buildWallpaperColorFilter(wallpaperSettings)
    }
    val scrimScale = remember(wallpaperSettings.brightness) {
        computeWallpaperScrimAlpha(wallpaperSettings.brightness)
    }

    val isStretchSelected = mode == WallpaperCropMode.STRETCH
    val isCentered = abs(offsetNormX) < 0.005f && abs(offsetNormY) < 0.005f
    val isFillSelected = mode == WallpaperCropMode.FIT &&
        abs(scale - fillScaleRelativeToFit) < 0.02f &&
        isCentered
    val isFitSelected = mode == WallpaperCropMode.FIT &&
        abs(scale - 1.0f) < 0.02f &&
        isCentered &&
        !isFillSelected

    val nudgeXStep = 1f / screenW.toFloat()
    val nudgeYStep = 1f / screenH.toFloat()
    val shiftPxX = (offsetNormX * screenW).roundToInt()
    val shiftPxY = (offsetNormY * screenH).roundToInt()
    val scalePercentText = remember(scale) {
        String.format(Locale.US, "%.1f%%", scale * 100f)
    }

    Dialog(
        onDismissRequest = {
            if (!isApplying) {
                onCancel()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidBlack)
                .testTag("wallpaper_crop_dialog"),
        ) {
            val availW = maxWidth
            val availH = maxHeight
            val maxToolsPanelHeight = (availH * 0.25f).coerceAtLeast(108.dp)

            val widthForAvailHeight = availH * screenAspectRatio
            val frameWidthDp = if (widthForAvailHeight <= availW) widthForAvailHeight else availW
            val frameHeightDp = if (widthForAvailHeight <= availW) availH else (availW / screenAspectRatio)

            val frameWidthPx = with(density) { frameWidthDp.toPx() }.coerceAtLeast(1f)
            val frameHeightPx = with(density) { frameHeightDp.toPx() }.coerceAtLeast(1f)

            val (baseWidthPx, baseHeightPx) = remember(
                mode,
                frameWidthPx,
                frameHeightPx,
                session.sourceWidth,
                session.sourceHeight,
            ) {
                computeCropBaseSize(
                    mode = mode,
                    frameWidth = frameWidthPx,
                    frameHeight = frameHeightPx,
                    sourceWidth = session.sourceWidth.toFloat(),
                    sourceHeight = session.sourceHeight.toFloat(),
                )
            }
            val baseWidthDp = with(density) { baseWidthPx.toDp() }
            val baseHeightDp = with(density) { baseHeightPx.toDp() }

            // Full-screen crop frame; no top controls so clock & indicators are completely unobstructed
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .requiredSize(frameWidthDp, frameHeightDp)
                    .clipToBounds()
                    .background(VoidBlack)
                    .pointerInput(
                        mode,
                        frameWidthPx,
                        frameHeightPx,
                        isApplying,
                    ) {
                        if (isApplying) return@pointerInput
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            isImageTouched = true
                            controlsVisible = false
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val rawZoom = event.calculateZoom()
                                    val rawPan = event.calculatePan()
                                    if (rawZoom != 1f || rawPan != Offset.Zero) {
                                        val factor = if (currentPreciseMode) PRECISE_MOTION_FACTOR else 1f
                                        val effectivePan = rawPan * factor
                                        val dampedZoom = 1f + (rawZoom - 1f) * factor
                                        val oldScale = scale
                                        val newScale = (oldScale * dampedZoom).coerceIn(
                                            WallpaperCropTransform.MIN_SCALE,
                                            WallpaperCropTransform.MAX_SCALE,
                                        )
                                        val effectiveZoom = if (oldScale > 0f) newScale / oldScale else 1f
                                        val oldPxX = offsetNormX * frameWidthPx
                                        val oldPxY = offsetNormY * frameHeightPx
                                        val centroid = event.calculateCentroid(useCurrent = false)
                                        val rawPxX: Float
                                        val rawPxY: Float
                                        if (centroid != Offset.Unspecified && rawZoom != 1f) {
                                            val focalX = centroid.x - frameWidthPx * 0.5f
                                            val focalY = centroid.y - frameHeightPx * 0.5f
                                            rawPxX = (oldPxX - focalX) * effectiveZoom + focalX + effectivePan.x
                                            rawPxY = (oldPxY - focalY) * effectiveZoom + focalY + effectivePan.y
                                        } else {
                                            rawPxX = oldPxX + effectivePan.x
                                            rawPxY = oldPxY + effectivePan.y
                                        }
                                        scale = newScale
                                        offsetNormX = (rawPxX / frameWidthPx).coerceIn(
                                            WallpaperCropTransform.MIN_OFFSET_NORM,
                                            WallpaperCropTransform.MAX_OFFSET_NORM,
                                        )
                                        offsetNormY = (rawPxY / frameHeightPx).coerceIn(
                                            WallpaperCropTransform.MIN_OFFSET_NORM,
                                            WallpaperCropTransform.MAX_OFFSET_NORM,
                                        )
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) {
                                                change.consume()
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                isImageTouched = false
                            }
                        }
                    }
                    .testTag("wallpaper_crop_frame"),
                contentAlignment = Alignment.Center,
            ) {
                // Wallpaper image with identical ColorFilter adjustments + graphicsLayer transform
                Image(
                    bitmap = session.bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    filterQuality = FilterQuality.Low,
                    colorFilter = imageColorFilter,
                    modifier = Modifier
                        .requiredSize(baseWidthDp, baseHeightDp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetNormX * frameWidthPx
                            translationY = offsetNormY * frameHeightPx
                        }
                        .testTag("wallpaper_crop_image"),
                )

                // Vignette preview matching home screen
                VignetteOverlay(
                    vignette = wallpaperSettings.vignette,
                    modifier = Modifier.fillMaxSize(),
                    testTagName = "wallpaper_crop_vignette",
                )

                // Contrast/readability scrim matching WallpaperBackgroundLayer on the real screen
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = scrimScale }
                        .background(WallpaperScrimBrush)
                        .testTag("wallpaper_crop_scrim"),
                )

                // Exact shared home screen layout, smoothly dimmed to ~40% while touching the image
                if (showTemplate) {
                    val templateScale = (frameWidthPx / screenW.toFloat()).coerceIn(0.1f, 2.5f)
                    LauncherHomeTemplateOverlay(
                        screenWidthPx = screenW,
                        screenHeightPx = screenH,
                        overlayScale = templateScale,
                        overlayAlpha = templateAlpha,
                        systemBarsPadding = systemBarsPadding,
                        uiState = uiState,
                        statusStreams = statusStreams,
                        getCachedAppIcon = getCachedAppIcon,
                        getCachedAppColor = getCachedAppColor,
                    )
                }

                // Crosshair lines through screen center and battery ring center
                if (showCrosshair) {
                    CropCrosshairOverlay(
                        ringCenterNorm = ringCenterNorm,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Thin crisp screen boundary frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.dp, PureWhite.copy(alpha = 0.7f)),
                )
            }

            // Unified bottom control dock (fades out cleanly while dragging/pinching image, returns ~300ms after release)
            val interactWithControls = !isApplying && !isImageTouched
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .graphicsLayer { alpha = controlsAlpha }
                    .semantics { this[CropControlsAlphaKey] = controlsAlpha }
                    .testTag("crop_controls_dock"),
            ) {
                if (isToolsExpanded) {
                    val panelShape = RoundedCornerShape(14.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxToolsPanelHeight)
                            .clip(panelShape)
                            .background(ObsidianSurface.copy(alpha = 0.80f))
                            .border(1.dp, HairlineBorder, panelShape)
                            .pointerInput(Unit) {
                                // Prevent empty-area taps inside tools drawer from reaching the image behind it
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent(PointerEventPass.Main)
                                    }
                                }
                            }
                            .testTag("crop_tools_panel")
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        // Row 1: Coordinates & scale readout + Reset button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("crop_metrics_badge")
                                    .padding(end = 6.dp),
                            ) {
                                Text(
                                    text = "X: $shiftPxX px  Y: $shiftPxY px  $scalePercentText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            CropCompactChip(
                                label = stringResource(R.string.wallpaper_crop_reset),
                                selected = false,
                                enabled = interactWithControls,
                                onClick = {
                                    mode = WallpaperCropMode.FIT
                                    scale = fillScaleRelativeToFit
                                    offsetNormX = 0f
                                    offsetNormY = 0f
                                },
                                testTag = "wallpaper_crop_reset",
                                minHeight = 28.dp,
                                horizontalPadding = 10.dp,
                                requireHold = true,
                            )
                        }

                        if (isStretchSelected) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.wallpaper_crop_stretch_warning),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSilver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("crop_stretch_warning"),
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Row 2: Fill / Fit / Stretch / Center
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            CropCompactChip(
                                label = stringResource(R.string.wallpaper_crop_mode_fill),
                                selected = isFillSelected,
                                enabled = interactWithControls,
                                onClick = {
                                    mode = WallpaperCropMode.FIT
                                    scale = fillScaleRelativeToFit
                                    offsetNormX = 0f
                                    offsetNormY = 0f
                                },
                                testTag = "crop_mode_fill",
                                modifier = Modifier.weight(1.05f),
                                requireHold = true,
                            )
                            CropCompactChip(
                                label = stringResource(R.string.wallpaper_crop_mode_fit),
                                selected = isFitSelected,
                                enabled = interactWithControls,
                                onClick = {
                                    mode = WallpaperCropMode.FIT
                                    scale = 1.0f
                                    offsetNormX = 0f
                                    offsetNormY = 0f
                                },
                                testTag = "crop_mode_fit",
                                modifier = Modifier.weight(0.88f),
                                requireHold = true,
                            )
                            CropCompactChip(
                                label = stringResource(R.string.wallpaper_crop_mode_stretch),
                                selected = isStretchSelected,
                                enabled = interactWithControls,
                                onClick = {
                                    mode = WallpaperCropMode.STRETCH
                                    scale = 1.0f
                                    offsetNormX = 0f
                                    offsetNormY = 0f
                                },
                                testTag = "crop_mode_stretch",
                                modifier = Modifier.weight(1.05f),
                                requireHold = true,
                            )
                            CropCompactChip(
                                label = stringResource(R.string.wallpaper_crop_center),
                                selected = isCentered,
                                enabled = interactWithControls,
                                onClick = {
                                    offsetNormX = 0f
                                    offsetNormY = 0f
                                },
                                testTag = "crop_mode_center",
                                modifier = Modifier.weight(1.08f),
                                requireHold = true,
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Row 3: Template / Crosshair / Precise toggles
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            CropCompactChip(
                                label = stringResource(R.string.wallpaper_crop_template),
                                selected = showTemplate,
                                enabled = interactWithControls,
                                onClick = { showTemplate = !showTemplate },
                                testTag = "crop_toggle_template",
                                modifier = Modifier.weight(1f),
                            )
                            CropCompactChip(
                                label = stringResource(R.string.wallpaper_crop_crosshair),
                                selected = showCrosshair,
                                enabled = interactWithControls,
                                onClick = { showCrosshair = !showCrosshair },
                                testTag = "crop_toggle_crosshair",
                                modifier = Modifier.weight(1f),
                            )
                            CropCompactChip(
                                label = stringResource(R.string.wallpaper_crop_precise),
                                selected = preciseMode,
                                enabled = interactWithControls,
                                onClick = { preciseMode = !preciseMode },
                                testTag = "crop_toggle_precise",
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Row 4: 1px nudge arrows + 0.5% zoom buttons (hold-repeat enabled)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            RepeatableCropIconButton(
                                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.wallpaper_crop_nudge_left),
                                enabled = interactWithControls,
                                onStep = {
                                    offsetNormX = (offsetNormX - nudgeXStep).coerceIn(
                                        WallpaperCropTransform.MIN_OFFSET_NORM,
                                        WallpaperCropTransform.MAX_OFFSET_NORM,
                                    )
                                },
                                testTag = "crop_nudge_left",
                                modifier = Modifier.weight(1f),
                            )
                            RepeatableCropIconButton(
                                icon = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = stringResource(R.string.wallpaper_crop_nudge_up),
                                enabled = interactWithControls,
                                onStep = {
                                    offsetNormY = (offsetNormY - nudgeYStep).coerceIn(
                                        WallpaperCropTransform.MIN_OFFSET_NORM,
                                        WallpaperCropTransform.MAX_OFFSET_NORM,
                                    )
                                },
                                testTag = "crop_nudge_up",
                                modifier = Modifier.weight(1f),
                            )
                            RepeatableCropIconButton(
                                icon = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.wallpaper_crop_nudge_down),
                                enabled = interactWithControls,
                                onStep = {
                                    offsetNormY = (offsetNormY + nudgeYStep).coerceIn(
                                        WallpaperCropTransform.MIN_OFFSET_NORM,
                                        WallpaperCropTransform.MAX_OFFSET_NORM,
                                    )
                                },
                                testTag = "crop_nudge_down",
                                modifier = Modifier.weight(1f),
                            )
                            RepeatableCropIconButton(
                                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.wallpaper_crop_nudge_right),
                                enabled = interactWithControls,
                                onStep = {
                                    offsetNormX = (offsetNormX + nudgeXStep).coerceIn(
                                        WallpaperCropTransform.MIN_OFFSET_NORM,
                                        WallpaperCropTransform.MAX_OFFSET_NORM,
                                    )
                                },
                                testTag = "crop_nudge_right",
                                modifier = Modifier.weight(1f),
                            )
                            RepeatableCropIconButton(
                                icon = Icons.Rounded.Remove,
                                contentDescription = stringResource(R.string.wallpaper_crop_zoom_out),
                                enabled = interactWithControls,
                                onStep = {
                                    scale = (scale - FINE_ZOOM_STEP).coerceIn(
                                        WallpaperCropTransform.MIN_SCALE,
                                        WallpaperCropTransform.MAX_SCALE,
                                    )
                                },
                                testTag = "crop_zoom_out",
                                modifier = Modifier.weight(1f),
                            )
                            RepeatableCropIconButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.wallpaper_crop_zoom_in),
                                enabled = interactWithControls,
                                onStep = {
                                    scale = (scale + FINE_ZOOM_STEP).coerceIn(
                                        WallpaperCropTransform.MIN_SCALE,
                                        WallpaperCropTransform.MAX_SCALE,
                                    )
                                },
                                testTag = "crop_zoom_in",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Always-visible 3-button bottom bar: Отмена / Инструменты / Готово
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(PointerEventPass.Main)
                                }
                            }
                        },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CropBottomButton(
                        label = stringResource(R.string.wallpaper_crop_cancel),
                        emphasized = false,
                        enabled = interactWithControls,
                        onClick = onCancel,
                        testTag = "wallpaper_crop_cancel",
                        modifier = Modifier.weight(1f),
                    )
                    CropBottomButton(
                        label = stringResource(R.string.wallpaper_crop_tools),
                        emphasized = isToolsExpanded,
                        enabled = interactWithControls,
                        onClick = { isToolsExpanded = !isToolsExpanded },
                        testTag = "wallpaper_crop_tools",
                        modifier = Modifier.weight(1.15f),
                    )
                    CropBottomButton(
                        label = stringResource(R.string.wallpaper_crop_done),
                        emphasized = true,
                        enabled = interactWithControls,
                        onClick = {
                            onConfirm(
                                WallpaperCropTransform(
                                    mode = mode,
                                    scale = scale,
                                    offsetNormX = offsetNormX,
                                    offsetNormY = offsetNormY,
                                ),
                                screenW,
                                screenH,
                            )
                        },
                        testTag = "wallpaper_crop_done",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CropCrosshairOverlay(
    ringCenterNorm: Offset,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier.testTag("crop_crosshair_overlay"),
    ) {
        val shadowStrokePx = 1.8.dp.toPx()
        val lineStrokePx = 0.9.dp.toPx()
        val reticleRadiusPx = 4.dp.toPx()
        val shadowColor = VoidBlack.copy(alpha = 0.45f)
        val screenColor = PureWhite.copy(alpha = 0.65f)
        val ringColor = BatteryHighGreen.copy(alpha = 0.80f)

        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        drawLine(shadowColor, Offset(0f, cy), Offset(size.width, cy), strokeWidth = shadowStrokePx)
        drawLine(shadowColor, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = shadowStrokePx)
        drawLine(screenColor, Offset(0f, cy), Offset(size.width, cy), strokeWidth = lineStrokePx)
        drawLine(screenColor, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = lineStrokePx)
        drawCircle(screenColor, radius = reticleRadiusPx, center = Offset(cx, cy), style = Stroke(lineStrokePx))

        val rx = ringCenterNorm.x * size.width
        val ry = ringCenterNorm.y * size.height
        drawLine(shadowColor, Offset(0f, ry), Offset(size.width, ry), strokeWidth = shadowStrokePx)
        drawLine(shadowColor, Offset(rx, 0f), Offset(rx, size.height), strokeWidth = shadowStrokePx)
        drawLine(ringColor, Offset(0f, ry), Offset(size.width, ry), strokeWidth = lineStrokePx)
        drawLine(ringColor, Offset(rx, 0f), Offset(rx, size.height), strokeWidth = lineStrokePx)
        drawCircle(ringColor, radius = reticleRadiusPx, center = Offset(rx, ry), style = Stroke(lineStrokePx))
    }
}

@Composable
private fun RepeatableCropIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onStep: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val currentOnStep by rememberUpdatedState(onStep)
    val coroutineScope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }

    val bgColor = when {
        !enabled -> ObsidianSurface.copy(alpha = 0.65f)
        isPressed -> ObsidianSurfaceVariant.copy(alpha = 0.95f)
        else -> ObsidianSurfaceVariant.copy(alpha = 0.72f)
    }
    val borderColor = when {
        !enabled -> HairlineBorder.copy(alpha = 0.45f)
        isPressed -> PureWhite.copy(alpha = 0.70f)
        else -> HairlineBorder
    }
    val tint = if (enabled) PureWhite else MutedSilver.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                this.role = Role.Button
                if (enabled) {
                    onClick {
                        currentOnStep()
                        true
                    }
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isPressed = true
                    currentOnStep()
                    val repeatJob = coroutineScope.launch {
                        delay(HOLD_REPEAT_INITIAL_DELAY_MS)
                        while (isActive) {
                            currentOnStep()
                            delay(HOLD_REPEAT_INTERVAL_MS)
                        }
                    }
                    try {
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        repeatJob.cancel()
                        isPressed = false
                    }
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LauncherHomeTemplateOverlay(
    screenWidthPx: Int,
    screenHeightPx: Int,
    overlayScale: Float,
    overlayAlpha: Float,
    systemBarsPadding: PaddingValues,
    uiState: LauncherUiState,
    statusStreams: DeviceStatusStreams?,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap?,
    getCachedAppColor: (InstalledApp) -> Color? = { null },
) {
    val density = LocalDensity.current
    val virtualWidthDp = with(density) { screenWidthPx.coerceAtLeast(1).toDp() }
    val virtualHeightDp = with(density) { screenHeightPx.coerceAtLeast(1).toDp() }
    val fontOption = uiState.fontSettings.fontOption
    val templateTypography = remember(fontOption) { launcherTypography(fontOption) }
    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    val listState = rememberLazyListState()
    val effectiveStreams = statusStreams ?: remember { DeviceStatusStreams(DeviceStatus()) }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = templateTypography,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = overlayAlpha }
                .semantics { this[CropTemplateAlphaKey] = overlayAlpha }
                .testTag("wallpaper_crop_template"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .requiredSize(virtualWidthDp, virtualHeightDp)
                    .graphicsLayer {
                        scaleX = overlayScale
                        scaleY = overlayScale
                    },
            ) {
                LauncherHomeContent(
                    uiState = uiState,
                    activeStreams = effectiveStreams,
                    listState = listState,
                    selectedBucketState = remember { androidx.compose.runtime.mutableStateOf<Char?>(null) },
                    textMeasurer = textMeasurer,
                    getCachedAppIcon = getCachedAppIcon,
                    getCachedAppColor = getCachedAppColor,
                    systemBarsPadding = systemBarsPadding,
                    isTemplatePreview = true,
                )
            }
        }
    }
}

@Composable
private fun CropCompactChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    minHeight: androidx.compose.ui.unit.Dp = 32.dp,
    horizontalPadding: androidx.compose.ui.unit.Dp = 4.dp,
    requireHold: Boolean = false,
) {
    val bgColor = if (selected) {
        ObsidianSurfaceVariant.copy(alpha = 0.92f)
    } else {
        ObsidianSurface.copy(alpha = 0.72f)
    }
    val borderColor = if (selected) PureWhite.copy(alpha = 0.65f) else HairlineBorder
    val textColor = when {
        !enabled -> MutedSilver.copy(alpha = 0.45f)
        selected -> PureWhite
        else -> SoftWhite
    }
    val interactionModifier = if (requireHold) {
        Modifier.holdToActivate(
            enabled = enabled,
            shape = RoundedCornerShape(8.dp),
            onActivate = onClick,
        )
    } else {
        Modifier.clickable(enabled = enabled, onClick = onClick)
    }
    Box(
        modifier = modifier
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .then(interactionModifier)
            .padding(horizontal = horizontalPadding, vertical = 4.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CropBottomButton(
    label: String,
    emphasized: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (emphasized && enabled) {
        ObsidianSurfaceVariant.copy(alpha = 0.90f)
    } else {
        ObsidianSurface.copy(alpha = 0.84f)
    }
    val borderColor = when {
        !enabled -> HairlineBorder.copy(alpha = 0.45f)
        emphasized -> PureWhite.copy(alpha = 0.65f)
        else -> HairlineBorder
    }
    val textColor = when {
        !enabled -> MutedSilver.copy(alpha = 0.45f)
        emphasized -> PureWhite
        else -> SoftWhite
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
