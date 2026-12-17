package com.example.ui

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppsRepository
import com.example.data.AppLanguage
import com.example.data.BatteryIndicatorStyle
import com.example.data.CitySearchResult
import com.example.data.ClockSettings
import com.example.data.ClockSettingsRepository
import com.example.data.DEFAULT_ALPHABET_TEXT_SIZE_SP
import com.example.data.DEFAULT_ALPHABET_TOUCH_WIDTH_DP
import com.example.data.DEFAULT_ALPHABET_VIBRATION_ENABLED
import com.example.data.FontSettingsRepository
import com.example.data.GesturesHintRepository
import com.example.data.IndicatorColorRepository
import com.example.data.IndicatorColorSettings
import com.example.data.IndicatorPaletteColors
import com.example.data.IndicatorPalettePreset
import com.example.data.LanguageRepository
import com.example.data.LauncherFontOption
import com.example.data.LauncherFontSettings
import com.example.data.LauncherTextStyle
import com.example.data.DEFAULT_HOME_APPS_LIMIT
import com.example.data.MAX_ALPHABET_TEXT_SIZE_SP
import com.example.data.MAX_ALPHABET_TOUCH_WIDTH_DP
import com.example.data.MAX_TEXT_STYLE_STRENGTH
import com.example.data.MIN_ALPHABET_TEXT_SIZE_SP
import com.example.data.MIN_ALPHABET_TOUCH_WIDTH_DP
import com.example.data.MIN_HOME_APPS_LIMIT
import com.example.data.MIN_TEXT_STYLE_STRENGTH
import com.example.data.NoOpClockSettingsRepository
import com.example.data.NoOpFontSettingsRepository
import com.example.data.NoOpGesturesHintRepository
import com.example.data.NoOpIndicatorColorRepository
import com.example.data.NoOpLanguageRepository
import com.example.data.NoOpWallpaperRepository
import com.example.data.NoOpWeatherRepository
import com.example.data.OtherLauncher
import com.example.data.SignalIndicatorStyle
import com.example.data.StoredWeatherState
import com.example.data.VignetteSettings
import com.example.data.WallpaperCropSourceResult
import com.example.data.WallpaperCropTransform
import com.example.data.WallpaperLoadResult
import com.example.data.WallpaperRepository
import com.example.data.WallpaperSettings
import com.example.data.WeatherLocationMode
import com.example.data.WeatherRepository
import com.example.data.clampVignetteSettings
import com.example.data.formatThrowableDiagnostic
import android.os.SystemClock
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.model.StableList
import com.example.model.StableMap
import com.example.model.toStableList
import com.example.model.toStableMap
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class NiagaraIndexData(
    val railSymbols: StableList<Char> = StableList.empty(),
    val buckets: StableMap<Char, StableList<InstalledApp>> = StableMap.empty(),
)

