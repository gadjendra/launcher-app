package com.example

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.AndroidAppsRepository
import com.example.data.AppsRepository
import com.example.data.DeviceStatus
import com.example.data.OtherLauncher
import com.example.data.filterOtherLaunchers
import com.example.model.InstalledApp
import com.example.ui.LauncherScreen
import com.example.ui.LauncherViewModel
import com.example.ui.theme.VoidHomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ru-w360dp-h640dp-xhdpi")
class SwitchLauncherRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeSwitchAppsRepository(
        private val otherLaunchers: List<OtherLauncher> = emptyList(),
        private val launchOtherResult: Boolean = true,
    ) : AppsRepository {
        override val homeAppKeys: Flow<List<String>> = MutableStateFlow(emptyList())
        val launchedOtherLaunchers = mutableListOf<OtherLauncher>()

        override suspend fun loadInstalledApps(): List<InstalledApp> = emptyList()
        override suspend fun addHomeApp(componentKey: String): Boolean = false
        override suspend fun removeHomeApp(componentKey: String) {}
        override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {}
        override fun launchApp(app: InstalledApp): Boolean = true
        override fun openAppInfo(packageName: String) {}
        override fun uninstallApp(packageName: String) {}
        override fun isDefaultLauncher(): Boolean = true
        override fun openHomeSettings() {}

        override fun findOtherLaunchers(): List<OtherLauncher> = otherLaunchers

        override fun launchOtherLauncher(launcher: OtherLauncher): Boolean {
            launchedOtherLaunchers += launcher
            return launchOtherResult
        }
    }

    private fun setUpLauncherScreen(viewModel: LauncherViewModel) {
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
                    onRequestSwitchToOtherLauncher = viewModel::requestSwitchToOtherLauncher,
                    onSelectOtherLauncher = viewModel::launchOtherLauncher,
                    onDismissOtherLauncherDialog = viewModel::dismissOtherLauncherDialog,
                    onDismissOtherLauncherError = viewModel::dismissOtherLauncherError,
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `single other launcher launches immediately on requestSwitchToOtherLauncher without chooser dialog`() {
        val trebuchet = OtherLauncher(
            packageName = "org.lineageos.trebuchet",
            activityName = "com.android.launcher3.Launcher",
            label = "Trebuchet",
        )
        val fakeRepo = FakeSwitchAppsRepository(otherLaunchers = listOf(trebuchet))
        val viewModel = LauncherViewModel(repository = fakeRepo)
        setUpLauncherScreen(viewModel)

        viewModel.requestSwitchToOtherLauncher()
        composeRule.waitForIdle()

        assertEquals(listOf(trebuchet), fakeRepo.launchedOtherLaunchers)
        assertNull(viewModel.uiState.value.otherLauncherChoices)
        assertFalse(viewModel.uiState.value.otherLauncherNotFoundError)
        assertEquals(0, composeRule.onAllNodesWithTag("launcher_choice_dialog").fetchSemanticsNodes().size)
    }

    @Test
    fun `two other launchers open chooser dialog and tapping item launches selected launcher`() {
        val launcherA = OtherLauncher(
            packageName = "com.miui.home",
            activityName = "com.miui.home.launcher.Launcher",
            label = "System Launcher",
        )
        val launcherB = OtherLauncher(
            packageName = "org.lineageos.trebuchet",
            activityName = "com.android.launcher3.Launcher",
            label = "Trebuchet",
        )
        val fakeRepo = FakeSwitchAppsRepository(otherLaunchers = listOf(launcherA, launcherB))
        val viewModel = LauncherViewModel(repository = fakeRepo)
        setUpLauncherScreen(viewModel)

        viewModel.requestSwitchToOtherLauncher()
        composeRule.waitForIdle()

        assertTrue(fakeRepo.launchedOtherLaunchers.isEmpty())
        composeRule.onNodeWithTag("launcher_choice_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("launcher_choice_title").assertIsDisplayed()
        composeRule.onNodeWithText("Выберите лаунчер").assertIsDisplayed()
        composeRule.onNodeWithTag("launcher_choice_item_${launcherA.packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("launcher_choice_item_${launcherB.packageName}").assertIsDisplayed()

        // Tapping cancel closes dialog without launching
        composeRule.onNodeWithTag("launcher_choice_cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("launcher_choice_dialog").fetchSemanticsNodes().size)
        assertTrue(fakeRepo.launchedOtherLaunchers.isEmpty())

        // Re-open chooser and select launcherB
        viewModel.requestSwitchToOtherLauncher()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("launcher_choice_item_${launcherB.packageName}").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(launcherB), fakeRepo.launchedOtherLaunchers)
        assertEquals(0, composeRule.onAllNodesWithTag("launcher_choice_dialog").fetchSemanticsNodes().size)
    }

    @Test
    fun `no other launchers found shows snackbar message`() {
        val fakeRepo = FakeSwitchAppsRepository(otherLaunchers = emptyList())
        val viewModel = LauncherViewModel(repository = fakeRepo)
        setUpLauncherScreen(viewModel)

        viewModel.requestSwitchToOtherLauncher()
        composeRule.waitForIdle()

        assertTrue(fakeRepo.launchedOtherLaunchers.isEmpty())
        composeRule.onNodeWithText("Другие лаунчеры не найдены").assertIsDisplayed()
    }

    @Test
    fun `settings hub places switch launcher row right after wallpaper and invokes callback closing hub`() {
        val trebuchet = OtherLauncher(
            packageName = "org.lineageos.trebuchet",
            activityName = "com.android.launcher3.Launcher",
            label = "Trebuchet",
        )
        val fakeRepo = FakeSwitchAppsRepository(otherLaunchers = listOf(trebuchet))
        val viewModel = LauncherViewModel(repository = fakeRepo)
        setUpLauncherScreen(viewModel)

        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_dialog").assertIsDisplayed()

        val wallpaperBounds = composeRule.onNodeWithTag("settings_hub_row_wallpaper")
            .performScrollTo()
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val switchBounds = composeRule.onNodeWithTag("settings_hub_row_switch_launcher")
            .performScrollTo()
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val aboutBounds = composeRule.onNodeWithTag("settings_hub_row_about")
            .performScrollTo()
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot

        val wallpaperBoundsNow = composeRule.onNodeWithTag("settings_hub_row_wallpaper").fetchSemanticsNode().boundsInRoot
        val switchBoundsNow = composeRule.onNodeWithTag("settings_hub_row_switch_launcher").fetchSemanticsNode().boundsInRoot
        assertTrue(wallpaperBoundsNow.bottom <= switchBoundsNow.top)
        assertTrue(switchBoundsNow.bottom <= aboutBounds.top)
        assertTrue(wallpaperBounds.width > 0f && switchBounds.width > 0f)
        composeRule.onNodeWithText("Выйти в другой лаунчер").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_hub_row_switch_launcher").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("settings_hub_dialog").fetchSemanticsNodes().size)
        assertEquals(listOf(trebuchet), fakeRepo.launchedOtherLaunchers)
    }

    @Test
    fun `AndroidAppsRepository findOtherLaunchers excludes self, resolver, disabled, unexported, and duplicates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val shadowPm = Shadows.shadowOf(pm)

        fun makeHomeResolveInfo(
            pkg: String,
            act: String,
            label: String,
            exported: Boolean = true,
            enabled: Boolean = true,
            appEnabled: Boolean = true,
        ): ResolveInfo {
            val appInfo = ApplicationInfo().apply {
                packageName = pkg
                this.enabled = appEnabled
            }
            val actInfo = ActivityInfo().apply {
                packageName = pkg
                name = act
                this.exported = exported
                this.enabled = enabled
                this.applicationInfo = appInfo
            }
            return ResolveInfo().apply {
                activityInfo = actInfo
                nonLocalizedLabel = label
            }
        }

        val homeQueryIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val validA = makeHomeResolveInfo("org.lineageos.trebuchet", "com.android.launcher3.Launcher", "Trebuchet")
        val validBDup1 = makeHomeResolveInfo("com.alpha.home", "com.alpha.home.Main", "Alpha Home")
        val validBDup2 = makeHomeResolveInfo("com.alpha.home", "com.alpha.home.Main", "Alpha Home")
        val selfEntry = makeHomeResolveInfo(context.packageName, "com.example.MainActivity", "Void Home")
        val resolverEntry = makeHomeResolveInfo("android", "com.android.internal.app.ResolverActivity", "System Resolver")
        val resolverSubEntry = makeHomeResolveInfo("com.vendor.chooser", "com.vendor.chooser.ResolverActivity", "Chooser")
        val settingsFallbackEntry = makeHomeResolveInfo("com.android.settings", "com.android.settings.FallbackHome", "Settings")
        val settingsNestedFallbackEntry = makeHomeResolveInfo("com.android.settings", "com.android.settings.Settings\$FallbackHome", "Settings Fallback")
        val settingsPkgOtherEntry = makeHomeResolveInfo("com.android.settings", "com.android.settings.SomeOtherHome", "Settings Other")
        val shellNullHomeEntry = makeHomeResolveInfo("com.android.shell", "com.android.shell.NullHome", "Null Home")
        val unexportedEntry = makeHomeResolveInfo("com.hidden.home", "com.hidden.home.Hidden", "Hidden", exported = false)
        val disabledEntry = makeHomeResolveInfo("com.disabled.home", "com.disabled.home.Main", "Disabled", enabled = false)
        val disabledAppEntry = makeHomeResolveInfo("com.disabledapp.home", "com.disabledapp.home.Main", "Disabled App", appEnabled = false)

        @Suppress("DEPRECATION")
        shadowPm.addResolveInfoForIntent(
            homeQueryIntent,
            mutableListOf(
                validA,
                validBDup1,
                validBDup2,
                selfEntry,
                resolverEntry,
                resolverSubEntry,
                settingsFallbackEntry,
                settingsNestedFallbackEntry,
                settingsPkgOtherEntry,
                shellNullHomeEntry,
                unexportedEntry,
                disabledEntry,
                disabledAppEntry,
            ),
        )

        val repo = AndroidAppsRepository(context)
        val found = repo.findOtherLaunchers()

        assertEquals(
            listOf(
                OtherLauncher("com.alpha.home", "com.alpha.home.Main", "Alpha Home"),
                OtherLauncher("org.lineageos.trebuchet", "com.android.launcher3.Launcher", "Trebuchet"),
            ),
            found,
        )

        // Verify explicit launchOtherLauncher intent flags & component
        val component = ComponentName("org.lineageos.trebuchet", "com.android.launcher3.Launcher")
        shadowPm.addActivityIfNotPresent(component)
        shadowPm.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addCategory(Intent.CATEGORY_DEFAULT)
            },
        )
        val launched = repo.launchOtherLauncher(found[1])
        assertTrue(launched)

        val appShadow = Shadows.shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>())
        val startedIntent = appShadow.nextStartedActivity
        assertNotNull(startedIntent)
        assertEquals(Intent.ACTION_MAIN, startedIntent.action)
        assertTrue(startedIntent.hasCategory(Intent.CATEGORY_HOME))
        assertEquals(component, startedIntent.component)
        val expectedFlags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        assertEquals(expectedFlags, startedIntent.flags and expectedFlags)
    }

    @Test
    fun `filterOtherLaunchers removes FallbackHome, NullHome, and com_android_settings while keeping real launchers`() {
        val trebuchet = OtherLauncher(
            packageName = "org.lineageos.trebuchet",
            activityName = "com.android.launcher3.Launcher",
            label = "Trebuchet",
        )
        val mixed = listOf(
            OtherLauncher("com.android.settings", ".FallbackHome", "FallbackHome"),
            OtherLauncher("com.android.settings", ".Settings\$FallbackHome", "Settings Fallback"),
            OtherLauncher("com.android.shell", ".NullHome", "NullHome"),
            trebuchet,
        )

        assertEquals(listOf(trebuchet), filterOtherLaunchers(mixed))

        val clean = listOf(
            OtherLauncher("com.alpha.home", "com.alpha.home.Main", "Alpha Home"),
            trebuchet,
        )
        assertEquals(clean, filterOtherLaunchers(clean))
    }

    @Test
    fun `only service home stubs in PackageManager produce empty launcher list and show not found snackbar`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shadowPm = Shadows.shadowOf(context.packageManager)

        fun makeHomeResolveInfo(pkg: String, act: String, label: String): ResolveInfo {
            val appInfo = ApplicationInfo().apply {
                packageName = pkg
                enabled = true
            }
            val actInfo = ActivityInfo().apply {
                packageName = pkg
                name = act
                exported = true
                enabled = true
                applicationInfo = appInfo
            }
            return ResolveInfo().apply {
                activityInfo = actInfo
                nonLocalizedLabel = label
            }
        }

        val homeQueryIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        @Suppress("DEPRECATION")
        shadowPm.addResolveInfoForIntent(
            homeQueryIntent,
            mutableListOf(
                makeHomeResolveInfo(context.packageName, "com.example.MainActivity", "Void Home"),
                makeHomeResolveInfo("com.android.settings", "com.android.settings.FallbackHome", "Settings"),
                makeHomeResolveInfo("com.android.shell", "com.android.shell.NullHome", "NullHome"),
            ),
        )

        val repo = AndroidAppsRepository(context)
        assertTrue(repo.findOtherLaunchers().isEmpty())

        val viewModel = LauncherViewModel(repository = repo)
        setUpLauncherScreen(viewModel)

        viewModel.requestSwitchToOtherLauncher()
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("launcher_choice_dialog").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Другие лаунчеры не найдены").assertIsDisplayed()
    }
}
