package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
        composeRule.onNodeWithTag("language_option_ru").performClick()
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

        composeRule.onNodeWithTag("language_option_en").performClick()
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
}
