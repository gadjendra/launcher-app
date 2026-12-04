package com.example.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.VignetteSettings
import com.example.data.WallpaperSettings
import com.example.data.buildWallpaperColorMatrix
import com.example.data.formatThrowableDiagnostic
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal sealed interface PickedPhotoOutcome {
    data class Success(val uri: Uri) : PickedPhotoOutcome
    data object Cancelled : PickedPhotoOutcome
    data class Failed(val errorDetail: String) : PickedPhotoOutcome
}

internal fun extractPickedImageUri(data: Intent?): Uri? {
    if (data == null) return null
    data.data?.let { return it }
    val clipData = data.clipData
    if (clipData != null && clipData.itemCount > 0) {
        for (i in 0 until clipData.itemCount) {
            clipData.getItemAt(i)?.uri?.let { return it }
        }
    }
    IntentCompat.getParcelableExtra(data, Intent.EXTRA_STREAM, Uri::class.java)?.let { return it }
    IntentCompat.getParcelableArrayListExtra(data, Intent.EXTRA_STREAM, Uri::class.java)
        ?.firstOrNull()
        ?.let { return it }
    return null
}

internal fun resolvePickedPhotoOutcome(
    resultCode: Int,
    data: Intent?,
    missingUriErrorText: String = "No photo URI received (resultCode=$resultCode, hasData=${data != null})",
): PickedPhotoOutcome {
    val uri = extractPickedImageUri(data)
    if (uri != null) {
        return PickedPhotoOutcome.Success(uri)
    }
    if (resultCode == Activity.RESULT_CANCELED) {
        return PickedPhotoOutcome.Cancelled
    }
    return PickedPhotoOutcome.Failed(
        errorDetail = "IllegalStateException: $missingUriErrorText",
    )
}

