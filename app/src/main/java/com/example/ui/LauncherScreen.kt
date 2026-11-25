package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.util.LruCache
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AutoLocationStatus
import com.example.data.BatteryIndicatorStatus
import com.example.data.CellularIndicatorStatus
import com.example.data.CitySearchResult
import com.example.data.DeviceStatus
import com.example.data.DeviceStatusStreams
import com.example.data.IndicatorPaletteColors
import com.example.data.IndicatorPalettePreset
import com.example.data.LauncherFontOption
import com.example.data.StoredWeatherState
import com.example.data.VignetteSettings
import com.example.data.WallpaperCropTransform
import com.example.data.WeatherLocationMode
import com.example.data.WifiIndicatorStatus
import com.example.data.indicatorColorForPercent
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.model.StableList
import com.example.ui.theme.DimTrack
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.launcherTypography
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherScreen(
    uiState: LauncherUiState,
    deviceStatus: DeviceStatus = DeviceStatus(),
    statusStreams: DeviceStatusStreams? = null,
    listState: LazyListState = rememberLazyListState(),
    getCachedAppIcon: (InstalledApp) -> ImageBitmap? = { null },
    resetOverlaySignal: Int = 0,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLaunchTopMatch: () -> Unit,
    onAddToHomeScreen: (InstalledApp) -> Unit,
    onRemoveFromHomeScreen: (InstalledApp) -> Unit,
    onMoveHomeAppUp: (InstalledApp) -> Unit = {},
    onMoveHomeAppDown: (InstalledApp) -> Unit = {},
    onMoveHomeAppToTop: (InstalledApp) -> Unit = {},
    onMoveHomeAppToEnd: (InstalledApp) -> Unit = {},
    onOpenAppInfo: (InstalledApp) -> Unit,
    onUninstallApp: (InstalledApp) -> Unit,
    onSelectAppForMenu: (InstalledApp?) -> Unit,
    onDismissError: () -> Unit,
    onOpenCityPicker: () -> Unit = {},
    onCloseCityPicker: () -> Unit = {},
    onCitySearchQueryChange: (String) -> Unit = {},
    onCitySearchSubmit: () -> Unit = {},
    onSelectCity: (CitySearchResult) -> Unit = {},
    onSelectLocationMode: (WeatherLocationMode) -> Unit = {},
    onLocationPermissionResult: (Boolean) -> Unit = {},
    onSelectHomeIconStyle: (HomeIconStyle) -> Unit = {},
    onPickWallpaperUri: (Uri) -> Unit = {},
    onOpenWallpaperCrop: () -> Unit = {},
    onConfirmWallpaperCrop: (WallpaperCropTransform, Int, Int) -> Unit = { _, _, _ -> },
    onCancelWallpaperCrop: () -> Unit = {},
    onRemoveWallpaper: () -> Unit = {},
    onWallpaperAdjustmentsChange: (brightness: Float?, saturation: Float?, contrast: Float?, persistNow: Boolean) -> Unit = { _, _, _, _ -> },
    onResetWallpaperAdjustments: () -> Unit = {},
    onVignetteChange: (VignetteSettings, Boolean) -> Unit = { _, _ -> },
    onResetVignette: () -> Unit = {},
    onWallpaperPickFailed: (String) -> Unit = {},
    onClearWallpaperError: () -> Unit = {},
    onSelectIndicatorPreset: (IndicatorPalettePreset) -> Unit = {},
    onUpdateCustomIndicatorColors: (IndicatorPaletteColors) -> Unit = {},
    onUpdateCustomIndicatorColorsChange: ((IndicatorPaletteColors, Boolean) -> Unit)? = null,
    onResetIndicatorColors: () -> Unit = {},
    onSelectFont: (LauncherFontOption) -> Unit = {},
    onUpdateFontColor: (Color) -> Unit = {},
    onUpdateFontColorChange: ((Color, Boolean) -> Unit)? = null,
    onResetFontSettings: () -> Unit = {},
) {
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    val errorTemplate = stringResource(R.string.app_launch_error)
    LaunchedEffect(uiState.launchErrorAppLabel) {
        val failedLabel = uiState.launchErrorAppLabel ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(String.format(errorTemplate, failedLabel))
        onDismissError()
    }

    var selectedBucket by remember { mutableStateOf<Char?>(null) }
    var isIconStyleDialogOpen by remember { mutableStateOf(false) }
    var isWallpaperDialogOpen by remember { mutableStateOf(false) }
    var isIndicatorColorsDialogOpen by remember { mutableStateOf(false) }
    var isFontDialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(resetOverlaySignal) {
        if (resetOverlaySignal > 0) {
            selectedBucket = null
            isIconStyleDialogOpen = false
            isIndicatorColorsDialogOpen = false
            isFontDialogOpen = false
            onCancelWallpaperCrop()
            if (isWallpaperDialogOpen) {
                isWallpaperDialogOpen = false
                onClearWallpaperError()
            }
        }
    }

    LaunchedEffect(uiState.searchQuery) {
        if (uiState.searchQuery.isNotEmpty() && selectedBucket != null) {
            selectedBucket = null
        }
    }

    BackHandler(
        enabled = isFontDialogOpen ||
            isIndicatorColorsDialogOpen ||
            isWallpaperDialogOpen ||
            isIconStyleDialogOpen ||
            uiState.selectedAppForMenu != null ||
            selectedBucket != null ||
            uiState.searchQuery.isNotEmpty(),
    ) {
        when {
            isFontDialogOpen -> isFontDialogOpen = false
            isIndicatorColorsDialogOpen -> isIndicatorColorsDialogOpen = false
            isWallpaperDialogOpen -> {
                isWallpaperDialogOpen = false
                onClearWallpaperError()
            }
            isIconStyleDialogOpen -> isIconStyleDialogOpen = false
            uiState.selectedAppForMenu != null -> onSelectAppForMenu(null)
            selectedBucket != null -> selectedBucket = null
            uiState.searchQuery.isNotEmpty() -> {
                onClearSearch()
                focusManager.clearFocus()
            }
        }
    }

    val activeStreams = statusStreams ?: remember { DeviceStatusStreams(deviceStatus) }.also {
        SideEffect { it.update(deviceStatus) }
    }

    val isSearching = uiState.searchQuery.isNotBlank()
    val showAlphabetRail = !uiState.isLoading && !isSearching && uiState.indexData.railSymbols.isNotEmpty()

    val onBucketSelected = remember {
        { symbol: Char ->
            if (selectedBucket != symbol) {
                selectedBucket = symbol
            }
        }
    }
    val onDismissPopup = remember {
        { selectedBucket = null }
    }
    val onAppClick = remember(onLaunchApp, focusManager) {
        { app: InstalledApp ->
            selectedBucket = null
            focusManager.clearFocus()
            onLaunchApp(app)
        }
    }
    val onAppLongClick = remember(onSelectAppForMenu, focusManager) {
        { app: InstalledApp ->
            focusManager.clearFocus()
            onSelectAppForMenu(app)
        }
    }
    val onClockLongPress = remember(focusManager) {
        {
            focusManager.clearFocus()
            isFontDialogOpen = true
        }
    }

    val fontOption = uiState.fontSettings.fontOption
    val fontColor = uiState.fontSettings.fontColor
    val activeTypography = remember(fontOption) { launcherTypography(fontOption) }
    val sharedTextMeasurer = rememberTextMeasurer(cacheSize = 64)
    val layoutDirection = LocalLayoutDirection.current
    val systemBarsInsets = WindowInsets.statusBars.union(WindowInsets.navigationBars).asPaddingValues()
    val capturedSystemBarsPadding = PaddingValues(
        start = systemBarsInsets.calculateStartPadding(layoutDirection),
        top = systemBarsInsets.calculateTopPadding(),
        end = systemBarsInsets.calculateEndPadding(layoutDirection),
        bottom = systemBarsInsets.calculateBottomPadding(),
    )
    var hostRootSizePx by remember { mutableStateOf(IntSize.Zero) }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = activeTypography,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    if (size.width > 0 && size.height > 0 && hostRootSizePx != size) {
                        hostRootSizePx = size
                    }
                },
        ) {
            WallpaperBackgroundLayer(
                bitmap = uiState.wallpaperBitmap,
                settings = uiState.wallpaperSettings,
            )

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .imePadding(),
                    )
                },
            ) { _ ->
                LauncherHomeContent(
                    uiState = uiState,
                    activeStreams = activeStreams,
                    listState = listState,
                    selectedBucket = selectedBucket,
                    textMeasurer = sharedTextMeasurer,
                    getCachedAppIcon = getCachedAppIcon,
                    systemBarsPadding = capturedSystemBarsPadding,
                    isTemplatePreview = false,
                    onAppClick = onAppClick,
                    onAppLongClick = onAppLongClick,
                    onBucketSelected = onBucketSelected,
                    onDismissPopup = onDismissPopup,
                    onLongClickClock = onClockLongPress,
                    onLongClickBatteryRing = {
                        focusManager.clearFocus()
                        isIndicatorColorsDialogOpen = true
                    },
                    onTapHomeEmptySpace = { focusManager.clearFocus() },
                    onLongPressHomeEmptySpace = {
                        focusManager.clearFocus()
                        isWallpaperDialogOpen = true
                    },
                    onLongClickWeather = {
                        focusManager.clearFocus()
                        onOpenCityPicker()
                    },
                    onSearchQueryChange = { newQuery ->
                        selectedBucket = null
                        onSearchQueryChange(newQuery)
                    },
                    onClearSearch = onClearSearch,
                    onSearchAction = {
                        focusManager.clearFocus()
                        onLaunchTopMatch()
                    },
                )
            } // closes Scaffold

            if (isWallpaperDialogOpen && uiState.wallpaperCropSession == null) {
                WallpaperSettingsDialog(
                    bitmap = uiState.wallpaperBitmap,
                    settings = uiState.wallpaperSettings,
                    errorMessage = uiState.wallpaperErrorMessage,
                    isLoading = uiState.isWallpaperLoading,
                    onPickImageUri = onPickWallpaperUri,
                    onPickFailed = onWallpaperPickFailed,
                    onClearError = onClearWallpaperError,
                    onAdjustPosition = onOpenWallpaperCrop,
                    onRemoveWallpaper = onRemoveWallpaper,
                    onAdjustmentsChange = onWallpaperAdjustmentsChange,
                    onResetAdjustments = onResetWallpaperAdjustments,
                    onVignetteChange = onVignetteChange,
                    onResetVignette = onResetVignette,
                    onDismiss = {
                        isWallpaperDialogOpen = false
                        onClearWallpaperError()
                    },
                )
            }
        } // closes root Wallpaper Box
    } // closes active typography MaterialTheme

    val menuApp = uiState.selectedAppForMenu
    if (menuApp != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val homeIndex = remember(menuApp.componentKey, uiState.homeApps) {
            uiState.homeApps.indexOfFirst { it.componentKey == menuApp.componentKey }
        }
        val isFirstHomeApp = homeIndex == 0
        val isLastHomeApp = homeIndex >= 0 && homeIndex == uiState.homeApps.lastIndex
        ModalBottomSheet(
            onDismissRequest = { onSelectAppForMenu(null) },
            sheetState = sheetState,
            containerColor = ObsidianSurface,
            contentColor = PureWhite,
        ) {
            AppActionsSheetContent(
                app = menuApp,
                homeIconStyle = uiState.homeIconStyle,
                canAddMoreHomeApps = uiState.canAddMoreHomeApps,
                isFirstHomeApp = isFirstHomeApp,
                isLastHomeApp = isLastHomeApp,
                onOpen = {
                    selectedBucket = null
                    onLaunchApp(menuApp)
                },
                onAddToHome = { onAddToHomeScreen(menuApp) },
                onMoveUp = { onMoveHomeAppUp(menuApp) },
                onMoveDown = { onMoveHomeAppDown(menuApp) },
                onMoveToTop = { onMoveHomeAppToTop(menuApp) },
                onMoveToEnd = { onMoveHomeAppToEnd(menuApp) },
                onRemoveFromHome = { onRemoveFromHomeScreen(menuApp) },
                onOpenIconStyle = {
                    onSelectAppForMenu(null)
                    isIconStyleDialogOpen = true
                },
                onAppInfo = { onOpenAppInfo(menuApp) },
                onUninstall = { onUninstallApp(menuApp) },
            )
        }
    }

    if (isIconStyleDialogOpen) {
        IconStylePickerDialog(
            selectedStyle = uiState.homeIconStyle,
            onSelectStyle = { style ->
                onSelectHomeIconStyle(style)
                isIconStyleDialogOpen = false
            },
            onDismiss = { isIconStyleDialogOpen = false },
        )
    }

    val cropSession = uiState.wallpaperCropSession
    if (cropSession != null) {
        WallpaperCropDialog(
            session = cropSession,
            wallpaperSettings = uiState.wallpaperSettings,
            hostScreenSizePx = hostRootSizePx,
            systemBarsPadding = capturedSystemBarsPadding,
            uiState = uiState,
            statusStreams = activeStreams,
            getCachedAppIcon = getCachedAppIcon,
            isApplying = uiState.isWallpaperLoading,
            onConfirm = onConfirmWallpaperCrop,
            onCancel = onCancelWallpaperCrop,
        )
    }

    if (isIndicatorColorsDialogOpen) {
        IndicatorColorsDialog(
            settings = uiState.indicatorColorSettings,
            onSelectPreset = onSelectIndicatorPreset,
            onUpdateCustomColors = { colors, persistNow ->
                onUpdateCustomIndicatorColorsChange?.invoke(colors, persistNow)
                    ?: onUpdateCustomIndicatorColors(colors)
            },
            onResetToClassic = onResetIndicatorColors,
            onDismiss = { isIndicatorColorsDialogOpen = false },
        )
    }

    if (isFontDialogOpen) {
        FontSettingsDialog(
            settings = uiState.fontSettings,
            onSelectFont = onSelectFont,
            onUpdateFontColor = { color, persistNow ->
                onUpdateFontColorChange?.invoke(color, persistNow)
                    ?: onUpdateFontColor(color)
            },
            onReset = onResetFontSettings,
            onDismiss = { isFontDialogOpen = false },
        )
    }

    if (uiState.cityPickerState.isOpen) {
        CityPickerDialog(
            pickerState = uiState.cityPickerState,
            weatherState = uiState.weatherState,
            onDismiss = onCloseCityPicker,
            onQueryChange = onCitySearchQueryChange,
            onSubmitSearch = onCitySearchSubmit,
            onSelectCity = onSelectCity,
            onSelectLocationMode = onSelectLocationMode,
            onLocationPermissionResult = onLocationPermissionResult,
        )
    }
}

