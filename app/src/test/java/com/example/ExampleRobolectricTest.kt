package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Looper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AndroidAppsRepository
import com.example.data.AndroidWeatherLocationProvider
import com.example.data.AppsRepository
import com.example.data.AutoLocationStatus
import com.example.data.CitySearchResult
import com.example.data.CurrentWeatherResponse
import com.example.data.DefaultWeatherRepository
import com.example.data.DeviceStatus
import com.example.data.GeoCoordinates
import com.example.data.LocationResolutionResult
import com.example.data.MAX_HOME_APPS
import com.example.data.SavedCity
import com.example.data.StoredWeatherState
import com.example.data.SystemStatusMonitor
import com.example.data.DefaultWallpaperRepository
import com.example.data.WEATHER_REFRESH_INTERVAL_MS
import com.example.data.WallpaperRepository
import com.example.data.WallpaperSettings
import com.example.data.WeatherApiClient
import com.example.data.WeatherCondition
import com.example.data.WeatherLocationMode
import com.example.data.WeatherLocationProvider
import com.example.data.WeatherRepository
import com.example.data.WeatherSnapshot
import com.example.data.buildWallpaperColorMatrix
import com.example.data.calculateInSampleSize
import com.example.data.parseCurrentWeatherJson
import com.example.data.parseGeocodingJson
import com.example.data.parseNominatimReverseJson
import androidx.datastore.preferences.core.edit
import com.example.data.extractPrimaryIconColor
import com.example.data.extractPrimaryIconColorArgb
import com.example.data.launcherDataStore
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.model.toStableList
import com.example.ui.AppIconMapper
import com.example.ui.LauncherScreen
import com.example.ui.LauncherViewModel
import com.example.ui.batteryColorForPercent
import com.example.ui.computeAutoFitTextStyle
import com.example.ui.theme.BatteryHighGreen
import com.example.ui.theme.BatteryLowRed
import com.example.ui.theme.BatteryMediumYellow
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidHomeTheme
import com.example.ui.theme.launcherTypography
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import java.io.IOException
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ru")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performHoldClick(): androidx.compose.ui.test.SemanticsNodeInteraction =
        performTouchInput {
            down(center)
            advanceEventTime(500L)
            up()
        }

    @Test
    fun `app name matches Void Home and package matches applicationId`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Void Home", appName)
        assertEquals("io.github.gadjendra.voidhome", context.packageName)
    }

    @Test
    fun `manifest declares HOME and DEFAULT intent categories`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        val activities = context.packageManager.queryIntentActivities(homeIntent, 0)
        val hasLauncherEntry = activities.any { it.activityInfo.packageName == context.packageName }
        assertTrue("MainActivity must resolve ACTION_MAIN with HOME and DEFAULT categories", hasLauncherEntry)
    }

    @Test
    fun `battery color blends smoothly across green yellow orange and red stops`() {
        assertEquals(BatteryHighGreen, batteryColorForPercent(100))
        assertEquals(BatteryHighGreen, batteryColorForPercent(70))
        assertEquals(BatteryMediumYellow, batteryColorForPercent(50))
        assertEquals(BatteryLowRed, batteryColorForPercent(20))
        assertEquals(BatteryLowRed, batteryColorForPercent(0))

        // 60% blends smoothly between green and yellow (higher green and red than pure green, vibrant saturation)
        val sixty = batteryColorForPercent(60f)
        assertTrue("60% red should be warmer than pure green", sixty.red > BatteryHighGreen.red)
        assertTrue("60% green should stay bright", sixty.green > 0.85f)

        // 35% blends smoothly between yellow and red through vivid orange (not muddy brown)
        val thirtyFive = batteryColorForPercent(35f)
        assertTrue("35% red channel should stay high", thirtyFive.red > 0.90f)
        assertTrue("35% green channel should be orange midpoint", thirtyFive.green in 0.40f..0.65f)
        assertTrue("35% blue channel should stay low for clean orange", thirtyFive.blue < 0.25f)
    }

    @Test
    fun `empty home screen shows Russian hint and ignores uninstalled saved apps`() {
        val fakeRepo = FakeAppsRepository(
            apps = listOf(
                InstalledApp("Браузер", "com.example.browser", "Main"),
                InstalledApp("Камера", "com.example.camera", "Main"),
            ),
            initialHomeKeys = listOf("com.removed.app/Main"),
        )
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("empty_home_hint").assertIsDisplayed()
        composeRule.onNodeWithTag("home_app_list").assertDoesNotExist()

        // Search still searches all installed apps
        composeRule.onNodeWithTag("search_field").performTextInput("Кам")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_item_com.example.camera").assertIsDisplayed().performClick()
        assertEquals("com.example.camera", fakeRepo.lastLaunchedPackage)
    }

    @Test
    fun `add via popup long press, preserve order, enforce max 8 limit, and remove from home`() {
        val apps = (1..8).map { i ->
            InstalledApp("App$i", "com.example.app$i", "Main")
        } + InstalledApp("Beta", "com.example.beta", "Main")
        val preChosen = (1..8).map { "com.example.app$it/Main" }
        val fakeRepo = FakeAppsRepository(
            apps = apps,
            initialHomeKeys = listOf(
                "com.example.app3/Main",
                "com.example.app1/Main",
            ),
        )
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        // Order preserved: App3 then App1
        assertEquals(listOf("App3", "App1"), viewModel.uiState.value.homeApps.map { it.label })
        composeRule.onNodeWithTag("home_item_com.example.app3").assertIsDisplayed()
        composeRule.onNodeWithTag("home_item_com.example.app1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_item_com.example.beta").assertDoesNotExist()

        // Open 'B' bucket on scroller: home list hides, popup appears, long-press Beta, and add it to home screen
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            swipe(
                start = Offset(centerX, centerY),
                end = Offset(centerX, bottom - 2f),
                durationMillis = 100,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_app_list").assertDoesNotExist()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("popup_app_com.example.beta").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_add_to_home").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("App3", "App1", "Beta"), viewModel.uiState.value.homeApps.map { it.label })

        // Dismiss popup restores home list, then remove App3 from home list
        composeRule.onNodeWithTag("popup_dismiss_scrim").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
        composeRule.onNodeWithTag("home_item_com.example.app3").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_remove_from_home").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("App1", "Beta"), viewModel.uiState.value.homeApps.map { it.label })

        // Fill up to 8 chosen apps, then open popup for 'B' and verify Beta cannot be added
        fakeRepo.setHomeKeys(preChosen)
        composeRule.waitForIdle()
        assertEquals(8, viewModel.uiState.value.homeApps.size)

        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            swipe(
                start = Offset(centerX, centerY),
                end = Offset(centerX, bottom - 2f),
                durationMillis = 100,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("popup_app_com.example.beta").performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_add_to_home").assertIsNotEnabled()
        composeRule.onNodeWithTag("sheet_limit_message", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Выбрано максимум 8 приложений").assertIsDisplayed()
    }

    @Test
    fun `index buckets classify Cyrillic, Latin, symbols, and other scripts`() {
        assertEquals('Б', InstalledApp("Браузер", "com.b", "Main").indexBucket)
        assertEquals('Ё', InstalledApp("ёжик", "com.yo", "Main").indexBucket)
        assertEquals('Z', InstalledApp("zen", "com.z", "Main").indexBucket)
        assertEquals(InstalledApp.SYMBOL_BUCKET, InstalledApp("1Password", "com.1p", "Main").indexBucket)
        assertEquals(InstalledApp.OTHER_BUCKET, InstalledApp("Δelta", "com.delta", "Main").indexBucket)
    }

    @Test
    fun `alphabet rail includes only populated letters with Cyrillic before Latin`() {
        val fakeRepo = FakeAppsRepository(
            apps = listOf(
                InstalledApp("1Password", "com.1p", "Main"),
                InstalledApp("Камера", "com.cam", "Main"),
                InstalledApp("Браузер", "com.browser", "Main"),
                InstalledApp("YouTube", "com.yt", "Main"),
                InstalledApp("Chrome", "com.chrome", "Main"),
                InstalledApp("Δelta", "com.delta", "Main"),
            ),
            initialHomeKeys = listOf("com.cam/Main"),
        )
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                InstalledApp.SYMBOL_BUCKET,
                'Б',
                'К',
                'C',
                'Y',
                InstalledApp.OTHER_BUCKET,
            ),
            viewModel.uiState.value.indexData.railSymbols,
        )

        // Tap bottom of rail ('◦') to open Δelta, then launch it and verify home list returns
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            swipe(
                start = Offset(centerX, centerY),
                end = Offset(centerX, bottom - 2f),
                durationMillis = 80,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("home_app_list").assertDoesNotExist()
        composeRule.onNodeWithTag("popup_app_com.delta").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("com.delta", fakeRepo.lastLaunchedPackage)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
    }

    @Test
    fun `renders single battery percentage and Russian date`() {
        val fakeRepo = FakeAppsRepository(emptyList())
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("10:09").assertIsDisplayed()
        composeRule.onNodeWithText("MTS").assertIsDisplayed()
        composeRule.onNodeWithText("4G").assertIsDisplayed()
        composeRule.onNodeWithText("92%").assertIsDisplayed()
        composeRule.onNodeWithText("СР, 25 ОКТ").assertIsDisplayed()
        assertEquals(1, composeRule.onAllNodesWithText("88%").fetchSemanticsNodes().size)
    }

    @Test
    fun `battery ring and network indicators display real values and ignore long press`() {
        val fakeRepo = FakeAppsRepository(emptyList())
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus().copy(isBatteryCharging = false),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("88%").assertIsDisplayed()
        composeRule.onNodeWithText("92%").assertIsDisplayed()
        composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true)
            .assertContentDescriptionEquals("Мобильный интернет: простой")

        composeRule.onNodeWithTag("battery_ring").performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("88%").assertIsDisplayed()
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("92%").assertIsDisplayed()
        composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true)
            .assertContentDescriptionEquals("Мобильный интернет: простой")
    }

    @Test
    fun `cellular and wifi indicators animate smoothly across signal changes`() {
        val fakeRepo = FakeAppsRepository(emptyList())
        val viewModel = LauncherViewModel(fakeRepo)
        val statusFlow = MutableStateFlow(sampleStatus().copy(cellularBars = 4, wifiPercent = 92))

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("92%").assertIsDisplayed()

        statusFlow.value = sampleStatus().copy(cellularBars = 1, wifiPercent = 35)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("35%").assertIsDisplayed()

        statusFlow.value = sampleStatus().copy(cellularBars = 0, networkType = "", wifiPercent = 0, isWifiConnected = false)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("0%").assertIsDisplayed()
    }

    @Test
    fun `battery ring charging pulses cleanly and resets when unplugged`() {
        val fakeRepo = FakeAppsRepository(emptyList())
        val viewModel = LauncherViewModel(fakeRepo)
        val statusFlow = MutableStateFlow(sampleStatus().copy(isBatteryCharging = true))

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_percent_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("battery_charging_bolt", useUnmergedTree = true).assertIsDisplayed()

        // Step clock across different pulse phases while charging
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithTag("battery_percent_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("battery_charging_bolt", useUnmergedTree = true).assertIsDisplayed()

        // Unplugging stops pulse animations and hides the bolt while keeping percentage at full brightness
        composeRule.mainClock.autoAdvance = true
        statusFlow.value = sampleStatus().copy(isBatteryCharging = false)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_percent_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("battery_charging_bolt", useUnmergedTree = true).assertDoesNotExist()
    }

    @Config(qualifiers = "ru-w360dp-h780dp-xhdpi")
    @Test
    fun `home app list is left-aligned with icon on left and label on right clearing alphabet rail`() {
        val fakeRepo = FakeAppsRepository(
            apps = listOf(
                InstalledApp("Чат", "com.chat", "Main"),
                InstalledApp("Сообщения", "com.msg", "Main"),
                InstalledApp("Очень длинное название приложения которое должно сжаться", "com.verylong", "Main"),
            ),
            initialHomeKeys = listOf("com.chat/Main", "com.msg/Main"),
        )
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        val density = ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density

        val listBounds = composeRule.onNodeWithTag("home_app_list").fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val chatIcon = composeRule.onNodeWithTag("home_icon_com.chat", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val msgIcon = composeRule.onNodeWithTag("home_icon_com.msg", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val chatText = composeRule.onNodeWithTag("home_label_com.chat", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val msgText = composeRule.onNodeWithTag("home_label_com.msg", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

        // Icons form a straight vertical column on the LEFT of the block, labels start right of icons
        assertEquals(chatIcon.left, msgIcon.left, 1f)
        assertEquals(chatIcon.right, msgIcon.right, 1f)
        assertTrue("Label must be to the right of icon", chatText.left > chatIcon.right)
        assertTrue("Label must be to the right of icon", msgText.left > msgIcon.right)
        assertEquals(chatText.left, msgText.left, 1f)

        // Block starts near the 20dp left margin and stays clear of the alphabet rail on the right
        assertTrue("Expected left-aligned list near 20dp margin (left=${listBounds.left / density}dp)", listBounds.left / density < 32f)
        assertTrue("List block should wrap short names", listBounds.width < railBounds.left * 0.9f)
        assertTrue("List must not overlap alphabet rail", listBounds.right <= railBounds.left)

        // Adding a very long app name keeps list left-aligned and strictly left of the alphabet rail
        fakeRepo.setHomeKeys(listOf("com.chat/Main", "com.msg/Main", "com.verylong/Main"))
        composeRule.waitForIdle()
        val expandedBounds = composeRule.onNodeWithTag("home_app_list").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Long name must stay clear of alphabet rail (listRight=${expandedBounds.right / density}dp, railLeft=${railBounds.left / density}dp)",
            expandedBounds.right <= railBounds.left - 4f * density,
        )
    }

    @Test
    fun `computeAutoFitTextStyle shrinks down to 70 percent before truncating end and monospace uses smaller base size`() {
        var baseSp = 0f
        var shrunkSp = 0f
        var clampedMinSp = 0f
        val propHeadlineSp = launcherTypography(com.example.data.LauncherFontOption.ROBOTO).headlineLarge.fontSize.value
        val monoHeadlineSp = launcherTypography(com.example.data.LauncherFontOption.JETBRAINS_MONO).headlineLarge.fontSize.value
        assertTrue("Expected monospace headline ($monoHeadlineSp) smaller than proportional ($propHeadlineSp)", monoHeadlineSp < propHeadlineSp)

        composeRule.setContent {
            VoidHomeTheme(fontOption = com.example.data.LauncherFontOption.JETBRAINS_MONO) {
                val textMeasurer = rememberTextMeasurer()
                val style = MaterialTheme.typography.headlineLarge
                val sample = "Google Play"
                val fullWidth = textMeasurer.measure(sample, style = style, maxLines = 1, softWrap = false).size.width

                baseSp = computeAutoFitTextStyle(
                    text = sample,
                    baseStyle = style,
                    maxWidthPx = fullWidth + 50,
                    textMeasurer = textMeasurer,
                ).fontSize.value

                shrunkSp = computeAutoFitTextStyle(
                    text = sample,
                    baseStyle = style,
                    maxWidthPx = (fullWidth * 0.85f).toInt().coerceAtLeast(10),
                    textMeasurer = textMeasurer,
                ).fontSize.value

                clampedMinSp = computeAutoFitTextStyle(
                    text = "Очень длинное название приложения которое никак не влезет полностью",
                    baseStyle = style,
                    maxWidthPx = (fullWidth * 0.60f).toInt().coerceAtLeast(10),
                    textMeasurer = textMeasurer,
                ).fontSize.value
            }
        }
        composeRule.waitForIdle()

        assertEquals(monoHeadlineSp, baseSp, 0.05f)
        assertTrue("Expected medium-long label to shrink ($shrunkSp < $baseSp)", shrunkSp < baseSp && shrunkSp >= baseSp * 0.70f - 0.1f)
        assertEquals(baseSp * 0.70f, clampedMinSp, 0.25f)
    }

    @Test
    fun `reorder home apps via long press menu with disabled bounds and persistent order`() {
        val fakeRepo = FakeAppsRepository(
            apps = listOf(
                InstalledApp("Первый", "com.first", "Main"),
                InstalledApp("Второй", "com.second", "Main"),
                InstalledApp("Третий", "com.third", "Main"),
            ),
            initialHomeKeys = listOf("com.first/Main", "com.second/Main", "com.third/Main"),
        )
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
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
                )
            }
        }
        composeRule.waitForIdle()

        // First app: verify exact menu items in order, absence of App Info & Uninstall, disabled bounds, then move to end
        composeRule.onNodeWithTag("home_item_com.first").performTouchInput { longClick() }
        composeRule.waitForIdle()

        val openBounds = composeRule.onNodeWithTag("sheet_open_app").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val upBounds = composeRule.onNodeWithTag("sheet_move_up").assertIsDisplayed().assertIsNotEnabled().fetchSemanticsNode().boundsInRoot
        val downBounds = composeRule.onNodeWithTag("sheet_move_down").assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInRoot
        val topBounds = composeRule.onNodeWithTag("sheet_move_to_top").assertIsDisplayed().assertIsNotEnabled().fetchSemanticsNode().boundsInRoot
        val endBounds = composeRule.onNodeWithTag("sheet_move_to_end").assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInRoot
        val removeBounds = composeRule.onNodeWithTag("sheet_remove_from_home").assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInRoot

        composeRule.onNodeWithTag("sheet_app_info").assertDoesNotExist()
        composeRule.onNodeWithTag("sheet_uninstall_app").assertDoesNotExist()
        assertTrue(openBounds.top < upBounds.top)
        assertTrue(upBounds.top < downBounds.top)
        assertTrue(downBounds.top < topBounds.top)
        assertTrue(topBounds.top < endBounds.top)
        assertTrue(endBounds.top < removeBounds.top)

        composeRule.onNodeWithTag("sheet_move_to_end").performClick()
        composeRule.waitForIdle()
        assertEquals(
            listOf("com.second/Main", "com.third/Main", "com.first/Main"),
            viewModel.uiState.value.homeApps.map { it.componentKey },
        )

        // Last app (now com.first): Ниже and В конец are disabled; Выше and В начало are enabled -> move to top
        composeRule.onNodeWithTag("home_item_com.first").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_move_down").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("sheet_move_to_end").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("sheet_move_up").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("sheet_move_to_top").assertIsDisplayed().assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(
            listOf("com.first/Main", "com.second/Main", "com.third/Main"),
            viewModel.uiState.value.homeApps.map { it.componentKey },
        )

        // Middle app: move down swaps with last, then Убрать only removes from home list without uninstalling
        composeRule.onNodeWithTag("home_item_com.second").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_move_down").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(
            listOf("com.first/Main", "com.third/Main", "com.second/Main"),
            viewModel.uiState.value.homeApps.map { it.componentKey },
        )

        composeRule.onNodeWithTag("home_item_com.third").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_remove_from_home").performClick()
        composeRule.waitForIdle()
        assertEquals(
            listOf("com.first/Main", "com.second/Main"),
            viewModel.uiState.value.homeApps.map { it.componentKey },
        )
        assertEquals(0, fakeRepo.uninstallCallCount)
    }

    @Test
    fun `AndroidAppsRepository persists reordered home apps across instances`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = AndroidAppsRepository(context)
        val expectedOrder = listOf("com.gamma/Main", "com.alpha/Main", "com.beta/Main")
        repo1.saveHomeAppOrder(expectedOrder)

        val repo2 = AndroidAppsRepository(context)
        val restored = repo2.homeAppKeys.first()
        assertEquals(expectedOrder, restored)
    }

    @Test
    fun `manifest declares INTERNET and ACCESS_COARSE_LOCATION without FINE location`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val permissions = packageInfo.requestedPermissions?.toList().orEmpty()
        assertTrue(Manifest.permission.INTERNET in permissions)
        assertTrue(Manifest.permission.ACCESS_COARSE_LOCATION in permissions)
        assertTrue(Manifest.permission.ACCESS_FINE_LOCATION !in permissions)
    }

    @Test
    fun `open-meteo parsers extract cities, current weather, and WMO conditions`() {
        val geocodingJson = """
            {
              "results": [
                {
                  "id": 524901,
                  "name": "Москва",
                  "latitude": 55.75222,
                  "longitude": 37.61556,
                  "country": "Россия",
                  "admin1": "Москва"
                },
                {
                  "id": 498817,
                  "name": "Санкт-Петербург",
                  "latitude": 59.93863,
                  "longitude": 30.31413,
                  "country": "Россия",
                  "admin1": "Санкт-Петербург"
                }
              ]
            }
        """.trimIndent()
        val cities = parseGeocodingJson(geocodingJson)
        assertEquals(2, cities.size)
        assertEquals("Москва", cities[0].name)
        assertEquals("Москва, Россия", cities[0].subtitle())

        val emptySearch = parseGeocodingJson("""{"generationtime_ms": 0.4}""")
        assertTrue(emptySearch.isEmpty())

        val currentWeather = parseCurrentWeatherJson(
            """{"current": {"temperature_2m": -0.2, "weather_code": 73}}""",
        )
        assertEquals(0, currentWeather.temperatureC)
        assertEquals(73, currentWeather.weatherCode)

        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmoCode(0))
        assertEquals(WeatherCondition.CLOUDY, WeatherCondition.fromWmoCode(2))
        assertEquals(WeatherCondition.FOG, WeatherCondition.fromWmoCode(45))
        assertEquals(WeatherCondition.RAIN, WeatherCondition.fromWmoCode(61))
        assertEquals(WeatherCondition.SNOW, WeatherCondition.fromWmoCode(73))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmoCode(95))
    }

    @Test
    fun `weather repository caches city and weather, throttles 30m, and keeps cache offline`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var currentTimeMs = 10_000_000L
        var shouldFail = false
        var fetchCalls = 0
        var nextTemp = 15

        val fakeClient = object : WeatherApiClient {
            override suspend fun searchCities(query: String): List<CitySearchResult> = emptyList()
            override suspend fun fetchCurrentWeather(latitude: Double, longitude: Double): CurrentWeatherResponse {
                fetchCalls += 1
                if (shouldFail) throw IOException("No network")
                return CurrentWeatherResponse(temperatureC = nextTemp, weatherCode = 61)
            }
        }

        val repo1 = DefaultWeatherRepository(
            context = context,
            apiClient = fakeClient,
            nowMs = { currentTimeMs },
        )
        repo1.selectCity(
            CitySearchResult(
                id = 524901L,
                name = "Москва",
                admin1 = "Москва",
                country = "Россия",
                latitude = 55.75222,
                longitude = 37.61556,
            ),
        )

        val saved1 = repo1.weatherState.first()
        assertEquals("Москва", saved1.selectedCity?.name)
        assertEquals(15, saved1.snapshot?.temperatureC)
        assertEquals(1, fetchCalls)

        // Within 30 minutes: should NOT hit network again
        currentTimeMs += WEATHER_REFRESH_INTERVAL_MS - 1_000L
        nextTemp = 99
        repo1.refreshIfNeeded(force = false)
        assertEquals(1, fetchCalls)
        assertEquals(15, repo1.weatherState.first().snapshot?.temperatureC)

        // Past 30 minutes while offline: keeps cached 15°C without wiping snapshot
        currentTimeMs += 2_000L
        shouldFail = true
        repo1.refreshIfNeeded(force = false)
        assertEquals(2, fetchCalls)
        assertEquals(15, repo1.weatherState.first().snapshot?.temperatureC)

        // Back online after restart (new repository instance restores city + cache and fetches fresh)
        shouldFail = false
        nextTemp = 19
        val repo2 = DefaultWeatherRepository(
            context = context,
            apiClient = fakeClient,
            nowMs = { currentTimeMs },
        )
        assertNotNull(repo2.weatherState.first().selectedCity)
        repo2.refreshIfNeeded(force = false)
        assertEquals(3, fetchCalls)
        assertEquals(19, repo2.weatherState.first().snapshot?.temperatureC)
    }

    @Test
    fun `weather block shows choose city initially, picks city via dialog, and shows dash when offline without cache`() {
        val fakeAppsRepo = FakeAppsRepository(emptyList())
        val fakeWeatherRepo = FakeWeatherRepository()
        val viewModel = LauncherViewModel(fakeAppsRepo, fakeWeatherRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onOpenCityPicker = viewModel::openCityPicker,
                    onCloseCityPicker = viewModel::closeCityPicker,
                    onCitySearchQueryChange = viewModel::onCitySearchQueryChange,
                    onCitySearchSubmit = viewModel::submitCitySearch,
                    onSelectCity = viewModel::selectCity,
                )
            }
        }
        composeRule.waitForIdle()

        // No city chosen yet -> "Выбери город"
        composeRule.onNodeWithText("Выбери город").assertIsDisplayed()

        // Long press weather block -> opens "Город" dialog
        composeRule.onNodeWithTag("weather_block").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("city_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Город").assertIsDisplayed()

        // Search and pick city -> updates to fetched weather
        fakeWeatherRepo.searchResults = listOf(
            CitySearchResult(101L, "Казань", "Татарстан", "Россия", 55.79, 49.12),
        )
        fakeWeatherRepo.nextWeather = CurrentWeatherResponse(temperatureC = 12, weatherCode = 61)
        composeRule.onNodeWithTag("city_search_field").performTextInput("Казань")
        composeRule.onNodeWithTag("city_search_field").performImeAction()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Татарстан, Россия").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("city_result_101", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Татарстан, Россия").assertIsDisplayed()
        composeRule.onNodeWithTag("city_result_101").performHoldClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("12°C, дождь").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_icon", useUnmergedTree = true).assertIsDisplayed()

        // Selecting a new city while offline with no prior snapshot -> shows "—"
        fakeWeatherRepo.nextWeather = null
        fakeWeatherRepo.setRawState(
            StoredWeatherState(
                selectedCity = SavedCity("Сочи", "Краснодарский край", "Россия", 43.58, 39.72),
                snapshot = null,
            ),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("—").assertIsDisplayed()
    }

    @Test
    fun `AndroidWeatherLocationProvider reads LocationManager network last known location and reverse JSON`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val provider = AndroidWeatherLocationProvider(app)

        // Initially no permission -> PermissionDenied
        assertEquals(LocationResolutionResult.PermissionDenied, provider.getCurrentCoordinates())

        // Grant ACCESS_COARSE_LOCATION and set NETWORK_PROVIDER last known location
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        val lm = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val shadowLm = Shadows.shadowOf(lm)
        shadowLm.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        val loc = Location(LocationManager.NETWORK_PROVIDER).apply {
            latitude = 53.1959
            longitude = 50.1002
        }
        shadowLm.setLastKnownLocation(LocationManager.NETWORK_PROVIDER, loc)

        val result = provider.getCurrentCoordinates()
        assertTrue(result is LocationResolutionResult.Success)
        val coords = (result as LocationResolutionResult.Success).coordinates
        assertEquals(53.1959, coords.latitude, 0.0001)
        assertEquals(50.1002, coords.longitude, 0.0001)

        val parsedCity = parseNominatimReverseJson(
            """{"address":{"city":"Самара","state":"Самарская область","country":"Россия"}}""",
            53.1959,
            50.1002,
        )
        assertEquals("Самара", parsedCity?.name)
        assertEquals("Самарская область, Россия", parsedCity?.subtitle())
    }

    @Test
    fun `weather repository auto mode resolves city, throttles 30m without querying location, and falls back to manual`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var currentTimeMs = 50_000_000L
        var locationCalls = 0
        var weatherCalls = 0
        var nextLocationResult: LocationResolutionResult = LocationResolutionResult.Success(
            GeoCoordinates(53.1959, 50.1002),
        )
        var nextResolvedCity = SavedCity("Самара", "Самарская область", "Россия", 53.1959, 50.1002)

        val fakeLocationProvider = object : WeatherLocationProvider {
            override fun hasLocationPermission(): Boolean =
                nextLocationResult !is LocationResolutionResult.PermissionDenied

            override suspend fun getCurrentCoordinates(): LocationResolutionResult {
                locationCalls += 1
                return nextLocationResult
            }

            override suspend fun resolveCityName(latitude: Double, longitude: Double): SavedCity =
                nextResolvedCity
        }

        val fakeApiClient = object : WeatherApiClient {
            override suspend fun searchCities(query: String): List<CitySearchResult> = emptyList()
            override suspend fun fetchCurrentWeather(latitude: Double, longitude: Double): CurrentWeatherResponse {
                weatherCalls += 1
                return if (latitude > 55.0) {
                    CurrentWeatherResponse(temperatureC = 14, weatherCode = 2)
                } else {
                    CurrentWeatherResponse(temperatureC = 21, weatherCode = 0)
                }
            }
        }

        val repo1 = DefaultWeatherRepository(
            context = context,
            apiClient = fakeApiClient,
            locationProvider = fakeLocationProvider,
            nowMs = { currentTimeMs },
        )

        // First pick manual city as fallback
        repo1.selectCity(
            CitySearchResult(1L, "Москва", "Москва", "Россия", 55.7522, 37.6156),
        )
        assertEquals(14, repo1.weatherState.first().snapshot?.temperatureC)
        assertEquals(0, locationCalls)

        // Switch to AUTO -> resolves Самара and persists AUTO across restart
        repo1.setLocationMode(WeatherLocationMode.AUTO)
        val autoState = repo1.weatherState.first()
        assertEquals(WeatherLocationMode.AUTO, autoState.mode)
        assertEquals("Самара", autoState.selectedCity?.name)
        assertEquals("Самара", autoState.autoCity?.name)
        assertEquals(21, autoState.snapshot?.temperatureC)
        assertEquals(1, locationCalls)

        // Within 30 minutes -> refreshIfNeeded does NOT touch LocationManager or API
        currentTimeMs += WEATHER_REFRESH_INTERVAL_MS - 1_000L
        val repo2 = DefaultWeatherRepository(
            context = context,
            apiClient = fakeApiClient,
            locationProvider = fakeLocationProvider,
            nowMs = { currentTimeMs },
        )
        assertEquals(WeatherLocationMode.AUTO, repo2.weatherState.first().mode)
        repo2.refreshIfNeeded(force = false)
        assertEquals(1, locationCalls)

        // Past 30 minutes & location permission denied -> falls back cleanly to manual Москва (14°C)
        currentTimeMs += 2_000L
        nextLocationResult = LocationResolutionResult.PermissionDenied
        repo2.refreshIfNeeded(force = false)
        val fallbackState = repo2.weatherState.first()
        assertTrue(fallbackState.isUsingManualFallback)
        assertEquals(AutoLocationStatus.PERMISSION_DENIED, fallbackState.autoStatus)
        assertEquals("Москва", fallbackState.selectedCity?.name)
        assertEquals(14, fallbackState.snapshot?.temperatureC)
    }

    @Test
    fun `city picker dialog switches between Manual and Auto and displays auto-detected city`() {
        val fakeAppsRepo = FakeAppsRepository(emptyList())
        val fakeWeatherRepo = FakeWeatherRepository()
        val viewModel = LauncherViewModel(fakeAppsRepo, fakeWeatherRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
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
                )
            }
        }
        composeRule.waitForIdle()

        // Open weather dialog
        composeRule.onNodeWithTag("weather_block").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weather_mode_manual").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_mode_auto").assertIsDisplayed()

        // Grant permission in Robolectric shadow so tapping Auto resolves without blocking system dialog
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        fakeWeatherRepo.autoResolvedCity = SavedCity("Самара", "Самарская область", "Россия", 53.19, 50.10)
        fakeWeatherRepo.nextAutoWeather = CurrentWeatherResponse(temperatureC = 22, weatherCode = 0)

        composeRule.onNodeWithTag("weather_mode_auto").performHoldClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weather_auto_city_name").assertIsDisplayed()
        composeRule.onNodeWithText("Авто: Самара").assertIsDisplayed()
        composeRule.onNodeWithText("Сейчас: Самара").assertIsDisplayed()

        // Close dialog -> weather block displays auto-detected weather
        composeRule.onNodeWithTag("city_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("22°C, ясно").assertIsDisplayed()
    }

    @Test
    fun `SystemStatusMonitor detects mobile byte growth, holds active for 3 seconds, and stops on pause`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var rxBytes = 1_000L
        var txBytes = 500L
        var readCalls = 0
        val monitor = SystemStatusMonitor(
            context = context,
            readMobileBytes = {
                readCalls += 1
                rxBytes to txBytes
            },
        )

        // Baseline read on resume -> not active yet
        monitor.startTrafficPolling()
        assertEquals(1, readCalls)
        assertEquals(false, monitor.status.value.isMobileDataActive)

        // Advance 1s with byte growth -> active
        rxBytes += 256L
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_000L, TimeUnit.MILLISECONDS)
        assertEquals(2, readCalls)
        assertEquals(true, monitor.status.value.isMobileDataActive)

        // Advance 1s with no growth -> still active within 3s hold
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_000L, TimeUnit.MILLISECONDS)
        assertEquals(3, readCalls)
        assertEquals(true, monitor.status.value.isMobileDataActive)

        // Advance another 1s with no growth (2s elapsed) -> still active within 3s hold
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_000L, TimeUnit.MILLISECONDS)
        assertEquals(4, readCalls)
        assertEquals(true, monitor.status.value.isMobileDataActive)

        // Advance another 1s (3s elapsed) -> hold expired, back to idle
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_000L, TimeUnit.MILLISECONDS)
        assertEquals(5, readCalls)
        assertEquals(false, monitor.status.value.isMobileDataActive)

        // Advance 1s with tx growth -> active again
        txBytes += 128L
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_000L, TimeUnit.MILLISECONDS)
        assertEquals(6, readCalls)
        assertEquals(true, monitor.status.value.isMobileDataActive)

        // Pause -> resets state immediately and stops polling completely
        monitor.stopTrafficPolling()
        assertEquals(false, monitor.status.value.isMobileDataActive)
        rxBytes += 9_999L
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(3_000L, TimeUnit.MILLISECONDS)
        assertEquals(6, readCalls)
        assertEquals(false, monitor.status.value.isMobileDataActive)
    }

    @Test
    fun `mobile data indicator renders beside network type and reflects active and idle states`() {
        val fakeRepo = FakeAppsRepository(emptyList())
        val viewModel = LauncherViewModel(fakeRepo)
        val statusFlow = MutableStateFlow(sampleStatus().copy(isMobileDataActive = false))

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        val operatorBounds = composeRule.onNodeWithTag("operator_text").fetchSemanticsNode().boundsInRoot
        val indicatorNode = composeRule.onNodeWithTag("mobile_data_indicator")
        indicatorNode.assertIsDisplayed()
        indicatorNode.assertContentDescriptionEquals("Мобильный интернет: простой")
        val indicatorBounds = indicatorNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Mobile indicator must be placed right of operator name (${indicatorBounds.left} > ${operatorBounds.right})",
            indicatorBounds.left > operatorBounds.right,
        )
        assertEquals(
            "Mobile indicator must be vertically centered on operator line",
            operatorBounds.center.y,
            indicatorBounds.center.y,
            2.5f,
        )

        statusFlow.value = sampleStatus().copy(isMobileDataActive = true)
        composeRule.waitForIdle()
        indicatorNode.assertContentDescriptionEquals("Мобильный интернет: идёт трафик")
    }

    @Test
    fun `home icon mapper, HomeIconStyle migration, and primary icon color extractor work reliably`() {
        val camera = InstalledApp("Камера", "com.android.camera", "Main")
        val ozon = InstalledApp("Ozon", "ru.ozon.app.android", "Main")
        val sber = InstalledApp("СберБанк", "ru.sberbankmobile", "Main")
        val yandexGo = InstalledApp("Яндекс Go", "ru.yandex.taxi", "Main")

        assertNotNull(AppIconMapper.matchedLinearIconOrNull(camera))
        assertEquals(null, AppIconMapper.matchedLinearIconOrNull(ozon))
        assertEquals(null, AppIconMapper.matchedLinearIconOrNull(sber))
        assertEquals(null, AppIconMapper.matchedLinearIconOrNull(yandexGo))

        assertEquals(
            listOf(
                HomeIconStyle.SYSTEM,
                HomeIconStyle.CIRCLE_IN_CIRCLE,
                HomeIconStyle.MONOGRAM,
                HomeIconStyle.DASH,
                HomeIconStyle.DOT,
                HomeIconStyle.BRACKETS,
                HomeIconStyle.NUMBER,
                HomeIconStyle.COLOR_DOT,
                HomeIconStyle.ACCENT_LINE,
                HomeIconStyle.TEXT_ONLY,
            ),
            HomeIconStyle.entries,
        )
        assertEquals(HomeIconStyle.SYSTEM, HomeIconStyle.fromStorage(null))
        assertEquals(HomeIconStyle.SYSTEM, HomeIconStyle.fromStorage("geometry"))
        assertEquals(HomeIconStyle.SYSTEM, HomeIconStyle.fromStorage("unknown_future_style"))
        assertEquals(HomeIconStyle.COLOR_DOT, HomeIconStyle.fromStorage("color_dot"))

        // Transparent bitmap returns null (UI falls back to active fontColor)
        val transparentBitmap = android.graphics.Bitmap.createBitmap(
            16,
            16,
            android.graphics.Bitmap.Config.ARGB_8888,
        )
        assertEquals(null, extractPrimaryIconColor(transparentBitmap))
        assertEquals(0, extractPrimaryIconColorArgb(transparentBitmap))

        // White squircle wrapper + vivid green brand accent extracts green instead of washing out to white
        val greenBrandBitmap = android.graphics.Bitmap.createBitmap(
            24,
            24,
            android.graphics.Bitmap.Config.ARGB_8888,
        ).apply {
            val canvas = android.graphics.Canvas(this)
            canvas.drawColor(android.graphics.Color.WHITE)
            val paint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(34, 197, 94) }
            canvas.drawRect(6f, 6f, 18f, 18f, paint)
        }
        val extracted = extractPrimaryIconColor(greenBrandBitmap)
        assertNotNull(extracted)
        assertTrue(
            "Expected green channel to dominate extracted primary icon color, got $extracted",
            extracted!!.green > 0.65f && extracted.green > extracted.red + 0.35f,
        )
    }

    @Test
    fun `long press home app opens icon style picker and switches all 10 styles across home and popup`() {
        val camera = InstalledApp("Камера", "com.android.camera", "Main")
        val ozon = InstalledApp("Ozon", "ru.ozon.app.android", "Main")
        val opera = InstalledApp("Opera", "com.opera.browser", "Main")
        val unpinnedOther = InstalledApp("Заметки", "com.example.notes", "Main")
        val systemBitmap = android.graphics.Bitmap.createBitmap(
            16,
            16,
            android.graphics.Bitmap.Config.ARGB_8888,
        ).apply {
            android.graphics.Canvas(this).drawColor(android.graphics.Color.WHITE)
        }.asImageBitmap()
        val fakeRepo = FakeAppsRepository(
            apps = listOf(camera, ozon, opera, unpinnedOther),
            initialHomeKeys = listOf(camera.componentKey, ozon.componentKey),
            cachedIcons = mapOf(
                camera.componentKey to systemBitmap,
                ozon.componentKey to systemBitmap,
                opera.componentKey to systemBitmap,
            ),
            cachedColors = mapOf(
                camera.componentKey to androidx.compose.ui.graphics.Color(0xFF4ADE80),
            ),
        )
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    getCachedAppIcon = viewModel::getCachedAppIcon,
                    getCachedAppColor = viewModel::getCachedAppColor,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectHomeIconStyle = viewModel::setHomeIconStyle,
                )
            }
        }
        composeRule.waitForIdle()

        // Default is SYSTEM and both home icons render cleanly
        assertEquals(HomeIconStyle.SYSTEM, viewModel.uiState.value.homeIconStyle)
        composeRule.onNodeWithTag("home_icon_${camera.packageName}", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_icon_${ozon.packageName}", useUnmergedTree = true).assertIsDisplayed()

        // Search item (unpinned) menu must NOT show Icon Style option
        composeRule.onNodeWithTag("search_field").performTextInput("Зам")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_item_${unpinnedOther.packageName}").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_icon_style").assertDoesNotExist()
        composeRule.onNodeWithTag("sheet_open_app").assertIsDisplayed()
        viewModel.selectAppForMenu(null)
        viewModel.clearSearch()
        composeRule.waitForIdle()

        fun openStyleDialogAndSelect(style: HomeIconStyle) {
            composeRule.onNodeWithTag("home_item_${ozon.packageName}").performTouchInput { longClick() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("sheet_icon_style").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("icon_style_dialog").assertIsDisplayed()
            composeRule.onNodeWithTag("icon_style_option_${style.storageValue}")
                .performScrollTo()
                .assertIsDisplayed()
                .performHoldClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("icon_style_dialog").assertDoesNotExist()
            assertEquals(style, viewModel.uiState.value.homeIconStyle)
        }

        // Open dialog once and verify all 10 styles exist in order
        composeRule.onNodeWithTag("home_item_${ozon.packageName}").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_icon_style").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("icon_style_dialog").assertIsDisplayed()
        for (style in HomeIconStyle.entries) {
            composeRule.onNodeWithTag("icon_style_option_${style.storageValue}").performScrollTo().assertExists()
        }
        composeRule.onNodeWithTag("icon_style_dialog_close").performClick()
        composeRule.waitForIdle()

        // MONOGRAM: Ozon renders 'O', Камера keeps linear icon
        openStyleDialogAndSelect(HomeIconStyle.MONOGRAM)
        composeRule.onAllNodesWithTag("home_monogram_char", useUnmergedTree = true).let { nodes ->
            assertEquals("Only Ozon (without linear icon) should render a monogram", 1, nodes.fetchSemanticsNodes().size)
        }

        // CIRCLE_IN_CIRCLE
        openStyleDialogAndSelect(HomeIconStyle.CIRCLE_IN_CIRCLE)
        assertEquals(0, composeRule.onAllNodesWithTag("home_monogram_char", useUnmergedTree = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("home_icon_${ozon.packageName}", useUnmergedTree = true).assertIsDisplayed()

        // DASH
        openStyleDialogAndSelect(HomeIconStyle.DASH)
        composeRule.onNodeWithTag("home_icon_${camera.packageName}", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("—", useUnmergedTree = true).fetchSemanticsNodes().size >= 2)

        // DOT
        openStyleDialogAndSelect(HomeIconStyle.DOT)
        assertTrue(composeRule.onAllNodesWithText("•", useUnmergedTree = true).fetchSemanticsNodes().size >= 2)

        // BRACKETS
        openStyleDialogAndSelect(HomeIconStyle.BRACKETS)
        assertEquals(0, composeRule.onAllNodesWithTag("home_icon_${ozon.packageName}", useUnmergedTree = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithText("[ Камера ]").assertIsDisplayed()
        composeRule.onNodeWithText("[ Ozon ]").assertIsDisplayed()

        // NUMBER: home shows 01..02 and alphabet popup bucket 'O' also starts at 01..02
        openStyleDialogAndSelect(HomeIconStyle.NUMBER)
        composeRule.onAllNodesWithText("01", useUnmergedTree = true).let { nodes ->
            assertTrue(nodes.fetchSemanticsNodes().isNotEmpty())
        }
        composeRule.onAllNodesWithText("02", useUnmergedTree = true).let { nodes ->
            assertTrue(nodes.fetchSemanticsNodes().isNotEmpty())
        }
        val camNumIcon = composeRule.onNodeWithTag("home_icon_${camera.packageName}", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val camNumLabel = composeRule.onNodeWithTag("home_label_${camera.packageName}", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val ozonNumLabel = composeRule.onNodeWithTag("home_label_${ozon.packageName}", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("Label must sit right of number marker", camNumLabel.left > camNumIcon.right)
        assertEquals("Home labels stay aligned in a vertical column", camNumLabel.left, ozonNumLabel.left, 1f)

        // Open alphabet popup for 'O' (last rail symbol: Opera & Ozon) and verify NUMBER style also applies inside popup
        assertEquals('O', viewModel.uiState.value.indexData.railSymbols.lastOrNull())
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(centerX, bottom - 4f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("popup_icon_${opera.packageName}", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("popup_icon_${ozon.packageName}", useUnmergedTree = true).assertIsDisplayed()
        val operaPopupLabel = composeRule.onNodeWithTag("popup_label_${opera.packageName}", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val ozonPopupLabel = composeRule.onNodeWithTag("popup_label_${ozon.packageName}", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals("Popup labels stay aligned in a vertical column", operaPopupLabel.left, ozonPopupLabel.left, 1f)
        composeRule.onNodeWithTag("popup_dismiss_scrim").performClick()
        composeRule.waitForIdle()

        // COLOR_DOT
        openStyleDialogAndSelect(HomeIconStyle.COLOR_DOT)
        composeRule.onNodeWithTag("home_icon_${camera.packageName}", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_icon_${ozon.packageName}", useUnmergedTree = true).assertIsDisplayed()

        // ACCENT_LINE
        openStyleDialogAndSelect(HomeIconStyle.ACCENT_LINE)
        assertTrue(composeRule.onAllNodesWithText("|", useUnmergedTree = true).fetchSemanticsNodes().size >= 2)

        // TEXT_ONLY: no leading icon/marker
        openStyleDialogAndSelect(HomeIconStyle.TEXT_ONLY)
        assertEquals(0, composeRule.onAllNodesWithTag("home_icon_${camera.packageName}", useUnmergedTree = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Камера").assertIsDisplayed()
        composeRule.onNodeWithText("Ozon").assertIsDisplayed()

        // Back to SYSTEM
        openStyleDialogAndSelect(HomeIconStyle.SYSTEM)
        composeRule.onNodeWithTag("home_icon_${camera.packageName}", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_icon_${ozon.packageName}", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `AndroidAppsRepository persists HomeIconStyle across instances and migrates legacy geometry`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = AndroidAppsRepository(context)
        repo1.setHomeIconStyle(HomeIconStyle.NUMBER)
        assertEquals(HomeIconStyle.NUMBER, repo1.homeIconStyle.first())

        val repo2 = AndroidAppsRepository(context)
        assertEquals(HomeIconStyle.NUMBER, repo2.homeIconStyle.first())

        repo2.setHomeIconStyle(HomeIconStyle.BRACKETS)
        val repo3 = AndroidAppsRepository(context)
        assertEquals(HomeIconStyle.BRACKETS, repo3.homeIconStyle.first())

        assertEquals(HomeIconStyle.SYSTEM, HomeIconStyle.fromStorage("geometry"))
    }

    @Test
    fun `wallpaper ColorMatrix and sample size calculations handle identity, grayscale, contrast, brightness, and downscaling`() {
        val identity = buildWallpaperColorMatrix(brightness = 1f, saturation = 1f, contrast = 1f).values
        assertEquals(1f, identity[0], 0.001f)
        assertEquals(0f, identity[1], 0.001f)
        assertEquals(1f, identity[6], 0.001f)
        assertEquals(1f, identity[12], 0.001f)
        assertEquals(0f, identity[4], 0.001f)

        // Saturation = 0 makes all RGB rows share identical luma weights
        val gray = buildWallpaperColorMatrix(brightness = 1f, saturation = 0f, contrast = 1f).values
        assertEquals(gray[0], gray[5], 0.001f)
        assertEquals(gray[1], gray[6], 0.001f)
        assertEquals(gray[2], gray[7], 0.001f)
        assertEquals(1f, gray[0] + gray[1] + gray[2], 0.002f)

        // Brightness = 0.5 scales matrix diagonal by 0.5
        val dimmed = buildWallpaperColorMatrix(brightness = 0.5f, saturation = 1f, contrast = 1f).values
        assertEquals(0.5f, dimmed[0], 0.001f)
        assertEquals(0.5f, dimmed[6], 0.001f)
        assertEquals(0.5f, dimmed[12], 0.001f)

        assertEquals(2, calculateInSampleSize(rawWidth = 1600, rawHeight = 2800, reqWidth = 720, reqHeight = 1280))
        assertEquals(4, calculateInSampleSize(rawWidth = 3200, rawHeight = 5600, reqWidth = 720, reqHeight = 1280))
    }

    @Test
    fun `DefaultWallpaperRepository copies and downscales image, persists adjustments, and removes wallpaper`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceFile = java.io.File(context.cacheDir, "test_large_wallpaper.png")
        val bigBitmap = android.graphics.Bitmap.createBitmap(1440, 2560, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bigBitmap).drawColor(android.graphics.Color.BLUE)
        java.io.FileOutputStream(sourceFile).use { out ->
            bigBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
        }
        bigBitmap.recycle()

        val repo1 = DefaultWallpaperRepository(context)
        assertEquals(false, repo1.settings.first().hasWallpaper)
        assertEquals(null, repo1.wallpaperBitmap.value)

        val result = repo1.setWallpaperFromUri(android.net.Uri.fromFile(sourceFile))
        assertEquals(com.example.data.WallpaperLoadResult.Success, result)
        val savedSettings = repo1.settings.first()
        assertTrue(savedSettings.hasWallpaper)
        val savedBitmap = repo1.wallpaperBitmap.value
        assertNotNull(savedBitmap)
        assertTrue("Width must be downscaled to <= 720, was ${savedBitmap!!.width}", savedBitmap.width <= 720)
        assertTrue("Height must be downscaled to <= 1280, was ${savedBitmap.height}", savedBitmap.height <= 1280)
        assertTrue("Saved JPEG must exist in filesDir", java.io.File(context.filesDir, "launcher_wallpaper.jpg").exists())

        // Missing file produces FileNotFoundException diagnostic detail
        val missingResult = repo1.setWallpaperFromUri(
            android.net.Uri.fromFile(java.io.File(context.cacheDir, "does_not_exist.jpg")),
        )
        assertTrue(missingResult is com.example.data.WallpaperLoadResult.Failure)
        val missingDetail = (missingResult as com.example.data.WallpaperLoadResult.Failure).errorDetail
        assertTrue("Expected FileNotFoundException in $missingDetail", missingDetail.startsWith("FileNotFoundException:"))

        // Diagnostic helper formats Throwable subclasses including OutOfMemoryError and SecurityException
        assertEquals(
            "OutOfMemoryError: bitmap size exceeds VM budget",
            com.example.data.formatThrowableDiagnostic(OutOfMemoryError("bitmap size exceeds VM budget")),
        )
        assertEquals(
            "SecurityException: Permission Denial",
            com.example.data.formatThrowableDiagnostic(SecurityException("Permission Denial")),
        )

        repo1.saveAdjustments(brightness = 0.4f, saturation = 0.25f, contrast = 1.3f)

        // New instance restores both persisted adjustments and wallpaper bitmap from app storage
        val repo2 = DefaultWallpaperRepository(context)
        val restored = repo2.settings.first()
        assertTrue(restored.hasWallpaper)
        assertEquals(0.4f, restored.brightness, 0.001f)
        assertEquals(0.25f, restored.saturation, 0.001f)
        assertEquals(1.3f, restored.contrast, 0.001f)

        repo2.resetAdjustments()
        val afterReset = repo2.settings.first()
        assertEquals(WallpaperSettings.DEFAULT_BRIGHTNESS, afterReset.brightness, 0.001f)
        assertEquals(WallpaperSettings.DEFAULT_SATURATION, afterReset.saturation, 0.001f)
        assertEquals(WallpaperSettings.DEFAULT_CONTRAST, afterReset.contrast, 0.001f)

        repo2.removeWallpaper()
        assertEquals(false, repo2.settings.first().hasWallpaper)
        assertEquals(null, repo2.wallpaperBitmap.value)
        sourceFile.delete()
        Unit
    }

    @Test
    fun `long press empty space opens wallpaper dialog while app and weather long presses keep original behavior`() {
        val camera = InstalledApp("Камера", "com.android.camera", "Main")
        val fakeRepo = FakeAppsRepository(
            apps = listOf(camera),
            initialHomeKeys = listOf(camera.componentKey),
        )
        val fakeWallpaperRepo = FakeWallpaperRepository()
        val viewModel = LauncherViewModel(
            repository = fakeRepo,
            weatherRepository = FakeWeatherRepository(),
            wallpaperRepository = fakeWallpaperRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onOpenCityPicker = viewModel::openCityPicker,
                    onCloseCityPicker = viewModel::closeCityPicker,
                    onPickWallpaperUri = viewModel::onWallpaperSelected,
                    onRemoveWallpaper = viewModel::onRemoveWallpaper,
                    onWallpaperAdjustmentsChange = viewModel::onWallpaperAdjustmentsChanged,
                    onResetWallpaperAdjustments = viewModel::onResetWallpaperAdjustments,
                    onWallpaperPickFailed = viewModel::onWallpaperPickFailed,
                    onClearWallpaperError = viewModel::clearWallpaperError,
                )
            }
        }
        composeRule.waitForIdle()

        // Default: no wallpaper background image
        composeRule.onNodeWithTag("launcher_wallpaper_image").assertDoesNotExist()

        // Long press on home app opens app menu, NOT wallpaper dialog
        composeRule.onNodeWithTag("home_item_${camera.packageName}").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_open_app").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_dialog").assertDoesNotExist()
        viewModel.selectAppForMenu(null)
        composeRule.waitForIdle()

        // Long press on weather block opens city picker, NOT wallpaper dialog
        composeRule.onNodeWithTag("weather_block").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("city_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_dialog").assertDoesNotExist()
        viewModel.closeCityPicker()
        composeRule.waitForIdle()

        // Long press on empty area (top-left of middle zone) opens "Обои" dialog
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            longClick(Offset(20f, 20f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_pick_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("wallpaper_remove_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("wallpaper_reset_button").assertIsNotEnabled()

        // Set a fake wallpaper image: background image renders, remove button becomes enabled
        val bmp = android.graphics.Bitmap.createBitmap(32, 32, android.graphics.Bitmap.Config.ARGB_8888).apply {
            android.graphics.Canvas(this).drawColor(android.graphics.Color.DKGRAY)
        }.asImageBitmap()
        fakeWallpaperRepo.setTestWallpaper(bmp)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("launcher_wallpaper_image").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_preview_image").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_remove_button").assertIsEnabled()

        // Adjust sliders live and verify Reset restores defaults
        composeRule.onNodeWithTag("wallpaper_brightness_slider").performSemanticsAction(SemanticsActions.SetProgress) {
            it(0.30f)
        }
        composeRule.onNodeWithTag("wallpaper_saturation_slider").performSemanticsAction(SemanticsActions.SetProgress) {
            it(0.20f)
        }
        composeRule.onNodeWithTag("wallpaper_contrast_slider").performSemanticsAction(SemanticsActions.SetProgress) {
            it(1.40f)
        }
        composeRule.waitForIdle()

        assertEquals(0.30f, viewModel.uiState.value.wallpaperSettings.brightness, 0.02f)
        assertEquals(0.20f, viewModel.uiState.value.wallpaperSettings.saturation, 0.02f)
        assertEquals(1.40f, viewModel.uiState.value.wallpaperSettings.contrast, 0.02f)
        composeRule.onNodeWithTag("wallpaper_reset_button")
            .performScrollTo()
            .assertIsEnabled()
            .performHoldClick()
        composeRule.waitForIdle()

        assertEquals(WallpaperSettings.DEFAULT_BRIGHTNESS, viewModel.uiState.value.wallpaperSettings.brightness, 0.001f)
        assertEquals(WallpaperSettings.DEFAULT_SATURATION, viewModel.uiState.value.wallpaperSettings.saturation, 0.001f)
        assertEquals(WallpaperSettings.DEFAULT_CONTRAST, viewModel.uiState.value.wallpaperSettings.contrast, 0.001f)

        // Remove wallpaper returns black background
        composeRule.onNodeWithTag("wallpaper_remove_button").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("launcher_wallpaper_image").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_preview_image").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_remove_button").assertIsNotEnabled()
    }

    @Test
    fun `wallpaper picker intent extraction handles data, clipData, EXTRA_STREAM, non-standard resultCode, cancellation, and failures`() {
        val uriSingle = android.net.Uri.parse("content://media/picker/0/media/101")
        val uriClipFirst = android.net.Uri.parse("content://media/picker/0/media/202")
        val uriClipSecond = android.net.Uri.parse("content://media/picker/0/media/203")
        val uriExtra = android.net.Uri.parse("content://media/external/images/media/303")

        // 1. Standard tap: RESULT_OK with data.data
        val standardIntent = Intent().apply { data = uriSingle }
        assertEquals(uriSingle, com.example.ui.extractPickedImageUri(standardIntent))
        assertEquals(
            com.example.ui.PickedPhotoOutcome.Success(uriSingle),
            com.example.ui.resolvePickedPhotoOutcome(android.app.Activity.RESULT_OK, standardIntent),
        )

        // 2. Long-press preview -> Add button: data.data is null, URI arrives in clipData
        val clip = android.content.ClipData.newRawUri("photo", uriClipFirst).apply {
            addItem(android.content.ClipData.Item(uriClipSecond))
        }
        val clipIntent = Intent().apply { clipData = clip }
        assertEquals(uriClipFirst, com.example.ui.extractPickedImageUri(clipIntent))
        assertEquals(
            com.example.ui.PickedPhotoOutcome.Success(uriClipFirst),
            com.example.ui.resolvePickedPhotoOutcome(android.app.Activity.RESULT_OK, clipIntent),
        )

        // 3. Picker returning non-standard resultCode alongside a valid clipData URI still succeeds
        assertEquals(
            com.example.ui.PickedPhotoOutcome.Success(uriClipFirst),
            com.example.ui.resolvePickedPhotoOutcome(android.app.Activity.RESULT_FIRST_USER, clipIntent),
        )

        // 4. Picker returning URI via EXTRA_STREAM
        val extraIntent = Intent().apply { putExtra(Intent.EXTRA_STREAM, uriExtra) }
        assertEquals(
            com.example.ui.PickedPhotoOutcome.Success(uriExtra),
            com.example.ui.resolvePickedPhotoOutcome(android.app.Activity.RESULT_OK, extraIntent),
        )

        // 5. User cancelled without choosing anything -> Cancelled (no error)
        assertEquals(
            com.example.ui.PickedPhotoOutcome.Cancelled,
            com.example.ui.resolvePickedPhotoOutcome(android.app.Activity.RESULT_CANCELED, null),
        )
        assertEquals(
            com.example.ui.PickedPhotoOutcome.Cancelled,
            com.example.ui.resolvePickedPhotoOutcome(android.app.Activity.RESULT_CANCELED, Intent()),
        )

        // 6. Failed/empty non-cancelled result -> Failed with diagnostic message
        val emptyOk = com.example.ui.resolvePickedPhotoOutcome(android.app.Activity.RESULT_OK, null)
        assertTrue(emptyOk is com.example.ui.PickedPhotoOutcome.Failed)
        val emptyIntentOk = com.example.ui.resolvePickedPhotoOutcome(android.app.Activity.RESULT_OK, Intent())
        assertTrue(emptyIntentOk is com.example.ui.PickedPhotoOutcome.Failed)
    }

    @Test
    fun `wallpaper dialog places full-width pick button above remove button without clipping at large font scale and shows errors`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeWallpaperRepo = FakeWallpaperRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = FakeWeatherRepository(),
            wallpaperRepository = fakeWallpaperRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val baseDensity = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                        density = baseDensity.density,
                        fontScale = 1.6f,
                    ),
                ) {
                    val state by viewModel.uiState.collectAsState()
                    com.example.ui.WallpaperSettingsDialog(
                        bitmap = state.wallpaperBitmap,
                        settings = state.wallpaperSettings,
                        errorMessage = state.wallpaperErrorMessage,
                        onPickImageUri = viewModel::onWallpaperSelected,
                        onPickFailed = viewModel::onWallpaperPickFailed,
                        onClearError = viewModel::clearWallpaperError,
                        onRemoveWallpaper = viewModel::onRemoveWallpaper,
                        onAdjustmentsChange = viewModel::onWallpaperAdjustmentsChanged,
                        onResetAdjustments = viewModel::onResetWallpaperAdjustments,
                        onDismiss = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val dialogBounds = composeRule.onNodeWithTag("wallpaper_dialog").fetchSemanticsNode().boundsInRoot
        val pickBounds = composeRule.onNodeWithTag("wallpaper_pick_button").fetchSemanticsNode().boundsInRoot
        val removeBounds = composeRule.onNodeWithTag("wallpaper_remove_button").fetchSemanticsNode().boundsInRoot

        // "Выбрать фото" is full-width and stacked strictly above "Убрать обои"
        assertTrue(
            "Expected pick button (${pickBounds.width}) to span at least 80% of dialog width (${dialogBounds.width})",
            pickBounds.width >= dialogBounds.width * 0.8f,
        )
        assertTrue(
            "Expected remove button (top=${removeBounds.top}) below pick button (bottom=${pickBounds.bottom})",
            removeBounds.top >= pickBounds.bottom - 1f,
        )
        composeRule.onNodeWithText("Выбрать фото").assertIsDisplayed()
        composeRule.onNodeWithText("Убрать обои").assertIsDisplayed()

        // Picker failure shows diagnostic error message
        viewModel.onWallpaperPickFailed("SecurityException: Permission Denial")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_error_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("SecurityException: Permission Denial").assertIsDisplayed()

        // Repository Throwable (including OutOfMemoryError) shows exception type and message
        fakeWallpaperRepo.nextThrowable = OutOfMemoryError("Failed to allocate 64MB")
        viewModel.onWallpaperSelected(android.net.Uri.parse("content://media/picker/0/media/999"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("OutOfMemoryError: Failed to allocate 64MB").assertIsDisplayed()

        // Clear error removes message
        viewModel.clearWallpaperError()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_error_text").assertDoesNotExist()
    }

    @Test
    fun `wallpaper picker resolves lightweight ACTION_GET_CONTENT without chooser and shows opening and loading indicators`() {
        fun makeResolveInfo(pkg: String, cls: String): android.content.pm.ResolveInfo =
            android.content.pm.ResolveInfo().apply {
                activityInfo = android.content.pm.ActivityInfo().apply {
                    packageName = pkg
                    name = cls
                    exported = true
                }
            }

        // 1. Multiple candidates with ResolverActivity -> prefers local gallery, then documentsui, then Photos
        val photosInfo = makeResolveInfo("com.google.android.apps.photos", "com.google.android.apps.photos.Picker")
        val docsInfo = makeResolveInfo("com.android.documentsui", "com.android.documentsui.picker.PickActivity")
        val samsungGalleryInfo = makeResolveInfo("com.sec.android.gallery3d", "com.samsung.android.gallery.Main")

        assertEquals(
            android.content.ComponentName("com.sec.android.gallery3d", "com.samsung.android.gallery.Main"),
            com.example.ui.preferLightweightImagePickerComponent(listOf(photosInfo, docsInfo, samsungGalleryInfo)),
        )
        assertEquals(
            android.content.ComponentName("com.android.documentsui", "com.android.documentsui.picker.PickActivity"),
            com.example.ui.preferLightweightImagePickerComponent(listOf(photosInfo, docsInfo)),
        )

        // 2. resolveLightweightGetContentIntent when PackageManager returns ResolverActivity ("android") skips chooser
        val context = ApplicationProvider.getApplicationContext<Context>()
        val getContentIntent = com.example.ui.createGetContentImageIntent()
        val shadowPm = org.robolectric.Shadows.shadowOf(context.packageManager)
        val resolverInfo = makeResolveInfo("android", "com.android.internal.app.ResolverActivity")
        shadowPm.addResolveInfoForIntent(getContentIntent, resolverInfo)
        shadowPm.addResolveInfoForIntent(getContentIntent, docsInfo)
        shadowPm.addResolveInfoForIntent(getContentIntent, samsungGalleryInfo)

        val resolvedIntent = com.example.ui.resolveLightweightGetContentIntent(context)
        assertEquals(Intent.ACTION_GET_CONTENT, resolvedIntent.action)
        assertEquals("image/*", resolvedIntent.type)
        assertEquals("com.sec.android.gallery3d", resolvedIntent.component?.packageName)

        // 3. UI flow: tapping "Выбрать фото" immediately shows "Открываю выбор фото...", disables re-tap, and launches ACTION_GET_CONTENT
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeWallpaperRepo = FakeWallpaperRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = FakeWeatherRepository(),
            wallpaperRepository = fakeWallpaperRepo,
        )

        lateinit var hostActivity: android.app.Activity
        composeRule.setContent {
            hostActivity = androidx.compose.ui.platform.LocalContext.current as android.app.Activity
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                com.example.ui.WallpaperSettingsDialog(
                    bitmap = state.wallpaperBitmap,
                    settings = state.wallpaperSettings,
                    errorMessage = state.wallpaperErrorMessage,
                    isLoading = state.isWallpaperLoading,
                    onPickImageUri = viewModel::onWallpaperSelected,
                    onPickFailed = viewModel::onWallpaperPickFailed,
                    onClearError = viewModel::clearWallpaperError,
                    onRemoveWallpaper = viewModel::onRemoveWallpaper,
                    onAdjustmentsChange = viewModel::onWallpaperAdjustmentsChanged,
                    onResetAdjustments = viewModel::onResetWallpaperAdjustments,
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_status_indicator").assertDoesNotExist()

        composeRule.onNodeWithTag("wallpaper_pick_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_status_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("Открываю выбор фото...").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_pick_button").assertIsNotEnabled()

        val shadowActivity = org.robolectric.Shadows.shadowOf(hostActivity)
        val startedForResult = shadowActivity.nextStartedActivityForResult
        assertNotNull(startedForResult)
        assertEquals(Intent.ACTION_GET_CONTENT, startedForResult!!.intent.action)
        assertEquals("image/*", startedForResult.intent.type)

        // 4. Returning a picked photo URI clears "Открываю выбор фото...", transitions to "Загружаю обои..." while copying/downscaling, and hides on completion
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        fakeWallpaperRepo.pendingGate = gate
        val resultIntent = Intent().setData(android.net.Uri.parse("content://media/external/images/media/42"))
        shadowActivity.receiveResult(
            startedForResult.intent,
            android.app.Activity.RESULT_OK,
            resultIntent,
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_status_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("Загружаю обои...").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_pick_button").assertIsNotEnabled()

        gate.complete(Unit)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_status_indicator").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_pick_button").assertIsEnabled()
    }

    @Test
    fun `DefaultWallpaperRepository preserves 2048px EXIF-oriented source, stages pending crop, cancels cleanly, and renders all 3 crop modes`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceFile = java.io.File(context.cacheDir, "test_4k_crop_source.png")
        // 3000x2000 -> should normalize to max side 2048 (2048x1365)
        val bigBitmap = android.graphics.Bitmap.createBitmap(3000, 2000, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bigBitmap).drawColor(android.graphics.Color.RED)
        java.io.FileOutputStream(sourceFile).use { out ->
            bigBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
        }
        bigBitmap.recycle()

        val repo = DefaultWallpaperRepository(context)
        repo.removeWallpaper()

        // 1. Apply initial wallpaper (blue) so we can verify Cancel preserves it
        val initialFile = java.io.File(context.cacheDir, "test_initial_blue.png")
        val blueBitmap = android.graphics.Bitmap.createBitmap(400, 800, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(blueBitmap).drawColor(android.graphics.Color.BLUE)
        java.io.FileOutputStream(initialFile).use { out ->
            blueBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
        }
        blueBitmap.recycle()
        assertEquals(com.example.data.WallpaperLoadResult.Success, repo.setWallpaperFromUri(android.net.Uri.fromFile(initialFile)))
        val initialRev = repo.settings.first().imageRevision

        // 2. Stage new 3000x2000 image -> normalized <= 2048, original wallpaper unchanged until confirm
        val prep = repo.preparePendingSourceFromUri(android.net.Uri.fromFile(sourceFile))
        assertTrue(prep is com.example.data.WallpaperCropSourceResult.Ready)
        val ready = prep as com.example.data.WallpaperCropSourceResult.Ready
        assertTrue(ready.fromPendingSource)
        assertTrue("Max side must be <= 2048, was ${ready.width}x${ready.height}", kotlin.math.max(ready.width, ready.height) <= 2048)
        assertEquals(initialRev, repo.settings.first().imageRevision)

        // Cancel discards pending and preserves initial wallpaper
        repo.discardPendingWallpaperSource()
        org.junit.Assert.assertFalse(java.io.File(context.cacheDir, "launcher_wallpaper_source_pending.jpg").exists())
        assertEquals(initialRev, repo.settings.first().imageRevision)

        // 3. Stage again and confirm with FIT mode + custom zoom
        val prep2 = repo.preparePendingSourceFromUri(android.net.Uri.fromFile(sourceFile)) as com.example.data.WallpaperCropSourceResult.Ready
        assertTrue(prep2.fromPendingSource)
        val applied = repo.applyCroppedWallpaper(
            transform = com.example.data.WallpaperCropTransform(
                mode = com.example.data.WallpaperCropMode.FIT,
                scale = 2.0f,
                offsetNormX = 0.1f,
                offsetNormY = -0.05f,
            ),
            fromPendingSource = true,
            targetWidthPx = 540,
            targetHeightPx = 960,
        )
        assertEquals(com.example.data.WallpaperLoadResult.Success, applied)
        val updatedSettings = repo.settings.first()
        assertEquals(com.example.data.WallpaperCropMode.FIT, updatedSettings.cropTransform.mode)
        assertEquals(2.0f, updatedSettings.cropTransform.scale, 0.01f)
        assertEquals(540, repo.wallpaperBitmap.value!!.width)
        assertEquals(960, repo.wallpaperBitmap.value!!.height)
        assertTrue(java.io.File(context.filesDir, "launcher_wallpaper_source.jpg").exists())

        // 4. Re-open existing source for "Подвинуть обои"
        val existingSource = repo.loadExistingSourceForCrop()
        assertTrue(existingSource is com.example.data.WallpaperCropSourceResult.Ready)
        org.junit.Assert.assertFalse((existingSource as com.example.data.WallpaperCropSourceResult.Ready).fromPendingSource)

        // 5. Verify crop math & FIT black bars
        val (baseFillW, baseFillH) = com.example.data.computeCropBaseSize(
            mode = com.example.data.WallpaperCropMode.FILL,
            frameWidth = 500f,
            frameHeight = 1000f,
            sourceWidth = 1000f,
            sourceHeight = 1000f,
        )
        assertEquals(1000f, baseFillW, 0.01f)
        assertEquals(1000f, baseFillH, 0.01f)

        val (baseFitW, baseFitH) = com.example.data.computeCropBaseSize(
            mode = com.example.data.WallpaperCropMode.FIT,
            frameWidth = 500f,
            frameHeight = 1000f,
            sourceWidth = 1000f,
            sourceHeight = 500f,
        )
        assertEquals(500f, baseFitW, 0.01f)
        assertEquals(250f, baseFitH, 0.01f)

        // Free pan preserves arbitrary offsets within [-4, 4] without clamping to image edges, and computes FIT-relative fill scale
        val fillScaleRatio = com.example.data.computeFillScaleRelativeToFit(
            frameWidth = 500f,
            frameHeight = 1000f,
            sourceWidth = 1000f,
            sourceHeight = 1000f,
        )
        assertEquals(2.0f, fillScaleRatio, 0.01f)

        val normalizedFromFill = com.example.data.normalizeCropTransformForEditor(
            saved = com.example.data.WallpaperCropTransform(
                mode = com.example.data.WallpaperCropMode.FILL,
                scale = 1.0f,
                offsetNormX = 0.8f,
                offsetNormY = -0.6f,
            ),
            frameWidth = 500f,
            frameHeight = 1000f,
            sourceWidth = 1000f,
            sourceHeight = 1000f,
        )
        assertEquals(com.example.data.WallpaperCropMode.FIT, normalizedFromFill.mode)
        assertEquals(2.0f, normalizedFromFill.scale, 0.01f)
        assertEquals(0.8f, normalizedFromFill.offsetNormX, 0.01f)
        assertEquals(-0.6f, normalizedFromFill.offsetNormY, 0.01f)

        val freePanRect = com.example.data.computeCropDestRect(
            outputWidth = 500,
            outputHeight = 1000,
            sourceWidth = 1000,
            sourceHeight = 1000,
            transform = normalizedFromFill,
        )
        assertEquals(-250f + 400f, freePanRect.left, 0.5f)
        assertEquals(-600f, freePanRect.top, 0.5f)

        val fitRect = com.example.data.computeCropDestRect(
            outputWidth = 100,
            outputHeight = 200,
            sourceWidth = 100,
            sourceHeight = 50,
            transform = com.example.data.WallpaperCropTransform(mode = com.example.data.WallpaperCropMode.FIT),
        )
        assertEquals(0f, fitRect.left, 0.01f)
        assertEquals(75f, fitRect.top, 0.01f)
        assertEquals(100f, fitRect.right, 0.01f)
        assertEquals(125f, fitRect.bottom, 0.01f)

        val stretchRect = com.example.data.computeCropDestRect(
            outputWidth = 100,
            outputHeight = 200,
            sourceWidth = 100,
            sourceHeight = 50,
            transform = com.example.data.WallpaperCropTransform(mode = com.example.data.WallpaperCropMode.STRETCH),
        )
        assertEquals(0f, stretchRect.left, 0.01f)
        assertEquals(0f, stretchRect.top, 0.01f)
        assertEquals(100f, stretchRect.right, 0.01f)
        assertEquals(200f, stretchRect.bottom, 0.01f)

        val whiteSrc = android.graphics.Bitmap.createBitmap(100, 50, android.graphics.Bitmap.Config.RGB_565)
        val fitBaked = com.example.data.renderCroppedWallpaperBitmap(
            source = whiteSrc,
            outputWidth = 100,
            outputHeight = 200,
            transform = com.example.data.WallpaperCropTransform(mode = com.example.data.WallpaperCropMode.FIT),
        )
        assertEquals(100, fitBaked.width)
        assertEquals(200, fitBaked.height)
        assertEquals(android.graphics.Color.BLACK, fitBaked.getPixel(50, 5))
        whiteSrc.recycle()
        fitBaked.recycle()
    }

    @Test
    fun `wallpaper crop dialog opens after picking or Подвинуть обои, switches modes, resets, cancels, and applies transform`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeWallpaperRepo = FakeWallpaperRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = FakeWeatherRepository(),
            wallpaperRepository = fakeWallpaperRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onOpenCityPicker = viewModel::openCityPicker,
                    onCloseCityPicker = viewModel::closeCityPicker,
                    onPickWallpaperUri = viewModel::onWallpaperSelected,
                    onOpenWallpaperCrop = viewModel::onOpenExistingWallpaperCrop,
                    onConfirmWallpaperCrop = viewModel::onConfirmWallpaperCrop,
                    onCancelWallpaperCrop = viewModel::onCancelWallpaperCrop,
                    onRemoveWallpaper = viewModel::onRemoveWallpaper,
                    onWallpaperAdjustmentsChange = viewModel::onWallpaperAdjustmentsChanged,
                    onResetWallpaperAdjustments = viewModel::onResetWallpaperAdjustments,
                    onWallpaperPickFailed = viewModel::onWallpaperPickFailed,
                    onClearWallpaperError = viewModel::clearWallpaperError,
                )
            }
        }
        composeRule.waitForIdle()

        // Open "Обои" dialog -> "Подвинуть обои" is disabled when there is no wallpaper
        composeRule.onNodeWithTag("home_empty_space").performTouchInput { longClick(Offset(20f, 20f)) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_adjust_button").assertIsDisplayed().assertIsNotEnabled()

        // Selecting a photo URI automatically opens the crop dialog with template overlay shown and tools collapsed by default
        viewModel.onWallpaperSelected(android.net.Uri.parse("content://media/external/images/media/77"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_crop_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_frame").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_template").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_cancel").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_tools").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_done").assertIsDisplayed()
        composeRule.onNodeWithTag("crop_tools_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("crop_mode_fill").assertDoesNotExist()

        // Expand "Инструменты" drawer
        composeRule.onNodeWithTag("wallpaper_crop_tools").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_tools_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("crop_mode_fill").assertIsDisplayed()
        composeRule.onNodeWithTag("crop_mode_fit").assertIsDisplayed()
        composeRule.onNodeWithTag("crop_mode_stretch").assertIsDisplayed()
        composeRule.onNodeWithTag("crop_mode_center").assertIsDisplayed()
        composeRule.onNodeWithTag("crop_toggle_template").assertIsDisplayed()
        composeRule.onNodeWithTag("crop_stretch_warning").assertDoesNotExist()

        // Toggle template off and back on
        composeRule.onNodeWithTag("crop_toggle_template").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_crop_template").assertDoesNotExist()
        composeRule.onNodeWithTag("crop_toggle_template").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_crop_template").assertIsDisplayed()

        // Switch to "Вписать", drag freely, tap "По центру" to re-center, then confirm "Готово"
        composeRule.onNodeWithTag("crop_mode_fit").performHoldClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_crop_frame").performTouchInput {
            swipe(start = center, end = Offset(center.x + 140f, center.y + 80f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_mode_center").performHoldClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_crop_done").performClick()
        composeRule.waitForIdle()

        // Crop dialog closes, returns to "Обои" with wallpaper active and "Подвинуть обои" enabled
        composeRule.onNodeWithTag("wallpaper_crop_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_adjust_button").assertIsEnabled()
        assertEquals(com.example.data.WallpaperCropMode.FIT, fakeWallpaperRepo.lastAppliedTransform?.mode)
        assertEquals(0f, fakeWallpaperRepo.lastAppliedTransform?.offsetNormX ?: -1f, 0.01f)
        assertEquals(0f, fakeWallpaperRepo.lastAppliedTransform?.offsetNormY ?: -1f, 0.01f)

        // Tap "Подвинуть обои" -> opens crop editor from existing source; expand tools, switch to STRETCH -> warning shows; Cancel preserves FIT
        composeRule.onNodeWithTag("wallpaper_adjust_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_crop_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_tools").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_mode_stretch").performHoldClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_stretch_warning").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_cancel").performClick()
        composeRule.waitForIdle()

        // Cancel preserves previous FIT wallpaper transform
        composeRule.onNodeWithTag("wallpaper_crop_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_dialog").assertIsDisplayed()
        assertEquals(com.example.data.WallpaperCropMode.FIT, viewModel.uiState.value.wallpaperSettings.cropTransform.mode)
    }

    @Test
    fun `DefaultWallpaperRepository persists vignette settings, clamps values, and resets to black OVAL defaults`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = com.example.data.DefaultWallpaperRepository(context)
        val initial = repo1.settings.first().vignette
        org.junit.Assert.assertFalse(initial.enabled)
        assertEquals(com.example.data.VignetteShape.OVAL, initial.shape)
        assertEquals(com.example.data.VignetteSettings.DEFAULT_COLOR_ARGB, initial.colorArgb)

        repo1.saveVignette(
            com.example.data.VignetteSettings(
                enabled = true,
                strength = 1.5f,
                size = 0.80f,
                softness = 0.01f,
                shape = com.example.data.VignetteShape.CIRCLE,
                centerX = -0.9f,
                centerY = 0.35f,
                colorArgb = 0xFF08142C.toInt(),
            ),
        )

        val repo2 = com.example.data.DefaultWallpaperRepository(context)
        val restored = repo2.settings.first().vignette
        assertTrue(restored.enabled)
        assertEquals(1.0f, restored.strength, 0.001f)
        assertEquals(0.80f, restored.size, 0.001f)
        assertEquals(com.example.data.VignetteSettings.MIN_SOFTNESS, restored.softness, 0.001f)
        assertEquals(com.example.data.VignetteShape.CIRCLE, restored.shape)
        assertEquals(-0.5f, restored.centerX, 0.001f)
        assertEquals(0.35f, restored.centerY, 0.001f)
        assertEquals(0xFF08142C.toInt(), restored.colorArgb)

        repo2.resetVignette()
        val afterReset = repo2.settings.first().vignette
        assertEquals(com.example.data.VignetteSettings(), afterReset)
        Unit
    }

    @Test
    fun `wallpaper vignette controls update preview live, switch shape and edge color, show in crop dialog, and reset cleanly`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeWallpaperRepo = FakeWallpaperRepository()
        val bmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.RGB_565).asImageBitmap()
        fakeWallpaperRepo.setTestWallpaper(bmp)
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = FakeWeatherRepository(),
            wallpaperRepository = fakeWallpaperRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onPickWallpaperUri = viewModel::onWallpaperSelected,
                    onOpenWallpaperCrop = viewModel::onOpenExistingWallpaperCrop,
                    onConfirmWallpaperCrop = viewModel::onConfirmWallpaperCrop,
                    onCancelWallpaperCrop = viewModel::onCancelWallpaperCrop,
                    onRemoveWallpaper = viewModel::onRemoveWallpaper,
                    onWallpaperAdjustmentsChange = viewModel::onWallpaperAdjustmentsChanged,
                    onResetWallpaperAdjustments = viewModel::onResetWallpaperAdjustments,
                    onVignetteChange = viewModel::onVignetteChanged,
                    onResetVignette = viewModel::onResetVignette,
                )
            }
        }
        composeRule.waitForIdle()

        // Default: vignette disabled -> no vignette overlay rendered
        composeRule.onNodeWithTag("launcher_wallpaper_image_vignette").assertDoesNotExist()

        // Open "Обои" dialog -> scroll to Vignette controls & enable vignette
        composeRule.onNodeWithTag("home_empty_space").performTouchInput { longClick(Offset(20f, 20f)) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vignette_enable_row").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(viewModel.uiState.value.wallpaperSettings.vignette.enabled)
        composeRule.onNodeWithTag("launcher_wallpaper_image_vignette").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_preview_image_vignette").assertDoesNotExist()

        // Adjust strength, size, softness, shape, center X/Y, and color swatch
        composeRule.onNodeWithTag("vignette_strength_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.90f) }
        composeRule.onNodeWithTag("vignette_size_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.70f) }
        composeRule.onNodeWithTag("vignette_softness_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.85f) }
        composeRule.onNodeWithTag("vignette_shape_circle").performScrollTo().performHoldClick()
        composeRule.onNodeWithTag("vignette_center_x_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.25f) }
        composeRule.onNodeWithTag("vignette_center_y_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(-0.30f) }
        composeRule.onNodeWithTag("vignette_color_swatch_1").performScrollTo().performHoldClick()
        composeRule.waitForIdle()

        val updated = viewModel.uiState.value.wallpaperSettings.vignette
        assertEquals(0.90f, updated.strength, 0.02f)
        assertEquals(0.70f, updated.size, 0.02f)
        assertEquals(0.85f, updated.softness, 0.02f)
        assertEquals(com.example.data.VignetteShape.CIRCLE, updated.shape)
        assertEquals(0.25f, updated.centerX, 0.02f)
        assertEquals(-0.30f, updated.centerY, 0.02f)
        assertEquals(0xFF08142C.toInt(), updated.colorArgb)

        // Open crop screen -> vignette preview is visible inside the crop frame too
        composeRule.onNodeWithTag("wallpaper_adjust_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_crop_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_vignette").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_cancel").performClick()
        composeRule.waitForIdle()

        // Reset vignette restores defaults
        composeRule.onNodeWithTag("vignette_reset_button").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.VignetteSettings(), viewModel.uiState.value.wallpaperSettings.vignette)
        composeRule.onNodeWithTag("launcher_wallpaper_image_vignette").assertDoesNotExist()
    }

    @Test
    fun `indicatorColorForPercent blends smoothly across all palettes including mono and shortest-hue custom`() {
        // Cool palette endpoints
        val cool = com.example.data.IndicatorPalettePreset.COOL.colors
        assertEquals(cool.high, com.example.data.indicatorColorForPercent(100, cool))
        assertEquals(cool.high, com.example.data.indicatorColorForPercent(70, cool))
        assertEquals(cool.medium, com.example.data.indicatorColorForPercent(50, cool))
        assertEquals(cool.low, com.example.data.indicatorColorForPercent(20, cool))
        assertEquals(cool.low, com.example.data.indicatorColorForPercent(0, cool))

        // Monochrome palette interpolates grayscale cleanly without phantom hue tint
        val mono = com.example.data.IndicatorPalettePreset.MONO.colors
        val monoMidHigh = com.example.data.indicatorColorForPercent(60f, mono)
        assertEquals(monoMidHigh.red, monoMidHigh.green, 0.01f)
        assertEquals(monoMidHigh.green, monoMidHigh.blue, 0.01f)
        assertTrue(monoMidHigh.red < mono.high.red && monoMidHigh.red > mono.medium.red)

        // Custom shortest-path hue wrap (e.g. Purple 280 -> Pink 330 -> Red 0)
        val custom = com.example.data.IndicatorPaletteColors(
            high = androidx.compose.ui.graphics.Color.hsv(280f, 0.9f, 0.95f),
            medium = androidx.compose.ui.graphics.Color.hsv(330f, 0.9f, 0.95f),
            low = androidx.compose.ui.graphics.Color.hsv(0f, 0.9f, 0.95f),
        )
        val midLow = com.example.data.indicatorColorForPercent(35f, custom)
        assertTrue("Expected red/magenta wrap without green detour, r=${midLow.red}, g=${midLow.green}", midLow.red > 0.8f && midLow.green < 0.25f)
    }

    @Test
    fun `DefaultIndicatorColorRepository persists selected palette, custom colors, and resets to Classic`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.launcherDataStore.edit { it.clear() }
        val repo1 = com.example.data.DefaultIndicatorColorRepository(context)
        val initial = repo1.settings.first()
        assertEquals(com.example.data.IndicatorPalettePreset.CLASSIC, initial.selectedPreset)
        assertEquals(null, initial.batteryPreviewPercent)
        assertEquals(null, initial.wifiPreviewPercent)
        assertEquals(null, initial.mobilePreviewPercent)

        repo1.selectPreset(com.example.data.IndicatorPalettePreset.NEON)
        assertEquals(com.example.data.IndicatorPalettePreset.NEON, repo1.settings.first().selectedPreset)

        val custom = com.example.data.IndicatorPaletteColors(
            high = androidx.compose.ui.graphics.Color(0xFF38BDF8),
            medium = androidx.compose.ui.graphics.Color(0xFFA855F7),
            low = androidx.compose.ui.graphics.Color(0xFFEC4899),
        )
        repo1.updateCustomColors(custom)
        repo1.updateBatteryPreviewPercent(33)
        repo1.updateWifiPreviewPercent(67)
        repo1.updateMobilePreviewPercent(84)

        // New instance restores preset, custom colors, and preview slider values
        val repo2 = com.example.data.DefaultIndicatorColorRepository(context)
        val restored = repo2.settings.first()
        assertEquals(com.example.data.IndicatorPalettePreset.CUSTOM, restored.selectedPreset)
        assertEquals(custom, restored.customColors)
        assertEquals(33, restored.batteryPreviewPercent)
        assertEquals(67, restored.wifiPreviewPercent)
        assertEquals(84, restored.mobilePreviewPercent)

        // Reset returns Classic without overwriting custom preview slider values
        repo2.resetToClassic()
        val afterReset = repo2.settings.first()
        assertEquals(com.example.data.IndicatorPalettePreset.CLASSIC, afterReset.selectedPreset)
        assertEquals(33, afterReset.batteryPreviewPercent)
        assertEquals(67, afterReset.wifiPreviewPercent)
        assertEquals(84, afterReset.mobilePreviewPercent)
        Unit
    }

    @Test
    fun `long press battery ring opens Indicator Colors dialog, switches palettes live, edits custom colors, and resets to Classic`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus().copy(isMobileDataActive = true),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onUpdateCustomIndicatorColors = viewModel::onUpdateCustomIndicatorColors,
                    onResetIndicatorColors = viewModel::onResetIndicatorColors,
                )
            }
        }
        composeRule.waitForIdle()

        // Default is Classic
        assertEquals(com.example.data.IndicatorPalettePreset.CLASSIC, viewModel.uiState.value.indicatorColorSettings.selectedPreset)

        // Open full "Индикаторы" dialog via Settings Hub without triggering demo mode
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_indicators").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("indicator_colors_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("indicator_colors_dialog_title").assertTextEquals("Индикаторы")
        composeRule.onNodeWithTag("indicator_preview_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("indicator_reset_button").performScrollTo().assertIsNotEnabled()

        // Select "Холодная" -> applies immediately
        composeRule.onNodeWithTag("indicator_palette_cool").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.IndicatorPalettePreset.COOL, viewModel.uiState.value.indicatorColorSettings.selectedPreset)
        composeRule.onNodeWithTag("indicator_reset_button").performScrollTo().assertIsEnabled()

        // Select "Свои цвета" -> custom editor opens and edits slots immediately
        composeRule.onNodeWithTag("indicator_palette_custom").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("indicator_custom_editor").performScrollTo().assertIsDisplayed()

        // Pick swatch for Полный (slot 0) and Средний (slot 1) and Низкий (slot 2)
        composeRule.onNodeWithTag("custom_swatch_0").performScrollTo().performHoldClick() // PureWhite
        composeRule.waitForIdle()
        assertEquals(
            androidx.compose.ui.graphics.Color(0xFFFFFFFF),
            viewModel.uiState.value.indicatorColorSettings.customColors.high,
        )

        composeRule.onNodeWithTag("custom_slot_medium").performScrollTo().performClick()
        composeRule.onNodeWithTag("custom_swatch_7").performScrollTo().performHoldClick() // Blue 0xFF3B82F6
        composeRule.waitForIdle()
        assertEquals(
            androidx.compose.ui.graphics.Color(0xFF3B82F6),
            viewModel.uiState.value.indicatorColorSettings.customColors.medium,
        )

        composeRule.onNodeWithTag("custom_slot_low").performScrollTo().performClick()
        composeRule.onNodeWithTag("custom_swatch_11").performScrollTo().performHoldClick() // Dark Red 0xFFB91C1C
        composeRule.waitForIdle()
        assertEquals(
            androidx.compose.ui.graphics.Color(0xFFB91C1C),
            viewModel.uiState.value.indicatorColorSettings.customColors.low,
        )

        // Hue slider updates active slot live
        composeRule.onNodeWithTag("custom_hue_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(180f) }
        composeRule.waitForIdle()
        assertTrue(viewModel.uiState.value.indicatorColorSettings.customColors.low.blue > 0.8f)

        // Reset returns to Classic
        composeRule.onNodeWithTag("indicator_reset_button").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.IndicatorPalettePreset.CLASSIC, viewModel.uiState.value.indicatorColorSettings.selectedPreset)
        composeRule.onNodeWithTag("indicator_reset_button").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `BatteryIndicatorStyle persistence, litStepCount math, and removed style fallback work correctly`(): Unit = runBlocking {
        assertEquals(
            listOf(
                com.example.data.BatteryIndicatorStyle.RING,
                com.example.data.BatteryIndicatorStyle.LIQUID_LEVEL,
                com.example.data.BatteryIndicatorStyle.HORIZONTAL_BAR,
                com.example.data.BatteryIndicatorStyle.SEGMENTS_10,
                com.example.data.BatteryIndicatorStyle.VERTICAL_BAR,
                com.example.data.BatteryIndicatorStyle.DOTS_10,
                com.example.data.BatteryIndicatorStyle.RAYS_20,
                com.example.data.BatteryIndicatorStyle.HONEYCOMB_12,
                com.example.data.BatteryIndicatorStyle.LEVEL_DIGITS,
                com.example.data.BatteryIndicatorStyle.CUBE,
                com.example.data.BatteryIndicatorStyle.MOON,
                com.example.data.BatteryIndicatorStyle.VORTEX,
            ),
            com.example.data.BatteryIndicatorStyle.entries,
        )
        assertEquals(12, com.example.data.BatteryIndicatorStyle.entries.size)
        assertEquals(com.example.data.BatteryIndicatorStyle.RING, com.example.data.BatteryIndicatorStyle.fromId(null))
        assertEquals(com.example.data.BatteryIndicatorStyle.RING, com.example.data.BatteryIndicatorStyle.fromId("unknown"))

        val removedIds = listOf("semicircle", "arc_270", "digits", "battery_icon")
        removedIds.forEach { removedId ->
            assertTrue(com.example.data.BatteryIndicatorStyle.entries.none { it.id == removedId })
            assertEquals(com.example.data.BatteryIndicatorStyle.RING, com.example.data.BatteryIndicatorStyle.fromId(removedId))
        }

        assertEquals(0, com.example.ui.litStepCount(0f, 20))
        assertEquals(14, com.example.ui.litStepCount(72f, 20))
        assertEquals(20, com.example.ui.litStepCount(100f, 20))
        assertEquals(7, com.example.ui.litStepCount(72f, 10))
        assertEquals(8, com.example.ui.litStepCount(72f, 12))
        assertEquals(12, com.example.ui.litStepCount(100f, 12))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = context.launcherDataStore
        val batteryStyleKey = androidx.datastore.preferences.core.stringPreferencesKey("battery_indicator_style")

        val repo1 = com.example.data.DefaultIndicatorColorRepository(context)
        repo1.selectPreset(com.example.data.IndicatorPalettePreset.NEON)
        repo1.selectWifiStyle(com.example.data.SignalIndicatorStyle.ARCS)
        repo1.selectMobileSignalStyle(com.example.data.SignalIndicatorStyle.CUBE)

        // Saved removed battery styles must fall back to RING without touching other settings
        removedIds.forEach { removedId ->
            dataStore.edit { prefs -> prefs[batteryStyleKey] = removedId }
            val settings = com.example.data.DefaultIndicatorColorRepository(context).settings.first()
            assertEquals(com.example.data.BatteryIndicatorStyle.RING, settings.batteryStyle)
            assertEquals(com.example.data.IndicatorPalettePreset.NEON, settings.selectedPreset)
            assertEquals(com.example.data.SignalIndicatorStyle.ARCS, settings.wifiStyle)
            assertEquals(com.example.data.SignalIndicatorStyle.CUBE, settings.mobileSignalStyle)
        }

        com.example.data.BatteryIndicatorStyle.entries.forEach { style ->
            repo1.selectBatteryStyle(style)
            val repo2 = com.example.data.DefaultIndicatorColorRepository(context)
            assertEquals(style, repo2.settings.first().batteryStyle)
        }
        dataStore.edit { it.clear() }
        Unit
    }

    @Test
    fun `Indicator Colors dialog lets user pick any of 12 battery styles including Digits, Cube, Moon and excludes removed styles`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )
        val statusFlow = MutableStateFlow(
            sampleStatus().copy(
                batteryPercent = 72,
                isBatteryCharging = true,
                isMobileDataActive = true,
            ),
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onUpdateCustomIndicatorColors = viewModel::onUpdateCustomIndicatorColors,
                    onResetIndicatorColors = viewModel::onResetIndicatorColors,
                    onSelectBatteryStyle = viewModel::onSelectBatteryStyle,
                )
            }
        }
        composeRule.waitForIdle()

        // Default style is RING and home screen shows real 72%
        assertEquals(com.example.data.BatteryIndicatorStyle.RING, viewModel.uiState.value.indicatorColorSettings.batteryStyle)
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("72%")
        composeRule.onNodeWithTag("battery_charging_bolt").assertIsDisplayed()

        // Long press battery indicator opens quick menu "Заряд"
        composeRule.onNodeWithTag("battery_ring").performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("battery_quick_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("battery_style_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("battery_preview_level_value").performScrollTo().assertTextEquals("72%")

        // Preview level slider temporarily overrides both dialog preview and live home indicator without modifying realStatus
        composeRule.onNodeWithTag("battery_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(18f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_preview_level_value").assertTextEquals("18%")
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("18%")
        assertEquals(72, statusFlow.value.batteryPercent)

        // Removed styles must not appear in grid; all 12 current styles must appear
        listOf(
            "battery_style_semicircle",
            "battery_style_arc_270",
            "battery_style_digits",
            "battery_style_battery_icon",
        ).forEach { removedTag ->
            assertEquals(0, composeRule.onAllNodesWithTag(removedTag).fetchSemanticsNodes().size)
        }
        com.example.data.BatteryIndicatorStyle.entries.forEach { style ->
            composeRule.onNodeWithTag("battery_style_${style.id}").performScrollTo().assertIsDisplayed()
        }

        // Selecting new styles Куб, Луна, Спираль, Цифры updates state
        composeRule.onNodeWithTag("battery_style_cube").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.BatteryIndicatorStyle.CUBE, viewModel.uiState.value.indicatorColorSettings.batteryStyle)

        composeRule.onNodeWithTag("battery_style_moon").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.BatteryIndicatorStyle.MOON, viewModel.uiState.value.indicatorColorSettings.batteryStyle)

        composeRule.onNodeWithTag("battery_style_vortex").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.BatteryIndicatorStyle.VORTEX, viewModel.uiState.value.indicatorColorSettings.batteryStyle)

        composeRule.onNodeWithTag("battery_style_level_digits").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.BatteryIndicatorStyle.LEVEL_DIGITS, viewModel.uiState.value.indicatorColorSettings.batteryStyle)

        // Closing dialog restores real battery percentage on home screen while keeping selected style
        composeRule.onNodeWithTag("battery_quick_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_quick_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("72%")
        assertEquals(com.example.data.BatteryIndicatorStyle.LEVEL_DIGITS, viewModel.uiState.value.indicatorColorSettings.batteryStyle)

        // LEVEL_DIGITS uses indicatorColorForPercent with current palette and reacts to level/palette changes
        val classicLayout72 = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("battery_percent_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(classicLayout72) }
        assertEquals(
            com.example.data.indicatorColorForPercent(72f, com.example.data.IndicatorPalettePreset.CLASSIC.colors),
            classicLayout72.first().layoutInput.style.color,
        )

        viewModel.onSelectIndicatorPreset(com.example.data.IndicatorPalettePreset.COOL)
        statusFlow.value = statusFlow.value.copy(batteryPercent = 15)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("15%")
        val coolLayout15 = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("battery_percent_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(coolLayout15) }
        assertEquals(
            com.example.data.indicatorColorForPercent(15f, com.example.data.IndicatorPalettePreset.COOL.colors),
            coolLayout15.first().layoutInput.style.color,
        )
    }

    @Test
    fun `all 12 battery indicator styles render within fixed slot with charging bolt and percentage`() {
        var activeStyle by mutableStateOf(com.example.data.BatteryIndicatorStyle.RING)
        composeRule.setContent {
            VoidHomeTheme {
                com.example.ui.BatteryStyledIndicator(
                    style = activeStyle,
                    percent = 72,
                    isCharging = true,
                    paletteColors = com.example.data.IndicatorPalettePreset.CLASSIC.colors,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
                    isMonospace = false,
                    fontColor = PureWhite,
                    disableAnimations = true,
                    modifier = androidx.compose.ui.Modifier.testTag("battery_ring"),
                )
            }
        }

        com.example.data.BatteryIndicatorStyle.entries.forEach { style ->
            composeRule.runOnIdle { activeStyle = style }
            composeRule.waitForIdle()
            val bounds = composeRule.onNodeWithTag("battery_ring").fetchSemanticsNode().boundsInRoot
            assertTrue("Style ${style.id} width should match 96dp slot", bounds.width > 0f && kotlin.math.abs(bounds.width - bounds.height) < 2f)
            composeRule.onNodeWithTag("battery_percent_text").assertIsDisplayed().assertTextEquals("72%")
            composeRule.onNodeWithTag("battery_charging_bolt").assertIsDisplayed()
        }
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test
    fun `moon phase path lights the right side at 25, 50, and 75 percent (waxing Northern Hemisphere)`() {
        fun renderPhaseBitmap(percent: Float): android.graphics.Bitmap {
            val step = com.example.ui.signalDiscreteStep(percent)
            val path = com.example.ui.buildSignalMoonPhasePath(
                step = step,
                cx = 100f,
                cy = 100f,
                radius = 80f,
            ) ?: error("Expected non-null moon path for $percent%")
            val bitmap = android.graphics.Bitmap.createBitmap(200, 200, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.BLACK)
            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                style = android.graphics.Paint.Style.FILL
                isAntiAlias = false
            }
            canvas.drawPath(path.asAndroidPath(), paint)
            return bitmap
        }

        // Outer-left = (38, 100), inner-left = (80, 100), center = (100, 100), inner-right = (120, 100), outer-right = (162, 100)
        // 25%: thin crescent lit on the RIGHT edge only
        val p25 = renderPhaseBitmap(25f)
        assertEquals(android.graphics.Color.BLACK, p25.getPixel(38, 100))
        assertEquals(android.graphics.Color.BLACK, p25.getPixel(80, 100))
        assertEquals(android.graphics.Color.BLACK, p25.getPixel(100, 100))
        assertEquals(android.graphics.Color.BLACK, p25.getPixel(120, 100))
        assertEquals(android.graphics.Color.WHITE, p25.getPixel(162, 100))

        // 50%: RIGHT half of the disc lit, left half dark
        val p50 = renderPhaseBitmap(50f)
        assertEquals(android.graphics.Color.BLACK, p50.getPixel(38, 100))
        assertEquals(android.graphics.Color.BLACK, p50.getPixel(80, 100))
        assertEquals(android.graphics.Color.WHITE, p50.getPixel(120, 100))
        assertEquals(android.graphics.Color.WHITE, p50.getPixel(162, 100))

        // 75%: gibbous (right half + central-left lit), dark crescent stays on the LEFT
        val p75 = renderPhaseBitmap(75f)
        assertEquals(android.graphics.Color.BLACK, p75.getPixel(38, 100))
        assertEquals(android.graphics.Color.WHITE, p75.getPixel(80, 100))
        assertEquals(android.graphics.Color.WHITE, p75.getPixel(100, 100))
        assertEquals(android.graphics.Color.WHITE, p75.getPixel(120, 100))
        assertEquals(android.graphics.Color.WHITE, p75.getPixel(162, 100))
    }

    @Test
    fun `wifi and mobile signal styles persist independently and fromId fallback works across instances`(): Unit = runBlocking {
        assertEquals(12, com.example.data.SignalIndicatorStyle.wifiStyles.size)
        assertEquals(12, com.example.data.SignalIndicatorStyle.mobileStyles.size)
        assertEquals(
            listOf(
                com.example.data.SignalIndicatorStyle.CLASSIC,
                com.example.data.SignalIndicatorStyle.SEGMENTS_4,
                com.example.data.SignalIndicatorStyle.STEPS,
                com.example.data.SignalIndicatorStyle.DOTS_5,
                com.example.data.SignalIndicatorStyle.VERTICAL_BAR,
                com.example.data.SignalIndicatorStyle.ARCS,
                com.example.data.SignalIndicatorStyle.SLASHES,
                com.example.data.SignalIndicatorStyle.DIGITS,
                com.example.data.SignalIndicatorStyle.CUBE,
                com.example.data.SignalIndicatorStyle.MOON,
                com.example.data.SignalIndicatorStyle.VORTEX,
                com.example.data.SignalIndicatorStyle.HONEYCOMB,
            ),
            com.example.data.SignalIndicatorStyle.wifiStyles,
        )
        assertEquals(
            listOf(
                com.example.data.SignalIndicatorStyle.STEPS,
                com.example.data.SignalIndicatorStyle.CLASSIC,
                com.example.data.SignalIndicatorStyle.SEGMENTS_4,
                com.example.data.SignalIndicatorStyle.DOTS_5,
                com.example.data.SignalIndicatorStyle.VERTICAL_BAR,
                com.example.data.SignalIndicatorStyle.SLASHES,
                com.example.data.SignalIndicatorStyle.ARCS,
                com.example.data.SignalIndicatorStyle.DIGITS,
                com.example.data.SignalIndicatorStyle.CUBE,
                com.example.data.SignalIndicatorStyle.MOON,
                com.example.data.SignalIndicatorStyle.VORTEX,
                com.example.data.SignalIndicatorStyle.HONEYCOMB,
            ),
            com.example.data.SignalIndicatorStyle.mobileStyles,
        )
        // Both lists contain the identical set of style IDs and omit segments_5
        assertEquals(
            com.example.data.SignalIndicatorStyle.wifiStyles.map { it.id }.toSet(),
            com.example.data.SignalIndicatorStyle.mobileStyles.map { it.id }.toSet(),
        )
        assertTrue(com.example.data.SignalIndicatorStyle.wifiStyles.none { it.id == "segments_5" })
        assertTrue(com.example.data.SignalIndicatorStyle.mobileStyles.none { it.id == "segments_5" })
        assertTrue(com.example.data.SignalIndicatorStyle.entries.none { it.id == "segments_5" })

        assertEquals(
            com.example.data.SignalIndicatorStyle.CLASSIC,
            com.example.data.SignalIndicatorStyle.wifiFromId(null),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.CLASSIC,
            com.example.data.SignalIndicatorStyle.wifiFromId("unknown"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.CLASSIC,
            com.example.data.SignalIndicatorStyle.wifiFromId("bar"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.CLASSIC,
            com.example.data.SignalIndicatorStyle.wifiFromId("segments_5"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.DIGITS,
            com.example.data.SignalIndicatorStyle.wifiFromId("digits"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.CUBE,
            com.example.data.SignalIndicatorStyle.wifiFromId("cube"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.MOON,
            com.example.data.SignalIndicatorStyle.wifiFromId("moon"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.VORTEX,
            com.example.data.SignalIndicatorStyle.wifiFromId("vortex"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.HONEYCOMB,
            com.example.data.SignalIndicatorStyle.wifiFromId("honeycomb"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.STEPS,
            com.example.data.SignalIndicatorStyle.mobileFromId(null),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.ARCS,
            com.example.data.SignalIndicatorStyle.mobileFromId("arcs"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.STEPS,
            com.example.data.SignalIndicatorStyle.mobileFromId("bar"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.STEPS,
            com.example.data.SignalIndicatorStyle.mobileFromId("segments_5"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.CLASSIC,
            com.example.data.SignalIndicatorStyle.mobileFromId("classic"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.DIGITS,
            com.example.data.SignalIndicatorStyle.mobileFromId("digits"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.CUBE,
            com.example.data.SignalIndicatorStyle.mobileFromId("cube"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.MOON,
            com.example.data.SignalIndicatorStyle.mobileFromId("moon"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.VORTEX,
            com.example.data.SignalIndicatorStyle.mobileFromId("vortex"),
        )
        assertEquals(
            com.example.data.SignalIndicatorStyle.HONEYCOMB,
            com.example.data.SignalIndicatorStyle.mobileFromId("honeycomb"),
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        context.launcherDataStore.edit { it.clear() }
        val repo1 = com.example.data.DefaultIndicatorColorRepository(context)
        val initial = repo1.settings.first()
        assertEquals(com.example.data.SignalIndicatorStyle.CLASSIC, initial.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.STEPS, initial.mobileSignalStyle)

        repo1.selectPreset(com.example.data.IndicatorPalettePreset.NEON)
        repo1.selectBatteryStyle(com.example.data.BatteryIndicatorStyle.MOON)
        repo1.selectWifiStyle(com.example.data.SignalIndicatorStyle.DIGITS)
        repo1.selectMobileSignalStyle(com.example.data.SignalIndicatorStyle.CUBE)

        val repo2 = com.example.data.DefaultIndicatorColorRepository(context)
        val updated = repo2.settings.first()
        assertEquals(com.example.data.SignalIndicatorStyle.DIGITS, updated.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.CUBE, updated.mobileSignalStyle)

        val lastWifi = com.example.data.SignalIndicatorStyle.wifiStyles.last()
        com.example.data.SignalIndicatorStyle.wifiStyles.forEach { wifiStyle ->
            repo1.selectWifiStyle(wifiStyle)
            val readBack = com.example.data.DefaultIndicatorColorRepository(context).settings.first()
            assertEquals(wifiStyle, readBack.wifiStyle)
            assertEquals(com.example.data.SignalIndicatorStyle.CUBE, readBack.mobileSignalStyle)
        }
        com.example.data.SignalIndicatorStyle.mobileStyles.forEach { mobileStyle ->
            repo1.selectMobileSignalStyle(mobileStyle)
            val readBack = com.example.data.DefaultIndicatorColorRepository(context).settings.first()
            assertEquals(lastWifi, readBack.wifiStyle)
            assertEquals(mobileStyle, readBack.mobileSignalStyle)
        }

        // Saved removed signal IDs ("segments_5", "bar") fall back to list defaults without touching other saved settings
        val wifiKey = androidx.datastore.preferences.core.stringPreferencesKey("wifi_indicator_style")
        val mobileKey = androidx.datastore.preferences.core.stringPreferencesKey("mobile_indicator_style")
        context.launcherDataStore.edit { prefs ->
            prefs[wifiKey] = "segments_5"
            prefs[mobileKey] = "segments_5"
        }
        val fallback1 = com.example.data.DefaultIndicatorColorRepository(context).settings.first()
        assertEquals(com.example.data.SignalIndicatorStyle.CLASSIC, fallback1.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.STEPS, fallback1.mobileSignalStyle)
        assertEquals(com.example.data.IndicatorPalettePreset.NEON, fallback1.selectedPreset)
        assertEquals(com.example.data.BatteryIndicatorStyle.MOON, fallback1.batteryStyle)

        context.launcherDataStore.edit { prefs ->
            prefs[wifiKey] = "bar"
            prefs[mobileKey] = "bar"
        }
        val fallback2 = com.example.data.DefaultIndicatorColorRepository(context).settings.first()
        assertEquals(com.example.data.SignalIndicatorStyle.CLASSIC, fallback2.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.STEPS, fallback2.mobileSignalStyle)
        assertEquals(com.example.data.IndicatorPalettePreset.NEON, fallback2.selectedPreset)
        assertEquals(com.example.data.BatteryIndicatorStyle.MOON, fallback2.batteryStyle)

        context.launcherDataStore.edit { it.clear() }
        Unit
    }

    @Test
    fun `legacy signal_indicator_style migrates once for default, arcs, and dots_5 then ignores old key`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val legacyKey = androidx.datastore.preferences.core.stringPreferencesKey("signal_indicator_style")
        val dataStore = context.launcherDataStore

        suspend fun seedLegacy(legacyValue: String) {
            dataStore.edit { prefs ->
                prefs.clear()
                prefs[legacyKey] = legacyValue
            }
        }

        // Case 1: "default" ("Как сейчас") -> Wi-Fi CLASSIC, Mobile STEPS
        seedLegacy("default")
        val afterDefault = com.example.data.DefaultIndicatorColorRepository(context).settings.first()
        assertEquals(com.example.data.SignalIndicatorStyle.CLASSIC, afterDefault.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.STEPS, afterDefault.mobileSignalStyle)

        // Mutating old key after migration must be ignored
        dataStore.edit { prefs ->
            prefs[legacyKey] = "slashes"
        }
        val ignoredAfterDefault = com.example.data.DefaultIndicatorColorRepository(context).settings.first()
        assertEquals(com.example.data.SignalIndicatorStyle.CLASSIC, ignoredAfterDefault.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.STEPS, ignoredAfterDefault.mobileSignalStyle)

        // Case 2: "arcs" ("Дуги") -> Wi-Fi ARCS, Mobile STEPS
        seedLegacy("arcs")
        val afterArcs = com.example.data.DefaultIndicatorColorRepository(context).settings.first()
        assertEquals(com.example.data.SignalIndicatorStyle.ARCS, afterArcs.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.STEPS, afterArcs.mobileSignalStyle)

        // Case 3: "dots_5" ("Точки") -> both Wi-Fi DOTS_5 and Mobile DOTS_5
        seedLegacy("dots_5")
        val afterDots = com.example.data.DefaultIndicatorColorRepository(context).settings.first()
        assertEquals(com.example.data.SignalIndicatorStyle.DOTS_5, afterDots.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.DOTS_5, afterDots.mobileSignalStyle)

        // Old key remains ignored even if changed again afterwards
        dataStore.edit { prefs ->
            prefs[legacyKey] = "bar"
        }
        val ignoredAfterDots = com.example.data.DefaultIndicatorColorRepository(context).settings.first()
        assertEquals(com.example.data.SignalIndicatorStyle.DOTS_5, ignoredAfterDots.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.DOTS_5, ignoredAfterDots.mobileSignalStyle)
        dataStore.edit { it.clear() }
        Unit
    }

    @Test
    fun `Indicator Colors dialog lets user pick independent Wi-Fi and mobile signal styles with separate preview sliders`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )
        val realStatus = sampleStatus().copy(
            cellularBars = 3,
            wifiPercent = 64,
            isWifiConnected = true,
            isMobileDataActive = true,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = realStatus,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onUpdateCustomIndicatorColors = viewModel::onUpdateCustomIndicatorColors,
                    onResetIndicatorColors = viewModel::onResetIndicatorColors,
                    onSelectBatteryStyle = viewModel::onSelectBatteryStyle,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(com.example.data.SignalIndicatorStyle.CLASSIC, viewModel.uiState.value.indicatorColorSettings.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.STEPS, viewModel.uiState.value.indicatorColorSettings.mobileSignalStyle)
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("64%")

        // Long press Wi-Fi row opens quick menu "Сеть и Wi-Fi" -> Wi-Fi and Мобильная сеть
        composeRule.onNodeWithTag("wifi_status_row").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signal_quick_dialog").assertIsDisplayed()

        composeRule.onNodeWithTag("signal_style_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wifi_style_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wifi_preview_level_value").performScrollTo().assertTextEquals("64%")
        composeRule.onNodeWithTag("mobile_style_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("75%")

        // Wi-Fi preview slider overrides only Wi-Fi preview and Wi-Fi percentage, leaving mobile preview untouched
        composeRule.onNodeWithTag("wifi_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(28f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_preview_level_value").assertTextEquals("28%")
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("28%")
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("75%")
        assertEquals(64, realStatus.wifiPercent)
        assertEquals(3, realStatus.cellularBars)

        // Mobile preview slider overrides only mobile preview without altering Wi-Fi preview
        composeRule.onNodeWithTag("mobile_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(40f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mobile_preview_level_value").assertTextEquals("40%")
        composeRule.onNodeWithTag("wifi_preview_level_value").performScrollTo().assertTextEquals("28%")
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("28%")

        // All 12 Wi-Fi tiles and 12 Mobile tiles exist; removed styles absent from both
        com.example.data.SignalIndicatorStyle.wifiStyles.forEach { style ->
            composeRule.onNodeWithTag("wifi_style_${style.id}").performScrollTo().assertIsDisplayed()
        }
        com.example.data.SignalIndicatorStyle.mobileStyles.forEach { style ->
            composeRule.onNodeWithTag("mobile_style_${style.id}").performScrollTo().assertIsDisplayed()
        }
        assertEquals(0, composeRule.onAllNodesWithTag("wifi_style_bar").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("wifi_style_segments_5").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("mobile_style_bar").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("mobile_style_segments_5").fetchSemanticsNodes().size)

        // Selecting a Wi-Fi style leaves Mobile style unchanged and vice versa (including Honeycomb, Arcs, and Vortex)
        composeRule.onNodeWithTag("wifi_style_honeycomb").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.SignalIndicatorStyle.HONEYCOMB, viewModel.uiState.value.indicatorColorSettings.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.STEPS, viewModel.uiState.value.indicatorColorSettings.mobileSignalStyle)

        composeRule.onNodeWithTag("wifi_style_arcs").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.SignalIndicatorStyle.ARCS, viewModel.uiState.value.indicatorColorSettings.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.STEPS, viewModel.uiState.value.indicatorColorSettings.mobileSignalStyle)

        composeRule.onNodeWithTag("mobile_style_honeycomb").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.SignalIndicatorStyle.ARCS, viewModel.uiState.value.indicatorColorSettings.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.HONEYCOMB, viewModel.uiState.value.indicatorColorSettings.mobileSignalStyle)

        composeRule.onNodeWithTag("mobile_style_arcs").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.SignalIndicatorStyle.ARCS, viewModel.uiState.value.indicatorColorSettings.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.ARCS, viewModel.uiState.value.indicatorColorSettings.mobileSignalStyle)

        composeRule.onNodeWithTag("mobile_style_slashes").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.SignalIndicatorStyle.ARCS, viewModel.uiState.value.indicatorColorSettings.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.SLASHES, viewModel.uiState.value.indicatorColorSettings.mobileSignalStyle)

        // Closing dialog restores real Wi-Fi signal while keeping both chosen styles
        composeRule.onNodeWithTag("signal_quick_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signal_quick_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("64%")
        assertEquals(com.example.data.SignalIndicatorStyle.ARCS, viewModel.uiState.value.indicatorColorSettings.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.SLASHES, viewModel.uiState.value.indicatorColorSettings.mobileSignalStyle)
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `horizontal mobile and Wi-Fi rows align exactly, compact mobile styles keep compact size, and signal loss works`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )
        val statusFlow = MutableStateFlow(sampleStatus().copy(cellularBars = 3, wifiPercent = 78, isWifiConnected = true))

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                )
            }
        }
        composeRule.waitForIdle()

        val initialClockTop = composeRule.onNodeWithTag("clock_text").fetchSemanticsNode().boundsInRoot.top
        val initialOperatorTop = composeRule.onNodeWithTag("operator_text").fetchSemanticsNode().boundsInRoot.top
        val initialRingLeft = composeRule.onNodeWithTag("battery_ring").fetchSemanticsNode().boundsInRoot.left

        // Check horizontal alignment across all horizontal Wi-Fi and mobile style pairs
        val horizontalWifiStyles = com.example.data.SignalIndicatorStyle.wifiStyles.filter { it.isHorizontal }
        val horizontalMobileStyles = com.example.data.SignalIndicatorStyle.mobileStyles.filter { it.isHorizontal }
        viewModel.onSelectWifiStyle(com.example.data.SignalIndicatorStyle.CLASSIC)
        composeRule.waitForIdle()
        val classicWifiBar = composeRule.onNodeWithTag("wifi_strength_bar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val classicWifiIcon = composeRule.onNodeWithTag("wifi_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val classicWifiPercent = composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

        val eightDpPx = with(composeRule.density) { 8.dp.toPx() }
        horizontalMobileStyles.forEach { mobileStyle ->
            viewModel.onSelectMobileSignalStyle(mobileStyle)
            viewModel.onSelectWifiStyle(mobileStyle)
            composeRule.waitForIdle()

            val wifiBarForStyle = composeRule.onNodeWithTag("wifi_strength_bar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val wifiPercentForStyle = composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val cellularIcon = composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val cellularBar = composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val cellularPercent = composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val operatorBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val networkType = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

            assertEquals("Cellular icon left must match Wi-Fi icon left for ${mobileStyle.id}", classicWifiIcon.left, cellularIcon.left, 1.5f)
            assertEquals("Cellular bar left must match Wi-Fi bar left for ${mobileStyle.id}", classicWifiBar.left, cellularBar.left, 1.5f)
            assertEquals("Cellular bar right must match Wi-Fi bar right for ${mobileStyle.id}", classicWifiBar.right, cellularBar.right, 1.5f)
            assertEquals("Cellular bar width must match Wi-Fi bar width for ${mobileStyle.id}", wifiBarForStyle.width, cellularBar.width, 1.5f)
            assertEquals("Cellular bar height must match Wi-Fi bar height for ${mobileStyle.id}", wifiBarForStyle.height, cellularBar.height, 1.5f)
            assertEquals("Cellular percent left must match Wi-Fi percent left for ${mobileStyle.id}", wifiPercentForStyle.left, cellularPercent.left, 1.5f)
            assertEquals("8dp gap after horizontal indicator before cellular percent for ${mobileStyle.id}", eightDpPx, cellularPercent.left - cellularBar.right, 2.0f)
            assertEquals("Network type center Y must match operator center Y for ${mobileStyle.id}", operatorBounds.center.y, networkType.center.y, 2.0f)
            assertTrue("Network type must sit above cellular row for ${mobileStyle.id}", networkType.center.y < cellularIcon.top)
            assertEquals("Network type left must align with percentage column for ${mobileStyle.id}", cellularPercent.left, networkType.left, 1.5f)
        }
        viewModel.onSelectWifiStyle(com.example.data.SignalIndicatorStyle.CLASSIC)
        composeRule.waitForIdle()

        // Verify all horizontal Wi-Fi styles also share exact bar start, end, and width
        horizontalWifiStyles.forEach { wifiStyle ->
            viewModel.onSelectWifiStyle(wifiStyle)
            composeRule.waitForIdle()
            val wifiBar = composeRule.onNodeWithTag("wifi_strength_bar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val wifiPercent = composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertEquals("Wi-Fi bar left must align for ${wifiStyle.id}", classicWifiBar.left, wifiBar.left, 1.5f)
            assertEquals("Wi-Fi bar right must align for ${wifiStyle.id}", classicWifiBar.right, wifiBar.right, 1.5f)
            assertEquals("Wi-Fi bar width must align for ${wifiStyle.id}", classicWifiBar.width, wifiBar.width, 1.5f)
            assertEquals("Wi-Fi percent left must align for ${wifiStyle.id}", classicWifiPercent.left, wifiPercent.left, 1.5f)
        }

        // Compact mobile styles (STEPS, VERTICAL_BAR, ARCS, DIGITS, CUBE, MOON, VORTEX, HONEYCOMB) keep leading icon + 8dp gap + compact indicator, align percent column with Wi-Fi CLASSIC, and place network type in operator row at percentage column X
        listOf(
            com.example.data.SignalIndicatorStyle.STEPS,
            com.example.data.SignalIndicatorStyle.VERTICAL_BAR,
            com.example.data.SignalIndicatorStyle.ARCS,
            com.example.data.SignalIndicatorStyle.DIGITS,
            com.example.data.SignalIndicatorStyle.CUBE,
            com.example.data.SignalIndicatorStyle.MOON,
            com.example.data.SignalIndicatorStyle.VORTEX,
            com.example.data.SignalIndicatorStyle.HONEYCOMB,
        ).forEach { compactStyle ->
            viewModel.onSelectMobileSignalStyle(compactStyle)
            composeRule.waitForIdle()
            val leadingIconBounds = composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val cellularBounds = composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val operatorBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val networkBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertEquals("Leading mobile icon aligns with Wi-Fi icon left for ${compactStyle.id}", classicWifiIcon.left, leadingIconBounds.left, 1.5f)
            assertEquals("8dp gap after mobile leading icon for ${compactStyle.id}", eightDpPx, cellularBounds.left - leadingIconBounds.right, 2.0f)
            assertEquals("Compact mobile indicator starts at Wi-Fi bar left for ${compactStyle.id}", classicWifiBar.left, cellularBounds.left, 1.5f)
            assertTrue("Compact mobile indicator keeps compact width for ${compactStyle.id}", cellularBounds.width < classicWifiBar.width * 0.5f)
            assertEquals("Network type stays vertically centered with operator for ${compactStyle.id}", operatorBounds.center.y, networkBounds.center.y, 2.0f)
            assertEquals("Network type left aligns with Wi-Fi percentage column for ${compactStyle.id}", classicWifiPercent.left, networkBounds.left, 1.5f)
            if (compactStyle == com.example.data.SignalIndicatorStyle.DIGITS) {
                assertEquals(0, composeRule.onAllNodesWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNodes().size)
            } else {
                val percentBounds = composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                assertEquals("Mobile percent aligns with Wi-Fi percent column for ${compactStyle.id}", classicWifiPercent.left, percentBounds.left, 1.5f)
                assertEquals("Network type left aligns with mobile percent column for ${compactStyle.id}", percentBounds.left, networkBounds.left, 1.5f)
            }
            assertEquals(initialClockTop, composeRule.onNodeWithTag("clock_text").fetchSemanticsNode().boundsInRoot.top, 1.5f)
            assertEquals(initialOperatorTop, composeRule.onNodeWithTag("operator_text").fetchSemanticsNode().boundsInRoot.top, 1.5f)
            assertEquals(initialRingLeft, composeRule.onNodeWithTag("battery_ring").fetchSemanticsNode().boundsInRoot.left, 1.5f)
        }

        // Loss of signal updates immediately to 0% for Wi-Fi and hides mobile percentage when out of service
        statusFlow.value = sampleStatus().copy(cellularBars = 0, networkType = "", wifiPercent = 0, isWifiConnected = false)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("0%")
        assertEquals(0, composeRule.onAllNodesWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `new Wi-Fi DIGITS and mobile DIGITS, CUBE, MOON styles follow signal levels, palettes, and dialog previews`() {
        assertEquals(0, com.example.ui.signalDiscreteStep(0f))
        assertEquals(1, com.example.ui.signalDiscreteStep(25f))
        assertEquals(2, com.example.ui.signalDiscreteStep(50f))
        assertEquals(3, com.example.ui.signalDiscreteStep(75f))
        assertEquals(4, com.example.ui.signalDiscreteStep(100f))

        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )
        val statusFlow = MutableStateFlow(
            sampleStatus().copy(
                cellularBars = 3,
                networkType = "5G",
                wifiPercent = 82,
                isWifiConnected = true,
            ),
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                )
            }
        }
        composeRule.waitForIdle()

        val density = composeRule.density
        val baselineWifiBarBounds = composeRule.onNodeWithTag("wifi_strength_bar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val baselineWifiIconBounds = composeRule.onNodeWithTag("wifi_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val baselineOperatorHeight = composeRule.onNodeWithTag("operator_text").fetchSemanticsNode().boundsInRoot.height
        val baselineCellularRowBottom = composeRule.onNodeWithTag("cellular_status_row", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.bottom

        // Measure baseline labelMedium fontSize from standard Wi-Fi percent label
        val baselineResults = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(baselineResults) }
        val baselineFontSize = baselineResults.first().layoutInput.style.fontSize

        // Select Wi-Fi DIGITS and Mobile DIGITS inside "Сеть и Wi-Fi" quick dialog and verify independent sliders/previews
        composeRule.onNodeWithTag("wifi_status_row").performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wifi_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(28f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_style_digits").performScrollTo().assertTextContains("28%")
        composeRule.onNodeWithTag("wifi_style_digits").performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.SignalIndicatorStyle.DIGITS, viewModel.uiState.value.indicatorColorSettings.wifiStyle)

        composeRule.onNodeWithTag("mobile_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(45f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mobile_style_digits").performScrollTo().assertTextContains("45%")
        composeRule.onNodeWithTag("mobile_style_cube").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mobile_style_moon").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mobile_style_digits").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.SignalIndicatorStyle.DIGITS, viewModel.uiState.value.indicatorColorSettings.mobileSignalStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.DIGITS, viewModel.uiState.value.indicatorColorSettings.wifiStyle)

        // Close dialog to verify real values on home screen
        composeRule.onNodeWithTag("signal_quick_dialog_close").performClick()
        composeRule.waitForIdle()

        // Wi-Fi DIGITS: no bar, icon stays on left, number starts where bar started, compact width, same font size, level color
        assertEquals(0, composeRule.onAllNodesWithTag("wifi_strength_bar", useUnmergedTree = true).fetchSemanticsNodes().size)
        val digitsWifiIconBounds = composeRule.onNodeWithTag("wifi_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val digitsWifiTextBounds = composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(baselineWifiIconBounds.left, digitsWifiIconBounds.left, 1.5f)
        assertEquals("Wi-Fi digits must start at bar X", baselineWifiBarBounds.left, digitsWifiTextBounds.left, 1.5f)
        assertTrue("Wi-Fi digits must be compact (not stretched to barWidth)", digitsWifiTextBounds.width < baselineWifiBarBounds.width * 0.5f)
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("82%")

        val wifiDigitsLayout82 = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(wifiDigitsLayout82) }
        assertEquals(baselineFontSize, wifiDigitsLayout82.first().layoutInput.style.fontSize)
        assertEquals(
            com.example.data.indicatorColorForPercent(82f, com.example.data.IndicatorPalettePreset.CLASSIC.colors),
            wifiDigitsLayout82.first().layoutInput.style.color,
        )

        // Palette change updates Wi-Fi DIGITS color, and level drop updates value + color
        viewModel.onSelectIndicatorPreset(com.example.data.IndicatorPalettePreset.COOL)
        statusFlow.value = statusFlow.value.copy(wifiPercent = 15)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("15%")
        val wifiDigitsLayout15 = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(wifiDigitsLayout15) }
        assertEquals(
            com.example.data.indicatorColorForPercent(15f, com.example.data.IndicatorPalettePreset.COOL.colors),
            wifiDigitsLayout15.first().layoutInput.style.color,
        )

        // Mobile DIGITS: keeps leading icon at left edge, 8dp gap, DIGITS at bar X; network type sits in operator row 8dp right of plate when plate passes percentColumnStartX
        val mobileDigitsIconBounds = composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val mobileDigitsBounds = composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val operatorDigitsBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val plateDigitsBounds = composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val networkBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(baselineWifiIconBounds.left, mobileDigitsIconBounds.left, 1.5f)
        assertEquals(baselineWifiBarBounds.left, mobileDigitsBounds.left, 1.5f)
        assertEquals(with(density) { 8.dp.toPx() }, mobileDigitsBounds.left - mobileDigitsIconBounds.right, 2.0f)
        assertEquals(operatorDigitsBounds.center.y, networkBounds.center.y, 2.0f)
        assertEquals(with(density) { 8.dp.toPx() }, networkBounds.left - plateDigitsBounds.right, 2.5f)
        composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).assertTextEquals("75%")

        val mobileLayout75 = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(mobileLayout75) }
        assertEquals(baselineFontSize, mobileLayout75.first().layoutInput.style.fontSize)
        assertEquals(
            com.example.data.indicatorColorForPercent(75f, com.example.data.IndicatorPalettePreset.COOL.colors),
            mobileLayout75.first().layoutInput.style.color,
        )

        listOf(1 to "25%", 2 to "50%", 4 to "100%").forEach { (bars, expectedText) ->
            statusFlow.value = statusFlow.value.copy(cellularBars = bars)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).assertTextEquals(expectedText)
        }

        // No network -> 0% in dim inactive color, no dash in network type
        statusFlow.value = statusFlow.value.copy(cellularBars = 0, networkType = "")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).assertTextEquals("0%")
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("")
        val mobileLayout0 = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(mobileLayout0) }
        assertEquals(com.example.ui.theme.AshGray, mobileLayout0.first().layoutInput.style.color)

        // Restore active network and select Mobile CUBE and MOON via dialog, confirm leading icon + 8dp gap + compact 20dp square + 8dp gap, and preserved row heights
        statusFlow.value = statusFlow.value.copy(cellularBars = 3, networkType = "5G")
        composeRule.waitForIdle()
        listOf(
            "mobile_style_cube" to com.example.data.SignalIndicatorStyle.CUBE,
            "mobile_style_moon" to com.example.data.SignalIndicatorStyle.MOON,
        ).forEach { (tileTag, style) ->
            composeRule.onNodeWithTag("cellular_status_row").performTouchInput { longClick() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(tileTag).performScrollTo().performHoldClick()
            composeRule.waitForIdle()
            assertEquals(style, viewModel.uiState.value.indicatorColorSettings.mobileSignalStyle)
            composeRule.onNodeWithTag("signal_quick_dialog_close").performClick()
            composeRule.waitForIdle()

            val iconBounds = composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val bounds = composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val percentBounds = composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val opBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val plateBounds = composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val netBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertEquals(baselineWifiIconBounds.left, iconBounds.left, 1.5f)
            assertEquals(baselineWifiBarBounds.left, bounds.left, 1.5f)
            assertEquals(with(density) { 8.dp.toPx() }, bounds.left - iconBounds.right, 2.0f)
            assertEquals(with(density) { 20.dp.toPx() }, bounds.width, 1.5f)
            assertEquals(with(density) { 20.dp.toPx() }, bounds.height, 1.5f)
            assertEquals(with(density) { 8.dp.toPx() }, percentBounds.left - bounds.right, 2.0f)
            assertEquals(opBounds.center.y, netBounds.center.y, 2.0f)
            assertEquals(with(density) { 8.dp.toPx() }, netBounds.left - plateBounds.right, 2.5f)
            assertEquals(baselineOperatorHeight, composeRule.onNodeWithTag("operator_text").fetchSemanticsNode().boundsInRoot.height, 1.5f)
            assertEquals(baselineCellularRowBottom, composeRule.onNodeWithTag("cellular_status_row", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.bottom, 1.5f)
        }
    }

    @Test
    fun `preview sliders stay isolated from live signal updates while home indicators update live`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )
        val statusFlow = MutableStateFlow(
            sampleStatus().copy(
                batteryPercent = 72,
                cellularBars = 3,
                wifiPercent = 64,
                isWifiConnected = true,
            ),
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onSelectBatteryStyle = viewModel::onSelectBatteryStyle,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                    onUpdateBatteryPreviewPercent = viewModel::onUpdateBatteryPreviewPercent,
                    onUpdateWifiPreviewPercent = viewModel::onUpdateWifiPreviewPercent,
                    onUpdateMobilePreviewPercent = viewModel::onUpdateMobilePreviewPercent,
                )
            }
        }
        composeRule.waitForIdle()

        // Open full Indicators dialog via Settings Hub; sliders start at real values (72%, 64%, 75%)
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_indicators").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_preview_level_value").performScrollTo().assertTextEquals("72%")
        composeRule.onNodeWithTag("wifi_preview_level_value").performScrollTo().assertTextEquals("64%")
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("75%")

        // Live updates fluctuate while dialog is open -> sliders must NOT jump, home indicators stay live
        statusFlow.value = statusFlow.value.copy(
            batteryPercent = 41,
            cellularBars = 2,
            wifiPercent = 31,
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_preview_level_value").performScrollTo().assertTextEquals("72%")
        composeRule.onNodeWithTag("wifi_preview_level_value").performScrollTo().assertTextEquals("64%")
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("75%")
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("41%")
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("31%")

        statusFlow.value = statusFlow.value.copy(cellularBars = 3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("75%")

        // Dragging mobile slider sets preview override and stays locked against further live signal changes
        composeRule.onNodeWithTag("mobile_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(15f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mobile_preview_level_value").assertTextEquals("15%")

        statusFlow.value = statusFlow.value.copy(cellularBars = 4, wifiPercent = 88)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("15%")
        composeRule.onNodeWithTag("wifi_preview_level_value").performScrollTo().assertTextEquals("64%")
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("88%")

        // Closing dialog and reopening: untouched sliders initialize from live phone status (41%, 88%),
        // while moved mobile slider remembers its saved position (15%)
        composeRule.onNodeWithTag("indicator_colors_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_indicators").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_preview_level_value").performScrollTo().assertTextEquals("41%")
        composeRule.onNodeWithTag("wifi_preview_level_value").performScrollTo().assertTextEquals("88%")
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("15%")
    }

    @Test
    fun `preview sliders persist across dialog reopen and ViewModel recreation while home shows real levels on close`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            context.launcherDataStore.edit { it.clear() }
        }
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val viewModel1 = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = com.example.data.DefaultIndicatorColorRepository(context),
        )
        val statusFlow = MutableStateFlow(
            sampleStatus().copy(
                batteryPercent = 72,
                cellularBars = 3,
                cellularPercent = 78,
                wifiPercent = 64,
                isWifiConnected = true,
            ),
        )
        var activeViewModel by mutableStateOf(viewModel1)

        composeRule.setContent {
            VoidHomeTheme {
                androidx.compose.runtime.key(activeViewModel) {
                    val vm = activeViewModel
                    val state by vm.uiState.collectAsState()
                    val status by statusFlow.collectAsState()
                    LauncherScreen(
                        uiState = state,
                        deviceStatus = status,
                        onSearchQueryChange = vm::onSearchQueryChange,
                        onClearSearch = vm::clearSearch,
                        onLaunchApp = vm::launchApp,
                        onLaunchTopMatch = vm::launchTopMatch,
                        onAddToHomeScreen = vm::addToHomeScreen,
                        onRemoveFromHomeScreen = vm::removeFromHomeScreen,
                        onOpenAppInfo = vm::openAppInfo,
                        onUninstallApp = vm::uninstallApp,
                        onSelectAppForMenu = vm::selectAppForMenu,
                        onDismissError = vm::dismissError,
                        onSelectIndicatorPreset = vm::onSelectIndicatorPreset,
                        onUpdateCustomIndicatorColors = vm::onUpdateCustomIndicatorColors,
                        onResetIndicatorColors = vm::onResetIndicatorColors,
                        onSelectBatteryStyle = vm::onSelectBatteryStyle,
                        onSelectWifiStyle = vm::onSelectWifiStyle,
                        onSelectMobileSignalStyle = vm::onSelectMobileSignalStyle,
                        onUpdateBatteryPreviewPercent = vm::onUpdateBatteryPreviewPercent,
                        onUpdateWifiPreviewPercent = vm::onUpdateWifiPreviewPercent,
                        onUpdateMobilePreviewPercent = vm::onUpdateMobilePreviewPercent,
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Never moved yet -> quick dialogs start from live device status
        composeRule.onNodeWithTag("battery_ring").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_preview_level_value").performScrollTo().assertTextEquals("72%")
        composeRule.onNodeWithTag("battery_quick_dialog_close").performClick()
        composeRule.waitForIdle()

        statusFlow.value = statusFlow.value.copy(batteryPercent = 61)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_ring").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_preview_level_value").performScrollTo().assertTextEquals("61%")

        // Move battery preview slider in BatteryStyleQuickDialog -> home previews 18%, then returns to real 61% on close
        composeRule.onNodeWithTag("battery_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(18f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_preview_level_value").assertTextEquals("18%")
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("18%")
        composeRule.onNodeWithTag("battery_quick_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("61%")

        // Open SignalStyleQuickDialog -> untouched Wi-Fi & mobile sliders start at real 64% and 78%
        composeRule.onNodeWithTag("wifi_status_row").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_preview_level_value").performScrollTo().assertTextEquals("64%")
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("78%")

        composeRule.onNodeWithTag("wifi_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(27f) }
        composeRule.onNodeWithTag("mobile_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(43f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("27%")
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertTextEquals("43%")
        composeRule.onNodeWithTag("signal_quick_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("64%")
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertTextEquals("78%")

        // Full IndicatorColorsDialog remembers all 3 sliders and persists edits across close
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_indicators").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_preview_level_value").performScrollTo().assertTextEquals("18%")
        composeRule.onNodeWithTag("wifi_preview_level_value").performScrollTo().assertTextEquals("27%")
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("43%")

        composeRule.onNodeWithTag("battery_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(55f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("55%")
        composeRule.onNodeWithTag("indicator_colors_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("61%")

        // Wait for async DataStore writes to finish before recreating ViewModel
        val repoCheck = com.example.data.DefaultIndicatorColorRepository(context)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val saved = runBlocking { repoCheck.settings.first() }
            saved.batteryPreviewPercent == 55 &&
                saved.wifiPreviewPercent == 27 &&
                saved.mobilePreviewPercent == 43
        }

        // Recreate ViewModel + DefaultIndicatorColorRepository with changed real status (simulating app restart)
        statusFlow.value = statusFlow.value.copy(
            batteryPercent = 91,
            wifiPercent = 12,
            cellularBars = 4,
            cellularPercent = 95,
        )
        val viewModel2 = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = com.example.data.DefaultIndicatorColorRepository(context),
        )
        activeViewModel = viewModel2
        composeRule.waitUntil(timeoutMillis = 5_000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val s = viewModel2.uiState.value.indicatorColorSettings
            s.batteryPreviewPercent == 55 && s.wifiPreviewPercent == 27 && s.mobilePreviewPercent == 43
        }
        composeRule.waitForIdle()

        // Home screen starts with real Session-2 values, NOT saved preview values
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("91%")
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("12%")
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertTextEquals("95%")

        // Quick dialogs and full dialog restore saved 55%, 27%, 43% after restart
        composeRule.onNodeWithTag("battery_ring").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_preview_level_value").performScrollTo().assertTextEquals("55%")
        composeRule.onNodeWithTag("battery_quick_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("91%")

        composeRule.onNodeWithTag("cellular_status_row").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_preview_level_value").performScrollTo().assertTextEquals("27%")
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("43%")
        composeRule.onNodeWithTag("signal_quick_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("12%")
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertTextEquals("95%")

        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_indicators").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_preview_level_value").performScrollTo().assertTextEquals("55%")
        composeRule.onNodeWithTag("wifi_preview_level_value").performScrollTo().assertTextEquals("27%")
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("43%")
        composeRule.onNodeWithTag("indicator_colors_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_percent_text").assertTextEquals("91%")
        composeRule.onNodeWithTag("wifi_percent_text").assertTextEquals("12%")
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertTextEquals("95%")
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test
    fun `spiral vortex geometry never overlaps or self-intersects at 100 percent`() {
        assertEquals(0f, com.example.ui.signalVortexActiveTurns(0f), 0.001f)
        assertEquals(1.0f, com.example.ui.signalVortexActiveTurns(25f), 0.001f)
        assertEquals(1.7f, com.example.ui.signalVortexActiveTurns(50f), 0.001f)
        assertEquals(2.2f, com.example.ui.signalVortexActiveTurns(75f), 0.001f)
        assertEquals(2.6f, com.example.ui.signalVortexActiveTurns(100f), 0.001f)

        // Strictly monotonic turn growth
        var prevTurn = -1f
        for (p in 0..100) {
            val turn = com.example.ui.signalVortexActiveTurns(p.toFloat())
            assertTrue("Turns must increase monotonically at $p%", turn >= prevTurn)
            prevTurn = turn
        }

        val density = 3.0f
        val strokeLimitPx = 1.8f * density
        listOf(20f, 22f, 24f, 42f).forEach { slotDp ->
            val sizePx = slotDp * density
            val params = com.example.ui.computeSignalVortexStrokeParams(sizePx, strokeLimitPx)
            val clearGapPx = params.radialPitchPx - params.strokePx
            assertTrue(
                "Spiral pitch (${params.radialPitchPx}) must exceed 2x stroke (${params.strokePx}) for ${slotDp}dp",
                params.radialPitchPx > params.strokePx * 2f,
            )
            assertTrue(
                "Clear gap ($clearGapPx) between adjacent windings must exceed stroke width (${params.strokePx}) for ${slotDp}dp",
                clearGapPx > params.strokePx,
            )

            val points = com.example.ui.computeSignalVortexPoints(
                cx = sizePx * 0.5f,
                cy = sizePx * 0.5f,
                maxRadius = params.maxRadiusPx,
                startTurn = 0f,
                endTurn = com.example.ui.SIGNAL_VORTEX_MAX_TURNS,
            )
            assertTrue(points.size > 200)

            // Non-adjacent polyline segments must never intersect (segments only share vertex with immediate neighbors)
            fun segmentsIntersect(
                a: androidx.compose.ui.geometry.Offset,
                b: androidx.compose.ui.geometry.Offset,
                c: androidx.compose.ui.geometry.Offset,
                d: androidx.compose.ui.geometry.Offset,
            ): Boolean {
                fun ccw(
                    p1: androidx.compose.ui.geometry.Offset,
                    p2: androidx.compose.ui.geometry.Offset,
                    p3: androidx.compose.ui.geometry.Offset,
                ): Float = (p2.x - p1.x) * (p3.y - p1.y) - (p2.y - p1.y) * (p3.x - p1.x)
                val d1 = ccw(a, b, c)
                val d2 = ccw(a, b, d)
                val d3 = ccw(c, d, a)
                val d4 = ccw(c, d, b)
                return ((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f)) &&
                    ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f))
            }

            for (i in 0 until points.size - 1) {
                for (j in i + 2 until points.size - 1) {
                    assertTrue(
                        "Spiral segments $i and $j must not intersect at ${slotDp}dp",
                        !segmentsIntersect(points[i], points[i + 1], points[j], points[j + 1]),
                    )
                }
            }
        }

        // Rasterize the 20dp (60x60px) 100% spiral path via Android Canvas and verify dark gap pixels between windings along +X ray
        val sizePx = 60f
        val cx = 30f
        val cy = 30f
        val params = com.example.ui.computeSignalVortexStrokeParams(sizePx, strokeLimitPx)
        val fullPath = com.example.ui.buildSignalVortexPath(
            cx = cx,
            cy = cy,
            maxRadius = params.maxRadiusPx,
            startTurn = 0f,
            endTurn = com.example.ui.SIGNAL_VORTEX_MAX_TURNS,
        ) ?: error("Expected non-null 100% spiral path")

        val bitmap = android.graphics.Bitmap.createBitmap(60, 60, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.BLACK)
        val strokePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.GREEN
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = params.strokePx
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
            isAntiAlias = false
        }
        canvas.drawPath(fullPath.asAndroidPath(), strokePaint)
        val dotPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.GREEN
            style = android.graphics.Paint.Style.FILL
            isAntiAlias = false
        }
        canvas.drawCircle(cx, cy, params.dotRadiusPx, dotPaint)

        // Along +X horizontal ray from x=30..59 at y=30, count transitions BLACK <-> GREEN:
        // center dot + 2 outward crossings -> at least 2 distinct BLACK gaps separating windings
        var transitionsToBlack = 0
        var wasLit = bitmap.getPixel(30, 30) != android.graphics.Color.BLACK
        assertTrue("Center dot must be lit at 100%", wasLit)
        for (x in 31 until 59) {
            val isLit = bitmap.getPixel(x, 30) != android.graphics.Color.BLACK
            if (wasLit && !isLit) {
                transitionsToBlack++
            }
            wasLit = isLit
        }
        assertTrue("100% spiral must have visible dark gaps between windings (found $transitionsToBlack gaps)", transitionsToBlack >= 2)
    }

    @Test
    fun `mobile leading icon uses fixed white and inactive gray without signal level tinting`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )
        viewModel.onSelectIndicatorPreset(com.example.data.IndicatorPalettePreset.NEON)
        viewModel.onSelectMobileSignalStyle(com.example.data.SignalIndicatorStyle.CLASSIC)

        // Unit verification across signal levels
        assertEquals(PureWhite, com.example.ui.cellularLeadingIconColor(25f, com.example.ui.theme.AshGray))
        assertEquals(PureWhite, com.example.ui.cellularLeadingIconColor(50f, com.example.ui.theme.AshGray))
        assertEquals(PureWhite, com.example.ui.cellularLeadingIconColor(75f, com.example.ui.theme.AshGray))
        assertEquals(PureWhite, com.example.ui.cellularLeadingIconColor(100f, com.example.ui.theme.AshGray))
        assertEquals(com.example.ui.theme.AshGray, com.example.ui.cellularLeadingIconColor(0f, com.example.ui.theme.AshGray))

        val statusFlow = MutableStateFlow(sampleStatus().copy(cellularBars = 1, isWifiConnected = true))
        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("wifi_leading_icon", useUnmergedTree = true).assertIsDisplayed()
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `home mobile row renders fixed leading white icon for compact styles without level tinting`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )
        viewModel.onSelectIndicatorPreset(com.example.data.IndicatorPalettePreset.NEON)
        viewModel.onSelectMobileSignalStyle(com.example.data.SignalIndicatorStyle.HONEYCOMB)

        val statusFlow = MutableStateFlow(
            sampleStatus().copy(
                cellularBars = 2,
                networkType = "LTE",
                wifiPercent = 80,
                isWifiConnected = true,
            ),
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                )
            }
        }
        composeRule.waitForIdle()

        val density = composeRule.density
        val eightDpPx = with(density) { 8.dp.toPx() }
        val sixteenDpPx = with(density) { 16.dp.toPx() }
        val wifiIconBounds = composeRule.onNodeWithTag("wifi_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val wifiBarBounds = composeRule.onNodeWithTag("wifi_strength_bar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val wifiPercentBounds = composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val operatorBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val cellularIconBounds = composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val honeycombBounds = composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val cellularPercentBounds = composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val networkBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

        assertEquals(wifiIconBounds.left, cellularIconBounds.left, 1.5f)
        assertEquals(sixteenDpPx, cellularIconBounds.width, 1.5f)
        assertEquals(sixteenDpPx, cellularIconBounds.height, 1.5f)
        assertEquals(eightDpPx, honeycombBounds.left - cellularIconBounds.right, 2.0f)
        assertEquals(wifiBarBounds.left, honeycombBounds.left, 1.5f)
        assertEquals(wifiPercentBounds.left, cellularPercentBounds.left, 1.5f)
        assertEquals(operatorBounds.center.y, networkBounds.center.y, 2.0f)
        assertEquals(cellularPercentBounds.left, networkBounds.left, 1.5f)
        val networkLayout = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(networkLayout) }
        val layout = networkLayout.first()
        assertTrue(
            "Network type must have >= 44dp available width and render on a single line (width=${networkBounds.width}, maxW=${layout.layoutInput.constraints.maxWidth}, lines=${layout.lineCount})",
            networkBounds.width > 0f &&
                layout.lineCount == 1 &&
                layout.layoutInput.constraints.maxWidth >= with(density) { 44.dp.roundToPx() },
        )
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("LTE")

        // Signal levels 1..4 (25..100%) and palette switches never tint the leading icon; only 0% switches to inactive gray
        listOf(1, 2, 3, 4).forEach { bars ->
            statusFlow.value = statusFlow.value.copy(cellularBars = bars)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).assertIsDisplayed()
            assertEquals(PureWhite, com.example.ui.cellularLeadingIconColor(bars * 25f, com.example.ui.theme.AshGray))
        }
        val wifiTopBeforeZero = composeRule.onNodeWithTag("wifi_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        val cellIconTopBeforeZero = composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top

        statusFlow.value = statusFlow.value.copy(cellularBars = 0, networkType = "")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("")
        assertEquals(0, composeRule.onAllNodesWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("—", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(
            cellIconTopBeforeZero,
            composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top,
            1.0f,
        )
        assertEquals(
            wifiTopBeforeZero,
            composeRule.onNodeWithTag("wifi_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top,
            1.0f,
        )
        assertEquals(com.example.ui.theme.AshGray, com.example.ui.cellularLeadingIconColor(0f, com.example.ui.theme.AshGray))

        // If registered on mobile network even with 0 signal bars, networkType still displays; restoring bars keeps it
        statusFlow.value = statusFlow.value.copy(cellularBars = 0, networkType = "3G")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("3G")

        statusFlow.value = statusFlow.value.copy(cellularBars = 3, networkType = "5G")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("5G")
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `mobile data plate sits in operator row, ellipsizes long operator before battery ring, and preserves row heights`() {
        val sampleApps = listOf(
            InstalledApp("Alfa", "com.alfa", "Main"),
            InstalledApp("Beta", "com.beta", "Main"),
        )
        val fakeAppsRepo = FakeAppsRepository(
            apps = sampleApps,
            initialHomeKeys = sampleApps.map { it.componentKey },
        )
        val viewModel = LauncherViewModel(fakeAppsRepo)
        val statusFlow = MutableStateFlow(
            sampleStatus().copy(
                operatorName = "МТС",
                isMobileDataActive = false,
            ),
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        val density = composeRule.density
        val clockBounds = composeRule.onNodeWithTag("clock_text").fetchSemanticsNode().boundsInRoot
        val operatorBounds = composeRule.onNodeWithTag("operator_text").fetchSemanticsNode().boundsInRoot
        val cellularBounds = composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val wifiBounds = composeRule.onNodeWithTag("wifi_strength_bar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val firstAppTop = composeRule.onNodeWithTag("home_item_com.alfa", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        val ringBounds = composeRule.onNodeWithTag("battery_ring").fetchSemanticsNode().boundsInRoot
        val plateBounds = composeRule.onNodeWithTag("mobile_data_indicator").fetchSemanticsNode().boundsInRoot

        composeRule.onNodeWithTag("mobile_data_indicator")
            .assertContentDescriptionEquals("Мобильный интернет: простой")
        assertEquals("Plate must be square", plateBounds.width, plateBounds.height, 1.5f)
        val expectedPlatePx = with(density) { (19.dp.toPx() * 1.8f) }
        assertEquals("Plate size should be ~1.8x operator text line height", expectedPlatePx, plateBounds.height, 4.0f)
        assertEquals("Plate gap after operator text should be ~8dp", with(density) { 8.dp.toPx() }, plateBounds.left - operatorBounds.right, 3.0f)
        assertEquals("Plate center Y matches operator line center Y", operatorBounds.center.y, plateBounds.center.y, 2.0f)

        // Long operator name must ellipsize and push plate right without overlapping battery ring or shifting clock/cellular/wifi/apps
        statusFlow.value = sampleStatus().copy(
            operatorName = "Очень длинное название оператора мобильной связи России",
            isMobileDataActive = true,
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mobile_data_indicator")
            .assertContentDescriptionEquals("Мобильный интернет: идёт трафик")
        val longOperatorBounds = composeRule.onNodeWithTag("operator_text").fetchSemanticsNode().boundsInRoot
        val longPlateBounds = composeRule.onNodeWithTag("mobile_data_indicator").fetchSemanticsNode().boundsInRoot
        val longRingBounds = composeRule.onNodeWithTag("battery_ring").fetchSemanticsNode().boundsInRoot

        assertTrue("Long operator text must stay left of plate", longOperatorBounds.right <= longPlateBounds.left)
        assertTrue("Plate must never overlap battery ring (${longPlateBounds.right} < ${longRingBounds.left})", longPlateBounds.right < longRingBounds.left)
        assertEquals(clockBounds.top, composeRule.onNodeWithTag("clock_text").fetchSemanticsNode().boundsInRoot.top, 1.0f)
        assertEquals(cellularBounds.top, composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top, 1.0f)
        assertEquals(wifiBounds.top, composeRule.onNodeWithTag("wifi_strength_bar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top, 1.0f)
        assertEquals(firstAppTop, composeRule.onNodeWithTag("home_item_com.alfa", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top, 1.0f)
        assertEquals(ringBounds.left, longRingBounds.left, 1.0f)
    }

    @Test
    fun `DefaultFontSettingsRepository persists font, color, text style, and resets to default and all bundled fonts load`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // 1 default + 10 Strict + 10 Console = 21 bundled font options
        assertEquals(21, com.example.data.LauncherFontOption.entries.size)
        assertEquals(
            10,
            com.example.data.LauncherFontOption.entries.count { it.category == com.example.data.LauncherFontCategory.STRICT },
        )
        assertEquals(
            10,
            com.example.data.LauncherFontOption.entries.count { it.category == com.example.data.LauncherFontCategory.CONSOLE },
        )
        assertEquals("Консоль", context.getString(R.string.font_category_console))

        // Legacy stored IDs remain intact across category rename
        assertEquals(com.example.data.LauncherFontOption.JETBRAINS_MONO, com.example.data.LauncherFontOption.fromId("jetbrains_mono"))
        assertEquals(com.example.data.LauncherFontOption.FIRA_CODE, com.example.data.LauncherFontOption.fromId("fira_code"))
        assertEquals(com.example.data.LauncherFontOption.IBM_PLEX_MONO, com.example.data.LauncherFontOption.fromId("ibm_plex_mono"))
        assertEquals(com.example.data.LauncherFontOption.SOURCE_CODE_PRO, com.example.data.LauncherFontOption.fromId("source_code_pro"))
        assertEquals(com.example.data.LauncherFontOption.PT_MONO, com.example.data.LauncherFontOption.fromId("pt_mono"))

        com.example.data.LauncherFontOption.entries.forEach { option ->
            assertNotNull(option.fontFamily)
            option.regularRes?.let { resId ->
                context.resources.openRawResource(resId).use { stream ->
                    assertTrue("Expected non-empty regular TTF for ${option.id}", stream.readBytes().size > 1024)
                }
            }
            option.boldRes?.let { resId ->
                context.resources.openRawResource(resId).use { stream ->
                    assertTrue("Expected non-empty bold TTF for ${option.id}", stream.readBytes().size > 1024)
                }
            }
        }

        val repo1 = com.example.data.DefaultFontSettingsRepository(context)
        val initial = repo1.settings.first()
        assertEquals(com.example.data.LauncherFontOption.DEFAULT, initial.fontOption)
        assertEquals(PureWhite, initial.fontColor)
        assertEquals(com.example.data.LauncherTextStyle.NONE, initial.textStyle)
        assertEquals(com.example.data.DEFAULT_TEXT_STYLE_STRENGTH, initial.textStyleStrength, 0.001f)

        repo1.selectFont(com.example.data.LauncherFontOption.MARTIAN_MONO)
        val amber = androidx.compose.ui.graphics.Color(0xFFFACC15)
        repo1.updateFontColor(amber)
        repo1.selectTextStyle(com.example.data.LauncherTextStyle.GLOW)
        repo1.updateTextStyleStrength(0.85f)

        val repo2 = com.example.data.DefaultFontSettingsRepository(context)
        val restored = repo2.settings.first()
        assertEquals(com.example.data.LauncherFontOption.MARTIAN_MONO, restored.fontOption)
        assertEquals(amber, restored.fontColor)
        assertEquals(com.example.data.LauncherTextStyle.GLOW, restored.textStyle)
        assertEquals(0.85f, restored.textStyleStrength, 0.001f)
        assertTrue(!restored.isDefault)

        repo2.resetToDefault()
        val afterReset = repo2.settings.first()
        assertEquals(com.example.data.LauncherFontOption.DEFAULT, afterReset.fontOption)
        assertEquals(PureWhite, afterReset.fontColor)
        assertEquals(com.example.data.LauncherTextStyle.NONE, afterReset.textStyle)
        assertEquals(com.example.data.DEFAULT_TEXT_STYLE_STRENGTH, afterReset.textStyleStrength, 0.001f)
        assertTrue(afterReset.isDefault)
        Unit
    }

    @Config(qualifiers = "ru-w360dp-h780dp-xhdpi")
    @Test
    fun `font dialog shows Console category, all 10 new fonts, and text style effects apply cleanly across launcher`() {
        val googlePlay = InstalledApp("Google Play", "com.android.vending", "Main")
        val fakeAppsRepo = FakeAppsRepository(
            apps = listOf(googlePlay),
            initialHomeKeys = listOf(googlePlay.componentKey),
        )
        val fakeFontRepo = FakeFontSettingsRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = FakeWeatherRepository(),
            fontSettingsRepository = fakeFontRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus().copy(timeText = "19:45", dateText = "пятница, 27 нояб."),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectFont = viewModel::onSelectFont,
                    onUpdateFontColorChange = viewModel::onUpdateFontColorChange,
                    onSelectTextStyle = viewModel::onSelectTextStyle,
                    onUpdateTextStyleStrengthChange = viewModel::onUpdateTextStyleStrengthChange,
                    onResetFontSettings = viewModel::onResetFontSettings,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_font").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("font_dialog").assertIsDisplayed()

        // Renamed group "Консоль" is visible and "Хакерские" is absent
        composeRule.onNodeWithText("Консоль").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Хакерские").fetchSemanticsNodes().size)

        // All 10 newly added fonts are selectable in the dialog
        listOf(
            "noto_sans", "pt_sans", "rubik", "manrope", "exo_2",
            "roboto_mono", "noto_sans_mono", "ubuntu_mono", "martian_mono", "cascadia_code",
        ).forEach { id ->
            composeRule.onNodeWithTag("font_option_$id").performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithTag("font_option_cascadia_code").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.LauncherFontOption.CASCADIA_CODE, viewModel.uiState.value.fontSettings.fontOption)

        // Text style section: strength slider disabled for NONE, enabled for SHADOW/GLOW/OUTLINE
        composeRule.onNodeWithTag("font_text_style_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("font_text_style_strength_slider").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("font_text_style_glow").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.LauncherTextStyle.GLOW, viewModel.uiState.value.fontSettings.textStyle)
        composeRule.onNodeWithTag("font_text_style_strength_slider").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("font_text_style_strength_slider")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.9f) }
        composeRule.waitForIdle()
        assertEquals(0.9f, viewModel.uiState.value.fontSettings.textStyleStrength, 0.05f)

        // Switch to OUTLINE and verify launcher UI has no duplicate semantic text nodes
        composeRule.onNodeWithTag("font_text_style_outline").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.LauncherTextStyle.OUTLINE, viewModel.uiState.value.fontSettings.textStyle)

        composeRule.onNodeWithTag("font_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_close").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("19:45").assertIsDisplayed()
        composeRule.onNodeWithText("Google Play").assertIsDisplayed()
        composeRule.onNodeWithTag("alphabet_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("search_field").assertIsDisplayed()

        // Search under OUTLINE style renders cleanly
        composeRule.onNodeWithTag("search_field").performTextInput("Google")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_item_com.android.vending").assertIsDisplayed()
        composeRule.onNodeWithTag("clear_search_button").performClick()
        composeRule.waitForIdle()

        // Reset restores NONE style and default font
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_font").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("font_reset_button").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.LauncherFontOption.DEFAULT, viewModel.uiState.value.fontSettings.fontOption)
        assertEquals(com.example.data.LauncherTextStyle.NONE, viewModel.uiState.value.fontSettings.textStyle)
    }

    @Config(qualifiers = "ru-w360dp-h780dp-xhdpi")
    @Test
    fun `font dialog updates monospace font and color without overlapping or left-truncating`() {
        val googlePlay = InstalledApp("Google Play", "com.android.vending", "Main")
        val veryLong = InstalledApp("Длинное Название Приложения Для Проверки", "com.long.app", "Main")
        val fakeAppsRepo = FakeAppsRepository(
            apps = listOf(googlePlay, veryLong),
            initialHomeKeys = listOf(googlePlay.componentKey, veryLong.componentKey),
        )
        val fakeWeatherRepo = FakeWeatherRepository().apply {
            setRawState(
                StoredWeatherState(
                    selectedCity = SavedCity("Москва", "Москва", "Россия", 55.75, 37.61),
                    manualCity = SavedCity("Москва", "Москва", "Россия", 55.75, 37.61),
                    snapshot = WeatherSnapshot(temperatureC = -14, weatherCode = 95, fetchedAtMs = 1_000L, latitude = 55.75, longitude = 37.61),
                ),
            )
        }
        val fakeFontRepo = FakeFontSettingsRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = fakeWeatherRepo,
            fontSettingsRepository = fakeFontRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus().copy(
                        timeText = "23:58",
                        dateText = "воскресенье, 28 нояб.",
                        operatorName = "МегаФон Россия",
                        networkType = "LTE+",
                        wifiPercent = 100,
                        batteryPercent = 100,
                    ),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectFont = viewModel::onSelectFont,
                    onUpdateFontColor = viewModel::onUpdateFontColor,
                    onResetFontSettings = viewModel::onResetFontSettings,
                )
            }
        }
        composeRule.waitForIdle()

        // Open "Шрифт" dialog via Settings Hub
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_font").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("font_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("font_preview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("font_reset_button").performScrollTo().assertIsNotEnabled()

        // Switch to JetBrains Mono and pick a cyan color swatch, adjust brightness
        composeRule.onNodeWithTag("font_option_jetbrains_mono").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.LauncherFontOption.JETBRAINS_MONO, viewModel.uiState.value.fontSettings.fontOption)
        composeRule.onNodeWithTag("font_color_swatch_6").performScrollTo().performHoldClick() // Teal 0xFF2DD4BF
        composeRule.waitForIdle()
        assertEquals(androidx.compose.ui.graphics.Color(0xFF2DD4BF), viewModel.uiState.value.fontSettings.fontColor)

        composeRule.onNodeWithTag("font_brightness_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.65f) }
        composeRule.waitForIdle()
        assertTrue(viewModel.uiState.value.fontSettings.fontColor.green < 0.8f)

        // Close dialog and hub, inspect live launcher text geometry under monospace font
        composeRule.onNodeWithTag("font_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("font_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_hub_close").performClick()
        composeRule.waitForIdle()

        // "Google Play" retains its full text (no left truncation "...ogle play") and sits right of icon
        composeRule.onNodeWithText("Google Play").assertIsDisplayed()
        val playText = composeRule.onNodeWithTag("home_label_com.android.vending", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val playIcon = composeRule.onNodeWithTag("home_icon_com.android.vending", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        assertTrue("Expected Google Play label to the right of its icon", playText.left > playIcon.right)
        assertTrue("Expected label clear of alphabet rail", playText.right <= railBounds.left)

        // Bottom weather block does not overlap search bar; top cluster does not overlap battery ring
        val weatherBounds = composeRule.onNodeWithTag("weather_block").fetchSemanticsNode().boundsInRoot
        val searchBounds = composeRule.onNodeWithTag("search_field").fetchSemanticsNode().boundsInRoot
        val clockBounds = composeRule.onNodeWithTag("clock_text").fetchSemanticsNode().boundsInRoot
        val wifiPercentBounds = composeRule.onNodeWithTag("wifi_percent_text").fetchSemanticsNode().boundsInRoot
        val ringBounds = composeRule.onNodeWithTag("battery_ring").fetchSemanticsNode().boundsInRoot
        assertTrue("Weather (${weatherBounds.right}) must not overlap search (${searchBounds.left})", weatherBounds.right <= searchBounds.left)
        assertTrue("Clock (${clockBounds.right}) must not overlap battery ring (${ringBounds.left})", clockBounds.right <= ringBounds.left)
        assertTrue("Wi-Fi percent (${wifiPercentBounds.right}) must not overlap battery ring (${ringBounds.left})", wifiPercentBounds.right <= ringBounds.left)

        // Re-open Font dialog via Settings Hub and Reset -> restores DEFAULT font and PureWhite color
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_font").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("font_reset_button").performScrollTo().assertIsEnabled().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.LauncherFontOption.DEFAULT, viewModel.uiState.value.fontSettings.fontOption)
        assertEquals(PureWhite, viewModel.uiState.value.fontSettings.fontColor)
        composeRule.onNodeWithTag("font_reset_button").performScrollTo().assertIsNotEnabled()
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `home screen element coordinates stay invariant across proportional, condensed, and monospace fonts`() {
        val sampleApps = listOf(
            InstalledApp("Alfa", "com.alfa", "Main"),
            InstalledApp("Beta", "com.beta", "Main"),
            InstalledApp("Gamma", "com.gamma", "Main"),
            InstalledApp("Delta", "com.delta", "Main"),
            InstalledApp("Epsilon", "com.epsilon", "Main"),
            InstalledApp("Zeta", "com.zeta", "Main"),
            InstalledApp("Google Play", "com.android.vending", "Main"),
            InstalledApp("Очень длинное название приложения которое проверяет высоту", "com.very.long", "Main"),
        )
        val fakeAppsRepo = FakeAppsRepository(
            apps = sampleApps,
            initialHomeKeys = sampleApps.map { it.componentKey },
        )
        val fakeWeatherRepo = FakeWeatherRepository().apply {
            setRawState(
                StoredWeatherState(
                    selectedCity = SavedCity("Москва", "Москва", "Россия", 55.75, 37.61),
                    manualCity = SavedCity("Москва", "Москва", "Россия", 55.75, 37.61),
                    snapshot = WeatherSnapshot(temperatureC = 12, weatherCode = 1, fetchedAtMs = 1_000L, latitude = 55.75, longitude = 37.61),
                ),
            )
        }
        val fakeFontRepo = FakeFontSettingsRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = fakeWeatherRepo,
            fontSettingsRepository = fakeFontRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus().copy(
                        timeText = "23:58",
                        dateText = "воскресенье, 28 нояб.",
                        operatorName = "МегаФон Россия",
                        networkType = "LTE+",
                    ),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectFont = viewModel::onSelectFont,
                )
            }
        }
        composeRule.waitForIdle()

        data class SnapshotGeometry(
            val ringCenter: Offset,
            val clockCenterY: Float,
            val operatorCenterY: Float,
            val networkCenterY: Float,
            val trafficCenterY: Float,
            val wifiCenterY: Float,
            val firstAppTop: Float,
            val secondAppTop: Float,
            val lastAppBottom: Float,
            val railTop: Float,
            val railBottom: Float,
            val weatherTop: Float,
            val searchTop: Float,
            val searchBottom: Float,
        )

        fun captureGeometry(): SnapshotGeometry {
            val ring = composeRule.onNodeWithTag("battery_ring").fetchSemanticsNode().boundsInRoot
            val clock = composeRule.onNodeWithTag("clock_text").fetchSemanticsNode().boundsInRoot
            val operator = composeRule.onNodeWithTag("operator_text").fetchSemanticsNode().boundsInRoot
            val network = composeRule.onNodeWithTag("network_type_text").fetchSemanticsNode().boundsInRoot
            val traffic = composeRule.onNodeWithTag("mobile_data_indicator").fetchSemanticsNode().boundsInRoot
            val wifi = composeRule.onNodeWithTag("wifi_percent_text").fetchSemanticsNode().boundsInRoot
            val firstRow = composeRule.onNodeWithTag("home_item_com.alfa", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val secondRow = composeRule.onNodeWithTag("home_item_com.beta", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val lastRow = composeRule.onNodeWithTag("home_item_com.very.long", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val rail = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
            val weather = composeRule.onNodeWithTag("weather_block").fetchSemanticsNode().boundsInRoot
            val search = composeRule.onNodeWithTag("search_field").fetchSemanticsNode().boundsInRoot
            return SnapshotGeometry(
                ringCenter = ring.center,
                clockCenterY = clock.center.y,
                operatorCenterY = operator.center.y,
                networkCenterY = network.center.y,
                trafficCenterY = traffic.center.y,
                wifiCenterY = wifi.center.y,
                firstAppTop = firstRow.top,
                secondAppTop = secondRow.top,
                lastAppBottom = lastRow.bottom,
                railTop = rail.top,
                railBottom = rail.bottom,
                weatherTop = weather.top,
                searchTop = search.top,
                searchBottom = search.bottom,
            )
        }

        val baseline = captureGeometry()

        listOf(
            com.example.data.LauncherFontOption.OSWALD,
            com.example.data.LauncherFontOption.JETBRAINS_MONO,
            com.example.data.LauncherFontOption.FIRA_CODE,
        ).forEach { fontOption ->
            viewModel.onSelectFont(fontOption)
            composeRule.waitForIdle()
            val current = captureGeometry()
            val tol = 2.0f
            assertEquals("ring.x drifted on $fontOption", baseline.ringCenter.x, current.ringCenter.x, tol)
            assertEquals("ring.y drifted on $fontOption", baseline.ringCenter.y, current.ringCenter.y, tol)
            assertEquals("operator.y drifted on $fontOption", baseline.operatorCenterY, current.operatorCenterY, tol)
            assertEquals("network.y drifted on $fontOption", baseline.networkCenterY, current.networkCenterY, tol)
            assertEquals("traffic.y drifted on $fontOption", baseline.trafficCenterY, current.trafficCenterY, tol)
            assertEquals("wifi.y drifted on $fontOption", baseline.wifiCenterY, current.wifiCenterY, tol)
            assertEquals("firstAppTop drifted on $fontOption", baseline.firstAppTop, current.firstAppTop, tol)
            assertEquals("secondAppTop drifted on $fontOption", baseline.secondAppTop, current.secondAppTop, tol)
            assertEquals("lastAppBottom drifted on $fontOption", baseline.lastAppBottom, current.lastAppBottom, tol)
            assertEquals("railTop drifted on $fontOption", baseline.railTop, current.railTop, tol)
            assertEquals("railBottom drifted on $fontOption", baseline.railBottom, current.railBottom, tol)
            assertEquals("weatherTop drifted on $fontOption", baseline.weatherTop, current.weatherTop, tol)
            assertEquals("searchTop drifted on $fontOption", baseline.searchTop, current.searchTop, tol)
            assertEquals("searchBottom drifted on $fontOption", baseline.searchBottom, current.searchBottom, tol)
            // Clock vertical center sits inside its fixed 58dp slot (differences <= 4px across condensed/mono ascent metrics)
            assertEquals("clock centerY drifted on $fontOption", baseline.clockCenterY, current.clockCenterY, 5.0f)
        }
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `crop template matches real home screen fractional positions with realistic system bars and renders live status plus adjustments`() {
        val sampleApps = listOf(
            InstalledApp("Alfa", "com.alfa", "Main"),
            InstalledApp("Beta", "com.beta", "Main"),
            InstalledApp("Gamma", "com.gamma", "Main"),
            InstalledApp("Delta", "com.delta", "Main"),
        )
        val fakeAppsRepo = FakeAppsRepository(
            apps = sampleApps,
            initialHomeKeys = sampleApps.map { it.componentKey },
        )
        val fakeWeatherRepo = FakeWeatherRepository().apply {
            setRawState(
                StoredWeatherState(
                    selectedCity = SavedCity("Казань", "Казань", "Россия", 55.79, 49.11),
                    manualCity = SavedCity("Казань", "Казань", "Россия", 55.79, 49.11),
                    snapshot = WeatherSnapshot(temperatureC = 5, weatherCode = 3, fetchedAtMs = 1_000L, latitude = 55.79, longitude = 49.11),
                ),
            )
        }
        val fakeWallpaperRepo = FakeWallpaperRepository().apply {
            setTestWallpaper(android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.RGB_565).asImageBitmap())
        }
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = fakeWeatherRepo,
            wallpaperRepository = fakeWallpaperRepo,
        )

        // Dispatch realistic status bar (24dp = 48px) and navigation bar (48dp = 96px) WindowInsets
        val liveStatus = sampleStatus().copy(
            networkType = "", // Empty network type must show "" rather than "—" or "LTE"
            batteryPercent = 73,
            isBatteryCharging = true,
            wifiPercent = 64,
        )
        val statusStreams = com.example.data.DeviceStatusStreams(liveStatus)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = liveStatus,
                    statusStreams = statusStreams,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onPickWallpaperUri = viewModel::onWallpaperSelected,
                    onOpenWallpaperCrop = viewModel::onOpenExistingWallpaperCrop,
                    onConfirmWallpaperCrop = viewModel::onConfirmWallpaperCrop,
                    onCancelWallpaperCrop = viewModel::onCancelWallpaperCrop,
                )
            }
        }
        composeRule.waitForIdle()

        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        fun realFrac(tag: String): Offset {
            val b = composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            return Offset(
                x = (b.center.x - rootBounds.left) / rootBounds.width,
                y = (b.center.y - rootBounds.top) / rootBounds.height,
            )
        }

        val realRing = realFrac("battery_ring")
        val realClock = realFrac("clock_text")
        val realFirstApp = realFrac("home_item_com.alfa")
        val realRail = realFrac("alphabet_rail")
        val realSearch = realFrac("search_bar_container")
        val realWeather = realFrac("weather_block")

        // Open crop screen from "Подвинуть обои"
        viewModel.onOpenExistingWallpaperCrop()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_crop_frame").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_scrim", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("crop_template_battery_charging_bolt", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("crop_template_network_type_text", useUnmergedTree = true).assertTextEquals("")
        composeRule.onNodeWithTag("crop_template_battery_percent_text", useUnmergedTree = true).assertTextEquals("73%")
        composeRule.onNodeWithTag("crop_template_wifi_percent_text", useUnmergedTree = true).assertTextEquals("64%")

        val frameBounds = composeRule.onNodeWithTag("wallpaper_crop_frame").fetchSemanticsNode().boundsInRoot
        fun cropFrac(tag: String): Offset {
            val b = composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            return Offset(
                x = (b.center.x - frameBounds.left) / frameBounds.width,
                y = (b.center.y - frameBounds.top) / frameBounds.height,
            )
        }

        val cropRing = cropFrac("crop_template_battery_ring")
        val cropClock = cropFrac("crop_template_clock_text")
        val cropFirstApp = cropFrac("crop_template_home_item_com.alfa")
        val cropRail = cropFrac("crop_template_alphabet_rail")
        val cropSearch = cropFrac("crop_template_search_bar_container")
        val cropWeather = cropFrac("crop_template_weather_block")

        val fracTol = 0.008f
        assertEquals("Ring X fraction mismatch", realRing.x, cropRing.x, fracTol)
        assertEquals("Ring Y fraction mismatch (real=${realRing.y}, crop=${cropRing.y})", realRing.y, cropRing.y, fracTol)
        assertEquals("Clock X fraction mismatch", realClock.x, cropClock.x, fracTol)
        assertEquals("Clock Y fraction mismatch", realClock.y, cropClock.y, fracTol)
        assertEquals("First home app X fraction mismatch", realFirstApp.x, cropFirstApp.x, fracTol)
        assertEquals("First home app Y fraction mismatch", realFirstApp.y, cropFirstApp.y, fracTol)
        assertEquals("Alphabet rail X fraction mismatch", realRail.x, cropRail.x, fracTol)
        assertEquals("Alphabet rail Y fraction mismatch", realRail.y, cropRail.y, fracTol)
        assertEquals("Search field X fraction mismatch", realSearch.x, cropSearch.x, fracTol)
        assertEquals("Search field Y fraction mismatch", realSearch.y, cropSearch.y, fracTol)
        assertEquals("Weather block X fraction mismatch", realWeather.x, cropWeather.x, fracTol)
        assertEquals("Weather block Y fraction mismatch", realWeather.y, cropWeather.y, fracTol)
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `crop template preserves status and navigation bar insets so battery ring stays at 14 percent Y instead of 10 percent`() {
        val sampleApps = listOf(
            InstalledApp("Alfa", "com.alfa", "Main"),
            InstalledApp("Beta", "com.beta", "Main"),
        )
        val uiState = com.example.ui.LauncherUiState(
            isLoading = false,
            homeApps = sampleApps.toStableList(),
            wallpaperSettings = WallpaperSettings(hasWallpaper = true),
        )
        val streams = com.example.data.DeviceStatusStreams(sampleStatus())
        val systemBars = androidx.compose.foundation.layout.PaddingValues(
            top = 24.dp,
            bottom = 48.dp,
        )
        val showCrop = androidx.compose.runtime.mutableStateOf(false)

        composeRule.setContent {
            val measurer = rememberTextMeasurer()
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            VoidHomeTheme {
                if (!showCrop.value) {
                    com.example.ui.LauncherHomeContent(
                        uiState = uiState,
                        activeStreams = streams,
                        listState = listState,
                        selectedBucketState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Char?>(null) },
                        textMeasurer = measurer,
                        getCachedAppIcon = { null },
                        systemBarsPadding = systemBars,
                        isTemplatePreview = false,
                    )
                } else {
                    com.example.ui.WallpaperCropDialog(
                        session = com.example.ui.WallpaperCropSession(
                            bitmap = android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.RGB_565).asImageBitmap(),
                            sourceWidth = 128,
                            sourceHeight = 128,
                            fromPendingSource = false,
                            initialTransform = com.example.data.WallpaperCropTransform(),
                        ),
                        wallpaperSettings = uiState.wallpaperSettings,
                        hostScreenSizePx = androidx.compose.ui.unit.IntSize(720, 1280),
                        systemBarsPadding = systemBars,
                        uiState = uiState,
                        statusStreams = streams,
                        onConfirm = { _, _, _ -> },
                        onCancel = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val realRing = composeRule.onNodeWithTag("battery_ring", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val realYFrac = (realRing.center.y - rootBounds.top) / rootBounds.height
        val realXFrac = (realRing.center.x - rootBounds.left) / rootBounds.width
        // (24dp status bar + 12dp top + 6dp ring top + 48dp half ring) / 640dp = 90 / 640 = 0.140625
        assertEquals(0.1406f, realYFrac, 0.008f)

        showCrop.value = true
        composeRule.waitForIdle()

        val frameBounds = composeRule.onNodeWithTag("wallpaper_crop_frame").fetchSemanticsNode().boundsInRoot
        val cropRing = composeRule.onNodeWithTag("crop_template_battery_ring", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val cropYFrac = (cropRing.center.y - frameBounds.top) / frameBounds.height
        val cropXFrac = (cropRing.center.x - frameBounds.left) / frameBounds.width
        assertEquals(realXFrac, cropXFrac, 0.006f)
        assertEquals(realYFrac, cropYFrac, 0.006f)
        assertEquals(0.1406f, cropYFrac, 0.008f)
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `wifi strength bar renders with positive width across all fonts including monospace without overlapping battery ring`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeFontRepo = FakeFontSettingsRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            fontSettingsRepository = fakeFontRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus().copy(wifiPercent = 100, isWifiConnected = true),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectFont = viewModel::onSelectFont,
                )
            }
        }
        composeRule.waitForIdle()

        val fontsToCheck = listOf(
            com.example.data.LauncherFontOption.DEFAULT,
            com.example.data.LauncherFontOption.ROBOTO,
            com.example.data.LauncherFontOption.OSWALD,
            com.example.data.LauncherFontOption.JETBRAINS_MONO,
            com.example.data.LauncherFontOption.FIRA_CODE,
            com.example.data.LauncherFontOption.SOURCE_CODE_PRO,
        )

        fontsToCheck.forEach { fontOption ->
            viewModel.onSelectFont(fontOption)
            composeRule.waitForIdle()

            val barBounds = composeRule.onNodeWithTag("wifi_strength_bar", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
            val percentBounds = composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
            val ringBounds = composeRule.onNodeWithTag("battery_ring", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot

            assertTrue(
                "Wi-Fi strength bar width must be clearly visible (>= 80px at xhdpi) for $fontOption, got ${barBounds.width}",
                barBounds.width >= 80f,
            )
            assertTrue("Wi-Fi strength bar height must be > 0 for $fontOption", barBounds.height > 0f)
            assertTrue(
                "Wi-Fi strength bar (${barBounds.right}) must sit left of percent (${percentBounds.left}) for $fontOption",
                barBounds.right <= percentBounds.left,
            )
            assertTrue(
                "Wi-Fi percent (${percentBounds.right}) must clear battery ring (${ringBounds.left}) for $fontOption",
                percentBounds.right <= ringBounds.left,
            )
        }
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `font and custom indicator swatches fit 7 equal columns inside dialog and unified gradient sliders respond to tap and drag`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeFontRepo = FakeFontSettingsRepository()
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            fontSettingsRepository = fakeFontRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectFont = viewModel::onSelectFont,
                    onUpdateFontColor = viewModel::onUpdateFontColor,
                    onResetFontSettings = viewModel::onResetFontSettings,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onUpdateCustomIndicatorColors = viewModel::onUpdateCustomIndicatorColors,
                    onResetIndicatorColors = viewModel::onResetIndicatorColors,
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Open "Шрифт" dialog via Settings Hub
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_font").performClick()
        composeRule.waitForIdle()
        val fontDialogBounds = composeRule.onNodeWithTag("font_dialog").fetchSemanticsNode().boundsInRoot

        // Scroll to last swatch row so all 14 swatches are laid out cleanly inside viewport
        composeRule.onNodeWithTag("font_color_swatch_13").performScrollTo()
        composeRule.waitForIdle()

        val firstFontSwatchWidth = composeRule.onNodeWithTag("font_color_swatch_0").fetchSemanticsNode().boundsInRoot.width
        for (i in 0 until 14) {
            val swatchBounds = composeRule.onNodeWithTag("font_color_swatch_$i").fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Font swatch $i clipped on left/right: swatch=[${swatchBounds.left}, ${swatchBounds.right}] dialog=[${fontDialogBounds.left}, ${fontDialogBounds.right}]",
                swatchBounds.left >= fontDialogBounds.left && swatchBounds.right <= fontDialogBounds.right,
            )
            assertEquals(
                "Font swatch $i width (${swatchBounds.width}) should match swatch 0 ($firstFontSwatchWidth)",
                firstFontSwatchWidth,
                swatchBounds.width,
                2.5f,
            )
        }

        // Hold near center of Hue slider -> should switch from PureWhite to green/cyan hue
        composeRule.onNodeWithTag("font_hue_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.45f, centerY))
            advanceEventTime(500L)
            up()
        }
        composeRule.waitForIdle()
        val afterHueTap = viewModel.uiState.value.fontSettings.fontColor
        assertTrue("Expected chromatic green/cyan color after holding hue slider, got $afterHueTap", afterHueTap.green > 0.7f && afterHueTap.red < 0.4f)

        // Hold & drag Hue slider toward purple/blue on right
        composeRule.onNodeWithTag("font_hue_slider").performTouchInput {
            down(Offset(width * 0.45f, centerY))
            advanceEventTime(500L)
            moveTo(Offset(width * 0.72f, centerY))
            up()
        }
        composeRule.waitForIdle()
        val afterHueDrag = viewModel.uiState.value.fontSettings.fontColor
        assertTrue("Expected blue/purple color after dragging hue slider, got $afterHueDrag", afterHueDrag.blue > 0.7f)

        // Hold left quarter of Brightness slider -> darkens font color without snapping back to white
        composeRule.onNodeWithTag("font_brightness_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.25f, centerY))
            advanceEventTime(500L)
            up()
        }
        composeRule.waitForIdle()
        val afterBrightnessTap = viewModel.uiState.value.fontSettings.fontColor
        val brightnessMaxChannel = maxOf(afterBrightnessTap.red, afterBrightnessTap.green, afterBrightnessTap.blue)
        assertTrue("Expected darkened color (< 0.65) after brightness hold, got maxChannel=$brightnessMaxChannel", brightnessMaxChannel in 0.20f..0.65f)

        composeRule.onNodeWithTag("font_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_close").performClick()
        composeRule.waitForIdle()

        // 2. Open "Индикаторы" from hub -> "Свои цвета" and verify its 14 swatches & unified hue slider
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_indicators").performClick()
        composeRule.waitForIdle()
        val indDialogBounds = composeRule.onNodeWithTag("indicator_colors_dialog").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("indicator_palette_custom").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_swatch_13").performScrollTo()
        composeRule.waitForIdle()

        val firstCustomSwatchWidth = composeRule.onNodeWithTag("custom_swatch_0").fetchSemanticsNode().boundsInRoot.width
        for (i in 0 until 14) {
            val swatchBounds = composeRule.onNodeWithTag("custom_swatch_$i").fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Custom swatch $i clipped on left/right: swatch=[${swatchBounds.left}, ${swatchBounds.right}] dialog=[${indDialogBounds.left}, ${indDialogBounds.right}]",
                swatchBounds.left >= indDialogBounds.left && swatchBounds.right <= indDialogBounds.right,
            )
            assertEquals(
                "Custom swatch $i width (${swatchBounds.width}) should match swatch 0 ($firstCustomSwatchWidth)",
                firstCustomSwatchWidth,
                swatchBounds.width,
                2.5f,
            )
        }

        // Hold Hue slider inside custom indicator editor -> changes active slot hue
        composeRule.onNodeWithTag("custom_hue_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.50f, centerY))
            advanceEventTime(500L)
            up()
        }
        composeRule.waitForIdle()
        val customHigh = viewModel.uiState.value.indicatorColorSettings.customColors.high
        assertTrue("Expected cyan-blue color at 50% hue slider, got $customHigh", customHigh.blue > 0.7f && customHigh.green > 0.7f)
    }

    @Test
    fun `DefaultFontSettingsRepository persists HSV hue and brightness fontColor across restarts`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = com.example.data.DefaultFontSettingsRepository(context)
        val pickedFromSliders = androidx.compose.ui.graphics.Color.hsv(
            hue = 212f,
            saturation = 0.85f,
            value = 0.55f,
        )
        repo1.updateFontColor(pickedFromSliders)

        val repo2 = com.example.data.DefaultFontSettingsRepository(context)
        val restored = repo2.settings.first()
        assertEquals(
            androidx.compose.ui.graphics.Color(pickedFromSliders.value),
            restored.fontColor,
        )
        repo2.resetToDefault()
        Unit
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `all settings sliders obey tap and drag without snapping back, do not scroll parent sheet, and debounce saves`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeWallpaperRepo = FakeWallpaperRepository()
        val fakeFontRepo = FakeFontSettingsRepository()
        val fakeIndRepo = FakeIndicatorColorRepository()
        val bmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.RGB_565).asImageBitmap()
        fakeWallpaperRepo.setTestWallpaper(bmp)

        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = FakeWeatherRepository(),
            wallpaperRepository = fakeWallpaperRepo,
            indicatorColorRepository = fakeIndRepo,
            fontSettingsRepository = fakeFontRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onPickWallpaperUri = viewModel::onWallpaperSelected,
                    onOpenWallpaperCrop = viewModel::onOpenExistingWallpaperCrop,
                    onConfirmWallpaperCrop = viewModel::onConfirmWallpaperCrop,
                    onCancelWallpaperCrop = viewModel::onCancelWallpaperCrop,
                    onRemoveWallpaper = viewModel::onRemoveWallpaper,
                    onWallpaperAdjustmentsChange = viewModel::onWallpaperAdjustmentsChanged,
                    onResetWallpaperAdjustments = viewModel::onResetWallpaperAdjustments,
                    onVignetteChange = viewModel::onVignetteChanged,
                    onResetVignette = viewModel::onResetVignette,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onUpdateCustomIndicatorColors = viewModel::onUpdateCustomIndicatorColors,
                    onUpdateCustomIndicatorColorsChange = viewModel::onUpdateCustomIndicatorColorsChange,
                    onResetIndicatorColors = viewModel::onResetIndicatorColors,
                    onSelectFont = viewModel::onSelectFont,
                    onUpdateFontColor = viewModel::onUpdateFontColor,
                    onUpdateFontColorChange = viewModel::onUpdateFontColorChange,
                    onResetFontSettings = viewModel::onResetFontSettings,
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Wallpaper + Vignette sliders: tap & slightly diagonal horizontal drag (must not scroll sheet away or jump back)
        composeRule.onNodeWithTag("home_empty_space").performTouchInput { longClick(Offset(20f, 20f)) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_brightness_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.20f, centerY))
            advanceEventTime(500L)
            up()
        }
        composeRule.waitForIdle()
        val brightnessAfterTap = viewModel.uiState.value.wallpaperSettings.brightness
        assertTrue("Expected low brightness after 20% hold, got $brightnessAfterTap", brightnessAfterTap < 0.70f)

        // Hold finger down 500ms and drag with vertical jitter (simulates human drag inside verticalScroll) -> must move smoothly & hold after release
        composeRule.onNodeWithTag("wallpaper_saturation_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.50f, centerY))
            advanceEventTime(500L)
            moveBy(Offset(width * 0.30f, 18f))
            moveBy(Offset(0f, 0f))
            up()
        }
        composeRule.waitForIdle()
        val satAfterDrag = viewModel.uiState.value.wallpaperSettings.saturation
        assertTrue("Expected high saturation (> 0.72) after 80% drag, got $satAfterDrag", satAfterDrag > 0.72f)

        composeRule.onNodeWithTag("wallpaper_contrast_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.25f, centerY))
            advanceEventTime(500L)
            moveBy(Offset(width * 0.55f, -15f))
            up()
        }
        composeRule.waitForIdle()
        val contrastAfterDrag = viewModel.uiState.value.wallpaperSettings.contrast
        assertTrue("Expected high contrast (> 1.25) after 80% drag, got $contrastAfterDrag", contrastAfterDrag > 1.25f)

        // Enable Vignette and verify all 6 sliders respond smoothly after 500ms hold without snap-back
        composeRule.onNodeWithTag("vignette_enable_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vignette_strength_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.85f, centerY))
            advanceEventTime(500L)
            up()
        }
        composeRule.onNodeWithTag("vignette_size_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.75f, centerY))
            advanceEventTime(500L)
            up()
        }
        composeRule.onNodeWithTag("vignette_softness_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.80f, centerY))
            advanceEventTime(500L)
            up()
        }
        composeRule.onNodeWithTag("vignette_center_x_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.80f, centerY))
            advanceEventTime(500L)
            up()
        }
        composeRule.onNodeWithTag("vignette_center_y_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.20f, centerY))
            advanceEventTime(500L)
            up()
        }
        composeRule.onNodeWithTag("vignette_hue_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.15f, centerY))
            advanceEventTime(500L)
            moveBy(Offset(width * 0.45f, 12f))
            up()
        }
        composeRule.waitForIdle()

        val vig = viewModel.uiState.value.wallpaperSettings.vignette
        assertTrue("Expected high vignette strength, got ${vig.strength}", vig.strength > 0.75f)
        assertTrue("Expected high vignette size, got ${vig.size}", vig.size > 0.70f)
        assertTrue("Expected high vignette softness, got ${vig.softness}", vig.softness > 0.75f)
        assertTrue("Expected positive vignette centerX, got ${vig.centerX}", vig.centerX > 0.18f)
        assertTrue("Expected negative vignette centerY, got ${vig.centerY}", vig.centerY < -0.18f)
        // Vignette keeps dark edge value (~0.28) with chromatic blue hue (~60%)
        val vigColor = androidx.compose.ui.graphics.Color(vig.colorArgb)
        assertTrue(
            "Expected chromatic blue edge color after hue drag, got $vigColor",
            vigColor.blue > vigColor.red * 2f && vigColor.blue > 0.20f,
        )

        composeRule.onNodeWithTag("wallpaper_dialog_close").performClick()
        composeRule.waitForIdle()

        // 2. Font dialog sliders (font_hue_slider + font_brightness_slider) stay put while dragging & after lift
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_font").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("font_hue_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.20f, centerY))
            advanceEventTime(500L)
            moveBy(Offset(width * 0.40f, 10f))
            up()
        }
        composeRule.onNodeWithTag("font_brightness_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.80f, centerY))
            advanceEventTime(500L)
            moveBy(Offset(-width * 0.40f, -10f))
            up()
        }
        composeRule.waitForIdle()
        val fontCol = viewModel.uiState.value.fontSettings.fontColor
        assertTrue("Expected cyan/blue font color around 60% hue, got $fontCol", fontCol.blue > 0.35f)
        assertTrue("Expected lowered font brightness (< 0.75) after drag to 40%, got $fontCol", maxOf(fontCol.red, fontCol.green, fontCol.blue) < 0.75f)
        composeRule.onNodeWithTag("font_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_close").performClick()
        composeRule.waitForIdle()

        // 3. Indicator colors custom hue slider stays put while dragging & after lift
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_indicators").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("indicator_palette_custom").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_hue_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.10f, centerY))
            advanceEventTime(500L)
            moveBy(Offset(width * 0.65f, 14f))
            up()
        }
        composeRule.waitForIdle()
        val indHigh = viewModel.uiState.value.indicatorColorSettings.customColors.high
        assertTrue("Expected blue/purple custom indicator color after drag to 75%, got $indHigh", indHigh.blue > 0.7f)
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `wallpaper opens as bottom panel at most 45 percent height over live home screen and closes only on close button`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeWallpaperRepo = FakeWallpaperRepository()
        val bmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.RGB_565).asImageBitmap()
        fakeWallpaperRepo.setTestWallpaper(bmp)
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = FakeWeatherRepository(),
            wallpaperRepository = fakeWallpaperRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onPickWallpaperUri = viewModel::onWallpaperSelected,
                    onOpenWallpaperCrop = viewModel::onOpenExistingWallpaperCrop,
                    onConfirmWallpaperCrop = viewModel::onConfirmWallpaperCrop,
                    onCancelWallpaperCrop = viewModel::onCancelWallpaperCrop,
                    onRemoveWallpaper = viewModel::onRemoveWallpaper,
                    onWallpaperAdjustmentsChange = viewModel::onWallpaperAdjustmentsChanged,
                    onResetWallpaperAdjustments = viewModel::onResetWallpaperAdjustments,
                    onVignetteChange = viewModel::onVignetteChanged,
                    onResetVignette = viewModel::onResetVignette,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_empty_space").performTouchInput { longClick(Offset(20f, 20f)) }
        composeRule.waitForIdle()

        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val panelBounds = composeRule.onNodeWithTag("wallpaper_dialog").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected bottom panel height (${panelBounds.height}) <= 45% of screen height (${rootBounds.height * 0.45f})",
            panelBounds.height <= rootBounds.height * 0.455f,
        )
        assertTrue(
            "Expected panel anchored to bottom of screen (panel.bottom=${panelBounds.bottom}, root.bottom=${rootBounds.bottom})",
            panelBounds.bottom >= rootBounds.bottom - 4f,
        )
        composeRule.onNodeWithTag("wallpaper_preview_box").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_preview_image").assertDoesNotExist()
        composeRule.onNodeWithTag("launcher_wallpaper_image").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_hide_panel_button").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_reveal_touch_layer").assertDoesNotExist()

        // Tapping outside the bottom panel does not dismiss it or open other overlays
        composeRule.onRoot().performTouchInput {
            click(Offset(rootBounds.center.x, rootBounds.top + 40f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_reveal_touch_layer").assertDoesNotExist()

        // Only tapping the close button dismisses the wallpaper dialog
        composeRule.onNodeWithTag("wallpaper_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_dialog").assertDoesNotExist()
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `crop dialog fills screen, supports crosshair toggle, 0_25x precise drag, 1px arrows with hold repeat, 0_5pct zoom, and metrics readout`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeWallpaperRepo = FakeWallpaperRepository()
        val bmp = android.graphics.Bitmap.createBitmap(200, 100, android.graphics.Bitmap.Config.RGB_565).asImageBitmap()
        fakeWallpaperRepo.setTestWallpaper(bmp)
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            weatherRepository = FakeWeatherRepository(),
            wallpaperRepository = fakeWallpaperRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onPickWallpaperUri = viewModel::onWallpaperSelected,
                    onOpenWallpaperCrop = viewModel::onOpenExistingWallpaperCrop,
                    onConfirmWallpaperCrop = viewModel::onConfirmWallpaperCrop,
                    onCancelWallpaperCrop = viewModel::onCancelWallpaperCrop,
                    onRemoveWallpaper = viewModel::onRemoveWallpaper,
                    onWallpaperAdjustmentsChange = viewModel::onWallpaperAdjustmentsChanged,
                    onResetWallpaperAdjustments = viewModel::onResetWallpaperAdjustments,
                    onVignetteChange = viewModel::onVignetteChanged,
                    onResetVignette = viewModel::onResetVignette,
                )
            }
        }
        composeRule.waitForIdle()

        viewModel.onOpenExistingWallpaperCrop()
        composeRule.waitForIdle()

        // Frame occupies full screen height & width matching host aspect ratio
        val cropDialogBounds = composeRule.onNodeWithTag("wallpaper_crop_dialog").fetchSemanticsNode().boundsInRoot
        val cropFrameBounds = composeRule.onNodeWithTag("wallpaper_crop_frame").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected crop frame (${cropFrameBounds.width}x${cropFrameBounds.height}) to fill screen (${cropDialogBounds.width}x${cropDialogBounds.height})",
            cropFrameBounds.height >= cropDialogBounds.height * 0.98f &&
                cropFrameBounds.width >= cropDialogBounds.width * 0.98f,
        )

        // Top half has zero controls; only 3 bottom buttons are visible and tools drawer starts collapsed
        val dockBoundsCollapsed = composeRule.onNodeWithTag("crop_controls_dock").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected bottom dock strictly in bottom area (top=${dockBoundsCollapsed.top}, screenH=${cropDialogBounds.height})",
            dockBoundsCollapsed.top >= cropDialogBounds.height * 0.80f,
        )
        composeRule.onNodeWithTag("wallpaper_crop_cancel").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_tools").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_crop_done").assertIsDisplayed()
        composeRule.onNodeWithTag("crop_tools_panel").assertDoesNotExist()

        // Expand "Инструменты" drawer (must be <= 25% of screen height) and verify toggle collapse works
        composeRule.onNodeWithTag("wallpaper_crop_tools").performClick()
        composeRule.waitForIdle()
        val toolsBounds = composeRule.onNodeWithTag("crop_tools_panel").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected tools panel height (${toolsBounds.height}) <= 25% of screen (${cropDialogBounds.height * 0.25f})",
            toolsBounds.height <= cropDialogBounds.height * 0.255f,
        )
        assertTrue(
            "Expected tools panel anchored at bottom (top=${toolsBounds.top}, screenH=${cropDialogBounds.height})",
            toolsBounds.top >= cropDialogBounds.height * 0.55f,
        )
        composeRule.onNodeWithTag("wallpaper_crop_tools").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_tools_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_crop_tools").performClick()
        composeRule.waitForIdle()

        // Crosshair ("Прицел") is enabled by default and toggles cleanly
        composeRule.onNodeWithTag("crop_crosshair_overlay", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("crop_toggle_crosshair").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_crosshair_overlay", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("crop_toggle_crosshair").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_crosshair_overlay", useUnmergedTree = true).assertIsDisplayed()

        // Switch to "Вписать" -> scale = 100.0%, X = 0 px, Y = 0 px
        composeRule.onNodeWithTag("crop_mode_fit").performHoldClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_metrics_badge").assertTextContains("X: 0 px  Y: 0 px  100.0%")

        // Precise mode ("Точно"): 120px finger pan moves image by ~30px (0.25x)
        composeRule.onNodeWithTag("crop_toggle_precise").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_crop_frame").performTouchInput {
            down(center)
            moveBy(Offset(120f, 80f))
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_metrics_badge").assertTextContains("X: 30 px  Y: 20 px  100.0%")

        // Verify touch auto-hide (~100ms), template ~40% dimming while touching, and ~300ms delay restore on release
        fun currentControlsAlpha(): Float =
            composeRule.onNodeWithTag("crop_controls_dock").fetchSemanticsNode().config[com.example.ui.CropControlsAlphaKey]
        fun currentTemplateAlpha(): Float =
            composeRule.onNodeWithTag("wallpaper_crop_template", useUnmergedTree = true).fetchSemanticsNode().config[com.example.ui.CropTemplateAlphaKey]

        // Allow the 300ms post-release delay + 150ms fade-in to restore controls after the precise drag above
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        assertEquals(1.0f, currentControlsAlpha(), 0.02f)
        assertEquals(1.0f, currentTemplateAlpha(), 0.02f)

        // Button hold never hides controls
        composeRule.onNodeWithTag("crop_mode_center").performHoldClick()
        composeRule.waitForIdle()
        assertEquals(1.0f, currentControlsAlpha(), 0.02f)

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onNodeWithTag("wallpaper_crop_frame").performTouchInput {
                down(center)
            }
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(160L)
            assertTrue("Expected controls hidden (< 0.05) while touching image, got ${currentControlsAlpha()}", currentControlsAlpha() < 0.05f)
            assertEquals("Expected template dimmed to ~40% while touching", 0.40f, currentTemplateAlpha(), 0.05f)

            composeRule.onNodeWithTag("wallpaper_crop_frame").performTouchInput {
                up()
            }
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(160L)
            // Still within 300ms post-release grace delay -> controls stay hidden while template restores
            assertTrue("Expected controls still hidden at 160ms (< 300ms), got ${currentControlsAlpha()}", currentControlsAlpha() < 0.05f)
            assertEquals("Expected template restored to 100% after release", 1.0f, currentTemplateAlpha(), 0.05f)

            composeRule.mainClock.advanceTimeBy(400L)
            assertEquals("Expected controls smoothly restored after 300ms delay", 1.0f, currentControlsAlpha(), 0.05f)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.waitForIdle()

        // Tap 1px arrows and +/- 0.5% zoom buttons
        composeRule.onNodeWithTag("crop_nudge_right").performClick()
        composeRule.onNodeWithTag("crop_nudge_down").performClick()
        composeRule.onNodeWithTag("crop_zoom_in").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_metrics_badge").assertTextContains("X: 1 px  Y: 1 px  100.5%")

        // Hold repeat on left nudge arrow and zoom out button
        composeRule.onNodeWithTag("crop_nudge_left").performTouchInput {
            down(center)
            advanceEventTime(650L)
            up()
        }
        composeRule.waitForIdle()
        // Initial tap (-1px) + ~5 repeats after 380ms -> strictly negative X (< -2 px)
        composeRule.onNodeWithTag("crop_zoom_out").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("crop_metrics_badge").assertTextContains("100.0%", substring = true)

        // Confirm "Готово" saves matching negative offsetNormX and +1px offsetNormY
        composeRule.onNodeWithTag("wallpaper_crop_done").performClick()
        composeRule.waitForIdle()
        val applied = fakeWallpaperRepo.lastAppliedTransform!!
        assertEquals(1.0f, applied.scale, 0.001f)
        assertTrue("Expected hold-repeated negative X offset, got ${applied.offsetNormX}", applied.offsetNormX < -2f / 720f)
        assertEquals(1f / 1280f, applied.offsetNormY, 0.0005f)
    }

    @Test
    fun `first single tap on alphabet rail selects letter immediately without touch slop and animates popup`() {
        val apps = listOf(
            InstalledApp("Алиса", "com.alice", "Main"),
            InstalledApp("Браузер", "com.browser", "Main"),
            InstalledApp("Заметки", "com.notes", "Main"),
        )
        val fakeRepo = FakeAppsRepository(
            apps = apps,
            initialHomeKeys = listOf("com.alice/Main"),
        )
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()

        // First touch: pure DOWN (before UP, zero drag/slop) must open popup immediately
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
                down(Offset(centerX, bottom - 4f))
            }
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("niagara_bucket_popup").assertExists()

            composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
                up()
            }
            composeRule.mainClock.advanceTimeBy(250L)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()
            composeRule.onNodeWithTag("popup_app_com.notes").assertIsDisplayed()
            composeRule.onNodeWithTag("home_app_list").assertDoesNotExist()
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `SystemStatusMonitor pauses polling and screenOn stream on ACTION_SCREEN_OFF and handles RSSI broadcast safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var rxBytes = 100L
        var txBytes = 100L
        var readCalls = 0
        val monitor = SystemStatusMonitor(
            context = context,
            readMobileBytes = {
                readCalls += 1
                rxBytes to txBytes
            },
        )

        monitor.start()
        monitor.startTrafficPolling()
        assertEquals(true, monitor.streams.isScreenOn.value)
        val initialCalls = readCalls
        assertTrue(initialCalls >= 1)

        // Broadcast Wi-Fi RSSI change with EXTRA_NEW_RSSI must execute cleanly without crashing
        val rssiIntent = Intent(WifiManager.RSSI_CHANGED_ACTION).apply {
            putExtra(WifiManager.EXTRA_NEW_RSSI, -55)
        }
        context.sendBroadcast(rssiIntent)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // Screen off stops polling immediately and sets isScreenOn = false
        context.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(false, monitor.streams.isScreenOn.value)
        val callsAtScreenOff = readCalls
        rxBytes += 5_000L
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(3_000L, TimeUnit.MILLISECONDS)
        assertEquals(callsAtScreenOff, readCalls)
        assertEquals(false, monitor.status.value.isMobileDataActive)

        // Screen on restores isScreenOn = true and resumes polling cleanly while still resumed
        context.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(true, monitor.streams.isScreenOn.value)
        assertTrue(readCalls > callsAtScreenOff)

        monitor.stop()
        monitor.stop() // Idempotent stop
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `mobile network type shows registered label when data is disconnected and shows nothing when out of service`() {
        // 1. Resolution rules: voice or data registration IN_SERVICE resolves short label without active data connection
        assertEquals(
            "3G",
            com.example.data.resolveMobileNetworkType(
                serviceStateSnapshot = com.example.data.CellularServiceStateSnapshot(
                    registrationStatus = com.example.data.CellularRegistrationStatus.IN_SERVICE,
                    voiceNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_HSPA,
                    hasWwanRegistrationInfo = true,
                ),
                dataConnectionNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_UNKNOWN,
                cmMobileConnected = false,
            ),
        )
        assertEquals(
            "4G",
            com.example.data.resolveMobileNetworkType(
                serviceStateSnapshot = com.example.data.CellularServiceStateSnapshot(
                    registrationStatus = com.example.data.CellularRegistrationStatus.IN_SERVICE,
                    dataNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_LTE,
                    hasWwanRegistrationInfo = true,
                ),
                cmMobileConnected = false,
            ),
        )
        assertEquals(
            "5G",
            com.example.data.resolveMobileNetworkType(
                serviceStateSnapshot = com.example.data.CellularServiceStateSnapshot(
                    registrationStatus = com.example.data.CellularRegistrationStatus.IN_SERVICE,
                    dataNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_LTE,
                    hasWwanRegistrationInfo = true,
                ),
                displayNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_LTE,
                displayOverrideNetworkType = 3, // OVERRIDE_NETWORK_TYPE_NR_NSA
                cmMobileConnected = false,
            ),
        )
        // Stale 5G override does not hide 3G when registration falls back to HSPA
        assertEquals(
            "3G",
            com.example.data.resolveMobileNetworkType(
                serviceStateSnapshot = com.example.data.CellularServiceStateSnapshot(
                    registrationStatus = com.example.data.CellularRegistrationStatus.IN_SERVICE,
                    voiceNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_HSPA,
                    hasWwanRegistrationInfo = true,
                ),
                displayOverrideNetworkType = 3,
                cmMobileConnected = false,
            ),
        )
        // OUT_OF_SERVICE clears label even if cached TelephonyDisplayInfo or TelephonyManager types remain non-unknown
        assertEquals(
            "",
            com.example.data.resolveMobileNetworkType(
                serviceStateSnapshot = com.example.data.CellularServiceStateSnapshot(
                    registrationStatus = com.example.data.CellularRegistrationStatus.OUT_OF_SERVICE,
                    hasWwanRegistrationInfo = true,
                ),
                displayNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_LTE,
                displayOverrideNetworkType = 3,
                tmDataNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_LTE,
                tmVoiceNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_HSPA,
                cmMobileConnected = false,
            ),
        )

        // 2. End-to-end SystemStatusMonitor + LauncherScreen with TelephonyManager shadow
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(context).grantPermissions(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ACCESS_NETWORK_STATE,
        )
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as android.telephony.TelephonyManager
        val shadowTm = Shadows.shadowOf(tm)
        shadowTm.setDataState(android.telephony.TelephonyManager.DATA_DISCONNECTED)
        shadowTm.setDataNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_UNKNOWN)
        shadowTm.setVoiceNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_HSPA)
        shadowTm.setServiceState(
            android.telephony.ServiceState().apply {
                state = android.telephony.ServiceState.STATE_IN_SERVICE
            },
        )

        val monitor = SystemStatusMonitor(context = context)
        monitor.start()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals("3G", monitor.status.value.networkType)
        assertEquals("3G", monitor.streams.cellular.value.networkType)

        val viewModel = LauncherViewModel(repository = FakeAppsRepository(apps = emptyList()))
        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    statusStreams = monitor.streams,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        // Registered with mobile data disconnected -> shows "3G" and percentage on home screen
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("3G")
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertIsDisplayed()
        val initialIconBounds = composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val initialIndicatorBounds = composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val initialWifiIconTop = composeRule.onNodeWithTag("wifi_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top

        // Transition to OUT_OF_SERVICE -> text becomes empty without dash, percentage is hidden, rest of layout stays intact
        shadowTm.setServiceState(
            android.telephony.ServiceState().apply {
                state = android.telephony.ServiceState.STATE_OUT_OF_SERVICE
            },
        )
        monitor.refreshNow()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        assertEquals("", monitor.status.value.networkType)
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("")
        assertEquals(0, composeRule.onAllNodesWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("—", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(initialIconBounds, composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot)
        assertEquals(initialIndicatorBounds, composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot)
        assertEquals(initialWifiIconTop, composeRule.onNodeWithTag("wifi_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top, 1.0f)

        monitor.stop()
    }

    @Test
    fun `manifest includes connectivity and optional phone state permissions without FINE location`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val permissions = packageInfo.requestedPermissions?.toList().orEmpty()
        assertTrue(Manifest.permission.ACCESS_NETWORK_STATE in permissions)
        assertTrue(Manifest.permission.ACCESS_WIFI_STATE in permissions)
        assertTrue(Manifest.permission.READ_PHONE_STATE in permissions)
        assertTrue(Manifest.permission.ACCESS_FINE_LOCATION !in permissions)
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `8 home apps remain unclipped without star in rail, opening bucket shows apps, and scrim returns to home favorites`() {
        val favoriteApps = listOf(
            InstalledApp("MultiTimer", "com.timer", "Main"),
            InstalledApp("monobank", "com.mono", "Main"),
            InstalledApp("Music Player", "com.music", "Main"),
            InstalledApp("ReadEra", "com.readera", "Main"),
            InstalledApp("Viber", "com.viber", "Main"),
            InstalledApp("WhatsApp", "com.whatsapp", "Main"),
            InstalledApp("Настройки", "com.settings", "Main"),
            InstalledApp("Камера", "com.camera", "Main"),
        )
        val extraLetterApps = (1..7).map { idx ->
            InstalledApp("Zebra $idx", "com.zebra$idx", "Main")
        }
        val allApps = favoriteApps + extraLetterApps
        val fakeRepo = FakeAppsRepository(
            apps = allApps,
            initialHomeKeys = favoriteApps.map { it.componentKey },
        )
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme(fontOption = com.example.data.LauncherFontOption.JETBRAINS_MONO) {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        val symbols = viewModel.uiState.value.indexData.railSymbols
        assertTrue('☆' !in symbols)
        assertTrue('☆' !in viewModel.uiState.value.indexData.buckets.keys)
        assertEquals('К', symbols.first())

        composeRule.onNodeWithTag("niagara_popup_heading").assertDoesNotExist()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()

        val density = ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density
        val listBounds = composeRule.onNodeWithTag("home_app_list").fetchSemanticsNode().boundsInRoot
        for (app in favoriteApps) {
            val rowBounds = composeRule.onNodeWithTag("home_item_${app.packageName}").fetchSemanticsNode().boundsInRoot
            assertTrue("${app.label} top clipped", rowBounds.top >= listBounds.top - 0.5f)
            assertTrue("${app.label} bottom clipped", rowBounds.bottom <= listBounds.bottom + 0.5f)
            assertEquals(48f * density, rowBounds.height, 2f * density)
        }

        // Opening 'Z' bucket shows all 7 Zebra apps without 320dp clipping, then tapping scrim returns to home favorites
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(centerX, bottom - 4f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("popup_app_com.zebra1").assertIsDisplayed()
        composeRule.onNodeWithTag("popup_app_com.zebra7").assertIsDisplayed()

        composeRule.onNodeWithTag("popup_dismiss_scrim").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
        composeRule.onNodeWithTag("niagara_popup_heading").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
    }

    @Test
    fun `DefaultFontSettingsRepository persists alphabet text size and touch width across restarts and resets independently`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = com.example.data.DefaultFontSettingsRepository(context)
        repo1.selectFont(com.example.data.LauncherFontOption.JETBRAINS_MONO)
        repo1.updateAlphabetSettings(textSizeSp = 19f, touchWidthDp = 68f)

        val repo2 = com.example.data.DefaultFontSettingsRepository(context)
        val restored = repo2.settings.first()
        assertEquals(19f, restored.alphabetTextSizeSp, 0.05f)
        assertEquals(68f, restored.alphabetTouchWidthDp, 0.05f)
        assertEquals(com.example.data.LauncherFontOption.JETBRAINS_MONO, restored.fontOption)

        repo2.updateAlphabetSettings(textSizeSp = 50f, touchWidthDp = 4f)
        val clamped = repo2.settings.first()
        assertEquals(com.example.data.MAX_ALPHABET_TEXT_SIZE_SP, clamped.alphabetTextSizeSp, 0.01f)
        assertEquals(com.example.data.MIN_ALPHABET_TOUCH_WIDTH_DP, clamped.alphabetTouchWidthDp, 0.01f)

        repo2.resetAlphabetSettings()
        val afterReset = repo2.settings.first()
        assertEquals(com.example.data.DEFAULT_ALPHABET_TEXT_SIZE_SP, afterReset.alphabetTextSizeSp, 0.01f)
        assertEquals(com.example.data.DEFAULT_ALPHABET_TOUCH_WIDTH_DP, afterReset.alphabetTouchWidthDp, 0.01f)
        assertEquals(com.example.data.LauncherFontOption.JETBRAINS_MONO, afterReset.fontOption)

        repo2.resetToDefault()
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `font dialog alphabet section updates letter size and touch width live without bounce and resets defaults`() {
        val sampleApps = listOf(
            InstalledApp("Alpha", "com.alpha", "Main"),
            InstalledApp("Beta", "com.beta", "Main"),
            InstalledApp("Gamma", "com.gamma", "Main"),
            InstalledApp("Zebra", "com.zebra", "Main"),
        )
        val fakeAppsRepo = FakeAppsRepository(
            apps = sampleApps,
            initialHomeKeys = listOf(sampleApps.first().componentKey),
        )
        val fakeFontRepo = FakeFontSettingsRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            fontSettingsRepository = fakeFontRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectFont = viewModel::onSelectFont,
                    onUpdateFontColor = viewModel::onUpdateFontColor,
                    onUpdateFontColorChange = viewModel::onUpdateFontColorChange,
                    onResetFontSettings = viewModel::onResetFontSettings,
                    onUpdateAlphabetSettingsChange = viewModel::onUpdateAlphabetSettingsChange,
                    onResetAlphabetSettings = viewModel::onResetAlphabetSettings,
                )
            }
        }
        composeRule.waitForIdle()

        val density = ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density
        val defaultRailBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        assertEquals(
            com.example.data.DEFAULT_ALPHABET_TOUCH_WIDTH_DP * density,
            defaultRailBounds.width,
            1.5f * density,
        )

        // Open Alphabet Settings dialog via Settings Hub and check Alphabet section defaults
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_alphabet").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("alphabet_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("alphabet_settings_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("alphabet_letter_size_value").assertTextEquals("13 sp")
        composeRule.onNodeWithTag("alphabet_touch_width_value").assertTextEquals("38 dp")
        composeRule.onNodeWithTag("alphabet_reset_button").performScrollTo().assertIsNotEnabled()

        // Hold sliders 500ms and drag smoothly (with slight vertical drift inside verticalScroll)
        composeRule.onNodeWithTag("alphabet_letter_size_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.25f, centerY))
            advanceEventTime(500L)
            moveBy(Offset(width * 0.55f, 12f))
            up()
        }
        composeRule.onNodeWithTag("alphabet_touch_width_slider").performScrollTo().performTouchInput {
            down(Offset(width * 0.0f + 4f, centerY))
            advanceEventTime(500L)
            moveBy(Offset(width * 0.85f, -10f))
            up()
        }
        composeRule.waitForIdle()

        val editedSettings = viewModel.uiState.value.fontSettings
        assertTrue("Expected letter size > 17sp, got ${editedSettings.alphabetTextSizeSp}", editedSettings.alphabetTextSizeSp > 17f)
        assertTrue("Expected touch width > 65dp, got ${editedSettings.alphabetTouchWidthDp}", editedSettings.alphabetTouchWidthDp > 65f)
        composeRule.onNodeWithTag("alphabet_reset_button").performScrollTo().assertIsEnabled()

        // Close dialog and hub, confirm live rail expanded strictly leftward (right edge unchanged)
        composeRule.onNodeWithTag("alphabet_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_close").performClick()
        composeRule.waitForIdle()
        val wideRailBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        assertEquals(defaultRailBounds.right, wideRailBounds.right, 1.5f * density)
        assertTrue("Expected rail left edge to expand leftward", wideRailBounds.left < defaultRailBounds.left - 25f * density)

        // Re-open Alphabet dialog via Settings Hub and Reset Alphabet -> restores 13 sp / 38 dp
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_alphabet").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("alphabet_reset_button").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.DEFAULT_ALPHABET_TEXT_SIZE_SP, viewModel.uiState.value.fontSettings.alphabetTextSizeSp, 0.05f)
        assertEquals(com.example.data.DEFAULT_ALPHABET_TOUCH_WIDTH_DP, viewModel.uiState.value.fontSettings.alphabetTouchWidthDp, 0.05f)
        composeRule.onNodeWithTag("alphabet_letter_size_value").assertTextEquals("13 sp")
        composeRule.onNodeWithTag("alphabet_touch_width_value").assertTextEquals("38 dp")
        composeRule.onNodeWithTag("alphabet_reset_button").assertIsNotEnabled()
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `extended 80dp alphabet touch zone triggers on empty space, yields to overlapping home apps, and fits dense 22sp rail safely`() {
        val longHomeApp = InstalledApp(
            label = "VeryLongAppName_" + "W".repeat(520),
            packageName = "com.long.home.app",
            activityName = "Main",
        )
        val denseApps = listOf(longHomeApp) + ('A'..'Z').map { letter ->
            InstalledApp("${letter}pp", "com.dense.${letter.lowercaseChar()}", "Main")
        }
        val fakeAppsRepo = FakeAppsRepository(
            apps = denseApps,
            initialHomeKeys = listOf(longHomeApp.componentKey),
        )
        val fakeFontRepo = FakeFontSettingsRepository().apply {
            runBlocking { selectFont(com.example.data.LauncherFontOption.ROBOTO) }
        }
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            fontSettingsRepository = fakeFontRepo,
        )

        composeRule.setContent {
            VoidHomeTheme(fontOption = com.example.data.LauncherFontOption.ROBOTO) {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onUpdateAlphabetSettingsChange = viewModel::onUpdateAlphabetSettingsChange,
                    onResetAlphabetSettings = viewModel::onResetAlphabetSettings,
                )
            }
        }
        composeRule.waitForIdle()

        viewModel.onUpdateAlphabetSettingsChange(
            textSizeSp = com.example.data.MAX_ALPHABET_TEXT_SIZE_SP,
            touchWidthDp = com.example.data.MAX_ALPHABET_TOUCH_WIDTH_DP,
            persistNow = true,
        )
        composeRule.waitForIdle()

        val density = ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density
        val symbols = viewModel.uiState.value.indexData.railSymbols
        assertTrue('☆' !in symbols)
        assertEquals('A', symbols.first())

        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val ringBounds = composeRule.onNodeWithTag("battery_ring").fetchSemanticsNode().boundsInRoot
        val searchBounds = composeRule.onNodeWithTag("search_bar_container").fetchSemanticsNode().boundsInRoot
        val homeItemBounds = composeRule.onNodeWithTag("home_item_${longHomeApp.packageName}").fetchSemanticsNode().boundsInRoot

        assertEquals(80f * density, railBounds.width, 2f * density)
        assertTrue("Dense 22sp rail must not overflow above top cluster", railBounds.top >= ringBounds.bottom - 1f)
        assertTrue("Dense 22sp rail must not overlap bottom bar", railBounds.bottom <= searchBounds.top + 1f)

        // Tap OUTSIDE the 80dp touch zone (left of railBounds.left, in empty space) -> does not open bucket popup
        val emptySpaceBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot
        val outsideXInEmptySpace = (railBounds.left - 24f * density) - emptySpaceBounds.left
        val topEmptyYInEmptySpace = (railBounds.top + 16f * density) - emptySpaceBounds.top
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            click(Offset(outsideXInEmptySpace, topEmptyYInEmptySpace))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()

        // Tap INSIDE left extended edge of 80dp touch zone on empty space (above single bottom home app) -> opens bucket popup
        val extendedLeftX = 6f * density
        val safeExtendedY = (homeItemBounds.top - railBounds.top) * 0.5f
        assertTrue("Expected empty area above home row for test coordinate", safeExtendedY > 12f * density)
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(extendedLeftX, safeExtendedY))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        // Return to home favorites via dismiss scrim
        composeRule.onNodeWithTag("popup_dismiss_scrim").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()

        // Tapping the home row near its right edge (which falls inside the 80dp extended zone!) launches the app, not alphabet rail
        assertTrue(
            "Expected home item right edge (${homeItemBounds.right / density}dp, left=${homeItemBounds.left / density}dp) to overlap 80dp extended zone (${railBounds.left / density}dp..${railBounds.right / density}dp)",
            homeItemBounds.right > railBounds.left,
        )
        val overlapLocalX = ((maxOf(homeItemBounds.left, railBounds.left) + homeItemBounds.right) * 0.5f) - homeItemBounds.left
        composeRule.onNodeWithTag("home_item_${longHomeApp.packageName}").performTouchInput {
            click(Offset(overlapLocalX, centerY))
        }
        composeRule.waitForIdle()
        assertEquals(longHomeApp.packageName, fakeAppsRepo.lastLaunchedPackage)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()

        // Long-pressing overlapping portion of home row opens app actions menu instead of scrubbing alphabet
        composeRule.onNodeWithTag("home_item_${longHomeApp.packageName}").performTouchInput {
            longClick(Offset(overlapLocalX, centerY))
        }
        composeRule.waitForIdle()
        assertEquals(longHomeApp.componentKey, viewModel.uiState.value.selectedAppForMenu?.componentKey)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
    }

    @Test
    fun `wifiPercentFromRssi maps RSSI linearly between -100 and -50 dBm without 25 percent steps`() {
        assertEquals(0, com.example.data.wifiPercentFromRssi(-127))
        assertEquals(0, com.example.data.wifiPercentFromRssi(-105))
        assertEquals(0, com.example.data.wifiPercentFromRssi(-100))
        assertEquals(20, com.example.data.wifiPercentFromRssi(-90))
        assertEquals(50, com.example.data.wifiPercentFromRssi(-75))
        assertEquals(74, com.example.data.wifiPercentFromRssi(-63))
        assertEquals(90, com.example.data.wifiPercentFromRssi(-55))
        assertEquals(100, com.example.data.wifiPercentFromRssi(-50))
        assertEquals(100, com.example.data.wifiPercentFromRssi(-35))
    }

    @Test
    fun `DeviceStatusStreams pauses emissions while scrubbing and flushes latest updates on release`() {
        val initial = sampleStatus().copy(wifiPercent = 40, batteryPercent = 50)
        val streams = com.example.data.DeviceStatusStreams(initial = initial, initialIsScreenOn = true)
        var endedCount = 0
        streams.onScrubbingEnded = { endedCount += 1 }

        streams.setScrubbing(true)
        assertTrue(streams.isScrubbing.value)

        // Updates during scrubbing are buffered rather than emitted immediately
        streams.update(initial.copy(wifiPercent = 66, batteryPercent = 51))
        streams.update(initial.copy(wifiPercent = 78, batteryPercent = 52))
        streams.updateScreenOn(false)
        assertEquals(40, streams.wifi.value.percent)
        assertEquals(50, streams.battery.value.percent)
        assertEquals(true, streams.isScreenOn.value)
        assertEquals(0, endedCount)

        // Release flushes latest buffered status & screenOn immediately and invokes callback
        streams.setScrubbing(false)
        assertEquals(false, streams.isScrubbing.value)
        assertEquals(78, streams.wifi.value.percent)
        assertEquals(52, streams.battery.value.percent)
        assertEquals(false, streams.isScreenOn.value)
        assertEquals(1, endedCount)
    }

    @Test
    fun `SystemStatusMonitor polls every 500ms, handles instant Wi-Fi disconnect, and pauses during scrubbing`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_WIFI_STATE,
            Manifest.permission.ACCESS_NETWORK_STATE,
            Manifest.permission.CHANGE_WIFI_STATE,
        )
        val context: Context = app
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        wifiManager.setWifiEnabled(true)
        assertTrue("Expected ShadowWifiManager.isWifiEnabled == true", wifiManager.isWifiEnabled)

        @Suppress("DEPRECATION")
        val wifiInfo = wifiManager.connectionInfo
        val shadowWifiInfo = Shadows.shadowOf(wifiInfo)
        shadowWifiInfo.setNetworkId(7)
        shadowWifiInfo.setRssi(-75) // 50%

        var rxBytes = 1_000L
        var txBytes = 500L
        var readCalls = 0
        val monitor = SystemStatusMonitor(
            context = context,
            readMobileBytes = {
                readCalls += 1
                rxBytes to txBytes
            },
        )

        monitor.start()
        monitor.startTrafficPolling()
        assertEquals(true, monitor.status.value.isWifiConnected)
        assertEquals(50, monitor.status.value.wifiPercent)
        assertEquals(50, monitor.streams.wifi.value.percent)
        assertEquals(1, readCalls)

        // RSSI change updates continuously on 500ms poll tick (every second tick samples mobile bytes)
        shadowWifiInfo.setRssi(-63) // 74%
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(500L, TimeUnit.MILLISECONDS)
        assertEquals(74, monitor.status.value.wifiPercent)
        assertEquals(74, monitor.streams.wifi.value.percent)
        assertEquals(1, readCalls)

        // Next 500ms tick (1000ms total) samples mobile bytes too
        rxBytes += 200L
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(500L, TimeUnit.MILLISECONDS)
        assertEquals(2, readCalls)
        assertEquals(true, monitor.status.value.isMobileDataActive)

        // While scrubbing is active, polling skips and stream emissions stay paused
        monitor.streams.setScrubbing(true)
        shadowWifiInfo.setRssi(-55) // 90%
        rxBytes += 200L
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(1_500L, TimeUnit.MILLISECONDS)
        assertEquals(2, readCalls)
        assertEquals(74, monitor.streams.wifi.value.percent)

        // Ending scrubbing resumes polling and publishes latest Wi-Fi immediately
        monitor.streams.setScrubbing(false)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(90, monitor.status.value.wifiPercent)
        assertEquals(90, monitor.streams.wifi.value.percent)
        assertEquals(3, readCalls)

        // NETWORK_STATE_CHANGED_ACTION with DISCONNECTED resets Wi-Fi immediately even if networkId isn't -1 yet
        @Suppress("DEPRECATION")
        val disconnectedInfo = org.robolectric.shadows.ShadowNetworkInfo.newInstance(
            android.net.NetworkInfo.DetailedState.DISCONNECTED,
            android.net.ConnectivityManager.TYPE_WIFI,
            0,
            true,
            false,
        )
        val netDisconnectIntent = Intent(WifiManager.NETWORK_STATE_CHANGED_ACTION).apply {
            @Suppress("DEPRECATION")
            putExtra(WifiManager.EXTRA_NETWORK_INFO, disconnectedInfo)
        }
        context.sendBroadcast(netDisconnectIntent)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(false, monitor.status.value.isWifiConnected)
        assertEquals(0, monitor.status.value.wifiPercent)
        assertEquals(false, monitor.streams.wifi.value.isConnected)

        // Reconnect via RSSI broadcast, then WIFI_STATE_DISABLED disconnects immediately
        context.sendBroadcast(
            Intent(WifiManager.RSSI_CHANGED_ACTION).apply {
                putExtra(WifiManager.EXTRA_NEW_RSSI, -50)
            },
        )
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(true, monitor.status.value.isWifiConnected)
        assertEquals(100, monitor.status.value.wifiPercent)

        context.sendBroadcast(
            Intent(WifiManager.WIFI_STATE_CHANGED_ACTION).apply {
                putExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_DISABLED)
            },
        )
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(false, monitor.status.value.isWifiConnected)
        assertEquals(0, monitor.status.value.wifiPercent)

        monitor.stop()
    }

    @Test
    fun `alphabet rail scrubbing sets isScrubbing during drag, switches buckets smoothly, and flushes buffered status on release`() {
        val apps = listOf(
            InstalledApp("Алиса", "com.alice", "Main"),
            InstalledApp("Браузер", "com.browser", "Main"),
            InstalledApp("Заметки", "com.notes", "Main"),
        )
        val fakeRepo = FakeAppsRepository(
            apps = apps,
            initialHomeKeys = listOf("com.alice/Main"),
        )
        val viewModel = LauncherViewModel(fakeRepo)
        val streams = com.example.data.DeviceStatusStreams(
            initial = sampleStatus().copy(wifiPercent = 50, isWifiConnected = true),
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    statusStreams = streams,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("50%").assertIsDisplayed()

        // Press down on the alphabet rail -> scrubbing begins immediately and pauses stream updates
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            down(Offset(centerX, centerY))
        }
        composeRule.waitForIdle()
        assertTrue("Expected isScrubbing=true while finger is on alphabet rail", streams.isScrubbing.value)

        // Incoming status update during scrub is deferred until finger lifts
        streams.update(sampleStatus().copy(wifiPercent = 82, isWifiConnected = true))
        composeRule.waitForIdle()
        assertEquals(50, streams.wifi.value.percent)
        composeRule.onNodeWithText("50%").assertIsDisplayed()

        // Drag to bottom letter ('З') -> switches popup bucket cleanly
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            moveTo(Offset(centerX, bottom - 4f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("popup_app_com.notes").assertIsDisplayed()
        composeRule.onNodeWithTag("niagara_active_badge").assertExists()

        // Release finger -> scrubbing ends and buffered 82% Wi-Fi status flushes immediately
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            up()
        }
        composeRule.waitForIdle()
        assertEquals(false, streams.isScrubbing.value)
        assertEquals(82, streams.wifi.value.percent)
        composeRule.onNodeWithText("82%").assertIsDisplayed()
    }

    @Test
    fun `settings button opens settings hub, hides empty donation row, returns from sub-dialogs, and preserves clock gesture`() {
        val apps = listOf(
            InstalledApp("Алиса", "com.alice", "Main"),
            InstalledApp("Браузер", "com.browser", "Main"),
        )
        val fakeRepo = FakeAppsRepository(
            apps = apps,
            initialHomeKeys = apps.map { it.componentKey },
        )
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectHomeIconStyle = viewModel::setHomeIconStyle,
                )
            }
        }
        composeRule.waitForIdle()

        val buttonNode = composeRule.onNodeWithContentDescription("Настройки Void Home")
        buttonNode.assertExists().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_button").assertExists().assertIsDisplayed()
        val buttonBounds = buttonNode.fetchSemanticsNode().boundsInRoot
        val weatherBounds = composeRule.onNodeWithTag("weather_block").fetchSemanticsNode().boundsInRoot
        val searchBounds = composeRule.onNodeWithTag("search_bar_container").fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val density = ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density
        assertEquals("Settings button width should be 48dp", 48f * density, buttonBounds.width, 1.5f * density)
        assertEquals("Settings button height should be 48dp", 48f * density, buttonBounds.height, 1.5f * density)
        assertEquals("Settings button should be vertically centered in bottom row", searchBounds.center.y, buttonBounds.center.y, 1.5f * density)
        assertEquals("Expected ~4dp gap after weather block", 4f * density, buttonBounds.left - weatherBounds.right, 1.5f * density)
        assertEquals("Expected ~4dp gap before search field", 4f * density, searchBounds.left - buttonBounds.right, 1.5f * density)
        assertTrue("Settings button must not touch alphabet rail", buttonBounds.top >= railBounds.bottom - 1f)
        assertTrue("Search field should stay >= 120dp", searchBounds.width >= 119f * density)

        // Single tap on settings button does nothing
        buttonNode.performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("settings_hub_dialog").fetchSemanticsNodes().size)

        // Long press opens Settings Hub
        buttonNode.performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_hub_title").assertTextEquals("Настройки Void Home")

        val langRow = composeRule.onNodeWithTag("settings_hub_row_language").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val fontRow = composeRule.onNodeWithTag("settings_hub_row_font").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val clockRow = composeRule.onNodeWithTag("settings_hub_row_clock").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val alphabetRow = composeRule.onNodeWithTag("settings_hub_row_alphabet").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val indRow = composeRule.onNodeWithTag("settings_hub_row_indicators").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val iconRow = composeRule.onNodeWithTag("settings_hub_row_icon_style").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(langRow.bottom <= fontRow.top)
        assertTrue(fontRow.bottom <= clockRow.top)
        assertTrue(clockRow.bottom <= alphabetRow.top)
        assertTrue(alphabetRow.bottom <= indRow.top)
        assertTrue(indRow.bottom <= iconRow.top)

        val wallRow = composeRule.onNodeWithTag("settings_hub_row_wallpaper").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val iconRowAfterScroll = composeRule.onNodeWithTag("settings_hub_row_icon_style").fetchSemanticsNode().boundsInRoot
        assertTrue(iconRowAfterScroll.bottom <= wallRow.top)

        val aboutRow = composeRule.onNodeWithTag("settings_hub_row_about").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val wallRowAfterScroll = composeRule.onNodeWithTag("settings_hub_row_wallpaper").fetchSemanticsNode().boundsInRoot
        assertTrue(wallRowAfterScroll.bottom <= aboutRow.top)
        assertEquals(0, composeRule.onAllNodesWithTag("settings_hub_row_support").fetchSemanticsNodes().size)

        // Open Font dialog from hub -> close -> back to hub
        composeRule.onNodeWithTag("settings_hub_row_font").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("font_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("font_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_dialog").assertIsDisplayed()

        // Open Clock dialog from hub -> close -> back to hub
        composeRule.onNodeWithTag("settings_hub_row_clock").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_dialog").assertIsDisplayed()

        // Open Alphabet dialog from hub -> close -> back to hub
        composeRule.onNodeWithTag("settings_hub_row_alphabet").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("alphabet_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("alphabet_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_dialog").assertIsDisplayed()

        // Open Indicators dialog from hub -> close -> back to hub
        composeRule.onNodeWithTag("settings_hub_row_indicators").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("indicator_colors_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("indicator_colors_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_dialog").assertIsDisplayed()

        // Open Icon Style dialog from hub -> select Monogram -> global style updates and returns to hub
        composeRule.onNodeWithTag("settings_hub_row_icon_style").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("icon_style_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("icon_style_option_monogram").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(HomeIconStyle.MONOGRAM, viewModel.uiState.value.homeIconStyle)
        composeRule.onNodeWithTag("settings_hub_dialog").assertIsDisplayed()

        // Open Wallpaper panel from hub -> close -> back to hub
        composeRule.onNodeWithTag("settings_hub_row_wallpaper").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallpaper_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_dialog").assertIsDisplayed()

        // Open About dialog from hub -> check name & version -> close -> back to hub
        composeRule.onNodeWithTag("settings_hub_row_about").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("about_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("about_app_name").assertTextEquals("Void Home")
        composeRule.onNodeWithTag("about_app_version").assertTextEquals("Версия ${BuildConfig.VERSION_NAME}")
        composeRule.onNodeWithTag("about_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_dialog").assertIsDisplayed()

        // Close hub via X
        composeRule.onNodeWithTag("settings_hub_close").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("settings_hub_dialog").fetchSemanticsNodes().size)

        // Long-press on clock opens the new "Часы" dialog (not Font dialog) and returns to home screen
        composeRule.onNodeWithTag("clock_text").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_dialog").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("font_dialog").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("clock_dialog_close").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("settings_hub_dialog").fetchSemanticsNodes().size)
    }

    @Config(qualifiers = "ru-w360dp-h780dp-xhdpi")
    @Test
    fun `clock long press opens Clock dialog, toggles 12h AM-PM without leading zero, seconds, date near clock, and resets`() {
        val sampleApps = listOf(
            InstalledApp("Camera", "com.camera.app", "Main"),
        )
        val fakeAppsRepo = FakeAppsRepository(
            apps = sampleApps,
            initialHomeKeys = listOf(sampleApps.first().componentKey),
        )
        val fakeClockRepo = FakeClockSettingsRepository()
        val fakeFontRepo = FakeFontSettingsRepository()
        val streams = com.example.data.DeviceStatusStreams(
            initial = sampleStatus().copy(
                timeText = "14:05",
                dateText = "ВС, 29 НОЯ",
                operatorName = "MTS",
                batteryPercent = 88,
            ),
        )
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            fontSettingsRepository = fakeFontRepo,
            clockSettingsRepository = fakeClockRepo,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    statusStreams = streams,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSetClock12Hour = viewModel::onSetClock12Hour,
                    onSetClockShowSeconds = viewModel::onSetClockShowSeconds,
                    onSetClockShowDateNearClock = viewModel::onSetClockShowDateNearClock,
                    onResetClockSettings = viewModel::onResetClockSettings,
                )
            }
        }
        composeRule.waitForIdle()

        val density = ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density
        val initialClockContainerBounds = composeRule.onNodeWithTag("clock_container").fetchSemanticsNode().boundsInRoot
        val initialOperatorBounds = composeRule.onNodeWithTag("operator_text").fetchSemanticsNode().boundsInRoot

        // Defaults match existing look: 24h time, no AM/PM, no seconds, no date near clock
        composeRule.onNodeWithText("14:05").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("clock_period").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("clock_seconds").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("clock_date").fetchSemanticsNodes().size)

        // Single tap on clock does nothing
        composeRule.onNodeWithTag("clock_text").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("clock_dialog").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("font_dialog").fetchSemanticsNodes().size)

        // Long press on clock opens "Часы" dialog and NOT "Шрифт"
        composeRule.onNodeWithTag("clock_text").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_dialog_title").assertTextEquals("Часы")
        composeRule.onNodeWithTag("clock_preview_card").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("font_dialog").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("12-часовой формат").assertIsDisplayed()
        composeRule.onNodeWithText("Секунды").assertIsDisplayed()
        composeRule.onNodeWithText("Дата рядом").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_reset_button").assertIsNotEnabled()

        // 1. Toggle 12-hour format: 14:05 -> "2:05" (no leading zero) + "PM"
        composeRule.onNodeWithTag("clock_switch_12h_row").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.uiState.value.clockSettings.is12Hour)
        composeRule.onNodeWithTag("clock_reset_button").assertIsEnabled()
        composeRule.onNodeWithTag("clock_preview_clock_digits", useUnmergedTree = true).assertTextEquals("2:05")
        composeRule.onNodeWithTag("clock_preview_clock_period", useUnmergedTree = true).assertTextEquals("PM")
        composeRule.onNodeWithTag("clock_digits", useUnmergedTree = true).assertTextEquals("2:05")
        composeRule.onNodeWithTag("clock_period", useUnmergedTree = true).assertTextEquals("PM")

        // Also check midnight "00:09" -> "12:09 AM" and morning "09:05" -> "9:05 AM"
        streams.update(sampleStatus().copy(timeText = "00:09", dateText = "ВС, 29 НОЯ"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_digits", useUnmergedTree = true).assertTextEquals("12:09")
        composeRule.onNodeWithTag("clock_period", useUnmergedTree = true).assertTextEquals("AM")
        streams.update(sampleStatus().copy(timeText = "09:05", dateText = "ВС, 29 НОЯ"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_digits", useUnmergedTree = true).assertTextEquals("9:05")
        composeRule.onNodeWithTag("clock_period", useUnmergedTree = true).assertTextEquals("AM")
        streams.update(sampleStatus().copy(timeText = "23:58", dateText = "ВС, 29 НОЯ"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_digits", useUnmergedTree = true).assertTextEquals("11:58")
        composeRule.onNodeWithTag("clock_period", useUnmergedTree = true).assertTextEquals("PM")

        // 2. Toggle Date near clock ON (while Seconds is OFF) -> vertically centered next to clock
        composeRule.onNodeWithTag("clock_switch_date_row").performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.uiState.value.clockSettings.showDateNearClock)
        composeRule.onNodeWithTag("clock_date", useUnmergedTree = true).assertTextEquals("ВС, 29 НОЯ")
        assertEquals(0, composeRule.onAllNodesWithTag("clock_seconds", useUnmergedTree = true).fetchSemanticsNodes().size)
        val clockRowWithDateOnly = composeRule.onNodeWithTag("clock_text").fetchSemanticsNode().boundsInRoot
        val dateOnlyBounds = composeRule.onNodeWithTag("clock_date", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(
            "Single active extra (date) should be vertically centered next to clock",
            clockRowWithDateOnly.center.y,
            dateOnlyBounds.center.y,
            2.5f * density,
        )

        // 3. Turn Date OFF and Seconds ON -> seconds vertically centered next to clock
        composeRule.onNodeWithTag("clock_switch_date_row").performClick()
        composeRule.onNodeWithTag("clock_switch_seconds_row").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("clock_date", useUnmergedTree = true).fetchSemanticsNodes().size)
        val clockRowWithSecOnly = composeRule.onNodeWithTag("clock_text").fetchSemanticsNode().boundsInRoot
        val secOnlyBounds = composeRule.onNodeWithTag("clock_seconds", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(
            "Single active extra (seconds) should be vertically centered next to clock",
            clockRowWithSecOnly.center.y,
            secOnlyBounds.center.y,
            2.5f * density,
        )

        // 4. Turn Date back ON with Seconds ON + 12h ON -> Date on top, Seconds below, no ring or operator overlap
        composeRule.onNodeWithTag("clock_switch_date_row").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_dialog_close").performClick()
        composeRule.waitForIdle()

        val clockFullBounds = composeRule.onNodeWithTag("clock_text").fetchSemanticsNode().boundsInRoot
        val periodFullBounds = composeRule.onNodeWithTag("clock_period", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val dateStackedBounds = composeRule.onNodeWithTag("clock_date", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val secStackedBounds = composeRule.onNodeWithTag("clock_seconds", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val ringBounds = composeRule.onNodeWithTag("battery_ring").fetchSemanticsNode().boundsInRoot
        val operatorBounds = composeRule.onNodeWithTag("operator_text").fetchSemanticsNode().boundsInRoot

        assertTrue("Date must sit to the right of AM/PM", dateStackedBounds.left >= periodFullBounds.right)
        assertTrue("Seconds must sit to the right of AM/PM", secStackedBounds.left >= periodFullBounds.right)
        assertTrue("Date must sit above seconds", dateStackedBounds.bottom <= secStackedBounds.top + 1f)
        assertTrue(
            "Clock with extras (${clockFullBounds.right}) must not overlap battery ring (${ringBounds.left})",
            clockFullBounds.right <= ringBounds.left,
        )
        val clockContainerFullBounds = composeRule.onNodeWithTag("clock_container").fetchSemanticsNode().boundsInRoot
        assertEquals(
            "Operator position must not shift when clock extras are enabled",
            initialOperatorBounds.top,
            operatorBounds.top,
            1.5f * density,
        )
        assertEquals(
            "Clock container height must remain invariant at 58dp",
            58f * density,
            initialClockContainerBounds.height,
            1.5f * density,
        )
        assertEquals(
            "Clock container height and top must match default state",
            initialClockContainerBounds,
            clockContainerFullBounds,
        )

        // 5. Re-open Clock dialog and Reset -> restores all 3 defaults off
        composeRule.onNodeWithTag("clock_text").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_reset_button").performHoldClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.uiState.value.clockSettings.isDefault)
        composeRule.onNodeWithTag("clock_reset_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("clock_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("23:58").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("clock_period").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("clock_seconds").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("clock_date").fetchSemanticsNodes().size)
    }

    @Test
    fun `clock seconds ticker stops when screen off or paused, skips updates when off, and isolates recompositions`() {
        val sampleApps = listOf(InstalledApp("Camera", "com.camera.app", "Main"))
        val fakeAppsRepo = FakeAppsRepository(
            apps = sampleApps,
            initialHomeKeys = listOf(sampleApps.first().componentKey),
        )
        val fakeClockRepo = FakeClockSettingsRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            clockSettingsRepository = fakeClockRepo,
        )
        val streams = com.example.data.DeviceStatusStreams(
            initial = sampleStatus().copy(timeText = "14:25", dateText = "ВС, 29 НОЯ"),
            initialIsScreenOn = true,
        )

        val testLifecycleOwner = object : androidx.lifecycle.LifecycleOwner {
            val registry = androidx.lifecycle.LifecycleRegistry(this).apply {
                currentState = androidx.lifecycle.Lifecycle.State.RESUMED
            }
            override val lifecycle: androidx.lifecycle.Lifecycle get() = registry
        }

        var parentSlotRecomposeCount = 0

        composeRule.setContent {
            CompositionLocalProvider(androidx.lifecycle.compose.LocalLifecycleOwner provides testLifecycleOwner) {
                VoidHomeTheme {
                    val state by viewModel.uiState.collectAsState()
                    androidx.compose.foundation.layout.Column {
                        // Observe parent recompositions when LauncherScreen's inputs haven't changed
                        androidx.compose.runtime.key(state.clockSettings) {
                            SideEffect { parentSlotRecomposeCount += 1 }
                        }
                        LauncherScreen(
                            uiState = state,
                            statusStreams = streams,
                            onSearchQueryChange = viewModel::onSearchQueryChange,
                            onClearSearch = viewModel::clearSearch,
                            onLaunchApp = viewModel::launchApp,
                            onLaunchTopMatch = viewModel::launchTopMatch,
                            onAddToHomeScreen = viewModel::addToHomeScreen,
                            onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                            onOpenAppInfo = viewModel::openAppInfo,
                            onUninstallApp = viewModel::uninstallApp,
                            onSelectAppForMenu = viewModel::selectAppForMenu,
                            onDismissError = viewModel::dismissError,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // When showSeconds is OFF: zero seconds nodes and advancing virtual clock causes zero recompositions
        val baselineWhenOff = parentSlotRecomposeCount
        composeRule.mainClock.advanceTimeBy(3_500L)
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("clock_seconds", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(baselineWhenOff, parentSlotRecomposeCount)

        // Enable showSeconds ON while RESUMED and screenOn = true
        viewModel.onSetClockShowSeconds(true)
        composeRule.waitForIdle()
        val baselineWhenOn = parentSlotRecomposeCount

        fun currentSecondsText(): String =
            composeRule.onNodeWithTag("clock_seconds", useUnmergedTree = true)
                .fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
                .joinToString("") { it.text }

        val t0 = currentSecondsText()
        composeRule.mainClock.advanceTimeBy(1_200L)
        composeRule.waitForIdle()
        val t1 = currentSecondsText()
        assertTrue("Expected seconds to tick forward from $t0 when visible and screen on, got $t1", t1 != t0)
        // Parent/sibling composition count must stay untouched across ticks!
        assertEquals("Seconds ticks must not recompose parent/siblings", baselineWhenOn, parentSlotRecomposeCount)

        // Screen turns OFF -> ticks stop immediately
        streams.updateScreenOn(false)
        composeRule.waitForIdle()
        val frozenScreenOff = currentSecondsText()
        composeRule.mainClock.advanceTimeBy(3_500L)
        composeRule.waitForIdle()
        assertEquals("Seconds must stop updating when screen is off", frozenScreenOff, currentSecondsText())

        // Screen back ON -> resumes ticking; then lifecycle PAUSED (STARTED) -> stops ticking
        streams.updateScreenOn(true)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_200L)
        composeRule.waitForIdle()
        assertTrue("Seconds should resume ticking when screen turns back on", currentSecondsText() != frozenScreenOff)

        composeRule.runOnUiThread {
            testLifecycleOwner.registry.currentState = androidx.lifecycle.Lifecycle.State.STARTED
        }
        composeRule.waitForIdle()
        val frozenPaused = currentSecondsText()
        composeRule.mainClock.advanceTimeBy(3_500L)
        composeRule.waitForIdle()
        assertEquals("Seconds must stop updating when launcher is paused", frozenPaused, currentSecondsText())
    }

    @Test
    fun `DefaultClockSettingsRepository persists clock toggles in DataStore across instances`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = com.example.data.DefaultClockSettingsRepository(context)
        repo1.resetToDefault()
        assertEquals(com.example.data.ClockSettings(), repo1.settings.first())

        repo1.set12Hour(true)
        repo1.setShowSeconds(true)
        repo1.setShowDateNearClock(true)

        val repo2 = com.example.data.DefaultClockSettingsRepository(context)
        assertEquals(
            com.example.data.ClockSettings(
                is12Hour = true,
                showSeconds = true,
                showDateNearClock = true,
            ),
            repo2.settings.first(),
        )

        repo2.resetToDefault()
        assertEquals(com.example.data.ClockSettings(), repo1.settings.first())
    }

    @Test
    fun `indicators rework renames styles, places styles before palette and sliders below grids`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Полоса", context.getString(R.string.signal_style_classic))
        assertEquals("Спираль", context.getString(R.string.battery_style_vortex))
        assertEquals("Спираль", context.getString(R.string.signal_style_vortex))
        assertEquals("Индикаторы", context.getString(R.string.indicator_colors_dialog_title))
        assertEquals("Индикаторы", context.getString(R.string.settings_item_indicators))
        assertEquals("Сбросить шрифт", context.getString(R.string.font_reset))
        assertEquals("Сбросить алфавит", context.getString(R.string.alphabet_reset))
        assertEquals("Сбросить", context.getString(R.string.clock_reset))

        val viewModel = LauncherViewModel(
            repository = FakeAppsRepository(apps = emptyList()),
            indicatorColorRepository = FakeIndicatorColorRepository(),
        )
        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onUpdateCustomIndicatorColors = viewModel::onUpdateCustomIndicatorColors,
                    onResetIndicatorColors = viewModel::onResetIndicatorColors,
                    onSelectBatteryStyle = viewModel::onSelectBatteryStyle,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_indicators").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("indicator_colors_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("indicator_colors_dialog_title").assertTextEquals("Индикаторы")

        composeRule.onNodeWithTag("battery_preview_level_slider").performScrollTo()
        val batteryGridBottom = composeRule.onNodeWithTag("battery_style_grid").fetchSemanticsNode().boundsInRoot.bottom
        val batterySliderTop = composeRule.onNodeWithTag("battery_preview_level_slider").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Battery preview slider must be below battery grid", batterySliderTop >= batteryGridBottom - 1f)

        composeRule.onNodeWithTag("signal_style_section").performScrollTo()
        val batterySectionBottomAtSignal = composeRule.onNodeWithTag("battery_style_section").fetchSemanticsNode().boundsInRoot.bottom
        val signalSectionTopAtSignal = composeRule.onNodeWithTag("signal_style_section").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Expected signal section after battery section", signalSectionTopAtSignal >= batterySectionBottomAtSignal - 1f)

        composeRule.onNodeWithTag("wifi_preview_level_slider").performScrollTo()
        val wifiGridBottom = composeRule.onNodeWithTag("wifi_style_grid").fetchSemanticsNode().boundsInRoot.bottom
        val wifiSliderTop = composeRule.onNodeWithTag("wifi_preview_level_slider").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Wi-Fi preview slider must be below Wi-Fi grid", wifiSliderTop >= wifiGridBottom - 1f)

        composeRule.onNodeWithTag("mobile_preview_level_slider").performScrollTo()
        val mobileGridBottom = composeRule.onNodeWithTag("mobile_style_grid").fetchSemanticsNode().boundsInRoot.bottom
        val mobileSliderTop = composeRule.onNodeWithTag("mobile_preview_level_slider").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Mobile preview slider must be below mobile grid", mobileSliderTop >= mobileGridBottom - 1f)

        composeRule.onNodeWithTag("indicator_preview_card").performScrollTo()
        val signalSectionBottomAtPalette = composeRule.onNodeWithTag("signal_style_section").fetchSemanticsNode().boundsInRoot.bottom
        val paletteTopAtPalette = composeRule.onNodeWithTag("indicator_preview_card").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Expected palette section after signal section", paletteTopAtPalette >= signalSectionBottomAtPalette - 1f)

        composeRule.onNodeWithTag("indicator_reset_button").performScrollTo()
        val paletteTopAtReset = composeRule.onNodeWithTag("indicator_preview_card").fetchSemanticsNode().boundsInRoot.top
        val resetTopAtReset = composeRule.onNodeWithTag("indicator_reset_button").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Expected palette reset below palette preview card", resetTopAtReset > paletteTopAtReset)

        // Verify renamed styles appear in the grids
        composeRule.onNodeWithTag("battery_style_vortex").performScrollTo().assertTextContains("Спираль")
        composeRule.onNodeWithTag("wifi_style_classic").performScrollTo().assertTextContains("Полоса")
        composeRule.onNodeWithTag("wifi_style_vortex").performScrollTo().assertTextContains("Спираль")
        composeRule.onNodeWithTag("mobile_style_classic").performScrollTo().assertTextContains("Полоса")
        composeRule.onNodeWithTag("mobile_style_vortex").performScrollTo().assertTextContains("Спираль")
    }

    @Test
    fun `quick menus Заряд and Сеть и Wi-Fi open on long press, exclude palette and unrelated triggers, and save styles`() {
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = FakeAppsRepository(apps = emptyList()),
            indicatorColorRepository = fakeIndicatorRepo,
        )
        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus().copy(isMobileDataActive = true),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectBatteryStyle = viewModel::onSelectBatteryStyle,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                )
            }
        }
        composeRule.waitForIdle()

        // Single taps on battery and signal rows do nothing
        composeRule.onNodeWithTag("battery_ring").performClick()
        composeRule.onNodeWithTag("cellular_status_row").performClick()
        composeRule.onNodeWithTag("wifi_status_row").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("battery_quick_dialog").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("signal_quick_dialog").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("indicator_colors_dialog").fetchSemanticsNodes().size)

        // Long press on operator name and mobile data indicator do NOT open signal quick menu
        composeRule.onNodeWithTag("operator_text").performTouchInput { longClick() }
        composeRule.onNodeWithTag("mobile_data_indicator").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("signal_quick_dialog").fetchSemanticsNodes().size)

        // Long press battery opens "Заряд" quick menu (only battery grid + slider below grid, no palette/signal)
        composeRule.onNodeWithTag("battery_ring").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_quick_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("battery_quick_dialog_title").assertTextEquals("Заряд")
        assertEquals(0, composeRule.onAllNodesWithTag("indicator_preview_card").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("signal_style_section").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("battery_preview_level_slider").performScrollTo()
        val batGridBottom = composeRule.onNodeWithTag("battery_style_grid").fetchSemanticsNode().boundsInRoot.bottom
        val batSliderTop = composeRule.onNodeWithTag("battery_preview_level_slider").fetchSemanticsNode().boundsInRoot.top
        assertTrue(batSliderTop >= batGridBottom - 1f)
        composeRule.onNodeWithTag("battery_style_cube").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.BatteryIndicatorStyle.CUBE, viewModel.uiState.value.indicatorColorSettings.batteryStyle)
        composeRule.onNodeWithTag("battery_quick_dialog_close").performClick()
        composeRule.waitForIdle()

        // Long press cellular row opens "Сеть и Wi-Fi" quick menu (only Wi-Fi & Mobile grids + sliders below grids)
        composeRule.onNodeWithTag("cellular_status_row").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signal_quick_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("signal_quick_dialog_title").assertTextEquals("Сеть и Wi-Fi")
        assertEquals(0, composeRule.onAllNodesWithTag("battery_style_section").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("indicator_preview_card").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("wifi_preview_level_slider").performScrollTo()
        val wifiGridBottom = composeRule.onNodeWithTag("wifi_style_grid").fetchSemanticsNode().boundsInRoot.bottom
        val wifiSliderTop = composeRule.onNodeWithTag("wifi_preview_level_slider").fetchSemanticsNode().boundsInRoot.top
        assertTrue(wifiSliderTop >= wifiGridBottom - 1f)
        composeRule.onNodeWithTag("mobile_preview_level_slider").performScrollTo()
        val mobGridBottom = composeRule.onNodeWithTag("mobile_style_grid").fetchSemanticsNode().boundsInRoot.bottom
        val mobSliderTop = composeRule.onNodeWithTag("mobile_preview_level_slider").fetchSemanticsNode().boundsInRoot.top
        assertTrue(mobSliderTop >= mobGridBottom - 1f)

        composeRule.onNodeWithTag("wifi_style_vortex").performScrollTo().performHoldClick()
        composeRule.onNodeWithTag("mobile_style_moon").performScrollTo().performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.SignalIndicatorStyle.VORTEX, viewModel.uiState.value.indicatorColorSettings.wifiStyle)
        assertEquals(com.example.data.SignalIndicatorStyle.MOON, viewModel.uiState.value.indicatorColorSettings.mobileSignalStyle)
        composeRule.onNodeWithTag("signal_quick_dialog_close").performClick()
        composeRule.waitForIdle()

        // Long press Wi-Fi row opens the exact same "Сеть и Wi-Fi" quick menu
        composeRule.onNodeWithTag("wifi_status_row").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signal_quick_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("signal_quick_dialog_close").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `Font and Alphabet dialogs reset independently with explicit reset button labels and Clock shares repository`() {
        val fakeFontRepo = FakeFontSettingsRepository()
        val fakeClockRepo = FakeClockSettingsRepository()
        val viewModel = LauncherViewModel(
            repository = FakeAppsRepository(apps = emptyList()),
            fontSettingsRepository = fakeFontRepo,
            clockSettingsRepository = fakeClockRepo,
        )
        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectFont = viewModel::onSelectFont,
                    onUpdateFontColor = viewModel::onUpdateFontColor,
                    onUpdateFontColorChange = viewModel::onUpdateFontColorChange,
                    onSelectTextStyle = viewModel::onSelectTextStyle,
                    onUpdateTextStyleStrengthChange = viewModel::onUpdateTextStyleStrengthChange,
                    onResetFontSettings = viewModel::onResetFontSettings,
                    onUpdateAlphabetSettingsChange = viewModel::onUpdateAlphabetSettingsChange,
                    onResetAlphabetSettings = viewModel::onResetAlphabetSettings,
                    onSetClock12Hour = viewModel::onSetClock12Hour,
                    onSetClockShowSeconds = viewModel::onSetClockShowSeconds,
                    onSetClockShowDateNearClock = viewModel::onSetClockShowDateNearClock,
                    onResetClockSettings = viewModel::onResetClockSettings,
                )
            }
        }
        composeRule.waitForIdle()

        // Customize both font and alphabet
        viewModel.onSelectFont(com.example.data.LauncherFontOption.ROBOTO)
        viewModel.onUpdateAlphabetSettingsChange(textSizeSp = 18f, touchWidthDp = 64f, persistNow = true)
        composeRule.waitForIdle()

        // Open Font dialog from hub: no alphabet section, reset label is "Сбросить шрифт", resetting preserves alphabet
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_font").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("font_dialog").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("alphabet_settings_section").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("font_reset_button").performScrollTo().assertTextEquals("Сбросить шрифт").performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.LauncherFontOption.DEFAULT, viewModel.uiState.value.fontSettings.fontOption)
        assertEquals(18f, viewModel.uiState.value.fontSettings.alphabetTextSizeSp, 0.05f)
        assertEquals(64f, viewModel.uiState.value.fontSettings.alphabetTouchWidthDp, 0.05f)
        composeRule.onNodeWithTag("font_dialog_close").performClick()
        composeRule.waitForIdle()

        // Change font again, then open Alphabet dialog from hub: reset label is "Сбросить алфавит", resetting preserves font
        viewModel.onSelectFont(com.example.data.LauncherFontOption.INTER)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_alphabet").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("alphabet_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("alphabet_dialog_title").assertTextEquals("Алфавит")
        composeRule.onNodeWithTag("alphabet_reset_button").performScrollTo().assertTextEquals("Сбросить алфавит").performHoldClick()
        composeRule.waitForIdle()
        assertEquals(com.example.data.DEFAULT_ALPHABET_TEXT_SIZE_SP, viewModel.uiState.value.fontSettings.alphabetTextSizeSp, 0.05f)
        assertEquals(com.example.data.DEFAULT_ALPHABET_TOUCH_WIDTH_DP, viewModel.uiState.value.fontSettings.alphabetTouchWidthDp, 0.05f)
        assertEquals(com.example.data.LauncherFontOption.INTER, viewModel.uiState.value.fontSettings.fontOption)
        composeRule.onNodeWithTag("alphabet_dialog_close").performClick()
        composeRule.waitForIdle()

        // Open Clock from hub, toggle 12h, close, open Clock by long-pressing clock -> same state and "Сбросить" label
        composeRule.onNodeWithTag("settings_hub_row_clock").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_switch_12h_row").performClick()
        composeRule.onNodeWithTag("clock_reset_button").assertTextEquals("Сбросить")
        composeRule.waitForIdle()
        assertTrue(viewModel.uiState.value.clockSettings.is12Hour)
        composeRule.onNodeWithTag("clock_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_close").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clock_text").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_dialog").assertIsDisplayed()
        assertTrue(viewModel.uiState.value.clockSettings.is12Hour)
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `one-time gestures hint shows on fresh install, fits one line per row, persists dismissal, and never blocks afterwards`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = context.launcherDataStore
        dataStore.edit { it.clear() }

        val hintRepo1 = com.example.data.DefaultGesturesHintRepository(context)
        assertEquals(false, hintRepo1.isDismissed.first())

        val viewModel1 = LauncherViewModel(
            repository = FakeAppsRepository(apps = emptyList()),
            gesturesHintRepository = hintRepo1,
        )

        var activeViewModel by mutableStateOf(viewModel1)

        composeRule.setContent {
            VoidHomeTheme {
                val state by activeViewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = { activeViewModel.onSearchQueryChange(it) },
                    onClearSearch = { activeViewModel.clearSearch() },
                    onLaunchApp = { activeViewModel.launchApp(it) },
                    onLaunchTopMatch = { activeViewModel.launchTopMatch() },
                    onAddToHomeScreen = { activeViewModel.addToHomeScreen(it) },
                    onRemoveFromHomeScreen = { activeViewModel.removeFromHomeScreen(it) },
                    onOpenAppInfo = { activeViewModel.openAppInfo(it) },
                    onUninstallApp = { activeViewModel.uninstallApp(it) },
                    onSelectAppForMenu = { activeViewModel.selectAppForMenu(it) },
                    onDismissError = { activeViewModel.dismissError() },
                    onDismissGesturesHint = { activeViewModel.onDismissGesturesHint() },
                    onDismissBeerTip = { activeViewModel.onDismissBeerTip() },
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("gestures_hint_card").fetchSemanticsNodes().isNotEmpty()
        }

        val cardBounds = composeRule.onNodeWithTag("gestures_hint_card").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val minVerticalMarginPx = with(composeRule.density) { 12.dp.toPx() }
        assertTrue("Expected card to span most of screen width", cardBounds.width >= rootBounds.width * 0.85f)
        assertTrue("Expected top margin from top/status bar, got ${cardBounds.top}", cardBounds.top >= minVerticalMarginPx)
        assertTrue("Expected bottom margin within screen, got cardBottom=${cardBounds.bottom} rootBottom=${rootBounds.bottom}", cardBounds.bottom <= rootBounds.bottom - minVerticalMarginPx)
        assertTrue("Expected card height to wrap content instead of stretching/overflowing, got ${cardBounds.height}/${rootBounds.height}", cardBounds.height < rootBounds.height * 0.72f)
        composeRule.onNodeWithTag("gestures_hint_title").assertTextEquals("Жесты")

        val titleLayouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("gestures_hint_title", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(titleLayouts) }
        val titleStyle = titleLayouts.first().layoutInput.style
        assertTrue("Expected title fontSize >= 22sp, got ${titleStyle.fontSize}", titleStyle.fontSize.value >= 22f)
        assertEquals(com.example.ui.theme.PureWhite, titleStyle.color)

        val expectedLines = listOf(
            "Долгое нажатие на часы — меню часов",
            "Долгое нажатие на заряд — меню заряда",
            "Долгое нажатие на сеть и Wi-Fi — меню сети",
            "Долгое нажатие на шестерёнку — настройки",
            "Долгое нажатие на пустое место — обои",
        )
        var prevBottom: Float? = null
        val gapsDp = mutableListOf<Float>()
        expectedLines.forEachIndexed { idx, expected ->
            composeRule.onNodeWithText(expected).assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            composeRule.onNodeWithTag("gestures_hint_line_$idx", useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val lineLayout = layouts.first()
            val lineStyle = lineLayout.layoutInput.style
            assertTrue("Line $idx font must stay >= 11.5sp readable, got ${lineStyle.fontSize}", lineStyle.fontSize.value >= 11.5f)
            assertEquals("Line $idx ('$expected') must stay on 1 single line without word wrap", 1, lineLayout.lineCount)
            assertEquals("Line $idx must be pure white", com.example.ui.theme.PureWhite, lineStyle.color)
            assertTrue("Line $idx must not truncate/ellipsize", !lineLayout.hasVisualOverflow)
            val lineBounds = composeRule.onNodeWithTag("gestures_hint_line_$idx", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            if (prevBottom != null) {
                val gapDp = with(composeRule.density) { (lineBounds.top - prevBottom!!).toDp() }
                assertTrue("Expected uniform spacing >= 10dp between lines, got $gapDp", gapDp >= 10.dp)
                gapsDp += gapDp.value
            }
            prevBottom = lineBounds.bottom
        }
        assertTrue("Expected uniform gaps across lines: $gapsDp", (gapsDp.max() - gapsDp.min()) <= 2f)

        val confirmNode = composeRule.onNodeWithTag("gestures_hint_confirm_button")
        confirmNode.assertIsDisplayed().assertTextEquals("Понятно")
        val confirmBounds = confirmNode.fetchSemanticsNode().boundsInRoot
        val confirmHeightDp = with(composeRule.density) { confirmBounds.height.toDp() }
        assertTrue("Confirm button height must be >= 56dp, got $confirmHeightDp", confirmHeightDp >= 55.5.dp)
        assertTrue("Confirm button must stay completely inside card & screen", confirmBounds.bottom <= cardBounds.bottom && confirmBounds.bottom <= rootBounds.bottom - minVerticalMarginPx)
        confirmNode.performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gestures_hint_card").assertDoesNotExist()
        // Dismiss the new23 one-time beer tip overlay if shown after first-launch gestures hint
        if (composeRule.onAllNodesWithTag("beer_tip_confirm_button").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("beer_tip_confirm_button").performClick()
            composeRule.waitForIdle()
        }
        // Wait for DataStore persistence and verify across fresh repo & ViewModel ("restart")
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            runBlocking { com.example.data.DefaultGesturesHintRepository(context).isDismissed.first() }
        }

        val viewModel2 = LauncherViewModel(
            repository = FakeAppsRepository(apps = emptyList()),
            gesturesHintRepository = com.example.data.DefaultGesturesHintRepository(context),
        )
        composeRule.runOnIdle { activeViewModel = viewModel2 }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("gestures_hint_card").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("beer_tip_card").fetchSemanticsNodes().size)

        // Gestures work freely without any blocking after dismissal
        composeRule.onNodeWithTag("clock_text").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_dialog_close").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("battery_ring").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("battery_quick_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("battery_quick_dialog_close").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wifi_status_row").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signal_quick_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("signal_quick_dialog_close").performClick()
        composeRule.waitForIdle()

        dataStore.edit { it.clear() }
        Unit
    }

    @Test
    fun `cellular dbm to percent maps LTE WCDMA and GSM smoothly clamps bounds and falls back to bars`() {
        // LTE (-140.. -44 dBm)
        assertEquals(0, com.example.data.cellularPercentFromDbm(-140, com.example.data.CellularSignalTechnology.LTE))
        assertEquals(50, com.example.data.cellularPercentFromDbm(-92, com.example.data.CellularSignalTechnology.LTE))
        assertEquals(42, com.example.data.cellularPercentFromDbm(-100, com.example.data.CellularSignalTechnology.LTE))
        assertEquals(100, com.example.data.cellularPercentFromDbm(-44, com.example.data.CellularSignalTechnology.LTE))
        assertEquals(0, com.example.data.cellularPercentFromDbm(-160, com.example.data.CellularSignalTechnology.LTE))
        assertEquals(100, com.example.data.cellularPercentFromDbm(-20, com.example.data.CellularSignalTechnology.LTE))

        // WCDMA (-120.. -24 dBm)
        assertEquals(0, com.example.data.cellularPercentFromDbm(-120, com.example.data.CellularSignalTechnology.WCDMA))
        assertEquals(50, com.example.data.cellularPercentFromDbm(-72, com.example.data.CellularSignalTechnology.WCDMA))
        assertEquals(100, com.example.data.cellularPercentFromDbm(-24, com.example.data.CellularSignalTechnology.WCDMA))
        assertEquals(0, com.example.data.cellularPercentFromDbm(-140, com.example.data.CellularSignalTechnology.WCDMA))
        assertEquals(100, com.example.data.cellularPercentFromDbm(-10, com.example.data.CellularSignalTechnology.WCDMA))

        // GSM (-113.. -51 dBm)
        assertEquals(0, com.example.data.cellularPercentFromDbm(-113, com.example.data.CellularSignalTechnology.GSM))
        assertEquals(50, com.example.data.cellularPercentFromDbm(-82, com.example.data.CellularSignalTechnology.GSM))
        assertEquals(100, com.example.data.cellularPercentFromDbm(-51, com.example.data.CellularSignalTechnology.GSM))
        assertEquals(0, com.example.data.cellularPercentFromDbm(-130, com.example.data.CellularSignalTechnology.GSM))
        assertEquals(100, com.example.data.cellularPercentFromDbm(-30, com.example.data.CellularSignalTechnology.GSM))

        // Unavailable dBm values return null
        assertEquals(null, com.example.data.cellularPercentFromDbm(Int.MAX_VALUE, com.example.data.CellularSignalTechnology.LTE))
        assertEquals(null, com.example.data.cellularPercentFromDbm(Int.MIN_VALUE, com.example.data.CellularSignalTechnology.WCDMA))
        assertEquals(null, com.example.data.cellularPercentFromDbm(0, com.example.data.CellularSignalTechnology.GSM))

        // Preferred radio technology selection + fallback to bars * 25
        val candidates = listOf(
            com.example.data.CellularDbmCandidate(com.example.data.CellularSignalTechnology.GSM, -60),
            com.example.data.CellularDbmCandidate(com.example.data.CellularSignalTechnology.LTE, -100),
        )
        assertEquals(
            42,
            com.example.data.resolveCellularSignalPercent(
                candidates = candidates,
                bars = 2,
                preferredTechnology = com.example.data.CellularSignalTechnology.LTE,
            ),
        )
        assertEquals(
            85,
            com.example.data.resolveCellularSignalPercent(
                candidates = candidates,
                bars = 2,
                preferredTechnology = com.example.data.CellularSignalTechnology.GSM,
            ),
        )
        listOf(0 to 0, 1 to 25, 2 to 50, 3 to 75, 4 to 100).forEach { (bars, expected) ->
            assertEquals(
                expected,
                com.example.data.resolveCellularSignalPercent(
                    candidates = listOf(
                        com.example.data.CellularDbmCandidate(com.example.data.CellularSignalTechnology.LTE, Int.MAX_VALUE),
                    ),
                    bars = bars,
                ),
            )
            assertEquals(expected, com.example.data.extractCellularSignalPercent(null, bars))
        }
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `home mobile row renders smooth percentage with constant Wi-Fi label color preview sync and DIGITS exception`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )
        val statusFlow = MutableStateFlow(
            sampleStatus().copy(
                cellularBars = 2,
                cellularPercent = 42,
                networkType = "4G+",
                wifiPercent = 78,
                isWifiConnected = true,
            ),
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                )
            }
        }
        composeRule.waitForIdle()

        // Smooth percentage renders exact dBm value ("42%") instead of 25-step ("50%"), matching Wi-Fi percentage label font size and constant text color
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertTextEquals("42%")
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("4G+")

        val wifiLabelLayout = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(wifiLabelLayout) }
        val expectedConstantColor = wifiLabelLayout.first().layoutInput.style.color
        val cellPercentLayout = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(cellPercentLayout) }
        assertEquals(wifiLabelLayout.first().layoutInput.style.fontSize, cellPercentLayout.first().layoutInput.style.fontSize)
        assertEquals(expectedConstantColor, cellPercentLayout.first().layoutInput.style.color)
        assertEquals(PureWhite, cellPercentLayout.first().layoutInput.style.color)

        // Palette change does NOT recolor the mobile percentage label (matches Wi-Fi percentage label)
        viewModel.onSelectIndicatorPreset(com.example.data.IndicatorPalettePreset.NEON)
        composeRule.waitForIdle()
        val neonLayout = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(neonLayout) }
        assertEquals(expectedConstantColor, neonLayout.first().layoutInput.style.color)

        // Moving preview slider updates home mobile percentage value live while keeping Wi-Fi label color
        composeRule.onNodeWithTag("cellular_status_row").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mobile_preview_level_value").performScrollTo().assertTextEquals("42%")
        composeRule.onNodeWithTag("mobile_preview_level_slider").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(63f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertTextEquals("63%")
        val previewLayout = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(previewLayout) }
        assertEquals(expectedConstantColor, previewLayout.first().layoutInput.style.color)
        composeRule.onNodeWithTag("signal_quick_dialog_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertTextEquals("42%")

        // DIGITS style keeps single percentage indicator (still level-colored) and does NOT render cellular_percent_text
        viewModel.onSelectMobileSignalStyle(com.example.data.SignalIndicatorStyle.DIGITS)
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).assertTextEquals("50%")

        // Switch back to CLASSIC and drop to OUT_OF_SERVICE -> hides both percentage label and network type text
        viewModel.onSelectMobileSignalStyle(com.example.data.SignalIndicatorStyle.CLASSIC)
        statusFlow.value = statusFlow.value.copy(cellularBars = 0, cellularPercent = 0, networkType = "")
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("")
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `mobile percentage label matches Wi-Fi percentage label color across 25 50 and 100 percent levels and styles`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )
        val statusFlow = MutableStateFlow(
            sampleStatus().copy(
                cellularBars = 1,
                cellularPercent = 25,
                networkType = "4G",
                wifiPercent = 25,
                isWifiConnected = true,
            ),
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                )
            }
        }
        composeRule.waitForIdle()

        val levels = listOf(25, 50, 100)
        val styles = listOf(
            com.example.data.SignalIndicatorStyle.CLASSIC,
            com.example.data.SignalIndicatorStyle.STEPS,
            com.example.data.SignalIndicatorStyle.HONEYCOMB,
        )
        val presets = listOf(
            com.example.data.IndicatorPalettePreset.CLASSIC,
            com.example.data.IndicatorPalettePreset.NEON,
            com.example.data.IndicatorPalettePreset.COOL,
        )

        presets.forEach { preset ->
            viewModel.onSelectIndicatorPreset(preset)
            styles.forEach { style ->
                viewModel.onSelectMobileSignalStyle(style)
                levels.forEach { percent ->
                    val bars = (percent / 25).coerceIn(1, 4)
                    statusFlow.value = statusFlow.value.copy(
                        cellularBars = bars,
                        cellularPercent = percent,
                        wifiPercent = percent,
                    )
                    composeRule.waitForIdle()

                    composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertTextEquals("$percent%")
                    composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true).assertTextEquals("$percent%")

                    val wifiLayout = mutableListOf<TextLayoutResult>()
                    composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true)
                        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(wifiLayout) }
                    val cellLayout = mutableListOf<TextLayoutResult>()
                    composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true)
                        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(cellLayout) }

                    assertEquals(
                        "Mobile percentage label must match Wi-Fi percentage label color at $percent% (${style.id}, ${preset.id})",
                        wifiLayout.first().layoutInput.style.color,
                        cellLayout.first().layoutInput.style.color,
                    )
                }
            }
        }
    }

    @Config(qualifiers = "ru-w240dp-h400dp-xhdpi")
    @Test
    fun `narrow screen mobile row keeps smooth percentage unclipped and shortens network type text last`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
        )
        viewModel.onSelectMobileSignalStyle(com.example.data.SignalIndicatorStyle.CLASSIC)
        viewModel.onSelectWifiStyle(com.example.data.SignalIndicatorStyle.CLASSIC)
        val statusFlow = MutableStateFlow(
            sampleStatus().copy(
                cellularBars = 4,
                cellularPercent = 88,
                networkType = "LTE+",
                wifiPercent = 90,
                isWifiConnected = true,
            ),
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                val status by statusFlow.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                )
            }
        }
        composeRule.waitForIdle()

        val rowBounds = composeRule.onNodeWithTag("cellular_status_row", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val iconBounds = composeRule.onNodeWithTag("cellular_leading_icon", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val barBounds = composeRule.onNodeWithTag("cellular_signal_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val wifiBarBounds = composeRule.onNodeWithTag("wifi_strength_bar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val wifiPercentBounds = composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val percentBounds = composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val operatorBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val plateBounds = composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val networkBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

        assertEquals(wifiBarBounds.width, barBounds.width, 1.5f)
        assertEquals(wifiBarBounds.height, barBounds.height, 1.5f)
        assertEquals(wifiPercentBounds.left, percentBounds.left, 1.5f)
        assertTrue(iconBounds.right < barBounds.left)
        assertTrue(barBounds.right < percentBounds.left)
        assertTrue(percentBounds.right <= rowBounds.right + 1.5f)
        assertEquals(operatorBounds.center.y, networkBounds.center.y, 2.0f)
        assertTrue(operatorBounds.right < plateBounds.left)
        assertTrue(plateBounds.right < networkBounds.left)
        assertTrue(networkBounds.right <= rowBounds.right + 1.5f)
        composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).assertTextEquals("88%")
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `network type sits in operator row aligned to percentage column, handles plate push and long operators, and keeps percentage columns aligned across mixed styles`() {
        val fakeAppsRepo = FakeAppsRepository(apps = emptyList())
        val fakeIndicatorRepo = FakeIndicatorColorRepository()
        val fakeFontRepo = FakeFontSettingsRepository()
        val viewModel = LauncherViewModel(
            repository = fakeAppsRepo,
            indicatorColorRepository = fakeIndicatorRepo,
            fontSettingsRepository = fakeFontRepo,
        )
        val statusFlow = MutableStateFlow(
            sampleStatus().copy(
                operatorName = "MTS",
                networkType = "4G+",
                cellularBars = 3,
                cellularPercent = 76,
                isMobileDataActive = false,
                wifiPercent = 91,
                isWifiConnected = true,
            ),
        )

        composeRule.setContent {
            val state by viewModel.uiState.collectAsState()
            val status by statusFlow.collectAsState()
            VoidHomeTheme(fontOption = state.fontSettings.fontOption) {
                LauncherScreen(
                    uiState = state,
                    deviceStatus = status,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                    onSelectIndicatorPreset = viewModel::onSelectIndicatorPreset,
                    onSelectWifiStyle = viewModel::onSelectWifiStyle,
                    onSelectMobileSignalStyle = viewModel::onSelectMobileSignalStyle,
                    onSelectFont = viewModel::onSelectFont,
                )
            }
        }
        composeRule.waitForIdle()

        val density = composeRule.density
        val eightDpPx = with(density) { 8.dp.toPx() }

        // 1. Disconnected mobile data still shows network type in operator row at percentage column X, centered with operator and plate
        val operatorBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val plateBounds = composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val networkBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val cellularRowBounds = composeRule.onNodeWithTag("cellular_status_row", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val cellPercentBounds = composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val wifiPercentBounds = composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("mobile_data_indicator").assertContentDescriptionEquals("Мобильный интернет: простой")
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("4G+")
        assertEquals(operatorBounds.center.y, plateBounds.center.y, 2.0f)
        assertEquals(operatorBounds.center.y, networkBounds.center.y, 2.0f)
        assertTrue(networkBounds.center.y < cellularRowBounds.top)
        assertTrue(plateBounds.right < networkBounds.left)
        assertEquals(cellPercentBounds.left, wifiPercentBounds.left, 1.5f)
        assertEquals(cellPercentBounds.left, networkBounds.left, 1.5f)

        // Long-pressing operator row / network type does NOT open signal quick menu
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("signal_quick_dialog").fetchSemanticsNodes().size)

        // Verify network_type_text uses fontColor (white by default), 18sp SemiBold, never tinted by signal palette
        val netLayout = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(netLayout) }
        assertEquals(PureWhite, netLayout.first().layoutInput.style.color)
        assertEquals(18f, netLayout.first().layoutInput.style.fontSize.value, 0.2f)

        // 2. Mixed indicator styles (e.g., HONEYCOMB + CLASSIC, CLASSIC + HONEYCOMB, STEPS + STEPS, CUBE + ARCS) always align both percentage columns and network_type_text
        listOf(
            com.example.data.SignalIndicatorStyle.HONEYCOMB to com.example.data.SignalIndicatorStyle.CLASSIC,
            com.example.data.SignalIndicatorStyle.CLASSIC to com.example.data.SignalIndicatorStyle.HONEYCOMB,
            com.example.data.SignalIndicatorStyle.STEPS to com.example.data.SignalIndicatorStyle.STEPS,
            com.example.data.SignalIndicatorStyle.CUBE to com.example.data.SignalIndicatorStyle.ARCS,
        ).forEach { (mobileStyle, wifiStyle) ->
            viewModel.onSelectMobileSignalStyle(mobileStyle)
            viewModel.onSelectWifiStyle(wifiStyle)
            composeRule.waitForIdle()
            val cPct = composeRule.onNodeWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val wPct = composeRule.onNodeWithTag("wifi_percent_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val pBounds = composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val nBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertEquals("Percent column X mismatch for ${mobileStyle.id} / ${wifiStyle.id}", cPct.left, wPct.left, 1.5f)
            if (pBounds.right < cPct.left) {
                assertEquals("Network type aligns with percent column for ${mobileStyle.id} / ${wifiStyle.id}", cPct.left, nBounds.left, 1.5f)
            } else {
                assertEquals("Network type sits 8dp right of plate when plate passes percent column for ${mobileStyle.id} / ${wifiStyle.id}", eightDpPx, nBounds.left - pBounds.right, 2.0f)
            }
        }

        // 3a. With compact styles (HONEYCOMB + HONEYCOMB), plate reaching percentColumnX pushes network_type_text to plate.right + 8dp
        viewModel.onSelectMobileSignalStyle(com.example.data.SignalIndicatorStyle.HONEYCOMB)
        viewModel.onSelectWifiStyle(com.example.data.SignalIndicatorStyle.HONEYCOMB)
        statusFlow.value = statusFlow.value.copy(operatorName = "Tele2 Mobile Network Operator")
        composeRule.waitForIdle()
        val compactOpBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val compactPlateBounds = composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val compactNetBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val ringBounds = composeRule.onNodeWithTag("battery_ring").fetchSemanticsNode().boundsInRoot
        assertTrue(compactOpBounds.right < compactPlateBounds.left)
        assertEquals(eightDpPx, compactNetBounds.left - compactPlateBounds.right, 2.5f)
        assertTrue(compactNetBounds.right < ringBounds.left)

        // 3b. Restore CLASSIC + CLASSIC and use an operator string wide enough to pass percentColumnX while leaving room for network_type_text
        viewModel.onSelectMobileSignalStyle(com.example.data.SignalIndicatorStyle.CLASSIC)
        viewModel.onSelectWifiStyle(com.example.data.SignalIndicatorStyle.CLASSIC)
        statusFlow.value = statusFlow.value.copy(operatorName = "Operator_".repeat(22))
        composeRule.waitForIdle()
        val medOpBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val medPlateBounds = composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val medNetBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(medOpBounds.right < medPlateBounds.left)
        assertEquals(eightDpPx, medNetBounds.left - medPlateBounds.right, 2.5f)
        assertTrue(medNetBounds.right < ringBounds.left)

        // 4a. Tight remaining space keeps operator + plate intact and shortens/ellipsizes network_type_text without overlap
        statusFlow.value = statusFlow.value.copy(operatorName = "O".repeat(275))
        composeRule.waitForIdle()
        val tightOpBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val tightPlateBounds = composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val tightNetBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(tightOpBounds.right <= tightPlateBounds.left)
        assertTrue(tightPlateBounds.right < ringBounds.left)
        assertEquals(eightDpPx, tightNetBounds.left - tightPlateBounds.right, 2.5f)
        assertTrue(tightNetBounds.right < ringBounds.left)

        // 4b. Very long operator name keeps operator & plate intact before ring and hides network_type_text completely
        statusFlow.value = statusFlow.value.copy(operatorName = "VeryLongOperatorName_".repeat(24))
        composeRule.waitForIdle()
        val longOpBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val longPlateBounds = composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(longOpBounds.right <= longPlateBounds.left)
        assertTrue(longPlateBounds.right < ringBounds.left)
        assertEquals(plateBounds.width, longPlateBounds.width, 1.5f)
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertIsNotDisplayed()

        // Monospace font preserves 16sp Bold on network_type_text
        viewModel.onSelectFont(com.example.data.LauncherFontOption.JETBRAINS_MONO)
        statusFlow.value = statusFlow.value.copy(operatorName = "MTS")
        composeRule.waitForIdle()
        val monoNetLayout = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(monoNetLayout) }
        assertEquals(16f, monoNetLayout.first().layoutInput.style.fontSize.value, 0.2f)

        // 5. Out of service clears network_type_text, shows "Нет сети" in operator_text, and hides cellular_percent_text
        statusFlow.value = statusFlow.value.copy(operatorName = "", cellularBars = 0, cellularPercent = null, networkType = "")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).assertTextEquals("Нет сети")
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("")
        assertEquals(0, composeRule.onAllNodesWithTag("cellular_percent_text", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `mobile radio technologies map 2G 3G 4G 5G SA and 5G NSA accurately, map NR SS-RSRP dBm with fallback, and render 5G in operator row`() {
        // 1. All 2G, 3G, 4G, 5G standalone, and unknown radio technology mappings
        listOf(
            16 to "2G", // NETWORK_TYPE_GSM
            android.telephony.TelephonyManager.NETWORK_TYPE_GPRS to "2G",
            android.telephony.TelephonyManager.NETWORK_TYPE_EDGE to "2G",
            android.telephony.TelephonyManager.NETWORK_TYPE_CDMA to "2G",
            android.telephony.TelephonyManager.NETWORK_TYPE_1xRTT to "2G",
            android.telephony.TelephonyManager.NETWORK_TYPE_IDEN to "2G",
            android.telephony.TelephonyManager.NETWORK_TYPE_UMTS to "3G",
            android.telephony.TelephonyManager.NETWORK_TYPE_HSDPA to "3G",
            android.telephony.TelephonyManager.NETWORK_TYPE_HSUPA to "3G",
            android.telephony.TelephonyManager.NETWORK_TYPE_HSPA to "3G",
            android.telephony.TelephonyManager.NETWORK_TYPE_HSPAP to "3G", // HSPA+
            17 to "3G", // NETWORK_TYPE_TD_SCDMA
            android.telephony.TelephonyManager.NETWORK_TYPE_EVDO_0 to "3G",
            android.telephony.TelephonyManager.NETWORK_TYPE_EVDO_A to "3G",
            android.telephony.TelephonyManager.NETWORK_TYPE_EVDO_B to "3G",
            android.telephony.TelephonyManager.NETWORK_TYPE_EHRPD to "3G",
            android.telephony.TelephonyManager.NETWORK_TYPE_LTE to "4G",
            19 to "4G", // NETWORK_TYPE_LTE_CA (LTE-A)
            20 to "5G", // NETWORK_TYPE_NR (5G SA)
            android.telephony.TelephonyManager.NETWORK_TYPE_UNKNOWN to "",
            18 to "", // NETWORK_TYPE_IWLAN
            -1 to "",
        ).forEach { (type, expected) ->
            assertEquals("Unexpected label for telephony type $type", expected, com.example.data.mapTelephonyNetworkType(type))
        }

        // 2. 5G SA and LTE with 5G NSA / NR_ADVANCED overrides (plus Android 10 plain-type fallback without TelephonyDisplayInfo)
        assertEquals(
            "5G",
            com.example.data.resolveMobileNetworkType(
                serviceStateSnapshot = com.example.data.CellularServiceStateSnapshot(
                    registrationStatus = com.example.data.CellularRegistrationStatus.IN_SERVICE,
                    dataNetworkType = 20, // NETWORK_TYPE_NR
                    hasWwanRegistrationInfo = true,
                ),
            ),
        )
        listOf(
            3, // OVERRIDE_NETWORK_TYPE_NR_NSA
            4, // OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE
            5, // OVERRIDE_NETWORK_TYPE_NR_ADVANCED
        ).forEach { overrideType ->
            assertEquals(
                "5G",
                com.example.data.resolveMobileNetworkType(
                    serviceStateSnapshot = com.example.data.CellularServiceStateSnapshot(
                        registrationStatus = com.example.data.CellularRegistrationStatus.IN_SERVICE,
                        dataNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_LTE,
                        hasWwanRegistrationInfo = true,
                    ),
                    displayNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_LTE,
                    displayOverrideNetworkType = overrideType,
                ),
            )
        }
        // Plain fallback when TelephonyDisplayInfo is absent (Android 10 behavior)
        assertEquals(
            "4G",
            com.example.data.resolveMobileNetworkType(
                serviceStateSnapshot = com.example.data.CellularServiceStateSnapshot(
                    registrationStatus = com.example.data.CellularRegistrationStatus.IN_SERVICE,
                    hasWwanRegistrationInfo = false,
                ),
                tmDataNetworkType = 19, // LTE-A
                cmMobileConnected = false,
            ),
        )
        assertEquals(
            "5G",
            com.example.data.resolveMobileNetworkType(
                serviceStateSnapshot = com.example.data.CellularServiceStateSnapshot(
                    registrationStatus = com.example.data.CellularRegistrationStatus.IN_SERVICE,
                    hasWwanRegistrationInfo = false,
                ),
                tmDataNetworkType = 20, // NR
                cmMobileConnected = false,
            ),
        )

        // 3. NR SS-RSRP dBm mapping (-140.. -44 dBm), clamping, preferred NR selection, LTE NSA fallback, and level fallback
        assertEquals(0, com.example.data.cellularPercentFromDbm(-140, com.example.data.CellularSignalTechnology.NR))
        assertEquals(50, com.example.data.cellularPercentFromDbm(-92, com.example.data.CellularSignalTechnology.NR))
        assertEquals(42, com.example.data.cellularPercentFromDbm(-100, com.example.data.CellularSignalTechnology.NR))
        assertEquals(100, com.example.data.cellularPercentFromDbm(-44, com.example.data.CellularSignalTechnology.NR))
        assertEquals(0, com.example.data.cellularPercentFromDbm(-160, com.example.data.CellularSignalTechnology.NR))
        assertEquals(100, com.example.data.cellularPercentFromDbm(-20, com.example.data.CellularSignalTechnology.NR))
        assertEquals(null, com.example.data.cellularPercentFromDbm(Int.MAX_VALUE, com.example.data.CellularSignalTechnology.NR))
        assertEquals(com.example.data.CellularSignalTechnology.NR, com.example.data.preferredCellularTechnologyForLabel("5G"))
        assertEquals(com.example.data.CellularSignalTechnology.LTE, com.example.data.preferredCellularTechnologyForLabel("4G"))
        assertEquals(com.example.data.CellularSignalTechnology.WCDMA, com.example.data.preferredCellularTechnologyForLabel("3G"))
        assertEquals(com.example.data.CellularSignalTechnology.GSM, com.example.data.preferredCellularTechnologyForLabel("2G"))

        val nrAndLteCandidates = listOf(
            com.example.data.CellularDbmCandidate(com.example.data.CellularSignalTechnology.LTE, -110),
            com.example.data.CellularDbmCandidate(com.example.data.CellularSignalTechnology.NR, -80),
        )
        assertEquals(
            63, // -80 dBm in -140..-44 => 62.5 => 63%
            com.example.data.resolveCellularSignalPercent(
                candidates = nrAndLteCandidates,
                bars = 1,
                preferredTechnology = com.example.data.preferredCellularTechnologyForLabel("5G"),
            ),
        )
        assertEquals(
            31, // -110 dBm in -140..-44 => 31.25 => 31% when LTE is preferred
            com.example.data.resolveCellularSignalPercent(
                candidates = nrAndLteCandidates,
                bars = 4,
                preferredTechnology = com.example.data.preferredCellularTechnologyForLabel("4G"),
            ),
        )
        assertEquals(
            75, // Fallback to bars * 25 when NR dBm is unavailable
            com.example.data.resolveCellularSignalPercent(
                candidates = listOf(
                    com.example.data.CellularDbmCandidate(com.example.data.CellularSignalTechnology.NR, Int.MAX_VALUE),
                ),
                bars = 3,
                preferredTechnology = com.example.data.preferredCellularTechnologyForLabel("5G"),
            ),
        )

        // 4. End-to-end SystemStatusMonitor with 5G NR + Home UI rendering matches 4G operator-row placement, size, and color
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(context).grantPermissions(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ACCESS_NETWORK_STATE,
        )
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as android.telephony.TelephonyManager
        val shadowTm = Shadows.shadowOf(tm)
        shadowTm.setDataNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_LTE)
        shadowTm.setServiceState(
            android.telephony.ServiceState().apply {
                state = android.telephony.ServiceState.STATE_IN_SERVICE
            },
        )

        val monitor = SystemStatusMonitor(context = context)
        monitor.start()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals("4G", monitor.status.value.networkType)

        val viewModel = LauncherViewModel(repository = FakeAppsRepository(apps = emptyList()))
        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    statusStreams = monitor.streams,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        val lteBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val lteLayout = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(lteLayout) }

        shadowTm.setDataNetworkType(20) // NETWORK_TYPE_NR
        monitor.refreshNow()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        assertEquals("5G", monitor.status.value.networkType)
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("5G")
        val nrBounds = composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val operatorBounds = composeRule.onNodeWithTag("operator_text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val nrLayout = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(nrLayout) }

        assertEquals(operatorBounds.center.y, nrBounds.center.y, 2.0f)
        assertEquals(lteBounds.left, nrBounds.left, 1.0f)
        assertEquals(lteBounds.top, nrBounds.top, 1.0f)
        assertEquals(lteLayout.first().layoutInput.style.fontSize, nrLayout.first().layoutInput.style.fontSize)
        assertEquals(lteLayout.first().layoutInput.style.color, nrLayout.first().layoutInput.style.color)
        assertEquals(PureWhite, nrLayout.first().layoutInput.style.color)

        monitor.stop()
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `ril technology codes, ServiceState fallback, HSPA connected or disconnected without READ_PHONE_STATE, LTE overrides, and OUT_OF_SERVICE resolve accurately`() {
        // 1. RIL_RADIO_TECHNOLOGY_* -> TelephonyManager.NETWORK_TYPE_* -> short label
        listOf(
            1 to "2G", // RIL_RADIO_TECHNOLOGY_GPRS
            2 to "2G", // RIL_RADIO_TECHNOLOGY_EDGE
            3 to "3G", // RIL_RADIO_TECHNOLOGY_UMTS
            9 to "3G", // RIL_RADIO_TECHNOLOGY_HSDPA
            10 to "3G", // RIL_RADIO_TECHNOLOGY_HSUPA
            11 to "3G", // RIL_RADIO_TECHNOLOGY_HSPA (SM-J500H PS tech)
            14 to "4G", // RIL_RADIO_TECHNOLOGY_LTE
            15 to "3G", // RIL_RADIO_TECHNOLOGY_HSPAP
            16 to "2G", // RIL_RADIO_TECHNOLOGY_GSM
            17 to "3G", // RIL_RADIO_TECHNOLOGY_TD_SCDMA
            19 to "4G", // RIL_RADIO_TECHNOLOGY_LTE_CA
            20 to "5G", // RIL_RADIO_TECHNOLOGY_NR
            0 to "",
            99 to "",
        ).forEach { (rilTech, expectedLabel) ->
            val telephonyType = com.example.data.rilRadioTechnologyToTelephonyNetworkType(rilTech)
            assertEquals(
                "Expected '$expectedLabel' for RIL tech $rilTech",
                expectedLabel,
                com.example.data.mapTelephonyNetworkType(telephonyType),
            )
        }

        // 2. ServiceState.toString() fallback (protects Android 10 targetSdk 29 against hidden-API blocks)
        val smJ500hString = "{mVoiceRegState=0(IN_SERVICE), mDataRegState=0(IN_SERVICE), " +
            "mOperatorAlphaLong=MTS, mOperatorAlphaShort=MTS, " +
            "getRilVoiceRadioTechnology=3(UMTS), getRilDataRadioTechnology=11(HSPA)}"
        val parsedRegState = com.example.data.parseDataRegStateFromToString(smJ500hString)
        assertEquals(android.telephony.ServiceState.STATE_IN_SERVICE, parsedRegState)
        val parsedSnapshot = com.example.data.parseServiceStateToStringSnapshot(
            serviceStateString = smJ500hString,
            voiceInService = true,
            dataInService = true,
        )
        assertNotNull(parsedSnapshot)
        assertEquals(com.example.data.CellularRegistrationStatus.IN_SERVICE, parsedSnapshot!!.registrationStatus)
        assertEquals(android.telephony.TelephonyManager.NETWORK_TYPE_HSPA, parsedSnapshot.dataNetworkType)
        assertEquals(android.telephony.TelephonyManager.NETWORK_TYPE_UMTS, parsedSnapshot.voiceNetworkType)
        assertEquals("3G", com.example.data.resolveMobileNetworkType(serviceStateSnapshot = parsedSnapshot))

        // Out-of-service in ServiceState clears label even when stale types are present
        val outOfServiceParsed = com.example.data.parseServiceStateToStringSnapshot(
            serviceStateString = "{mVoiceRegState=1(OUT_OF_SERVICE), mDataRegState=1(OUT_OF_SERVICE), " +
                "getRilVoiceRadioTechnology=0(Unknown), getRilDataRadioTechnology=0(Unknown)}",
            voiceInService = false,
            dataInService = false,
        )
        assertEquals(null, outOfServiceParsed)

        // 3. extractServiceStateSnapshot directly from ServiceState with RIL HSPA (11) / UMTS (3)
        val rilServiceState = android.telephony.ServiceState().apply {
            state = android.telephony.ServiceState.STATE_IN_SERVICE
            runCatching {
                android.telephony.ServiceState::class.java
                    .getMethod("setRilDataRadioTechnology", Int::class.javaPrimitiveType)
                    .invoke(this, 11)
                android.telephony.ServiceState::class.java
                    .getMethod("setRilVoiceRadioTechnology", Int::class.javaPrimitiveType)
                    .invoke(this, 3)
            }
        }
        val rilSnapshot = com.example.data.extractServiceStateSnapshot(rilServiceState)
        assertEquals(com.example.data.CellularRegistrationStatus.IN_SERVICE, rilSnapshot.registrationStatus)
        assertEquals("3G", com.example.data.resolveMobileNetworkType(serviceStateSnapshot = rilSnapshot))

        // 4. End-to-end SM-J500H scenario: NO READ_PHONE_STATE permission, DATA_DISCONNECTED, tm networkType=UNKNOWN,
        //    ServiceState delivered IN_SERVICE with RIL HSPA (11) -> shows "3G" in network_type_text;
        //    data connected -> still "3G"; LTE vs 5G NSA override -> "4G"/"5G"; OUT_OF_SERVICE -> ""
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(context).denyPermissions(Manifest.permission.READ_PHONE_STATE)
        Shadows.shadowOf(context).grantPermissions(Manifest.permission.ACCESS_NETWORK_STATE)

        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as android.telephony.TelephonyManager
        val shadowTm = Shadows.shadowOf(tm)
        shadowTm.setDataState(android.telephony.TelephonyManager.DATA_DISCONNECTED)
        shadowTm.setDataNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_UNKNOWN)
        shadowTm.setVoiceNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_UNKNOWN)
        shadowTm.setServiceState(rilServiceState)

        val monitor = SystemStatusMonitor(context = context)
        monitor.start()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val viewModel = LauncherViewModel(repository = FakeAppsRepository(apps = emptyList()))
        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    statusStreams = monitor.streams,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        // Disconnected mobile data + no READ_PHONE_STATE + HSPA registration -> "3G"
        assertEquals("3G", monitor.status.value.networkType)
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("3G")

        // Connected mobile data with HSPA -> still "3G"
        shadowTm.setDataState(android.telephony.TelephonyManager.DATA_CONNECTED)
        monitor.refreshNow()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        assertEquals("3G", monitor.status.value.networkType)
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("3G")

        // LTE without vs with 5G NSA override
        val lteSnapshot = com.example.data.CellularServiceStateSnapshot(
            registrationStatus = com.example.data.CellularRegistrationStatus.IN_SERVICE,
            dataNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_LTE,
            hasWwanRegistrationInfo = true,
        )
        assertEquals("4G", com.example.data.resolveMobileNetworkType(serviceStateSnapshot = lteSnapshot))
        assertEquals(
            "5G",
            com.example.data.resolveMobileNetworkType(
                serviceStateSnapshot = lteSnapshot,
                displayNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_LTE,
                displayOverrideNetworkType = 3, // OVERRIDE_NETWORK_TYPE_NR_NSA
            ),
        )

        // OUT_OF_SERVICE -> empty network_type_text
        shadowTm.setServiceState(
            android.telephony.ServiceState().apply {
                state = android.telephony.ServiceState.STATE_OUT_OF_SERVICE
            },
        )
        monitor.refreshNow()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        assertEquals("", monitor.status.value.networkType)
        composeRule.onNodeWithTag("network_type_text", useUnmergedTree = true).assertTextEquals("")

        monitor.stop()
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `search mode centers result rows horizontally on full screen while normal home layout stays unchanged`() {
        val shortApp = InstalledApp("Alpha One", "com.example.alpha", "Main")
        val secondApp = InstalledApp("Alpha Two", "com.example.alphatwo", "Main")
        val longApp = InstalledApp(
            "Alpha Ultra Long Application Name That Truncates Cleanly",
            "com.example.alphalong",
            "Main",
        )
        val favApp = InstalledApp("Beta Home", "com.example.betahome", "Main")
        val fakeRepo = FakeAppsRepository(
            apps = listOf(shortApp, secondApp, longApp, favApp),
            initialHomeKeys = listOf(favApp.componentKey),
        )
        val viewModel = LauncherViewModel(fakeRepo)

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        val density = composeRule.density
        val screenBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val screenCenterX = screenBounds.center.x

        // 1. Outside search mode: home list is left-aligned and alphabet rail stays on right
        val initialHomeItemBounds = composeRule.onNodeWithTag("home_item_${favApp.packageName}")
            .fetchSemanticsNode()
            .boundsInRoot
        val initialRailBounds = composeRule.onNodeWithTag("alphabet_rail")
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            "Expected home app row to remain left-aligned, left=${initialHomeItemBounds.left}",
            initialHomeItemBounds.left < screenBounds.width * 0.2f,
        )
        assertTrue(
            "Expected alphabet rail to remain on the right side, right=${initialRailBounds.right}",
            initialRailBounds.right > screenBounds.width * 0.8f,
        )

        // 2. Enter search mode -> result rows are centered horizontally relative to full screen width
        composeRule.onNodeWithTag("search_field").performTextInput("Alpha")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_results_list").assertIsDisplayed()
        val shortRowBounds = composeRule.onNodeWithTag("search_item_${shortApp.packageName}")
            .fetchSemanticsNode()
            .boundsInRoot
        val secondRowBounds = composeRule.onNodeWithTag("search_item_${secondApp.packageName}")
            .fetchSemanticsNode()
            .boundsInRoot
        val longRowBounds = composeRule.onNodeWithTag("search_item_${longApp.packageName}")
            .fetchSemanticsNode()
            .boundsInRoot

        // Vertical order & row height preserved
        assertTrue(shortRowBounds.top < secondRowBounds.top)
        assertTrue(secondRowBounds.top < longRowBounds.top)
        val minRowHeightPx = with(density) { 48.dp.toPx() }
        assertTrue(shortRowBounds.height >= minRowHeightPx - 1f)

        // Row containers themselves are centered on full screen width
        assertEquals(screenCenterX, shortRowBounds.center.x, 2.5f)
        assertEquals(screenCenterX, secondRowBounds.center.x, 2.5f)
        assertEquals(screenCenterX, longRowBounds.center.x, 2.5f)

        // Visible [Text + 12dp + 22dp Icon] group is centered on full screen width (not shifted left for alphabet rail)
        val spacerAndIconPx = with(density) { (12.dp + 22.dp).toPx() }
        val shortTextBounds = composeRule.onNodeWithText(shortApp.label, useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
        val shortVisualRight = shortTextBounds.right + spacerAndIconPx
        val shortVisualCenterX = (shortTextBounds.left + shortVisualRight) / 2f
        assertEquals(screenCenterX, shortVisualCenterX, 2.5f)
        assertEquals(shortTextBounds.left, screenBounds.width - shortVisualRight, 2.5f)

        // Long truncated name keeps truncation rule and stays centered without overlapping right alphabet letters margin
        val longTextBounds = composeRule.onNodeWithText(longApp.label, useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
        val longVisualRight = longTextBounds.right + spacerAndIconPx
        val longVisualCenterX = (longTextBounds.left + longVisualRight) / 2f
        assertEquals(screenCenterX, longVisualCenterX, 2.5f)
        val visibleRailMarginPx = with(density) { 20.dp.toPx() }
        assertTrue(longVisualRight <= screenBounds.right - visibleRailMarginPx)
        val longLayout = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(longApp.label, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(longLayout) }
        assertTrue(longLayout.first().hasVisualOverflow)

        // 3. Exit search mode -> normal home layout and alphabet rail are completely unchanged
        composeRule.onNodeWithTag("clear_search_button").performClick()
        composeRule.waitForIdle()

        val restoredHomeItemBounds = composeRule.onNodeWithTag("home_item_${favApp.packageName}")
            .fetchSemanticsNode()
            .boundsInRoot
        val restoredRailBounds = composeRule.onNodeWithTag("alphabet_rail")
            .fetchSemanticsNode()
            .boundsInRoot
        assertEquals(initialHomeItemBounds.left, restoredHomeItemBounds.left, 1.5f)
        assertEquals(initialHomeItemBounds.top, restoredHomeItemBounds.top, 1.5f)
        assertEquals(initialRailBounds.left, restoredRailBounds.left, 1.5f)
        assertEquals(initialRailBounds.right, restoredRailBounds.right, 1.5f)
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `About dialog opens the same gestures hint card without resetting or changing one-time flag`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = context.launcherDataStore

        // Case 1: Fresh state (isDismissed = false) — viewing from About must NOT mark dismissed
        dataStore.edit { it.clear() }
        val hintRepo = com.example.data.DefaultGesturesHintRepository(context)
        hintRepo.dismissBeerTip()
        assertEquals(false, hintRepo.isDismissed.first())

        var viewModel by mutableStateOf(
            LauncherViewModel(
                repository = FakeAppsRepository(apps = emptyList()),
                gesturesHintRepository = hintRepo,
            ),
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = sampleStatus(),
                    onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
                    onClearSearch = { viewModel.clearSearch() },
                    onLaunchApp = { viewModel.launchApp(it) },
                    onLaunchTopMatch = { viewModel.launchTopMatch() },
                    onAddToHomeScreen = { viewModel.addToHomeScreen(it) },
                    onRemoveFromHomeScreen = { viewModel.removeFromHomeScreen(it) },
                    onOpenAppInfo = { viewModel.openAppInfo(it) },
                    onUninstallApp = { viewModel.uninstallApp(it) },
                    onSelectAppForMenu = { viewModel.selectAppForMenu(it) },
                    onDismissError = { viewModel.dismissError() },
                    onDismissGesturesHint = { viewModel.onDismissGesturesHint() },
                    onDismissBeerTip = { viewModel.onDismissBeerTip() },
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("gestures_hint_card").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Settings Hub -> About -> Показать подсказку по жестам while first-launch flag is still false
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_about").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("about_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("about_show_gestures_hint_button")
            .assertTextContains("Показать подсказку по жестам")
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gestures_hint_card").assertIsDisplayed()
        composeRule.onNodeWithTag("gestures_hint_title").assertTextEquals("Жесты")
        composeRule.onNodeWithTag("gestures_hint_confirm_button").performClick()
        composeRule.waitForIdle()
        // Returns to About dialog and leaves isDismissed unchanged (still false)
        composeRule.onNodeWithTag("about_dialog").assertIsDisplayed()
        assertEquals(false, hintRepo.isDismissed.first())

        composeRule.onNodeWithTag("about_dialog_close").performClick()
        composeRule.onNodeWithTag("settings_hub_close").performClick()
        composeRule.waitForIdle()

        // Case 2: Dismiss one-time hint permanently, then open again from About — stays dismissed (true)
        composeRule.onNodeWithTag("gestures_hint_card").assertIsDisplayed()
        composeRule.onNodeWithTag("gestures_hint_confirm_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gestures_hint_card").assertDoesNotExist()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            runBlocking { com.example.data.DefaultGesturesHintRepository(context).isDismissed.first() }
        }

        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_about").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("about_show_gestures_hint_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gestures_hint_card").assertIsDisplayed()
        composeRule.onNodeWithTag("gestures_hint_confirm_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("about_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("about_dialog_close").performClick()
        composeRule.onNodeWithTag("settings_hub_close").performClick()
        composeRule.waitForIdle()

        assertEquals(true, hintRepo.isDismissed.first())
        assertEquals(0, composeRule.onAllNodesWithTag("gestures_hint_card").fetchSemanticsNodes().size)
    }

    @Test
    fun `resolveMobileDataIndicatorState and SystemStatusMonitor track steady dim, 3s hold, and offline or disabled states`() {
        // Pure state truth table
        assertEquals(
            com.example.data.MobileDataIndicatorState.ENABLED_IDLE,
            com.example.data.resolveMobileDataIndicatorState(isRegistered = true, isMobileDataEnabled = true, hasActiveTraffic = false),
        )
        assertEquals(
            com.example.data.MobileDataIndicatorState.TRAFFIC_ACTIVE,
            com.example.data.resolveMobileDataIndicatorState(isRegistered = true, isMobileDataEnabled = true, hasActiveTraffic = true),
        )
        assertEquals(
            com.example.data.MobileDataIndicatorState.OFFLINE_OR_DISABLED,
            com.example.data.resolveMobileDataIndicatorState(isRegistered = true, isMobileDataEnabled = false, hasActiveTraffic = false),
        )
        assertEquals(
            com.example.data.MobileDataIndicatorState.OFFLINE_OR_DISABLED,
            com.example.data.resolveMobileDataIndicatorState(isRegistered = true, isMobileDataEnabled = false, hasActiveTraffic = true),
        )
        assertEquals(
            com.example.data.MobileDataIndicatorState.OFFLINE_OR_DISABLED,
            com.example.data.resolveMobileDataIndicatorState(isRegistered = false, isMobileDataEnabled = true, hasActiveTraffic = false),
        )
        assertEquals(
            com.example.data.MobileDataIndicatorState.OFFLINE_OR_DISABLED,
            com.example.data.resolveMobileDataIndicatorState(isRegistered = false, isMobileDataEnabled = true, hasActiveTraffic = true),
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as android.telephony.TelephonyManager
        val shadowTm = Shadows.shadowOf(tm)
        val inServiceLte = android.telephony.ServiceState().apply {
            state = android.telephony.ServiceState.STATE_IN_SERVICE
            runCatching {
                android.telephony.ServiceState::class.java
                    .getMethod("setRilDataRadioTechnology", Int::class.javaPrimitiveType)
                    .invoke(this, 14) // LTE
            }
        }
        shadowTm.setServiceState(inServiceLte)
        shadowTm.setDataNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_LTE)
        shadowTm.setDataState(android.telephony.TelephonyManager.DATA_CONNECTED)
        android.provider.Settings.Global.putInt(context.contentResolver, "mobile_data", 1)

        var fakeClockMs = 10_000L
        var rxBytes = 5_000L
        var txBytes = 2_000L
        val monitor = SystemStatusMonitor(
            context = context,
            readMobileBytes = { rxBytes to txBytes },
            elapsedRealtimeMs = { fakeClockMs },
        )
        monitor.start()
        monitor.refreshNow()

        // Verify baseline: registered + mobile data enabled + no traffic yet -> ENABLED_IDLE
        monitor.sampleMobileTrafficOnce()
        assertEquals(true, monitor.status.value.isMobileDataEnabled)
        assertEquals(com.example.data.MobileDataIndicatorState.ENABLED_IDLE, monitor.streams.mobileDataState.value)

        // Traffic spike at t=11_000 -> TRAFFIC_ACTIVE immediately
        fakeClockMs = 11_000L
        rxBytes += 512L
        monitor.sampleMobileTrafficOnce()
        assertEquals(true, monitor.status.value.isMobileDataActive)
        assertEquals(com.example.data.MobileDataIndicatorState.TRAFFIC_ACTIVE, monitor.streams.mobileDataState.value)

        // No new bytes for 2.5s (t=13_500) -> still TRAFFIC_ACTIVE due to 3s hold
        fakeClockMs = 13_500L
        monitor.sampleMobileTrafficOnce()
        assertEquals(true, monitor.status.value.isMobileDataActive)
        assertEquals(com.example.data.MobileDataIndicatorState.TRAFFIC_ACTIVE, monitor.streams.mobileDataState.value)

        // Second burst at t=13_500 extends 3s hold until t=16_500
        txBytes += 64L
        monitor.sampleMobileTrafficOnce()
        fakeClockMs = 15_500L
        monitor.sampleMobileTrafficOnce()
        assertEquals(com.example.data.MobileDataIndicatorState.TRAFFIC_ACTIVE, monitor.streams.mobileDataState.value)

        // After full 3s quiet (t=16_500) -> returns to ENABLED_IDLE
        fakeClockMs = 16_500L
        monitor.sampleMobileTrafficOnce()
        assertEquals(false, monitor.status.value.isMobileDataActive)
        assertEquals(com.example.data.MobileDataIndicatorState.ENABLED_IDLE, monitor.streams.mobileDataState.value)

        // Loss of cellular registration -> OFFLINE_OR_DISABLED immediately
        val outOfService = android.telephony.ServiceState().apply {
            state = android.telephony.ServiceState.STATE_OUT_OF_SERVICE
        }
        shadowTm.setServiceState(outOfService)
        monitor.refreshNow()
        assertEquals(com.example.data.MobileDataIndicatorState.OFFLINE_OR_DISABLED, monitor.streams.mobileDataState.value)

        monitor.stop()
    }

    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    @Test
    fun `MobileDataTrafficIndicator shows steady dim when idle, pulses smoothly on traffic, and stops pulsing when screen is off`() {
        val fakeRepo = FakeAppsRepository(emptyList())
        val viewModel = LauncherViewModel(fakeRepo)
        val streams = com.example.data.DeviceStatusStreams(
            initial = sampleStatus().copy(
                isMobileDataEnabled = true,
                isMobileDataActive = false,
            ),
            initialIsScreenOn = true,
        )

        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    statusStreams = streams,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSearch = viewModel::clearSearch,
                    onLaunchApp = viewModel::launchApp,
                    onLaunchTopMatch = viewModel::launchTopMatch,
                    onAddToHomeScreen = viewModel::addToHomeScreen,
                    onRemoveFromHomeScreen = viewModel::removeFromHomeScreen,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onSelectAppForMenu = viewModel::selectAppForMenu,
                    onDismissError = viewModel::dismissError,
                )
            }
        }
        composeRule.waitForIdle()

        val indicatorNode = composeRule.onNodeWithTag("mobile_data_indicator", useUnmergedTree = true)
        fun currentState(): com.example.data.MobileDataIndicatorState =
            indicatorNode.fetchSemanticsNode().config[com.example.ui.MobileDataIndicatorStateKey]
        fun currentAlpha(): Float =
            indicatorNode.fetchSemanticsNode().config[com.example.ui.MobileDataPulseAlphaProviderKey]()

        // 1. Mobile data enabled + registered + no traffic -> steady dim green (50% alpha, zero animation)
        composeRule.mainClock.autoAdvance = false
        try {
            indicatorNode.assertContentDescriptionEquals("Мобильный интернет: простой")
            assertEquals(com.example.data.MobileDataIndicatorState.ENABLED_IDLE, currentState())
            assertEquals(0.50f, currentAlpha(), 0.01f)
            composeRule.mainClock.advanceTimeBy(400L)
            assertEquals(0.50f, currentAlpha(), 0.01f)
            composeRule.mainClock.advanceTimeBy(400L)
            assertEquals(0.50f, currentAlpha(), 0.01f)

            // 2. Traffic active -> smoothly pulses between ~0.50 and 1.00
            streams.update(
                sampleStatus().copy(
                    isMobileDataEnabled = true,
                    isMobileDataActive = true,
                ),
            )
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            indicatorNode.assertContentDescriptionEquals("Мобильный интернет: идёт трафик")
            assertEquals(com.example.data.MobileDataIndicatorState.TRAFFIC_ACTIVE, currentState())

            composeRule.mainClock.advanceTimeBy(400L)
            val midAlpha = currentAlpha()
            assertTrue("Expected smooth mid-pulse alpha > 0.60 and < 0.95, got $midAlpha", midAlpha in 0.60f..0.95f)

            composeRule.mainClock.advanceTimeBy(400L)
            val peakAlpha = currentAlpha()
            assertTrue("Expected peak pulse alpha near 1.0, got $peakAlpha", peakAlpha >= 0.95f)

            // 3. Screen off -> animation stops immediately and alpha rests at steady dim 0.50
            streams.updateScreenOn(false)
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            assertEquals(0.50f, currentAlpha(), 0.01f)
            composeRule.mainClock.advanceTimeBy(500L)
            assertEquals(0.50f, currentAlpha(), 0.01f)

            // 4. Data turned off -> OFFLINE_OR_DISABLED ("Мобильный интернет: отключён")
            streams.updateScreenOn(true)
            streams.update(
                sampleStatus().copy(
                    isMobileDataEnabled = false,
                    isMobileDataActive = false,
                ),
            )
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            indicatorNode.assertContentDescriptionEquals("Мобильный интернет: отключён")
            assertEquals(com.example.data.MobileDataIndicatorState.OFFLINE_OR_DISABLED, currentState())

            // 5. Data enabled but out of service (no registration) -> OFFLINE_OR_DISABLED
            streams.update(
                sampleStatus().copy(
                    networkType = "",
                    cellularBars = 0,
                    cellularPercent = 0,
                    isCellularRegistered = false,
                    isMobileDataEnabled = true,
                    isMobileDataActive = false,
                ),
            )
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            indicatorNode.assertContentDescriptionEquals("Мобильный интернет: отключён")
            assertEquals(com.example.data.MobileDataIndicatorState.OFFLINE_OR_DISABLED, currentState())
        } finally {
            composeRule.mainClock.autoAdvance = true
        }

        assertEquals(
            true,
            com.example.ui.shouldMobileDataPulse(
                state = com.example.data.MobileDataIndicatorState.TRAFFIC_ACTIVE,
                disableAnimations = false,
                isScrubbing = false,
                isScreenOn = true,
                lifecycleState = androidx.lifecycle.Lifecycle.State.RESUMED,
            ),
        )
        assertEquals(
            false,
            com.example.ui.shouldMobileDataPulse(
                state = com.example.data.MobileDataIndicatorState.TRAFFIC_ACTIVE,
                disableAnimations = false,
                isScrubbing = false,
                isScreenOn = false,
                lifecycleState = androidx.lifecycle.Lifecycle.State.RESUMED,
            ),
        )
        assertEquals(
            false,
            com.example.ui.shouldMobileDataPulse(
                state = com.example.data.MobileDataIndicatorState.TRAFFIC_ACTIVE,
                disableAnimations = false,
                isScrubbing = false,
                isScreenOn = true,
                lifecycleState = androidx.lifecycle.Lifecycle.State.STARTED,
            ),
        )
        assertEquals(
            false,
            com.example.ui.shouldMobileDataPulse(
                state = com.example.data.MobileDataIndicatorState.ENABLED_IDLE,
                disableAnimations = false,
                isScrubbing = false,
                isScreenOn = true,
                lifecycleState = androidx.lifecycle.Lifecycle.State.RESUMED,
            ),
        )
        assertEquals(
            false,
            com.example.ui.shouldMobileDataPulse(
                state = com.example.data.MobileDataIndicatorState.OFFLINE_OR_DISABLED,
                disableAnimations = false,
                isScrubbing = false,
                isScreenOn = true,
                lifecycleState = androidx.lifecycle.Lifecycle.State.RESUMED,
            ),
        )
    }

    private fun sampleStatus() = DeviceStatus(
        timeText = "10:09",
        dateText = "СР, 25 ОКТ",
        operatorName = "MTS",
        networkType = "4G",
        cellularBars = 3,
        isMobileDataEnabled = true,
        wifiPercent = 92,
        isWifiConnected = true,
        batteryPercent = 88,
        isBatteryCharging = true,
    )

    private class FakeAppsRepository(
        private val apps: List<InstalledApp>,
        initialHomeKeys: List<String> = emptyList(),
        initialIconStyle: HomeIconStyle = HomeIconStyle.SYSTEM,
        private val cachedIcons: Map<String, androidx.compose.ui.graphics.ImageBitmap> = emptyMap(),
        private val cachedColors: Map<String, androidx.compose.ui.graphics.Color> = emptyMap(),
    ) : AppsRepository {
        private val keys = MutableStateFlow(initialHomeKeys)
        private val iconStyle = MutableStateFlow(initialIconStyle)
        var lastLaunchedPackage: String? = null
        var uninstallCallCount: Int = 0

        override val homeAppKeys: Flow<List<String>> = keys
        override val homeIconStyle: Flow<HomeIconStyle> = iconStyle

        fun setHomeKeys(newKeys: List<String>) {
            keys.value = newKeys
        }

        override suspend fun loadInstalledApps(): List<InstalledApp> = apps

        override fun getCachedAppIcon(app: InstalledApp): androidx.compose.ui.graphics.ImageBitmap? =
            cachedIcons[app.componentKey]

        override fun getCachedAppColor(app: InstalledApp): androidx.compose.ui.graphics.Color? =
            cachedColors[app.componentKey]

        override suspend fun addHomeApp(componentKey: String): Boolean =
            addHomeApp(componentKey, MAX_HOME_APPS)

        override suspend fun addHomeApp(componentKey: String, maxHomeApps: Int): Boolean {
            val current = keys.value.toMutableList()
            if (componentKey in current) return true
            if (current.size >= maxHomeApps) return false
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

        override suspend fun setHomeIconStyle(style: HomeIconStyle) {
            iconStyle.value = style
        }

        override fun launchApp(app: InstalledApp): Boolean {
            lastLaunchedPackage = app.packageName
            return true
        }

        override fun openAppInfo(packageName: String) {}
        override fun uninstallApp(packageName: String) {
            uninstallCallCount += 1
        }
        override fun isDefaultLauncher(): Boolean = false
        override fun openHomeSettings() {}
    }

    private class FakeWeatherRepository : WeatherRepository {
        private val state = MutableStateFlow(StoredWeatherState())
        var searchResults: List<CitySearchResult> = emptyList()
        var nextWeather: CurrentWeatherResponse? = null
        var autoResolvedCity: SavedCity? = null
        var nextAutoWeather: CurrentWeatherResponse? = null

        override val weatherState: Flow<StoredWeatherState> = state

        fun setRawState(newState: StoredWeatherState) {
            state.value = newState
        }

        override suspend fun searchCities(query: String): Result<List<CitySearchResult>> =
            Result.success(searchResults)

        override suspend fun selectCity(city: CitySearchResult) {
            val saved = city.toSavedCity()
            val response = nextWeather
            val snapshot = response?.let {
                WeatherSnapshot(
                    temperatureC = it.temperatureC,
                    weatherCode = it.weatherCode,
                    fetchedAtMs = 1_000L,
                    latitude = saved.latitude,
                    longitude = saved.longitude,
                )
            }
            state.value = state.value.copy(
                mode = WeatherLocationMode.MANUAL,
                selectedCity = saved,
                manualCity = saved,
                isUsingManualFallback = false,
                snapshot = snapshot,
            )
        }

        override suspend fun setLocationMode(mode: WeatherLocationMode) {
            if (mode == WeatherLocationMode.MANUAL) {
                state.value = state.value.copy(
                    mode = WeatherLocationMode.MANUAL,
                    selectedCity = state.value.manualCity,
                    isUsingManualFallback = false,
                )
            } else {
                val resolved = autoResolvedCity
                val snapshot = if (resolved != null && nextAutoWeather != null) {
                    val w = nextAutoWeather!!
                    WeatherSnapshot(
                        temperatureC = w.temperatureC,
                        weatherCode = w.weatherCode,
                        fetchedAtMs = 2_000L,
                        latitude = resolved.latitude,
                        longitude = resolved.longitude,
                    )
                } else {
                    null
                }
                state.value = state.value.copy(
                    mode = WeatherLocationMode.AUTO,
                    selectedCity = resolved ?: state.value.manualCity,
                    autoCity = resolved,
                    autoStatus = if (resolved != null) AutoLocationStatus.ACTIVE else AutoLocationStatus.UNAVAILABLE,
                    isUsingManualFallback = resolved == null,
                    snapshot = snapshot,
                )
            }
        }

        override suspend fun refreshIfNeeded(force: Boolean) {}
    }

    private class FakeWallpaperRepository : WallpaperRepository {
        private val settingsFlow = MutableStateFlow(WallpaperSettings())
        private val bitmapFlow = MutableStateFlow<androidx.compose.ui.graphics.ImageBitmap?>(null)

        override val settings: Flow<WallpaperSettings> = settingsFlow
        override val wallpaperBitmap: kotlinx.coroutines.flow.StateFlow<androidx.compose.ui.graphics.ImageBitmap?> = bitmapFlow

        var nextSetResult: com.example.data.WallpaperLoadResult = com.example.data.WallpaperLoadResult.Success
        var nextThrowable: Throwable? = null
        var pendingGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        var lastAppliedTransform: com.example.data.WallpaperCropTransform? = null

        private fun createFakeBitmap(w: Int = 128, h: Int = 64): androidx.compose.ui.graphics.ImageBitmap =
            android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.RGB_565).asImageBitmap()

        fun setTestWallpaper(bitmap: androidx.compose.ui.graphics.ImageBitmap) {
            bitmapFlow.value = bitmap
            settingsFlow.value = settingsFlow.value.copy(
                hasWallpaper = true,
                imageRevision = settingsFlow.value.imageRevision + 1,
            )
        }

        override suspend fun setWallpaperFromUri(uri: android.net.Uri): com.example.data.WallpaperLoadResult {
            pendingGate?.await()
            nextThrowable?.let { throw it }
            return nextSetResult
        }

        override suspend fun preparePendingSourceFromUri(uri: android.net.Uri): com.example.data.WallpaperCropSourceResult {
            pendingGate?.await()
            nextThrowable?.let { throw it }
            return if (nextSetResult is com.example.data.WallpaperLoadResult.Failure) {
                com.example.data.WallpaperCropSourceResult.Failure((nextSetResult as com.example.data.WallpaperLoadResult.Failure).errorDetail)
            } else {
                com.example.data.WallpaperCropSourceResult.Ready(
                    bitmap = createFakeBitmap(200, 100),
                    width = 200,
                    height = 100,
                    fromPendingSource = true,
                )
            }
        }

        override suspend fun loadExistingSourceForCrop(): com.example.data.WallpaperCropSourceResult {
            pendingGate?.await()
            nextThrowable?.let { throw it }
            return com.example.data.WallpaperCropSourceResult.Ready(
                bitmap = createFakeBitmap(200, 100),
                width = 200,
                height = 100,
                fromPendingSource = false,
            )
        }

        override suspend fun applyCroppedWallpaper(
            transform: com.example.data.WallpaperCropTransform,
            fromPendingSource: Boolean,
            targetWidthPx: Int,
            targetHeightPx: Int,
        ): com.example.data.WallpaperLoadResult {
            nextThrowable?.let { throw it }
            if (nextSetResult is com.example.data.WallpaperLoadResult.Failure) {
                return nextSetResult
            }
            lastAppliedTransform = transform
            bitmapFlow.value = createFakeBitmap(targetWidthPx.coerceAtLeast(1), targetHeightPx.coerceAtLeast(1))
            settingsFlow.value = settingsFlow.value.copy(
                hasWallpaper = true,
                imageRevision = settingsFlow.value.imageRevision + 1,
                cropTransform = transform,
            )
            return com.example.data.WallpaperLoadResult.Success
        }

        override suspend fun removeWallpaper() {
            bitmapFlow.value = null
            settingsFlow.value = settingsFlow.value.copy(
                hasWallpaper = false,
                imageRevision = settingsFlow.value.imageRevision + 1,
            )
        }

        override suspend fun saveAdjustments(brightness: Float, saturation: Float, contrast: Float) {
            settingsFlow.value = settingsFlow.value.copy(
                brightness = brightness,
                saturation = saturation,
                contrast = contrast,
            )
        }

        override suspend fun resetAdjustments() {
            settingsFlow.value = settingsFlow.value.copy(
                brightness = WallpaperSettings.DEFAULT_BRIGHTNESS,
                saturation = WallpaperSettings.DEFAULT_SATURATION,
                contrast = WallpaperSettings.DEFAULT_CONTRAST,
            )
        }

        override suspend fun saveVignette(vignette: com.example.data.VignetteSettings) {
            settingsFlow.value = settingsFlow.value.copy(
                vignette = com.example.data.clampVignetteSettings(vignette),
            )
        }

        override suspend fun resetVignette() {
            settingsFlow.value = settingsFlow.value.copy(
                vignette = com.example.data.VignetteSettings(),
            )
        }
    }

    private class FakeIndicatorColorRepository : com.example.data.IndicatorColorRepository {
        private val state = MutableStateFlow(com.example.data.IndicatorColorSettings())
        override val settings: Flow<com.example.data.IndicatorColorSettings> = state

        override suspend fun selectPreset(preset: com.example.data.IndicatorPalettePreset) {
            state.value = state.value.copy(selectedPreset = preset)
        }

        override suspend fun updateCustomColors(colors: com.example.data.IndicatorPaletteColors) {
            state.value = state.value.copy(
                selectedPreset = com.example.data.IndicatorPalettePreset.CUSTOM,
                customColors = colors,
            )
        }

        override suspend fun resetToClassic() {
            state.value = state.value.copy(selectedPreset = com.example.data.IndicatorPalettePreset.CLASSIC)
        }

        override suspend fun selectBatteryStyle(style: com.example.data.BatteryIndicatorStyle) {
            state.value = state.value.copy(batteryStyle = style)
        }

        override suspend fun selectWifiStyle(style: com.example.data.SignalIndicatorStyle) {
            state.value = state.value.copy(wifiStyle = style)
        }

        override suspend fun selectMobileSignalStyle(style: com.example.data.SignalIndicatorStyle) {
            state.value = state.value.copy(mobileSignalStyle = style)
        }

        override suspend fun updateBatteryPreviewPercent(percent: Int) {
            state.value = state.value.copy(batteryPreviewPercent = percent.coerceIn(0, 100))
        }

        override suspend fun updateWifiPreviewPercent(percent: Int) {
            state.value = state.value.copy(wifiPreviewPercent = percent.coerceIn(0, 100))
        }

        override suspend fun updateMobilePreviewPercent(percent: Int) {
            state.value = state.value.copy(mobilePreviewPercent = percent.coerceIn(0, 100))
        }
    }

    private class FakeFontSettingsRepository : com.example.data.FontSettingsRepository {
        private val state = MutableStateFlow(com.example.data.LauncherFontSettings())
        override val settings: Flow<com.example.data.LauncherFontSettings> = state

        override suspend fun selectFont(option: com.example.data.LauncherFontOption) {
            state.value = state.value.copy(fontOption = option)
        }

        override suspend fun updateFontColor(color: androidx.compose.ui.graphics.Color) {
            state.value = state.value.copy(fontColor = color)
        }

        override suspend fun selectTextStyle(style: com.example.data.LauncherTextStyle) {
            state.value = state.value.copy(textStyle = style)
        }

        override suspend fun updateTextStyleStrength(strength: Float) {
            state.value = state.value.copy(
                textStyleStrength = strength.coerceIn(
                    com.example.data.MIN_TEXT_STYLE_STRENGTH,
                    com.example.data.MAX_TEXT_STYLE_STRENGTH,
                ),
            )
        }

        override suspend fun resetToDefault() {
            state.value = state.value.copy(
                fontOption = com.example.data.LauncherFontOption.DEFAULT,
                fontColor = PureWhite,
                textStyle = com.example.data.LauncherTextStyle.NONE,
                textStyleStrength = com.example.data.DEFAULT_TEXT_STYLE_STRENGTH,
            )
        }

        override suspend fun updateAlphabetSettings(textSizeSp: Float, touchWidthDp: Float) {
            state.value = state.value.copy(
                alphabetTextSizeSp = textSizeSp.coerceIn(
                    com.example.data.MIN_ALPHABET_TEXT_SIZE_SP,
                    com.example.data.MAX_ALPHABET_TEXT_SIZE_SP,
                ),
                alphabetTouchWidthDp = touchWidthDp.coerceIn(
                    com.example.data.MIN_ALPHABET_TOUCH_WIDTH_DP,
                    com.example.data.MAX_ALPHABET_TOUCH_WIDTH_DP,
                ),
            )
        }

        override suspend fun updateAlphabetVibration(enabled: Boolean) {
            state.value = state.value.copy(alphabetVibrationEnabled = enabled)
        }

        override suspend fun resetAlphabetSettings() {
            state.value = state.value.copy(
                alphabetTextSizeSp = com.example.data.DEFAULT_ALPHABET_TEXT_SIZE_SP,
                alphabetTouchWidthDp = com.example.data.DEFAULT_ALPHABET_TOUCH_WIDTH_DP,
                alphabetVibrationEnabled = com.example.data.DEFAULT_ALPHABET_VIBRATION_ENABLED,
            )
        }
    }

    private class FakeClockSettingsRepository : com.example.data.ClockSettingsRepository {
        private val state = MutableStateFlow(com.example.data.ClockSettings())
        override val settings: Flow<com.example.data.ClockSettings> = state

        override suspend fun set12Hour(enabled: Boolean) {
            state.value = state.value.copy(is12Hour = enabled)
        }

        override suspend fun setShowSeconds(enabled: Boolean) {
            state.value = state.value.copy(showSeconds = enabled)
        }

        override suspend fun setShowDateNearClock(enabled: Boolean) {
            state.value = state.value.copy(showDateNearClock = enabled)
        }

        override suspend fun resetToDefault() {
            state.value = com.example.data.ClockSettings()
        }
    }
}
