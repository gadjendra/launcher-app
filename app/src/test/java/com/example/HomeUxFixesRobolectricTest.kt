package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Looper
import android.view.KeyEvent
import android.provider.Settings
import android.telephony.ServiceState
import android.telephony.TelephonyManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.data.AppLanguage
import com.example.data.AppsRepository
import com.example.data.DefaultGesturesHintRepository
import com.example.data.DeviceStatus
import com.example.data.DeviceStatusStreams
import com.example.data.MobileDataIndicatorState
import com.example.data.SavedCity
import com.example.data.StoredWeatherState
import com.example.data.SystemStatusMonitor
import com.example.data.WallpaperRepository
import com.example.data.WallpaperSettings
import com.example.data.WeatherRepository
import com.example.data.WeatherSnapshot
import com.example.data.createLocalizedContext
import com.example.data.launcherDataStore
import com.example.data.resolveMobileDataEnabledFromSources
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.ui.LauncherScreen
import com.example.ui.LauncherViewModel
import com.example.ui.WallpaperSettingsDialog
import com.example.ui.theme.VoidHomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w360dp-h640dp-xhdpi")
class HomeUxFixesRobolectricTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private fun prepareMainActivityTestApps(context: Context) {
        val shadowPm = Shadows.shadowOf(context.packageManager)
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        listOf(
            "Alpha" to "com.test.alpha",
            "Beta" to "com.test.beta",
            "Camera" to "com.test.camera",
        ).forEach { (label, pkg) ->
            val appInfo = ApplicationInfo().apply {
                packageName = pkg
                name = pkg
            }
            val actInfo = android.content.pm.ActivityInfo().apply {
                packageName = pkg
                name = "$pkg.MainActivity"
                applicationInfo = appInfo
                nonLocalizedLabel = label
            }
            val resolveInfo = ResolveInfo().apply {
                activityInfo = actInfo
                nonLocalizedLabel = label
            }
            @Suppress("DEPRECATION")
            shadowPm.addResolveInfoForIntent(launcherIntent, resolveInfo)
        }
    }

    private fun dispatchImeBottomInsets(activity: MainActivity, imeBottomPx: Int) {
        activity.runOnUiThread {
            val imeInsets = if (imeBottomPx > 0) {
                Insets.of(0, 0, 0, imeBottomPx)
            } else {
                Insets.NONE
            }
            val compatInsets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), imeInsets)
                .build()
            ViewCompat.dispatchApplyWindowInsets(activity.window.decorView, compatInsets)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `single Back press exits search from IME or focused states and stays resumed home afterwards`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            context.launcherDataStore.edit { it.clear() }
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }
        prepareMainActivityTestApps(context)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("search_field").fetchSemanticsNodes().isNotEmpty()
            }

            lateinit var activity: MainActivity
            scenario.onActivity { activity = it }

            val initialSearchBounds = composeRule.onNodeWithTag("search_bar_container").fetchSemanticsNode().boundsInRoot

            // 1. Search with query & visible IME -> ONE Back via OnBackPressedDispatcher exits completely
            composeRule.onNodeWithTag("search_field").performClick()
            composeRule.onNodeWithTag("search_field").performTextInput("Alpha")
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("search_results_list").assertIsDisplayed()

            dispatchImeBottomInsets(activity, 520)
            composeRule.waitForIdle()

            activity.onBackPressedDispatcher.onBackPressed()
            dispatchImeBottomInsets(activity, 0)
            composeRule.waitForIdle()

            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            assertFalse(activity.isFinishing)
            composeRule.onNodeWithTag("search_results_list").assertDoesNotExist()
            composeRule.onNodeWithTag("clear_search_button").assertDoesNotExist()
            composeRule.onNodeWithTag("search_field").assertIsNotFocused()
            composeRule.onNodeWithTag("settings_button").assertIsDisplayed()
            composeRule.onNodeWithTag("clock_text").assertIsDisplayed()
            composeRule.onNodeWithTag("alphabet_rail").assertIsDisplayed()
            composeRule.onNodeWithText("Search").assertIsDisplayed()
            val restoredSearchBounds = composeRule.onNodeWithTag("search_bar_container").fetchSemanticsNode().boundsInRoot
            assertEquals(initialSearchBounds.left, restoredSearchBounds.left, 2f)
            assertEquals(initialSearchBounds.right, restoredSearchBounds.right, 2f)
            assertEquals(initialSearchBounds.top, restoredSearchBounds.top, 2f)

            // 2. Search with IME visible & empty query -> ONE pre-IME KEYCODE_BACK event exits completely without IME swallowing it
            composeRule.onNodeWithTag("search_field").performClick()
            composeRule.waitForIdle()
            dispatchImeBottomInsets(activity, 520)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("clear_search_button").assertIsDisplayed()

            activity.runOnUiThread {
                val down = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)
                val up = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)
                assertTrue("Pre-IME DOWN must be intercepted while search is active", activity.window.decorView.dispatchKeyEventPreIme(down))
                assertTrue("Pre-IME UP must be intercepted while search is active", activity.window.decorView.dispatchKeyEventPreIme(up))
            }
            dispatchImeBottomInsets(activity, 0)
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("clear_search_button").assertDoesNotExist()
            composeRule.onNodeWithTag("search_field").assertIsNotFocused()
            composeRule.onNodeWithTag("clock_text").assertIsDisplayed()
            composeRule.onNodeWithTag("settings_button").assertIsDisplayed()

            // 3. Plain home screen consumes Back and keeps MainActivity resumed & not finishing
            activity.onBackPressedDispatcher.onBackPressed()
            composeRule.waitForIdle()
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            assertFalse(activity.isFinishing)
            assertFalse(activity.isDestroyed)
            val resumedHome = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<MainActivity>()
            assertTrue("Void Home MainActivity must remain resumed", resumedHome.contains(activity))
        }
    }

    @Test
    fun `plain home Back leaves MainActivity resumed and not finishing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            context.launcherDataStore.edit { it.clear() }
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }
        prepareMainActivityTestApps(context)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("settings_button").fetchSemanticsNodes().isNotEmpty()
            }

            lateinit var activity: MainActivity
            scenario.onActivity { activity = it }

            activity.onBackPressedDispatcher.onBackPressed()
            composeRule.waitForIdle()
            activity.onBackPressedDispatcher.onBackPressed()
            composeRule.waitForIdle()

            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            assertFalse(activity.isFinishing)
            assertFalse(activity.isDestroyed)
            val resumedActivities = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<MainActivity>()
            assertTrue(resumedActivities.contains(activity))
        }
    }

    @Test
    fun `dual SIM active subscription disabled reconciles to disabled within interval without callbacks`() {
        assertFalse(
            resolveMobileDataEnabledFromSources(
                activeSubscriptionId = 1,
                activeSubscriptionDataEnabled = false,
                activeSubscriptionSetting = 0,
                globalSetting = 1,
                activeSubscriptionDataState = TelephonyManager.DATA_CONNECTED,
            ),
        )
        assertFalse(
            resolveMobileDataEnabledFromSources(
                activeSubscriptionId = 1,
                activeSubscriptionDataEnabled = false,
                activeSubscriptionSetting = null,
                globalSetting = 1,
                activeSubscriptionDataState = TelephonyManager.DATA_CONNECTED,
            ),
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as android.app.Application
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(
            android.Manifest.permission.ACCESS_NETWORK_STATE,
            android.Manifest.permission.READ_PHONE_STATE,
        )
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val shadowTm = Shadows.shadowOf(tm)
        val inServiceLte = ServiceState().apply {
            state = ServiceState.STATE_IN_SERVICE
            runCatching {
                ServiceState::class.java
                    .getMethod("setRilDataRadioTechnology", Int::class.javaPrimitiveType)
                    .invoke(this, 14) // LTE
            }
        }
        shadowTm.setServiceState(inServiceLte)
        shadowTm.setDataNetworkType(TelephonyManager.NETWORK_TYPE_LTE)
        shadowTm.setDataState(TelephonyManager.DATA_DISCONNECTED)
        Settings.Global.putInt(context.contentResolver, "mobile_data", 1)
        Settings.Global.putInt(context.contentResolver, "mobile_data1", 1)

        var activeSimDataEnabled = true
        val monitor = SystemStatusMonitor(
            context = context,
            readMobileBytes = { 1_000L to 500L },
            activeDataSubIdProvider = { 1 },
            activeDataEnabledProvider = { _, _ -> activeSimDataEnabled },
        )
        try {
            monitor.start()
            monitor.startTrafficPolling()
            assertEquals(true, monitor.status.value.isMobileDataEnabled)
            assertEquals(MobileDataIndicatorState.ENABLED_IDLE, monitor.streams.mobileDataState.value)

            // Disable SIM1 data WITHOUT delivering any callback; master "mobile_data" remains 1
            activeSimDataEnabled = false
            Settings.Global.putInt(context.contentResolver, "mobile_data1", 0)

            // Advance main looper within the 1-2s reconcile window -> self-heals to OFFLINE_OR_DISABLED
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_500L, TimeUnit.MILLISECONDS)
            assertEquals(false, monitor.status.value.isMobileDataEnabled)
            assertEquals(MobileDataIndicatorState.OFFLINE_OR_DISABLED, monitor.streams.mobileDataState.value)

            // Re-enable and verify direct reconcileMobileDataState() also flips back cleanly
            activeSimDataEnabled = true
            Settings.Global.putInt(context.contentResolver, "mobile_data1", 1)
            monitor.reconcileMobileDataState()
            assertEquals(true, monitor.status.value.isMobileDataEnabled)
            assertEquals(MobileDataIndicatorState.ENABLED_IDLE, monitor.streams.mobileDataState.value)

            activeSimDataEnabled = false
            Settings.Global.putInt(context.contentResolver, "mobile_data1", 0)
            monitor.reconcileMobileDataState()
            assertEquals(false, monitor.status.value.isMobileDataEnabled)
            assertEquals(MobileDataIndicatorState.OFFLINE_OR_DISABLED, monitor.streams.mobileDataState.value)
        } finally {
            monitor.stop()
        }
    }

    @Test
    fun `English gestures hint rows keep Long press and every Russian gesture row starts with Долгое нажатие на`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = createLocalizedContext(baseContext, AppLanguage.ENGLISH)
        val ruContext = createLocalizedContext(baseContext, AppLanguage.RUSSIAN)

        val lineResIds = listOf(
            R.string.gestures_hint_line_clock,
            R.string.gestures_hint_line_battery,
            R.string.gestures_hint_line_signal,
            R.string.gestures_hint_line_gear,
            R.string.gestures_hint_line_empty,
        )
        lineResIds.forEach { resId ->
            val enText = enContext.getString(resId)
            assertTrue("Expected '$enText' to start with uppercase", enText.first().isUpperCase())
            assertTrue("Expected '$enText' to start with 'Long press '", enText.startsWith("Long press "))
            assertTrue("Expected '$enText' to contain 'Long press'", enText.contains("Long press"))
        }

        val expectedRu = listOf(
            R.string.gestures_hint_line_clock to "Долгое нажатие на часы — меню часов",
            R.string.gestures_hint_line_battery to "Долгое нажатие на заряд — меню заряда",
            R.string.gestures_hint_line_signal to "Долгое нажатие на сеть и Wi-Fi — меню сети",
            R.string.gestures_hint_line_gear to "Долгое нажатие на шестерёнку — настройки",
            R.string.gestures_hint_line_empty to "Долгое нажатие на пустое место — обои",
        )
        expectedRu.forEach { (resId, expected) ->
            val ruText = ruContext.getString(resId)
            assertTrue("Expected RU line '$ruText' to start with 'Долгое нажатие на '", ruText.startsWith("Долгое нажатие на "))
            assertEquals(expected, ruText)
            assertFalse("RU row must not contain 'Long press'", ruText.contains("Long press"))
        }
    }

    @Test
    fun `first-launch beer tip shows once in MainActivity, closes strictly by confirm button, and persists across launches`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            context.launcherDataStore.edit { it.clear() }
            // Simulate upgrading user who already dismissed Gestures hint in an earlier build
            gesturesRepo.dismiss()
        }
        prepareMainActivityTestApps(context)

        // Launch #1: one-time beer tip dialog shows
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("beer_tip_card").fetchSemanticsNodes().isNotEmpty()
            }
            lateinit var activity: MainActivity
            scenario.onActivity { activity = it }

            val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
            val cardBounds = composeRule.onNodeWithTag("beer_tip_card").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val confirmBounds = composeRule.onNodeWithTag("beer_tip_confirm_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("Tip card must stay completely on screen", cardBounds.bottom <= rootBounds.bottom && cardBounds.top >= 0f)
            assertTrue("Tip confirm button must stay completely visible", confirmBounds.bottom <= cardBounds.bottom && confirmBounds.bottom <= rootBounds.bottom)
            composeRule.onNodeWithTag("beer_tip_message").assertTextContains("Buy the developer a beer", substring = true)

            // Back press must NOT close the one-time tip dialog
            activity.onBackPressedDispatcher.onBackPressed()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("beer_tip_card").assertIsDisplayed()

            // Tap outside card on scrim must NOT close it
            composeRule.onRoot().performTouchInput { click(Offset(x = 6f, y = 6f)) }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("beer_tip_card").assertIsDisplayed()

            // Only confirm button closes it and saves flag
            composeRule.onNodeWithTag("beer_tip_confirm_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("beer_tip_card").assertDoesNotExist()
            composeRule.waitUntil(timeoutMillis = 3_000L) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                runBlocking { gesturesRepo.isBeerTipDismissed.first() }
            }
            val savedPrefs = runBlocking { context.launcherDataStore.data.first().asMap().toString() }
            assertTrue("Expected beer_tip_v23_dismissed=true in $savedPrefs", runBlocking { gesturesRepo.isBeerTipDismissed.first() })
        }

        // Launch #2: never appears again
        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("search_field").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            assertEquals(0, composeRule.onAllNodesWithTag("beer_tip_card").fetchSemanticsNodes().size)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w360dp-h640dp-xhdpi")
class HomeSearchModeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `active search hides all home content, keeps wallpaper, centers results, expands pill with close button, and restores home on close tap`() {
        val fakeApps = listOf(
            InstalledApp("Alpha", "com.test.alpha", "Main"),
            InstalledApp("Beta", "com.test.beta", "Main"),
        )
        val appsRepo = object : AppsRepository {
            override val homeAppKeys: Flow<List<String>> = MutableStateFlow(fakeApps.map { it.componentKey })
            override val homeIconStyle: Flow<HomeIconStyle> = MutableStateFlow(HomeIconStyle.SYSTEM)
            override suspend fun loadInstalledApps(): List<InstalledApp> = fakeApps
            override suspend fun addHomeApp(componentKey: String): Boolean = false
            override suspend fun removeHomeApp(componentKey: String) {}
            override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {}
            override suspend fun setHomeIconStyle(style: HomeIconStyle) {}
            override fun launchApp(app: InstalledApp): Boolean = false
            override fun openAppInfo(packageName: String) {}
            override fun uninstallApp(packageName: String) {}
            override fun isDefaultLauncher(): Boolean = true
            override fun openHomeSettings() {}
        }
        val weatherRepo = object : WeatherRepository {
            override val weatherState: Flow<StoredWeatherState> = MutableStateFlow(
                StoredWeatherState(
                    selectedCity = SavedCity("London", "London", "UK", 51.5, -0.1),
                    manualCity = SavedCity("London", "London", "UK", 51.5, -0.1),
                    snapshot = WeatherSnapshot(
                        temperatureC = 18,
                        weatherCode = 0,
                        fetchedAtMs = 1_000L,
                        latitude = 51.5,
                        longitude = -0.1,
                    ),
                ),
            )
            override suspend fun searchCities(query: String): Result<List<com.example.data.CitySearchResult>> =
                Result.success(emptyList())
            override suspend fun selectCity(city: com.example.data.CitySearchResult) {}
            override suspend fun setLocationMode(mode: com.example.data.WeatherLocationMode) {}
            override suspend fun refreshIfNeeded(force: Boolean) {}
        }
        val bmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.RGB_565).asImageBitmap()
        val wallpaperRepo = object : WallpaperRepository {
            override val settings: Flow<WallpaperSettings> = MutableStateFlow(WallpaperSettings(hasWallpaper = true))
            override val wallpaperBitmap: StateFlow<ImageBitmap?> = MutableStateFlow(bmp)
            override suspend fun setWallpaperFromUri(uri: android.net.Uri) =
                com.example.data.WallpaperLoadResult.Success
            override suspend fun removeWallpaper() {}
            override suspend fun saveAdjustments(brightness: Float, saturation: Float, contrast: Float) {}
            override suspend fun resetAdjustments() {}
        }
        val viewModel = LauncherViewModel(
            repository = appsRepo,
            weatherRepository = weatherRepo,
            wallpaperRepository = wallpaperRepo,
        )
        val deviceStatus = DeviceStatus(
            timeText = "12:34",
            dateText = "SAT, 5 DEC",
            operatorName = "TestNet",
            networkType = "4G",
            cellularBars = 3,
            cellularPercent = 75,
            isCellularRegistered = true,
            isWifiConnected = true,
            wifiPercent = 80,
            batteryPercent = 90,
        )
        val statusStreams = DeviceStatusStreams(deviceStatus)
        var imeVisible by mutableStateOf(false)

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            VoidHomeTheme {
                LauncherScreen(
                    uiState = uiState,
                    deviceStatus = deviceStatus,
                    statusStreams = statusStreams,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = {},
                    onLaunchTopMatch = {},
                    onAddToHomeScreen = {},
                    onRemoveFromHomeScreen = {},
                    onOpenAppInfo = {},
                    onUninstallApp = {},
                    onSelectAppForMenu = {},
                    onDismissError = {},
                    isImeVisibleOverride = imeVisible,
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("weather_text", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty() &&
                composeRule.onAllNodesWithTag("home_app_list")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
        }

        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val initialSearchBounds = composeRule.onNodeWithTag("search_bar_container").fetchSemanticsNode().boundsInRoot
        val initialSettingsBounds = composeRule.onNodeWithTag("settings_button").fetchSemanticsNode().boundsInRoot
        assertTrue(initialSearchBounds.left > initialSettingsBounds.right)

        composeRule.onNodeWithTag("launcher_wallpaper_image").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_text").assertIsDisplayed()
        composeRule.onNodeWithTag("battery_ring").assertIsDisplayed()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
        composeRule.onNodeWithTag("alphabet_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_block").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("weather_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("date_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("clear_search_button").assertDoesNotExist()

        // 1. Focus empty search bar (with IME open): ALL home content hides; wallpaper stays; pill expands full width with large >=48dp close button
        composeRule.onNodeWithTag("search_field").performClick()
        imeVisible = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("launcher_wallpaper_image").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_text").assertDoesNotExist()
        composeRule.onNodeWithTag("battery_ring").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertDoesNotExist()
        composeRule.onNodeWithTag("alphabet_rail").assertDoesNotExist()
        composeRule.onNodeWithTag("weather_block").assertDoesNotExist()
        composeRule.onNodeWithTag("weather_text", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("weather_icon", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("date_text", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("settings_button").assertDoesNotExist()

        val expandedSearchBounds = composeRule.onNodeWithTag("search_bar_container").fetchSemanticsNode().boundsInRoot
        val horizontalMarginPx = with(composeRule.density) { 20.dp.toPx() }
        val expectedHeightPx = with(composeRule.density) { 48.dp.toPx() }
        assertEquals(horizontalMarginPx, expandedSearchBounds.left, 2f)
        assertEquals(rootBounds.width - horizontalMarginPx, expandedSearchBounds.right, 2f)
        assertEquals(expectedHeightPx, expandedSearchBounds.height, 2f)
        assertEquals(initialSearchBounds.right, expandedSearchBounds.right, 2f)

        val closeNode = composeRule.onNodeWithTag("clear_search_button")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Close search")
        val closeBounds = closeNode.fetchSemanticsNode().boundsInRoot
        assertTrue("Expected close button width >= 48dp, got ${closeBounds.width}", closeBounds.width >= expectedHeightPx - 1f)
        assertTrue("Expected close button height >= 48dp, got ${closeBounds.height}", closeBounds.height >= expectedHeightPx - 1f)

        // 2. Type query -> search results render centered horizontally and vertically without overlapping search pill
        composeRule.onNodeWithTag("search_field").performTextInput("Alpha")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_results_list").assertIsDisplayed()
        val resultBounds = composeRule.onNodeWithTag("search_item_com.test.alpha").fetchSemanticsNode().boundsInRoot
        val resultsContainerBounds = composeRule.onNodeWithTag("search_results_list").fetchSemanticsNode().boundsInRoot
        assertEquals(rootBounds.center.x, resultBounds.center.x, 3f)
        assertEquals(resultsContainerBounds.center.y, resultBounds.center.y, 6f)
        assertTrue("Expected results strictly above search bar", resultBounds.bottom <= expandedSearchBounds.top)
        assertTrue("Expected left margin from screen edge", resultBounds.left > horizontalMarginPx)
        assertTrue("Expected right margin from screen edge", resultBounds.right < rootBounds.width - horizontalMarginPx)

        // 3. Tap "×" -> complete exit: clears query, clears focus, restores all home content & normal search pill
        imeVisible = false
        composeRule.onNodeWithTag("clear_search_button").performClick()
        composeRule.waitForIdle()

        assertEquals("", viewModel.uiState.value.searchQuery)
        composeRule.onNodeWithTag("search_results_list").assertDoesNotExist()
        composeRule.onNodeWithTag("clear_search_button").assertDoesNotExist()
        composeRule.onNodeWithTag("search_field").assertIsNotFocused()
        composeRule.onNodeWithTag("clock_text").assertIsDisplayed()
        composeRule.onNodeWithTag("battery_ring").assertIsDisplayed()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
        composeRule.onNodeWithTag("alphabet_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_block").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("weather_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("date_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_button").assertIsDisplayed()
        val restoredSearchBounds = composeRule.onNodeWithTag("search_bar_container").fetchSemanticsNode().boundsInRoot
        assertEquals(initialSearchBounds.left, restoredSearchBounds.left, 2f)
        assertEquals(initialSearchBounds.right, restoredSearchBounds.right, 2f)

        // 4. Re-entering search by tapping search_field works cleanly after exit
        composeRule.onNodeWithTag("search_field").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_field").assertIsFocused()
        composeRule.onNodeWithTag("clear_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_text").assertDoesNotExist()
    }

    @Test
    fun `tap outside search pill and results closes search with or without wallpaper while pill and result keep working`() {
        val fakeApps = listOf(
            InstalledApp("Alpha", "com.test.alpha", "Main"),
            InstalledApp("Beta", "com.test.beta", "Main"),
        )
        val appsRepo = object : AppsRepository {
            override val homeAppKeys: Flow<List<String>> = MutableStateFlow(fakeApps.map { it.componentKey })
            override val homeIconStyle: Flow<HomeIconStyle> = MutableStateFlow(HomeIconStyle.SYSTEM)
            override suspend fun loadInstalledApps(): List<InstalledApp> = fakeApps
            override suspend fun addHomeApp(componentKey: String): Boolean = false
            override suspend fun removeHomeApp(componentKey: String) {}
            override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {}
            override suspend fun setHomeIconStyle(style: HomeIconStyle) {}
            override fun launchApp(app: InstalledApp): Boolean = false
            override fun openAppInfo(packageName: String) {}
            override fun uninstallApp(packageName: String) {}
            override fun isDefaultLauncher(): Boolean = true
            override fun openHomeSettings() {}
        }
        val weatherRepo = object : WeatherRepository {
            override val weatherState: Flow<StoredWeatherState> = MutableStateFlow(
                StoredWeatherState(
                    selectedCity = SavedCity("London", "London", "UK", 51.5, -0.1),
                    manualCity = SavedCity("London", "London", "UK", 51.5, -0.1),
                    snapshot = WeatherSnapshot(
                        temperatureC = 18,
                        weatherCode = 0,
                        fetchedAtMs = 1_000L,
                        latitude = 51.5,
                        longitude = -0.1,
                    ),
                ),
            )
            override suspend fun searchCities(query: String): Result<List<com.example.data.CitySearchResult>> =
                Result.success(emptyList())
            override suspend fun selectCity(city: com.example.data.CitySearchResult) {}
            override suspend fun setLocationMode(mode: com.example.data.WeatherLocationMode) {}
            override suspend fun refreshIfNeeded(force: Boolean) {}
        }
        val bmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.RGB_565).asImageBitmap()
        val wallpaperSettingsFlow = MutableStateFlow(WallpaperSettings(hasWallpaper = true))
        val wallpaperBitmapFlow = MutableStateFlow<ImageBitmap?>(bmp)
        val wallpaperRepo = object : WallpaperRepository {
            override val settings: Flow<WallpaperSettings> = wallpaperSettingsFlow
            override val wallpaperBitmap: StateFlow<ImageBitmap?> = wallpaperBitmapFlow
            override suspend fun setWallpaperFromUri(uri: android.net.Uri) =
                com.example.data.WallpaperLoadResult.Success
            override suspend fun removeWallpaper() {}
            override suspend fun saveAdjustments(brightness: Float, saturation: Float, contrast: Float) {}
            override suspend fun resetAdjustments() {}
        }
        val viewModel = LauncherViewModel(
            repository = appsRepo,
            weatherRepository = weatherRepo,
            wallpaperRepository = wallpaperRepo,
        )
        val deviceStatus = DeviceStatus(
            timeText = "12:34",
            dateText = "SAT, 5 DEC",
            operatorName = "TestNet",
            networkType = "4G",
            cellularBars = 3,
            cellularPercent = 75,
            isCellularRegistered = true,
            isWifiConnected = true,
            wifiPercent = 80,
            batteryPercent = 90,
        )
        val launchedApps = mutableListOf<InstalledApp>()

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            VoidHomeTheme {
                LauncherScreen(
                    uiState = uiState,
                    deviceStatus = deviceStatus,
                    statusStreams = DeviceStatusStreams(deviceStatus),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = { launchedApps.add(it) },
                    onLaunchTopMatch = {},
                    onAddToHomeScreen = {},
                    onRemoveFromHomeScreen = {},
                    onOpenAppInfo = {},
                    onUninstallApp = {},
                    onSelectAppForMenu = {},
                    onDismissError = {},
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("home_app_list").fetchSemanticsNodes().isNotEmpty()
        }
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot

        // 1. Focus search & type query; tapping the search pill's left icon area keeps search active and focused
        composeRule.onNodeWithTag("search_field").performClick()
        composeRule.onNodeWithTag("search_field").performTextInput("Alpha")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_results_list").assertIsDisplayed()

        val pillBounds = composeRule.onNodeWithTag("search_bar_container").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("search_bar_container").performTouchInput {
            click(Offset(x = 12f, y = pillBounds.height / 2f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_field").assertIsFocused()
        composeRule.onNodeWithTag("search_results_list").assertIsDisplayed()
        composeRule.onNodeWithTag("clear_search_button").assertIsDisplayed()

        // 2. Tapping a search result opens the app cleanly
        composeRule.onNodeWithTag("search_item_com.test.alpha").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("com.test.alpha"), launchedApps.map { it.packageName })

        // 3. Re-enter search and tap empty space above centered results -> full exit & home restored
        viewModel.clearSearch()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_field").performClick()
        composeRule.onNodeWithTag("search_field").performTextInput("Alpha")
        composeRule.waitForIdle()
        val resultBounds = composeRule.onNodeWithTag("search_item_com.test.alpha").fetchSemanticsNode().boundsInRoot
        assertTrue(resultBounds.top > 40f)

        composeRule.onRoot().performTouchInput {
            click(Offset(x = rootBounds.center.x, y = 20f))
        }
        composeRule.waitForIdle()
        assertEquals("", viewModel.uiState.value.searchQuery)
        composeRule.onNodeWithTag("search_field").assertIsNotFocused()
        composeRule.onNodeWithTag("search_results_list").assertDoesNotExist()
        composeRule.onNodeWithTag("clear_search_button").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
        composeRule.onNodeWithTag("alphabet_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_text").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_block").assertIsDisplayed()

        // 4. Tap outer margin outside the search pill when query is empty -> exits search too
        composeRule.onNodeWithTag("search_field").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clear_search_button").assertIsDisplayed()
        composeRule.onRoot().performTouchInput {
            click(Offset(x = 4f, y = pillBounds.center.y))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clear_search_button").assertDoesNotExist()
        composeRule.onNodeWithTag("search_field").assertIsNotFocused()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()

        // 5. Without wallpaper (flat black background): tapping background still exits search
        wallpaperSettingsFlow.value = WallpaperSettings(hasWallpaper = false)
        wallpaperBitmapFlow.value = null
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("launcher_wallpaper_image").assertDoesNotExist()

        composeRule.onNodeWithTag("search_field").performClick()
        composeRule.onNodeWithTag("search_field").performTextInput("Beta")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_results_list").assertIsDisplayed()

        composeRule.onRoot().performTouchInput {
            click(Offset(x = rootBounds.center.x, y = 20f))
        }
        composeRule.waitForIdle()
        assertEquals("", viewModel.uiState.value.searchQuery)
        composeRule.onNodeWithTag("clear_search_button").assertDoesNotExist()
        composeRule.onNodeWithTag("search_field").assertIsNotFocused()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_button").assertIsDisplayed()
    }

    @Test
    fun `wallpaper Remove Wallpaper button matches Choose Photo and Adjust Wallpaper size and still removes wallpaper`() {
        val bmp = android.graphics.Bitmap.createBitmap(32, 32, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
        var removeClicks = 0

        composeRule.setContent {
            VoidHomeTheme {
                WallpaperSettingsDialog(
                    bitmap = bmp,
                    settings = WallpaperSettings(hasWallpaper = true),
                    onPickImageUri = {},
                    onRemoveWallpaper = { removeClicks += 1 },
                    onAdjustmentsChange = { _, _, _, _ -> },
                    onResetAdjustments = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        val pickBounds = composeRule.onNodeWithTag("wallpaper_pick_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val adjustBounds = composeRule.onNodeWithTag("wallpaper_adjust_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val removeNode = composeRule.onNodeWithTag("wallpaper_remove_button").assertIsDisplayed()
        val removeBounds = removeNode.fetchSemanticsNode().boundsInRoot

        assertEquals(pickBounds.width, removeBounds.width, 1f)
        assertEquals(adjustBounds.width, removeBounds.width, 1f)
        assertEquals(pickBounds.height, removeBounds.height, 1f)
        assertEquals(adjustBounds.height, removeBounds.height, 1f)
        assertTrue("Expected Remove Wallpaper below Adjust Wallpaper", removeBounds.top >= adjustBounds.bottom - 1f)

        removeNode.performTouchInput {
            down(center)
            advanceEventTime(500L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, removeClicks)
    }

    @Test
    fun `GesturesHintCard keeps every line single-line, wraps content within screen, and pins Confirm button on short height`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val ruContext = createLocalizedContext(baseContext, AppLanguage.RUSSIAN)
        val deviceStatus = DeviceStatus(
            timeText = "12:34",
            dateText = "ВС, 6 ДЕК",
            operatorName = "TestNet",
            networkType = "4G",
            cellularBars = 3,
            cellularPercent = 75,
            isCellularRegistered = true,
            isWifiConnected = true,
            wifiPercent = 80,
            batteryPercent = 90,
        )
        var maxContainerHeightDp by mutableStateOf(640.dp)
        var dismissClicks = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides ruContext) {
                VoidHomeTheme {
                    Box(modifier = Modifier.size(width = 360.dp, height = maxContainerHeightDp)) {
                        LauncherScreen(
                            uiState = com.example.ui.LauncherUiState(showGesturesHint = true),
                            deviceStatus = deviceStatus,
                            statusStreams = DeviceStatusStreams(deviceStatus),
                            onSearchQueryChange = {},
                            onClearSearch = {},
                            onLaunchApp = {},
                            onLaunchTopMatch = {},
                            onAddToHomeScreen = {},
                            onRemoveFromHomeScreen = {},
                            onOpenAppInfo = {},
                            onUninstallApp = {},
                            onSelectAppForMenu = {},
                            onDismissError = {},
                            onDismissGesturesHint = { dismissClicks += 1 },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val cardBounds = composeRule.onNodeWithTag("gestures_hint_card").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val confirmBounds = composeRule.onNodeWithTag("gestures_hint_confirm_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val marginPx = with(composeRule.density) { 12.dp.toPx() }

        assertTrue("Dialog card must stay well inside bottom of 360x640 screen", cardBounds.bottom <= rootBounds.bottom - marginPx)
        assertTrue("Confirm button must stay completely visible inside card & screen", confirmBounds.bottom <= cardBounds.bottom && confirmBounds.bottom <= rootBounds.bottom - marginPx)

        for (idx in 0..4) {
            val layouts = mutableListOf<TextLayoutResult>()
            composeRule.onNodeWithTag("gestures_hint_line_$idx", useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals("RU line $idx must fit on 1 line without wrapping", 1, layouts.first().lineCount)
            assertFalse("RU line $idx must not overflow", layouts.first().hasVisualOverflow)
        }

        // Constrain screen height sharply -> inner lines box shrinks & scrolls while Confirm button stays pinned & fully visible
        maxContainerHeightDp = 260.dp
        composeRule.waitForIdle()

        val constrainedRoot = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val constrainedCard = composeRule.onNodeWithTag("gestures_hint_card").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val constrainedConfirmNode = composeRule.onNodeWithTag("gestures_hint_confirm_button").assertIsDisplayed()
        val constrainedConfirm = constrainedConfirmNode.fetchSemanticsNode().boundsInRoot

        assertTrue("Constrained card must not overflow short screen bottom", constrainedCard.bottom <= constrainedRoot.bottom + 1f)
        assertTrue("Confirm button must stay completely visible outside scroll on short screen", constrainedConfirm.bottom <= constrainedCard.bottom && constrainedConfirm.bottom <= constrainedRoot.bottom)
        assertTrue("Confirm button must preserve full height on short screen", constrainedConfirm.height >= with(composeRule.density) { 55.5.dp.toPx() })

        constrainedConfirmNode.performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissClicks)
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `About dialog shows Buy beer below gestures hint, opens Donate dialog, copies email on long press, and launches PayPal`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val ruContext = createLocalizedContext(baseContext, AppLanguage.RUSSIAN)
        val enContext = createLocalizedContext(baseContext, AppLanguage.ENGLISH)

        assertEquals(
            "Совет: в меню шестерёнки → «О программе» есть пункт «На пиво разработчику» — если понравилось, угостите автора",
            ruContext.getString(R.string.beer_tip_message),
        )
        assertTrue(enContext.getString(R.string.about_donate_beer).isNotBlank())
        assertTrue(enContext.getString(R.string.donate_dialog_message).isNotBlank())
        assertEquals("Open PayPal", enContext.getString(R.string.donate_open_paypal))

        val deviceStatus = DeviceStatus(
            timeText = "12:34",
            dateText = "ВС, 6 ДЕК",
            operatorName = "TestNet",
            networkType = "4G",
            cellularBars = 3,
            cellularPercent = 75,
            isCellularRegistered = true,
            isWifiConnected = true,
            wifiPercent = 80,
            batteryPercent = 90,
        )

        val appShadow = Shadows.shadowOf(baseContext as android.app.Application)
        while (appShadow.nextStartedActivity != null) {
            // drain prior intents
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides ruContext) {
                VoidHomeTheme {
                    LauncherScreen(
                        uiState = com.example.ui.LauncherUiState(),
                        deviceStatus = deviceStatus,
                        statusStreams = DeviceStatusStreams(deviceStatus),
                        onSearchQueryChange = {},
                        onClearSearch = {},
                        onLaunchApp = {},
                        onLaunchTopMatch = {},
                        onAddToHomeScreen = {},
                        onRemoveFromHomeScreen = {},
                        onOpenAppInfo = {},
                        onUninstallApp = {},
                        onSelectAppForMenu = {},
                        onDismissError = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_about").performScrollTo().performClick()
        composeRule.waitForIdle()

        val gesturesBounds = composeRule.onNodeWithTag("about_show_gestures_hint_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val donateRow = composeRule.onNodeWithTag("about_donate_button").assertIsDisplayed()
        donateRow.assertTextContains("На пиво разработчику")
        val donateRowBounds = donateRow.fetchSemanticsNode().boundsInRoot
        assertTrue("Donate item must appear below Gestures hint item", donateRowBounds.top >= gesturesBounds.bottom - 1f)

        donateRow.performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("donate_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("donate_dialog_message").assertTextContains(
            "Если лаунчер вам нравится, можно угостить разработчика пивом. Заранее спасибо!",
        )
        composeRule.onNodeWithTag("donate_email_text", useUnmergedTree = true).assertTextContains("themakara2@gmail.com")
        composeRule.onNodeWithTag("donate_email_box").performTouchInput { longClick() }
        composeRule.waitForIdle()

        val clipboard = ruContext.getSystemService(ClipboardManager::class.java)
        assertEquals("themakara2@gmail.com", clipboard?.primaryClip?.getItemAt(0)?.text?.toString())
        composeRule.onNodeWithTag("donate_email_copy_status", useUnmergedTree = true).assertTextContains("Адрес скопирован")

        composeRule.onNodeWithTag("donate_open_paypal_button")
            .assertIsDisplayed()
            .assertTextContains("Открыть PayPal")
            .performClick()
        composeRule.waitForIdle()

        val launchedIntent = appShadow.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, launchedIntent?.action)
        val uriString = launchedIntent?.dataString.orEmpty()
        assertTrue("Expected PayPal URL, got $uriString", uriString.startsWith("https://www.paypal.com/"))
        assertTrue("Expected email recipient in PayPal URL, got $uriString", uriString.contains("themakara2%40gmail.com"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ru-w360dp-h640dp-xhdpi")
class AlphabetHapticsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class RecordingHapticView(context: Context) : android.view.View(context) {
        val calls = mutableListOf<Pair<Int, Int>>()

        @Deprecated("Overrides View.performHapticFeedback(int)")
        override fun performHapticFeedback(feedbackConstant: Int): Boolean {
            calls += feedbackConstant to 0
            return true
        }

        @Deprecated("Overrides View.performHapticFeedback(int, int)")
        override fun performHapticFeedback(feedbackConstant: Int, flags: Int): Boolean {
            calls += feedbackConstant to flags
            return true
        }
    }

    @Test
    fun `haptic constant uses SEGMENT_FREQUENT_TICK on Android 14 plus and CLOCK_TICK on older versions without ignore flags`() {
        assertEquals(
            android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
            com.example.ui.alphabetScrubHapticConstant(android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
        )
        assertEquals(
            android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
            com.example.ui.alphabetScrubHapticConstant(36),
        )
        assertEquals(
            android.view.HapticFeedbackConstants.CLOCK_TICK,
            com.example.ui.alphabetScrubHapticConstant(android.os.Build.VERSION_CODES.TIRAMISU),
        )
        assertEquals(
            android.view.HapticFeedbackConstants.CLOCK_TICK,
            com.example.ui.alphabetScrubHapticConstant(android.os.Build.VERSION_CODES.Q),
        )
        // Confirm calls use the single-arg View.performHapticFeedback(constant) -> flags == 0
        val context = ApplicationProvider.getApplicationContext<Context>()
        val spyView = RecordingHapticView(context)
        val scrubber = com.example.ui.AlphabetScrubberState(
            nowMs = { 5_000L },
            sdkInt = android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
        ).apply {
            metrics.maxHeightPx = 300f
            metrics.railHeightPx = 300f
        }
        scrubber.applyPointerY(
            rawY = 50f,
            symbols = com.example.model.StableList.from(listOf('A', 'B')),
            view = spyView,
            hapticEnabled = true,
            onSymbolSelected = {},
        )
        assertEquals(
            listOf(android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK to 0),
            spyView.calls,
        )
    }

    @Test
    fun `scrubber rate-limits haptics to 45ms ignores repeat events on same letter and respects enabled flag`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val spyView = RecordingHapticView(context)
        var fakeTimeMs = 1_000L
        val scrubber = com.example.ui.AlphabetScrubberState(
            nowMs = { fakeTimeMs },
            sdkInt = android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
        ).apply {
            metrics.maxHeightPx = 300f
            metrics.railHeightPx = 300f
            metrics.railTopOffsetPx = 0f
            metrics.slotHeightPx = 100f
        }
        val symbols = com.example.model.StableList.from(listOf('A', 'B', 'C'))
        val selected = mutableListOf<Char>()

        // 1. Initial touch on 'A' at t=1000ms -> 1st haptic
        scrubber.applyPointerY(rawY = 40f, symbols = symbols, view = spyView, hapticEnabled = true) { selected += it }
        assertEquals(1, spyView.calls.size)
        assertEquals(android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK to 0, spyView.calls.last())

        // 2. Repeat pointer move on same letter 'A' even 80ms later -> NO haptic
        fakeTimeMs += 80L
        scrubber.applyPointerY(rawY = 55f, symbols = symbols, view = spyView, hapticEnabled = true) { selected += it }
        assertEquals(1, spyView.calls.size)
        assertEquals(listOf('A'), selected)

        // 3. Move to 'B' at t=1080ms fires because 1080 - 1000 >= 45ms -> 2nd haptic
        scrubber.applyPointerY(rawY = 140f, symbols = symbols, view = spyView, hapticEnabled = true) { selected += it }
        assertEquals(2, spyView.calls.size)

        // 4. Two rapid letter changes within 45ms of t=1080ms -> 'C' at +20ms (t=1100), 'A' at +44ms (t=1124) -> NO new haptic
        fakeTimeMs = 1_100L
        scrubber.applyPointerY(rawY = 240f, symbols = symbols, view = spyView, hapticEnabled = true) { selected += it }
        assertEquals(2, spyView.calls.size)

        fakeTimeMs = 1_124L
        scrubber.applyPointerY(rawY = 40f, symbols = symbols, view = spyView, hapticEnabled = true) { selected += it }
        assertEquals(2, spyView.calls.size)

        // 5. At +45ms (t=1125ms) changing to 'B' -> 3rd haptic fires
        fakeTimeMs = 1_125L
        scrubber.applyPointerY(rawY = 140f, symbols = symbols, view = spyView, hapticEnabled = true) { selected += it }
        assertEquals(3, spyView.calls.size)

        // 6. When hapticEnabled = false, moving to 'C' well after 45ms produces 0 new haptics
        fakeTimeMs = 2_000L
        scrubber.applyPointerY(rawY = 240f, symbols = symbols, view = spyView, hapticEnabled = false) { selected += it }
        assertEquals(3, spyView.calls.size)
        assertEquals(listOf('A', 'B', 'C', 'A', 'B', 'C'), selected)
    }

    @Test
    fun `alphabet vibration defaults to on, toggle disables haptics and persists, and reset re-enables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = com.example.data.DefaultFontSettingsRepository(context)
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            context.launcherDataStore.edit { it.clear() }
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }

        // Default persisted state is enabled = true
        assertTrue(runBlocking { fontRepo.settings.first().alphabetVibrationEnabled })

        val sampleApps = listOf(
            InstalledApp("Alpha", "com.test.alpha", "Main"),
            InstalledApp("Beta", "com.test.beta", "Main"),
            InstalledApp("Gamma", "com.test.gamma", "Main"),
            InstalledApp("Delta", "com.test.delta", "Main"),
            InstalledApp("Omega", "com.test.omega", "Main"),
        )
        val appsRepo = object : AppsRepository {
            override val homeAppKeys: Flow<List<String>> = MutableStateFlow(emptyList())
            override suspend fun loadInstalledApps(): List<InstalledApp> = sampleApps
            override suspend fun addHomeApp(componentKey: String): Boolean = false
            override suspend fun removeHomeApp(componentKey: String) {}
            override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {}
            override fun launchApp(app: InstalledApp): Boolean = false
            override fun openAppInfo(packageName: String) {}
            override fun uninstallApp(packageName: String) {}
            override fun isDefaultLauncher(): Boolean = true
            override fun openHomeSettings() {}
        }
        val viewModel = LauncherViewModel(
            repository = appsRepo,
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = object : com.example.data.LanguageRepository {
                override val language: Flow<AppLanguage> = MutableStateFlow(AppLanguage.RUSSIAN)
                override suspend fun setLanguage(language: AppLanguage) {}
                override fun getResolvedLanguageBlocking(): AppLanguage = AppLanguage.RUSSIAN
            },
        )
        val spyView = RecordingHapticView(context)
        val deviceStatus = DeviceStatus(isWifiConnected = true, wifiPercent = 80, batteryPercent = 90)

        composeRule.setContent {
            val hostView = androidx.compose.ui.platform.LocalView.current
            androidx.compose.runtime.DisposableEffect(hostView) {
                var p: android.view.ViewParent? = hostView.parent
                while (p is androidx.compose.ui.platform.AbstractComposeView) {
                    p = p.parent
                }
                val parentGroup = p as? android.view.ViewGroup
                if (parentGroup != null && spyView.parent == null) {
                    parentGroup.addView(spyView)
                }
                onDispose {
                    (spyView.parent as? android.view.ViewGroup)?.removeView(spyView)
                }
            }
            val uiState by viewModel.uiState.collectAsState()
            VoidHomeTheme {
                CompositionLocalProvider(androidx.compose.ui.platform.LocalView provides spyView) {
                    LauncherScreen(
                        uiState = uiState,
                        deviceStatus = deviceStatus,
                        statusStreams = DeviceStatusStreams(deviceStatus),
                        onSearchQueryChange = {},
                        onClearSearch = {},
                        onLaunchApp = {},
                        onLaunchTopMatch = {},
                        onAddToHomeScreen = {},
                        onRemoveFromHomeScreen = {},
                        onOpenAppInfo = {},
                        onUninstallApp = {},
                        onSelectAppForMenu = {},
                        onDismissError = {},
                        onUpdateAlphabetSettingsChange = viewModel::onUpdateAlphabetSettingsChange,
                        onSetAlphabetVibration = viewModel::onSetAlphabetVibration,
                        onResetAlphabetSettings = viewModel::onResetAlphabetSettings,
                    )
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes().isNotEmpty()
        }

        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val railTouchX = railBounds.left + railBounds.width * 0.65f
        val rootCenterX = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.center.x

        // Rapid scrub from top letter to bottom letter without advancing SystemClock -> <=1 haptic due to 45ms rate limit
        spyView.calls.clear()
        composeRule.onRoot().performTouchInput {
            down(Offset(railTouchX, railBounds.top + railBounds.height * 0.15f))
            moveTo(Offset(railTouchX, railBounds.top + railBounds.height * 0.85f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals("Two rapid letter changes within 45ms must produce only 1 haptic", 1, spyView.calls.size)
        assertEquals(android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK to 0, spyView.calls.first())

        // Advance SystemClock by 50ms and scrub again -> 2nd haptic fires
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(50))
        composeRule.onRoot().performTouchInput {
            down(Offset(railTouchX, railBounds.top + railBounds.height * 0.15f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(2, spyView.calls.size)

        // Dismiss popup if open, then open Settings Hub -> Alphabet
        composeRule.onRoot().performTouchInput { click(Offset(rootCenterX * 0.3f, railBounds.center.y)) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_alphabet").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Verify Russian label and default checked state
        composeRule.onNodeWithTag("alphabet_vibration_row").assertTextContains("Вибрация алфавита")
        composeRule.onNodeWithTag("alphabet_vibration_row").assertIsOn()

        // Toggle OFF -> persists false, Reset button becomes enabled
        composeRule.onNodeWithTag("alphabet_vibration_row").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("alphabet_vibration_row").assertIsOff()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            !runBlocking { fontRepo.settings.first().alphabetVibrationEnabled }
        }

        // Close dialog and scrub after >45ms -> NO haptic when disabled
        composeRule.onNodeWithTag("alphabet_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_close").performClick()
        composeRule.waitForIdle()

        spyView.calls.clear()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(100))
        composeRule.onRoot().performTouchInput {
            down(Offset(railTouchX, railBounds.top + railBounds.height * 0.2f))
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(60))
            moveTo(Offset(railTouchX, railBounds.top + railBounds.height * 0.8f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals("Disabled toggle must suppress all alphabet haptics", 0, spyView.calls.size)

        // Re-open Alphabet settings and click "Сбросить алфавит" -> re-enables vibration & persists true
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_alphabet").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("alphabet_reset_button").performTouchInput {
            down(center)
            advanceEventTime(500L)
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("alphabet_vibration_row").assertIsOn()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            runBlocking { fontRepo.settings.first().alphabetVibrationEnabled }
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ru-w360dp-h900dp-xhdpi")
class AdaptiveHomeLimitRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class MemoryAppsRepository(
        private val apps: List<InstalledApp>,
        initialHomeKeys: List<String> = emptyList(),
    ) : AppsRepository {
        private val keys = MutableStateFlow(initialHomeKeys)
        override val homeAppKeys: Flow<List<String>> = keys
        override suspend fun loadInstalledApps(): List<InstalledApp> = apps
        override suspend fun addHomeApp(componentKey: String): Boolean = addHomeApp(componentKey, com.example.data.DEFAULT_HOME_APPS_LIMIT)
        override suspend fun addHomeApp(componentKey: String, maxHomeApps: Int): Boolean {
            val current = keys.value.toMutableList()
            if (componentKey in current) return true
            if (current.size >= maxHomeApps.coerceAtLeast(com.example.data.MIN_HOME_APPS_LIMIT)) return false
            current.add(componentKey)
            keys.value = current
            return true
        }
        override suspend fun removeHomeApp(componentKey: String) {
            keys.value = keys.value.filterNot { it == componentKey }
        }
        override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {
            keys.value = orderedKeys.filter { it.isNotBlank() }.distinct()
        }
        override fun launchApp(app: InstalledApp): Boolean = true
        override fun openAppInfo(packageName: String) {}
        override fun uninstallApp(packageName: String) {}
        override fun isDefaultLauncher(): Boolean = true
        override fun openHomeSettings() {}
    }

    @Test
    fun `adaptive home limit matches 8 on 360x640, more than 8 on 360x825, and min 3 on 360x300`() {
        // Pure formula checks (including SM-J500H 24dp status bar & 0dp hardware nav bar)
        assertEquals(8, com.example.ui.computeAdaptiveHomeAppLimit(640f - 154f - 66f))
        assertEquals(8, com.example.ui.computeAdaptiveHomeAppLimit(640f - 24f - 154f - 66f))
        assertEquals(12, com.example.ui.computeAdaptiveHomeAppLimit(825f - 154f - 66f))
        assertEquals(11, com.example.ui.computeAdaptiveHomeAppLimit(825f - 24f - 48f - 154f - 66f))
        assertEquals(3, com.example.ui.computeAdaptiveHomeAppLimit(300f - 154f - 66f))
        assertEquals(3, com.example.ui.computeAdaptiveHomeAppLimit(0f))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }
        val apps = (1..14).map { i -> InstalledApp("App$i", "com.adaptive.app$i", "Main") } +
            InstalledApp("Zulu", "com.adaptive.zulu", "Main")
        val initial8 = (1..8).map { "com.adaptive.app$it/Main" }
        val repo = MemoryAppsRepository(apps = apps, initialHomeKeys = initial8)
        val viewModel = LauncherViewModel(
            repository = repo,
            gesturesHintRepository = gesturesRepo,
        )
        var screenHeightDp by mutableStateOf(640.dp)
        val status = DeviceStatus(isWifiConnected = true, wifiPercent = 80, batteryPercent = 90)

        composeRule.setContent {
            val state by viewModel.uiState.collectAsState()
            VoidHomeTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = screenHeightDp)) {
                    LauncherScreen(
                        uiState = state,
                        deviceStatus = status,
                        statusStreams = DeviceStatusStreams(status),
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
                        onHomeAppLimitChanged = viewModel::onHomeAppLimitChanged,
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. 360x640dp -> limit == 8, Zulu cannot be added and subtitle reads 8
        assertEquals(8, viewModel.uiState.value.homeAppLimit)
        assertEquals(8, viewModel.uiState.value.homeApps.size)
        assertFalse(viewModel.uiState.value.canAddMoreHomeApps)

        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            swipe(
                start = Offset(centerX, centerY),
                end = Offset(centerX, bottom - 2f),
                durationMillis = 100,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("popup_app_com.adaptive.zulu").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_add_to_home").assertIsNotEnabled()
        composeRule.onNodeWithText("Выбрано максимум 8 приложений").assertIsDisplayed()
        composeRule.onNodeWithTag("popup_dismiss_scrim").performClick()
        composeRule.waitForIdle()

        // 2. Grow to 360x825dp (Redmi A3) -> limit > 8 (12), 9th and 10th apps can be added
        screenHeightDp = 825.dp
        composeRule.waitForIdle()
        assertEquals(12, viewModel.uiState.value.homeAppLimit)
        assertTrue(viewModel.uiState.value.homeAppLimit > 8)
        assertTrue(viewModel.uiState.value.canAddMoreHomeApps)

        viewModel.addToHomeScreen(apps[8]) // App9
        viewModel.addToHomeScreen(apps[9]) // App10
        composeRule.waitForIdle()
        assertEquals(10, viewModel.uiState.value.homeApps.size)
        composeRule.onNodeWithTag("home_item_com.adaptive.app10").assertIsDisplayed()

        // 3. Shrink to 360x300dp (small cover screen / split screen) -> limit == 3 (min clamped >= 3)
        screenHeightDp = 300.dp
        composeRule.waitForIdle()
        assertEquals(3, viewModel.uiState.value.homeAppLimit)
        assertEquals(3, viewModel.uiState.value.homeApps.size)
        assertFalse(viewModel.uiState.value.canAddMoreHomeApps)
        // Stored list is untouched (still 10 apps!)
        assertEquals(10, viewModel.uiState.value.allPinnedApps.size)

        // Search input still works and blocks adding with "Выбрано максимум 3 приложений"
        composeRule.onNodeWithTag("search_field").performTextInput("Zulu")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_item_com.adaptive.zulu").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_add_to_home").assertIsNotEnabled()
        composeRule.onNodeWithText("Выбрано максимум 3 приложений").assertIsDisplayed()

        // Close menu & resize back to 825dp -> search query retained cleanly (no activity restart / state loss) and clearing reveals all 10
        viewModel.selectAppForMenu(null)
        screenHeightDp = 825.dp
        composeRule.waitForIdle()
        assertEquals("Zulu", viewModel.uiState.value.searchQuery)
        composeRule.onNodeWithTag("clear_search_button").performClick()
        composeRule.waitForIdle()
        assertEquals(10, viewModel.uiState.value.homeApps.size)
        composeRule.onNodeWithTag("home_item_com.adaptive.app10").assertIsDisplayed()
    }

    @Test
    fun `saved list of 10 in DataStore shows 8 at 640dp, preserves order on reorder, restores 10 at 825dp, and formats EN string`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val enContext = createLocalizedContext(context, AppLanguage.ENGLISH)
        assertEquals("Maximum of 3 apps selected", enContext.getString(R.string.home_limit_reached, 3))
        assertEquals("Maximum of 12 apps selected", enContext.getString(R.string.home_limit_reached, 12))

        val gesturesRepo = DefaultGesturesHintRepository(context)
        val appsRepo = com.example.data.AndroidAppsRepository(context)
        val apps = (1..12).map { i -> InstalledApp("App$i", "com.store.app$i", "Main") }
        val tenKeys = (1..10).map { "com.store.app$it/Main" }

        runBlocking {
            context.launcherDataStore.edit { it.clear() }
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
            appsRepo.saveHomeAppOrder(tenKeys)
        }
        // DataStore stores all 10 keys without truncating at 8
        assertEquals(tenKeys, runBlocking { appsRepo.homeAppKeys.first() })

        val repoWithLoadedApps = object : AppsRepository by appsRepo {
            override suspend fun loadInstalledApps(): List<InstalledApp> = apps
        }
        val viewModel = LauncherViewModel(
            repository = repoWithLoadedApps,
            gesturesHintRepository = gesturesRepo,
        )
        var screenHeightDp by mutableStateOf(640.dp)
        val status = DeviceStatus(isWifiConnected = true, wifiPercent = 80, batteryPercent = 90)

        composeRule.setContent {
            val state by viewModel.uiState.collectAsState()
            VoidHomeTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = screenHeightDp)) {
                    LauncherScreen(
                        uiState = state,
                        deviceStatus = status,
                        statusStreams = DeviceStatusStreams(status),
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
                        onHomeAppLimitChanged = viewModel::onHomeAppLimitChanged,
                    )
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            viewModel.uiState.value.homeApps.size == 8
        }

        // At 640dp: 8 shown, app9 & app10 hidden, DataStore still holds all 10, empty_home_hint not shown, no star in rail
        assertEquals(8, viewModel.uiState.value.homeAppLimit)
        assertEquals(8, viewModel.uiState.value.homeApps.size)
        assertEquals(10, runBlocking { appsRepo.homeAppKeys.first().size })
        composeRule.onNodeWithTag("empty_home_hint").assertDoesNotExist()
        assertTrue('☆' !in viewModel.uiState.value.indexData.railSymbols)
        composeRule.onNodeWithTag("home_item_com.store.app8").assertIsDisplayed()
        composeRule.onNodeWithTag("home_item_com.store.app9").assertDoesNotExist()

        // Reorder visible app2 Up, then app4 ToTop, then app2 Down, then app4 ToEnd -> hidden app9 & app10 stay preserved!
        composeRule.onNodeWithTag("home_item_com.store.app2").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_move_up").performClick()
        composeRule.waitForIdle()
        assertEquals(
            listOf(2, 1, 3, 4, 5, 6, 7, 8, 9, 10).map { "com.store.app$it/Main" },
            runBlocking { appsRepo.homeAppKeys.first() },
        )

        composeRule.onNodeWithTag("home_item_com.store.app4").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_move_to_top").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_item_com.store.app2").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_move_down").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_item_com.store.app4").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_move_to_end").performClick()
        composeRule.waitForIdle()

        val expectedAfterReorder = listOf(1, 2, 3, 5, 6, 7, 8, 9, 10, 4).map { "com.store.app$it/Main" }
        assertEquals(expectedAfterReorder, runBlocking { appsRepo.homeAppKeys.first() })

        // Expand back to 825dp -> all 10 reappear in exact saved order!
        screenHeightDp = 825.dp
        composeRule.waitForIdle()
        assertEquals(12, viewModel.uiState.value.homeAppLimit)
        assertEquals(expectedAfterReorder, viewModel.uiState.value.homeApps.map { it.componentKey })
        composeRule.onNodeWithTag("home_item_com.store.app4").assertIsDisplayed()
        composeRule.onNodeWithTag("home_item_com.store.app10").assertIsDisplayed()
    }

    @Test
    fun `MainActivity declares configChanges to avoid restart on fold rotation and split screen`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val activityInfo = context.packageManager.getActivityInfo(
            android.content.ComponentName(context, MainActivity::class.java),
            0,
        )
        val requiredFlags = android.content.pm.ActivityInfo.CONFIG_ORIENTATION or
            android.content.pm.ActivityInfo.CONFIG_SCREEN_SIZE or
            android.content.pm.ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or
            android.content.pm.ActivityInfo.CONFIG_SCREEN_LAYOUT
        assertEquals(requiredFlags, activityInfo.configChanges and requiredFlags)
    }

    @Test
    fun `MainActivity locks screenOrientation to portrait while keeping configChanges`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val activityInfo = context.packageManager.getActivityInfo(
            android.content.ComponentName(context, MainActivity::class.java),
            0,
        )
        assertEquals(
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            activityInfo.screenOrientation,
        )
        val requiredFlags = android.content.pm.ActivityInfo.CONFIG_ORIENTATION or
            android.content.pm.ActivityInfo.CONFIG_SCREEN_SIZE or
            android.content.pm.ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or
            android.content.pm.ActivityInfo.CONFIG_SCREEN_LAYOUT
        assertEquals(requiredFlags, activityInfo.configChanges and requiredFlags)
    }
}


