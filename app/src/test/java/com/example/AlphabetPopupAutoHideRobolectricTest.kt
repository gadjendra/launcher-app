package com.example

import android.content.Context
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppsRepository
import com.example.data.DefaultFontSettingsRepository
import com.example.data.DefaultGesturesHintRepository
import com.example.data.DefaultLanguageRepository
import com.example.data.DeviceStatus
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.ui.ALPHABET_POPUP_AUTO_HIDE_MS
import com.example.ui.LauncherScreen
import com.example.ui.LauncherViewModel
import com.example.ui.resolveAlphabetPopupAutoHideTimeoutMs
import com.example.ui.theme.VoidHomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ru-w360dp-h640dp-xhdpi")
class AlphabetPopupAutoHideRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeAppsRepo(
        private val apps: List<InstalledApp>,
        initialHomeKeys: List<String>,
    ) : AppsRepository {
        private val homeKeys = MutableStateFlow(initialHomeKeys)
        private val iconStyle = MutableStateFlow(HomeIconStyle.MONOGRAM)

        override val homeAppKeys: Flow<List<String>> = homeKeys
        override val homeIconStyle: Flow<HomeIconStyle> = iconStyle
        override suspend fun loadInstalledApps(): List<InstalledApp> = apps
        override suspend fun addHomeApp(componentKey: String): Boolean {
            if (componentKey !in homeKeys.value) {
                homeKeys.value = homeKeys.value + componentKey
            }
            return true
        }

        override suspend fun removeHomeApp(componentKey: String) {
            homeKeys.value = homeKeys.value.filterNot { it == componentKey }
        }

        override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {
            homeKeys.value = orderedKeys
        }

        override suspend fun setHomeIconStyle(style: HomeIconStyle) {
            iconStyle.value = style
        }

        override fun launchApp(app: InstalledApp): Boolean = true
        override fun openAppInfo(packageName: String) {}
        override fun uninstallApp(packageName: String) {}
        override fun isDefaultLauncher(): Boolean = true
        override fun openHomeSettings() {}
    }

    private fun buildSampleApps(aCount: Int = 20): List<InstalledApp> {
        val alphaApps = (1..aCount).map { idx ->
            val padded = idx.toString().padStart(2, '0')
            InstalledApp("Alpha $padded", "com.alpha.app$padded", "Main")
        }
        return alphaApps + listOf(
            InstalledApp("Pinned Home", "com.pinned.home", "Main"),
            InstalledApp("Zulu App", "com.zulu.app", "Main"),
        )
    }

    private fun setUpScreen(
        apps: List<InstalledApp> = buildSampleApps(),
        homeKeys: List<String> = listOf("com.pinned.home/Main"),
        lifecycleOwner: LifecycleOwner? = null,
    ): LauncherViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = DefaultFontSettingsRepository(context)
        val langRepo = DefaultLanguageRepository(context) { Locale("ru", "RU") }
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }
        val viewModel = LauncherViewModel(
            repository = FakeAppsRepo(apps, homeKeys),
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = langRepo,
        )
        composeRule.setContent {
            val content = @androidx.compose.runtime.Composable {
                val state by viewModel.uiState.collectAsState()
                VoidHomeTheme(fontOption = state.fontSettings.fontOption) {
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
                    )
                }
            }
            if (lifecycleOwner != null) {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                    content()
                }
            } else {
                content()
            }
        }
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        return viewModel
    }

    private fun advanceVirtualTimeAndSettle(millis: Long) {
        composeRule.mainClock.advanceTimeBy(millis)
        composeRule.waitForIdle()
    }

    @Test
    fun `popup stays open while finger stays on alphabet rail and auto hides 10s after lift`() {
        setUpScreen()

        // Press and hold top of alphabet rail ('A') without releasing finger
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            down(Offset(centerX, top + 6f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        // Case (a): holding finger longer than 10s does NOT start or trigger auto-hide
        advanceVirtualTimeAndSettle(15_000L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("home_app_list").assertDoesNotExist()

        // Lift finger -> 10s countdown starts now
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput { up() }
        composeRule.waitForIdle()

        // Case (b): at 9s popup is still visible
        advanceVirtualTimeAndSettle(9_000L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("home_app_list").assertDoesNotExist()

        // After passing 10s + 150ms exit animation, popup closes cleanly and home list returns
        advanceVirtualTimeAndSettle(1_250L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
    }

    @Test
    fun `new touch on alphabet rail cancels running timer and restarts 10s after next lift`() {
        setUpScreen()

        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(centerX, top + 6f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        // Advance 7s, then press again on the rail
        advanceVirtualTimeAndSettle(7_000L)
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            down(Offset(centerX, bottom - 6f))
        }
        composeRule.waitForIdle()

        // Past original 10s while finger is still down -> stays open
        advanceVirtualTimeAndSettle(5_000L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        // Release -> fresh 10s starts
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput { up() }
        composeRule.waitForIdle()

        advanceVirtualTimeAndSettle(9_000L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        advanceVirtualTimeAndSettle(1_250L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
    }

    @Test
    fun `scrolling or touching popup app list resets 10s auto hide timer`() {
        setUpScreen(apps = buildSampleApps(aCount = 24))

        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(centerX, top + 6f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        // Advance 7s, then scroll the popup app list -> resets timer to full 10s
        advanceVirtualTimeAndSettle(7_000L)
        composeRule.onNodeWithTag("niagara_bucket_popup").performTouchInput {
            swipeUp(durationMillis = 120L)
        }
        composeRule.waitForIdle()

        // 7s after scroll (14s since opening): must still be open
        advanceVirtualTimeAndSettle(7_000L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        // Touch (down+up without scrolling) on popup list heading also resets timer for another 10s
        composeRule.onNodeWithTag("niagara_popup_heading", useUnmergedTree = true).performTouchInput {
            click()
        }
        composeRule.waitForIdle()

        advanceVirtualTimeAndSettle(9_000L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        advanceVirtualTimeAndSettle(1_250L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
    }

    @Test
    fun `open app actions menu prevents auto hide and closing menu restarts 10s timer`() {
        val viewModel = setUpScreen()

        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(centerX, top + 6f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        // Long-press an app in the popup to open AppActionsSheetContent
        composeRule.onNodeWithTag("popup_app_com.alpha.app01").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertNotNull(viewModel.uiState.value.selectedAppForMenu)
        composeRule.onNodeWithTag("sheet_add_to_home").assertIsDisplayed()

        // Case (d): even past 10s, popup stays open while menu is open
        advanceVirtualTimeAndSettle(15_000L)
        assertNotNull(viewModel.uiState.value.selectedAppForMenu)
        composeRule.onNodeWithTag("sheet_add_to_home").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("niagara_bucket_popup").fetchSemanticsNodes().isNotEmpty())

        // Dismiss menu -> 10s timer restarts cleanly from 0
        composeRule.runOnUiThread {
            viewModel.selectAppForMenu(null)
        }
        composeRule.waitForIdle()
        assertNull(viewModel.uiState.value.selectedAppForMenu)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        advanceVirtualTimeAndSettle(9_000L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        advanceVirtualTimeAndSettle(1_250L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()
    }

    @Test
    fun `manual tap outside closes popup immediately and inactive lifecycle cancels timer`() {
        val testLifecycleOwner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this).apply {
                currentState = Lifecycle.State.RESUMED
            }
            override val lifecycle: Lifecycle get() = registry
        }
        setUpScreen(lifecycleOwner = testLifecycleOwner)

        // Manual scrim dismiss closes immediately
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(centerX, top + 6f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        composeRule.onNodeWithTag("popup_dismiss_scrim").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
        composeRule.onNodeWithTag("home_app_list").assertIsDisplayed()

        // Re-open, move lifecycle away from RESUMED (e.g. backgrounded), advance >10s -> does not fire in background
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(centerX, top + 6f))
        }
        composeRule.waitForIdle()
        composeRule.runOnUiThread {
            testLifecycleOwner.registry.currentState = Lifecycle.State.STARTED
        }
        composeRule.waitForIdle()

        advanceVirtualTimeAndSettle(15_000L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()

        // Resume -> restarts 10s and closes afterward
        composeRule.runOnUiThread {
            testLifecycleOwner.registry.currentState = Lifecycle.State.RESUMED
        }
        composeRule.waitForIdle()
        advanceVirtualTimeAndSettle(10_250L)
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
    }

    @Test
    fun `resolveAlphabetPopupAutoHideTimeoutMs uses 10s baseline on pre-Q and Q+`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(10_000L, ALPHABET_POPUP_AUTO_HIDE_MS)
        assertEquals(
            ALPHABET_POPUP_AUTO_HIDE_MS,
            resolveAlphabetPopupAutoHideTimeoutMs(context, sdkInt = Build.VERSION_CODES.P),
        )
        assertEquals(
            ALPHABET_POPUP_AUTO_HIDE_MS,
            resolveAlphabetPopupAutoHideTimeoutMs(context, sdkInt = Build.VERSION_CODES.Q),
        )
    }
}