@Composable
internal fun LauncherHomeContent(
    uiState: LauncherUiState,
    activeStreams: DeviceStatusStreams,
    listState: LazyListState,
    selectedBucket: Char?,
    textMeasurer: TextMeasurer,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap?,
    systemBarsPadding: PaddingValues,
    isTemplatePreview: Boolean,
    onAppClick: (InstalledApp) -> Unit = {},
    onAppLongClick: (InstalledApp) -> Unit = {},
    onBucketSelected: (Char) -> Unit = {},
    onDismissPopup: () -> Unit = {},
    onLongClickClock: () -> Unit = {},
    onLongClickBatteryRing: () -> Unit = {},
    onTapHomeEmptySpace: () -> Unit = {},
    onLongPressHomeEmptySpace: () -> Unit = {},
    onLongClickWeather: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onClearSearch: () -> Unit = {},
    onSearchAction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tagPrefix = if (isTemplatePreview) "crop_template_" else ""
    val interactive = !isTemplatePreview
    val isSearching = !isTemplatePreview && uiState.searchQuery.isNotBlank()
    val isLoading = !isTemplatePreview && uiState.isLoading
    val showAlphabetRail = !isLoading && !isSearching && uiState.indexData.railSymbols.isNotEmpty()
    val fontOption = uiState.fontSettings.fontOption
    val fontFamily = fontOption.fontFamily
    val fontColor = uiState.fontSettings.fontColor
    val secondaryFontColor = remember(fontColor) {
        if (fontColor == PureWhite) SoftWhite else fontColor.copy(alpha = 0.90f)
    }
    val mutedFontColor = remember(fontColor) {
        if (fontColor == PureWhite) MutedSilver else fontColor.copy(alpha = 0.72f)
    }

    var maxNameWidthDp by remember { mutableStateOf(260.dp) }
    val densityForWidth = LocalDensity.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(systemBarsPadding)
            .then(if (interactive) Modifier.imePadding() else Modifier)
            .onSizeChanged { size ->
                if (size.width > 0) {
                    val widthDp = with(densityForWidth) { size.width.toDp() }
                    maxNameWidthDp = (widthDp - 80.dp).coerceAtLeast(180.dp)
                }
            },
    ) {
        // Fixed top cluster height (12 + 134 + 8 = 154.dp below status bar) so elements never shift across fonts
        val indicatorColors = uiState.indicatorColorSettings.activeColors
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)
                .height(134.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            TopLeftStatusCluster(
                streams = activeStreams,
                paletteColors = indicatorColors,
                fontOption = fontOption,
                fontColor = fontColor,
                secondaryFontColor = secondaryFontColor,
                textMeasurer = textMeasurer,
                interactive = interactive,
                tagPrefix = tagPrefix,
                onLongClickClock = onLongClickClock,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            Spacer(modifier = Modifier.width(12.dp))
            BatteryRingSlot(
                batteryFlow = activeStreams.battery,
                screenOnFlow = activeStreams.isScreenOn,
                paletteColors = indicatorColors,
                fontFamily = fontFamily,
                isMonospace = fontOption.isMonospace,
                fontColor = fontColor,
                disableAnimations = isTemplatePreview,
                tagPrefix = tagPrefix,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .then(
                        if (interactive) {
                            Modifier.pointerInput(onLongClickBatteryRing) {
                                detectTapGestures(
                                    onLongPress = { onLongClickBatteryRing() },
                                )
                            }
                        } else {
                            Modifier
                        },
                    )
                    .testTag("${tagPrefix}battery_ring"),
            )
        }

        // Middle & Bottom-Right app zone
        val activeBucket = if (interactive) selectedBucket else null
        val isPopupVisible = activeBucket != null && !isSearching
        var retainedBucket by remember { mutableStateOf<Char?>(null) }
        if (activeBucket != null && retainedBucket != activeBucket) {
            retainedBucket = activeBucket
        }
        val popupProgressState = if (interactive && !isSearching) {
            animateFloatAsState(
                targetValue = if (isPopupVisible) 1f else 0f,
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
                label = "niagara_popup_visibility",
            )
        } else {
            rememberUpdatedState(0f)
        }
        val isPopupAnimatingOut by remember {
            derivedStateOf { popupProgressState.value > 0.001f }
        }
        val isHomeFullyHidden by remember {
            derivedStateOf { popupProgressState.value >= 0.999f }
        }
        LaunchedEffect(isPopupVisible, isPopupAnimatingOut) {
            if (!isPopupVisible && !isPopupAnimatingOut) {
                retainedBucket = null
            }
        }
        val displayBucket = activeBucket ?: retainedBucket
        val showPopupLayer = interactive && !isSearching && displayBucket != null &&
            (isPopupVisible || isPopupAnimatingOut)
        val showHomeLayer = !interactive || isSearching || !isPopupVisible || !isHomeFullyHidden

        var homeZoneWidthPx by remember { mutableIntStateOf(0) }
        val allowEmptySpaceGestures by rememberUpdatedState(!isPopupVisible && !isSearching)
        val currentTapHomeEmptySpace by rememberUpdatedState(onTapHomeEmptySpace)
        val currentLongPressHomeEmptySpace by rememberUpdatedState(onLongPressHomeEmptySpace)

        // Pre-warm popup label measurements off the critical touch frame so first alphabet press is lag-free
        val popupWarmupBaseStyle = MaterialTheme.typography.titleMedium
        val popupHorizontalPaddingPx = remember(densityForWidth) {
            with(densityForWidth) { 16.dp.roundToPx() * 2 + 46.dp.roundToPx() }
        }
        LaunchedEffect(interactive, isLoading, uiState.allApps, homeZoneWidthPx, popupWarmupBaseStyle) {
            if (!interactive || isLoading || uiState.allApps.isEmpty() || homeZoneWidthPx <= 0) {
                return@LaunchedEffect
            }
            val popupMaxTextWidthPx = ((homeZoneWidthPx * 0.75f).toInt() - popupHorizontalPaddingPx)
                .coerceAtLeast(1)
            uiState.allApps.forEachIndexed { idx, app ->
                computeAutoFitTextStyle(
                    text = app.label,
                    baseStyle = popupWarmupBaseStyle,
                    maxWidthPx = popupMaxTextWidthPx,
                    textMeasurer = textMeasurer,
                    minScale = 0.70f,
                )
                if (idx % 12 == 11) {
                    yield()
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { size ->
                    if (size.width > 0 && homeZoneWidthPx != size.width) {
                        homeZoneWidthPx = size.width
                    }
                }
                .testTag("${tagPrefix}home_empty_space")
                .then(
                    if (interactive) {
                        Modifier.pointerInput(interactive) {
                            detectTapGestures(
                                onTap = {
                                    if (allowEmptySpaceGestures) currentTapHomeEmptySpace()
                                },
                                onLongPress = {
                                    if (allowEmptySpaceGestures) currentLongPressHomeEmptySpace()
                                },
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (showHomeLayer) {
                val listEndPadding = if (showAlphabetRail) 70.dp else 24.dp

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (interactive && !isSearching) {
                                val p = popupProgressState.value
                                alpha = (1f - p * 1.25f).coerceIn(0f, 1f)
                                translationY = 10.dp.toPx() * p
                            } else {
                                alpha = 1f
                                translationY = 0f
                            }
                        },
                ) {
                    when {
                        isLoading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier
                                        .padding(end = listEndPadding)
                                        .size(26.dp),
                                )
                            }
                        }

                        isSearching -> {
                            if (uiState.filteredApps.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(end = listEndPadding),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.no_apps_found,
                                            uiState.searchQuery.trim(),
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = mutedFontColor,
                                        textAlign = TextAlign.End,
                                    )
                                }
                            } else {
                                val maxSearchTextWidthDp = (maxNameWidthDp - 38.dp).coerceAtLeast(120.dp)
                                val maxSearchTextWidthPx = with(densityForWidth) {
                                    maxSearchTextWidthDp.roundToPx().coerceAtLeast(1)
                                }
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("search_results_list"),
                                    contentPadding = PaddingValues(
                                        top = 8.dp,
                                        bottom = 8.dp,
                                        end = listEndPadding,
                                    ),
                                ) {
                                    items(
                                        items = uiState.filteredApps,
                                        key = { it.componentKey },
                                        contentType = { "app_row" },
                                    ) { app ->
                                        AppListRow(
                                            app = app,
                                            maxNameWidth = maxSearchTextWidthDp,
                                            maxTextWidthPx = maxSearchTextWidthPx,
                                            textMeasurer = textMeasurer,
                                            fontColor = fontColor,
                                            onLaunch = onAppClick,
                                            onLongClick = onAppLongClick,
                                            testTagPrefix = "search_item_",
                                        )
                                    }
                                }
                            }
                        }

                        uiState.homeApps.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 48.dp, end = listEndPadding, bottom = 16.dp),
                                contentAlignment = Alignment.BottomEnd,
                            ) {
                                Text(
                                    text = stringResource(R.string.empty_home_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = mutedFontColor,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.testTag("${tagPrefix}empty_home_hint"),
                                )
                            }
                        }

                        else -> {
                            // 20dp right margin + 38dp alphabet scroller touch zone + 8dp clearance = 66dp
                            val freeAreaEndPadding = if (showAlphabetRail) 66.dp else 20.dp
                            val rowChromePx = remember(densityForWidth) {
                                with(densityForWidth) { 42.dp.roundToPx() }
                            }
                            val maxRowTextHeightPx = remember(densityForWidth) {
                                with(densityForWidth) { 40.dp.roundToPx() }.coerceAtLeast(1)
                            }

                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 20.dp, end = freeAreaEndPadding),
                                contentAlignment = Alignment.BottomStart,
                            ) {
                                val maxTextWidthPx = (constraints.maxWidth - rowChromePx).coerceAtLeast(1)
                                val maxTextWidthDp = with(densityForWidth) { maxTextWidthPx.toDp() }

                                LazyColumn(
                                    state = listState,
                                    userScrollEnabled = interactive,
                                    verticalArrangement = Arrangement.Bottom,
                                    horizontalAlignment = Alignment.Start,
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .wrapContentWidth()
                                        .testTag("${tagPrefix}home_app_list"),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                ) {
                                    items(
                                        items = uiState.homeApps,
                                        key = { it.componentKey },
                                        contentType = { "home_app_row" },
                                    ) { app ->
                                        HomeAppRow(
                                            app = app,
                                            homeIconStyle = uiState.homeIconStyle,
                                            iconsReadyRevision = uiState.iconsReadyRevision,
                                            fontColor = fontColor,
                                            getCachedAppIcon = getCachedAppIcon,
                                            maxTextWidthPx = maxTextWidthPx,
                                            maxTextHeightPx = maxRowTextHeightPx,
                                            maxTextWidthDp = maxTextWidthDp,
                                            textMeasurer = textMeasurer,
                                            interactive = interactive,
                                            tagPrefix = tagPrefix,
                                            onLaunch = onAppClick,
                                            onLongClick = onAppLongClick,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (displayBucket != null && showPopupLayer) {
                val dismissInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            enabled = isPopupVisible,
                            interactionSource = dismissInteraction,
                            indication = null,
                            onClick = onDismissPopup,
                        )
                        .testTag("popup_dismiss_scrim"),
                )

                val bucketApps = remember(displayBucket, uiState.indexData) {
                    uiState.indexData.buckets[displayBucket] ?: StableList.empty()
                }
                NiagaraBucketPopupList(
                    heading = displayBucket,
                    apps = bucketApps,
                    iconsReadyRevision = uiState.iconsReadyRevision,
                    fontFamily = fontFamily,
                    fontColor = fontColor,
                    textMeasurer = textMeasurer,
                    getCachedAppIcon = getCachedAppIcon,
                    onLaunchApp = onAppClick,
                    onLongClickApp = onAppLongClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(0.75f)
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                        .graphicsLayer {
                            val p = popupProgressState.value
                            alpha = p.coerceIn(0f, 1f)
                            translationY = 12.dp.toPx() * (1f - p)
                        }
                        .testTag("niagara_bucket_popup"),
                )
            }

            if (showAlphabetRail) {
                NiagaraAlphabetScroller(
                    symbols = uiState.indexData.railSymbols,
                    fontFamily = fontFamily,
                    fontColor = fontColor,
                    secondaryFontColor = secondaryFontColor,
                    interactive = interactive,
                    onSymbolSelected = onBucketSelected,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(end = 20.dp)
                        .testTag("${tagPrefix}alphabet_rail"),
                )
            }
        }

        // Fixed bottom bar height (6 + 48 + 12 = 66.dp above nav bar) invariant across fonts
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
        ) {
            val minSearchWidth = 132.dp.coerceAtMost(maxWidth * 0.44f)
            val maxWeatherWidth = (maxWidth - 12.dp - minSearchWidth).coerceAtLeast(96.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                BottomLeftDateAndWeather(
                    dateTextFlow = activeStreams.dateText,
                    weatherState = uiState.weatherState,
                    textColor = secondaryFontColor,
                    textMeasurer = textMeasurer,
                    interactive = interactive,
                    tagPrefix = tagPrefix,
                    onLongClickWeather = onLongClickWeather,
                    modifier = Modifier
                        .widthIn(max = maxWeatherWidth)
                        .padding(end = 12.dp),
                )

                MinimalSearchBar(
                    query = if (interactive) uiState.searchQuery else "",
                    fontColor = fontColor,
                    textMeasurer = textMeasurer,
                    interactive = interactive,
                    tagPrefix = tagPrefix,
                    onQueryChange = onSearchQueryChange,
                    onClear = onClearSearch,
                    onSearchAction = onSearchAction,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                )
            }
        }
    }
}