internal fun createGetContentImageIntent(): Intent =
    Intent(Intent.ACTION_GET_CONTENT).apply {
        type = "image/*"
        addCategory(Intent.CATEGORY_OPENABLE)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

private val PreferredGalleryPackages = listOf(
    "com.sec.android.gallery3d",
    "com.android.gallery3d",
    "com.miui.gallery",
    "com.oppo.gallery3d",
    "com.coloros.gallery3d",
    "com.vivo.gallery",
    "com.oneplus.gallery",
    "com.huawei.photos",
)

private val PreferredDocumentsPackages = listOf(
    "com.android.documentsui",
    "com.google.android.documentsui",
    "com.android.providers.media",
    "com.android.providers.media.module",
)

internal fun preferLightweightImagePickerComponent(candidates: List<ResolveInfo>): ComponentName? {
    val usable = candidates.filter { info ->
        val act = info.activityInfo ?: return@filter false
        act.packageName != "android" && act.exported
    }
    if (usable.isEmpty()) return null

    fun firstMatching(predicate: (ResolveInfo) -> Boolean): ResolveInfo? = usable.firstOrNull(predicate)

    val chosen =
        firstMatching { it.activityInfo.packageName in PreferredGalleryPackages }
            ?: firstMatching { it.activityInfo.packageName.contains("gallery", ignoreCase = true) }
            ?: firstMatching { it.activityInfo.packageName in PreferredDocumentsPackages }
            ?: firstMatching { it.activityInfo.packageName == "com.google.android.apps.photos" }
            ?: usable.first()

    return ComponentName(chosen.activityInfo.packageName, chosen.activityInfo.name)
}

internal fun resolveLightweightGetContentIntent(context: Context): Intent {
    val baseIntent = createGetContentImageIntent()
    val pm = context.packageManager
    val resolved = runCatching {
        @Suppress("DEPRECATION")
        pm.resolveActivity(baseIntent, PackageManager.MATCH_DEFAULT_ONLY)
    }.getOrNull()

    // If Android already has a single handler or user-selected default, let it open directly.
    if (resolved?.activityInfo == null || resolved.activityInfo.packageName != "android") {
        return baseIntent
    }

    // Multiple handlers exist with no default: target the lightest local gallery/documents handler to avoid ResolverActivity.
    val candidates = runCatching {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(baseIntent, PackageManager.MATCH_DEFAULT_ONLY)
    }.getOrDefault(emptyList())

    val preferredComponent = preferLightweightImagePickerComponent(candidates)
    return if (preferredComponent != null) {
        Intent(baseIntent).apply { component = preferredComponent }
    } else {
        baseIntent
    }
}

internal val WallpaperScrimBrush: Brush = Brush.verticalGradient(
    0.0f to VoidBlack.copy(alpha = 0.42f),
    0.26f to VoidBlack.copy(alpha = 0.16f),
    0.72f to VoidBlack.copy(alpha = 0.22f),
    1.0f to VoidBlack.copy(alpha = 0.48f),
)

internal fun buildWallpaperColorFilter(settings: WallpaperSettings): ColorFilter? {
    return if (
        settings.brightness == 1f &&
        settings.saturation == 1f &&
        settings.contrast == 1f
    ) {
        null
    } else {
        ColorFilter.colorMatrix(
            buildWallpaperColorMatrix(
                brightness = settings.brightness,
                saturation = settings.saturation,
                contrast = settings.contrast,
            ),
        )
    }
}

internal fun computeWallpaperScrimAlpha(brightness: Float): Float {
    return ((WallpaperSettings.MAX_BRIGHTNESS + 0.10f - brightness) /
        (WallpaperSettings.MAX_BRIGHTNESS + 0.10f - WallpaperSettings.MIN_BRIGHTNESS))
        .coerceIn(0.25f, 1.0f)
}

@Composable
internal fun WallpaperBackgroundLayer(
    bitmap: ImageBitmap?,
    settings: WallpaperSettings,
    modifier: Modifier = Modifier,
    imageTestTag: String = "launcher_wallpaper_image",
) {
    if (!settings.hasWallpaper || bitmap == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(VoidBlack),
        )
        return
    }

    val colorFilter = remember(settings.brightness, settings.saturation, settings.contrast) {
        buildWallpaperColorFilter(settings)
    }
    // Gentle edge scrim for crisp white typography over any wallpaper; weakens as user raises brightness
    val scrimScale = remember(settings.brightness) {
        computeWallpaperScrimAlpha(settings.brightness)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack),
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Low,
            colorFilter = colorFilter,
            modifier = Modifier
                .fillMaxSize()
                .testTag(imageTestTag),
        )
        VignetteOverlay(
            vignette = settings.vignette,
            modifier = Modifier.fillMaxSize(),
            testTagName = "${imageTestTag}_vignette",
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrimScale }
                .background(WallpaperScrimBrush),
        )
    }
}