@Immutable
data class CityPickerUiState(
    val isOpen: Boolean = false,
    val query: String = "",
    val results: StableList<CitySearchResult> = StableList.empty(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val searchError: Boolean = false,
    val isResolvingAutoLocation: Boolean = false,
)

@Immutable
data class LauncherUiState(
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val allApps: StableList<InstalledApp> = StableList.empty(),
    val homeApps: StableList<InstalledApp> = StableList.empty(),
    val allPinnedApps: StableList<InstalledApp> = StableList.empty(),
    val homeAppLimit: Int = DEFAULT_HOME_APPS_LIMIT,
    val filteredApps: StableList<InstalledApp> = StableList.empty(),
    val indexData: NiagaraIndexData = NiagaraIndexData(),
    val iconsReadyRevision: Int = 0,
    val selectedAppForMenu: InstalledApp? = null,
    val launchErrorAppLabel: String? = null,
    val weatherState: StoredWeatherState = StoredWeatherState(),
    val cityPickerState: CityPickerUiState = CityPickerUiState(),
    val homeIconStyle: HomeIconStyle = HomeIconStyle.SYSTEM,
    val wallpaperSettings: WallpaperSettings = WallpaperSettings(),
    val wallpaperBitmap: ImageBitmap? = null,
    val wallpaperErrorMessage: String? = null,
    val isWallpaperLoading: Boolean = false,
    val wallpaperCropSession: WallpaperCropSession? = null,
    val indicatorColorSettings: IndicatorColorSettings = IndicatorColorSettings(),
    val fontSettings: LauncherFontSettings = LauncherFontSettings(),
    val clockSettings: ClockSettings = ClockSettings(),
    val showGesturesHint: Boolean = false,
    val showBeerTip: Boolean = false,
    val currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    val otherLauncherChoices: StableList<OtherLauncher>? = null,
    val otherLauncherNotFoundError: Boolean = false,
) {
    internal val pinnedAppsForOrdering: StableList<InstalledApp>
        get() = if (allPinnedApps.isNotEmpty()) allPinnedApps else homeApps

    val canAddMoreHomeApps: Boolean
        get() = maxOf(homeApps.size, allPinnedApps.size) < homeAppLimit.coerceAtLeast(MIN_HOME_APPS_LIMIT)
}

class LauncherViewModel(
    private val repository: AppsRepository,
    private val weatherRepository: WeatherRepository = NoOpWeatherRepository,
    private val wallpaperRepository: WallpaperRepository = NoOpWallpaperRepository,
    private val indicatorColorRepository: IndicatorColorRepository = NoOpIndicatorColorRepository,
    private val fontSettingsRepository: FontSettingsRepository = NoOpFontSettingsRepository,
    private val clockSettingsRepository: ClockSettingsRepository = NoOpClockSettingsRepository,
    private val gesturesHintRepository: GesturesHintRepository = NoOpGesturesHintRepository,
    private val languageRepository: LanguageRepository = NoOpLanguageRepository,
) : ViewModel() {

    private val rawApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val isLoading = MutableStateFlow(true)
    private val homeAppLimit = MutableStateFlow(DEFAULT_HOME_APPS_LIMIT)
    private val searchQuery = MutableStateFlow("")
    private val selectedAppForMenu = MutableStateFlow<InstalledApp?>(null)
    private val launchErrorAppLabel = MutableStateFlow<String?>(null)
    private val iconsReadyRevision = MutableStateFlow(0)
    private val cityPickerState = MutableStateFlow(CityPickerUiState())
    private val liveWallpaperAdjustments = MutableStateFlow<Triple<Float, Float, Float>?>(null)
    private val liveVignetteSettings = MutableStateFlow<VignetteSettings?>(null)
    private val liveFontColor = MutableStateFlow<Color?>(null)
    private val liveTextStyleStrength = MutableStateFlow<Float?>(null)
    private val liveAlphabetSettings = MutableStateFlow<Pair<Float, Float>?>(null)
    private val liveAlphabetVibration = MutableStateFlow<Boolean?>(null)
    private val liveCustomIndicatorColors = MutableStateFlow<IndicatorPaletteColors?>(null)
    private val liveBatteryPreviewPercent = MutableStateFlow<Int?>(null)
    private val liveWifiPreviewPercent = MutableStateFlow<Int?>(null)
    private val liveMobilePreviewPercent = MutableStateFlow<Int?>(null)
    private val wallpaperErrorMessage = MutableStateFlow<String?>(null)
    private val isWallpaperLoading = MutableStateFlow(false)
    private val wallpaperCropSession = MutableStateFlow<WallpaperCropSession?>(null)
    private val gesturesHintDismissedLocal = MutableStateFlow(false)
    private val beerTipDismissedLocal = MutableStateFlow(false)
    private val otherLauncherChoices = MutableStateFlow<StableList<OtherLauncher>?>(null)
    private val otherLauncherNotFoundError = MutableStateFlow(false)
    private var citySearchJob: Job? = null
    private var wallpaperSaveJob: Job? = null
    private var vignetteSaveJob: Job? = null
    private var fontColorSaveJob: Job? = null
    private var textStyleStrengthSaveJob: Job? = null
    private var alphabetSaveJob: Job? = null
    private var customIndicatorSaveJob: Job? = null
    private var batteryPreviewSaveJob: Job? = null
    private var wifiPreviewSaveJob: Job? = null
    private var mobilePreviewSaveJob: Job? = null
    private var wallpaperLoadJob: Job? = null
    private var lastRefreshElapsedMs: Long = 0L

    // Chosen home apps (preserving full saved order, displaying up to adaptive limit, ignoring uninstalled) and index buckets
    private val baseAppsState = combine(
        isLoading,
        rawApps,
        repository.homeAppKeys,
        homeAppLimit,
    ) { loading, apps, savedHomeKeys, limit ->
        val effectiveLimit = limit.coerceAtLeast(MIN_HOME_APPS_LIMIT)
        val installedByKey = apps.associateBy { it.componentKey }
        val allPinnedApps = savedHomeKeys
            .asSequence()
            .mapNotNull { installedByKey[it] }
            .distinctBy { it.componentKey }
            .map { it.copy(isPinned = true) }
            .toList()
            .toStableList()
        val homeApps = allPinnedApps
            .take(effectiveLimit)
            .toStableList()
        val chosenSet = allPinnedApps.mapTo(HashSet(allPinnedApps.size)) { it.componentKey }
        val updatedApps = apps.map { app ->
            if (app.componentKey in chosenSet) app.copy(isPinned = true) else app
        }.toStableList()
        val indexData = buildNiagaraIndexData(updatedApps, homeApps)
        BaseAppsSnapshot(
            loading = loading,
            allApps = updatedApps,
            homeApps = homeApps,
            allPinnedApps = allPinnedApps,
            homeAppLimit = effectiveLimit,
            indexData = indexData,
        )
    }

    private val filteredAppsState = combine(
        baseAppsState,
        searchQuery,
    ) { base, query ->
        val trimmedQuery = query.trim()
        val filtered = if (trimmedQuery.isEmpty()) {
            StableList.empty()
        } else {
            base.allApps
                .filter { app ->
                    app.label.contains(trimmedQuery, ignoreCase = true) ||
                        app.packageName.contains(trimmedQuery, ignoreCase = true)
                }
                .sortedWith(
                    compareBy<InstalledApp>(
                        { !it.label.startsWith(trimmedQuery, ignoreCase = true) },
                        { !it.label.contains(trimmedQuery, ignoreCase = true) },
                    ),
                )
                .toStableList()
        }
        Pair(base, filtered)
    }

    private val weatherUiBundle = combine(
        weatherRepository.weatherState,
        cityPickerState,
    ) { stored, picker ->
        Pair(stored, picker)
    }

    private val wallpaperStatusBundle = combine(
        liveWallpaperAdjustments,
        liveVignetteSettings,
        wallpaperErrorMessage,
        isWallpaperLoading,
        wallpaperCropSession,
    ) { live, liveVignette, errorMsg, loadingWallpaper, cropSession ->
        WallpaperStatusBundle(
            liveAdjustments = live,
            liveVignette = liveVignette,
            errorMessage = errorMsg,
            isLoading = loadingWallpaper,
            cropSession = cropSession,
        )
    }

    private val wallpaperUiBundle = combine(
        wallpaperRepository.settings,
        wallpaperRepository.wallpaperBitmap,
        wallpaperStatusBundle,
    ) { storedSettings, bitmap, status ->
        val live = status.liveAdjustments
        val liveVignette = status.liveVignette
        val effectiveSettings = storedSettings.copy(
            brightness = live?.first ?: storedSettings.brightness,
            saturation = live?.second ?: storedSettings.saturation,
            contrast = live?.third ?: storedSettings.contrast,
            vignette = liveVignette ?: storedSettings.vignette,
        )
        WallpaperUiBundle(
            settings = effectiveSettings,
            bitmap = bitmap,
            errorMessage = status.errorMessage,
            isLoading = status.isLoading,
            cropSession = status.cropSession,
        )
    }

    private val metaUiState = combine(
        iconsReadyRevision,
        selectedAppForMenu,
        launchErrorAppLabel,
        weatherUiBundle,
        repository.homeIconStyle,
    ) { iconRev, menuApp, errorLabel, (weather, picker), iconStyle ->
        MetaUiBundle(
            iconsReadyRevision = iconRev,
            selectedAppForMenu = menuApp,
            launchErrorAppLabel = errorLabel,
            weatherState = weather,
            cityPickerState = picker,
            homeIconStyle = iconStyle,
        )
    }

    private data class LiveFontOverrides(
        val fontColor: Color?,
        val textStyleStrength: Float?,
        val alphabetSizeAndWidth: Pair<Float, Float>?,
        val alphabetVibrationEnabled: Boolean?,
    )

    private val liveFontOverridesBundle = combine(
        liveFontColor,
        liveTextStyleStrength,
        liveAlphabetSettings,
        liveAlphabetVibration,
    ) { liveFont, liveStrength, liveAlphabet, liveVibration ->
        LiveFontOverrides(liveFont, liveStrength, liveAlphabet, liveVibration)
    }

    private val showGesturesHintFlow = combine(
        gesturesHintRepository.isDismissed,
        gesturesHintDismissedLocal,
    ) { persistedDismissed, localDismissed ->
        !persistedDismissed && !localDismissed
    }

    private val showBeerTipFlow = combine(
        gesturesHintRepository.isBeerTipDismissed,
        beerTipDismissedLocal,
    ) { persistedDismissed, localDismissed ->
        !persistedDismissed && !localDismissed
    }

    private data class ClockHintAndLanguage(
        val clockSettings: ClockSettings,
        val showGesturesHint: Boolean,
        val showBeerTip: Boolean,
        val language: AppLanguage,
    )

    private val clockAndHintBundle = combine(
        clockSettingsRepository.settings,
        showGesturesHintFlow,
        showBeerTipFlow,
        languageRepository.language,
    ) { clockSettings, showGesturesHint, showBeerTip, language ->
        ClockHintAndLanguage(clockSettings, showGesturesHint, showBeerTip, language)
    }

    private data class LiveIndicatorOverrides(
        val customColors: IndicatorPaletteColors?,
        val batteryPreviewPercent: Int?,
        val wifiPreviewPercent: Int?,
        val mobilePreviewPercent: Int?,
    )

    private val liveIndicatorOverridesBundle = combine(
        liveCustomIndicatorColors,
        liveBatteryPreviewPercent,
        liveWifiPreviewPercent,
        liveMobilePreviewPercent,
    ) { customColors, batteryPreview, wifiPreview, mobilePreview ->
        LiveIndicatorOverrides(
            customColors = customColors,
            batteryPreviewPercent = batteryPreview,
            wifiPreviewPercent = wifiPreview,
            mobilePreviewPercent = mobilePreview,
        )
    }

    private val appearanceUiBundle = combine(
        indicatorColorRepository.settings,
        fontSettingsRepository.settings,
        liveIndicatorOverridesBundle,
        liveFontOverridesBundle,
        clockAndHintBundle,
    ) { indicatorColors, fontSettings, liveIndicator, liveFontOverrides, clockAndHint ->
        val withCustom = if (liveIndicator.customColors != null) {
            indicatorColors.copy(
                selectedPreset = IndicatorPalettePreset.CUSTOM,
                customColors = liveIndicator.customColors,
            )
        } else {
            indicatorColors
        }
        val effectiveIndicator = withCustom.copy(
            batteryPreviewPercent = liveIndicator.batteryPreviewPercent ?: indicatorColors.batteryPreviewPercent,
            wifiPreviewPercent = liveIndicator.wifiPreviewPercent ?: indicatorColors.wifiPreviewPercent,
            mobilePreviewPercent = liveIndicator.mobilePreviewPercent ?: indicatorColors.mobilePreviewPercent,
        )
        val effectiveFont = fontSettings.copy(
            fontColor = liveFontOverrides.fontColor ?: fontSettings.fontColor,
            textStyleStrength = liveFontOverrides.textStyleStrength ?: fontSettings.textStyleStrength,
            alphabetTextSizeSp = liveFontOverrides.alphabetSizeAndWidth?.first ?: fontSettings.alphabetTextSizeSp,
            alphabetTouchWidthDp = liveFontOverrides.alphabetSizeAndWidth?.second ?: fontSettings.alphabetTouchWidthDp,
            alphabetVibrationEnabled = liveFontOverrides.alphabetVibrationEnabled ?: fontSettings.alphabetVibrationEnabled,
        )
        AppearanceUiBundle(
            indicatorColors = effectiveIndicator,
            fontSettings = effectiveFont,
            clockSettings = clockAndHint.clockSettings,
            showGesturesHint = clockAndHint.showGesturesHint,
            showBeerTip = clockAndHint.showBeerTip,
            currentLanguage = clockAndHint.language,
        )
    }

    private val otherLauncherUiBundle = combine(
        otherLauncherChoices,
        otherLauncherNotFoundError,
    ) { choices, notFound ->
        Pair(choices, notFound)
    }

    private val queryAndLauncherBundle = combine(
        searchQuery,
        otherLauncherUiBundle,
    ) { query, (choices, notFound) ->
        QueryAndLauncherBundle(
            searchQuery = query,
            otherLauncherChoices = choices,
            otherLauncherNotFoundError = notFound,
        )
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        filteredAppsState,
        queryAndLauncherBundle,
        metaUiState,
        wallpaperUiBundle,
        appearanceUiBundle,
    ) { (base, filtered), queryAndLauncher, meta, wallpaper, appearance ->
        LauncherUiState(
            isLoading = base.loading,
            searchQuery = queryAndLauncher.searchQuery,
            allApps = base.allApps,
            homeApps = base.homeApps,
            allPinnedApps = base.allPinnedApps,
            homeAppLimit = base.homeAppLimit,
            filteredApps = filtered,
            indexData = base.indexData,
            iconsReadyRevision = meta.iconsReadyRevision,
            selectedAppForMenu = meta.selectedAppForMenu,
            launchErrorAppLabel = meta.launchErrorAppLabel,
            weatherState = meta.weatherState,
            cityPickerState = meta.cityPickerState,
            homeIconStyle = meta.homeIconStyle,
            wallpaperSettings = wallpaper.settings,
            wallpaperBitmap = wallpaper.bitmap,
            wallpaperErrorMessage = wallpaper.errorMessage,
            isWallpaperLoading = wallpaper.isLoading,
            wallpaperCropSession = wallpaper.cropSession,
            indicatorColorSettings = appearance.indicatorColors,
            fontSettings = appearance.fontSettings,
            clockSettings = appearance.clockSettings,
            showGesturesHint = appearance.showGesturesHint,
            showBeerTip = appearance.showBeerTip,
            currentLanguage = appearance.currentLanguage,
            otherLauncherChoices = queryAndLauncher.otherLauncherChoices,
            otherLauncherNotFoundError = queryAndLauncher.otherLauncherNotFoundError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState(
            currentLanguage = languageRepository.getResolvedLanguageBlocking(),
        ),
    )

    init {
        refreshAll()
        refreshWeatherIfStale()
    }

    fun refreshAll() {
        lastRefreshElapsedMs = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
        viewModelScope.launch {
            if (rawApps.value.isEmpty()) {
                isLoading.value = true
            }
            val apps = repository.loadInstalledApps()
            if (apps != rawApps.value) {
                rawApps.value = apps
            }
            isLoading.value = false
            val homeKeys = uiState.value.pinnedAppsForOrdering
                .takeIf { it.isNotEmpty() }
                ?.mapTo(HashSet()) { it.componentKey }
                ?: runCatching { repository.homeAppKeys.first().toHashSet() }.getOrDefault(emptySet())
            if (homeKeys.isNotEmpty()) {
                val homeFirst = ArrayList<InstalledApp>(homeKeys.size)
                val rest = ArrayList<InstalledApp>(apps.size)
                for (app in apps) {
                    if (app.componentKey in homeKeys) homeFirst.add(app) else rest.add(app)
                }
                if (homeFirst.isNotEmpty() && repository.preloadAppIconsChanged(homeFirst)) {
                    iconsReadyRevision.value += 1
                }
                if (rest.isNotEmpty() && repository.preloadAppIconsChanged(rest)) {
                    iconsReadyRevision.value += 1
                }
            } else {
                if (repository.preloadAppIconsChanged(apps)) {
                    iconsReadyRevision.value += 1
                }
            }
        }
    }

    fun refreshOnResume() {
        if (isWallpaperLoading.value) return
        val now = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
        if (rawApps.value.isEmpty() || now - lastRefreshElapsedMs >= 120_000L) {
            refreshAll()
        }
    }

    fun getCachedAppIcon(app: InstalledApp): ImageBitmap? {
        return repository.getCachedAppIcon(app)
    }

    fun getCachedAppColor(app: InstalledApp): Color? {
        return repository.getCachedAppColor(app)
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun clearSearch() {
        searchQuery.value = ""
    }

    fun launchApp(app: InstalledApp) {
        val launched = repository.launchApp(app)
        if (launched) {
            searchQuery.value = ""
            selectedAppForMenu.value = null
        } else {
            launchErrorAppLabel.value = app.label
        }
    }

    fun launchTopMatch() {
        val topMatch = uiState.value.filteredApps.firstOrNull() ?: return
        launchApp(topMatch)
    }

    fun onHomeAppLimitChanged(limit: Int) {
        val clamped = limit.coerceAtLeast(MIN_HOME_APPS_LIMIT)
        if (homeAppLimit.value != clamped) {
            homeAppLimit.value = clamped
        }
    }

    fun addToHomeScreen(app: InstalledApp) {
        val state = uiState.value
        val currentLimit = state.homeAppLimit.coerceAtLeast(MIN_HOME_APPS_LIMIT)
        if (state.pinnedAppsForOrdering.size >= currentLimit) {
            selectedAppForMenu.value = null
            return
        }
        viewModelScope.launch {
            repository.addHomeApp(app.componentKey, currentLimit)
            selectedAppForMenu.value = null
        }
    }

    fun removeFromHomeScreen(app: InstalledApp) {
        viewModelScope.launch {
            repository.removeHomeApp(app.componentKey)
            selectedAppForMenu.value = null
        }
    }

    fun moveHomeAppUp(app: InstalledApp) {
        val current = uiState.value.pinnedAppsForOrdering.map { it.componentKey }.toMutableList()
        val index = current.indexOf(app.componentKey)
        if (index <= 0) return
        val previous = current[index - 1]
        current[index - 1] = current[index]
        current[index] = previous
        persistHomeOrder(current)
    }

    fun moveHomeAppDown(app: InstalledApp) {
        val current = uiState.value.pinnedAppsForOrdering.map { it.componentKey }.toMutableList()
        val index = current.indexOf(app.componentKey)
        if (index < 0 || index >= current.lastIndex) return
        val next = current[index + 1]
        current[index + 1] = current[index]
        current[index] = next
        persistHomeOrder(current)
    }

    fun moveHomeAppToTop(app: InstalledApp) {
        val current = uiState.value.pinnedAppsForOrdering.map { it.componentKey }.toMutableList()
        val index = current.indexOf(app.componentKey)
        if (index <= 0) return
        val target = current.removeAt(index)
        current.add(0, target)
        persistHomeOrder(current)
    }

    fun moveHomeAppToEnd(app: InstalledApp) {
        val current = uiState.value.pinnedAppsForOrdering.map { it.componentKey }.toMutableList()
        val index = current.indexOf(app.componentKey)
        if (index < 0 || index >= current.lastIndex) return
        val target = current.removeAt(index)
        current.add(target)
        persistHomeOrder(current)
    }

    private fun persistHomeOrder(orderedKeys: List<String>) {
        selectedAppForMenu.value = null
        viewModelScope.launch {
            repository.saveHomeAppOrder(orderedKeys)
        }
    }

    fun openAppInfo(app: InstalledApp) {
        selectedAppForMenu.value = null
        repository.openAppInfo(app.packageName)
    }

    fun uninstallApp(app: InstalledApp) {
        selectedAppForMenu.value = null
        repository.uninstallApp(app.packageName)
    }

    fun selectAppForMenu(app: InstalledApp?) {
        selectedAppForMenu.value = app
    }

    fun setHomeIconStyle(style: HomeIconStyle) {
        viewModelScope.launch {
            repository.setHomeIconStyle(style)
        }
    }

    fun onWallpaperSelected(uri: Uri) {
        wallpaperErrorMessage.value = null
        isWallpaperLoading.value = true
        wallpaperLoadJob?.cancel()
        wallpaperLoadJob = viewModelScope.launch {
            try {
                val result = try {
                    wallpaperRepository.preparePendingSourceFromUri(uri)
                } catch (t: Throwable) {
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    WallpaperCropSourceResult.Failure(formatThrowableDiagnostic(t))
                }
                when (result) {
                    is WallpaperCropSourceResult.Ready -> {
                        wallpaperCropSession.value = WallpaperCropSession(
                            bitmap = result.bitmap,
                            sourceWidth = result.width,
                            sourceHeight = result.height,
                            fromPendingSource = result.fromPendingSource,
                            initialTransform = WallpaperCropTransform(),
                        )
                    }
                    is WallpaperCropSourceResult.Failure -> {
                        wallpaperErrorMessage.value = result.errorDetail
                    }
                }
            } finally {
                isWallpaperLoading.value = false
            }
        }
    }

    fun onOpenExistingWallpaperCrop() {
        if (!uiState.value.wallpaperSettings.hasWallpaper) return
        wallpaperErrorMessage.value = null
        isWallpaperLoading.value = true
        wallpaperLoadJob?.cancel()
        wallpaperLoadJob = viewModelScope.launch {
            try {
                val result = try {
                    wallpaperRepository.loadExistingSourceForCrop()
                } catch (t: Throwable) {
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    WallpaperCropSourceResult.Failure(formatThrowableDiagnostic(t))
                }
                when (result) {
                    is WallpaperCropSourceResult.Ready -> {
                        wallpaperCropSession.value = WallpaperCropSession(
                            bitmap = result.bitmap,
                            sourceWidth = result.width,
                            sourceHeight = result.height,
                            fromPendingSource = false,
                            initialTransform = uiState.value.wallpaperSettings.cropTransform,
                        )
                    }
                    is WallpaperCropSourceResult.Failure -> {
                        wallpaperErrorMessage.value = result.errorDetail
                    }
                }
            } finally {
                isWallpaperLoading.value = false
            }
        }
    }

    fun onConfirmWallpaperCrop(
        transform: WallpaperCropTransform,
        targetWidthPx: Int,
        targetHeightPx: Int,
    ) {
        val session = wallpaperCropSession.value ?: return
        wallpaperErrorMessage.value = null
        isWallpaperLoading.value = true
        wallpaperLoadJob?.cancel()
        wallpaperLoadJob = viewModelScope.launch {
            try {
                val result = try {
                    wallpaperRepository.applyCroppedWallpaper(
                        transform = transform,
                        fromPendingSource = session.fromPendingSource,
                        targetWidthPx = targetWidthPx,
                        targetHeightPx = targetHeightPx,
                    )
                } catch (t: Throwable) {
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    WallpaperLoadResult.Failure(formatThrowableDiagnostic(t))
                }
                wallpaperCropSession.value = null
                if (result is WallpaperLoadResult.Failure) {
                    wallpaperErrorMessage.value = result.errorDetail
                }
            } finally {
                isWallpaperLoading.value = false
            }
        }
    }

    fun onCancelWallpaperCrop() {
        val session = wallpaperCropSession.value ?: return
        wallpaperCropSession.value = null
        if (session.fromPendingSource) {
            viewModelScope.launch {
                wallpaperRepository.discardPendingWallpaperSource()
            }
        }
    }

    fun onWallpaperPickFailed(errorDetail: String) {
        wallpaperErrorMessage.value = errorDetail
    }

    fun clearWallpaperError() {
        wallpaperErrorMessage.value = null
    }

    fun onRemoveWallpaper() {
        wallpaperSaveJob?.cancel()
        liveWallpaperAdjustments.value = null
        wallpaperCropSession.value = null
        wallpaperErrorMessage.value = null
        viewModelScope.launch {
            wallpaperRepository.removeWallpaper()
        }
    }

    fun onWallpaperAdjustmentsChanged(
        brightness: Float? = null,
        saturation: Float? = null,
        contrast: Float? = null,
        persistNow: Boolean,
    ) {
        val currentLive = liveWallpaperAdjustments.value
        val currentStored = uiState.value.wallpaperSettings
        val baseB = currentLive?.first ?: currentStored.brightness
        val baseS = currentLive?.second ?: currentStored.saturation
        val baseC = currentLive?.third ?: currentStored.contrast
        val clampedB = (brightness ?: baseB).coerceIn(WallpaperSettings.MIN_BRIGHTNESS, WallpaperSettings.MAX_BRIGHTNESS)
        val clampedS = (saturation ?: baseS).coerceIn(WallpaperSettings.MIN_SATURATION, WallpaperSettings.MAX_SATURATION)
        val clampedC = (contrast ?: baseC).coerceIn(WallpaperSettings.MIN_CONTRAST, WallpaperSettings.MAX_CONTRAST)
        val target = Triple(clampedB, clampedS, clampedC)
        liveWallpaperAdjustments.value = target
        wallpaperSaveJob?.cancel()
        if (!persistNow) return
        wallpaperSaveJob = viewModelScope.launch {
            wallpaperRepository.saveAdjustments(clampedB, clampedS, clampedC)
            if (liveWallpaperAdjustments.value == target) {
                liveWallpaperAdjustments.value = null
            }
        }
    }

    fun onResetWallpaperAdjustments() {
        wallpaperSaveJob?.cancel()
        liveWallpaperAdjustments.value = Triple(
            WallpaperSettings.DEFAULT_BRIGHTNESS,
            WallpaperSettings.DEFAULT_SATURATION,
            WallpaperSettings.DEFAULT_CONTRAST,
        )
        viewModelScope.launch {
            wallpaperRepository.resetAdjustments()
            liveWallpaperAdjustments.value = null
        }
    }

    fun onVignetteChanged(vignette: VignetteSettings, persistNow: Boolean) {
        val clamped = clampVignetteSettings(vignette)
        liveVignetteSettings.value = clamped
        vignetteSaveJob?.cancel()
        if (!persistNow) return
        vignetteSaveJob = viewModelScope.launch {
            wallpaperRepository.saveVignette(clamped)
            if (liveVignetteSettings.value == clamped) {
                liveVignetteSettings.value = null
            }
        }
    }

    fun onResetVignette() {
        vignetteSaveJob?.cancel()
        liveVignetteSettings.value = VignetteSettings()
        viewModelScope.launch {
            wallpaperRepository.resetVignette()
            liveVignetteSettings.value = null
        }
    }

    fun onSelectIndicatorPreset(preset: IndicatorPalettePreset) {
        customIndicatorSaveJob?.cancel()
        liveCustomIndicatorColors.value = null
        viewModelScope.launch {
            indicatorColorRepository.selectPreset(preset)
        }
    }

    fun onUpdateCustomIndicatorColors(colors: IndicatorPaletteColors) {
        onUpdateCustomIndicatorColorsChange(colors, persistNow = true)
    }

    fun onUpdateCustomIndicatorColorsChange(colors: IndicatorPaletteColors, persistNow: Boolean) {
        liveCustomIndicatorColors.value = colors
        customIndicatorSaveJob?.cancel()
        if (!persistNow) return
        customIndicatorSaveJob = viewModelScope.launch {
            indicatorColorRepository.updateCustomColors(colors)
            if (liveCustomIndicatorColors.value == colors) {
                liveCustomIndicatorColors.value = null
            }
        }
    }

    fun onResetIndicatorColors() {
        customIndicatorSaveJob?.cancel()
        liveCustomIndicatorColors.value = null
        viewModelScope.launch {
            indicatorColorRepository.resetToClassic()
        }
    }

    fun onSelectBatteryStyle(style: BatteryIndicatorStyle) {
        viewModelScope.launch {
            indicatorColorRepository.selectBatteryStyle(style)
        }
    }

    fun onSelectWifiStyle(style: SignalIndicatorStyle) {
        viewModelScope.launch {
            indicatorColorRepository.selectWifiStyle(style)
        }
    }

    fun onSelectMobileSignalStyle(style: SignalIndicatorStyle) {
        viewModelScope.launch {
            indicatorColorRepository.selectMobileSignalStyle(style)
        }
    }

    fun onUpdateBatteryPreviewPercent(percent: Int, persistNow: Boolean) {
        val clamped = percent.coerceIn(0, 100)
        liveBatteryPreviewPercent.value = clamped
        batteryPreviewSaveJob?.cancel()
        if (!persistNow) return
        batteryPreviewSaveJob = viewModelScope.launch {
            indicatorColorRepository.updateBatteryPreviewPercent(clamped)
            if (liveBatteryPreviewPercent.value == clamped) {
                liveBatteryPreviewPercent.value = null
            }
        }
    }

    fun onUpdateWifiPreviewPercent(percent: Int, persistNow: Boolean) {
        val clamped = percent.coerceIn(0, 100)
        liveWifiPreviewPercent.value = clamped
        wifiPreviewSaveJob?.cancel()
        if (!persistNow) return
        wifiPreviewSaveJob = viewModelScope.launch {
            indicatorColorRepository.updateWifiPreviewPercent(clamped)
            if (liveWifiPreviewPercent.value == clamped) {
                liveWifiPreviewPercent.value = null
            }
        }
    }

    fun onUpdateMobilePreviewPercent(percent: Int, persistNow: Boolean) {
        val clamped = percent.coerceIn(0, 100)
        liveMobilePreviewPercent.value = clamped
        mobilePreviewSaveJob?.cancel()
        if (!persistNow) return
        mobilePreviewSaveJob = viewModelScope.launch {
            indicatorColorRepository.updateMobilePreviewPercent(clamped)
            if (liveMobilePreviewPercent.value == clamped) {
                liveMobilePreviewPercent.value = null
            }
        }
    }

    fun onSelectFont(option: LauncherFontOption) {
        viewModelScope.launch {
            fontSettingsRepository.selectFont(option)
        }
    }

    fun onUpdateFontColor(color: Color) {
        onUpdateFontColorChange(color, persistNow = true)
    }

    fun onUpdateFontColorChange(color: Color, persistNow: Boolean) {
        liveFontColor.value = color
        fontColorSaveJob?.cancel()
        if (!persistNow) return
        fontColorSaveJob = viewModelScope.launch {
            fontSettingsRepository.updateFontColor(color)
            if (liveFontColor.value == color) {
                liveFontColor.value = null
            }
        }
    }

    fun onSelectTextStyle(style: LauncherTextStyle) {
        viewModelScope.launch {
            fontSettingsRepository.selectTextStyle(style)
        }
    }

    fun onUpdateTextStyleStrengthChange(strength: Float, persistNow: Boolean) {
        val clamped = strength.coerceIn(MIN_TEXT_STYLE_STRENGTH, MAX_TEXT_STYLE_STRENGTH)
        liveTextStyleStrength.value = clamped
        textStyleStrengthSaveJob?.cancel()
        if (!persistNow) return
        textStyleStrengthSaveJob = viewModelScope.launch {
            fontSettingsRepository.updateTextStyleStrength(clamped)
            if (liveTextStyleStrength.value == clamped) {
                liveTextStyleStrength.value = null
            }
        }
    }

    fun onResetFontSettings() {
        fontColorSaveJob?.cancel()
        textStyleStrengthSaveJob?.cancel()
        liveFontColor.value = PureWhite
        liveTextStyleStrength.value = null
        viewModelScope.launch {
            fontSettingsRepository.resetToDefault()
            liveFontColor.value = null
        }
    }

    fun onUpdateAlphabetSettingsChange(
        textSizeSp: Float? = null,
        touchWidthDp: Float? = null,
        persistNow: Boolean,
    ) {
        val currentLive = liveAlphabetSettings.value
        val currentStored = uiState.value.fontSettings
        val baseSize = currentLive?.first ?: currentStored.alphabetTextSizeSp
        val baseWidth = currentLive?.second ?: currentStored.alphabetTouchWidthDp
        val clampedSize = (textSizeSp ?: baseSize).coerceIn(MIN_ALPHABET_TEXT_SIZE_SP, MAX_ALPHABET_TEXT_SIZE_SP)
        val clampedWidth = (touchWidthDp ?: baseWidth).coerceIn(MIN_ALPHABET_TOUCH_WIDTH_DP, MAX_ALPHABET_TOUCH_WIDTH_DP)
        val target = clampedSize to clampedWidth
        liveAlphabetSettings.value = target
        alphabetSaveJob?.cancel()
        if (!persistNow) return
        alphabetSaveJob = viewModelScope.launch {
            fontSettingsRepository.updateAlphabetSettings(clampedSize, clampedWidth)
            if (liveAlphabetSettings.value == target) {
                liveAlphabetSettings.value = null
            }
        }
    }

    fun onSetAlphabetVibration(enabled: Boolean) {
        liveAlphabetVibration.value = enabled
        viewModelScope.launch {
            fontSettingsRepository.updateAlphabetVibration(enabled)
            if (liveAlphabetVibration.value == enabled) {
                liveAlphabetVibration.value = null
            }
        }
    }

    fun onResetAlphabetSettings() {
        alphabetSaveJob?.cancel()
        liveAlphabetSettings.value = DEFAULT_ALPHABET_TEXT_SIZE_SP to DEFAULT_ALPHABET_TOUCH_WIDTH_DP
        liveAlphabetVibration.value = DEFAULT_ALPHABET_VIBRATION_ENABLED
        viewModelScope.launch {
            fontSettingsRepository.resetAlphabetSettings()
            liveAlphabetSettings.value = null
            if (liveAlphabetVibration.value == DEFAULT_ALPHABET_VIBRATION_ENABLED) {
                liveAlphabetVibration.value = null
            }
        }
    }

    fun onSetClock12Hour(enabled: Boolean) {
        viewModelScope.launch {
            clockSettingsRepository.set12Hour(enabled)
        }
    }

    fun onSetClockShowSeconds(enabled: Boolean) {
        viewModelScope.launch {
            clockSettingsRepository.setShowSeconds(enabled)
        }
    }

    fun onSetClockShowDateNearClock(enabled: Boolean) {
        viewModelScope.launch {
            clockSettingsRepository.setShowDateNearClock(enabled)
        }
    }

    fun onResetClockSettings() {
        viewModelScope.launch {
            clockSettingsRepository.resetToDefault()
        }
    }

    fun onDismissGesturesHint() {
        gesturesHintDismissedLocal.value = true
        viewModelScope.launch {
            gesturesHintRepository.dismiss()
        }
    }

    fun onDismissBeerTip() {
        beerTipDismissedLocal.value = true
        viewModelScope.launch {
            gesturesHintRepository.dismissBeerTip()
        }
    }

    suspend fun setLanguageAndAwait(language: AppLanguage) {
        languageRepository.setLanguage(language)
    }

    fun onSelectLanguage(language: AppLanguage) {
        viewModelScope.launch {
            languageRepository.setLanguage(language)
        }
    }

    fun dismissError() {
        launchErrorAppLabel.value = null
    }

    fun requestSwitchToOtherLauncher() {
        val launchers = repository.findOtherLaunchers()
        when (launchers.size) {
            0 -> {
                otherLauncherChoices.value = null
                otherLauncherNotFoundError.value = true
            }
            1 -> {
                otherLauncherChoices.value = null
                if (!repository.launchOtherLauncher(launchers[0])) {
                    otherLauncherNotFoundError.value = true
                }
            }
            else -> {
                otherLauncherNotFoundError.value = false
                otherLauncherChoices.value = launchers.toStableList()
            }
        }
    }

    fun launchOtherLauncher(launcher: OtherLauncher) {
        otherLauncherChoices.value = null
        if (!repository.launchOtherLauncher(launcher)) {
            otherLauncherNotFoundError.value = true
        }
    }

    fun dismissOtherLauncherDialog() {
        otherLauncherChoices.value = null
    }

    fun dismissOtherLauncherError() {
        otherLauncherNotFoundError.value = false
    }

    fun refreshWeatherIfStale() {
        viewModelScope.launch {
            weatherRepository.refreshIfNeeded(force = false)
        }
    }

    fun openCityPicker() {
        citySearchJob?.cancel()
        val shouldRetryAuto = uiState.value.weatherState.let {
            it.mode == WeatherLocationMode.AUTO && it.isUsingManualFallback
        }
        cityPickerState.value = CityPickerUiState(
            isOpen = true,
            isResolvingAutoLocation = shouldRetryAuto,
        )
        if (shouldRetryAuto) {
            viewModelScope.launch {
                weatherRepository.refreshIfNeeded(force = true)
                cityPickerState.update { it.copy(isResolvingAutoLocation = false) }
            }
        }
    }

    fun closeCityPicker() {
        citySearchJob?.cancel()
        cityPickerState.update {
            it.copy(
                isOpen = false,
                isSearching = false,
                isResolvingAutoLocation = false,
            )
        }
    }

    fun selectLocationMode(mode: WeatherLocationMode) {
        citySearchJob?.cancel()
        cityPickerState.update {
            it.copy(
                isSearching = false,
                isResolvingAutoLocation = mode == WeatherLocationMode.AUTO,
            )
        }
        viewModelScope.launch {
            weatherRepository.setLocationMode(mode)
            cityPickerState.update { it.copy(isResolvingAutoLocation = false) }
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (!granted && uiState.value.weatherState.mode != WeatherLocationMode.AUTO) return
        cityPickerState.update { it.copy(isResolvingAutoLocation = true) }
        viewModelScope.launch {
            weatherRepository.refreshIfNeeded(force = true)
            cityPickerState.update { it.copy(isResolvingAutoLocation = false) }
        }
    }

    fun onCitySearchQueryChange(query: String) {
        citySearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            cityPickerState.update {
                it.copy(
                    query = query,
                    results = StableList.empty(),
                    isSearching = false,
                    hasSearched = false,
                    searchError = false,
                )
            }
            return
        }
        cityPickerState.update {
            it.copy(
                query = query,
                isSearching = true,
                searchError = false,
            )
        }
        citySearchJob = viewModelScope.launch {
            delay(350)
            executeCitySearch(trimmed)
        }
    }

    fun submitCitySearch() {
        val trimmed = cityPickerState.value.query.trim()
        if (trimmed.length < 2) return
        citySearchJob?.cancel()
        cityPickerState.update { it.copy(isSearching = true, searchError = false) }
        citySearchJob = viewModelScope.launch {
            executeCitySearch(trimmed)
        }
    }

    private suspend fun executeCitySearch(query: String) {
        val result = weatherRepository.searchCities(query)
        cityPickerState.update { current ->
            if (!current.isOpen || current.query.trim() != query) {
                current
            } else {
                result.fold(
                    onSuccess = { cities ->
                        current.copy(
                            results = cities.toStableList(),
                            isSearching = false,
                            hasSearched = true,
                            searchError = false,
                        )
                    },
                    onFailure = {
                        current.copy(
                            results = StableList.empty(),
                            isSearching = false,
                            hasSearched = true,
                            searchError = true,
                        )
                    },
                )
            }
        }
    }

    fun selectCity(city: CitySearchResult) {
        citySearchJob?.cancel()
        cityPickerState.update { it.copy(isOpen = false, isSearching = false) }
        viewModelScope.launch {
            weatherRepository.selectCity(city)
        }
    }

    private fun buildNiagaraIndexData(
        allApps: StableList<InstalledApp>,
        homeApps: StableList<InstalledApp>,
    ): NiagaraIndexData {
        val buckets = LinkedHashMap<Char, MutableList<InstalledApp>>()
        for (app in allApps) {
            buckets.getOrPut(app.indexBucket) { ArrayList() }.add(app)
        }

        val symbols = ArrayList<Char>(48)
        if (buckets.containsKey(InstalledApp.SYMBOL_BUCKET)) {
            symbols.add(InstalledApp.SYMBOL_BUCKET)
        }
        for (ch in InstalledApp.CYRILLIC_ALPHABET) {
            if (buckets.containsKey(ch)) {
                symbols.add(ch)
            }
        }
        for (ch in 'A'..'Z') {
            if (buckets.containsKey(ch)) {
                symbols.add(ch)
            }
        }
        if (buckets.containsKey(InstalledApp.OTHER_BUCKET)) {
            symbols.add(InstalledApp.OTHER_BUCKET)
        }

        val stableBuckets = LinkedHashMap<Char, StableList<InstalledApp>>(buckets.size)
        for ((k, v) in buckets) {
            stableBuckets[k] = v.toStableList()
        }

        return NiagaraIndexData(
            railSymbols = symbols.toStableList(),
            buckets = stableBuckets.toStableMap(),
        )
    }

    private data class BaseAppsSnapshot(
        val loading: Boolean,
        val allApps: StableList<InstalledApp>,
        val homeApps: StableList<InstalledApp>,
        val allPinnedApps: StableList<InstalledApp>,
        val homeAppLimit: Int,
        val indexData: NiagaraIndexData,
    )

    private data class MetaUiBundle(
        val iconsReadyRevision: Int,
        val selectedAppForMenu: InstalledApp?,
        val launchErrorAppLabel: String?,
        val weatherState: StoredWeatherState,
        val cityPickerState: CityPickerUiState,
        val homeIconStyle: HomeIconStyle,
    )

    private data class WallpaperStatusBundle(
        val liveAdjustments: Triple<Float, Float, Float>?,
        val liveVignette: VignetteSettings?,
        val errorMessage: String?,
        val isLoading: Boolean,
        val cropSession: WallpaperCropSession?,
    )

    private data class WallpaperUiBundle(
        val settings: WallpaperSettings,
        val bitmap: ImageBitmap?,
        val errorMessage: String?,
        val isLoading: Boolean,
        val cropSession: WallpaperCropSession?,
    )

    private data class QueryAndLauncherBundle(
        val searchQuery: String,
        val otherLauncherChoices: StableList<OtherLauncher>?,
        val otherLauncherNotFoundError: Boolean,
    )

    private data class AppearanceUiBundle(
        val indicatorColors: IndicatorColorSettings,
        val fontSettings: LauncherFontSettings,
        val clockSettings: ClockSettings,
        val showGesturesHint: Boolean,
        val showBeerTip: Boolean,
        val currentLanguage: AppLanguage,
    )

    class Factory(
        private val repository: AppsRepository,
        private val weatherRepository: WeatherRepository = NoOpWeatherRepository,
        private val wallpaperRepository: WallpaperRepository = NoOpWallpaperRepository,
        private val indicatorColorRepository: IndicatorColorRepository = NoOpIndicatorColorRepository,
        private val fontSettingsRepository: FontSettingsRepository = NoOpFontSettingsRepository,
        private val clockSettingsRepository: ClockSettingsRepository = NoOpClockSettingsRepository,
        private val gesturesHintRepository: GesturesHintRepository = NoOpGesturesHintRepository,
        private val languageRepository: LanguageRepository = NoOpLanguageRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LauncherViewModel(
                repository = repository,
                weatherRepository = weatherRepository,
                wallpaperRepository = wallpaperRepository,
                indicatorColorRepository = indicatorColorRepository,
                fontSettingsRepository = fontSettingsRepository,
                clockSettingsRepository = clockSettingsRepository,
                gesturesHintRepository = gesturesHintRepository,
                languageRepository = languageRepository,
            ) as T
        }
    }
}