private class RailLayoutMetrics {
    var maxHeightPx: Float = 1f
    var railHeightPx: Float = 1f
    var railTopOffsetPx: Float = 0f
    var slotHeightPx: Float = 1f
}

@Composable
private fun NiagaraAlphabetScroller(
    symbols: StableList<Char>,
    fontFamily: FontFamily,
    fontColor: Color,
    secondaryFontColor: Color,
    onSymbolSelected: (Char) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val description = stringResource(R.string.alphabet_index_description)

    val currentSymbols by rememberUpdatedState(symbols)
    val currentOnSymbolSelected by rememberUpdatedState(onSymbolSelected)
    val isTouchingState = remember { mutableStateOf(false) }
    val fingerYState = remember { mutableFloatStateOf(0f) }
    val activeIndexState = remember { mutableIntStateOf(-1) }
    var railHeightDp by remember { mutableStateOf(0.dp) }
    var slotHeightDp by remember { mutableStateOf(21.dp) }
    val metrics = remember { RailLayoutMetrics() }

    val bendProgressState: State<Float> = animateFloatAsState(
        targetValue = if (isTouchingState.value) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "niagara_arc_bend",
    )

    val arcRadiusPx = remember(density) { with(density) { 128.dp.toPx() } }
    val maxLeftShiftPx = remember(density) { with(density) { 78.dp.toPx() } }
    val badgeLeftShiftPx = remember(density) { with(density) { 118.dp.toPx() } }
    val touchColumnWidthPx = remember(density) { with(density) { 38.dp.toPx() } }
    val dotRadiusPx = remember(density) { with(density) { 6.5.dp.toPx() } }
    val dotHaloRadiusPx = remember(density) { with(density) { 12.dp.toPx() } }
    val badgeSizePx = remember(density) { with(density) { 42.dp.toPx() } }
    val maxSlotPx = remember(density) { with(density) { 24.dp.toPx() } }
    val dotHaloColor = remember { PureWhite.copy(alpha = 0.24f) }
    val inactiveSymbolColor = remember(secondaryFontColor) { secondaryFontColor.copy(alpha = 0.85f) }

    val syncRailMetrics = remember(density, maxSlotPx) {
        { maxH: Float, count: Int ->
            val safeH = maxH.coerceAtLeast(1f)
            val safeCount = count.coerceAtLeast(1)
            val computedSlotPx = (safeH / safeCount).coerceAtMost(maxSlotPx)
            val computedRailPx = computedSlotPx * safeCount
            metrics.maxHeightPx = safeH
            metrics.slotHeightPx = computedSlotPx
            metrics.railHeightPx = computedRailPx.coerceAtLeast(1f)
            metrics.railTopOffsetPx = ((safeH - computedRailPx) / 2f).coerceAtLeast(0f)
            with(density) {
                slotHeightDp = computedSlotPx.toDp()
                railHeightDp = computedRailPx.toDp()
            }
        }
    }

    Box(
        modifier = modifier
            .width(38.dp)
            .semantics { contentDescription = description }
            .onSizeChanged { size ->
                if (size.height > 0) {
                    syncRailMetrics(size.height.toFloat(), currentSymbols.size)
                }
            }
            .then(
                if (interactive) {
                    Modifier.pointerInput(interactive) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val syms = currentSymbols
                            if (syms.isEmpty()) return@awaitEachGesture
                            if (metrics.maxHeightPx <= 1f && size.height > 0) {
                                syncRailMetrics(size.height.toFloat(), syms.size)
                            }
                            down.consume()

                            fun applyPointerY(rawY: Float) {
                                val symsNow = currentSymbols
                                if (symsNow.isEmpty()) return
                                val maxH = maxOf(metrics.maxHeightPx, size.height.toFloat(), 1f)
                                val y = rawY.coerceIn(0f, maxH)
                                if (fingerYState.floatValue != y) {
                                    fingerYState.floatValue = y
                                }
                                if (!isTouchingState.value) {
                                    isTouchingState.value = true
                                }
                                val relY = (y - metrics.railTopOffsetPx)
                                    .coerceIn(0f, (metrics.railHeightPx - 0.01f).coerceAtLeast(0f))
                                val newIndex = ((relY / metrics.railHeightPx.coerceAtLeast(1f)) * symsNow.size)
                                    .toInt()
                                    .coerceIn(0, symsNow.lastIndex)
                                if (newIndex != activeIndexState.intValue) {
                                    activeIndexState.intValue = newIndex
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    currentOnSymbolSelected(symsNow[newIndex])
                                }
                            }

                            try {
                                applyPointerY(down.position.y)
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                    applyPointerY(change.position.y)
                                }
                            } finally {
                                isTouchingState.value = false
                                activeIndexState.intValue = -1
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (isTouchingState.value) {
                val dotCenter = Offset(
                    x = touchColumnWidthPx * 0.55f,
                    y = fingerYState.floatValue,
                )
                drawCircle(
                    color = dotHaloColor,
                    radius = dotHaloRadiusPx,
                    center = dotCenter,
                )
                drawCircle(
                    color = PureWhite,
                    radius = dotRadiusPx,
                    center = dotCenter,
                )
            }
        }

        if (interactive && symbols.isNotEmpty()) {
            ScrubberActiveBadge(
                symbols = symbols,
                isTouchingState = isTouchingState,
                activeIndexState = activeIndexState,
                fingerYState = fingerYState,
                metrics = metrics,
                badgeLeftShiftPx = badgeLeftShiftPx,
                badgeSizePx = badgeSizePx,
                fontFamily = fontFamily,
                fontColor = fontColor,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }

        if (railHeightDp > 0.dp) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(26.dp)
                    .height(railHeightDp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                symbols.forEachIndexed { index, symbol ->
                    val isActive by remember(index) {
                        derivedStateOf { isTouchingState.value && activeIndexState.intValue == index }
                    }
                    RailSymbolSlot(
                        symbol = symbol,
                        index = index,
                        slotHeightDp = slotHeightDp,
                        isActive = isActive,
                        fontFamily = fontFamily,
                        activeColor = fontColor,
                        inactiveColor = inactiveSymbolColor,
                        fingerYState = fingerYState,
                        bendProgressState = bendProgressState,
                        metrics = metrics,
                        arcRadiusPx = arcRadiusPx,
                        maxLeftShiftPx = maxLeftShiftPx,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScrubberActiveBadge(
    symbols: StableList<Char>,
    isTouchingState: State<Boolean>,
    activeIndexState: State<Int>,
    fingerYState: State<Float>,
    metrics: RailLayoutMetrics,
    badgeLeftShiftPx: Float,
    badgeSizePx: Float,
    fontFamily: FontFamily,
    fontColor: Color,
    modifier: Modifier = Modifier,
) {
    val activeIdx = activeIndexState.value
    val activeCharText = if (isTouchingState.value && activeIdx in symbols.indices) {
        symbols[activeIdx].toString()
    } else {
        ""
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                val visible = isTouchingState.value && activeIndexState.value in symbols.indices
                alpha = if (visible) 1f else 0f
                translationX = -badgeLeftShiftPx
                translationY = (fingerYState.value - badgeSizePx / 2f)
                    .coerceIn(0f, (metrics.maxHeightPx - badgeSizePx).coerceAtLeast(0f))
            }
            .size(42.dp)
            .clip(CircleShape)
            .background(ObsidianSurfaceVariant)
            .border(1.dp, HairlineBorder, CircleShape)
            .testTag("niagara_active_badge"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = activeCharText,
            fontFamily = fontFamily,
            fontSize = 19.sp,
            fontWeight = FontWeight.Normal,
            color = fontColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun RailSymbolSlot(
    symbol: Char,
    index: Int,
    slotHeightDp: Dp,
    isActive: Boolean,
    fontFamily: FontFamily,
    activeColor: Color,
    inactiveColor: Color,
    fingerYState: State<Float>,
    bendProgressState: State<Float>,
    metrics: RailLayoutMetrics,
    arcRadiusPx: Float,
    maxLeftShiftPx: Float,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(slotHeightDp)
            .graphicsLayer {
                val bend = bendProgressState.value
                if (bend <= 0.001f) {
                    translationX = 0f
                    scaleX = 1f
                    scaleY = 1f
                } else {
                    val itemCenterY = metrics.railTopOffsetPx + (index + 0.5f) * metrics.slotHeightPx
                    val dy = abs(itemCenterY - fingerYState.value)
                    val t = (dy / arcRadiusPx).coerceIn(0f, 1f)
                    val curve = 0.5f * (1f + cos(PI.toFloat() * t)) * bend
                    translationX = -maxLeftShiftPx * curve
                    val scale = 1f + 0.5f * curve
                    scaleX = scale
                    scaleY = scale
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol.toString(),
            fontFamily = fontFamily,
            fontSize = 13.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
            color = if (isActive) activeColor else inactiveColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun NiagaraBucketPopupList(
    heading: Char,
    apps: StableList<InstalledApp>,
    iconsReadyRevision: Int,
    fontFamily: FontFamily,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap?,
    onLaunchApp: (InstalledApp) -> Unit,
    onLongClickApp: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val rowChromePx = remember(density) { with(density) { 46.dp.roundToPx() } }

    BoxWithConstraints(modifier = modifier) {
        val maxTextWidthPx = (constraints.maxWidth - rowChromePx).coerceAtLeast(1)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = heading.toString(),
                fontFamily = fontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Normal,
                color = fontColor,
                modifier = Modifier
                    .padding(bottom = 10.dp)
                    .testTag("niagara_popup_heading"),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(
                    items = apps,
                    key = { it.componentKey },
                    contentType = { "popup_app_row" },
                ) { app ->
                    NiagaraPopupAppRow(
                        app = app,
                        iconsReadyRevision = iconsReadyRevision,
                        fontColor = fontColor,
                        maxTextWidthPx = maxTextWidthPx,
                        textMeasurer = textMeasurer,
                        getCachedAppIcon = getCachedAppIcon,
                        onLaunch = onLaunchApp,
                        onLongClick = onLongClickApp,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NiagaraPopupAppRow(
    app: InstalledApp,
    iconsReadyRevision: Int,
    fontColor: Color,
    maxTextWidthPx: Int,
    textMeasurer: TextMeasurer,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap?,
    onLaunch: (InstalledApp) -> Unit,
    onLongClick: (InstalledApp) -> Unit,
) {
    val cachedIcon = remember(app.packageName, iconsReadyRevision) {
        getCachedAppIcon(app)
    }
    val clickHandler = remember(app, onLaunch) { { onLaunch(app) } }
    val longClickHandler = remember(app, onLongClick) { { onLongClick(app) } }
    val baseStyle = MaterialTheme.typography.titleMedium
    val fittedStyle = remember(app.label, maxTextWidthPx, baseStyle, textMeasurer) {
        computeAutoFitTextStyle(
            text = app.label,
            baseStyle = baseStyle,
            maxWidthPx = maxTextWidthPx,
            textMeasurer = textMeasurer,
            minScale = 0.70f,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = clickHandler,
                onLongClick = longClickHandler,
            )
            .padding(vertical = 6.dp)
            .testTag("popup_app_${app.packageName}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cachedIcon != null) {
            Image(
                bitmap = cachedIcon,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
            )
        } else {
            val fallbackIcon = remember(app.seedKey) { AppIconMapper.iconFor(app) }
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = app.label,
            style = fittedStyle,
            color = fontColor,
            textAlign = TextAlign.Start,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TopLeftStatusCluster(
    streams: DeviceStatusStreams,
    paletteColors: IndicatorPaletteColors,
    fontOption: LauncherFontOption,
    fontColor: Color,
    secondaryFontColor: Color,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    tagPrefix: String,
    onLongClickClock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
    ) {
        ClockTextSlot(
            clockFlow = streams.clockText,
            fontColor = fontColor,
            textMeasurer = textMeasurer,
            interactive = interactive,
            tagPrefix = tagPrefix,
            onLongClickClock = onLongClickClock,
        )
        Spacer(modifier = Modifier.height(2.dp))
        OperatorTextSlot(
            operatorFlow = streams.operatorName,
            secondaryFontColor = secondaryFontColor,
            textMeasurer = textMeasurer,
            tagPrefix = tagPrefix,
        )
        Spacer(modifier = Modifier.height(6.dp))
        CellularAndTrafficRow(
            cellularFlow = streams.cellular,
            isMobileDataActiveFlow = streams.isMobileDataActive,
            screenOnFlow = streams.isScreenOn,
            paletteColors = paletteColors,
            fontOption = fontOption,
            fontColor = fontColor,
            textMeasurer = textMeasurer,
            disableAnimations = !interactive,
            tagPrefix = tagPrefix,
        )
        Spacer(modifier = Modifier.height(6.dp))
        WifiStatusRow(
            wifiFlow = streams.wifi,
            paletteColors = paletteColors,
            fontColor = fontColor,
            textMeasurer = textMeasurer,
            disableAnimations = !interactive,
            tagPrefix = tagPrefix,
        )
    }
}

@Composable
private fun ClockTextSlot(
    clockFlow: StateFlow<String>,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    tagPrefix: String,
    onLongClickClock: () -> Unit,
) {
    val timeText by clockFlow.collectAsStateWithLifecycle()
    AutoFitEndEllipsisText(
        text = timeText,
        baseStyle = MaterialTheme.typography.displayLarge,
        color = fontColor,
        minScale = 0.65f,
        contentAlignment = Alignment.CenterStart,
        textMeasurer = textMeasurer,
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp),
        textModifier = Modifier
            .then(
                if (interactive) {
                    Modifier.pointerInput(onLongClickClock) {
                        detectTapGestures(
                            onLongPress = { onLongClickClock() },
                        )
                    }
                } else {
                    Modifier
                },
            )
            .testTag("${tagPrefix}clock_text"),
    )
}

@Composable
private fun OperatorTextSlot(
    operatorFlow: StateFlow<String>,
    secondaryFontColor: Color,
    textMeasurer: TextMeasurer,
    tagPrefix: String,
) {
    val operatorName by operatorFlow.collectAsStateWithLifecycle()
    val operatorDisplay = operatorName.ifEmpty { stringResource(R.string.no_operator) }
    AutoFitEndEllipsisText(
        text = operatorDisplay,
        baseStyle = MaterialTheme.typography.bodyMedium,
        color = secondaryFontColor,
        minScale = 0.70f,
        contentAlignment = Alignment.CenterStart,
        textMeasurer = textMeasurer,
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp),
        textModifier = Modifier.testTag("${tagPrefix}operator_text"),
    )
}

@Composable
private fun CellularAndTrafficRow(
    cellularFlow: StateFlow<CellularIndicatorStatus>,
    isMobileDataActiveFlow: StateFlow<Boolean>,
    screenOnFlow: StateFlow<Boolean>,
    paletteColors: IndicatorPaletteColors,
    fontOption: LauncherFontOption,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    disableAnimations: Boolean,
    tagPrefix: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CellularStatusPart(
            cellularFlow = cellularFlow,
            paletteColors = paletteColors,
            fontOption = fontOption,
            fontColor = fontColor,
            textMeasurer = textMeasurer,
            disableAnimations = disableAnimations,
            tagPrefix = tagPrefix,
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxHeight(),
        )
        Spacer(modifier = Modifier.width(8.dp))
        MobileDataTrafficSlot(
            isActiveFlow = isMobileDataActiveFlow,
            screenOnFlow = screenOnFlow,
            activeColor = paletteColors.high,
            disableAnimations = disableAnimations,
            tagPrefix = tagPrefix,
        )
    }
}

@Composable
private fun CellularStatusPart(
    cellularFlow: StateFlow<CellularIndicatorStatus>,
    paletteColors: IndicatorPaletteColors,
    fontOption: LauncherFontOption,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    disableAnimations: Boolean,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    val cellular by cellularFlow.collectAsStateWithLifecycle()
    val targetPercent = (cellular.bars.coerceIn(0, 4) * 25f)
    val signalPercentState = if (disableAnimations) {
        rememberUpdatedState(targetPercent)
    } else {
        animateFloatAsState(
            targetValue = targetPercent,
            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
            label = "cellular_signal_percent",
        )
    }
    val networkDisplay = cellular.networkType.ifEmpty { "—" }
    val baseTitle = MaterialTheme.typography.titleMedium
    val networkStyle = remember(baseTitle, fontOption) {
        baseTitle.copy(
            fontFamily = fontOption.fontFamily,
            fontSize = if (fontOption.isMonospace) 16.sp else 18.sp,
            lineHeight = if (fontOption.isMonospace) 22.sp else 24.sp,
            fontWeight = if (fontOption == LauncherFontOption.DEFAULT) FontWeight.SemiBold else FontWeight.Bold,
        )
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CellularSignalBars(
            signalPercentState = signalPercentState,
            paletteColors = paletteColors,
        )
        Spacer(modifier = Modifier.width(8.dp))
        AutoFitEndEllipsisText(
            text = networkDisplay,
            baseStyle = networkStyle,
            color = fontColor,
            minScale = 0.70f,
            contentAlignment = Alignment.CenterStart,
            textMeasurer = textMeasurer,
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxHeight(),
            textModifier = Modifier.testTag("${tagPrefix}network_type_text"),
        )
    }
}

@Composable
private fun MobileDataTrafficSlot(
    isActiveFlow: StateFlow<Boolean>,
    screenOnFlow: StateFlow<Boolean>,
    activeColor: Color,
    disableAnimations: Boolean,
    tagPrefix: String,
) {
    val isActive by isActiveFlow.collectAsStateWithLifecycle()
    MobileDataTrafficIndicator(
        isActive = isActive,
        activeColor = activeColor,
        screenOnFlow = screenOnFlow,
        disableAnimations = disableAnimations,
        testTagName = "${tagPrefix}mobile_data_indicator",
    )
}

@Composable
private fun WifiStatusRow(
    wifiFlow: StateFlow<WifiIndicatorStatus>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    disableAnimations: Boolean,
    tagPrefix: String,
) {
    val wifi by wifiFlow.collectAsStateWithLifecycle()
    val displayedWifiPercent = wifi.percent.coerceIn(0, 100)
    val wifiPercentState = if (disableAnimations) {
        rememberUpdatedState(displayedWifiPercent.toFloat())
    } else {
        animateFloatAsState(
            targetValue = displayedWifiPercent.toFloat(),
            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
            label = "wifi_strength_percent",
        )
    }
    val wifiDescription = stringResource(R.string.wifi_strength_description, displayedWifiPercent)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
            .semantics { contentDescription = wifiDescription },
    ) {
        Icon(
            imageVector = Icons.Outlined.Wifi,
            contentDescription = null,
            tint = if (wifi.isConnected) PureWhite else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        WifiStrengthBar(
            percentState = wifiPercentState,
            paletteColors = paletteColors,
            modifier = Modifier
                .weight(1f, fill = false)
                .widthIn(max = 96.dp)
                .fillMaxWidth()
                .height(5.dp)
                .testTag("${tagPrefix}wifi_strength_bar"),
        )
        Spacer(modifier = Modifier.width(8.dp))
        AutoFitEndEllipsisText(
            text = "${displayedWifiPercent}%",
            baseStyle = MaterialTheme.typography.labelMedium,
            color = fontColor,
            minScale = 0.70f,
            contentAlignment = Alignment.CenterStart,
            textMeasurer = textMeasurer,
            modifier = Modifier.fillMaxHeight(),
            textModifier = Modifier.testTag("${tagPrefix}wifi_percent_text"),
        )
    }
}

@Composable
internal fun CellularSignalBars(
    signalPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
) {
    Spacer(
        modifier = Modifier
            .width(20.dp)
            .height(16.dp)
            .drawWithCache {
                val barCount = 4
                val gap = 2.dp.toPx()
                val barWidth = (size.width - gap * (barCount - 1)) / barCount
                val cornerPx = 1.5.dp.toPx()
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
                    val currentPercent = signalPercentState.value.coerceIn(0f, 100f)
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
                            val fillCornerPx = minOf(cornerPx, filledHeight / 2f)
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
internal fun MobileDataTrafficIndicator(
    isActive: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    screenOnFlow: StateFlow<Boolean>? = null,
    disableAnimations: Boolean = false,
    testTagName: String = "mobile_data_indicator",
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val isScreenOn by if (screenOnFlow != null) {
        screenOnFlow.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(true) }
    }
    val shouldPulse = !disableAnimations &&
        isActive &&
        isScreenOn &&
        lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val pulseAlpha = remember { Animatable(1f) }

    LaunchedEffect(shouldPulse) {
        if (shouldPulse) {
            pulseAlpha.snapTo(1f)
            pulseAlpha.animateTo(
                targetValue = 0.38f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 450, easing = EaseInOutSine),
                    repeatMode = RepeatMode.Reverse,
                ),
            )
        } else {
            pulseAlpha.snapTo(1f)
        }
    }

    val description = stringResource(
        if (isActive) R.string.mobile_data_active_description else R.string.mobile_data_idle_description,
    )

    Spacer(
        modifier = modifier
            .size(18.dp)
            .semantics { contentDescription = description }
            .testTag(testTagName)
            .graphicsLayer {
                alpha = if (!disableAnimations && isActive) pulseAlpha.value else 1f
            }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val strokePx = 1.8.dp.toPx()
                val strokeStyle = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val iconColor = if (isActive) activeColor else MutedSilver

                val upStemX = w * 0.30f
                val upStart = Offset(upStemX, h * 0.84f)
                val upEnd = Offset(upStemX, h * 0.16f)
                val upHead = Path().apply {
                    moveTo(w * 0.12f, h * 0.36f)
                    lineTo(upStemX, h * 0.16f)
                    lineTo(w * 0.48f, h * 0.36f)
                }

                val downStemX = w * 0.70f
                val downStart = Offset(downStemX, h * 0.16f)
                val downEnd = Offset(downStemX, h * 0.84f)
                val downHead = Path().apply {
                    moveTo(w * 0.52f, h * 0.64f)
                    lineTo(downStemX, h * 0.84f)
                    lineTo(w * 0.88f, h * 0.64f)
                }

                val slashStart = Offset(w * 0.12f, h * 0.88f)
                val slashEnd = Offset(w * 0.88f, h * 0.12f)
                val slashMaskWidth = strokePx * 1.8f

                onDrawBehind {
                    drawLine(
                        color = iconColor,
                        start = upStart,
                        end = upEnd,
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                    )
                    drawPath(path = upHead, color = iconColor, style = strokeStyle)

                    drawLine(
                        color = iconColor,
                        start = downStart,
                        end = downEnd,
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                    )
                    drawPath(path = downHead, color = iconColor, style = strokeStyle)

                    if (!isActive) {
                        drawLine(
                            color = VoidBlack,
                            start = slashStart,
                            end = slashEnd,
                            strokeWidth = slashMaskWidth,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = MutedSilver,
                            start = slashStart,
                            end = slashEnd,
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            },
    )
}

@Composable
internal fun WifiStrengthBar(
    percentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.drawWithCache {
            val radiusPx = size.height / 2f
            val trackRadius = CornerRadius(radiusPx, radiusPx)
            onDrawBehind {
                drawRoundRect(
                    color = DimTrack,
                    size = size,
                    cornerRadius = trackRadius,
                )
                val currentPercent = percentState.value.coerceIn(0f, 100f)
                val fraction = currentPercent / 100f
                if (fraction > 0f) {
                    val fillWidth = size.width * fraction
                    val fillRadiusPx = minOf(radiusPx, fillWidth / 2f)
                    drawRoundRect(
                        color = indicatorColorForPercent(currentPercent, paletteColors),
                        size = Size(width = fillWidth, height = size.height),
                        cornerRadius = CornerRadius(fillRadiusPx, fillRadiusPx),
                    )
                }
            }
        },
    )
}

@Composable
private fun BatteryRingSlot(
    batteryFlow: StateFlow<BatteryIndicatorStatus>,
    screenOnFlow: StateFlow<Boolean>,
    paletteColors: IndicatorPaletteColors,
    fontFamily: FontFamily,
    isMonospace: Boolean,
    fontColor: Color,
    disableAnimations: Boolean = false,
    tagPrefix: String = "",
    modifier: Modifier = Modifier,
) {
    val battery by batteryFlow.collectAsStateWithLifecycle()
    BatteryRingIndicator(
        percent = battery.percent,
        isCharging = battery.isCharging,
        paletteColors = paletteColors,
        fontFamily = fontFamily,
        isMonospace = isMonospace,
        fontColor = fontColor,
        screenOnFlow = screenOnFlow,
        disableAnimations = disableAnimations,
        tagPrefix = tagPrefix,
        modifier = modifier,
    )
}

@Composable
internal fun BatteryRingIndicator(
    percent: Int,
    isCharging: Boolean,
    paletteColors: IndicatorPaletteColors,
    fontFamily: FontFamily,
    isMonospace: Boolean,
    fontColor: Color,
    modifier: Modifier = Modifier,
    screenOnFlow: StateFlow<Boolean>? = null,
    disableAnimations: Boolean = false,
    tagPrefix: String = "",
) {
    val displayedPercent = percent.coerceIn(0, 100)
    val description = stringResource(R.string.battery_ring_description, displayedPercent)

    val animatedPercentState = if (disableAnimations) {
        rememberUpdatedState(displayedPercent.toFloat())
    } else {
        animateFloatAsState(
            targetValue = displayedPercent.toFloat(),
            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
            label = "battery_arc_sweep",
        )
    }

    // Independent sine-eased alpha pulses while charging and screen is on; stop completely otherwise
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val isScreenOn by if (screenOnFlow != null) {
        screenOnFlow.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(true) }
    }
    val shouldPulse = !disableAnimations &&
        isCharging &&
        isScreenOn &&
        lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val arcAlpha = remember { Animatable(1f) }
    val boltAlpha = remember { Animatable(1f) }
    val percentAlpha = remember { Animatable(1f) }

    LaunchedEffect(shouldPulse) {
        if (shouldPulse) {
            arcAlpha.snapTo(1f)
            boltAlpha.snapTo(1f)
            percentAlpha.snapTo(1f)
            launch {
                arcAlpha.animateTo(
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
            arcAlpha.snapTo(1f)
            boltAlpha.snapTo(1f)
            percentAlpha.snapTo(1f)
        }
    }

    val baseTitleLarge = MaterialTheme.typography.titleLarge
    val percentTextStyle = remember(baseTitleLarge, fontFamily, isMonospace) {
        baseTitleLarge.copy(
            fontFamily = fontFamily,
            fontSize = if (isMonospace) 18.sp else 21.sp,
            lineHeight = if (isMonospace) 22.sp else 26.sp,
            fontWeight = FontWeight.Normal,
        )
    }

    Box(
        modifier = modifier
            .size(96.dp)
            .semantics { contentDescription = description }
            .drawWithCache {
                val strokePx = 6.dp.toPx()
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
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (disableAnimations) 1f else arcAlpha.value }
                .drawWithCache {
                    val strokePx = 6.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    val topLeft = Offset(inset, inset)
                    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    onDrawBehind {
                        val currentPercent = animatedPercentState.value.coerceIn(0f, 100f)
                        val sweep = 360f * (currentPercent / 100f)
                        if (sweep > 0f) {
                            val activeColor = indicatorColorForPercent(currentPercent, paletteColors)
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

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AutoFitEndEllipsisText(
                text = "$displayedPercent%",
                baseStyle = percentTextStyle,
                color = fontColor,
                textAlign = TextAlign.Center,
                minScale = 0.70f,
                modifier = Modifier.widthIn(max = 64.dp),
                textModifier = Modifier
                    .graphicsLayer { alpha = if (disableAnimations) 1f else percentAlpha.value }
                    .testTag("${tagPrefix}battery_percent_text"),
            )
            if (isCharging) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { alpha = if (disableAnimations) 1f else boltAlpha.value }
                        .testTag("${tagPrefix}battery_charging_bolt"),
                )
            }
        }
    }
}

fun batteryColorForPercent(percent: Int): Color =
    indicatorColorForPercent(percent, IndicatorPalettePreset.CLASSIC.colors)

fun batteryColorForPercent(percent: Float): Color =
    indicatorColorForPercent(percent, IndicatorPalettePreset.CLASSIC.colors)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppListRow(
    app: InstalledApp,
    maxNameWidth: Dp,
    maxTextWidthPx: Int,
    textMeasurer: TextMeasurer,
    fontColor: Color,
    onLaunch: (InstalledApp) -> Unit,
    onLongClick: (InstalledApp) -> Unit,
    testTagPrefix: String = "home_item_",
) {
    val clickHandler = remember(app, onLaunch) { { onLaunch(app) } }
    val longClickHandler = remember(app, onLongClick) { { onLongClick(app) } }
    val icon = remember(app.seedKey) { AppIconMapper.iconFor(app) }
    val baseStyle = MaterialTheme.typography.headlineLarge
    val fittedStyle = remember(app.label, maxTextWidthPx, baseStyle, textMeasurer) {
        computeAutoFitTextStyle(
            text = app.label,
            baseStyle = baseStyle,
            maxWidthPx = maxTextWidthPx,
            textMeasurer = textMeasurer,
            minScale = 0.70f,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = clickHandler,
                onLongClick = longClickHandler,
            )
            .padding(top = 6.dp, bottom = 6.dp, start = 4.dp)
            .testTag("$testTagPrefix${app.packageName}"),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = app.label,
            style = fittedStyle,
            color = fontColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = maxNameWidth),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PureWhite,
            modifier = Modifier.size(22.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeAppRow(
    app: InstalledApp,
    homeIconStyle: HomeIconStyle,
    iconsReadyRevision: Int,
    fontColor: Color,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap?,
    maxTextWidthPx: Int,
    maxTextHeightPx: Int,
    maxTextWidthDp: Dp,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    tagPrefix: String,
    onLaunch: (InstalledApp) -> Unit,
    onLongClick: (InstalledApp) -> Unit,
) {
    val clickHandler = remember(app, onLaunch) { { onLaunch(app) } }
    val longClickHandler = remember(app, onLongClick) { { onLongClick(app) } }
    val cachedSystemIcon = remember(app.packageName, iconsReadyRevision, homeIconStyle) {
        if (homeIconStyle == HomeIconStyle.SYSTEM) getCachedAppIcon(app) else null
    }
    val labelStyle = MaterialTheme.typography.headlineLarge
    val fittedStyle = remember(app.label, maxTextWidthPx, maxTextHeightPx, labelStyle, textMeasurer) {
        computeAutoFitTextStyle(
            text = app.label,
            baseStyle = labelStyle,
            maxWidthPx = maxTextWidthPx,
            maxHeightPx = maxTextHeightPx,
            textMeasurer = textMeasurer,
            minScale = 0.70f,
        )
    }

    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (interactive) {
                    Modifier.combinedClickable(
                        onClick = clickHandler,
                        onLongClick = longClickHandler,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("${tagPrefix}home_item_${app.packageName}"),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeAppIcon(
            app = app,
            style = homeIconStyle,
            cachedSystemIcon = cachedSystemIcon,
            modifier = Modifier
                .size(22.dp)
                .testTag("${tagPrefix}home_icon_${app.packageName}"),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = app.label,
            style = fittedStyle,
            color = fontColor,
            textAlign = TextAlign.Start,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = maxTextWidthDp)
                .testTag("${tagPrefix}home_label_${app.packageName}"),
        )
    }
}

private data class AutoFitStyleCacheKey(
    val text: String,
    val maxWidthPx: Int,
    val maxHeightPx: Int,
    val fontFamily: FontFamily?,
    val fontSizeValue: Float,
    val fontWeight: FontWeight?,
    val letterSpacingValue: Float,
    val minScale: Float,
)

private val autoFitStyleCache = LruCache<AutoFitStyleCacheKey, TextStyle>(512)

@Composable
internal fun AutoFitEndEllipsisText(
    text: String,
    baseStyle: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textModifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    contentAlignment: Alignment = Alignment.TopStart,
    minScale: Float = 0.70f,
    textMeasurer: TextMeasurer = rememberTextMeasurer(cacheSize = 32),
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = contentAlignment,
    ) {
        val maxWidthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
        val maxHeightPx = if (constraints.hasBoundedHeight) constraints.maxHeight else 0
        val fittedStyle = remember(text, maxWidthPx, maxHeightPx, baseStyle, minScale, textMeasurer) {
            computeAutoFitTextStyle(
                text = text,
                baseStyle = baseStyle,
                maxWidthPx = maxWidthPx,
                maxHeightPx = maxHeightPx,
                textMeasurer = textMeasurer,
                minScale = minScale,
            )
        }
        Text(
            text = text,
            style = fittedStyle,
            color = color,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = textModifier,
        )
    }
}

internal fun computeAutoFitTextStyle(
    text: String,
    baseStyle: TextStyle,
    maxWidthPx: Int,
    textMeasurer: TextMeasurer,
    minScale: Float = 0.70f,
    maxHeightPx: Int = 0,
): TextStyle {
    if (text.isEmpty() || (maxWidthPx <= 0 && maxHeightPx <= 0) || baseStyle.fontSize == TextUnit.Unspecified) {
        return baseStyle
    }
    val cacheKey = AutoFitStyleCacheKey(
        text = text,
        maxWidthPx = maxWidthPx,
        maxHeightPx = maxHeightPx,
        fontFamily = baseStyle.fontFamily,
        fontSizeValue = baseStyle.fontSize.value,
        fontWeight = baseStyle.fontWeight,
        letterSpacingValue = baseStyle.letterSpacing.value,
        minScale = minScale,
    )
    autoFitStyleCache.get(cacheKey)?.let { return it }

    fun fitsBounds(style: TextStyle): Boolean {
        val measured = textMeasurer.measure(
            text = text,
            style = style,
            maxLines = 1,
            softWrap = false,
        )
        if (measured.hasVisualOverflow) return false
        if (maxWidthPx > 0 && measured.size.width > maxWidthPx) return false
        if (maxHeightPx > 0 && measured.size.height > maxHeightPx) return false
        return true
    }

    if (fitsBounds(baseStyle)) {
        autoFitStyleCache.put(cacheKey, baseStyle)
        return baseStyle
    }

    val baseSp = baseStyle.fontSize.value
    val minSp = (baseSp * minScale).coerceAtLeast(8f)
    val minStyle = scaledTextStyle(baseStyle, minSp / baseSp)
    if (!fitsBounds(minStyle)) {
        autoFitStyleCache.put(cacheKey, minStyle)
        return minStyle
    }

    var low = minSp
    var high = baseSp
    repeat(8) {
        val mid = (low + high) / 2f
        val candidate = scaledTextStyle(baseStyle, mid / baseSp)
        if (fitsBounds(candidate)) {
            low = mid
        } else {
            high = mid
        }
    }
    val resolved = scaledTextStyle(baseStyle, low / baseSp)
    autoFitStyleCache.put(cacheKey, resolved)
    return resolved
}

private fun scaledTextStyle(baseStyle: TextStyle, scale: Float): TextStyle {
    val scaledSize = (baseStyle.fontSize.value * scale).sp
    val scaledLineHeight = if (baseStyle.lineHeight != TextUnit.Unspecified) {
        (baseStyle.lineHeight.value * scale).sp
    } else {
        TextUnit.Unspecified
    }
    return baseStyle.copy(
        fontSize = scaledSize,
        lineHeight = scaledLineHeight,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomLeftDateAndWeather(
    dateTextFlow: StateFlow<String>,
    weatherState: StoredWeatherState,
    textColor: Color,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    tagPrefix: String,
    onLongClickWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (interactive) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {},
                        onLongClick = onLongClickWeather,
                    )
                } else {
                    Modifier
                },
            )
            .testTag("${tagPrefix}weather_block"),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        BottomDateSlot(
            dateTextFlow = dateTextFlow,
            textColor = textColor,
            textMeasurer = textMeasurer,
            tagPrefix = tagPrefix,
        )
        Spacer(modifier = Modifier.height(2.dp))
        val city = weatherState.selectedCity
        val snapshot = weatherState.snapshot
        Row(
            modifier = Modifier.height(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                city == null -> {
                    AutoFitEndEllipsisText(
                        text = stringResource(R.string.weather_choose_city),
                        baseStyle = MaterialTheme.typography.bodyMedium,
                        color = textColor,
                        minScale = 0.70f,
                        contentAlignment = Alignment.CenterStart,
                        textMeasurer = textMeasurer,
                        modifier = Modifier.fillMaxHeight(),
                        textModifier = Modifier.testTag("${tagPrefix}weather_text"),
                    )
                }

                snapshot == null -> {
                    AutoFitEndEllipsisText(
                        text = stringResource(R.string.weather_unavailable),
                        baseStyle = MaterialTheme.typography.bodyMedium,
                        color = textColor,
                        minScale = 0.70f,
                        contentAlignment = Alignment.CenterStart,
                        textMeasurer = textMeasurer,
                        modifier = Modifier.fillMaxHeight(),
                        textModifier = Modifier.testTag("${tagPrefix}weather_text"),
                    )
                }

                else -> {
                    val condition = snapshot.condition
                    val conditionText = weatherConditionLabel(condition)
                    AutoFitEndEllipsisText(
                        text = "${snapshot.temperatureC}°C, $conditionText",
                        baseStyle = MaterialTheme.typography.bodyMedium,
                        color = textColor,
                        minScale = 0.70f,
                        contentAlignment = Alignment.CenterStart,
                        textMeasurer = textMeasurer,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxHeight(),
                        textModifier = Modifier.testTag("${tagPrefix}weather_text"),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = weatherConditionIcon(condition),
                        contentDescription = if (interactive) conditionText else null,
                        tint = weatherConditionColor(condition),
                        modifier = Modifier
                            .size(16.dp)
                            .testTag("${tagPrefix}weather_icon"),
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomDateSlot(
    dateTextFlow: StateFlow<String>,
    textColor: Color,
    textMeasurer: TextMeasurer,
    tagPrefix: String,
) {
    val dateText by dateTextFlow.collectAsStateWithLifecycle()
    AutoFitEndEllipsisText(
        text = dateText,
        baseStyle = MaterialTheme.typography.bodyMedium,
        color = textColor,
        minScale = 0.70f,
        contentAlignment = Alignment.CenterStart,
        textMeasurer = textMeasurer,
        modifier = Modifier.height(22.dp),
        textModifier = Modifier.testTag("${tagPrefix}date_text"),
    )
}

@Composable
private fun CityPickerDialog(
    pickerState: CityPickerUiState,
    weatherState: StoredWeatherState,
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectCity: (CitySearchResult) -> Unit,
    onSelectLocationMode: (WeatherLocationMode) -> Unit,
    onLocationPermissionResult: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onLocationPermissionResult(granted)
    }
    val currentCity = weatherState.selectedCity

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag("city_picker_dialog"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.weather_city_dialog_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite,
                        modifier = Modifier.testTag("city_dialog_title"),
                    )
                    if (currentCity != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.weather_city_current, currentCity.name),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("weather_dialog_current_city"),
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("city_dialog_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_dialog),
                        tint = SoftWhite,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            WeatherModeSwitcher(
                selectedMode = weatherState.mode,
                onSelectManual = { onSelectLocationMode(WeatherLocationMode.MANUAL) },
                onSelectAuto = {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED ||
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                    onSelectLocationMode(WeatherLocationMode.AUTO)
                    if (!hasPermission) {
                        permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                },
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (weatherState.mode == WeatherLocationMode.AUTO) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        pickerState.isResolvingAutoLocation -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = stringResource(R.string.weather_auto_searching),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSilver,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        !weatherState.isUsingManualFallback && weatherState.autoCity != null -> {
                            val autoCity = weatherState.autoCity
                            val subtitle = autoCity.subtitle()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ObsidianSurfaceVariant)
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text(
                                    text = stringResource(R.string.weather_auto_location_label, autoCity.name),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("weather_auto_city_name"),
                                )
                                if (subtitle.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        else -> {
                            val hasManualFallback = weatherState.manualCity != null
                            val isDenied = weatherState.autoStatus == AutoLocationStatus.PERMISSION_DENIED
                            val message = when {
                                isDenied && hasManualFallback -> stringResource(R.string.weather_auto_no_permission)
                                isDenied -> stringResource(R.string.weather_auto_no_permission_no_city)
                                hasManualFallback -> stringResource(R.string.weather_auto_unavailable)
                                else -> stringResource(R.string.weather_auto_unavailable_no_city)
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSilver,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("weather_auto_status_text"),
                                )
                                if (isDenied) {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(ObsidianSurfaceVariant)
                                            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                                            .clickable {
                                                permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .testTag("weather_grant_location_button"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.weather_grant_location),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = PureWhite,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianSurfaceVariant)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MutedSilver,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (pickerState.query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.weather_city_search_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSilver,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = pickerState.query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = PureWhite),
                            cursorBrush = SolidColor(PureWhite),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("city_search_field"),
                        )
                    }
                    if (pickerState.query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("city_clear_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.clear_search),
                                tint = SoftWhite,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 280.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        pickerState.isSearching -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = PureWhite,
                                strokeWidth = 2.dp,
                            )
                        }

                        pickerState.searchError -> {
                            Text(
                                text = stringResource(R.string.weather_city_search_error),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSilver,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("city_search_error_text"),
                            )
                        }

                        pickerState.query.trim().length < 2 -> {
                            Text(
                                text = stringResource(R.string.weather_city_search_prompt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSilver,
                                textAlign = TextAlign.Center,
                            )
                        }

                        pickerState.hasSearched && pickerState.results.isEmpty() -> {
                            Text(
                                text = stringResource(R.string.weather_city_not_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSilver,
                                textAlign = TextAlign.Center,
                            )
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 280.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                items(
                                    items = pickerState.results,
                                    key = { "${it.id}_${it.latitude}_${it.longitude}" },
                                    contentType = { "city_row" },
                                ) { city ->
                                    val subtitle = city.subtitle()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSelectCity(city) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                            .testTag("city_result_${city.id}"),
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = city.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PureWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (subtitle.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MutedSilver,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherModeSwitcher(
    selectedMode: WeatherLocationMode,
    onSelectManual: () -> Unit,
    onSelectAuto: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurfaceVariant)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val isManual = selectedMode == WeatherLocationMode.MANUAL
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isManual) ObsidianSurface else Color.Transparent)
                .then(
                    if (isManual) Modifier.border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                    else Modifier,
                )
                .clickable(onClick = onSelectManual)
                .testTag("weather_mode_manual"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.weather_mode_manual),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isManual) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isManual) PureWhite else MutedSilver,
            )
        }
        val isAuto = selectedMode == WeatherLocationMode.AUTO
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isAuto) ObsidianSurface else Color.Transparent)
                .then(
                    if (isAuto) Modifier.border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                    else Modifier,
                )
                .clickable(onClick = onSelectAuto)
                .testTag("weather_mode_auto"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.weather_mode_auto),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isAuto) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isAuto) PureWhite else MutedSilver,
            )
        }
    }
}

@Composable
private fun MinimalSearchBar(
    query: String,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    tagPrefix: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearchAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val placeholderColor = if (fontColor == PureWhite) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        fontColor.copy(alpha = 0.65f)
    }
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(ObsidianSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
            .testTag("${tagPrefix}search_bar_container")
            .padding(start = 14.dp, end = 4.dp)
            .then(if (!interactive) Modifier.testTag("${tagPrefix}search_field") else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (!interactive || query.isEmpty()) {
                AutoFitEndEllipsisText(
                    text = stringResource(R.string.search_placeholder),
                    baseStyle = MaterialTheme.typography.bodyMedium,
                    color = placeholderColor,
                    minScale = 0.70f,
                    contentAlignment = Alignment.CenterStart,
                    textMeasurer = textMeasurer,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (interactive) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = fontColor,
                    ),
                    cursorBrush = SolidColor(fontColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_field"),
                )
            }
        }
        if (interactive && query.isNotEmpty()) {
            IconButton(
                onClick = onClear,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("clear_search_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.clear_search),
                    tint = SoftWhite,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            Spacer(modifier = Modifier.width(10.dp))
        }
    }
}

@Composable
private fun AppActionsSheetContent(
    app: InstalledApp,
    homeIconStyle: HomeIconStyle,
    canAddMoreHomeApps: Boolean,
    isFirstHomeApp: Boolean,
    isLastHomeApp: Boolean,
    onOpen: () -> Unit,
    onAddToHome: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onMoveToTop: () -> Unit,
    onMoveToEnd: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onOpenIconStyle: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Text(
            text = app.label,
            style = MaterialTheme.typography.headlineSmall,
            color = PureWhite,
            textAlign = TextAlign.End,
        )
        Text(
            text = app.packageName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = HairlineBorder)
        Spacer(modifier = Modifier.height(4.dp))

        SheetActionItem(
            label = stringResource(R.string.action_open_app),
            onClick = onOpen,
            testTag = "sheet_open_app",
        )
        if (app.isPinned) {
            SheetActionItem(
                label = stringResource(R.string.action_move_up),
                enabled = !isFirstHomeApp,
                onClick = onMoveUp,
                testTag = "sheet_move_up",
            )
            SheetActionItem(
                label = stringResource(R.string.action_move_down),
                enabled = !isLastHomeApp,
                onClick = onMoveDown,
                testTag = "sheet_move_down",
            )
            SheetActionItem(
                label = stringResource(R.string.action_move_to_top),
                enabled = !isFirstHomeApp,
                onClick = onMoveToTop,
                testTag = "sheet_move_to_top",
            )
            SheetActionItem(
                label = stringResource(R.string.action_move_to_end),
                enabled = !isLastHomeApp,
                onClick = onMoveToEnd,
                testTag = "sheet_move_to_end",
            )
            SheetActionItem(
                label = stringResource(R.string.action_remove_from_home),
                onClick = onRemoveFromHome,
                testTag = "sheet_remove_from_home",
            )
            SheetActionItem(
                label = stringResource(R.string.action_icon_style),
                subtitle = homeIconStyleDisplayName(homeIconStyle),
                onClick = onOpenIconStyle,
                testTag = "sheet_icon_style",
            )
        } else {
            SheetActionItem(
                label = stringResource(R.string.action_add_to_home),
                subtitle = if (!canAddMoreHomeApps) stringResource(R.string.home_limit_reached) else null,
                enabled = canAddMoreHomeApps,
                onClick = onAddToHome,
                testTag = "sheet_add_to_home",
            )
            SheetActionItem(
                label = stringResource(R.string.action_app_info),
                onClick = onAppInfo,
                testTag = "sheet_app_info",
            )
            if (!app.isSystemApp) {
                SheetActionItem(
                    label = stringResource(R.string.action_uninstall_app),
                    onClick = onUninstall,
                    isDestructive = true,
                    testTag = "sheet_uninstall_app",
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun SheetActionItem(
    label: String,
    onClick: () -> Unit,
    testTag: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                isDestructive -> MaterialTheme.colorScheme.error
                else -> PureWhite
            },
            textAlign = TextAlign.End,
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = if (testTag == "sheet_add_to_home") {
                    Modifier.testTag("sheet_limit_message")
                } else {
                    Modifier
                },
            )
        }
    }
}
