package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import java.util.concurrent.atomic.AtomicBoolean
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.activity.viewModels
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.data.AndroidAppsRepository
import com.example.data.AppLanguage
import com.example.data.DefaultClockSettingsRepository
import com.example.data.DefaultFontSettingsRepository
import com.example.data.DefaultGesturesHintRepository
import com.example.data.DefaultIndicatorColorRepository
import com.example.data.DefaultLanguageRepository
import com.example.data.DefaultWallpaperRepository
import com.example.data.DefaultWeatherRepository
import com.example.data.LanguageRepository
import com.example.data.SystemStatusMonitor
import com.example.data.WEATHER_REFRESH_INTERVAL_MS
import com.example.data.createLocalizedContext
import com.example.data.readSystemLocale
import com.example.data.resolveEffectiveLanguage
import com.example.ui.LauncherScreen
import com.example.ui.LauncherViewModel
import com.example.ui.theme.VoidHomeTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val languageRepository: LanguageRepository by lazy {
        DefaultLanguageRepository(applicationContext)
    }

    private var initialResolvedLanguage: AppLanguage? = null

    override fun attachBaseContext(newBase: Context) {
        val resolvedLanguage = runCatching {
            DefaultLanguageRepository(newBase).getResolvedLanguageBlocking()
        }.getOrElse {
            resolveEffectiveLanguage(null, readSystemLocale(newBase))
        }
        initialResolvedLanguage = resolvedLanguage
        super.attachBaseContext(createLocalizedContext(newBase, resolvedLanguage))
    }

    private val viewModel: LauncherViewModel by viewModels {
        LauncherViewModel.Factory(
            repository = AndroidAppsRepository(applicationContext),
            weatherRepository = DefaultWeatherRepository(applicationContext),
            wallpaperRepository = DefaultWallpaperRepository(applicationContext),
            indicatorColorRepository = DefaultIndicatorColorRepository(applicationContext),
            fontSettingsRepository = DefaultFontSettingsRepository(applicationContext),
            clockSettingsRepository = DefaultClockSettingsRepository(applicationContext),
            gesturesHintRepository = DefaultGesturesHintRepository(applicationContext),
            languageRepository = languageRepository,
        )
    }

    private lateinit var statusMonitor: SystemStatusMonitor
    private val homePressedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.refreshAll()
        }
    }

    private var isPackageReceiverRegistered = false
    private var needsRefreshOnResume = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val startLanguage = initialResolvedLanguage ?: languageRepository.getResolvedLanguageBlocking()
        statusMonitor = SystemStatusMonitor(
            context = applicationContext,
            initialLanguage = startLanguage,
        )

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        // Safety guard: never finish() or fall back to the system launcher on Back.
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // Intentionally consumed: Compose BackHandler handles inner overlays/search;
                    // plain home Back keeps Void Home as the resumed home activity.
                }
            },
        )

        registerPackageReceiver()

        var canSingleBackExitSearch = false
        var exitSearchFromPreIme: () -> Unit = {}

        window.decorView.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
            decor.setViewTreeOnBackPressedDispatcherOwner(this)
        }

        val composeView = ComposeView(this).apply {
            setContent {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(uiState.currentLanguage) {
                statusMonitor.setAppLanguage(uiState.currentLanguage)
            }
            VoidHomeTheme(fontOption = uiState.fontSettings.fontOption) {
                val listState: LazyListState = rememberLazyListState()
                var resetOverlaySignal by remember { mutableIntStateOf(0) }

                val lifecycleOwner = LocalLifecycleOwner.current
                LaunchedEffect(lifecycleOwner) {
                    lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        while (true) {
                            delay(WEATHER_REFRESH_INTERVAL_MS)
                            if (statusMonitor.isScreenInteractive()) {
                                viewModel.refreshWeatherIfStale()
                            }
                        }
                    }
                }

                LaunchedEffect(Unit) {
                    homePressedEvents.collect {
                        resetOverlaySignal += 1
                        viewModel.clearSearch()
                        viewModel.selectAppForMenu(null)
                        viewModel.closeCityPicker()
                        viewModel.dismissOtherLauncherDialog()
                        listState.scrollToItem(0)
                    }
                }

                LauncherScreen(
                    uiState = uiState,
                    statusStreams = statusMonitor.streams,
                    listState = listState,
                    getCachedAppIcon = viewModel::getCachedAppIcon,
                    getCachedAppColor = viewModel::getCachedAppColor,
                    resetOverlaySignal = resetOverlaySignal,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onMoveHomeAppUp = viewModel::moveHomeAppUp,
                    onMoveHomeAppDown = viewModel::moveHomeAppDown,
                    onMoveHomeAppToTop = viewModel::moveHomeAppToTop,
                    onMoveHomeAppToEnd = viewModel::moveHomeAppToEnd,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onOpenCityPicker = viewModel::openCityPicker,
                    onCloseCityPicker = viewModel::closeCityPicker,
                    onCitySearchQueryChange = viewModel::onCitySearchQueryChange,
                    onCitySearchSubmit = viewModel::submitCitySearch,
                    onSelectCity = viewModel::selectCity,
                    onSelectLocationMode = viewModel::selectLocationMode,
                    onLocationPermissionResult = viewModel::onLocationPermissionResult,
                    onSelectHomeIconStyle = viewModel::setHomeIconStyle,
                    onPickWallpaperUri = viewModel::onWallpaperSelected,
                    onOpenWallpaperCrop = viewModel::onOpenExistingWallpaperCrop,
                    onConfirmWallpaperCrop = viewModel::onConfirmWallpaperCrop,
                    onCancelWallpaperCrop = viewModel::onCancelWallpaperCrop,
                    onRemoveWallpaper = viewModel::onRemoveWallpaper,
                    onWallpaperAdjustmentsChange = viewModel::onWallpaperAdjustmentsChanged,
                    onResetWallpaperAdjustments = viewModel::onResetWallpaperAdjustments,
                    onVignetteChange = viewModel::onVignetteChanged,
                    onResetVignette = viewModel::onResetVignette,
                    onWallpaperPickFailed = viewModel::onWallpaperPickFailed,
                    onClearWallpaperError = viewModel::clearWallpaperError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onUpdateCustomIndicatorColors = viewModel::onUpdateCustomIndicatorColors,
                    onUpdateCustomIndicatorColorsChange = viewModel::onUpdateCustomIndicatorColorsChange,
                    onResetIndicatorColors = viewModel::onResetIndicatorColors,
                    onSelectBatteryStyle = viewModel::onSelectBatteryStyle,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                    onUpdateBatteryPreviewPercent = viewModel::onUpdateBatteryPreviewPercent,
                    onUpdateWifiPreviewPercent = viewModel::onUpdateWifiPreviewPercent,
                    onUpdateMobilePreviewPercent = viewModel::onUpdateMobilePreviewPercent,
                    onSelectFont = viewModel::onSelectFont,
                    onUpdateFontColor = viewModel::onUpdateFontColor,
                    onUpdateFontColorChange = viewModel::onUpdateFontColorChange,
                    onSelectTextStyle = viewModel::onSelectTextStyle,
                    onUpdateTextStyleStrengthChange = viewModel::onUpdateTextStyleStrengthChange,
                    onResetFontSettings = viewModel::onResetFontSettings,
                    onUpdateAlphabetSettingsChange = viewModel::onUpdateAlphabetSettingsChange,
                    onSetAlphabetVibration = viewModel::onSetAlphabetVibration,
                    onResetAlphabetSettings = viewModel::onResetAlphabetSettings,
                    onSetClock12Hour = viewModel::onSetClock12Hour,
                    onSetClockShowSeconds = viewModel::onSetClockShowSeconds,
                    onSetClockShowDateNearClock = viewModel::onSetClockShowDateNearClock,
                    onResetClockSettings = viewModel::onResetClockSettings,
                    onDismissGesturesHint = viewModel::onDismissGesturesHint,
                    onDismissBeerTip = viewModel::onDismissBeerTip,
                    onRequestSwitchToOtherLauncher = viewModel::requestSwitchToOtherLauncher,
                    onSelectOtherLauncher = viewModel::launchOtherLauncher,
                    onDismissOtherLauncherDialog = viewModel::dismissOtherLauncherDialog,
                    onDismissOtherLauncherError = viewModel::dismissOtherLauncherError,
                    onHomeAppLimitChanged = viewModel::onHomeAppLimitChanged,
                    onUpdateSearchBackInterceptor = { canExit, exitAction ->
                        canSingleBackExitSearch = canExit
                        exitSearchFromPreIme = exitAction
                    },
                    onSelectLanguage = { selected ->
                        lifecycleScope.launch {
                            viewModel.setLanguageAndAwait(selected)
                            statusMonitor.setAppLanguage(selected)
                            val currentResourceLocale = resources.configuration.let { config ->
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !config.locales.isEmpty) {
                                    config.locales[0]
                                } else {
                                    @Suppress("DEPRECATION")
                                    config.locale
                                }
                            }
                            val needsRecreate = currentResourceLocale?.language
                                ?.equals(selected.tag, ignoreCase = true) != true
                            if (needsRecreate && !isFinishing && !isDestroyed) {
                                pendingLanguageHomeRelaunch.set(true)
                                recreate()
                                @Suppress("DEPRECATION")
                                overridePendingTransition(0, 0)
                            }
                        }
                    },
                )
            }
        }
        }

        val preImeContainer = PreImeBackContainer(
            context = this,
            shouldExitSearchOnBack = { canSingleBackExitSearch },
            onExitSearchPreIme = { exitSearchFromPreIme() },
        ).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            addView(composeView)
        }
        setContentView(preImeContainer)

        if (pendingLanguageHomeRelaunch.compareAndSet(true, false)) {
            val homeIntent = createHomeLauncherIntent()
            setIntent(homeIntent)
            startActivity(homeIntent)
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    override fun onStart() {
        super.onStart()
        statusMonitor.start()
        needsRefreshOnResume = false
    }

    override fun onStop() {
        statusMonitor.stop()
        needsRefreshOnResume = true
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        homePressedEvents.tryEmit(Unit)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshOnResume()
        if (statusMonitor.isScreenInteractive()) {
            viewModel.refreshWeatherIfStale()
        }
        if (needsRefreshOnResume) {
            statusMonitor.refreshNow()
            needsRefreshOnResume = false
        }
        statusMonitor.startTrafficPolling()
    }

    override fun onPause() {
        statusMonitor.stopTrafficPolling()
        needsRefreshOnResume = true
        super.onPause()
    }

    override fun onDestroy() {
        if (isPackageReceiverRegistered) {
            runCatching { unregisterReceiver(packageChangeReceiver) }
            isPackageReceiverRegistered = false
        }
        super.onDestroy()
    }

    private fun registerPackageReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageChangeReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(packageChangeReceiver, filter)
        }
        isPackageReceiverRegistered = true
    }

    private fun createHomeLauncherIntent(): Intent =
        Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
        }

    private class PreImeBackContainer(
        context: Context,
        private val shouldExitSearchOnBack: () -> Boolean,
        private val onExitSearchPreIme: () -> Unit,
    ) : FrameLayout(context) {
        private var pendingSearchBackDown = false

        override fun dispatchKeyEventPreIme(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    pendingSearchBackDown = shouldExitSearchOnBack()
                    if (pendingSearchBackDown) {
                        return true
                    }
                } else if (event.action == KeyEvent.ACTION_UP) {
                    if (pendingSearchBackDown) {
                        pendingSearchBackDown = false
                        if (!event.isCanceled && shouldExitSearchOnBack()) {
                            onExitSearchPreIme()
                        }
                        return true
                    }
                }
            }
            return super.dispatchKeyEventPreIme(event)
        }
    }

    private companion object {
        val pendingLanguageHomeRelaunch = AtomicBoolean(false)
    }
}
