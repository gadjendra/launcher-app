package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.LruCache
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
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
import com.example.data.AppLanguage
import com.example.data.AutoLocationStatus
import com.example.data.BatteryIndicatorStyle
import com.example.data.BatteryIndicatorStatus
import com.example.data.CellularIndicatorStatus
import com.example.data.CitySearchResult
import com.example.data.ClockSettings
import com.example.data.DEFAULT_ALPHABET_TEXT_SIZE_SP
import com.example.data.DEFAULT_ALPHABET_TOUCH_WIDTH_DP
import com.example.data.DeviceStatus
import com.example.data.DeviceStatusStreams
import com.example.data.IndicatorPaletteColors
import com.example.data.IndicatorPalettePreset
import com.example.data.LauncherFontOption
import com.example.data.LauncherTextStyle
import com.example.data.MAX_ALPHABET_TEXT_SIZE_SP
import com.example.data.MAX_ALPHABET_TOUCH_WIDTH_DP
import com.example.data.MIN_ALPHABET_TEXT_SIZE_SP
import com.example.data.MIN_ALPHABET_TOUCH_WIDTH_DP
import com.example.data.MIN_HOME_APPS_LIMIT
import com.example.data.MobileDataIndicatorState
import com.example.data.OtherLauncher
import com.example.data.SignalIndicatorStyle
import com.example.data.StoredWeatherState
import com.example.data.VignetteSettings
import com.example.data.WallpaperCropTransform
import com.example.data.WeatherLocationMode
import com.example.data.WifiIndicatorStatus
import com.example.data.indicatorColorForPercent
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.model.StableList
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.launcherTypography
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

internal val HOME_APP_ROW_HEIGHT_DP = 48.dp
internal val HOME_TOP_CLUSTER_HEIGHT_DP = 154.dp
internal val HOME_BOTTOM_BAR_HEIGHT_DP = 66.dp
internal val DEAD_ZONE_LEFT_DP = 28.dp
internal val TOUCH_JITTER_DP = 20.dp
internal val PULL_THRESHOLD_DP = 130.dp
internal val HOLD_HYSTERESIS_DP = 24.dp
internal const val HOLD_AT_THRESHOLD_MS = 400L
internal const val PULL_RESISTANCE = 0.6f
internal val MAX_PULL_SHIFT_DP = 180.dp