@Composable
internal fun WallpaperSettingsDialog(
    bitmap: ImageBitmap?,
    settings: WallpaperSettings,
    errorMessage: String? = null,
    isLoading: Boolean = false,
    onPickImageUri: (Uri) -> Unit,
    onPickFailed: (String) -> Unit = {},
    onClearError: () -> Unit = {},
    onAdjustPosition: () -> Unit = {},
    onRemoveWallpaper: () -> Unit,
    onAdjustmentsChange: (brightness: Float?, saturation: Float?, contrast: Float?, persistNow: Boolean) -> Unit,
    onResetAdjustments: () -> Unit,
    onVignetteChange: (VignetteSettings, Boolean) -> Unit = { _, _ -> },
    onResetVignette: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var preResolvedPickerIntent by remember { mutableStateOf<Intent?>(null) }
    var isOpeningPicker by remember { mutableStateOf(false) }
    var pendingLaunchCount by remember { mutableIntStateOf(0) }
    var pausedDuringPicker by remember { mutableStateOf(false) }
    var resumeGeneration by remember { mutableIntStateOf(0) }

    LaunchedEffect(context) {
        preResolvedPickerIntent = withContext(Dispatchers.IO) {
            resolveLightweightGetContentIntent(context)
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        isOpeningPicker = false
        pausedDuringPicker = false
        val missingUriMsg = context.getString(
            R.string.wallpaper_pick_missing_uri_error,
            result.resultCode,
            (result.data != null).toString(),
        )
        when (val outcome = resolvePickedPhotoOutcome(result.resultCode, result.data, missingUriMsg)) {
            is PickedPhotoOutcome.Success -> {
                onClearError()
                onPickImageUri(outcome.uri)
            }
            PickedPhotoOutcome.Cancelled -> Unit
            is PickedPhotoOutcome.Failed -> onPickFailed(outcome.errorDetail)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (isOpeningPicker) {
                        pausedDuringPicker = true
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (isOpeningPicker && pausedDuringPicker) {
                        resumeGeneration += 1
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(resumeGeneration) {
        if (resumeGeneration > 0 && isOpeningPicker) {
            delay(300)
            isOpeningPicker = false
            pausedDuringPicker = false
        }
    }

    LaunchedEffect(pendingLaunchCount) {
        if (pendingLaunchCount > 0) {
            // Render the "Открываю выбор фото..." feedback and disabled state on screen first
            withFrameNanos { }
            val primaryIntent = preResolvedPickerIntent ?: createGetContentImageIntent()
            try {
                imagePickerLauncher.launch(primaryIntent)
            } catch (_: Throwable) {
                try {
                    imagePickerLauncher.launch(createGetContentImageIntent())
                } catch (t: Throwable) {
                    isOpeningPicker = false
                    pausedDuringPicker = false
                    onPickFailed(formatThrowableDiagnostic(t))
                }
            }
        }
    }

    var isPanelHidden by remember { mutableStateOf(false) }
    val noIndicationInteraction = remember { MutableInteractionSource() }

    BackHandler {
        if (isPanelHidden) {
            isPanelHidden = false
        } else {
            onDismiss()
        }
    }

    if (isPanelHidden) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = noIndicationInteraction,
                    indication = null,
                    onClick = { isPanelHidden = false },
                )
                .testTag("wallpaper_reveal_touch_layer"),
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        val maxPanelHeight = (maxHeight * 0.45f).coerceAtLeast(180.dp)
        val panelShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .heightIn(max = maxPanelHeight)
                .clip(panelShape)
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, panelShape)
                .testTag("wallpaper_dialog")
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.wallpaper_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wallpaper_dialog_title"),
                )
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { isPanelHidden = true }
                        .padding(horizontal = 6.dp)
                        .testTag("wallpaper_hide_panel_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianSurfaceVariant)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.wallpaper_hide_panel),
                            style = MaterialTheme.typography.labelMedium,
                            color = SoftWhite,
                            maxLines = 1,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("wallpaper_dialog_close"),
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
                    .verticalScroll(rememberScrollState()),
            ) {
                val isBusy = isOpeningPicker || isLoading

                WallpaperActionButton(
                    label = stringResource(R.string.wallpaper_pick_photo),
                    enabled = !isBusy,
                    emphasized = true,
                    onClick = {
                        if (!isBusy) {
                            if (!errorMessage.isNullOrBlank()) {
                                onClearError()
                            }
                            pausedDuringPicker = false
                            isOpeningPicker = true
                            pendingLaunchCount += 1
                        }
                    },
                    testTag = "wallpaper_pick_button",
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isOpeningPicker || isLoading) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("wallpaper_status_indicator"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = PureWhite,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isLoading) R.string.wallpaper_loading else R.string.wallpaper_opening_picker,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftWhite,
                            maxLines = 2,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                WallpaperActionButton(
                    label = stringResource(R.string.wallpaper_adjust_position),
                    enabled = settings.hasWallpaper && !isBusy,
                    emphasized = false,
                    onClick = onAdjustPosition,
                    testTag = "wallpaper_adjust_button",
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(6.dp))

                WallpaperSecondaryButton(
                    label = stringResource(R.string.wallpaper_remove),
                    enabled = settings.hasWallpaper && !isBusy,
                    onClick = onRemoveWallpaper,
                    testTag = "wallpaper_remove_button",
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRose,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wallpaper_error_text"),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                val onBrightnessChange = remember(onAdjustmentsChange) {
                    { newValue: Float -> onAdjustmentsChange(newValue, null, null, false) }
                }
                val onBrightnessFinish = remember(onAdjustmentsChange) {
                    { finalValue: Float -> onAdjustmentsChange(finalValue, null, null, true) }
                }
                val onSaturationChange = remember(onAdjustmentsChange) {
                    { newValue: Float -> onAdjustmentsChange(null, newValue, null, false) }
                }
                val onSaturationFinish = remember(onAdjustmentsChange) {
                    { finalValue: Float -> onAdjustmentsChange(null, finalValue, null, true) }
                }
                val onContrastChange = remember(onAdjustmentsChange) {
                    { newValue: Float -> onAdjustmentsChange(null, null, newValue, false) }
                }
                val onContrastFinish = remember(onAdjustmentsChange) {
                    { finalValue: Float -> onAdjustmentsChange(null, null, finalValue, true) }
                }

                WallpaperSliderRow(
                    label = stringResource(R.string.wallpaper_brightness),
                    valueText = "${(settings.brightness * 100f).roundToInt()}%",
                    value = settings.brightness,
                    valueRange = WallpaperSettings.MIN_BRIGHTNESS..WallpaperSettings.MAX_BRIGHTNESS,
                    enabled = settings.hasWallpaper && !isBusy,
                    onValueChange = onBrightnessChange,
                    onValueChangeFinished = onBrightnessFinish,
                    testTag = "wallpaper_brightness_slider",
                )

                Spacer(modifier = Modifier.height(6.dp))

                WallpaperSliderRow(
                    label = stringResource(R.string.wallpaper_saturation),
                    valueText = "${(settings.saturation * 100f).roundToInt()}%",
                    value = settings.saturation,
                    valueRange = WallpaperSettings.MIN_SATURATION..WallpaperSettings.MAX_SATURATION,
                    enabled = settings.hasWallpaper && !isBusy,
                    onValueChange = onSaturationChange,
                    onValueChangeFinished = onSaturationFinish,
                    testTag = "wallpaper_saturation_slider",
                )

                Spacer(modifier = Modifier.height(6.dp))

                WallpaperSliderRow(
                    label = stringResource(R.string.wallpaper_contrast),
                    valueText = "${(settings.contrast * 100f).roundToInt()}%",
                    value = settings.contrast,
                    valueRange = WallpaperSettings.MIN_CONTRAST..WallpaperSettings.MAX_CONTRAST,
                    enabled = settings.hasWallpaper && !isBusy,
                    onValueChange = onContrastChange,
                    onValueChangeFinished = onContrastFinish,
                    testTag = "wallpaper_contrast_slider",
                )

                Spacer(modifier = Modifier.height(10.dp))

                WallpaperActionButton(
                    label = stringResource(R.string.wallpaper_reset),
                    enabled = settings.hasWallpaper && !isBusy && (
                        settings.brightness != WallpaperSettings.DEFAULT_BRIGHTNESS ||
                            settings.saturation != WallpaperSettings.DEFAULT_SATURATION ||
                            settings.contrast != WallpaperSettings.DEFAULT_CONTRAST
                        ),
                    emphasized = false,
                    onClick = onResetAdjustments,
                    testTag = "wallpaper_reset_button",
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(14.dp))

                WallpaperVignetteSection(
                    vignette = settings.vignette,
                    hasWallpaper = settings.hasWallpaper,
                    isBusy = isBusy,
                    onVignetteChange = onVignetteChange,
                    onResetVignette = onResetVignette,
                )
            }
        }
    }
}

@Composable
private fun WallpaperActionButton(
    label: String,
    enabled: Boolean,
    emphasized: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val bgColor = when {
        !enabled -> ObsidianSurface
        emphasized -> ObsidianSurfaceVariant
        else -> ObsidianSurface
    }
    val borderColor = when {
        !enabled -> HairlineBorder.copy(alpha = 0.5f)
        emphasized -> PureWhite.copy(alpha = 0.45f)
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
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = textColor,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WallpaperSecondaryButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(VoidBlack.copy(alpha = if (enabled) 0.45f else 0.20f))
                .border(
                    width = 1.dp,
                    color = if (enabled) HairlineBorder else HairlineBorder.copy(alpha = 0.40f),
                    shape = RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 16.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) SoftWhite else MutedSilver.copy(alpha = 0.45f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WallpaperSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    testTag: String,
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
            modifier = Modifier.testTag(testTag),
        )
    }
}
