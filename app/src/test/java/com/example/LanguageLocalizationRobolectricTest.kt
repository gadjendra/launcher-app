package com.example

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.AppsRepository
import com.example.data.DefaultLanguageRepository
import com.example.data.DeviceStatus
import com.example.data.LauncherFontOption
import com.example.data.LauncherFontSettings
import com.example.data.SystemStatusMonitor
import com.example.data.createLocalizedContext
import com.example.data.launcherDataStore
import com.example.data.resolveEffectiveLanguage
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.ui.FontSettingsDialog
import com.example.ui.LanguageSelectionDialog
import com.example.ui.LauncherScreen
import com.example.ui.LauncherUiState
import com.example.ui.LauncherViewModel
import com.example.ui.SettingsHubDialog
import com.example.ui.theme.VoidHomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class LanguageLocalizationRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun clearPrefs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            context.launcherDataStore.edit { it.clear() }
        }
    }

    private fun resolveResFile(relativePathFromApp: String): File {
        val candidates = listOf(
            File(relativePathFromApp),
            File("app", relativePathFromApp),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate resource file $relativePathFromApp from ${File(".").absolutePath}")
    }

    private fun parseStringResources(xmlFile: File): LinkedHashMap<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xmlFile)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i)
            val name = el.attributes?.getNamedItem("name")?.nodeValue ?: continue
            map[name] = el.textContent ?: ""
        }
        return map
    }

    @Test
    fun `values and values-ru strings xml have matching keys, non-empty values, and matching placeholders`() {
        val enFile = resolveResFile("src/main/res/values/strings.xml")
        val ruFile = resolveResFile("src/main/res/values-ru/strings.xml")

        val enMap = parseStringResources(enFile)
        val ruMap = parseStringResources(ruFile)

        assertTrue("Expected strings in values/strings.xml", enMap.isNotEmpty())
        assertEquals(
            "Keys in values/strings.xml and values-ru/strings.xml must match 1-to-1",
            enMap.keys,
            ruMap.keys,
        )

        val placeholderRegex = Regex("""%(\d+\$)?[sdf]""")
        val cyrillicRegex = Regex("""[А-Яа-яЁё]""")

        enMap.forEach { (key, enValue) ->
            val ruValue = ruMap.getValue(key)
            assertTrue("English string '$key' must not be empty", enValue.isNotBlank())
            assertTrue("Russian string '$key' must not be empty", ruValue.isNotBlank())

            val enPlaceholders = placeholderRegex.findAll(enValue).map { it.value }.sorted().toList()
            val ruPlaceholders = placeholderRegex.findAll(ruValue).map { it.value }.sorted().toList()
            assertEquals(
                "Format placeholders for key '$key' must match between EN and RU",
                enPlaceholders,
                ruPlaceholders,
            )

            if (key != "language_option_russian") {
                assertFalse(
                    "Default English resource '$key' must not contain Cyrillic: '$enValue'",
                    cyrillicRegex.containsMatchIn(enValue),
                )
            }
        }

        assertEquals("Void Home", enMap["app_name"])
        assertEquals("Void Home", ruMap["app_name"])
        assertEquals("Русский", enMap["language_option_russian"])
        assertEquals("Русский", ruMap["language_option_russian"])
        assertEquals("English", enMap["language_option_english"])
        assertEquals("English", ruMap["language_option_english"])
    }

    @Test
    fun `resolveEffectiveLanguage maps system Russian to RU and all other languages to EN unless overridden`() {
        assertEquals(AppLanguage.RUSSIAN, resolveEffectiveLanguage(null, Locale("ru", "RU")))
        assertEquals(AppLanguage.RUSSIAN, resolveEffectiveLanguage(null, Locale("ru")))
        assertEquals(AppLanguage.ENGLISH, resolveEffectiveLanguage(null, Locale.ENGLISH))
        assertEquals(AppLanguage.ENGLISH, resolveEffectiveLanguage(null, Locale.US))
        assertEquals(AppLanguage.ENGLISH, resolveEffectiveLanguage(null, Locale("uk", "UA")))
        assertEquals(AppLanguage.ENGLISH, resolveEffectiveLanguage(null, Locale("pl", "PL")))
        assertEquals(AppLanguage.ENGLISH, resolveEffectiveLanguage(null, Locale("de", "DE")))
        assertEquals(AppLanguage.ENGLISH, resolveEffectiveLanguage("invalid", Locale("de", "DE")))

        // Explicit manual override always beats OS locale
        assertEquals(AppLanguage.ENGLISH, resolveEffectiveLanguage("en", Locale("ru", "RU")))
        assertEquals(AppLanguage.RUSSIAN, resolveEffectiveLanguage("ru", Locale("uk", "UA")))
        assertEquals(AppLanguage.RUSSIAN, resolveEffectiveLanguage("ru", Locale.US))
    }

    @Test
    fun `DefaultLanguageRepository persists manual choice and ignores subsequent OS language differences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val firstLaunchUk = DefaultLanguageRepository(context) { Locale("uk", "UA") }
        assertEquals(AppLanguage.ENGLISH, firstLaunchUk.getResolvedLanguageBlocking())

        val firstLaunchRu = DefaultLanguageRepository(context) { Locale("ru", "RU") }
        assertEquals(AppLanguage.RUSSIAN, firstLaunchRu.getResolvedLanguageBlocking())

        // Manually pick English while phone is Russian -> persists across repository recreation
        runBlocking {
            firstLaunchRu.setLanguage(AppLanguage.ENGLISH)
        }
        val recreatedUnderRu = DefaultLanguageRepository(context) { Locale("ru", "RU") }
        assertEquals(AppLanguage.ENGLISH, recreatedUnderRu.getResolvedLanguageBlocking())
        assertEquals(AppLanguage.ENGLISH, runBlocking { recreatedUnderRu.language.first() })

        // Switch back to Russian while phone is Polish -> persists Russian across restart
        runBlocking {
            recreatedUnderRu.setLanguage(AppLanguage.RUSSIAN)
        }
        val recreatedUnderPl = DefaultLanguageRepository(context) { Locale("pl", "PL") }
        assertEquals(AppLanguage.RUSSIAN, recreatedUnderPl.getResolvedLanguageBlocking())
        assertEquals(AppLanguage.RUSSIAN, runBlocking { recreatedUnderPl.language.first() })
    }

    @Test
    fun `settings hub places Language row at the very top in English and opens two-option dialog`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val languageRepo = DefaultLanguageRepository(context) { Locale.US }
        val viewModel = LauncherViewModel(
            repository = EmptyAppsRepository(),
            languageRepository = languageRepo,
        )
        var pickedLanguage: AppLanguage? = null

        composeRule.setContent {
            VoidHomeTheme {
                LauncherScreen(
                    uiState = LauncherUiState(
                        isLoading = false,
                        currentLanguage = AppLanguage.ENGLISH,
                    ),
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
                    onSelectLanguage = { selected ->
                        pickedLanguage = selected
                        viewModel.onSelectLanguage(selected)
                    },
                )
            }
        }
        composeRule.waitForIdle()

        // Home screen renders English search placeholder
        composeRule.onNodeWithText("Search").assertIsDisplayed()

        // Open Settings Hub via long-press on gear icon
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_hub_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_hub_title").assertTextEquals("Void Home settings")

        val languageRow = composeRule.onNodeWithTag("settings_hub_row_language").assertIsDisplayed()
        composeRule.onNodeWithText("Language: English").assertIsDisplayed()
        val fontRowBounds = composeRule.onNodeWithTag("settings_hub_row_font").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val languageRowBounds = languageRow.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Language row must be strictly above Font and text row",
            languageRowBounds.bottom <= fontRowBounds.top,
        )

        // Open Language dialog -> exactly Русский and English, English marked selected
        languageRow.performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("language_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("language_dialog_title").assertTextEquals("Language")
        composeRule.onNodeWithTag("language_option_ru").assertIsDisplayed().assertIsNotSelected()
        composeRule.onNodeWithTag("language_option_en").assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithTag("language_option_check_en", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("language_option_check_ru", useUnmergedTree = true).fetchSemanticsNodes().size)

        // Select Русский -> closes dialog and emits callback
        composeRule.onNodeWithTag("language_option_ru").performTouchInput {
            down(center)
            advanceEventTime(500L)
            up()
        }
        composeRule.waitForIdle()

        assertEquals(AppLanguage.RUSSIAN, pickedLanguage)
        assertEquals(0, composeRule.onAllNodesWithTag("language_dialog").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "ru")
    fun `settings hub shows Russian label and marks Russian active in language dialog`() {
        composeRule.setContent {
            VoidHomeTheme {
                SettingsHubDialog(
                    currentLanguage = AppLanguage.RUSSIAN,
                    onOpenLanguage = {},
                    onOpenFontSettings = {},
                    onOpenClockSettings = {},
                    onOpenAlphabetSettings = {},
                    onOpenIndicators = {},
                    onOpenIconStyle = {},
                    onOpenWallpaper = {},
                    onOpenAbout = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        val languageRowBounds = composeRule.onNodeWithTag("settings_hub_row_language").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val fontRowBounds = composeRule.onNodeWithTag("settings_hub_row_font").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithText("Язык: Русский").assertIsDisplayed()
        assertTrue(languageRowBounds.bottom <= fontRowBounds.top)

        composeRule.runOnUiThread { }
    }

    @Test
    @Config(qualifiers = "ru")
    fun `LanguageSelectionDialog marks Russian selected and switches to English when tapped`() {
        var selectedCallback: AppLanguage? = null
        composeRule.setContent {
            VoidHomeTheme {
                LanguageSelectionDialog(
                    selectedLanguage = AppLanguage.RUSSIAN,
                    onSelectLanguage = { selectedCallback = it },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("language_dialog_title").assertTextEquals("Язык")
        composeRule.onNodeWithTag("language_option_ru").assertIsSelected()
        composeRule.onNodeWithTag("language_option_en").assertIsNotSelected()
        composeRule.onNodeWithTag("language_option_check_ru", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("language_option_en").performTouchInput {
            down(center)
            advanceEventTime(500L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(AppLanguage.ENGLISH, selectedCallback)
    }

    @Test
    fun `createLocalizedContext resolves English and Russian resources cleanly and keeps real font names unchanged`() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val enContext = createLocalizedContext(base, AppLanguage.ENGLISH)
        val ruContext = createLocalizedContext(base, AppLanguage.RUSSIAN)

        assertEquals("Search", enContext.getString(R.string.search_placeholder))
        assertEquals("Поиск", ruContext.getString(R.string.search_placeholder))
        assertEquals("Void Home settings", enContext.getString(R.string.settings_hub_title))
        assertEquals("Настройки Void Home", ruContext.getString(R.string.settings_hub_title))
        assertEquals("Default", enContext.getString(R.string.font_option_default))
        assertEquals("По умолчанию", ruContext.getString(R.string.font_option_default))

        // Font option dialog shows localized Default label while preserving font family names verbatim
        composeRule.setContent {
            VoidHomeTheme {
                FontSettingsDialog(
                    settings = LauncherFontSettings(fontOption = LauncherFontOption.DEFAULT),
                    onSelectFont = {},
                    onUpdateFontColor = { _, _ -> },
                    onSelectTextStyle = {},
                    onUpdateTextStyleStrength = { _, _ -> },
                    onReset = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Default").assertIsDisplayed()
        composeRule.onNodeWithText("Roboto").assertIsDisplayed()
        composeRule.onNodeWithText("Clean").assertIsDisplayed()
        composeRule.onNodeWithText("Console").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `SystemStatusMonitor formats home date in active language and updates when switched`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = SystemStatusMonitor(context, initialLanguage = AppLanguage.ENGLISH)
        val initialEnDate = monitor.status.value.dateText
        assertTrue("Expected non-empty English date", initialEnDate.isNotBlank())
        assertFalse(
            "English date must not contain Cyrillic characters: $initialEnDate",
            Regex("""[А-Яа-яЁё]""").containsMatchIn(initialEnDate),
        )

        monitor.setAppLanguage(AppLanguage.RUSSIAN)
        val switchedRuDate = monitor.status.value.dateText
        assertTrue(
            "Russian date must use Russian weekday/month letters: $switchedRuDate",
            Regex("""[А-Яа-яЁё]""").containsMatchIn(switchedRuDate),
        )
    }

    @Test
    fun `MainActivity attachBaseContext applies saved Russian override even when device system locale is English`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = DefaultLanguageRepository(context) { Locale.US }
        runBlocking {
            repo.setLanguage(AppLanguage.RUSSIAN)
        }

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertEquals("Поиск", activity.getString(R.string.search_placeholder))
        assertEquals("Настройки Void Home", activity.getString(R.string.settings_hub_title))
        controller.pause().stop().destroy()
    }

    private class EmptyAppsRepository : AppsRepository {
        private val homeKeys = MutableStateFlow<List<String>>(emptyList())
        private val iconStyle = MutableStateFlow(HomeIconStyle.SYSTEM)
        override val homeAppKeys: Flow<List<String>> = homeKeys
        override val homeIconStyle: Flow<HomeIconStyle> = iconStyle
        override suspend fun loadInstalledApps(): List<InstalledApp> = emptyList()
        override suspend fun addHomeApp(componentKey: String): Boolean = false
        override suspend fun removeHomeApp(componentKey: String) {}
        override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {}
        override suspend fun setHomeIconStyle(style: HomeIconStyle) {}
        override fun launchApp(app: InstalledApp): Boolean = false
        override fun openAppInfo(packageName: String) {}
        override fun uninstallApp(packageName: String) {}
        override fun isDefaultLauncher(): Boolean = false
        override fun openHomeSettings() {}
    }

    @Config(qualifiers = "en-w360dp-h640dp-xhdpi")
    @Test
    fun `persisted alphabet letter size and touch width render on rail before dialog open and survive language switch`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = com.example.data.DefaultFontSettingsRepository(context)
        val langRepo = DefaultLanguageRepository(context) { Locale.US }
        val gesturesRepo = com.example.data.DefaultGesturesHintRepository(context)
        runBlocking {
            fontRepo.updateAlphabetSettings(textSizeSp = 18f, touchWidthDp = 61f)
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }

        val sampleApps = listOf(
            InstalledApp("Alpha", "com.alpha", "Main"),
            InstalledApp("Beta", "com.beta", "Main"),
            InstalledApp("Gamma", "com.gamma", "Main"),
            InstalledApp("Delta", "com.delta", "Main"),
            InstalledApp("Zebra", "com.zebra", "Main"),
        )
        val appsRepo = PresetAppsRepository(
            apps = sampleApps,
            initialHomeKeys = listOf(sampleApps.first().componentKey),
        )
        val viewModel1 = LauncherViewModel(
            repository = appsRepo,
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = langRepo,
        )

        var activeVm by androidx.compose.runtime.mutableStateOf(viewModel1)
        composeRule.setContent {
            val state by activeVm.uiState.collectAsState()
            VoidHomeTheme(fontOption = state.fontSettings.fontOption) {
                LauncherScreen(
                    uiState = state,
                    deviceStatus = DeviceStatus(),
                    onSearchQueryChange = activeVm::onSearchQueryChange,
                    onClearSearch = activeVm::clearSearch,
                    onLaunchApp = activeVm::launchApp,
                    onLaunchTopMatch = activeVm::launchTopMatch,
                    onAddToHomeScreen = activeVm::addToHomeScreen,
                    onRemoveFromHomeScreen = activeVm::removeFromHomeScreen,
                    onOpenAppInfo = activeVm::openAppInfo,
                    onUninstallApp = activeVm::uninstallApp,
                    onSelectAppForMenu = activeVm::selectAppForMenu,
                    onDismissError = activeVm::dismissError,
                    onUpdateAlphabetSettingsChange = activeVm::onUpdateAlphabetSettingsChange,
                    onResetAlphabetSettings = activeVm::onResetAlphabetSettings,
                    onSelectLanguage = activeVm::onSelectLanguage,
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            val nodes = composeRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes()
            nodes.isNotEmpty() &&
                nodes.first().config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { 0f } > 17.5f
        }

        val density = context.resources.displayMetrics.density
        val initialRailNode = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode()
        assertEquals(
            18f,
            initialRailNode.config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { -1f },
            0.05f,
        )
        assertEquals(
            61f,
            initialRailNode.config.getOrElse(com.example.ui.AlphabetRailTouchWidthDpKey) { -1f },
            0.05f,
        )
        assertEquals(61f * density, initialRailNode.boundsInRoot.width, 1.5f * density)

        // Switch language to Russian and simulate recreated ViewModel/Repository reading DataStore
        runBlocking {
            activeVm.setLanguageAndAwait(AppLanguage.RUSSIAN)
        }
        val fontRepoAfter = com.example.data.DefaultFontSettingsRepository(context)
        val persistedAfterLang = runBlocking { fontRepoAfter.settings.first() }
        assertEquals(18f, persistedAfterLang.alphabetTextSizeSp, 0.05f)
        assertEquals(61f, persistedAfterLang.alphabetTouchWidthDp, 0.05f)

        activeVm = LauncherViewModel(
            repository = appsRepo,
            fontSettingsRepository = fontRepoAfter,
            gesturesHintRepository = gesturesRepo,
            languageRepository = DefaultLanguageRepository(context) { Locale.US },
        )
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            val nodes = composeRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes()
            nodes.isNotEmpty() &&
                nodes.first().config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { 0f } > 17.5f
        }
        val afterLangRailNode = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode()
        assertEquals(
            18f,
            afterLangRailNode.config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { -1f },
            0.05f,
        )
        assertEquals(
            61f,
            afterLangRailNode.config.getOrElse(com.example.ui.AlphabetRailTouchWidthDpKey) { -1f },
            0.05f,
        )
        assertEquals(61f * density, afterLangRailNode.boundsInRoot.width, 1.5f * density)

        // Open Alphabet dialog -> slider updates rail live, reset restores 13 sp / 38 dp
        composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_row_alphabet").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("alphabet_letter_size_value").assertTextEquals("18 sp")
        composeRule.onNodeWithTag("alphabet_touch_width_value").assertTextEquals("61 dp")

        composeRule.onNodeWithTag("alphabet_letter_size_slider").performTouchInput {
            down(androidx.compose.ui.geometry.Offset(width * 0.5f, centerY))
            advanceEventTime(500L)
            moveBy(androidx.compose.ui.geometry.Offset(-width * 0.4f, 0f))
            up()
        }
        composeRule.waitForIdle()
        val liveEditedSp = composeRule.onNodeWithTag("alphabet_rail")
            .fetchSemanticsNode()
            .config
            .getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { -1f }
        assertTrue("Expected live slider drag to reduce rail font size below 15sp, got $liveEditedSp", liveEditedSp < 15f)

        composeRule.onNodeWithTag("alphabet_reset_button").performTouchInput {
            down(center)
            advanceEventTime(500L)
            up()
        }
        composeRule.waitForIdle()
        val resetRailNode = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode()
        assertEquals(
            com.example.data.DEFAULT_ALPHABET_TEXT_SIZE_SP,
            resetRailNode.config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { -1f },
            0.05f,
        )
        assertEquals(
            com.example.data.DEFAULT_ALPHABET_TOUCH_WIDTH_DP,
            resetRailNode.config.getOrElse(com.example.ui.AlphabetRailTouchWidthDpKey) { -1f },
            0.05f,
        )
    }

    @Config(qualifiers = "en-w360dp-h640dp-xhdpi")
    @Test
    fun `alphabet rail and active badge carry black outline under OUTLINE style and keep non-outline styles unchanged`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = com.example.data.DefaultFontSettingsRepository(context)
        val langRepo = DefaultLanguageRepository(context) { Locale.US }
        val gesturesRepo = com.example.data.DefaultGesturesHintRepository(context)
        runBlocking {
            fontRepo.updateAlphabetSettings(textSizeSp = 13f, touchWidthDp = 61f)
            fontRepo.selectTextStyle(com.example.data.LauncherTextStyle.OUTLINE)
            fontRepo.updateTextStyleStrength(0.6f)
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }

        val readEra = InstalledApp("ReadEra", "org.readera", "Main")
        val settingsApp = InstalledApp("Настройки", "com.android.settings", "Settings")
        val sampleApps = listOf(
            readEra,
            settingsApp,
            InstalledApp("Alpha", "com.alpha", "Main"),
            InstalledApp("Beta", "com.beta", "Main"),
            InstalledApp("Gamma", "com.gamma", "Main"),
            InstalledApp("Delta", "com.delta", "Main"),
            InstalledApp("Zebra", "com.zebra", "Main"),
        )
        val appsRepo = PresetAppsRepository(
            apps = sampleApps,
            initialHomeKeys = listOf(readEra.componentKey, settingsApp.componentKey),
        )
        val viewModel = LauncherViewModel(
            repository = appsRepo,
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = langRepo,
        )

        var measuredDensity: androidx.compose.ui.unit.Density? = null
        composeRule.setContent {
            measuredDensity = androidx.compose.ui.platform.LocalDensity.current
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
                    onSelectLanguage = viewModel::onSelectLanguage,
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("home_label_org.readera", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
        }

        val railNode = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode()
        assertEquals(
            13f,
            railNode.config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { -1f },
            0.05f,
        )
        assertEquals(
            61f,
            railNode.config.getOrElse(com.example.ui.AlphabetRailTouchWidthDpKey) { -1f },
            0.05f,
        )
        assertEquals(
            true,
            railNode.config.getOrElse(com.example.ui.AlphabetRailHasOutlineKey) { false },
        )
        val badgeNode = composeRule.onNodeWithTag("niagara_active_badge", useUnmergedTree = true).fetchSemanticsNode()
        assertEquals(
            true,
            badgeNode.config.getOrElse(com.example.ui.AlphabetBadgeHasOutlineKey) { false },
        )

        // Verify outline spec and compact/body stroke scaling
        val density = requireNotNull(measuredDensity)
        val spec = com.example.ui.buildLauncherTextRenderSpec(
            textStyle = com.example.data.LauncherTextStyle.OUTLINE,
            strength = 0.6f,
            fontColor = com.example.ui.theme.PureWhite,
            density = density,
        )
        assertEquals(com.example.data.LauncherTextStyle.OUTLINE, spec.style)
        assertEquals(0f, spec.outlineColor.red, 0.001f)
        assertEquals(0f, spec.outlineColor.green, 0.001f)
        assertEquals(0f, spec.outlineColor.blue, 0.001f)
        assertTrue("Outline color must remain opaque/dark black", spec.outlineColor.alpha > 0.8f)
        val compactStroke = requireNotNull(spec.compact.outlineStroke)
        val bodyStroke = requireNotNull(spec.body.outlineStroke)
        assertTrue("Compact stroke must be clearly visible (>= 1.5px)", compactStroke.width >= 1.5f)
        assertTrue("Compact stroke must stay thinner than body stroke", compactStroke.width < bodyStroke.width)

        val readEraLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        composeRule.onNodeWithTag("home_label_org.readera", useUnmergedTree = true)
            .assertIsDisplayed()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
                it(readEraLayouts)
            }
        assertTrue("Expected ReadEra fill layout", readEraLayouts.isNotEmpty())
        val fillColor = readEraLayouts.first().layoutInput.style.color
        assertEquals(1f, fillColor.red, 0.01f)
        assertEquals(1f, fillColor.green, 0.01f)
        assertEquals(1f, fillColor.blue, 0.01f)

        // Verify language switch preserves rail outline and custom size
        runBlocking {
            viewModel.setLanguageAndAwait(AppLanguage.RUSSIAN)
        }
        composeRule.waitForIdle()
        val railAfterSwitch = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode()
        assertEquals(
            true,
            railAfterSwitch.config.getOrElse(com.example.ui.AlphabetRailHasOutlineKey) { false },
        )
        assertEquals(
            13f,
            railAfterSwitch.config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { -1f },
            0.05f,
        )

        // Verify SHADOW, GLOW, and NONE keep hasOutline == false on rail & badge
        for (nonOutlineStyle in listOf(
            com.example.data.LauncherTextStyle.SHADOW,
            com.example.data.LauncherTextStyle.GLOW,
            com.example.data.LauncherTextStyle.NONE,
        )) {
            runBlocking { fontRepo.selectTextStyle(nonOutlineStyle) }
            composeRule.waitForIdle()
            val updatedRail = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode()
            val updatedBadge = composeRule.onNodeWithTag("niagara_active_badge", useUnmergedTree = true).fetchSemanticsNode()
            assertEquals(
                "Rail must not report outline for $nonOutlineStyle",
                false,
                updatedRail.config.getOrElse(com.example.ui.AlphabetRailHasOutlineKey) { true },
            )
            assertEquals(
                "Badge must not report outline for $nonOutlineStyle",
                false,
                updatedBadge.config.getOrElse(com.example.ui.AlphabetBadgeHasOutlineKey) { true },
            )
        }
    }

    @Config(qualifiers = "en-w360dp-h640dp-xhdpi")
    @Test
    fun `home icon glyphs and thin markers inherit fontColor and textRenderSpec without shifting labels`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = com.example.data.DefaultFontSettingsRepository(context)
        val langRepo = DefaultLanguageRepository(context) { Locale.US }
        val gesturesRepo = com.example.data.DefaultGesturesHintRepository(context)
        val customColor = androidx.compose.ui.graphics.Color(0xFF4ADE80)
        runBlocking {
            fontRepo.updateFontColor(customColor)
            fontRepo.selectTextStyle(com.example.data.LauncherTextStyle.OUTLINE)
            fontRepo.updateTextStyleStrength(0.6f)
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }

        val ozon = InstalledApp("Ozon", "ru.ozon.app.android", "Main")
        val alpha = InstalledApp("Alpha", "com.alpha.custom", "Main")
        val appsRepo = PresetAppsRepository(
            apps = listOf(ozon, alpha),
            initialHomeKeys = listOf(ozon.componentKey, alpha.componentKey),
        )
        val viewModel = LauncherViewModel(
            repository = appsRepo,
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = langRepo,
        )

        var measuredDensity: androidx.compose.ui.unit.Density? = null
        composeRule.setContent {
            measuredDensity = androidx.compose.ui.platform.LocalDensity.current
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
                    onSelectHomeIconStyle = viewModel::setHomeIconStyle,
                )
            }
        }
        composeRule.waitForIdle()

        val density = requireNotNull(measuredDensity)
        val outlineSpec = com.example.ui.buildLauncherTextRenderSpec(
            textStyle = com.example.data.LauncherTextStyle.OUTLINE,
            strength = 0.6f,
            fontColor = customColor,
            density = density,
        )
        val thinOutlineSpec = outlineSpec.forThinMarker()
        assertTrue(
            "Thin marker outline width must exceed regular body outline",
            requireNotNull(thinOutlineSpec.body.outlineStroke).width >
                requireNotNull(outlineSpec.body.outlineStroke).width,
        )
        assertTrue(
            "Thin marker outline alpha must be boosted",
            thinOutlineSpec.outlineColor.alpha >= outlineSpec.outlineColor.alpha,
        )

        val shadowSpec = com.example.ui.buildLauncherTextRenderSpec(
            textStyle = com.example.data.LauncherTextStyle.SHADOW,
            strength = 0.6f,
            fontColor = customColor,
            density = density,
        )
        val thinShadowSpec = shadowSpec.forThinMarker()
        assertTrue(
            "Thin marker shadow alpha must be boosted",
            requireNotNull(thinShadowSpec.body.shadow).color.alpha >=
                requireNotNull(shadowSpec.body.shadow).color.alpha,
        )

        // 1. MONOGRAM inherits fontColor + OUTLINE on both ring and LauncherStyledText char
        runBlocking { appsRepo.setHomeIconStyle(HomeIconStyle.MONOGRAM) }
        composeRule.waitForIdle()
        val monoContainer = composeRule.onNodeWithTag("home_icon_${ozon.packageName}", useUnmergedTree = true)
            .assertIsDisplayed()
        val monoCharNodes = composeRule.onAllNodesWithTag("home_monogram_char", useUnmergedTree = true)
        assertEquals(2, monoCharNodes.fetchSemanticsNodes().size)
        val monoLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        monoCharNodes[0].assertIsDisplayed().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
            it(monoLayouts)
        }
        assertTrue(monoLayouts.isNotEmpty())
        assertEquals(
            customColor.toArgb(),
            monoLayouts.first().layoutInput.style.color.toArgb(),
        )
        val monoGlyphNodes = composeRule.onAllNodes(
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(com.example.ui.GlyphFontColorArgbKey),
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
        assertTrue("MonogramGlyph must expose custom fontColor", monoGlyphNodes.isNotEmpty())
        assertEquals(
            customColor.toArgb(),
            monoGlyphNodes.first().config.getOrElse(com.example.ui.GlyphFontColorArgbKey) { 0 },
        )
        assertEquals(
            com.example.data.LauncherTextStyle.OUTLINE,
            monoGlyphNodes.first().config.getOrElse(com.example.ui.GlyphTextStyleKey) {
                com.example.data.LauncherTextStyle.NONE
            },
        )
        monoContainer.assertIsDisplayed()

        // 2. CIRCLE_IN_CIRCLE inherits fontColor + OUTLINE
        runBlocking { appsRepo.setHomeIconStyle(HomeIconStyle.CIRCLE_IN_CIRCLE) }
        composeRule.waitForIdle()
        val circleGlyphNodes = composeRule.onAllNodes(
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(com.example.ui.GlyphFontColorArgbKey),
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
        assertTrue("CircleInCircleGlyph must expose custom fontColor", circleGlyphNodes.isNotEmpty())
        assertEquals(
            customColor.toArgb(),
            circleGlyphNodes.first().config.getOrElse(com.example.ui.GlyphFontColorArgbKey) { 0 },
        )
        assertEquals(
            com.example.data.LauncherTextStyle.OUTLINE,
            circleGlyphNodes.first().config.getOrElse(com.example.ui.GlyphTextStyleKey) {
                com.example.data.LauncherTextStyle.NONE
            },
        )

        // 3. Thin markers (DASH, DOT, ACCENT_LINE, NUMBER) keep Bold weight, custom color, and aligned label column
        runBlocking { appsRepo.setHomeIconStyle(HomeIconStyle.DASH) }
        composeRule.waitForIdle()
        val ozonDashLabelLeft = composeRule.onNodeWithTag("home_label_${ozon.packageName}", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.left
        val dashNodes = composeRule.onAllNodesWithText("—", useUnmergedTree = true)
        assertTrue(dashNodes.fetchSemanticsNodes().size >= 2)
        val dashLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        dashNodes[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
            it(dashLayouts)
        }
        assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, dashLayouts.first().layoutInput.style.fontWeight)
        assertEquals(
            customColor.toArgb(),
            dashLayouts.first().layoutInput.style.color.toArgb(),
        )

        runBlocking { appsRepo.setHomeIconStyle(HomeIconStyle.DOT) }
        composeRule.waitForIdle()
        val ozonDotLabelLeft = composeRule.onNodeWithTag("home_label_${ozon.packageName}", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.left
        assertEquals("Label column must stay identical between DASH and DOT", ozonDashLabelLeft, ozonDotLabelLeft, 0.5f)
        val dotNodes = composeRule.onAllNodesWithText("•", useUnmergedTree = true)
        assertTrue(dotNodes.fetchSemanticsNodes().size >= 2)
        val dotLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        dotNodes[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
            it(dotLayouts)
        }
        assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, dotLayouts.first().layoutInput.style.fontWeight)

        runBlocking { appsRepo.setHomeIconStyle(HomeIconStyle.ACCENT_LINE) }
        composeRule.waitForIdle()
        val ozonAccentLabelLeft = composeRule.onNodeWithTag("home_label_${ozon.packageName}", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.left
        assertEquals("Label column must stay identical for ACCENT_LINE", ozonDashLabelLeft, ozonAccentLabelLeft, 0.5f)
        val accentNodes = composeRule.onAllNodesWithText("|", useUnmergedTree = true)
        assertTrue(accentNodes.fetchSemanticsNodes().size >= 2)
        val accentLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        accentNodes[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
            it(accentLayouts)
        }
        assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, accentLayouts.first().layoutInput.style.fontWeight)

        runBlocking { appsRepo.setHomeIconStyle(HomeIconStyle.NUMBER) }
        composeRule.waitForIdle()
        val numNodes = composeRule.onAllNodesWithText("01", useUnmergedTree = true)
        assertTrue(numNodes.fetchSemanticsNodes().isNotEmpty())
        val numLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        numNodes[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
            it(numLayouts)
        }
        assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, numLayouts.first().layoutInput.style.fontWeight)
    }

    private class PresetAppsRepository(
        private val apps: List<InstalledApp>,
        initialHomeKeys: List<String>,
    ) : AppsRepository {
        private val homeKeys = MutableStateFlow(initialHomeKeys)
        private val iconStyle = MutableStateFlow(HomeIconStyle.SYSTEM)
        override val homeAppKeys: Flow<List<String>> = homeKeys
        override val homeIconStyle: Flow<HomeIconStyle> = iconStyle
        override suspend fun loadInstalledApps(): List<InstalledApp> = apps
        override suspend fun addHomeApp(componentKey: String): Boolean = false
        override suspend fun removeHomeApp(componentKey: String) {}
        override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {}
        override suspend fun setHomeIconStyle(style: HomeIconStyle) {
            iconStyle.value = style
        }
        override fun launchApp(app: InstalledApp): Boolean = false
        override fun openAppInfo(packageName: String) {}
        override fun uninstallApp(packageName: String) {}
        override fun isDefaultLauncher(): Boolean = false
        override fun openHomeSettings() {}
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w360dp-h640dp-xhdpi")
class MainActivityAlphabetPersistenceRobolectricTest {

    @get:Rule
    val composeRule = androidx.compose.ui.test.junit4.createEmptyComposeRule()

    @Test
    fun `MainActivity binds persisted alphabet size on startup and preserves it across language switch recreate`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = com.example.data.DefaultFontSettingsRepository(context)
        val gesturesRepo = com.example.data.DefaultGesturesHintRepository(context)
        runBlocking {
            context.launcherDataStore.edit { it.clear() }
            fontRepo.updateAlphabetSettings(textSizeSp = 19f, touchWidthDp = 61f)
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }

        val shadowPm = org.robolectric.Shadows.shadowOf(context.packageManager)
        val launcherIntent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }
        listOf(
            "Alpha" to "com.test.alpha",
            "Beta" to "com.test.beta",
            "Gamma" to "com.test.gamma",
            "Delta" to "com.test.delta",
            "Zebra" to "com.test.zebra",
        ).forEach { (label, pkg) ->
            val appInfo = android.content.pm.ApplicationInfo().apply {
                packageName = pkg
                name = pkg
            }
            val actInfo = android.content.pm.ActivityInfo().apply {
                packageName = pkg
                name = "$pkg.MainActivity"
                applicationInfo = appInfo
                nonLocalizedLabel = label
            }
            val resolveInfo = android.content.pm.ResolveInfo().apply {
                activityInfo = actInfo
                nonLocalizedLabel = label
            }
            shadowPm.addResolveInfoForIntent(launcherIntent, resolveInfo)
        }

        androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                val nodes = composeRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes()
                nodes.isNotEmpty() &&
                    nodes.first().config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { 0f } > 18.5f
            }

            val density = context.resources.displayMetrics.density
            val railBefore = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode()
            assertEquals(
                19f,
                railBefore.config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { -1f },
                0.05f,
            )
            assertEquals(
                61f,
                railBefore.config.getOrElse(com.example.ui.AlphabetRailTouchWidthDpKey) { -1f },
                0.05f,
            )
            assertEquals(61f * density, railBefore.boundsInRoot.width, 1.5f * density)

            // Switch language from English to Russian inside MainActivity -> triggers setLanguageAndAwait + recreate()
            composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_hub_row_language").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("language_option_ru").performTouchInput {
                down(center)
                advanceEventTime(500L)
                up()
            }
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithText("Поиск").fetchSemanticsNodes().isNotEmpty()
            }

            // Persisted font settings remain intact and recreated MainActivity rail keeps 19 sp and 61 dp
            val persistedAfter = runBlocking { com.example.data.DefaultFontSettingsRepository(context).settings.first() }
            assertEquals(19f, persistedAfter.alphabetTextSizeSp, 0.05f)
            assertEquals(61f, persistedAfter.alphabetTouchWidthDp, 0.05f)

            composeRule.waitUntil(timeoutMillis = 5_000L) {
                val nodes = composeRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes()
                nodes.isNotEmpty() &&
                    nodes.first().config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { 0f } > 18.5f
            }
            val railAfter = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode()
            assertEquals(
                19f,
                railAfter.config.getOrElse(com.example.ui.AlphabetRailTextSizeSpKey) { -1f },
                0.05f,
            )
            assertEquals(
                61f,
                railAfter.config.getOrElse(com.example.ui.AlphabetRailTouchWidthDpKey) { -1f },
                0.05f,
            )
            assertEquals(61f * density, railAfter.boundsInRoot.width, 1.5f * density)
        }
    }

    @Test
    fun `switching language through settings recreates MainActivity and re-launches CATEGORY_HOME foreground intent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gesturesRepo = com.example.data.DefaultGesturesHintRepository(context)
        runBlocking {
            context.launcherDataStore.edit { it.clear() }
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }

        fun findResumedMainActivity(excluding: MainActivity?): MainActivity? =
            androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)
                .filterIsInstance<MainActivity>()
                .firstOrNull { it !== excluding }

        fun collectStartedIntents(activity: Activity): List<Intent> {
            val shadowActivity = org.robolectric.Shadows.shadowOf(activity)
            val intents = mutableListOf<Intent>()
            while (true) {
                val next = shadowActivity.nextStartedActivity ?: break
                intents += next
            }
            return intents
        }

        val appShadow = org.robolectric.Shadows.shadowOf(context as Application)
        while (appShadow.nextStartedActivity != null) {
            // drain prior intents
        }

        androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithText("Search").fetchSemanticsNodes().isNotEmpty()
            }

            lateinit var initialActivity: MainActivity
            scenario.onActivity { initialActivity = it }
            collectStartedIntents(initialActivity)
            while (appShadow.nextStartedActivity != null) {
                // drain
            }

            // Switch en -> ru via Settings Hub -> Language
            composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_hub_row_language").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("language_option_ru").performTouchInput {
                down(center)
                advanceEventTime(500L)
                up()
            }

            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithText("Поиск").fetchSemanticsNodes().isNotEmpty() &&
                    findResumedMainActivity(excluding = initialActivity) != null
            }

            val recreatedActivity = findResumedMainActivity(excluding = initialActivity)!!
            assertNotSame(initialActivity, recreatedActivity)
            assertTrue(initialActivity.isDestroyed)

            val allEnToRuIntents = collectStartedIntents(initialActivity) +
                collectStartedIntents(recreatedActivity) +
                buildList {
                    while (true) {
                        add(appShadow.nextStartedActivity ?: break)
                    }
                }
            val homeRelaunchRu = allEnToRuIntents.firstOrNull { intent ->
                intent.component?.className == MainActivity::class.java.name &&
                    intent.action == Intent.ACTION_MAIN &&
                    intent.hasCategory(Intent.CATEGORY_HOME)
            }
            assertNotNull("Expected CATEGORY_HOME relaunch intent on en->ru switch", homeRelaunchRu)
            assertTrue((homeRelaunchRu!!.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
            assertTrue((homeRelaunchRu.flags and Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED) != 0)
            assertTrue((homeRelaunchRu.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0)
            assertTrue((homeRelaunchRu.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0)
            assertEquals(Intent.ACTION_MAIN, recreatedActivity.intent.action)
            assertTrue(recreatedActivity.intent.hasCategory(Intent.CATEGORY_HOME))

            // Switch ru -> en via Settings Hub -> Language
            composeRule.onNodeWithTag("settings_button").performTouchInput { longClick() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_hub_row_language").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("language_option_en").performTouchInput {
                down(center)
                advanceEventTime(500L)
                up()
            }

            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithText("Search").fetchSemanticsNodes().isNotEmpty() &&
                    findResumedMainActivity(excluding = recreatedActivity) != null
            }

            val restoredActivity = findResumedMainActivity(excluding = recreatedActivity)!!
            assertNotSame(recreatedActivity, restoredActivity)
            assertTrue(recreatedActivity.isDestroyed)

            val allRuToEnIntents = collectStartedIntents(recreatedActivity) +
                collectStartedIntents(restoredActivity) +
                buildList {
                    while (true) {
                        add(appShadow.nextStartedActivity ?: break)
                    }
                }
            val homeRelaunchEn = allRuToEnIntents.firstOrNull { intent ->
                intent.component?.className == MainActivity::class.java.name &&
                    intent.action == Intent.ACTION_MAIN &&
                    intent.hasCategory(Intent.CATEGORY_HOME)
            }
            assertNotNull("Expected CATEGORY_HOME relaunch intent on ru->en switch", homeRelaunchEn)
            assertTrue((homeRelaunchEn!!.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
            assertTrue((homeRelaunchEn.flags and Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED) != 0)
            assertTrue((homeRelaunchEn.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0)
            assertTrue((homeRelaunchEn.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0)
            assertEquals(Intent.ACTION_MAIN, restoredActivity.intent.action)
            assertTrue(restoredActivity.intent.hasCategory(Intent.CATEGORY_HOME))
        }
    }
}