internal fun computeAdaptiveHomeAppLimit(availableListHeightDp: Float): Int {
    if (availableListHeightDp <= 0f) return MIN_HOME_APPS_LIMIT
    val rows = floor((availableListHeightDp + 0.05f) / HOME_APP_ROW_HEIGHT_DP.value).toInt()
    return rows.coerceAtLeast(MIN_HOME_APPS_LIMIT)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherScreen(
    uiState: LauncherUiState,
    deviceStatus: DeviceStatus = DeviceStatus(),
    statusStreams: DeviceStatusStreams? = null,
    listState: LazyListState = rememberLazyListState(),
    getCachedAppIcon: (InstalledApp) -> ImageBitmap? = { null },
    getCachedAppColor: (InstalledApp) -> Color? = { null },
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
    onSelectBatteryStyle: (BatteryIndicatorStyle) -> Unit = {},
    onSelectWifiStyle: (SignalIndicatorStyle) -> Unit = {},
    onSelectMobileSignalStyle: (SignalIndicatorStyle) -> Unit = {},
    onUpdateBatteryPreviewPercent: (Int, Boolean) -> Unit = { _, _ -> },
    onUpdateWifiPreviewPercent: (Int, Boolean) -> Unit = { _, _ -> },
    onUpdateMobilePreviewPercent: (Int, Boolean) -> Unit = { _, _ -> },
    onSelectFont: (LauncherFontOption) -> Unit = {},
    onUpdateFontColor: (Color) -> Unit = {},
    onUpdateFontColorChange: ((Color, Boolean) -> Unit)? = null,
    onSelectTextStyle: (LauncherTextStyle) -> Unit = {},
    onUpdateTextStyleStrengthChange: (Float, Boolean) -> Unit = { _, _ -> },
    onResetFontSettings: () -> Unit = {},
    onUpdateAlphabetSettingsChange: (Float?, Float?, Boolean) -> Unit = { _, _, _ -> },
    onSetAlphabetVibration: (Boolean) -> Unit = {},
    onResetAlphabetSettings: () -> Unit = {},
    onSetClock12Hour: (Boolean) -> Unit = {},
    onSetClockShowSeconds: (Boolean) -> Unit = {},
    onSetClockShowDateNearClock: (Boolean) -> Unit = {},
    onResetClockSettings: () -> Unit = {},
    onDismissGesturesHint: () -> Unit = {},
    onDismissBeerTip: () -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onRequestSwitchToOtherLauncher: () -> Unit = {},
    onSelectOtherLauncher: (OtherLauncher) -> Unit = {},
    onDismissOtherLauncherDialog: () -> Unit = {},
    onDismissOtherLauncherError: () -> Unit = {},
    onHomeAppLimitChanged: (Int) -> Unit = {},
    onUpdateSearchBackInterceptor: (canExitSearch: Boolean, exitAction: () -> Unit) -> Unit = { _, _ -> },
    isImeVisibleOverride: Boolean? = null,
    onHideImeHard: (View) -> Unit = ::hideImeHard,
) {
    val hostView = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val densityForIme = LocalDensity.current
    val isSystemImeVisible = WindowInsets.ime.getBottom(densityForIme) > 0
    val isImeVisible = isImeVisibleOverride ?: isSystemImeVisible
    val currentIsImeVisible by rememberUpdatedState(isImeVisible)
    val currentOnHideImeHard by rememberUpdatedState(onHideImeHard)
    var isSearchFieldFocused by remember { mutableStateOf(false) }
    val inertFocusRequester = remember { FocusRequester() }
    val clearSearchFocus = remember(focusManager, inertFocusRequester) {
        {
            isSearchFieldFocused = false
            runCatching { inertFocusRequester.requestFocus() }
                .onFailure { focusManager.clearFocus(force = true) }
            Unit
        }
    }
    val onExitSearch = remember(onClearSearch, clearSearchFocus, keyboardController, hostView) {
        {
            onClearSearch()
            clearSearchFocus()
            keyboardController?.hide()
            currentOnHideImeHard(hostView)
            Unit
        }
    }

    LaunchedEffect(isImeVisible, isSearchFieldFocused, uiState.cityPickerState.isOpen) {
        if (isImeVisible && !isSearchFieldFocused && !uiState.cityPickerState.isOpen) {
            delay(400)
            if (currentIsImeVisible && !isSearchFieldFocused && !uiState.cityPickerState.isOpen) {
                currentOnHideImeHard(hostView)
                clearSearchFocus()
            }
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }

    val errorTemplate = stringResource(R.string.app_launch_error)
    LaunchedEffect(uiState.launchErrorAppLabel) {
        val failedLabel = uiState.launchErrorAppLabel ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(String.format(errorTemplate, failedLabel))
        onDismissError()
    }
    val otherLauncherNotFoundText = stringResource(R.string.other_launchers_not_found)
    LaunchedEffect(uiState.otherLauncherNotFoundError) {
        if (!uiState.otherLauncherNotFoundError) return@LaunchedEffect
        snackbarHostState.showSnackbar(otherLauncherNotFoundText)
        onDismissOtherLauncherError()
    }

    val selectedBucketState = remember { mutableStateOf<Char?>(null) }
    val hasSelectedBucket by remember { derivedStateOf { selectedBucketState.value != null } }
    var isIconStyleDialogOpen by remember { mutableStateOf(false) }
    var isWallpaperDialogOpen by remember { mutableStateOf(false) }
    var isIndicatorColorsDialogOpen by remember { mutableStateOf(false) }
    var isBatteryQuickDialogOpen by remember { mutableStateOf(false) }
    var isSignalQuickDialogOpen by remember { mutableStateOf(false) }
    val batteryPreviewPercentState = remember { mutableStateOf<Int?>(null) }
    val wifiPreviewPercentState = remember { mutableStateOf<Int?>(null) }
    val mobilePreviewPercentState = remember { mutableStateOf<Int?>(null) }
    var isFontDialogOpen by remember { mutableStateOf(false) }
    var isAlphabetDialogOpen by remember { mutableStateOf(false) }
    var isClockDialogOpen by remember { mutableStateOf(false) }
    var isSettingsHubOpen by remember { mutableStateOf(false) }
    var isLanguageDialogOpen by remember { mutableStateOf(false) }
    var isAboutDialogOpen by remember { mutableStateOf(false) }
    var isDonateDialogOpen by remember { mutableStateOf(false) }
    var isManualGesturesHintOpen by remember { mutableStateOf(false) }

    LaunchedEffect(resetOverlaySignal) {
        if (resetOverlaySignal > 0) {
            selectedBucketState.value = null
            isIconStyleDialogOpen = false
            isIndicatorColorsDialogOpen = false
            isBatteryQuickDialogOpen = false
            isSignalQuickDialogOpen = false
            batteryPreviewPercentState.value = null
            wifiPreviewPercentState.value = null
            mobilePreviewPercentState.value = null
            isFontDialogOpen = false
            isAlphabetDialogOpen = false
            isClockDialogOpen = false
            isSettingsHubOpen = false
            isLanguageDialogOpen = false
            isAboutDialogOpen = false
            isDonateDialogOpen = false
            isManualGesturesHintOpen = false
            clearSearchFocus()
            keyboardController?.hide()
            onCancelWallpaperCrop()
            if (isWallpaperDialogOpen) {
                isWallpaperDialogOpen = false
                onClearWallpaperError()
            }
        }
    }

    LaunchedEffect(uiState.searchQuery) {
        if (uiState.searchQuery.isNotEmpty() && selectedBucketState.value != null) {
            selectedBucketState.value = null
        }
    }

    val hasOtherDialogOrMenuOpen = isManualGesturesHintOpen ||
        isDonateDialogOpen ||
        isAboutDialogOpen ||
        isLanguageDialogOpen ||
        isClockDialogOpen ||
        isFontDialogOpen ||
        isAlphabetDialogOpen ||
        isIndicatorColorsDialogOpen ||
        isBatteryQuickDialogOpen ||
        isSignalQuickDialogOpen ||
        isWallpaperDialogOpen ||
        isIconStyleDialogOpen ||
        isSettingsHubOpen ||
        uiState.wallpaperCropSession != null ||
        uiState.cityPickerState.isOpen ||
        uiState.otherLauncherChoices != null ||
        uiState.selectedAppForMenu != null
    val showGesturesHintOverlay = uiState.showGesturesHint && !hasOtherDialogOrMenuOpen
    val showBeerTipOverlay = uiState.showBeerTip && !showGesturesHintOverlay && !hasOtherDialogOrMenuOpen
    val canSingleBackExitSearch = !hasOtherDialogOrMenuOpen &&
        !showGesturesHintOverlay &&
        !showBeerTipOverlay &&
        selectedBucketState.value == null &&
        (isImeVisible || isSearchFieldFocused || uiState.searchQuery.isNotEmpty())

    SideEffect {
        onUpdateSearchBackInterceptor(canSingleBackExitSearch, onExitSearch)
    }

    BackHandler(enabled = true) {
        when {
            showBeerTipOverlay -> {
                // One-time tip closes strictly via its "Понятно" / "Got it" button.
            }
            isManualGesturesHintOpen -> isManualGesturesHintOpen = false
            isDonateDialogOpen -> isDonateDialogOpen = false
            isAboutDialogOpen -> isAboutDialogOpen = false
            isLanguageDialogOpen -> isLanguageDialogOpen = false
            isClockDialogOpen -> isClockDialogOpen = false
            isFontDialogOpen -> isFontDialogOpen = false
            isAlphabetDialogOpen -> isAlphabetDialogOpen = false
            isIndicatorColorsDialogOpen -> {
                isIndicatorColorsDialogOpen = false
                batteryPreviewPercentState.value = null
                wifiPreviewPercentState.value = null
                mobilePreviewPercentState.value = null
            }
            isBatteryQuickDialogOpen -> {
                isBatteryQuickDialogOpen = false
                batteryPreviewPercentState.value = null
            }
            isSignalQuickDialogOpen -> {
                isSignalQuickDialogOpen = false
                wifiPreviewPercentState.value = null
                mobilePreviewPercentState.value = null
            }
            isWallpaperDialogOpen -> {
                isWallpaperDialogOpen = false
                onClearWallpaperError()
            }
            isIconStyleDialogOpen -> isIconStyleDialogOpen = false
            isSettingsHubOpen -> isSettingsHubOpen = false
            uiState.otherLauncherChoices != null -> onDismissOtherLauncherDialog()
            uiState.selectedAppForMenu != null -> onSelectAppForMenu(null)
            selectedBucketState.value != null -> selectedBucketState.value = null
            isImeVisible || isSearchFieldFocused || uiState.searchQuery.isNotEmpty() -> {
                // Single Back press from any search state (with IME, query, or focus):
                // exit search completely and return cleanly to the normal home screen.
                onExitSearch()
            }
            else -> {
                // Plain home screen: consume and ignore Back so Void Home stays resumed.
            }
        }
    }

    val activeStreams = statusStreams ?: remember { DeviceStatusStreams(deviceStatus) }.also {
        SideEffect { it.update(deviceStatus) }
    }

    val onBucketSelected = remember(selectedBucketState) {
        { symbol: Char ->
            if (selectedBucketState.value != symbol) {
                selectedBucketState.value = symbol
            }
        }
    }
    val onDismissPopup = remember(selectedBucketState) {
        { selectedBucketState.value = null }
    }
    val onAppClick = remember(onLaunchApp, clearSearchFocus, selectedBucketState, hostView) {
        { app: InstalledApp ->
            selectedBucketState.value = null
            clearSearchFocus()
            currentOnHideImeHard(hostView)
            onLaunchApp(app)
        }
    }
    val onAppLongClick = remember(onSelectAppForMenu, clearSearchFocus) {
        { app: InstalledApp ->
            clearSearchFocus()
            onSelectAppForMenu(app)
        }
    }
    val onClockLongPress = remember(clearSearchFocus) {
        {
            clearSearchFocus()
            isClockDialogOpen = true
        }
    }
    val onOpenSettingsHub = remember(clearSearchFocus) {
        {
            clearSearchFocus()
            isSettingsHubOpen = true
        }
    }
    val onBatteryLongPress = remember(clearSearchFocus) {
        {
            clearSearchFocus()
            isBatteryQuickDialogOpen = true
        }
    }
    val onSignalLongPress = remember(clearSearchFocus) {
        {
            clearSearchFocus()
            isSignalQuickDialogOpen = true
        }
    }
    val onEmptySpaceTap = remember(clearSearchFocus, hostView) {
        {
            clearSearchFocus()
            if (currentIsImeVisible) {
                currentOnHideImeHard(hostView)
            }
        }
    }
    val onEmptySpaceLongPress = remember(clearSearchFocus) {
        {
            clearSearchFocus()
            isWallpaperDialogOpen = true
        }
    }
    val onWeatherLongPress = remember(clearSearchFocus, onOpenCityPicker) {
        {
            clearSearchFocus()
            onOpenCityPicker()
        }
    }
    val onHomeSearchQueryChange = remember(onSearchQueryChange, selectedBucketState) {
        { newQuery: String ->
            if (selectedBucketState.value != null) {
                selectedBucketState.value = null
            }
            onSearchQueryChange(newQuery)
        }
    }
    val onHomeSearchAction = remember(clearSearchFocus, onLaunchTopMatch) {
        {
            clearSearchFocus()
            onLaunchTopMatch()
        }
    }

    val fontOption = uiState.fontSettings.fontOption
    val fontColor = uiState.fontSettings.fontColor
    val activeTypography = remember(fontOption) { launcherTypography(fontOption) }
    val sharedTextMeasurer = rememberTextMeasurer(cacheSize = 256)
    val layoutDirection = LocalLayoutDirection.current
    val systemBarsInsets = WindowInsets.statusBars.union(WindowInsets.navigationBars).asPaddingValues()
    val capturedSystemBarsPadding = PaddingValues(
        start = systemBarsInsets.calculateStartPadding(layoutDirection),
        top = systemBarsInsets.calculateTopPadding(),
        end = systemBarsInsets.calculateEndPadding(layoutDirection),
        bottom = systemBarsInsets.calculateBottomPadding(),
    )
    var hostRootSizePx by remember { mutableStateOf(IntSize.Zero) }
    var untranslatedRootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val pullOffsetPx = remember { Animatable(0f) }
    val canPullToSwitchLauncher = !hasOtherDialogOrMenuOpen && !showGesturesHintOverlay && !showBeerTipOverlay

    LaunchedEffect(canPullToSwitchLauncher) {
        if (!canPullToSwitchLauncher && (pullOffsetPx.value != 0f || pullOffsetPx.targetValue != 0f)) {
            pullOffsetPx.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = activeTypography,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        untranslatedRootCoords = coords
                    }
                }
                .onSizeChanged { size ->
                    if (size.width > 0 && size.height > 0 && hostRootSizePx != size) {
                        hostRootSizePx = size
                    }
                },
        ) {
            Spacer(
                modifier = Modifier
                    .size(0.dp)
                    .focusRequester(inertFocusRequester)
                    .focusTarget(),
            )
            WallpaperBackgroundLayer(
                bitmap = uiState.wallpaperBitmap,
                settings = uiState.wallpaperSettings,
            )

            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = pullOffsetPx.value }
                    .testTag("home_content_scaffold"),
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
                    selectedBucketState = selectedBucketState,
                    batteryPreviewPercentState = batteryPreviewPercentState,
                    wifiPreviewPercentState = wifiPreviewPercentState,
                    mobilePreviewPercentState = mobilePreviewPercentState,
                    textMeasurer = sharedTextMeasurer,
                    getCachedAppIcon = getCachedAppIcon,
                    getCachedAppColor = getCachedAppColor,
                    systemBarsPadding = capturedSystemBarsPadding,
                    isTemplatePreview = false,
                    onAppClick = onAppClick,
                    onAppLongClick = onAppLongClick,
                    onBucketSelected = onBucketSelected,
                    onDismissPopup = onDismissPopup,
                    onLongClickClock = onClockLongPress,
                    onLongClickBatteryRing = onBatteryLongPress,
                    onLongClickSignal = onSignalLongPress,
                    onOpenSettingsHub = onOpenSettingsHub,
                    onTapHomeEmptySpace = onEmptySpaceTap,
                    onLongPressHomeEmptySpace = onEmptySpaceLongPress,
                    onLongClickWeather = onWeatherLongPress,
                    onSearchQueryChange = onHomeSearchQueryChange,
                    onClearSearch = onClearSearch,
                    onExitSearch = onExitSearch,
                    onSearchAction = onHomeSearchAction,
                    isImeVisible = isImeVisible,
                    isSearchFocused = isSearchFieldFocused,
                    isPopupAutoHidePaused = hasOtherDialogOrMenuOpen,
                    resetOverlaySignal = resetOverlaySignal,
                    onSearchFocusChanged = { focused -> isSearchFieldFocused = focused },
                    onHomeAppLimitChanged = onHomeAppLimitChanged,
                    canPullToSwitchLauncher = canPullToSwitchLauncher,
                    pullOffsetPx = pullOffsetPx,
                    untranslatedRootCoords = untranslatedRootCoords,
                    onRequestSwitchToOtherLauncher = onRequestSwitchToOtherLauncher,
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

            if (showGesturesHintOverlay) {
                GesturesHintCard(
                    onDismiss = onDismissGesturesHint,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                )
            } else if (showBeerTipOverlay) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(VoidBlack.copy(alpha = 0.55f))
                        .pointerInput(Unit) {
                            detectTapGestures { }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BeerTipCard(
                        onDismiss = onDismissBeerTip,
                        modifier = Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    )
                }
            }
        } // closes root Wallpaper Box
    } // closes active typography MaterialTheme

    val menuApp = uiState.selectedAppForMenu
    if (menuApp != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val orderedPinnedApps = uiState.pinnedAppsForOrdering
        val homeIndex = remember(menuApp.componentKey, orderedPinnedApps) {
            orderedPinnedApps.indexOfFirst { it.componentKey == menuApp.componentKey }
        }
        val isFirstHomeApp = homeIndex == 0
        val isLastHomeApp = homeIndex >= 0 && homeIndex == orderedPinnedApps.lastIndex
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
                homeAppLimit = uiState.homeAppLimit,
                isFirstHomeApp = isFirstHomeApp,
                isLastHomeApp = isLastHomeApp,
                onOpen = {
                    selectedBucketState.value = null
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
            fontFamily = fontOption.fontFamily,
            fontColor = fontColor,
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
            getCachedAppColor = getCachedAppColor,
            isApplying = uiState.isWallpaperLoading,
            onConfirm = onConfirmWallpaperCrop,
            onCancel = onCancelWallpaperCrop,
        )
    }

    if (isIndicatorColorsDialogOpen) {
        val realBattery by activeStreams.battery.collectAsStateWithLifecycle()
        val realCellular by activeStreams.cellular.collectAsStateWithLifecycle()
        val realWifi by activeStreams.wifi.collectAsStateWithLifecycle()
        val realWifiPreviewPercent = if (realWifi.isConnected) {
            realWifi.percent.coerceIn(0, 100)
        } else {
            0
        }
        val realMobilePreviewPercent = (realCellular.percent ?: (realCellular.bars.coerceIn(0, 4) * 25)).coerceIn(0, 100)
        IndicatorColorsDialog(
            settings = uiState.indicatorColorSettings,
            realBatteryPercent = realBattery.percent,
            previewPercentOverride = batteryPreviewPercentState.value,
            onPreviewPercentChange = { value, persistNow ->
                batteryPreviewPercentState.value = value
                if (value != null) {
                    onUpdateBatteryPreviewPercent(value, persistNow)
                }
            },
            realWifiPercent = realWifiPreviewPercent,
            wifiPreviewPercentOverride = wifiPreviewPercentState.value,
            onWifiPreviewPercentChange = { value, persistNow ->
                wifiPreviewPercentState.value = value
                if (value != null) {
                    onUpdateWifiPreviewPercent(value, persistNow)
                }
            },
            realMobilePercent = realMobilePreviewPercent,
            mobilePreviewPercentOverride = mobilePreviewPercentState.value,
            onMobilePreviewPercentChange = { value, persistNow ->
                mobilePreviewPercentState.value = value
                if (value != null) {
                    onUpdateMobilePreviewPercent(value, persistNow)
                }
            },
            fontFamily = fontOption.fontFamily,
            isMonospace = fontOption.isMonospace,
            fontColor = fontColor,
            onSelectPreset = onSelectIndicatorPreset,
            onUpdateCustomColors = { colors, persistNow ->
                onUpdateCustomIndicatorColorsChange?.invoke(colors, persistNow)
                    ?: onUpdateCustomIndicatorColors(colors)
            },
            onResetToClassic = onResetIndicatorColors,
            onSelectBatteryStyle = onSelectBatteryStyle,
            onSelectWifiStyle = onSelectWifiStyle,
            onSelectMobileSignalStyle = onSelectMobileSignalStyle,
            onDismiss = {
                isIndicatorColorsDialogOpen = false
                batteryPreviewPercentState.value = null
                wifiPreviewPercentState.value = null
                mobilePreviewPercentState.value = null
            },
        )
    }

    if (isBatteryQuickDialogOpen) {
        val realBattery by activeStreams.battery.collectAsStateWithLifecycle()
        BatteryStyleQuickDialog(
            settings = uiState.indicatorColorSettings,
            realBatteryPercent = realBattery.percent,
            previewPercentOverride = batteryPreviewPercentState.value,
            onPreviewPercentChange = { value, persistNow ->
                batteryPreviewPercentState.value = value
                if (value != null) {
                    onUpdateBatteryPreviewPercent(value, persistNow)
                }
            },
            fontFamily = fontOption.fontFamily,
            isMonospace = fontOption.isMonospace,
            fontColor = fontColor,
            onSelectBatteryStyle = onSelectBatteryStyle,
            onDismiss = {
                isBatteryQuickDialogOpen = false
                batteryPreviewPercentState.value = null
            },
        )
    }

    if (isSignalQuickDialogOpen) {
        val realCellular by activeStreams.cellular.collectAsStateWithLifecycle()
        val realWifi by activeStreams.wifi.collectAsStateWithLifecycle()
        val realWifiPreviewPercent = if (realWifi.isConnected) {
            realWifi.percent.coerceIn(0, 100)
        } else {
            0
        }
        val realMobilePreviewPercent = (realCellular.percent ?: (realCellular.bars.coerceIn(0, 4) * 25)).coerceIn(0, 100)
        SignalStyleQuickDialog(
            settings = uiState.indicatorColorSettings,
            realWifiPercent = realWifiPreviewPercent,
            wifiPreviewPercentOverride = wifiPreviewPercentState.value,
            onWifiPreviewPercentChange = { value, persistNow ->
                wifiPreviewPercentState.value = value
                if (value != null) {
                    onUpdateWifiPreviewPercent(value, persistNow)
                }
            },
            realMobilePercent = realMobilePreviewPercent,
            mobilePreviewPercentOverride = mobilePreviewPercentState.value,
            onMobilePreviewPercentChange = { value, persistNow ->
                mobilePreviewPercentState.value = value
                if (value != null) {
                    onUpdateMobilePreviewPercent(value, persistNow)
                }
            },
            onSelectWifiStyle = onSelectWifiStyle,
            onSelectMobileSignalStyle = onSelectMobileSignalStyle,
            onDismiss = {
                isSignalQuickDialogOpen = false
                wifiPreviewPercentState.value = null
                mobilePreviewPercentState.value = null
            },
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
            onSelectTextStyle = onSelectTextStyle,
            onUpdateTextStyleStrength = onUpdateTextStyleStrengthChange,
            onReset = onResetFontSettings,
            onDismiss = { isFontDialogOpen = false },
        )
    }

    if (isAlphabetDialogOpen) {
        AlphabetSettingsDialog(
            settings = uiState.fontSettings,
            onUpdateAlphabetSettings = onUpdateAlphabetSettingsChange,
            onToggleAlphabetVibration = onSetAlphabetVibration,
            onResetAlphabet = onResetAlphabetSettings,
            onDismiss = { isAlphabetDialogOpen = false },
        )
    }

    if (isClockDialogOpen) {
        ClockSettingsDialog(
            settings = uiState.clockSettings,
            fontSettings = uiState.fontSettings,
            clockFlow = activeStreams.clockText,
            dateFlow = activeStreams.dateText,
            screenOnFlow = activeStreams.isScreenOn,
            onToggle12Hour = onSetClock12Hour,
            onToggleShowSeconds = onSetClockShowSeconds,
            onToggleShowDateNearClock = onSetClockShowDateNearClock,
            onReset = onResetClockSettings,
            onDismiss = { isClockDialogOpen = false },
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

    val showSettingsHub = isSettingsHubOpen &&
        !isLanguageDialogOpen &&
        !isClockDialogOpen &&
        !isFontDialogOpen &&
        !isAlphabetDialogOpen &&
        !isIndicatorColorsDialogOpen &&
        !isBatteryQuickDialogOpen &&
        !isSignalQuickDialogOpen &&
        !isIconStyleDialogOpen &&
        !isWallpaperDialogOpen &&
        uiState.wallpaperCropSession == null &&
        !isAboutDialogOpen &&
        !isDonateDialogOpen &&
        uiState.otherLauncherChoices == null
    if (showSettingsHub) {
        SettingsHubDialog(
            currentLanguage = uiState.currentLanguage,
            onOpenLanguage = { isLanguageDialogOpen = true },
            onOpenFontSettings = { isFontDialogOpen = true },
            onOpenClockSettings = { isClockDialogOpen = true },
            onOpenAlphabetSettings = { isAlphabetDialogOpen = true },
            onOpenIndicators = { isIndicatorColorsDialogOpen = true },
            onOpenIconStyle = { isIconStyleDialogOpen = true },
            onOpenWallpaper = { isWallpaperDialogOpen = true },
            onSwitchLauncher = {
                isSettingsHubOpen = false
                clearSearchFocus()
                onRequestSwitchToOtherLauncher()
            },
            onOpenAbout = { isAboutDialogOpen = true },
            onDismiss = { isSettingsHubOpen = false },
        )
    }

    val otherLauncherChoices = uiState.otherLauncherChoices
    if (otherLauncherChoices != null) {
        OtherLauncherChoiceDialog(
            launchers = otherLauncherChoices,
            onSelectLauncher = onSelectOtherLauncher,
            onDismiss = onDismissOtherLauncherDialog,
        )
    }

    if (isLanguageDialogOpen) {
        LanguageSelectionDialog(
            selectedLanguage = uiState.currentLanguage,
            onSelectLanguage = { selected ->
                isLanguageDialogOpen = false
                onSelectLanguage(selected)
            },
            onDismiss = { isLanguageDialogOpen = false },
        )
    }

    if (isAboutDialogOpen && !isManualGesturesHintOpen && !isDonateDialogOpen) {
        AboutVoidHomeDialog(
            onShowGesturesHint = { isManualGesturesHintOpen = true },
            onOpenDonate = { isDonateDialogOpen = true },
            onDismiss = { isAboutDialogOpen = false },
        )
    }

    if (isDonateDialogOpen) {
        DonateDialog(
            onDismiss = { isDonateDialogOpen = false },
        )
    }

    if (isManualGesturesHintOpen) {
        Dialog(
            onDismissRequest = { isManualGesturesHintOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            GesturesHintCard(
                onDismiss = { isManualGesturesHintOpen = false },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LauncherHomeContent(
    uiState: LauncherUiState,
    activeStreams: DeviceStatusStreams,
    listState: LazyListState,
    selectedBucketState: State<Char?>,
    textMeasurer: TextMeasurer,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap?,
    getCachedAppColor: (InstalledApp) -> Color? = { null },
    systemBarsPadding: PaddingValues,
    isTemplatePreview: Boolean,
    batteryPreviewPercentState: State<Int?> = remember { mutableStateOf(null) },
    wifiPreviewPercentState: State<Int?> = remember { mutableStateOf(null) },
    mobilePreviewPercentState: State<Int?> = remember { mutableStateOf(null) },
    onAppClick: (InstalledApp) -> Unit = {},
    onAppLongClick: (InstalledApp) -> Unit = {},
    onBucketSelected: (Char) -> Unit = {},
    onDismissPopup: () -> Unit = {},
    onLongClickClock: () -> Unit = {},
    onLongClickBatteryRing: () -> Unit = {},
    onLongClickSignal: () -> Unit = {},
    onOpenSettingsHub: () -> Unit = {},
    onTapHomeEmptySpace: () -> Unit = {},
    onLongPressHomeEmptySpace: () -> Unit = {},
    onLongClickWeather: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onClearSearch: () -> Unit = {},
    onExitSearch: () -> Unit = onClearSearch,
    onSearchAction: () -> Unit = {},
    isImeVisible: Boolean = false,
    isSearchFocused: Boolean = false,
    isPopupAutoHidePaused: Boolean = false,
    resetOverlaySignal: Int = 0,
    onSearchFocusChanged: (Boolean) -> Unit = {},
    onHomeAppLimitChanged: (Int) -> Unit = {},
    canPullToSwitchLauncher: Boolean = false,
    pullOffsetPx: Animatable<Float, AnimationVector1D>? = null,
    untranslatedRootCoords: LayoutCoordinates? = null,
    onRequestSwitchToOtherLauncher: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tagPrefix = if (isTemplatePreview) "crop_template_" else ""
    val interactive = !isTemplatePreview
    val hasSearchQuery = !isTemplatePreview && uiState.searchQuery.isNotBlank()
    val isSearchActive = !isTemplatePreview && (isSearchFocused || uiState.searchQuery.isNotEmpty())
    val isWeatherVisible = isTemplatePreview || (!isImeVisible && !isSearchActive)
    val isSearching = hasSearchQuery
    val isLoading = !isTemplatePreview && uiState.isLoading
    val showAlphabetRail = !isLoading && !isSearchActive && uiState.indexData.railSymbols.isNotEmpty()
    val fontOption = uiState.fontSettings.fontOption
    val fontFamily = fontOption.fontFamily
    val fontColor = uiState.fontSettings.fontColor
    val textRenderSpec = rememberLauncherTextRenderSpec(
        textStyle = uiState.fontSettings.textStyle,
        strength = uiState.fontSettings.textStyleStrength,
        fontColor = fontColor,
    )
    val secondaryFontColor = remember(fontColor) {
        if (fontColor == PureWhite) SoftWhite else fontColor.copy(alpha = 0.90f)
    }
    val mutedFontColor = remember(fontColor) {
        if (fontColor == PureWhite) MutedSilver else fontColor.copy(alpha = 0.72f)
    }

    var maxNameWidthDp by remember { mutableStateOf(260.dp) }
    val densityForWidth = LocalDensity.current
    val currentIsSearching by rememberUpdatedState(isSearchActive)
    val currentOnExitSearch by rememberUpdatedState(onExitSearch)
    val currentOnHomeAppLimitChanged by rememberUpdatedState(onHomeAppLimitChanged)
    val searchExpandProgress by if (interactive) {
        animateFloatAsState(
            targetValue = if (isSearchActive) 1f else 0f,
            animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
            label = "search_expand_progress",
        )
    } else {
        rememberUpdatedState(0f)
    }
    val homeRevealAlpha = if (interactive) (1f - searchExpandProgress).coerceIn(0f, 1f) else 1f
    val rawImeBottomPx = if (interactive) WindowInsets.ime.getBottom(densityForWidth) else 0
    var imeAtExitStartPx by remember { mutableIntStateOf(0) }
    if (isSearchActive) {
        if (imeAtExitStartPx != rawImeBottomPx) {
            imeAtExitStartPx = rawImeBottomPx
        }
    } else if (searchExpandProgress <= 0.001f && imeAtExitStartPx != 0) {
        imeAtExitStartPx = 0
    }
    val bottomBarLiftPx = when {
        !interactive -> 0f
        isSearchActive -> rawImeBottomPx.toFloat()
        searchExpandProgress > 0.001f -> minOf(rawImeBottomPx, imeAtExitStartPx) * searchExpandProgress
        else -> 0f
    }
    val searchImeBottomDp = with(densityForWidth) {
        if (interactive && isSearchActive) rawImeBottomPx.toDp() else 0.dp
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (interactive) {
                    Modifier.pointerInput(interactive) {
                        detectTapGestures(
                            onTap = {
                                if (currentIsSearching) {
                                    currentOnExitSearch()
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                },
            )
            .padding(systemBarsPadding)
            .onSizeChanged { size ->
                if (size.width > 0) {
                    val widthDp = with(densityForWidth) { size.width.toDp() }
                    maxNameWidthDp = (widthDp - 80.dp).coerceAtLeast(180.dp)
                }
                if (interactive && size.height > 0) {
                    val contentHeightDp = with(densityForWidth) { size.height.toDp().value }
                    val availableListHeightDp = contentHeightDp -
                        HOME_TOP_CLUSTER_HEIGHT_DP.value -
                        HOME_BOTTOM_BAR_HEIGHT_DP.value
                    currentOnHomeAppLimitChanged(computeAdaptiveHomeAppLimit(availableListHeightDp))
                }
            },
    ) {
        if (!isSearchActive) {
            // Fixed top cluster height (12 + 134 + 8 = 154.dp below status bar) so elements never shift across fonts
            val indicatorColors = uiState.indicatorColorSettings.activeColors
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = homeRevealAlpha }
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)
                    .height(134.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                TopLeftStatusCluster(
                    streams = activeStreams,
                    clockSettings = uiState.clockSettings,
                    wifiStyle = uiState.indicatorColorSettings.wifiStyle,
                    mobileSignalStyle = uiState.indicatorColorSettings.mobileSignalStyle,
                    wifiPreviewPercentState = wifiPreviewPercentState,
                    mobilePreviewPercentState = mobilePreviewPercentState,
                    paletteColors = indicatorColors,
                    fontOption = fontOption,
                    fontColor = fontColor,
                    secondaryFontColor = secondaryFontColor,
                    textRenderSpec = textRenderSpec,
                    textMeasurer = textMeasurer,
                    interactive = interactive,
                    tagPrefix = tagPrefix,
                    onLongClickClock = onLongClickClock,
                    onLongClickSignal = onLongClickSignal,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                Spacer(modifier = Modifier.width(12.dp))
                BatteryRingSlot(
                    batteryFlow = activeStreams.battery,
                    screenOnFlow = activeStreams.isScreenOn,
                    isScrubbingFlow = activeStreams.isScrubbing,
                    batteryStyle = uiState.indicatorColorSettings.batteryStyle,
                    previewPercentState = batteryPreviewPercentState,
                    paletteColors = indicatorColors,
                    fontFamily = fontFamily,
                    isMonospace = fontOption.isMonospace,
                    fontColor = fontColor,
                    textRenderSpec = textRenderSpec,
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
        }

        // Middle & Bottom-Right app zone: isolate selectedBucketState reads inside sub-composables
        val isPopupVisibleState = remember(selectedBucketState, interactive, isSearchActive) {
            derivedStateOf { interactive && selectedBucketState.value != null && !isSearchActive }
        }
        val popupProgressState = if (interactive && !isSearchActive) {
            animateFloatAsState(
                targetValue = if (isPopupVisibleState.value) 1f else 0f,
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
                label = "niagara_popup_visibility",
            )
        } else {
            rememberUpdatedState(0f)
        }

        var popupInteractionNonce by remember { mutableIntStateOf(0) }
        var isPopupScrolling by remember { mutableStateOf(false) }
        var isPopupListTouched by remember { mutableStateOf(false) }
        val contextForPopupTimeout = LocalContext.current
        val lifecycleStateForPopup by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
        val isScreenActiveForPopup = lifecycleStateForPopup.isAtLeast(Lifecycle.State.RESUMED)
        val currentOnDismissPopup by rememberUpdatedState(onDismissPopup)

        var homeZoneWidthPx by remember { mutableIntStateOf(0) }
        val currentTapHomeEmptySpace by rememberUpdatedState(onTapHomeEmptySpace)
        val currentLongPressHomeEmptySpace by rememberUpdatedState(onLongPressHomeEmptySpace)
        val viewForScrubber = LocalView.current
        val scrubberState = remember { AlphabetScrubberState() }
        SideEffect {
            scrubberState.onScrubbingChanged = if (interactive) {
                { active -> activeStreams.setScrubbing(active) }
            } else {
                null
            }
        }
        DisposableEffect(activeStreams) {
            onDispose { activeStreams.setScrubbing(false) }
        }
        val activeBucketForAutoHide = selectedBucketState.value
        val isPopupVisibleForAutoHide = isPopupVisibleState.value
        val isScrubberTouchingForAutoHide = scrubberState.isTouchingState.value
        LaunchedEffect(
            interactive,
            isPopupVisibleForAutoHide,
            activeBucketForAutoHide,
            isScrubberTouchingForAutoHide,
            isPopupAutoHidePaused,
            isPopupScrolling,
            isPopupListTouched,
            isScreenActiveForPopup,
            popupInteractionNonce,
            resetOverlaySignal,
        ) {
            if (!interactive ||
                !isPopupVisibleForAutoHide ||
                activeBucketForAutoHide == null ||
                isScrubberTouchingForAutoHide ||
                isPopupAutoHidePaused ||
                isPopupScrolling ||
                isPopupListTouched ||
                !isScreenActiveForPopup
            ) {
                return@LaunchedEffect
            }
            val timeoutMs = resolveAlphabetPopupAutoHideTimeoutMs(contextForPopupTimeout)
            delay(timeoutMs)
            currentOnDismissPopup()
        }
        val homeRowBoundsInRoot = remember { HashMap<String, Rect>() }
        val popupRowBoundsInRoot = remember { HashMap<String, Rect>() }
        var middleBoxOriginInRoot by remember { mutableStateOf(Offset.Zero) }
        var emptySpaceCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var railBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
        var coreRailLeftInRoot by remember { mutableFloatStateOf(0f) }
        val currentSymbols by rememberUpdatedState(uiState.indexData.railSymbols)
        val currentShowAlphabetRail by rememberUpdatedState(showAlphabetRail)
        val currentAlphabetVibrationEnabled by rememberUpdatedState(uiState.fontSettings.alphabetVibrationEnabled)
        val currentOnBucketSelected by rememberUpdatedState(onBucketSelected)
        val hapticFeedback = LocalHapticFeedback.current
        val pullScope = rememberCoroutineScope()
        val currentCanPullToSwitchLauncher by rememberUpdatedState(canPullToSwitchLauncher)
        val currentOnRequestSwitchToOtherLauncher by rememberUpdatedState(onRequestSwitchToOtherLauncher)
        val currentUntranslatedRootCoords by rememberUpdatedState(untranslatedRootCoords)
        val deadZoneLeftPx = with(densityForWidth) { DEAD_ZONE_LEFT_DP.toPx() }
        val touchJitterPx = with(densityForWidth) { TOUCH_JITTER_DP.toPx() }
        val pullThresholdPx = with(densityForWidth) { PULL_THRESHOLD_DP.toPx() }
        val holdHysteresisPx = with(densityForWidth) { HOLD_HYSTERESIS_DP.toPx() }
        val maxPullShiftPx = with(densityForWidth) { MAX_PULL_SHIFT_DP.toPx() }
        val currentDeadZoneLeftPx by rememberUpdatedState(deadZoneLeftPx)
        val currentTouchJitterPx by rememberUpdatedState(touchJitterPx)
        val currentPullThresholdPx by rememberUpdatedState(pullThresholdPx)
        val currentHoldHysteresisPx by rememberUpdatedState(holdHysteresisPx)
        val currentMaxPullShiftPx by rememberUpdatedState(maxPullShiftPx)

        LaunchedEffect(interactive, isSearchActive, isPopupVisibleState.value, pullOffsetPx) {
            if (interactive && pullOffsetPx != null && (isSearchActive || isPopupVisibleState.value) &&
                (pullOffsetPx.value != 0f || pullOffsetPx.targetValue != 0f)
            ) {
                pullOffsetPx.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
        }

        // Pre-warm popup label measurements off the critical touch frame so first alphabet press is lag-free
        val popupWarmupBaseStyle = MaterialTheme.typography.titleMedium
        val popupLeadingChromeDp = remember(uiState.homeIconStyle) {
            homeLeadingSlotWidthDp(uiState.homeIconStyle, isPopup = true) +
                homeLeadingSpacerDp(uiState.homeIconStyle, isPopup = true)
        }
        val popupHorizontalPaddingPx = remember(densityForWidth, popupLeadingChromeDp) {
            with(densityForWidth) { 16.dp.roundToPx() * 2 + popupLeadingChromeDp.roundToPx() }
        }
        LaunchedEffect(
            interactive,
            isLoading,
            uiState.allApps,
            uiState.homeIconStyle,
            homeZoneWidthPx,
            popupWarmupBaseStyle,
            popupHorizontalPaddingPx,
        ) {
            if (!interactive || isLoading || uiState.allApps.isEmpty() || homeZoneWidthPx <= 0) {
                return@LaunchedEffect
            }
            val popupMaxTextWidthPx = ((homeZoneWidthPx * 0.75f).toInt() - popupHorizontalPaddingPx)
                .coerceAtLeast(1)
            uiState.allApps.forEachIndexed { idx, app ->
                computeAutoFitTextStyle(
                    text = formatAppDisplayLabel(app.label, uiState.homeIconStyle),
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
                .then(
                    if (interactive) {
                        Modifier.onGloballyPositioned { coords ->
                            if (coords.isAttached) {
                                middleBoxOriginInRoot = coords.positionInRoot()
                                emptySpaceCoords = coords
                            }
                        }
                    } else {
                        Modifier
                    },
                )
                .testTag("${tagPrefix}home_empty_space")
                .then(
                    if (interactive) {
                        Modifier
                            .pointerInput(interactive) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(
                                        requireUnconsumed = false,
                                        pass = PointerEventPass.Initial,
                                    )
                                    val syms = currentSymbols
                                    if (!currentShowAlphabetRail || syms.isEmpty() || railBoundsInRoot == Rect.Zero) {
                                        return@awaitEachGesture
                                    }
                                    val rootPos = Offset(
                                        x = middleBoxOriginInRoot.x + down.position.x,
                                        y = middleBoxOriginInRoot.y + down.position.y,
                                    )
                                    val inRail = rootPos.x in railBoundsInRoot.left..railBoundsInRoot.right &&
                                        rootPos.y in railBoundsInRoot.top..railBoundsInRoot.bottom
                                    if (!inRail) {
                                        return@awaitEachGesture
                                    }
                                    if (rootPos.x < coreRailLeftInRoot) {
                                        val touchesAppRow = if (isPopupVisibleState.value) {
                                            popupRowBoundsInRoot.values.any { it.contains(rootPos) }
                                        } else if (!currentIsSearching) {
                                            homeRowBoundsInRoot.values.any { it.contains(rootPos) }
                                        } else {
                                            false
                                        }
                                        if (touchesAppRow) {
                                            return@awaitEachGesture
                                        }
                                    }
                                    down.consume()
                                    try {
                                        scrubberState.applyPointerY(
                                            rawY = rootPos.y - railBoundsInRoot.top,
                                            symbols = syms,
                                            view = viewForScrubber,
                                            hapticEnabled = currentAlphabetVibrationEnabled,
                                            onSymbolSelected = currentOnBucketSelected,
                                        )
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Initial)
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                                change.consume()
                                                break
                                            }
                                            change.consume()
                                            scrubberState.applyPointerY(
                                                rawY = (middleBoxOriginInRoot.y + change.position.y) - railBoundsInRoot.top,
                                                symbols = currentSymbols,
                                                view = viewForScrubber,
                                                hapticEnabled = currentAlphabetVibrationEnabled,
                                                onSymbolSelected = currentOnBucketSelected,
                                            )
                                        }
                                    } finally {
                                        scrubberState.endTouch()
                                    }
                                }
                            }
                            .pointerInput(interactive) {
                                fun resolveRootPosition(localPos: Offset): Offset {
                                    val root = currentUntranslatedRootCoords
                                    val space = emptySpaceCoords
                                    return if (root != null && space != null && root.isAttached && space.isAttached) {
                                        root.localPositionOf(space, localPos)
                                    } else {
                                        Offset(
                                            x = middleBoxOriginInRoot.x + localPos.x,
                                            y = middleBoxOriginInRoot.y + localPos.y,
                                        )
                                    }
                                }

                                val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis

                                awaitEachGesture {
                                    val down = awaitFirstDown(
                                        requireUnconsumed = true,
                                        pass = PointerEventPass.Main,
                                    )
                                    val downInLayoutRoot = Offset(
                                        x = middleBoxOriginInRoot.x + down.position.x,
                                        y = middleBoxOriginInRoot.y + down.position.y,
                                    )
                                    val inAlphabetDeadZone = currentShowAlphabetRail &&
                                        railBoundsInRoot != Rect.Zero &&
                                        downInLayoutRoot.y in railBoundsInRoot.top..railBoundsInRoot.bottom &&
                                        downInLayoutRoot.x >= (railBoundsInRoot.left - currentDeadZoneLeftPx)
                                    val touchesAppRow = when {
                                        isPopupVisibleState.value ->
                                            popupRowBoundsInRoot.values.any { it.contains(downInLayoutRoot) }
                                        !currentIsSearching ->
                                            homeRowBoundsInRoot.values.any { it.contains(downInLayoutRoot) }
                                        else -> false
                                    }
                                    val canStartWallpaperOrPull = currentCanPullToSwitchLauncher &&
                                        !isPopupVisibleState.value &&
                                        !currentIsSearching &&
                                        !inAlphabetDeadZone &&
                                        !touchesAppRow

                                    val startScreenPos = resolveRootPosition(down.position)
                                    val startScreenX = startScreenPos.x
                                    val startScreenY = startScreenPos.y
                                    val downTimeMs = down.uptimeMillis
                                    var lastTimeMs = downTimeMs
                                    var enteredPull = false
                                    var initialPullDy = 0f
                                    var longPressHandled = false
                                    var finishedInitialWait = false

                                    while (!enteredPull && !longPressHandled && !finishedInitialWait) {
                                        val elapsedMs = (lastTimeMs - downTimeMs).coerceAtLeast(0L)
                                        val remainingMs = longPressTimeoutMs - elapsedMs
                                        if (remainingMs <= 0L) {
                                            if (canStartWallpaperOrPull &&
                                                currentCanPullToSwitchLauncher &&
                                                !isPopupVisibleState.value &&
                                                !currentIsSearching
                                            ) {
                                                longPressHandled = true
                                                currentLongPressHomeEmptySpace()
                                            } else {
                                                finishedInitialWait = true
                                            }
                                            break
                                        }
                                        val event = withTimeoutOrNull(remainingMs) {
                                            awaitPointerEvent(PointerEventPass.Main)
                                        }
                                        if (event == null) {
                                            if (canStartWallpaperOrPull &&
                                                currentCanPullToSwitchLauncher &&
                                                !isPopupVisibleState.value &&
                                                !currentIsSearching
                                            ) {
                                                longPressHandled = true
                                                currentLongPressHomeEmptySpace()
                                            } else {
                                                finishedInitialWait = true
                                            }
                                            break
                                        }
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                        if (change == null) {
                                            finishedInitialWait = true
                                            break
                                        }
                                        lastTimeMs = change.uptimeMillis
                                        if (change.isConsumed) {
                                            finishedInitialWait = true
                                            break
                                        }
                                        if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                            change.consume()
                                            when {
                                                currentIsSearching -> currentOnExitSearch()
                                                !isPopupVisibleState.value -> currentTapHomeEmptySpace()
                                            }
                                            finishedInitialWait = true
                                            break
                                        }
                                        if (event.changes.count { it.pressed } > 1) {
                                            finishedInitialWait = true
                                            break
                                        }
                                        val currRootPos = resolveRootPosition(change.position)
                                        val dx = currRootPos.x - startScreenX
                                        val dy = currRootPos.y - startScreenY
                                        if (hypot(dx, dy) > currentTouchJitterPx) {
                                            if (pullOffsetPx != null &&
                                                canStartWallpaperOrPull &&
                                                currentCanPullToSwitchLauncher &&
                                                !isPopupVisibleState.value &&
                                                !currentIsSearching &&
                                                dy > 0f &&
                                                dy > abs(dx)
                                            ) {
                                                change.consume()
                                                initialPullDy = dy
                                                enteredPull = true
                                            } else {
                                                finishedInitialWait = true
                                            }
                                        }
                                    }

                                    if (enteredPull && pullOffsetPx != null) {
                                        var holdJob: Job? = null
                                        var triggered = false

                                        fun launchSpringReset() {
                                            pullScope.launch {
                                                pullOffsetPx.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                        stiffness = Spring.StiffnessMediumLow,
                                                    ),
                                                )
                                            }
                                        }

                                        fun applyPullDy(dy: Float) {
                                            val clampedShift = (dy.coerceAtLeast(0f) * PULL_RESISTANCE)
                                                .coerceIn(0f, currentMaxPullShiftPx)
                                            pullScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                pullOffsetPx.snapTo(clampedShift)
                                            }
                                            val cancelThresholdPx =
                                                (currentPullThresholdPx - currentHoldHysteresisPx).coerceAtLeast(0f)
                                            if (holdJob == null) {
                                                if (dy >= currentPullThresholdPx) {
                                                    holdJob = pullScope.launch {
                                                        delay(HOLD_AT_THRESHOLD_MS)
                                                        if (!triggered &&
                                                            currentCanPullToSwitchLauncher &&
                                                            !isPopupVisibleState.value &&
                                                            !currentIsSearching
                                                        ) {
                                                            triggered = true
                                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            currentOnRequestSwitchToOtherLauncher()
                                                            launchSpringReset()
                                                        }
                                                    }
                                                }
                                            } else if (dy < cancelThresholdPx) {
                                                holdJob?.cancel()
                                                holdJob = null
                                            }
                                        }

                                        try {
                                            applyPullDy(initialPullDy)
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Main)
                                                if (!triggered && (
                                                        !currentCanPullToSwitchLauncher ||
                                                            isPopupVisibleState.value ||
                                                            currentIsSearching
                                                        )
                                                ) {
                                                    break
                                                }
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                    ?: event.changes.firstOrNull()
                                                    ?: break
                                                if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                                    change.consume()
                                                    break
                                                }
                                                if (event.changes.count { it.pressed } > 1) {
                                                    break
                                                }
                                                change.consume()
                                                if (!triggered) {
                                                    val currRootPos = resolveRootPosition(change.position)
                                                    val dy = currRootPos.y - startScreenY
                                                    applyPullDy(dy)
                                                }
                                            }
                                        } finally {
                                            holdJob?.cancel()
                                            holdJob = null
                                            val alreadyResettingToZero =
                                                pullOffsetPx.isRunning && pullOffsetPx.targetValue == 0f
                                            if (!alreadyResettingToZero &&
                                                (pullOffsetPx.value != 0f || pullOffsetPx.targetValue != 0f)
                                            ) {
                                                launchSpringReset()
                                            }
                                        }
                                    }
                                }
                            }
                    } else {
                        Modifier
                    },
                ),
        ) {
            val isHomeFullyHidden by remember(popupProgressState) {
                derivedStateOf { popupProgressState.value >= 0.999f }
            }
            val showHomeLayer = !interactive || isSearchActive || !isPopupVisibleState.value || !isHomeFullyHidden

            if (showHomeLayer) {
                val listEndPadding = if (showAlphabetRail) 70.dp else 24.dp

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (interactive && !isSearchActive) {
                                val p = popupProgressState.value
                                alpha = ((1f - p * 1.25f).coerceIn(0f, 1f)) * homeRevealAlpha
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

                        isSearchActive -> {
                            if (hasSearchQuery) {
                                if (uiState.filteredApps.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(
                                                start = 24.dp,
                                                end = 24.dp,
                                                top = 16.dp,
                                                bottom = 16.dp + searchImeBottomDp,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        LauncherStyledText(
                                            text = stringResource(
                                                R.string.no_apps_found,
                                                uiState.searchQuery.trim(),
                                            ),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = mutedFontColor,
                                            textRenderSpec = textRenderSpec,
                                            textAlign = TextAlign.Center,
                                            contentAlignment = Alignment.Center,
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
                                            .clipToBounds()
                                            .testTag("search_results_list"),
                                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        contentPadding = PaddingValues(
                                            top = 20.dp,
                                            bottom = 16.dp + searchImeBottomDp,
                                            start = 24.dp,
                                            end = 24.dp,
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
                                                textRenderSpec = textRenderSpec,
                                                onLaunch = onAppClick,
                                                onLongClick = onAppLongClick,
                                                testTagPrefix = "search_item_",
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        uiState.pinnedAppsForOrdering.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 48.dp, end = listEndPadding, bottom = 16.dp),
                                contentAlignment = Alignment.BottomEnd,
                            ) {
                                LauncherStyledText(
                                    text = stringResource(R.string.empty_home_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = mutedFontColor,
                                    textRenderSpec = textRenderSpec,
                                    textAlign = TextAlign.End,
                                    contentAlignment = Alignment.BottomEnd,
                                    modifier = Modifier.testTag("${tagPrefix}empty_home_hint"),
                                )
                            }
                        }

                        else -> {
                            // 20dp right margin + 38dp alphabet scroller touch zone + 8dp clearance = 66dp
                            val freeAreaEndPadding = if (showAlphabetRail) 66.dp else 20.dp
                            val homeLeadingChromeDp = remember(uiState.homeIconStyle) {
                                8.dp +
                                    homeLeadingSlotWidthDp(uiState.homeIconStyle, isPopup = false) +
                                    homeLeadingSpacerDp(uiState.homeIconStyle, isPopup = false)
                            }
                            val rowChromePx = remember(densityForWidth, homeLeadingChromeDp) {
                                with(densityForWidth) { homeLeadingChromeDp.roundToPx() }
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
                                    userScrollEnabled = false,
                                    verticalArrangement = Arrangement.Bottom,
                                    horizontalAlignment = Alignment.Start,
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .wrapContentWidth()
                                        .testTag("${tagPrefix}home_app_list"),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                ) {
                                    itemsIndexed(
                                        items = uiState.homeApps,
                                        key = { _, it -> it.componentKey },
                                        contentType = { _, _ -> "home_app_row" },
                                    ) { index, app ->
                                        HomeAppRow(
                                            app = app,
                                            itemIndex = index,
                                            homeIconStyle = uiState.homeIconStyle,
                                            iconsReadyRevision = uiState.iconsReadyRevision,
                                            fontColor = fontColor,
                                            textRenderSpec = textRenderSpec,
                                            getCachedAppIcon = getCachedAppIcon,
                                            getCachedAppColor = getCachedAppColor,
                                            maxTextWidthPx = maxTextWidthPx,
                                            maxTextHeightPx = maxRowTextHeightPx,
                                            maxTextWidthDp = maxTextWidthDp,
                                            textMeasurer = textMeasurer,
                                            interactive = interactive,
                                            tagPrefix = tagPrefix,
                                            rowBoundsMap = if (interactive) homeRowBoundsInRoot else null,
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

            if (interactive && !isSearchActive) {
                val popupMaxTextWidthPx = remember(homeZoneWidthPx, popupHorizontalPaddingPx) {
                    if (homeZoneWidthPx > 0) {
                        ((homeZoneWidthPx * 0.75f).toInt() - popupHorizontalPaddingPx).coerceAtLeast(1)
                    } else {
                        0
                    }
                }
                NiagaraPopupOverlay(
                    selectedBucketState = selectedBucketState,
                    isPopupVisibleState = isPopupVisibleState,
                    popupProgressState = popupProgressState,
                    indexData = uiState.indexData,
                    homeIconStyle = uiState.homeIconStyle,
                    iconsReadyRevision = uiState.iconsReadyRevision,
                    fontFamily = fontFamily,
                    fontColor = fontColor,
                    textRenderSpec = textRenderSpec,
                    maxTextWidthPx = popupMaxTextWidthPx,
                    textMeasurer = textMeasurer,
                    getCachedAppIcon = getCachedAppIcon,
                    getCachedAppColor = getCachedAppColor,
                    rowBoundsMap = popupRowBoundsInRoot,
                    onPopupInteraction = { popupInteractionNonce += 1 },
                    onPopupScrollStateChanged = { scrolling -> isPopupScrolling = scrolling },
                    onPopupTouchChanged = { touched -> isPopupListTouched = touched },
                    onDismissPopup = onDismissPopup,
                    onLaunchApp = onAppClick,
                    onLongClickApp = onAppLongClick,
                )
            }

            if (showAlphabetRail) {
                NiagaraAlphabetScroller(
                    symbols = uiState.indexData.railSymbols,
                    fontFamily = fontFamily,
                    fontColor = fontColor,
                    secondaryFontColor = secondaryFontColor,
                    textRenderSpec = textRenderSpec,
                    requestedTextSizeSp = uiState.fontSettings.alphabetTextSizeSp,
                    touchWidthDp = uiState.fontSettings.alphabetTouchWidthDp,
                    textMeasurer = textMeasurer,
                    scrubberState = scrubberState,
                    interactive = interactive,
                    onRailBoundsChanged = { bounds, coreLeft ->
                        if (railBoundsInRoot != bounds) {
                            railBoundsInRoot = bounds
                        }
                        if (coreRailLeftInRoot != coreLeft) {
                            coreRailLeftInRoot = coreLeft
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .graphicsLayer { alpha = homeRevealAlpha }
                        .padding(end = 20.dp)
                        .testTag("${tagPrefix}alphabet_rail"),
                )
            }
        }

        // Fixed bottom bar height (6 + 48 + 12 = 66.dp above nav bar) invariant across fonts
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationY = -bottomBarLiftPx }
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
        ) {
            val gearSlotWidth = 4.dp + 48.dp + 4.dp
            val minSearchWidth = 120.dp.coerceAtMost(maxWidth * 0.44f)
            val maxWeatherWidth = (maxWidth - gearSlotWidth - minSearchWidth).coerceAtLeast(96.dp)
            val barHeightPx = with(densityForWidth) { 48.dp.roundToPx() }
            val minSearchWidthPx = with(densityForWidth) { minSearchWidth.roundToPx() }

            Layout(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                content = {
                    if (!isSearchActive) {
                        Row(
                            modifier = Modifier.graphicsLayer {
                                alpha = homeRevealAlpha
                                translationX = -10.dp.toPx() * searchExpandProgress
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BottomLeftDateAndWeather(
                                dateTextFlow = activeStreams.dateText,
                                weatherState = uiState.weatherState,
                                textColor = secondaryFontColor,
                                textRenderSpec = textRenderSpec,
                                textMeasurer = textMeasurer,
                                interactive = interactive,
                                showWeather = isWeatherVisible,
                                tagPrefix = tagPrefix,
                                onLongClickWeather = onLongClickWeather,
                                modifier = Modifier.widthIn(max = maxWeatherWidth),
                            )

                            Spacer(modifier = Modifier.width(4.dp))

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (interactive) {
                                            Modifier.combinedClickable(
                                                onClick = {},
                                                onLongClick = onOpenSettingsHub,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .testTag("${tagPrefix}settings_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.settings_button_description),
                                    tint = fontColor.copy(alpha = 0.5f),
                                    modifier = Modifier.size(24.dp),
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))
                        }
                    }

                    key("launcher_search_bar") {
                        MinimalSearchBar(
                            query = if (interactive) uiState.searchQuery else "",
                            isSearchActive = isSearchActive,
                            fontColor = fontColor,
                            textRenderSpec = textRenderSpec,
                            textMeasurer = textMeasurer,
                            interactive = interactive,
                            tagPrefix = tagPrefix,
                            onQueryChange = onSearchQueryChange,
                            onCloseSearch = onExitSearch,
                            onSearchAction = onSearchAction,
                            onFocusChanged = onSearchFocusChanged,
                            modifier = Modifier.height(48.dp),
                        )
                    }
                },
            ) { measurables, constraints ->
                val maxBarW = constraints.maxWidth.coerceAtLeast(1)
                val barH = barHeightPx.coerceIn(constraints.minHeight, constraints.maxHeight)
                val fixedHeightConstraints = Constraints.fixedHeight(barH)

                val leftPlaceable = if (measurables.size > 1) {
                    val maxLeftW = (maxBarW - minSearchWidthPx).coerceAtLeast(0)
                    measurables[0].measure(
                        fixedHeightConstraints.copy(minWidth = 0, maxWidth = maxLeftW),
                    )
                } else {
                    null
                }
                val searchMeasurable = measurables.last()
                val leftW = leftPlaceable?.width ?: 0
                val searchX = if (isSearchActive || leftW == 0) {
                    0
                } else {
                    (leftW * (1f - searchExpandProgress)).roundToInt().coerceIn(0, leftW)
                }
                val searchW = (maxBarW - searchX).coerceAtLeast(1)
                val searchPlaceable = searchMeasurable.measure(
                    Constraints.fixed(width = searchW, height = barH),
                )

                layout(maxBarW, barH) {
                    leftPlaceable?.placeRelative(
                        x = 0,
                        y = ((barH - leftPlaceable.height) / 2f).roundToInt(),
                    )
                    searchPlaceable.placeRelative(
                        x = searchX,
                        y = ((barH - searchPlaceable.height) / 2f).roundToInt(),
                    )
                }
            }
        }
    }
}

internal class RailLayoutMetrics {
    var maxHeightPx: Float = 1f
    var railHeightPx: Float = 1f
    var railTopOffsetPx: Float = 0f
    var slotHeightPx: Float = 1f
}

internal const val ALPHABET_HAPTIC_MIN_INTERVAL_MS = 45L
internal const val ALPHABET_POPUP_AUTO_HIDE_MS = 10_000L

internal fun resolveAlphabetPopupAutoHideTimeoutMs(
    context: Context,
    baseTimeoutMs: Long = ALPHABET_POPUP_AUTO_HIDE_MS,
    sdkInt: Int = Build.VERSION.SDK_INT,
): Long {
    if (sdkInt < Build.VERSION_CODES.Q) {
        return baseTimeoutMs
    }
    val accessibilityManager =
        context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return baseTimeoutMs
    val recommended = Api29AccessibilityTimeoutHelper.getRecommendedTimeoutMillis(
        accessibilityManager = accessibilityManager,
        originalTimeoutMs = baseTimeoutMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        uiContentFlags = AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS,
    )
    return if (recommended > 0) recommended.toLong() else baseTimeoutMs
}

@RequiresApi(Build.VERSION_CODES.Q)
private object Api29AccessibilityTimeoutHelper {
    fun getRecommendedTimeoutMillis(
        accessibilityManager: AccessibilityManager,
        originalTimeoutMs: Int,
        uiContentFlags: Int,
    ): Int {
        return accessibilityManager.getRecommendedTimeoutMillis(originalTimeoutMs, uiContentFlags)
    }
}

internal fun alphabetScrubHapticConstant(sdkInt: Int = Build.VERSION.SDK_INT): Int {
    return if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
}

internal class AlphabetScrubberState(
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val sdkInt: Int = Build.VERSION.SDK_INT,
) {
    val isTouchingState = mutableStateOf(false)
    val fingerYState = mutableFloatStateOf(0f)
    val activeIndexState = mutableIntStateOf(-1)
    val metrics = RailLayoutMetrics()
    var onScrubbingChanged: ((Boolean) -> Unit)? = null
    private var lastHapticTimeMs: Long = Long.MIN_VALUE

    fun applyPointerY(
        rawY: Float,
        symbols: StableList<Char>,
        view: android.view.View,
        hapticEnabled: Boolean = true,
        onSymbolSelected: (Char) -> Unit,
    ) {
        if (symbols.isEmpty()) return
        val maxH = metrics.maxHeightPx.coerceAtLeast(1f)
        val y = rawY.coerceIn(0f, maxH)
        if (fingerYState.floatValue != y) {
            fingerYState.floatValue = y
        }
        if (!isTouchingState.value) {
            isTouchingState.value = true
            onScrubbingChanged?.invoke(true)
        }
        val relY = (y - metrics.railTopOffsetPx)
            .coerceIn(0f, (metrics.railHeightPx - 0.01f).coerceAtLeast(0f))
        val newIndex = ((relY / metrics.railHeightPx.coerceAtLeast(1f)) * symbols.size)
            .toInt()
            .coerceIn(0, symbols.lastIndex)
        if (newIndex != activeIndexState.intValue) {
            activeIndexState.intValue = newIndex
            if (hapticEnabled) {
                val now = nowMs()
                if (lastHapticTimeMs == Long.MIN_VALUE || now - lastHapticTimeMs >= ALPHABET_HAPTIC_MIN_INTERVAL_MS) {
                    lastHapticTimeMs = now
                    view.performHapticFeedback(alphabetScrubHapticConstant(sdkInt))
                }
            }
            onSymbolSelected(symbols[newIndex])
        }
    }

    fun endTouch() {
        val wasTouching = isTouchingState.value
        isTouchingState.value = false
        activeIndexState.intValue = -1
        if (wasTouching) {
            onScrubbingChanged?.invoke(false)
        }
    }
}

internal val AlphabetRailTextSizeSpKey =
    SemanticsPropertyKey<Float>("AlphabetRailTextSizeSp")
internal val AlphabetRailTouchWidthDpKey =
    SemanticsPropertyKey<Float>("AlphabetRailTouchWidthDp")
internal val AlphabetRailHasOutlineKey =
    SemanticsPropertyKey<Boolean>("AlphabetRailHasOutline")
internal val AlphabetRailOutlineWidthPxKey =
    SemanticsPropertyKey<Float>("AlphabetRailOutlineWidthPx")
internal val AlphabetRailInactiveFillAlphaKey =
    SemanticsPropertyKey<Float>("AlphabetRailInactiveFillAlpha")
internal val AlphabetBadgeHasOutlineKey =
    SemanticsPropertyKey<Boolean>("AlphabetBadgeHasOutline")
internal val AlphabetBadgeOutlineWidthPxKey =
    SemanticsPropertyKey<Float>("AlphabetBadgeOutlineWidthPx")

internal class RailGlyphLayoutsCache(
    val normalFontSizeSp: Float,
    val hasOutline: Boolean,
    val glyphOutlineWidthPx: Float,
    val badgeOutlineWidthPx: Float,
    val inactiveFillAlpha: Float,
    val normalLayouts: Array<TextLayoutResult>,
    val activeLayouts: Array<TextLayoutResult>,
    val badgeLayouts: Array<TextLayoutResult>,
    val badgeTopLefts: Array<Offset>,
    val normalOutlineLayouts: Array<TextLayoutResult>? = null,
    val activeOutlineLayouts: Array<TextLayoutResult>? = null,
    val badgeOutlineLayouts: Array<TextLayoutResult>? = null,
)

internal fun buildRailGlyphLayoutsCache(
    symbols: List<Char>,
    effectiveTextSizeSp: Float,
    fontFamily: FontFamily,
    resolvedBadgeTypeface: android.graphics.Typeface?,
    activeSymbolColor: Color,
    inactiveSymbolColor: Color,
    textRenderSpec: LauncherTextRenderSpec,
    density: Density,
    badgeSizePx: Float,
    textMeasurer: TextMeasurer,
): RailGlyphLayoutsCache {
    val glyphTier = textRenderSpec.tierForFontSizeSp(effectiveTextSizeSp)
    val badgeTier = textRenderSpec.tierForFontSizeSp(19f)
    val normalStyle = TextStyle(
        fontFamily = fontFamily,
        fontSize = effectiveTextSizeSp.sp,
        lineHeight = (effectiveTextSizeSp * 1.05f).sp,
        fontWeight = FontWeight.Normal,
        color = inactiveSymbolColor,
        shadow = glyphTier.shadow,
    )
    val activeStyle = TextStyle(
        fontFamily = fontFamily,
        fontSize = effectiveTextSizeSp.sp,
        lineHeight = (effectiveTextSizeSp * 1.05f).sp,
        fontWeight = FontWeight.Bold,
        color = activeSymbolColor,
        shadow = glyphTier.shadow,
    )
    val badgeStyle = TextStyle(
        fontFamily = fontFamily,
        fontSize = 19.sp,
        fontWeight = FontWeight.Normal,
        color = activeSymbolColor,
        shadow = badgeTier.shadow,
    )
    val normalLayouts = Array(symbols.size) { index ->
        textMeasurer.measure(
            text = symbols[index].toString(),
            style = normalStyle,
            maxLines = 1,
            softWrap = false,
            skipCache = true,
        )
    }
    val activeLayouts = Array(symbols.size) { index ->
        textMeasurer.measure(
            text = symbols[index].toString(),
            style = activeStyle,
            maxLines = 1,
            softWrap = false,
            skipCache = true,
        )
    }
    val badgeLayouts = Array(symbols.size) { index ->
        textMeasurer.measure(
            text = symbols[index].toString(),
            style = badgeStyle,
            maxLines = 1,
            softWrap = false,
            skipCache = true,
        )
    }
    val inkPaint = android.text.TextPaint().apply {
        textSize = with(density) { 19.sp.toPx() }
        typeface = resolvedBadgeTypeface
        isAntiAlias = true
    }
    val inkBounds = android.graphics.Rect()
    val badgeTopLefts = Array(symbols.size) { index ->
        val layout = badgeLayouts[index]
        val symbolText = symbols[index].toString()
        inkPaint.getTextBounds(symbolText, 0, symbolText.length, inkBounds)
        val x = if (!inkBounds.isEmpty && resolvedBadgeTypeface != null) {
            val inkCenterRelX = layout.getLineLeft(0) + (inkBounds.left + inkBounds.right) * 0.5f
            badgeSizePx * 0.5f - inkCenterRelX
        } else {
            (badgeSizePx - layout.size.width) * 0.5f
        }
        val y = if (!inkBounds.isEmpty && resolvedBadgeTypeface != null) {
            val inkCenterRelY = layout.firstBaseline + (inkBounds.top + inkBounds.bottom) * 0.5f
            badgeSizePx * 0.5f - inkCenterRelY
        } else {
            (badgeSizePx - layout.size.height) * 0.5f
        }
        Offset(x = x, y = y)
    }
    val glyphOutlineStroke = glyphTier.outlineStroke
    val badgeOutlineStroke = badgeTier.outlineStroke
    val railOutlineColor = textRenderSpec.outlineColor
    val normalOutlineLayouts = if (glyphOutlineStroke != null) {
        val outlineStyle = normalStyle.copy(
            color = railOutlineColor,
            shadow = null,
            drawStyle = glyphOutlineStroke,
        )
        Array(symbols.size) { index ->
            textMeasurer.measure(
                text = symbols[index].toString(),
                style = outlineStyle,
                maxLines = 1,
                softWrap = false,
                skipCache = true,
            )
        }
    } else {
        null
    }
    val activeOutlineLayouts = if (glyphOutlineStroke != null) {
        val outlineStyle = activeStyle.copy(
            color = railOutlineColor,
            shadow = null,
            drawStyle = glyphOutlineStroke,
        )
        Array(symbols.size) { index ->
            textMeasurer.measure(
                text = symbols[index].toString(),
                style = outlineStyle,
                maxLines = 1,
                softWrap = false,
                skipCache = true,
            )
        }
    } else {
        null
    }
    val badgeOutlineLayouts = if (badgeOutlineStroke != null) {
        val outlineStyle = badgeStyle.copy(
            color = railOutlineColor,
            shadow = null,
            drawStyle = badgeOutlineStroke,
        )
        Array(symbols.size) { index ->
            textMeasurer.measure(
                text = symbols[index].toString(),
                style = outlineStyle,
                maxLines = 1,
                softWrap = false,
                skipCache = true,
            )
        }
    } else {
        null
    }
    val hasOutline = glyphOutlineStroke != null || badgeOutlineStroke != null
    return RailGlyphLayoutsCache(
        normalFontSizeSp = normalStyle.fontSize.value,
        hasOutline = hasOutline,
        glyphOutlineWidthPx = glyphOutlineStroke?.width ?: 0f,
        badgeOutlineWidthPx = badgeOutlineStroke?.width ?: 0f,
        inactiveFillAlpha = inactiveSymbolColor.alpha,
        normalLayouts = normalLayouts,
        activeLayouts = activeLayouts,
        badgeLayouts = badgeLayouts,
        badgeTopLefts = badgeTopLefts,
        normalOutlineLayouts = normalOutlineLayouts,
        activeOutlineLayouts = activeOutlineLayouts,
        badgeOutlineLayouts = badgeOutlineLayouts,
    )
}

private class RailSlotGeometryCache(
    val slotHeightPx: Float,
    val railHeightPx: Float,
    val railTopOffsetPx: Float,
    val letterColumnWidthPx: Float,
    val slotCenterYs: FloatArray,
)

@Composable
private fun NiagaraAlphabetScroller(
    symbols: StableList<Char>,
    fontFamily: FontFamily,
    fontColor: Color,
    secondaryFontColor: Color,
    requestedTextSizeSp: Float,
    touchWidthDp: Float,
    textMeasurer: TextMeasurer,
    scrubberState: AlphabetScrubberState,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    interactive: Boolean = true,
    onRailBoundsChanged: (Rect, Float) -> Unit = { _, _ -> },
) {
    val density = LocalDensity.current
    val description = stringResource(R.string.alphabet_index_description)

    val isTouchingState = scrubberState.isTouchingState
    val fingerYState = scrubberState.fingerYState
    val activeIndexState = scrubberState.activeIndexState
    val metrics = scrubberState.metrics

    var boxHeightPx by remember { mutableFloatStateOf(0f) }

    val clampedRequestedSp = requestedTextSizeSp.coerceIn(MIN_ALPHABET_TEXT_SIZE_SP, MAX_ALPHABET_TEXT_SIZE_SP)
    val effectiveTouchWidthDp = touchWidthDp.coerceIn(MIN_ALPHABET_TOUCH_WIDTH_DP, MAX_ALPHABET_TOUCH_WIDTH_DP).dp
    val desiredMaxSlotDp = maxOf(24f, clampedRequestedSp * 1.45f)
    val maxSlotPx = with(density) { desiredMaxSlotDp.dp.toPx() }
    val safeCount = symbols.size.coerceAtLeast(1)
    val computedSlotPx = if (boxHeightPx > 0f) {
        (boxHeightPx / safeCount).coerceAtMost(maxSlotPx)
    } else {
        0f
    }
    val computedRailPx = computedSlotPx * safeCount
    val railTopOffsetPx = ((boxHeightPx - computedRailPx) / 2f).coerceAtLeast(0f)
    val maxSlotTextSp = if (computedSlotPx > 0f) {
        with(density) { (computedSlotPx * 0.82f).toSp().value }
    } else {
        clampedRequestedSp
    }
    val effectiveTextSizeSp = clampedRequestedSp.coerceAtMost(maxSlotTextSp).coerceAtLeast(6f)
    val letterColumnWidthPx = with(density) {
        maxOf(DEFAULT_ALPHABET_TOUCH_WIDTH_DP, effectiveTextSizeSp * 1.45f).dp.toPx()
    }

    if (boxHeightPx > 0f) {
        metrics.maxHeightPx = boxHeightPx
        metrics.slotHeightPx = computedSlotPx
        metrics.railHeightPx = computedRailPx.coerceAtLeast(1f)
        metrics.railTopOffsetPx = railTopOffsetPx
    }

    val bendProgressState: State<Float> = animateFloatAsState(
        targetValue = if (isTouchingState.value) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "niagara_arc_bend",
    )

    val arcRadiusPx = remember(density) { with(density) { 128.dp.toPx() } }
    val maxLeftShiftPx = remember(density) { with(density) { 78.dp.toPx() } }
    val badgeLeftShiftPx = remember(density) { with(density) { 118.dp.toPx() } }
    val coreTouchWidthPx = remember(density) { with(density) { DEFAULT_ALPHABET_TOUCH_WIDTH_DP.dp.toPx() } }
    val dotOffsetFromRightPx = remember(density) { with(density) { (DEFAULT_ALPHABET_TOUCH_WIDTH_DP * 0.45f).dp.toPx() } }
    val dotRadiusPx = remember(density) { with(density) { 6.5.dp.toPx() } }
    val dotHaloRadiusPx = remember(density) { with(density) { 12.dp.toPx() } }
    val badgeSizePx = remember(density) { with(density) { 42.dp.toPx() } }
    val dotHaloColor = remember { PureWhite.copy(alpha = 0.24f) }
    val isOutlineStyle = textRenderSpec.style == LauncherTextStyle.OUTLINE
    val inactiveSymbolColor = remember(secondaryFontColor, isOutlineStyle) {
        if (isOutlineStyle) {
            secondaryFontColor.copy(alpha = 1f)
        } else {
            secondaryFontColor.copy(alpha = 0.85f)
        }
    }
    val activeSymbolColor = remember(fontColor, isOutlineStyle) {
        if (isOutlineStyle) fontColor.copy(alpha = 1f) else fontColor
    }
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val badgeTypefaceState = remember(fontFamilyResolver, fontFamily) {
        fontFamilyResolver.resolve(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
        )
    }
    val resolvedBadgeTypeface = badgeTypefaceState.value as? android.graphics.Typeface

    val glyphCache = remember(
        symbols,
        effectiveTextSizeSp,
        fontFamily,
        resolvedBadgeTypeface,
        activeSymbolColor,
        inactiveSymbolColor,
        textRenderSpec,
        density,
        badgeSizePx,
    ) {
        buildRailGlyphLayoutsCache(
            symbols = symbols,
            effectiveTextSizeSp = effectiveTextSizeSp,
            fontFamily = fontFamily,
            resolvedBadgeTypeface = resolvedBadgeTypeface,
            activeSymbolColor = activeSymbolColor,
            inactiveSymbolColor = inactiveSymbolColor,
            textRenderSpec = textRenderSpec,
            density = density,
            badgeSizePx = badgeSizePx,
            textMeasurer = textMeasurer,
        )
    }

    val geometryCache = remember(
        symbols.size,
        boxHeightPx,
        computedSlotPx,
        computedRailPx,
        railTopOffsetPx,
        letterColumnWidthPx,
    ) {
        if (boxHeightPx <= 0f || computedSlotPx <= 0f || symbols.isEmpty()) {
            null
        } else {
            val centers = FloatArray(symbols.size) { index ->
                railTopOffsetPx + (index + 0.5f) * computedSlotPx
            }
            RailSlotGeometryCache(
                slotHeightPx = computedSlotPx,
                railHeightPx = computedRailPx,
                railTopOffsetPx = railTopOffsetPx,
                letterColumnWidthPx = letterColumnWidthPx,
                slotCenterYs = centers,
            )
        }
    }

    Box(
        modifier = modifier
            .width(effectiveTouchWidthDp)
            .semantics {
                contentDescription = description
                this[AlphabetRailTextSizeSpKey] = glyphCache.normalFontSizeSp
                this[AlphabetRailTouchWidthDpKey] = effectiveTouchWidthDp.value
                this[AlphabetRailHasOutlineKey] = glyphCache.hasOutline
                this[AlphabetRailOutlineWidthPxKey] = glyphCache.glyphOutlineWidthPx
                this[AlphabetRailInactiveFillAlphaKey] = glyphCache.inactiveFillAlpha
            }
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    val h = coords.size.height.toFloat()
                    if (h > 0f && boxHeightPx != h) {
                        boxHeightPx = h
                    }
                    if (interactive) {
                        val bounds = coords.boundsInRoot()
                        onRailBoundsChanged(bounds, bounds.right - coreTouchWidthPx)
                    }
                }
            },
        contentAlignment = Alignment.CenterEnd,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val touching = isTouchingState.value
            val fingerY = fingerYState.floatValue
            val activeIdx = activeIndexState.intValue
            val bend = bendProgressState.value

            if (touching) {
                val dotCenter = Offset(
                    x = (size.width - dotOffsetFromRightPx).coerceAtLeast(0f),
                    y = fingerY,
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

            val geom = geometryCache ?: return@Canvas
            val columnLeft = size.width - geom.letterColumnWidthPx
            val columnCenterX = columnLeft + geom.letterColumnWidthPx * 0.5f
            val normalLayouts = glyphCache.normalLayouts
            val activeLayouts = glyphCache.activeLayouts
            val normalOutlineLayouts = glyphCache.normalOutlineLayouts
            val activeOutlineLayouts = glyphCache.activeOutlineLayouts
            val centers = geom.slotCenterYs

            for (i in 0 until centers.size) {
                val isActive = touching && activeIdx == i
                val layout = if (isActive) activeLayouts[i] else normalLayouts[i]
                val outlineLayout = if (isActive) activeOutlineLayouts?.get(i) else normalOutlineLayouts?.get(i)
                val centerY = centers[i]
                val drawX = columnLeft + (geom.letterColumnWidthPx - layout.size.width) * 0.5f
                val drawY = centerY - layout.size.height * 0.5f
                val topLeft = Offset(drawX, drawY)
                if (bend <= 0.001f) {
                    if (outlineLayout != null) {
                        drawText(
                            textLayoutResult = outlineLayout,
                            topLeft = topLeft,
                        )
                    }
                    drawText(
                        textLayoutResult = layout,
                        topLeft = topLeft,
                    )
                } else {
                    val dy = abs(centerY - fingerY)
                    val t = (dy / arcRadiusPx).coerceIn(0f, 1f)
                    val curve = 0.5f * (1f + cos(PI.toFloat() * t)) * bend
                    val tx = -maxLeftShiftPx * curve
                    val scale = 1f + 0.5f * curve
                    withTransform({
                        translate(left = tx, top = 0f)
                        scale(
                            scaleX = scale,
                            scaleY = scale,
                            pivot = Offset(columnCenterX, centerY),
                        )
                    }) {
                        if (outlineLayout != null) {
                            drawText(
                                textLayoutResult = outlineLayout,
                                topLeft = topLeft,
                            )
                        }
                        drawText(
                            textLayoutResult = layout,
                            topLeft = topLeft,
                        )
                    }
                }
            }
        }

        if (interactive && symbols.isNotEmpty()) {
            ScrubberActiveBadge(
                glyphCache = glyphCache,
                symbolCount = symbols.size,
                isTouchingState = isTouchingState,
                activeIndexState = activeIndexState,
                fingerYState = fingerYState,
                metrics = metrics,
                badgeLeftShiftPx = badgeLeftShiftPx,
                badgeSizePx = badgeSizePx,
                fontColor = activeSymbolColor,
                textRenderSpec = textRenderSpec,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
    }
}

@Composable
private fun ScrubberActiveBadge(
    glyphCache: RailGlyphLayoutsCache,
    symbolCount: Int,
    isTouchingState: State<Boolean>,
    activeIndexState: State<Int>,
    fingerYState: State<Float>,
    metrics: RailLayoutMetrics,
    badgeLeftShiftPx: Float,
    badgeSizePx: Float,
    fontColor: Color,
    textRenderSpec: LauncherTextRenderSpec,
    modifier: Modifier = Modifier,
) {
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    val fontColorState = rememberUpdatedState(fontColor)
    Box(
        modifier = modifier
            .graphicsLayer {
                val visible = isTouchingState.value && activeIndexState.value in 0 until symbolCount
                alpha = if (visible) 1f else 0f
                translationX = -badgeLeftShiftPx
                translationY = (fingerYState.value - badgeSizePx / 2f)
                    .coerceIn(0f, (metrics.maxHeightPx - badgeSizePx).coerceAtLeast(0f))
            }
            .requiredSize(42.dp)
            .drawWithCache {
                val innerBorderPx = 1.dp.toPx()
                val inset = innerBorderPx * 0.5f + 1.1.dp.toPx()
                val innerStroke = Stroke(width = innerBorderPx)

                onDrawBehind {
                    val graphicStyle = graphicStyleState.value
                    val currentFontColor = fontColorState.value
                    val radius = (size.minDimension * 0.5f - inset).coerceAtLeast(1f)
                    val circleCenter = center
                    val outlineExtra = (1.6.dp.toPx() * graphicStyle.outlineWidthMultiplier)
                        .coerceIn(1.2f, inset * 2.2f)
                    val glowColor = graphicStyle.glowColor
                    if (glowColor != null) {
                        drawCircle(
                            color = glowColor,
                            radius = radius,
                            center = circleCenter,
                            style = Stroke(width = innerBorderPx + outlineExtra * 2.1f),
                        )
                    }
                    val shadowOffset = graphicStyle.shadowOffset
                    val shadowColor = graphicStyle.shadowColor
                    if (shadowOffset != null && shadowColor != null) {
                        val sx = shadowOffset.x.coerceIn(0.5f, 3f)
                        val sy = shadowOffset.y.coerceIn(0.5f, 3f)
                        drawCircle(
                            color = shadowColor,
                            radius = radius,
                            center = Offset(circleCenter.x + sx, circleCenter.y + sy),
                            style = innerStroke,
                        )
                    }
                    if (graphicStyle.hasOutline) {
                        drawCircle(
                            color = graphicStyle.outlineColor,
                            radius = radius,
                            center = circleCenter,
                            style = Stroke(width = innerBorderPx + outlineExtra),
                        )
                    }
                    drawCircle(
                        color = currentFontColor.copy(alpha = 0.58f),
                        radius = radius,
                        center = circleCenter,
                        style = innerStroke,
                    )
                }
            }
            .semantics {
                this[AlphabetBadgeHasOutlineKey] = glyphCache.badgeOutlineLayouts != null
                this[AlphabetBadgeOutlineWidthPxKey] = glyphCache.badgeOutlineWidthPx
            }
            .testTag("niagara_active_badge"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!isTouchingState.value) return@Canvas
            val activeIdx = activeIndexState.value
            if (activeIdx in 0 until symbolCount) {
                val topLeft = glyphCache.badgeTopLefts[activeIdx]
                val badgeLayout = glyphCache.badgeLayouts[activeIdx]
                val badgeOutlineLayout = glyphCache.badgeOutlineLayouts?.get(activeIdx)
                if (badgeOutlineLayout != null) {
                    drawText(
                        textLayoutResult = badgeOutlineLayout,
                        topLeft = topLeft,
                    )
                }
                drawText(
                    textLayoutResult = badgeLayout,
                    topLeft = topLeft,
                )
            }
        }
    }
}

@Composable
private fun NiagaraPopupOverlay(
    selectedBucketState: State<Char?>,
    isPopupVisibleState: State<Boolean>,
    popupProgressState: State<Float>,
    indexData: NiagaraIndexData,
    homeIconStyle: HomeIconStyle,
    iconsReadyRevision: Int,
    fontFamily: FontFamily,
    fontColor: Color,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    maxTextWidthPx: Int,
    textMeasurer: TextMeasurer,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap?,
    getCachedAppColor: (InstalledApp) -> Color?,
    rowBoundsMap: MutableMap<String, Rect>,
    onPopupInteraction: () -> Unit = {},
    onPopupScrollStateChanged: (Boolean) -> Unit = {},
    onPopupTouchChanged: (Boolean) -> Unit = {},
    onDismissPopup: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLongClickApp: (InstalledApp) -> Unit,
) {
    val activeBucket = selectedBucketState.value
    val isPopupVisible = isPopupVisibleState.value
    var retainedBucket by remember { mutableStateOf<Char?>(null) }
    if (activeBucket != null && retainedBucket != activeBucket) {
        retainedBucket = activeBucket
    }
    val isPopupAnimatingOut by remember(popupProgressState) {
        derivedStateOf { popupProgressState.value > 0.001f }
    }
    LaunchedEffect(isPopupVisible, isPopupAnimatingOut) {
        if (!isPopupVisible && !isPopupAnimatingOut) {
            retainedBucket = null
        }
    }
    val displayBucket = activeBucket ?: retainedBucket
    val showPopupLayer = displayBucket != null && (isPopupVisible || isPopupAnimatingOut)
    if (!showPopupLayer) return

    val dismissInteraction = remember { MutableInteractionSource() }
    Box(modifier = Modifier.fillMaxSize()) {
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

        val bucketApps = remember(displayBucket, indexData) {
            indexData.buckets[displayBucket] ?: StableList.empty()
        }
        NiagaraBucketPopupList(
            heading = displayBucket,
            apps = bucketApps,
            homeIconStyle = homeIconStyle,
            iconsReadyRevision = iconsReadyRevision,
            fontFamily = fontFamily,
            fontColor = fontColor,
            textRenderSpec = textRenderSpec,
            maxTextWidthPx = maxTextWidthPx,
            textMeasurer = textMeasurer,
            getCachedAppIcon = getCachedAppIcon,
            getCachedAppColor = getCachedAppColor,
            rowBoundsMap = rowBoundsMap,
            onPopupInteraction = onPopupInteraction,
            onPopupScrollStateChanged = onPopupScrollStateChanged,
            onPopupTouchChanged = onPopupTouchChanged,
            onLaunchApp = onLaunchApp,
            onLongClickApp = onLongClickApp,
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
}

@Composable
private fun NiagaraBucketPopupList(
    heading: Char,
    apps: StableList<InstalledApp>,
    homeIconStyle: HomeIconStyle,
    iconsReadyRevision: Int,
    fontFamily: FontFamily,
    fontColor: Color,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    maxTextWidthPx: Int,
    textMeasurer: TextMeasurer,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap?,
    getCachedAppColor: (InstalledApp) -> Color?,
    rowBoundsMap: MutableMap<String, Rect>? = null,
    onPopupInteraction: () -> Unit = {},
    onPopupScrollStateChanged: (Boolean) -> Unit = {},
    onPopupTouchChanged: (Boolean) -> Unit = {},
    onLaunchApp: (InstalledApp) -> Unit,
    onLongClickApp: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val popupListState = rememberLazyListState()
    val currentOnPopupInteraction by rememberUpdatedState(onPopupInteraction)
    val currentOnPopupScrollStateChanged by rememberUpdatedState(onPopupScrollStateChanged)
    val currentOnPopupTouchChanged by rememberUpdatedState(onPopupTouchChanged)
    LaunchedEffect(heading, popupListState) {
        if (popupListState.firstVisibleItemIndex != 0 || popupListState.firstVisibleItemScrollOffset != 0) {
            popupListState.scrollToItem(0)
        }
        snapshotFlow {
            popupListState.firstVisibleItemIndex to popupListState.firstVisibleItemScrollOffset
        }
            .drop(1)
            .collect {
                currentOnPopupInteraction()
            }
    }
    LaunchedEffect(popupListState.isScrollInProgress) {
        currentOnPopupScrollStateChanged(popupListState.isScrollInProgress)
    }
    DisposableEffect(Unit) {
        onDispose {
            currentOnPopupScrollStateChanged(false)
            currentOnPopupTouchChanged(false)
        }
    }
    val headingStyle = remember(fontFamily) {
        TextStyle(
            fontFamily = fontFamily,
            fontSize = 24.sp,
            fontWeight = FontWeight.Normal,
        )
    }

    Column(
        modifier = modifier.pointerInput(popupListState) {
            awaitPointerEventScope {
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val anyPressed = event.changes.any { it.pressed }
                        val hasActivity = anyPressed ||
                            event.changes.any { it.changedToUpIgnoreConsumed() || it.scrollDelta != Offset.Zero }
                        currentOnPopupTouchChanged(anyPressed)
                        if (hasActivity) {
                            currentOnPopupInteraction()
                        }
                    }
                } finally {
                    currentOnPopupTouchChanged(false)
                }
            }
        },
        horizontalAlignment = Alignment.Start,
    ) {
        LauncherStyledText(
            text = heading.toString(),
            style = headingStyle,
            color = fontColor,
            textRenderSpec = textRenderSpec,
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .padding(bottom = 10.dp)
                .testTag("niagara_popup_heading"),
        )

        LazyColumn(
            state = popupListState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(
                items = apps,
                key = { _, it -> it.componentKey },
                contentType = { _, _ -> "popup_app_row" },
            ) { index, app ->
                NiagaraPopupAppRow(
                    app = app,
                    itemIndex = index,
                    homeIconStyle = homeIconStyle,
                    iconsReadyRevision = iconsReadyRevision,
                    fontColor = fontColor,
                    textRenderSpec = textRenderSpec,
                    maxTextWidthPx = maxTextWidthPx,
                    textMeasurer = textMeasurer,
                    getCachedAppIcon = getCachedAppIcon,
                    getCachedAppColor = getCachedAppColor,
                    rowBoundsMap = rowBoundsMap,
                    onLaunch = onLaunchApp,
                    onLongClick = onLongClickApp,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NiagaraPopupAppRow(
    app: InstalledApp,
    itemIndex: Int,
    homeIconStyle: HomeIconStyle,
    iconsReadyRevision: Int,
    fontColor: Color,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    maxTextWidthPx: Int,
    textMeasurer: TextMeasurer,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap?,
    getCachedAppColor: (InstalledApp) -> Color?,
    rowBoundsMap: MutableMap<String, Rect>? = null,
    onLaunch: (InstalledApp) -> Unit,
    onLongClick: (InstalledApp) -> Unit,
) {
    if (rowBoundsMap != null) {
        DisposableEffect(app.componentKey, rowBoundsMap) {
            onDispose { rowBoundsMap.remove(app.componentKey) }
        }
    }
    val cachedIcon = remember(app.packageName, iconsReadyRevision, homeIconStyle) {
        if (homeIconStyle == HomeIconStyle.SYSTEM) getCachedAppIcon(app) else null
    }
    val cachedAppColor = remember(app.packageName, iconsReadyRevision, homeIconStyle) {
        if (homeIconStyle == HomeIconStyle.COLOR_DOT) getCachedAppColor(app) else null
    }
    val clickHandler = remember(app, onLaunch) { { onLaunch(app) } }
    val longClickHandler = remember(app, onLongClick) { { onLongClick(app) } }
    val baseStyle = MaterialTheme.typography.titleMedium
    val displayLabel = remember(app.label, homeIconStyle) {
        formatAppDisplayLabel(app.label, homeIconStyle)
    }
    val fittedStyle = remember(displayLabel, maxTextWidthPx, baseStyle, textMeasurer) {
        computeAutoFitTextStyle(
            text = displayLabel,
            baseStyle = baseStyle,
            maxWidthPx = maxTextWidthPx,
            textMeasurer = textMeasurer,
            minScale = 0.70f,
        )
    }
    val density = LocalDensity.current
    val slotWidthDp = remember(homeIconStyle) { homeLeadingSlotWidthDp(homeIconStyle, isPopup = true) }
    val spacerDp = remember(homeIconStyle) { homeLeadingSpacerDp(homeIconStyle, isPopup = true) }
    val markerStyle = remember(homeIconStyle, itemIndex, baseStyle, slotWidthDp, density, textMeasurer) {
        if (homeIconStyle == HomeIconStyle.NUMBER) {
            val slotWidthPx = with(density) { slotWidthDp.roundToPx() }.coerceAtLeast(1)
            computeAutoFitTextStyle(
                text = formatOrdinalMarker(itemIndex),
                baseStyle = baseStyle.copy(fontWeight = FontWeight.Bold),
                maxWidthPx = slotWidthPx,
                textMeasurer = textMeasurer,
                minScale = 0.65f,
            )
        } else {
            baseStyle
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(
                if (rowBoundsMap != null) {
                    Modifier.onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            rowBoundsMap[app.componentKey] = coords.boundsInRoot()
                        }
                    }
                } else {
                    Modifier
                },
            )
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = clickHandler,
                onLongClick = longClickHandler,
            )
            .padding(vertical = 6.dp)
            .testTag("popup_app_${app.packageName}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (homeIconStyle.hasLeadingSlot()) {
            HomeAppLeadingMarker(
                app = app,
                style = homeIconStyle,
                itemIndex = itemIndex,
                cachedSystemIcon = cachedIcon,
                cachedAppColor = cachedAppColor,
                fontColor = fontColor,
                markerTextStyle = markerStyle,
                isPopup = true,
                textRenderSpec = textRenderSpec,
                modifier = Modifier
                    .width(slotWidthDp)
                    .height(32.dp)
                    .testTag("popup_icon_${app.packageName}"),
            )
            Spacer(modifier = Modifier.width(spacerDp))
        }
        Box(modifier = Modifier.weight(1f)) {
            LauncherStyledText(
                text = displayLabel,
                style = fittedStyle,
                color = fontColor,
                textRenderSpec = textRenderSpec,
                textAlign = TextAlign.Start,
                contentAlignment = Alignment.CenterStart,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("popup_label_${app.packageName}"),
            )
        }
    }
}

@Composable
private fun TopLeftStatusCluster(
    streams: DeviceStatusStreams,
    wifiStyle: SignalIndicatorStyle,
    mobileSignalStyle: SignalIndicatorStyle,
    wifiPreviewPercentState: State<Int?>,
    mobilePreviewPercentState: State<Int?>,
    paletteColors: IndicatorPaletteColors,
    fontOption: LauncherFontOption,
    fontColor: Color,
    secondaryFontColor: Color,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    tagPrefix: String,
    onLongClickClock: () -> Unit,
    onLongClickSignal: () -> Unit = {},
    modifier: Modifier = Modifier,
    clockSettings: ClockSettings = ClockSettings(),
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
    ) {
        ClockTextSlot(
            clockFlow = streams.clockText,
            dateFlow = streams.dateText,
            screenOnFlow = streams.isScreenOn,
            clockSettings = clockSettings,
            fontColor = fontColor,
            textRenderSpec = textRenderSpec,
            textMeasurer = textMeasurer,
            interactive = interactive,
            tagPrefix = tagPrefix,
            onLongClickClock = onLongClickClock,
        )
        Spacer(modifier = Modifier.height(2.dp))
        OperatorTextSlot(
            operatorFlow = streams.operatorName,
            cellularFlow = streams.cellular,
            mobileDataStateFlow = streams.mobileDataState,
            screenOnFlow = streams.isScreenOn,
            isScrubbingFlow = streams.isScrubbing,
            wifiStyle = wifiStyle,
            mobileSignalStyle = mobileSignalStyle,
            paletteColors = paletteColors,
            fontOption = fontOption,
            fontColor = fontColor,
            secondaryFontColor = secondaryFontColor,
            textRenderSpec = textRenderSpec,
            textMeasurer = textMeasurer,
            disableAnimations = !interactive,
            tagPrefix = tagPrefix,
        )
        Spacer(modifier = Modifier.height(6.dp))
        CellularAndTrafficRow(
            cellularFlow = streams.cellular,
            mobileSignalStyle = mobileSignalStyle,
            wifiStyle = wifiStyle,
            mobilePreviewPercentState = mobilePreviewPercentState,
            paletteColors = paletteColors,
            fontColor = fontColor,
            textRenderSpec = textRenderSpec,
            textMeasurer = textMeasurer,
            interactive = interactive,
            disableAnimations = !interactive,
            tagPrefix = tagPrefix,
            onLongClickSignal = onLongClickSignal,
        )
        Spacer(modifier = Modifier.height(6.dp))
        WifiStatusRow(
            wifiFlow = streams.wifi,
            wifiStyle = wifiStyle,
            mobileSignalStyle = mobileSignalStyle,
            wifiPreviewPercentState = wifiPreviewPercentState,
            paletteColors = paletteColors,
            fontColor = fontColor,
            textRenderSpec = textRenderSpec,
            textMeasurer = textMeasurer,
            interactive = interactive,
            disableAnimations = !interactive,
            tagPrefix = tagPrefix,
            onLongClickSignal = onLongClickSignal,
        )
    }
}

@Composable
private fun ClockTextSlot(
    clockFlow: StateFlow<String>,
    dateFlow: StateFlow<String>,
    screenOnFlow: StateFlow<Boolean>,
    clockSettings: ClockSettings,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    tagPrefix: String,
    onLongClickClock: () -> Unit,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val timeText by clockFlow.collectAsStateWithLifecycle()
    val gestureModifier = if (interactive) {
        Modifier.pointerInput(onLongClickClock) {
            detectTapGestures(
                onLongPress = { onLongClickClock() },
            )
        }
    } else {
        Modifier
    }
    ClockDisplayContent(
        time24Text = timeText,
        clockSettings = clockSettings,
        dateFlow = dateFlow,
        screenOnFlow = screenOnFlow,
        fontColor = fontColor,
        textRenderSpec = textRenderSpec,
        textMeasurer = textMeasurer,
        interactive = interactive,
        tagPrefix = tagPrefix,
        containerModifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .testTag("${tagPrefix}clock_container"),
        gestureModifier = gestureModifier,
    )
}

@Composable
private fun OperatorTextSlot(
    operatorFlow: StateFlow<String>,
    cellularFlow: StateFlow<CellularIndicatorStatus>,
    mobileDataStateFlow: StateFlow<MobileDataIndicatorState>,
    screenOnFlow: StateFlow<Boolean>,
    isScrubbingFlow: StateFlow<Boolean>,
    wifiStyle: SignalIndicatorStyle,
    mobileSignalStyle: SignalIndicatorStyle,
    paletteColors: IndicatorPaletteColors,
    fontOption: LauncherFontOption,
    fontColor: Color,
    secondaryFontColor: Color,
    textMeasurer: TextMeasurer,
    disableAnimations: Boolean,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val operatorName by operatorFlow.collectAsStateWithLifecycle()
    val cellular by cellularFlow.collectAsStateWithLifecycle()
    val operatorDisplay = operatorName.ifEmpty { stringResource(R.string.no_operator) }
    val networkDisplay = cellular.networkType
    val operatorStyle = MaterialTheme.typography.bodyMedium
    val baseTitle = MaterialTheme.typography.titleMedium
    val networkStyle = remember(baseTitle, fontOption) {
        baseTitle.copy(
            fontFamily = fontOption.fontFamily,
            fontSize = if (fontOption.isMonospace) 16.sp else 18.sp,
            lineHeight = if (fontOption.isMonospace) 22.sp else 24.sp,
            fontWeight = if (fontOption == LauncherFontOption.DEFAULT) FontWeight.SemiBold else FontWeight.Bold,
        )
    }
    val density = LocalDensity.current
    val plateSize = remember(operatorStyle.lineHeight, density) {
        val lineHeightPx = with(density) { operatorStyle.lineHeight.toPx() }
        with(density) { (lineHeightPx * 1.8f).toDp() }.coerceIn(24.dp, 38.dp)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp),
    ) {
        val percentColumnStartX = computeSharedPercentColumnStartX(
            availableRowWidth = maxWidth,
            mobileStyle = mobileSignalStyle,
            wifiStyle = wifiStyle,
        )
        val gapPx = with(density) { SIGNAL_COLUMN_GAP.roundToPx() }
        val percentColumnPx = with(density) { percentColumnStartX.roundToPx() }
        val plateSizePx = with(density) { plateSize.roundToPx() }
        val networkBoxHeightPx = with(density) { 24.dp.roundToPx() }
        val minNetworkWidthPx = with(density) { 6.dp.roundToPx() }

        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                AutoFitEndEllipsisText(
                    text = operatorDisplay,
                    baseStyle = operatorStyle,
                    color = secondaryFontColor,
                    textRenderSpec = textRenderSpec,
                    minScale = 0.70f,
                    contentAlignment = Alignment.CenterStart,
                    textMeasurer = textMeasurer,
                    modifier = Modifier.fillMaxHeight(),
                    textModifier = Modifier.testTag("${tagPrefix}operator_text"),
                )
                Box(
                    modifier = Modifier
                        .width(plateSize)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    MobileDataTrafficSlot(
                        mobileDataStateFlow = mobileDataStateFlow,
                        screenOnFlow = screenOnFlow,
                        isScrubbingFlow = isScrubbingFlow,
                        activeColor = paletteColors.high,
                        plateSize = plateSize,
                        disableAnimations = disableAnimations,
                        textRenderSpec = textRenderSpec,
                        tagPrefix = tagPrefix,
                    )
                }
                AutoFitEndEllipsisText(
                    text = networkDisplay,
                    baseStyle = networkStyle,
                    color = fontColor,
                    textRenderSpec = textRenderSpec,
                    minScale = 0.70f,
                    contentAlignment = Alignment.CenterStart,
                    textMeasurer = textMeasurer,
                    modifier = Modifier.height(24.dp),
                    textModifier = Modifier.testTag("${tagPrefix}network_type_text"),
                )
            },
        ) { measurables, constraints ->
            val rowW = constraints.maxWidth
            val rowH = constraints.maxHeight
            val platePlaceable = measurables[1].measure(
                Constraints.fixed(width = plateSizePx.coerceAtMost(rowW), height = rowH),
            )
            val maxOpW = (rowW - gapPx - platePlaceable.width).coerceAtLeast(0)
            val operatorPlaceable = measurables[0].measure(
                Constraints(minWidth = 0, maxWidth = maxOpW, minHeight = rowH, maxHeight = rowH),
            )
            val plateX = operatorPlaceable.width + gapPx
            val plateRight = plateX + platePlaceable.width
            val desiredNetX = if (plateRight >= percentColumnPx) {
                plateRight + gapPx
            } else {
                percentColumnPx
            }
            val remainingForNet = (rowW - desiredNetX).coerceAtLeast(0)
            val hideOverflowNetwork = networkDisplay.isNotEmpty() && remainingForNet < minNetworkWidthPx
            val netMaxW = if (hideOverflowNetwork) 0 else remainingForNet
            val netH = networkBoxHeightPx.coerceAtLeast(rowH)
            val networkPlaceable = measurables[2].measure(
                Constraints(minWidth = 0, maxWidth = netMaxW, minHeight = netH, maxHeight = netH),
            )

            layout(rowW, rowH) {
                operatorPlaceable.placeRelative(0, 0)
                platePlaceable.placeRelative(plateX, 0)
                if (!hideOverflowNetwork) {
                    val netX = desiredNetX.coerceAtMost(rowW)
                    val netY = (rowH - networkPlaceable.height) / 2
                    networkPlaceable.placeRelative(netX, netY)
                }
            }
        }
    }
}

@Composable
private fun CellularAndTrafficRow(
    cellularFlow: StateFlow<CellularIndicatorStatus>,
    mobileSignalStyle: SignalIndicatorStyle,
    wifiStyle: SignalIndicatorStyle,
    mobilePreviewPercentState: State<Int?>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    disableAnimations: Boolean,
    tagPrefix: String,
    onLongClickSignal: () -> Unit = {},
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val gestureModifier = if (interactive) {
        Modifier.pointerInput(onLongClickSignal) {
            detectTapGestures(
                onLongPress = { onLongClickSignal() },
            )
        }
    } else {
        Modifier
    }
    CellularStatusPart(
        cellularFlow = cellularFlow,
        mobileSignalStyle = mobileSignalStyle,
        wifiStyle = wifiStyle,
        mobilePreviewPercentState = mobilePreviewPercentState,
        paletteColors = paletteColors,
        fontColor = fontColor,
        textRenderSpec = textRenderSpec,
        textMeasurer = textMeasurer,
        disableAnimations = disableAnimations,
        tagPrefix = tagPrefix,
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .then(gestureModifier)
            .testTag("${tagPrefix}cellular_status_row"),
    )
}

@Composable
private fun CellularStatusPart(
    cellularFlow: StateFlow<CellularIndicatorStatus>,
    mobileSignalStyle: SignalIndicatorStyle,
    wifiStyle: SignalIndicatorStyle,
    mobilePreviewPercentState: State<Int?>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    disableAnimations: Boolean,
    tagPrefix: String,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val cellular by cellularFlow.collectAsStateWithLifecycle()
    val previewPercent = if (disableAnimations) null else mobilePreviewPercentState.value
    val targetPercent = (previewPercent ?: (cellular.bars.coerceIn(0, 4) * 25)).coerceIn(0, 100).toFloat()
    val isSignalLost = previewPercent == null && cellular.bars <= 0
    val signalAnim = remember { Animatable(targetPercent) }
    LaunchedEffect(targetPercent, isSignalLost, disableAnimations) {
        if (disableAnimations || isSignalLost) {
            signalAnim.snapTo(targetPercent)
        } else {
            signalAnim.animateTo(
                targetValue = targetPercent,
                animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing),
            )
        }
    }
    val hasNetwork = cellular.networkType.isNotEmpty() || cellular.bars > 0 || (cellular.percent ?: 0) > 0
    val showPercentLabel = mobileSignalStyle != SignalIndicatorStyle.DIGITS && (previewPercent != null || hasNetwork)
    val resolvedSmoothPercent = (previewPercent ?: cellular.percent ?: (cellular.bars.coerceIn(0, 4) * 25)).coerceIn(0, 100)

    BoxWithConstraints(modifier = modifier) {
        val barWidth = computeSharedSignalBarWidth(maxWidth)
        val indicatorSlotWidth = computeSharedSignalIndicatorSlotWidth(
            availableRowWidth = maxWidth,
            mobileStyle = mobileSignalStyle,
            wifiStyle = wifiStyle,
        )
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val displayedPercent = kotlin.math.round(targetPercent).toInt().coerceIn(0, 100)
            CellularSignalIconGlyph(
                percentState = signalAnim.asState(),
                paletteColors = paletteColors,
                textRenderSpec = textRenderSpec,
                modifier = Modifier.testTag("${tagPrefix}cellular_leading_icon"),
            )
            Spacer(modifier = Modifier.width(SIGNAL_COLUMN_GAP))
            if (mobileSignalStyle == SignalIndicatorStyle.DIGITS) {
                CellularStyledSignalIndicator(
                    style = mobileSignalStyle,
                    signalPercentState = signalAnim.asState(),
                    paletteColors = paletteColors,
                    barWidth = barWidth,
                    displayedPercent = displayedPercent,
                    isSignalLost = isSignalLost,
                    textRenderSpec = textRenderSpec,
                    modifier = Modifier.testTag("${tagPrefix}cellular_signal_indicator"),
                )
            } else {
                Box(
                    modifier = Modifier.width(indicatorSlotWidth),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    CellularStyledSignalIndicator(
                        style = mobileSignalStyle,
                        signalPercentState = signalAnim.asState(),
                        paletteColors = paletteColors,
                        barWidth = barWidth,
                        displayedPercent = displayedPercent,
                        isSignalLost = isSignalLost,
                        textRenderSpec = textRenderSpec,
                        modifier = Modifier.testTag("${tagPrefix}cellular_signal_indicator"),
                    )
                }
                if (showPercentLabel) {
                    Spacer(modifier = Modifier.width(SIGNAL_COLUMN_GAP))
                    AutoFitEndEllipsisText(
                        text = "${resolvedSmoothPercent}%",
                        baseStyle = MaterialTheme.typography.labelMedium,
                        color = fontColor,
                        textRenderSpec = textRenderSpec,
                        minScale = 0.70f,
                        contentAlignment = Alignment.CenterStart,
                        textMeasurer = textMeasurer,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        textModifier = Modifier.testTag("${tagPrefix}cellular_percent_text"),
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileDataTrafficSlot(
    mobileDataStateFlow: StateFlow<MobileDataIndicatorState>,
    screenOnFlow: StateFlow<Boolean>,
    isScrubbingFlow: StateFlow<Boolean>,
    activeColor: Color,
    plateSize: Dp,
    disableAnimations: Boolean,
    textRenderSpec: LauncherTextRenderSpec,
    tagPrefix: String,
) {
    val mobileDataState by mobileDataStateFlow.collectAsStateWithLifecycle()
    MobileDataTrafficIndicator(
        state = mobileDataState,
        activeColor = activeColor,
        plateSize = plateSize,
        screenOnFlow = screenOnFlow,
        isScrubbingFlow = isScrubbingFlow,
        disableAnimations = disableAnimations,
        textRenderSpec = textRenderSpec,
        testTagName = "${tagPrefix}mobile_data_indicator",
    )
}

@Composable
private fun WifiStatusRow(
    wifiFlow: StateFlow<WifiIndicatorStatus>,
    wifiStyle: SignalIndicatorStyle,
    mobileSignalStyle: SignalIndicatorStyle,
    wifiPreviewPercentState: State<Int?>,
    paletteColors: IndicatorPaletteColors,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    disableAnimations: Boolean,
    tagPrefix: String,
    onLongClickSignal: () -> Unit = {},
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val wifi by wifiFlow.collectAsStateWithLifecycle()
    val previewPercent = if (disableAnimations) null else wifiPreviewPercentState.value
    val displayedWifiPercent = (previewPercent ?: if (wifi.isConnected) wifi.percent else 0).coerceIn(0, 100)
    val isWifiLost = previewPercent == null && !wifi.isConnected
    val wifiAnim = remember { Animatable(displayedWifiPercent.toFloat()) }
    LaunchedEffect(displayedWifiPercent, isWifiLost, disableAnimations) {
        val target = displayedWifiPercent.toFloat()
        if (disableAnimations || isWifiLost) {
            wifiAnim.snapTo(target)
        } else {
            wifiAnim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing),
            )
        }
    }
    val wifiDescription = stringResource(R.string.wifi_strength_description, displayedWifiPercent)
    val gestureModifier = if (interactive) {
        Modifier.pointerInput(onLongClickSignal) {
            detectTapGestures(
                onLongPress = { onLongClickSignal() },
            )
        }
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
            .semantics { contentDescription = wifiDescription }
            .then(gestureModifier)
            .testTag("${tagPrefix}wifi_status_row"),
    ) {
        val barWidth = computeSharedSignalBarWidth(maxWidth)
        val indicatorSlotWidth = computeSharedSignalIndicatorSlotWidth(
            availableRowWidth = maxWidth,
            mobileStyle = mobileSignalStyle,
            wifiStyle = wifiStyle,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize(),
        ) {
            OutlinedVectorIcon(
                imageVector = Icons.Outlined.Wifi,
                contentDescription = null,
                tint = if (wifi.isConnected) PureWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                textRenderSpec = textRenderSpec,
                baseOutlineDp = 0.85.dp,
                modifier = Modifier
                    .size(SIGNAL_ICON_COLUMN_WIDTH)
                    .testTag("${tagPrefix}wifi_leading_icon"),
            )
            Spacer(modifier = Modifier.width(SIGNAL_COLUMN_GAP))
            if (wifiStyle == SignalIndicatorStyle.DIGITS) {
                val digitsColor = indicatorColorForPercent(wifiAnim.value, paletteColors)
                AutoFitEndEllipsisText(
                    text = "${displayedWifiPercent}%",
                    baseStyle = MaterialTheme.typography.labelMedium,
                    color = digitsColor,
                    textRenderSpec = textRenderSpec,
                    minScale = 0.70f,
                    contentAlignment = Alignment.CenterStart,
                    textMeasurer = textMeasurer,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxHeight(),
                    textModifier = Modifier.testTag("${tagPrefix}wifi_percent_text"),
                )
            } else {
                Box(
                    modifier = Modifier.width(indicatorSlotWidth),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    WifiStyledSignalIndicator(
                        style = wifiStyle,
                        percentState = wifiAnim.asState(),
                        paletteColors = paletteColors,
                        barWidth = barWidth,
                        textRenderSpec = textRenderSpec,
                        modifier = Modifier.testTag("${tagPrefix}wifi_strength_bar"),
                    )
                }
                Spacer(modifier = Modifier.width(SIGNAL_COLUMN_GAP))
                AutoFitEndEllipsisText(
                    text = "${displayedWifiPercent}%",
                    baseStyle = MaterialTheme.typography.labelMedium,
                    color = fontColor,
                    textRenderSpec = textRenderSpec,
                    minScale = 0.70f,
                    contentAlignment = Alignment.CenterStart,
                    textMeasurer = textMeasurer,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    textModifier = Modifier.testTag("${tagPrefix}wifi_percent_text"),
                )
            }
        }
    }
}

@Composable
internal fun CellularSignalBars(
    signalPercentState: State<Float>,
    paletteColors: IndicatorPaletteColors,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    SignalStepsCanvas(
        percentState = signalPercentState,
        paletteColors = paletteColors,
        textRenderSpec = textRenderSpec,
        modifier = Modifier
            .width(20.dp)
            .height(16.dp),
    )
}

internal val MobileDataIndicatorStateKey =
    SemanticsPropertyKey<MobileDataIndicatorState>("MobileDataIndicatorState")
internal val MobileDataPulseAlphaProviderKey =
    SemanticsPropertyKey<() -> Float>("MobileDataPulseAlphaProvider")

internal const val MOBILE_DATA_IDLE_ARROW_ALPHA = 0.50f
private const val MOBILE_DATA_PULSE_HALF_CYCLE_MS = 800

internal fun shouldMobileDataPulse(
    state: MobileDataIndicatorState,
    disableAnimations: Boolean,
    isScrubbing: Boolean,
    isScreenOn: Boolean,
    lifecycleState: Lifecycle.State,
): Boolean = !disableAnimations &&
    !isScrubbing &&
    state == MobileDataIndicatorState.TRAFFIC_ACTIVE &&
    isScreenOn &&
    lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

@Composable
internal fun MobileDataTrafficIndicator(
    state: MobileDataIndicatorState,
    activeColor: Color,
    modifier: Modifier = Modifier,
    plateSize: Dp = 34.dp,
    screenOnFlow: StateFlow<Boolean>? = null,
    isScrubbingFlow: StateFlow<Boolean>? = null,
    disableAnimations: Boolean = false,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
    testTagName: String = "mobile_data_indicator",
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val isScreenOn by if (screenOnFlow != null) {
        screenOnFlow.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(true) }
    }
    val isScrubbing by if (isScrubbingFlow != null) {
        isScrubbingFlow.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(false) }
    }
    val isTrafficActive = state == MobileDataIndicatorState.TRAFFIC_ACTIVE
    val shouldPulse = shouldMobileDataPulse(
        state = state,
        disableAnimations = disableAnimations,
        isScrubbing = isScrubbing,
        isScreenOn = isScreenOn,
        lifecycleState = lifecycleState,
    )
    val restingAlpha = when {
        !isTrafficActive -> MOBILE_DATA_IDLE_ARROW_ALPHA
        disableAnimations -> 1f
        else -> MOBILE_DATA_IDLE_ARROW_ALPHA
    }
    val pulseAlpha = remember { Animatable(restingAlpha) }

    LaunchedEffect(shouldPulse, state, disableAnimations) {
        if (shouldPulse) {
            pulseAlpha.snapTo(MOBILE_DATA_IDLE_ARROW_ALPHA)
            pulseAlpha.animateTo(
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = MOBILE_DATA_PULSE_HALF_CYCLE_MS, easing = EaseInOutSine),
                    repeatMode = RepeatMode.Reverse,
                ),
            )
        } else {
            pulseAlpha.snapTo(restingAlpha)
        }
    }

    val description = stringResource(
        when (state) {
            MobileDataIndicatorState.OFFLINE_OR_DISABLED -> R.string.mobile_data_off_description
            MobileDataIndicatorState.ENABLED_IDLE -> R.string.mobile_data_idle_description
            MobileDataIndicatorState.TRAFFIC_ACTIVE -> R.string.mobile_data_active_description
        },
    )

    val currentState = rememberUpdatedState(state)
    val currentActiveColor = rememberUpdatedState(activeColor)
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))

    Spacer(
        modifier = modifier
            .requiredSize(plateSize)
            .semantics {
                contentDescription = description
                this[MobileDataIndicatorStateKey] = state
                this[MobileDataPulseAlphaProviderKey] = {
                    when (state) {
                        MobileDataIndicatorState.OFFLINE_OR_DISABLED -> 1f
                        MobileDataIndicatorState.ENABLED_IDLE -> MOBILE_DATA_IDLE_ARROW_ALPHA
                        MobileDataIndicatorState.TRAFFIC_ACTIVE -> pulseAlpha.value.coerceIn(0f, 1f)
                    }
                }
            }
            .testTag(testTagName)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val side = size.minDimension
                val cornerRadiusPx = side * 0.27f
                val borderWidthPx = 1.dp.toPx()
                val outlinePaddingPx = 0.85.dp.toPx()
                val borderInset = borderWidthPx * 0.5f + outlinePaddingPx
                val innerWidth = (size.width - borderInset * 2f).coerceAtLeast(1f)
                val innerHeight = (size.height - borderInset * 2f).coerceAtLeast(1f)
                val innerRadius = (cornerRadiusPx - borderInset).coerceAtLeast(0f)
                val innerCornerRadius = CornerRadius(innerRadius, innerRadius)
                val borderStroke = Stroke(width = borderWidthPx)
                val idleArrowColor = SoftWhite

                val arrowArea = side * 0.68f
                val arrowLeft = (size.width - arrowArea) * 0.5f
                val arrowTop = (size.height - arrowArea) * 0.5f
                val arrowStrokePx = (arrowArea * 0.10f).coerceIn(1.3.dp.toPx(), 2.2.dp.toPx())
                val arrowStrokeStyle = Stroke(
                    width = arrowStrokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )

                val upStemX = arrowLeft + arrowArea * 0.30f
                val upStart = Offset(upStemX, arrowTop + arrowArea * 0.84f)
                val upEnd = Offset(upStemX, arrowTop + arrowArea * 0.16f)
                val upHead = Path().apply {
                    moveTo(arrowLeft + arrowArea * 0.12f, arrowTop + arrowArea * 0.36f)
                    lineTo(upStemX, arrowTop + arrowArea * 0.16f)
                    lineTo(arrowLeft + arrowArea * 0.48f, arrowTop + arrowArea * 0.36f)
                }

                val downStemX = arrowLeft + arrowArea * 0.70f
                val downStart = Offset(downStemX, arrowTop + arrowArea * 0.16f)
                val downEnd = Offset(downStemX, arrowTop + arrowArea * 0.84f)
                val downHead = Path().apply {
                    moveTo(arrowLeft + arrowArea * 0.52f, arrowTop + arrowArea * 0.64f)
                    lineTo(downStemX, arrowTop + arrowArea * 0.84f)
                    lineTo(arrowLeft + arrowArea * 0.88f, arrowTop + arrowArea * 0.64f)
                }

                val slashStrokePx = (arrowArea * 0.08f).coerceIn(1.1.dp.toPx(), 1.6.dp.toPx())
                val slashMaskWidth = slashStrokePx * 2.2f
                val slashStart = Offset(arrowLeft + arrowArea * 0.10f, arrowTop + arrowArea * 0.90f)
                val slashEnd = Offset(arrowLeft + arrowArea * 0.90f, arrowTop + arrowArea * 0.10f)

                onDrawBehind {
                    val drawState = currentState.value
                    val drawActiveColor = currentActiveColor.value
                    val graphicStyle = graphicStyleState.value
                    val isRegisteredAndEnabled = drawState != MobileDataIndicatorState.OFFLINE_OR_DISABLED
                    val baseArrowColor = if (isRegisteredAndEnabled) drawActiveColor else idleArrowColor
                    val borderColor = if (isRegisteredAndEnabled) {
                        drawActiveColor
                    } else {
                        PureWhite.copy(alpha = 0.62f)
                    }

                    val outlineExtraPx = (outlinePaddingPx * 1.8f * graphicStyle.outlineWidthMultiplier)
                        .coerceIn(1.0f, borderInset * 2f)
                    val borderOutlineStroke = Stroke(width = borderWidthPx + outlineExtraPx)
                    val glowColor = graphicStyle.glowColor
                    if (glowColor != null) {
                        drawRoundRect(
                            color = glowColor,
                            topLeft = Offset(borderInset, borderInset),
                            size = Size(innerWidth, innerHeight),
                            cornerRadius = innerCornerRadius,
                            style = Stroke(width = borderWidthPx + outlineExtraPx * 2.1f),
                        )
                    }
                    val shadowOffset = graphicStyle.shadowOffset
                    val shadowColor = graphicStyle.shadowColor
                    if (shadowOffset != null && shadowColor != null) {
                        val sx = shadowOffset.x.coerceIn(0.5f, 3f)
                        val sy = shadowOffset.y.coerceIn(0.5f, 3f)
                        drawRoundRect(
                            color = shadowColor,
                            topLeft = Offset(borderInset + sx, borderInset + sy),
                            size = Size(innerWidth, innerHeight),
                            cornerRadius = innerCornerRadius,
                            style = borderStroke,
                        )
                    }
                    if (graphicStyle.hasOutline) {
                        drawRoundRect(
                            color = graphicStyle.outlineColor,
                            topLeft = Offset(borderInset, borderInset),
                            size = Size(innerWidth, innerHeight),
                            cornerRadius = innerCornerRadius,
                            style = borderOutlineStroke,
                        )
                    }
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(borderInset, borderInset),
                        size = Size(innerWidth, innerHeight),
                        cornerRadius = innerCornerRadius,
                        style = borderStroke,
                    )

                    val arrowAlpha = when (drawState) {
                        MobileDataIndicatorState.OFFLINE_OR_DISABLED -> 1f
                        MobileDataIndicatorState.ENABLED_IDLE -> MOBILE_DATA_IDLE_ARROW_ALPHA
                        MobileDataIndicatorState.TRAFFIC_ACTIVE -> pulseAlpha.value.coerceIn(0f, 1f)
                    }
                    val arrowColor = if (arrowAlpha >= 0.999f) {
                        baseArrowColor
                    } else {
                        baseArrowColor.copy(alpha = arrowAlpha)
                    }
                    if (graphicStyle.hasOutline) {
                        val arrowOutlineWidth = arrowStrokePx + (1.1.dp.toPx() * graphicStyle.outlineWidthMultiplier)
                        val arrowOutlineStyle = Stroke(
                            width = arrowOutlineWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        )
                        val arrowOutlineColor = graphicStyle.outlineColor.copy(
                            alpha = (graphicStyle.outlineColor.alpha * arrowAlpha).coerceIn(0.28f, 1f),
                        )

                        drawLine(
                            color = arrowOutlineColor,
                            start = upStart,
                            end = upEnd,
                            strokeWidth = arrowOutlineWidth,
                            cap = StrokeCap.Round,
                        )
                        drawPath(path = upHead, color = arrowOutlineColor, style = arrowOutlineStyle)
                        drawLine(
                            color = arrowOutlineColor,
                            start = downStart,
                            end = downEnd,
                            strokeWidth = arrowOutlineWidth,
                            cap = StrokeCap.Round,
                        )
                        drawPath(path = downHead, color = arrowOutlineColor, style = arrowOutlineStyle)

                        // Clear inside arrow channel so translucent idle/pulsing colors don't darken against outline
                        drawLine(
                            color = Color.Transparent,
                            start = upStart,
                            end = upEnd,
                            strokeWidth = arrowStrokePx,
                            cap = StrokeCap.Round,
                            blendMode = BlendMode.Clear,
                        )
                        drawPath(
                            path = upHead,
                            color = Color.Transparent,
                            style = arrowStrokeStyle,
                            blendMode = BlendMode.Clear,
                        )
                        drawLine(
                            color = Color.Transparent,
                            start = downStart,
                            end = downEnd,
                            strokeWidth = arrowStrokePx,
                            cap = StrokeCap.Round,
                            blendMode = BlendMode.Clear,
                        )
                        drawPath(
                            path = downHead,
                            color = Color.Transparent,
                            style = arrowStrokeStyle,
                            blendMode = BlendMode.Clear,
                        )
                    }

                    drawLine(
                        color = arrowColor,
                        start = upStart,
                        end = upEnd,
                        strokeWidth = arrowStrokePx,
                        cap = StrokeCap.Round,
                    )
                    drawPath(path = upHead, color = arrowColor, style = arrowStrokeStyle)
                    drawLine(
                        color = arrowColor,
                        start = downStart,
                        end = downEnd,
                        strokeWidth = arrowStrokePx,
                        cap = StrokeCap.Round,
                    )
                    drawPath(path = downHead, color = arrowColor, style = arrowStrokeStyle)

                    if (!isRegisteredAndEnabled) {
                        val slashOutlineWidth = slashStrokePx + (1.0.dp.toPx() * graphicStyle.outlineWidthMultiplier)
                        drawLine(
                            color = Color.Transparent,
                            start = slashStart,
                            end = slashEnd,
                            strokeWidth = slashMaskWidth,
                            cap = StrokeCap.Round,
                            blendMode = BlendMode.Clear,
                        )
                        if (graphicStyle.hasOutline) {
                            drawLine(
                                color = graphicStyle.outlineColor,
                                start = slashStart,
                                end = slashEnd,
                                strokeWidth = slashOutlineWidth,
                                cap = StrokeCap.Round,
                            )
                        }
                        drawLine(
                            color = idleArrowColor,
                            start = slashStart,
                            end = slashEnd,
                            strokeWidth = slashStrokePx,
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
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    SignalHorizontalBarCanvas(
        percentState = percentState,
        paletteColors = paletteColors,
        showBorder = false,
        textRenderSpec = textRenderSpec,
        modifier = modifier,
    )
}

@Composable
private fun BatteryRingSlot(
    batteryFlow: StateFlow<BatteryIndicatorStatus>,
    screenOnFlow: StateFlow<Boolean>,
    isScrubbingFlow: StateFlow<Boolean>,
    batteryStyle: BatteryIndicatorStyle,
    previewPercentState: State<Int?>,
    paletteColors: IndicatorPaletteColors,
    fontFamily: FontFamily,
    isMonospace: Boolean,
    fontColor: Color,
    disableAnimations: Boolean = false,
    tagPrefix: String = "",
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val battery by batteryFlow.collectAsStateWithLifecycle()
    val effectivePercent = if (disableAnimations) {
        battery.percent
    } else {
        previewPercentState.value ?: battery.percent
    }
    BatteryStyledIndicator(
        style = batteryStyle,
        percent = effectivePercent,
        isCharging = battery.isCharging,
        paletteColors = paletteColors,
        fontFamily = fontFamily,
        isMonospace = isMonospace,
        fontColor = fontColor,
        screenOnFlow = screenOnFlow,
        isScrubbingFlow = isScrubbingFlow,
        disableAnimations = disableAnimations,
        tagPrefix = tagPrefix,
        textRenderSpec = textRenderSpec,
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
    style: BatteryIndicatorStyle = BatteryIndicatorStyle.RING,
    screenOnFlow: StateFlow<Boolean>? = null,
    isScrubbingFlow: StateFlow<Boolean>? = null,
    disableAnimations: Boolean = false,
    tagPrefix: String = "",
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    BatteryStyledIndicator(
        style = style,
        percent = percent,
        isCharging = isCharging,
        paletteColors = paletteColors,
        fontFamily = fontFamily,
        isMonospace = isMonospace,
        fontColor = fontColor,
        screenOnFlow = screenOnFlow,
        isScrubbingFlow = isScrubbingFlow,
        disableAnimations = disableAnimations,
        tagPrefix = tagPrefix,
        textRenderSpec = textRenderSpec,
        modifier = modifier,
    )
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
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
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
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("$testTagPrefix${app.packageName}"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LauncherStyledText(
            text = app.label,
            style = fittedStyle,
            color = fontColor,
            textRenderSpec = textRenderSpec,
            textAlign = TextAlign.Center,
            contentAlignment = Alignment.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = maxNameWidth),
        )
        Spacer(modifier = Modifier.width(12.dp))
        OutlinedVectorIcon(
            imageVector = icon,
            contentDescription = null,
            tint = PureWhite,
            textRenderSpec = textRenderSpec,
            baseOutlineDp = 0.85.dp,
            modifier = Modifier
                .size(22.dp)
                .testTag("${testTagPrefix}icon_${app.packageName}"),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeAppRow(
    app: InstalledApp,
    itemIndex: Int,
    homeIconStyle: HomeIconStyle,
    iconsReadyRevision: Int,
    fontColor: Color,
    getCachedAppIcon: (InstalledApp) -> ImageBitmap?,
    getCachedAppColor: (InstalledApp) -> Color?,
    maxTextWidthPx: Int,
    maxTextHeightPx: Int,
    maxTextWidthDp: Dp,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    tagPrefix: String,
    rowBoundsMap: MutableMap<String, Rect>? = null,
    onLaunch: (InstalledApp) -> Unit,
    onLongClick: (InstalledApp) -> Unit,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    if (rowBoundsMap != null) {
        DisposableEffect(app.componentKey, rowBoundsMap) {
            onDispose { rowBoundsMap.remove(app.componentKey) }
        }
    }
    val clickHandler = remember(app, onLaunch) { { onLaunch(app) } }
    val longClickHandler = remember(app, onLongClick) { { onLongClick(app) } }
    val cachedSystemIcon = remember(app.packageName, iconsReadyRevision, homeIconStyle) {
        if (homeIconStyle == HomeIconStyle.SYSTEM) getCachedAppIcon(app) else null
    }
    val cachedAppColor = remember(app.packageName, iconsReadyRevision, homeIconStyle) {
        if (homeIconStyle == HomeIconStyle.COLOR_DOT) getCachedAppColor(app) else null
    }
    val labelStyle = MaterialTheme.typography.headlineLarge
    val displayLabel = remember(app.label, homeIconStyle) {
        formatAppDisplayLabel(app.label, homeIconStyle)
    }
    val fittedStyle = remember(displayLabel, maxTextWidthPx, maxTextHeightPx, labelStyle, textMeasurer) {
        computeAutoFitTextStyle(
            text = displayLabel,
            baseStyle = labelStyle,
            maxWidthPx = maxTextWidthPx,
            maxHeightPx = maxTextHeightPx,
            textMeasurer = textMeasurer,
            minScale = 0.70f,
        )
    }
    val density = LocalDensity.current
    val slotWidthDp = remember(homeIconStyle) { homeLeadingSlotWidthDp(homeIconStyle, isPopup = false) }
    val spacerDp = remember(homeIconStyle) { homeLeadingSpacerDp(homeIconStyle, isPopup = false) }
    val markerStyle = remember(homeIconStyle, itemIndex, labelStyle, slotWidthDp, density, textMeasurer) {
        if (homeIconStyle == HomeIconStyle.NUMBER) {
            val slotWidthPx = with(density) { slotWidthDp.roundToPx() }.coerceAtLeast(1)
            computeAutoFitTextStyle(
                text = formatOrdinalMarker(itemIndex),
                baseStyle = labelStyle.copy(fontWeight = FontWeight.Bold),
                maxWidthPx = slotWidthPx,
                textMeasurer = textMeasurer,
                minScale = 0.65f,
            )
        } else {
            labelStyle
        }
    }

    Row(
        modifier = Modifier
            .height(48.dp)
            .then(
                if (rowBoundsMap != null) {
                    Modifier.onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            rowBoundsMap[app.componentKey] = coords.boundsInRoot()
                        }
                    }
                } else {
                    Modifier
                },
            )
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
        if (homeIconStyle.hasLeadingSlot()) {
            val leadingModifier = if (
                homeIconStyle == HomeIconStyle.SYSTEM ||
                homeIconStyle == HomeIconStyle.CIRCLE_IN_CIRCLE ||
                homeIconStyle == HomeIconStyle.MONOGRAM
            ) {
                Modifier.size(22.dp)
            } else {
                Modifier
                    .width(slotWidthDp)
                    .heightIn(min = 22.dp)
            }
            HomeAppLeadingMarker(
                app = app,
                style = homeIconStyle,
                itemIndex = itemIndex,
                cachedSystemIcon = cachedSystemIcon,
                cachedAppColor = cachedAppColor,
                fontColor = fontColor,
                markerTextStyle = markerStyle,
                isPopup = false,
                textRenderSpec = textRenderSpec,
                modifier = leadingModifier.testTag("${tagPrefix}home_icon_${app.packageName}"),
            )
            Spacer(modifier = Modifier.width(spacerDp))
        }
        LauncherStyledText(
            text = displayLabel,
            style = fittedStyle,
            color = fontColor,
            textRenderSpec = textRenderSpec,
            textAlign = TextAlign.Start,
            contentAlignment = Alignment.CenterStart,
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
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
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
        LauncherStyledText(
            text = text,
            style = fittedStyle,
            color = color,
            textRenderSpec = textRenderSpec,
            textAlign = textAlign,
            contentAlignment = contentAlignment,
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

internal fun scaledTextStyle(baseStyle: TextStyle, scale: Float): TextStyle {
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

internal val WeatherRowVisibleKey = SemanticsPropertyKey<Boolean>("WeatherRowVisible")

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomLeftDateAndWeather(
    dateTextFlow: StateFlow<String>,
    weatherState: StoredWeatherState,
    textColor: Color,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    showWeather: Boolean = true,
    tagPrefix: String,
    onLongClickWeather: () -> Unit,
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (interactive && showWeather) {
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
            .semantics { this[WeatherRowVisibleKey] = showWeather }
            .testTag("${tagPrefix}weather_block"),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        BottomDateSlot(
            dateTextFlow = dateTextFlow,
            textColor = textColor,
            textRenderSpec = textRenderSpec,
            textMeasurer = textMeasurer,
            tagPrefix = tagPrefix,
        )
        if (showWeather) {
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
                            textRenderSpec = textRenderSpec,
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
                            textRenderSpec = textRenderSpec,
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
                            textRenderSpec = textRenderSpec,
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
}

@Composable
private fun BottomDateSlot(
    dateTextFlow: StateFlow<String>,
    textColor: Color,
    textMeasurer: TextMeasurer,
    tagPrefix: String,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val dateText by dateTextFlow.collectAsStateWithLifecycle()
    AutoFitEndEllipsisText(
        text = dateText,
        baseStyle = MaterialTheme.typography.bodyMedium,
        color = textColor,
        textRenderSpec = textRenderSpec,
        minScale = 0.70f,
        contentAlignment = Alignment.CenterStart,
        textMeasurer = textMeasurer,
        modifier = Modifier.height(22.dp),
        textModifier = Modifier.testTag("${tagPrefix}date_text"),
    )
}

@Composable
internal fun CityPickerDialog(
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
    val hostView = LocalView.current
    val focusManager = LocalFocusManager.current
    var dialogView by remember { mutableStateOf<View?>(null) }
    var dialogFocusManager by remember { mutableStateOf<androidx.compose.ui.focus.FocusManager?>(null) }
    fun closeDialog(action: () -> Unit) {
        dialogFocusManager?.clearFocus(force = true)
        focusManager.clearFocus(force = true)
        dialogView?.let { hideImeHard(it) }
        hideImeHard(hostView)
        action()
    }
    DisposableEffect(Unit) {
        onDispose {
            hideImeHard(hostView)
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onLocationPermissionResult(granted)
    }
    val currentCity = weatherState.selectedCity

    Dialog(
        onDismissRequest = { closeDialog(onDismiss) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val currentDialogView = LocalView.current
        val currentDialogFocusManager = LocalFocusManager.current
        SideEffect {
            dialogView = currentDialogView
            dialogFocusManager = currentDialogFocusManager
        }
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
                    onClick = { closeDialog(onDismiss) },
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
                                            .holdToActivate(
                                                shape = RoundedCornerShape(10.dp),
                                                onActivate = { closeDialog { onSelectCity(city) } },
                                            )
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
                .holdToActivate(
                    shape = RoundedCornerShape(10.dp),
                    onActivate = onSelectManual,
                )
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
                .holdToActivate(
                    shape = RoundedCornerShape(10.dp),
                    onActivate = onSelectAuto,
                )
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
internal fun MinimalSearchBar(
    query: String,
    isSearchActive: Boolean,
    fontColor: Color,
    textMeasurer: TextMeasurer,
    interactive: Boolean,
    tagPrefix: String,
    onQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onSearchAction: () -> Unit,
    onFocusChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    textRenderSpec: LauncherTextRenderSpec = LauncherTextRenderSpec.None,
) {
    val pillTextSpec = textRenderSpec
    val placeholderColor = if (fontColor == PureWhite) {
        SoftWhite.copy(alpha = 0.86f)
    } else {
        fontColor.copy(alpha = 0.78f)
    }
    val searchIconTint = if (fontColor == PureWhite) {
        SoftWhite.copy(alpha = 0.88f)
    } else {
        fontColor.copy(alpha = 0.82f)
    }
    val graphicStyleState = rememberUpdatedState(resolveGraphicOutlineStyle(textRenderSpec))
    val fontColorState = rememberUpdatedState(fontColor)
    val showCloseButton = interactive && isSearchActive
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val baseInputStyle = MaterialTheme.typography.headlineLarge
    val maxInputHeightPx = remember(density) { with(density) { 40.dp.roundToPx() }.coerceAtLeast(1) }
    val inputStyle = remember(baseInputStyle, maxInputHeightPx, textMeasurer) {
        computeAutoFitTextStyle(
            text = "Ag",
            baseStyle = baseInputStyle,
            maxWidthPx = 0,
            maxHeightPx = maxInputHeightPx,
            textMeasurer = textMeasurer,
            minScale = 0.70f,
        )
    }
    val inputTier = pillTextSpec.tierFor(inputStyle)
    val inputFillStyle = remember(inputStyle, fontColor, inputTier.shadow) {
        inputStyle.copy(
            color = fontColor,
            shadow = inputTier.shadow,
        )
    }
    val inputStrokeStyle = remember(inputStyle, inputTier.outlineStroke) {
        inputTier.outlineStroke?.let { stroke ->
            inputStyle.copy(drawStyle = stroke, shadow = null)
        }
    }
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .drawWithCache {
                val cornerRadiusPx = 24.dp.toPx()
                val innerBorderPx = 1.dp.toPx()
                val inset = innerBorderPx * 0.5f + 0.9.dp.toPx()
                val rectW = (size.width - inset * 2f).coerceAtLeast(1f)
                val rectH = (size.height - inset * 2f).coerceAtLeast(1f)
                val innerRadiusPx = (cornerRadiusPx - inset).coerceAtLeast(0f)
                val innerCorner = CornerRadius(innerRadiusPx, innerRadiusPx)
                val innerStroke = Stroke(width = innerBorderPx)

                onDrawBehind {
                    val graphicStyle = graphicStyleState.value
                    val currentFontColor = fontColorState.value
                    val outlineExtra = (1.6.dp.toPx() * graphicStyle.outlineWidthMultiplier)
                        .coerceIn(1.2f, inset * 2.2f)
                    val glowColor = graphicStyle.glowColor
                    if (glowColor != null) {
                        drawRoundRect(
                            color = glowColor,
                            topLeft = Offset(inset, inset),
                            size = Size(rectW, rectH),
                            cornerRadius = innerCorner,
                            style = Stroke(width = innerBorderPx + outlineExtra * 2.1f),
                        )
                    }
                    val shadowOffset = graphicStyle.shadowOffset
                    val shadowColor = graphicStyle.shadowColor
                    if (shadowOffset != null && shadowColor != null) {
                        val sx = shadowOffset.x.coerceIn(0.5f, 3f)
                        val sy = shadowOffset.y.coerceIn(0.5f, 3f)
                        drawRoundRect(
                            color = shadowColor,
                            topLeft = Offset(inset + sx, inset + sy),
                            size = Size(rectW, rectH),
                            cornerRadius = innerCorner,
                            style = innerStroke,
                        )
                    }
                    if (graphicStyle.hasOutline) {
                        drawRoundRect(
                            color = graphicStyle.outlineColor,
                            topLeft = Offset(inset, inset),
                            size = Size(rectW, rectH),
                            cornerRadius = innerCorner,
                            style = Stroke(width = innerBorderPx + outlineExtra),
                        )
                    }
                    drawRoundRect(
                        color = currentFontColor.copy(alpha = 0.58f),
                        topLeft = Offset(inset, inset),
                        size = Size(rectW, rectH),
                        cornerRadius = innerCorner,
                        style = innerStroke,
                    )
                }
            }
            .testTag("${tagPrefix}search_bar_container")
            .then(
                if (interactive) {
                    Modifier.pointerInput(searchFocusRequester, keyboardController) {
                        detectTapGestures {
                            runCatching { searchFocusRequester.requestFocus() }
                            keyboardController?.show()
                        }
                    }
                } else {
                    Modifier
                },
            )
            .padding(start = 14.dp, end = if (showCloseButton) 0.dp else 14.dp)
            .then(if (!interactive) Modifier.testTag("${tagPrefix}search_field") else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedVectorIcon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = searchIconTint,
            textRenderSpec = textRenderSpec,
            baseOutlineDp = 0.85.dp,
            modifier = Modifier
                .size(18.dp)
                .testTag("${tagPrefix}search_leading_icon"),
        )
        Spacer(modifier = Modifier.width(5.dp))
        BoxWithConstraints(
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
                    textRenderSpec = pillTextSpec,
                    minScale = 0.70f,
                    contentAlignment = Alignment.CenterStart,
                    textMeasurer = textMeasurer,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 3.dp),
                )
            }
            if (interactive) {
                var textFieldValueState by remember {
                    mutableStateOf(TextFieldValue(text = query, selection = TextRange(query.length)))
                }
                LaunchedEffect(query) {
                    if (textFieldValueState.text != query) {
                        textFieldValueState = TextFieldValue(
                            text = query,
                            selection = TextRange(query.length),
                        )
                    }
                }
                var lastTextValue by remember(query) { mutableStateOf(query) }
                val textFieldValue = if (textFieldValueState.text == query) {
                    textFieldValueState
                } else {
                    val coercedSel = TextRange(
                        textFieldValueState.selection.start.coerceIn(0, query.length),
                        textFieldValueState.selection.end.coerceIn(0, query.length),
                    )
                    val coercedComp = textFieldValueState.composition?.takeIf { it.end <= query.length }
                    textFieldValueState.copy(
                        text = query,
                        selection = coercedSel,
                        composition = coercedComp,
                    )
                }
                val scrollState = rememberScrollState()
                var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
                val boxMaxWidth = maxWidth
                val boxMaxWidthPx = constraints.maxWidth
                val innerMinWidth = (boxMaxWidth - 6.dp).coerceAtLeast(1.dp)

                LaunchedEffect(textFieldValue.selection, textLayoutResult, boxMaxWidthPx) {
                    val layout = textLayoutResult ?: return@LaunchedEffect
                    if (boxMaxWidthPx <= 0) return@LaunchedEffect
                    val padPx = with(density) { 3.dp.toPx() }
                    val cursorMarginPx = with(density) { 4.dp.toPx() }
                    val offset = textFieldValue.selection.end.coerceIn(0, textFieldValue.text.length)
                    val cursorRect = layout.getCursorRect(offset)
                    val cursorInBoxLeft = padPx + cursorRect.left
                    val cursorInBoxRight = padPx + cursorRect.right + cursorMarginPx
                    if (cursorInBoxRight > scrollState.value + boxMaxWidthPx) {
                        val target = (cursorInBoxRight - boxMaxWidthPx)
                            .roundToInt()
                            .coerceIn(0, scrollState.maxValue)
                        scrollState.scrollTo(target)
                    } else if (cursorInBoxLeft - padPx < scrollState.value) {
                        val target = (cursorInBoxLeft - padPx)
                            .roundToInt()
                            .coerceIn(0, scrollState.maxValue)
                        scrollState.scrollTo(target)
                    }
                }

                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { newValue ->
                        textFieldValueState = newValue
                        val changed = lastTextValue != newValue.text
                        lastTextValue = newValue.text
                        if (changed) {
                            onQueryChange(newValue.text)
                        }
                    },
                    singleLine = true,
                    textStyle = inputFillStyle,
                    cursorBrush = SolidColor(fontColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
                    onTextLayout = { textLayoutResult = it },
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(searchFocusRequester)
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                        .testTag("search_field"),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                                .horizontalScroll(scrollState),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(min = boxMaxWidth)
                                    .padding(horizontal = 3.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (inputStrokeStyle != null && textFieldValue.text.isNotEmpty()) {
                                    Text(
                                        text = textFieldValue.text,
                                        style = inputStrokeStyle,
                                        color = pillTextSpec.outlineColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                        modifier = Modifier
                                            .widthIn(min = innerMinWidth)
                                            .clearAndSetSemantics {},
                                    )
                                }
                                Box(
                                    modifier = Modifier.widthIn(min = innerMinWidth),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    innerTextField()
                                }
                            }
                        }
                    },
                )
            }
        }
        if (showCloseButton) {
            IconButton(
                onClick = onCloseSearch,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .testTag("clear_search_button"),
            ) {
                OutlinedVectorIcon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close_search),
                    tint = PureWhite,
                    textRenderSpec = textRenderSpec,
                    baseOutlineDp = 0.9.dp,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun AppActionsSheetContent(
    app: InstalledApp,
    homeIconStyle: HomeIconStyle,
    canAddMoreHomeApps: Boolean,
    homeAppLimit: Int,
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
                subtitle = if (!canAddMoreHomeApps) stringResource(R.string.home_limit_reached, homeAppLimit) else null,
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

@Composable
private fun GesturesHintCard(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = listOf(
        stringResource(R.string.gestures_hint_line_clock),
        stringResource(R.string.gestures_hint_line_battery),
        stringResource(R.string.gestures_hint_line_signal),
        stringResource(R.string.gestures_hint_line_gear),
        stringResource(R.string.gestures_hint_line_empty),
    )
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    Column(
        modifier = modifier
            .padding(horizontal = 10.dp, vertical = 16.dp)
            .widthIn(max = 500.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(ObsidianSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
            .pointerInput(Unit) {
                detectTapGestures { }
            }
            .testTag("gestures_hint_card")
            .padding(horizontal = 14.dp, vertical = 18.dp),
    ) {
        Text(
            text = stringResource(R.string.gestures_hint_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 24.sp,
                lineHeight = 30.sp,
            ),
            color = PureWhite,
            modifier = Modifier.testTag("gestures_hint_title"),
        )

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .clip(RoundedCornerShape(14.dp))
                .background(VoidBlack)
                .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 16.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
            ) {
                val availableWidthPx = (constraints.maxWidth - 4).coerceAtLeast(1)
                val baseLineStyle = MaterialTheme.typography.bodyLarge
                val lineFontSizeSp = remember(
                    lines,
                    availableWidthPx,
                    baseLineStyle,
                    density.density,
                    density.fontScale,
                ) {
                    val candidates = listOf(
                        17f, 16.5f, 16f, 15.5f, 15f,
                        14.5f, 14f, 13.5f, 13f, 12.5f,
                        12f, 11.5f, 11f, 10.5f, 10f,
                    )
                    candidates.firstOrNull { sizeSp ->
                        val candidateStyle = baseLineStyle.copy(
                            fontSize = sizeSp.sp,
                            lineHeight = (sizeSp * 1.35f).sp,
                        )
                        lines.all { line ->
                            val measured = textMeasurer.measure(
                                text = line,
                                style = candidateStyle,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE,
                                constraints = Constraints(maxWidth = availableWidthPx),
                            )
                            measured.lineCount == 1 && !measured.hasVisualOverflow
                        }
                    } ?: 10f
                }
                val lineStyle = baseLineStyle.copy(
                    fontSize = lineFontSizeSp.sp,
                    lineHeight = (lineFontSizeSp * 1.35f).sp,
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    lines.forEachIndexed { index, line ->
                        Text(
                            text = line,
                            style = lineStyle,
                            color = PureWhite,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gestures_hint_line_$index"),
                        )
                    }
                    Text(
                        text = stringResource(R.string.gestures_hint_line_hold),
                        style = lineStyle,
                        color = SoftWhite,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gestures_hint_line_hold"),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurfaceVariant)
                .border(
                    width = 1.dp,
                    color = PureWhite.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                )
                .clickable(onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("gestures_hint_confirm_button"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.gestures_hint_confirm),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                ),
                color = PureWhite,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BeerTipCard(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 20.dp)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(ObsidianSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
            .pointerInput(Unit) {
                detectTapGestures { }
            }
            .testTag("beer_tip_card")
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .clip(RoundedCornerShape(14.dp))
                .background(VoidBlack)
                .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.beer_tip_message),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 17.sp,
                    lineHeight = 24.sp,
                ),
                color = PureWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("beer_tip_message"),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurfaceVariant)
                .border(
                    width = 1.dp,
                    color = PureWhite.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                )
                .clickable(onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("beer_tip_confirm_button"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.gestures_hint_confirm),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                ),
                color = PureWhite,
                textAlign = TextAlign.Center,
            )
        }
    }
}

