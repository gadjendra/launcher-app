package com.example

import android.view.View
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.example.data.AppsRepository
import com.example.data.DeviceStatus
import com.example.data.OtherLauncher
import com.example.model.InstalledApp
import com.example.ui.DEAD_ZONE_LEFT_DP
import com.example.ui.HOLD_AT_THRESHOLD_MS
import com.example.ui.HOLD_HYSTERESIS_DP
import com.example.ui.LauncherScreen
import com.example.ui.LauncherViewModel
import com.example.ui.PULL_THRESHOLD_DP
import com.example.ui.TOUCH_JITTER_DP
import com.example.ui.theme.VoidHomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ru-w360dp-h640dp-xhdpi")
class HomeDeadZoneAndPullSwitchRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeGestureAppsRepository(
        private val apps: List<InstalledApp> = listOf(
            InstalledApp(
                label = "Alpha",
                packageName = "com.test.alpha",
                activityName = "MainActivity",
            ),
            InstalledApp(
                label = "Beta",
                packageName = "com.test.beta",
                activityName = "MainActivity",
            ),
            InstalledApp(
                label = "Gamma",
                packageName = "com.test.gamma",
                activityName = "MainActivity",
            ),
        ),
        homeKeys: List<String> = listOf("com.test.alpha/MainActivity"),
        private val otherLaunchers: List<OtherLauncher> = listOf(
            OtherLauncher(
                packageName = "org.lineageos.trebuchet",
                activityName = "com.android.launcher3.Launcher",
                label = "Trebuchet",
            ),
        ),
    ) : AppsRepository {
        override val homeAppKeys: Flow<List<String>> = MutableStateFlow(homeKeys)
        val launchedOtherLaunchers = mutableListOf<OtherLauncher>()
        val launchedApps = mutableListOf<InstalledApp>()

        override suspend fun loadInstalledApps(): List<InstalledApp> = apps
        override suspend fun addHomeApp(componentKey: String): Boolean = false
        override suspend fun removeHomeApp(componentKey: String) {}
        override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {}
        override fun launchApp(app: InstalledApp): Boolean {
            launchedApps += app
            return true
        }
        override fun openAppInfo(packageName: String) {}
        override fun uninstallApp(packageName: String) {}
        override fun isDefaultLauncher(): Boolean = true
        override fun openHomeSettings() {}
        override fun findOtherLaunchers(): List<OtherLauncher> = otherLaunchers
        override fun launchOtherLauncher(launcher: OtherLauncher): Boolean {
            launchedOtherLaunchers += launcher
            return true
        }
    }

    private fun setUpScreen(
        repo: FakeGestureAppsRepository = FakeGestureAppsRepository(),
        isImeVisibleOverride: Boolean? = null,
        onHideImeHard: (View) -> Unit = {},
        onRequestSwitchOverride: (() -> Unit)? = null,
    ): LauncherViewModel {
        val viewModel = LauncherViewModel(repository = repo)
        composeRule.setContent {
            VoidHomeTheme {
                val state by viewModel.uiState.collectAsState()
                LauncherScreen(
                    uiState = state,
                    deviceStatus = DeviceStatus(),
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
                    onRequestSwitchToOtherLauncher = onRequestSwitchOverride
                        ?: viewModel::requestSwitchToOtherLauncher,
                    onSelectOtherLauncher = viewModel::launchOtherLauncher,
                    onDismissOtherLauncherDialog = viewModel::dismissOtherLauncherDialog,
                    onDismissOtherLauncherError = viewModel::dismissOtherLauncherError,
                    isImeVisibleOverride = isImeVisibleOverride,
                    onHideImeHard = onHideImeHard,
                )
            }
        }
        composeRule.waitForIdle()
        return viewModel
    }

    @Test
    fun `versionCode is 38 and versionName is new38`() {
        assertEquals(38, BuildConfig.VERSION_CODE)
        assertEquals("new38", BuildConfig.VERSION_NAME)
    }

    @Test
    fun `long press in left dead zone near alphabet rail does not open wallpaper dialog`() {
        setUpScreen()
        val density = composeRule.density.density
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot

        val leftDeadZoneRootX = railBounds.left - (DEAD_ZONE_LEFT_DP.value * 0.5f * density)
        val safeRootY = railBounds.top + 32f * density
        val localOffset = Offset(
            x = leftDeadZoneRootX - emptyBounds.left,
            y = safeRootY - emptyBounds.top,
        )

        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            longClick(localOffset)
        }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("wallpaper_dialog").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("niagara_bucket_popup").fetchSemanticsNodes().size)
    }

    @Test
    fun `long press in right strip beside alphabet rail does not open wallpaper dialog`() {
        setUpScreen()
        val density = composeRule.density.density
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot

        val rightDeadZoneRootX = railBounds.right + 10f * density
        val safeRootY = railBounds.top + 32f * density
        assertTrue(
            "Right strip coordinate should lie inside empty space",
            rightDeadZoneRootX < emptyBounds.right,
        )
        val localOffset = Offset(
            x = rightDeadZoneRootX - emptyBounds.left,
            y = safeRootY - emptyBounds.top,
        )

        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            longClick(localOffset)
        }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("wallpaper_dialog").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("niagara_bucket_popup").fetchSemanticsNodes().size)
    }

    @Test
    fun `long press on empty space outside dead zone still opens wallpaper dialog`() {
        setUpScreen()

        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            longClick(Offset(20f, 20f))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_dialog").assertIsDisplayed()
    }

    @Test
    fun `short tap inside dead zone hides ime and does not open alphabet popup`() {
        var hideImeCount = 0
        setUpScreen(
            isImeVisibleOverride = true,
            onHideImeHard = { hideImeCount += 1 },
        )
        val density = composeRule.density.density
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot

        val leftDeadZoneRootX = railBounds.left - (DEAD_ZONE_LEFT_DP.value * 0.5f * density)
        val safeRootY = railBounds.top + 32f * density
        val localOffset = Offset(
            x = leftDeadZoneRootX - emptyBounds.left,
            y = safeRootY - emptyBounds.top,
        )

        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            click(localOffset)
        }
        composeRule.waitForIdle()

        assertTrue("Expected tap in dead zone to hide IME", hideImeCount >= 1)
        assertEquals(0, composeRule.onAllNodesWithTag("niagara_bucket_popup").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("wallpaper_dialog").fetchSemanticsNodes().size)
    }

    @Test
    fun `pull down below threshold shifts screen without switching launcher and springs back to zero`() {
        var switchRequests = 0
        val repo = FakeGestureAppsRepository()
        setUpScreen(
            repo = repo,
            onRequestSwitchOverride = {
                switchRequests += 1
            },
        )
        val density = composeRule.density.density
        val initialTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space")
            .fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail")
            .fetchSemanticsNode().boundsInRoot
        val appListBounds = composeRule.onNodeWithTag("home_app_list")
            .fetchSemanticsNode().boundsInRoot
        val safeRootX = (appListBounds.right + (railBounds.left - DEAD_ZONE_LEFT_DP.value * density)) * 0.5f
        assertTrue(
            "Expected empty space gap between app list (${appListBounds.right}) and dead zone (${railBounds.left - DEAD_ZONE_LEFT_DP.value * density})",
            safeRootX > appListBounds.right && safeRootX < railBounds.left - DEAD_ZONE_LEFT_DP.value * density,
        )
        val startOffset = Offset(safeRootX - emptyBounds.left, 40f)

        val subThresholdDy = (PULL_THRESHOLD_DP.value * 0.5f) * density
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(startOffset)
            moveBy(Offset(0f, subThresholdDy))
        }
        composeRule.waitForIdle()

        val shiftedTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Expected screen to shift downward during pull (initial=$initialTop, shifted=$shiftedTop)",
            shiftedTop > initialTop + 10f,
        )

        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            up()
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        val restoredTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(initialTop, restoredTop, 1.5f)
        assertEquals(0, switchRequests)
        assertTrue(repo.launchedOtherLaunchers.isEmpty())
    }

    @Test
    fun `pull down to threshold and hold 400ms switches launcher and resets screen shift`() {
        val repo = FakeGestureAppsRepository()
        setUpScreen(repo = repo)
        val density = composeRule.density.density
        val initialTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space")
            .fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail")
            .fetchSemanticsNode().boundsInRoot
        val appListBounds = composeRule.onNodeWithTag("home_app_list")
            .fetchSemanticsNode().boundsInRoot
        val safeRootX = (appListBounds.right + (railBounds.left - DEAD_ZONE_LEFT_DP.value * density)) * 0.5f
        val startOffset = Offset(safeRootX - emptyBounds.left, 40f)

        val thresholdPlusDy = (PULL_THRESHOLD_DP.value + 20f) * density
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(startOffset)
            moveBy(Offset(0f, thresholdPlusDy))
            advanceEventTime(HOLD_AT_THRESHOLD_MS + 50L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        assertEquals(1, repo.launchedOtherLaunchers.size)
        val restoredTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(initialTop, restoredTop, 1.5f)
    }

    @Test
    fun `pull down to threshold without 400ms hold does not switch launcher`() {
        var switchRequests = 0
        val repo = FakeGestureAppsRepository()
        setUpScreen(
            repo = repo,
            onRequestSwitchOverride = { switchRequests += 1 },
        )
        val density = composeRule.density.density
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space")
            .fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail")
            .fetchSemanticsNode().boundsInRoot
        val appListBounds = composeRule.onNodeWithTag("home_app_list")
            .fetchSemanticsNode().boundsInRoot
        val safeRootX = (appListBounds.right + (railBounds.left - DEAD_ZONE_LEFT_DP.value * density)) * 0.5f
        val startOffset = Offset(safeRootX - emptyBounds.left, 40f)

        val thresholdPlusDy = (PULL_THRESHOLD_DP.value + 20f) * density
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(startOffset)
            moveBy(Offset(0f, thresholdPlusDy))
            advanceEventTime(100L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        assertEquals(0, switchRequests)
        assertTrue(repo.launchedOtherLaunchers.isEmpty())
    }

    @Test
    fun `pull down does not trigger during active search or open alphabet popup`() {
        var switchRequests = 0
        val repo = FakeGestureAppsRepository()
        val viewModel = setUpScreen(
            repo = repo,
            onRequestSwitchOverride = { switchRequests += 1 },
        )
        val density = composeRule.density.density
        val thresholdPlusDy = (PULL_THRESHOLD_DP.value + 20f) * density
        val initialTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space")
            .fetchSemanticsNode().boundsInRoot
        val centerTopOffset = Offset(emptyBounds.width * 0.5f, 40f)

        // Case 1: Active search -> pull down must not trigger launcher switch or shift screen
        viewModel.onSearchQueryChange("Al")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(centerTopOffset)
            moveBy(Offset(0f, thresholdPlusDy))
        }
        composeRule.waitForIdle()
        assertEquals(
            initialTop,
            composeRule.onNodeWithTag("home_content_scaffold").fetchSemanticsNode().boundsInRoot.top,
            0.5f,
        )
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            advanceEventTime(HOLD_AT_THRESHOLD_MS + 50L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0, switchRequests)

        // Case 2: Open alphabet popup -> pull down must not trigger launcher switch or shift screen
        viewModel.clearSearch()
        composeRule.waitForIdle()
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(railBounds.width * 0.5f, railBounds.height * 0.5f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(centerTopOffset)
            moveBy(Offset(0f, thresholdPlusDy))
        }
        composeRule.waitForIdle()
        assertEquals(
            initialTop,
            composeRule.onNodeWithTag("home_content_scaffold").fetchSemanticsNode().boundsInRoot.top,
            0.5f,
        )
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            advanceEventTime(HOLD_AT_THRESHOLD_MS + 50L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0, switchRequests)
    }

    @Test
    fun `long press on empty space with finger jitter inside 20dp opens wallpaper dialog`() {
        setUpScreen()
        val density = composeRule.density.density
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val appListBounds = composeRule.onNodeWithTag("home_app_list").fetchSemanticsNode().boundsInRoot
        val safeRootX = (appListBounds.right + (railBounds.left - DEAD_ZONE_LEFT_DP.value * density)) * 0.5f
        val startOffset = Offset(safeRootX - emptyBounds.left, 60f * density)

        assertTrue(TOUCH_JITTER_DP.value >= 20f)
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(startOffset)
            advanceEventTime(120L)
            moveBy(Offset(9f * density, 6f * density))
            advanceEventTime(120L)
            moveBy(Offset(-18f * density, -2f * density))
            advanceEventTime(120L)
            moveBy(Offset(14f * density, -10f * density))
            advanceEventTime(150L)
            up()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_dialog").assertIsDisplayed()
    }

    @Test
    fun `dragging past 20dp sideways or upward cancels wallpaper long press without pull switch`() {
        var switchRequests = 0
        val repo = FakeGestureAppsRepository()
        setUpScreen(
            repo = repo,
            onRequestSwitchOverride = { switchRequests += 1 },
        )
        val density = composeRule.density.density
        val initialTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val appListBounds = composeRule.onNodeWithTag("home_app_list").fetchSemanticsNode().boundsInRoot
        val safeRootX = (appListBounds.right + (railBounds.left - DEAD_ZONE_LEFT_DP.value * density)) * 0.5f

        // Sideways drag (40dp)
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(Offset(safeRootX - emptyBounds.left, 80f * density))
            moveBy(Offset(40f * density, 0f))
            advanceEventTime(450L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("wallpaper_dialog").fetchSemanticsNodes().size)
        assertEquals(0, switchRequests)
        assertEquals(
            initialTop,
            composeRule.onNodeWithTag("home_content_scaffold").fetchSemanticsNode().boundsInRoot.top,
            0.5f,
        )

        // Upward drag (40dp)
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(Offset(safeRootX - emptyBounds.left, 120f * density))
            moveBy(Offset(0f, -40f * density))
            advanceEventTime(450L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("wallpaper_dialog").fetchSemanticsNodes().size)
        assertEquals(0, switchRequests)
        assertEquals(
            initialTop,
            composeRule.onNodeWithTag("home_content_scaffold").fetchSemanticsNode().boundsInRoot.top,
            0.5f,
        )
    }

    @Test
    fun `pull down with 10dp jitter around 130dp threshold still triggers launcher switch after 400ms`() {
        val repo = FakeGestureAppsRepository()
        setUpScreen(repo = repo)
        val density = composeRule.density.density
        val initialTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val appListBounds = composeRule.onNodeWithTag("home_app_list").fetchSemanticsNode().boundsInRoot
        val safeRootX = (appListBounds.right + (railBounds.left - DEAD_ZONE_LEFT_DP.value * density)) * 0.5f
        val startOffset = Offset(safeRootX - emptyBounds.left, 40f)

        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(startOffset)
            moveBy(Offset(0f, (PULL_THRESHOLD_DP.value + 2f) * density))
            advanceEventTime(150L)
            // Dip 10dp below PULL_THRESHOLD_DP (still within HOLD_HYSTERESIS_DP = 24dp)
            moveBy(Offset(0f, -12f * density))
            advanceEventTime(150L)
            // Jitter back down past threshold
            moveBy(Offset(0f, 20f * density))
            advanceEventTime(160L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        assertEquals(1, repo.launchedOtherLaunchers.size)
        assertEquals(
            initialTop,
            composeRule.onNodeWithTag("home_content_scaffold").fetchSemanticsNode().boundsInRoot.top,
            1.5f,
        )
    }

    @Test
    fun `pull down returning above 24dp hysteresis resets timer and does not switch launcher`() {
        var switchRequests = 0
        val repo = FakeGestureAppsRepository()
        setUpScreen(
            repo = repo,
            onRequestSwitchOverride = { switchRequests += 1 },
        )
        val density = composeRule.density.density
        val initialTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val appListBounds = composeRule.onNodeWithTag("home_app_list").fetchSemanticsNode().boundsInRoot
        val safeRootX = (appListBounds.right + (railBounds.left - DEAD_ZONE_LEFT_DP.value * density)) * 0.5f
        val startOffset = Offset(safeRootX - emptyBounds.left, 40f)

        assertTrue(HOLD_HYSTERESIS_DP.value >= 24f)
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(startOffset)
            // Reach threshold (135dp) and hold 260ms (< 400ms)
            moveBy(Offset(0f, (PULL_THRESHOLD_DP.value + 5f) * density))
            advanceEventTime(260L)
            // Return above (PULL_THRESHOLD_DP - HOLD_HYSTERESIS_DP = 106dp) to 100dp -> timer must reset
            moveBy(Offset(0f, -35f * density))
            advanceEventTime(300L)
            // Return down to 135dp for only 200ms (< 400ms): would fire if timer hadn't reset!
            moveBy(Offset(0f, 35f * density))
            advanceEventTime(200L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        assertEquals(0, switchRequests)
        assertTrue(repo.launchedOtherLaunchers.isEmpty())
        assertEquals(
            initialTop,
            composeRule.onNodeWithTag("home_content_scaffold").fetchSemanticsNode().boundsInRoot.top,
            1.5f,
        )
    }

    private fun mixedLengthRepo(): Pair<FakeGestureAppsRepository, InstalledApp> {
        val shortApp = InstalledApp(
            label = "Go",
            packageName = "com.test.go",
            activityName = "MainActivity",
        )
        val longApp = InstalledApp(
            label = "Very Long Application Name That Extends Wide",
            packageName = "com.test.longname",
            activityName = "MainActivity",
        )
        val midApp = InstalledApp(
            label = "Notes",
            packageName = "com.test.notes",
            activityName = "MainActivity",
        )
        val repo = FakeGestureAppsRepository(
            apps = listOf(shortApp, longApp, midApp),
            homeKeys = listOf(
                shortApp.componentKey,
                longApp.componentKey,
                midApp.componentKey,
            ),
        )
        return repo to shortApp
    }

    @Test
    fun `long press inside app list bounds to the right of short name opens wallpaper dialog`() {
        val (repo, shortApp) = mixedLengthRepo()
        setUpScreen(repo = repo)
        val density = composeRule.density.density
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot
        val appListBounds = composeRule.onNodeWithTag("home_app_list").fetchSemanticsNode().boundsInRoot
        val shortRowBounds = composeRule.onNodeWithTag("home_item_${shortApp.packageName}")
            .fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val deadZoneLeft = railBounds.left - DEAD_ZONE_LEFT_DP.value * density

        val targetRootX = (shortRowBounds.right + appListBounds.right) * 0.5f
        val targetRootY = shortRowBounds.center.y
        assertTrue("Expected space to the right of short row inside appList", targetRootX > shortRowBounds.right + 4f)
        assertTrue("Expected target inside home_app_list horizontal bounds", targetRootX < appListBounds.right)
        assertTrue("Expected target left of alphabet dead zone", targetRootX < deadZoneLeft)

        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            longClick(Offset(targetRootX - emptyBounds.left, targetRootY - emptyBounds.top))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_dialog").assertIsDisplayed()
    }

    @Test
    fun `long press inside app list beside short name with jitter and 8 to 16px vertical drift opens wallpaper dialog`() {
        val (repo, shortApp) = mixedLengthRepo()
        setUpScreen(repo = repo)
        val density = composeRule.density.density
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot
        val appListBounds = composeRule.onNodeWithTag("home_app_list").fetchSemanticsNode().boundsInRoot
        val shortRowBounds = composeRule.onNodeWithTag("home_item_${shortApp.packageName}")
            .fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val deadZoneLeft = railBounds.left - DEAD_ZONE_LEFT_DP.value * density

        val targetRootX = (shortRowBounds.right + appListBounds.right) * 0.5f
        val targetRootY = shortRowBounds.center.y
        assertTrue(targetRootX > shortRowBounds.right + 4f)
        assertTrue(targetRootX < appListBounds.right)
        assertTrue(targetRootX < deadZoneLeft)

        val startOffset = Offset(targetRootX - emptyBounds.left, targetRootY - emptyBounds.top)
        // At density 2.0 (xhdpi), touchSlop is 8dp = 16px while TOUCH_JITTER_DP is 20dp = 40px.
        // Move 12px vertically (within 8-16px), then +6px more (total dy = 18px > touchSlop), then settle to +14px.
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(startOffset)
            advanceEventTime(100L)
            moveBy(Offset(4f, 12f))
            advanceEventTime(100L)
            moveBy(Offset(-6f, 6f))
            advanceEventTime(100L)
            moveBy(Offset(3f, -4f))
            advanceEventTime(160L)
            up()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_dialog").assertIsDisplayed()
    }

    @Test
    fun `pull down with hold inside app list bounds beside short name switches launcher`() {
        val (repo, shortApp) = mixedLengthRepo()
        setUpScreen(repo = repo)
        val density = composeRule.density.density
        val initialTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        val emptyBounds = composeRule.onNodeWithTag("home_empty_space").fetchSemanticsNode().boundsInRoot
        val appListBounds = composeRule.onNodeWithTag("home_app_list").fetchSemanticsNode().boundsInRoot
        val shortRowBounds = composeRule.onNodeWithTag("home_item_${shortApp.packageName}")
            .fetchSemanticsNode().boundsInRoot
        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val deadZoneLeft = railBounds.left - DEAD_ZONE_LEFT_DP.value * density

        val targetRootX = (shortRowBounds.right + appListBounds.right) * 0.5f
        val targetRootY = shortRowBounds.center.y
        assertTrue(targetRootX > shortRowBounds.right + 4f)
        assertTrue(targetRootX < appListBounds.right)
        assertTrue(targetRootX < deadZoneLeft)

        val startOffset = Offset(targetRootX - emptyBounds.left, targetRootY - emptyBounds.top)
        val thresholdPlusDy = (PULL_THRESHOLD_DP.value + 20f) * density
        composeRule.onNodeWithTag("home_empty_space").performTouchInput {
            down(startOffset)
            moveBy(Offset(0f, thresholdPlusDy))
            advanceEventTime(HOLD_AT_THRESHOLD_MS + 50L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        assertEquals(1, repo.launchedOtherLaunchers.size)
        val restoredTop = composeRule.onNodeWithTag("home_content_scaffold")
            .fetchSemanticsNode().boundsInRoot.top
        assertEquals(initialTop, restoredTop, 1.5f)
    }

    @Test
    fun `long press directly on app row opens app menu instead of wallpaper dialog`() {
        val (repo, shortApp) = mixedLengthRepo()
        val viewModel = setUpScreen(repo = repo)

        composeRule.onNodeWithTag("home_item_${shortApp.packageName}").performTouchInput {
            longClick()
        }
        composeRule.waitForIdle()

        assertEquals(shortApp.componentKey, viewModel.uiState.value.selectedAppForMenu?.componentKey)
        assertEquals(0, composeRule.onAllNodesWithTag("wallpaper_dialog").fetchSemanticsNodes().size)
    }

    @Test
    fun `short tap directly on app row launches app`() {
        val (repo, shortApp) = mixedLengthRepo()
        setUpScreen(repo = repo)

        composeRule.onNodeWithTag("home_item_${shortApp.packageName}").performTouchInput {
            click()
        }
        composeRule.waitForIdle()

        assertEquals(listOf(shortApp.componentKey), repo.launchedApps.map { it.componentKey })
        assertEquals(0, composeRule.onAllNodesWithTag("wallpaper_dialog").fetchSemanticsNodes().size)
    }

    @Test
    fun `alphabet popup list remains vertically scrollable`() {
        val zebraApps = (1..20).map { idx ->
            val padded = idx.toString().padStart(2, '0')
            InstalledApp(
                label = "Zebra $padded",
                packageName = "com.test.zebra$padded",
                activityName = "MainActivity",
            )
        }
        val repo = FakeGestureAppsRepository(
            apps = zebraApps,
            homeKeys = listOf(zebraApps.first().componentKey),
        )
        setUpScreen(repo = repo)

        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(railBounds.width * 0.5f, railBounds.height * 0.5f))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("popup_app_com.test.zebra01").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("popup_app_com.test.zebra20").fetchSemanticsNodes().size)

        repeat(3) {
            composeRule.onNodeWithTag("niagara_bucket_popup").performTouchInput {
                swipeUp()
            }
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithTag("popup_app_com.test.zebra20").assertIsDisplayed()
    }
}
