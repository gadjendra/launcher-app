package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.data.AppsRepository
import com.example.data.BatteryIndicatorStyle
import com.example.data.CitySearchResult
import com.example.data.ClockSettings
import com.example.data.DeviceStatus
import com.example.data.DeviceStatusStreams
import com.example.data.FontSettingsRepository
import com.example.data.IndicatorColorRepository
import com.example.data.IndicatorColorSettings
import com.example.data.IndicatorPaletteColors
import com.example.data.IndicatorPalettePreset
import com.example.data.LauncherFontOption
import com.example.data.LauncherFontSettings
import com.example.data.LauncherTextStyle
import com.example.data.SignalIndicatorStyle
import com.example.data.StoredWeatherState
import com.example.data.VignetteSettings
import com.example.data.WallpaperCropSourceResult
import com.example.data.WallpaperCropTransform
import com.example.data.WallpaperLoadResult
import com.example.data.WallpaperRepository
import com.example.data.WallpaperSettings
import com.example.data.WeatherLocationMode
import com.example.data.createLocalizedContext
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.model.StableList
import com.example.ui.AboutVoidHomeDialog
import com.example.ui.AlphabetSettingsDialog
import com.example.ui.AppTouchSlider
import com.example.ui.CityPickerDialog
import com.example.ui.CityPickerUiState
import com.example.ui.ClockSettingsDialog
import com.example.ui.FontSettingsDialog
import com.example.ui.HOLD_MS
import com.example.ui.HoldArmedKey
import com.example.ui.IconStylePickerDialog
import com.example.ui.IndicatorColorsDialog
import com.example.ui.LanguageSelectionDialog
import com.example.ui.LauncherScreen
import com.example.ui.LauncherUiState
import com.example.ui.LauncherViewModel
import com.example.ui.SLIDER_IDLE_EMIT_MS
import com.example.ui.SettingsHubDialog
import com.example.ui.WallpaperSettingsDialog
import com.example.ui.hideImeHard
import com.example.ui.theme.VoidHomeTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w360dp-h640dp-xhdpi")
class UiFixesNew29RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun verticalSwipe_onSliderAndSwatch_scrollsListWithoutChangingSettings() {
        var fontSettings by mutableStateOf(
            LauncherFontSettings(textStyle = LauncherTextStyle.GLOW),
        )
        var colorUpdates = 0

        composeRule.setContent {
            VoidHomeTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 560.dp)) {
                    FontSettingsDialog(
                        settings = fontSettings,
                        onSelectFont = { option -> fontSettings = fontSettings.copy(fontOption = option) },
                        onUpdateFontColor = { color, _ ->
                            colorUpdates += 1
                            fontSettings = fontSettings.copy(fontColor = color)
                        },
                        onSelectTextStyle = { style -> fontSettings = fontSettings.copy(textStyle = style) },
                        onUpdateTextStyleStrength = { strength, _ ->
                            fontSettings = fontSettings.copy(textStyleStrength = strength)
                        },
                        onReset = { fontSettings = LauncherFontSettings() },
                        onDismiss = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Scroll slightly so swatches sit inside viewport, then test swipe on swatch
        composeRule.onNodeWithTag("font_color_swatch_4").performScrollTo()
        composeRule.waitForIdle()

        val initialSwatchTop = composeRule.onNodeWithTag("font_color_swatch_4")
            .fetchSemanticsNode().boundsInRoot.top

        // Vertical swipe starting directly on a color swatch must scroll list, NOT select swatch
        composeRule.onNodeWithTag("font_color_swatch_4").performTouchInput {
            down(center)
            moveBy(Offset(0f, -140f))
            advanceEventTime(16L)
            moveBy(Offset(0f, -140f))
            up()
        }
        composeRule.waitForIdle()

        assertEquals(0, colorUpdates)
        val afterSwatchSwipeTop = composeRule.onNodeWithTag("font_color_swatch_4")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Swiping vertically on swatch must scroll dialog content (before=$initialSwatchTop, after=$afterSwatchSwipeTop)",
            afterSwatchSwipeTop < initialSwatchTop - 20f,
        )

        // Ensure hue slider is visible and test vertical swipe starting directly on the slider
        composeRule.onNodeWithTag("font_hue_slider").performScrollTo()
        composeRule.waitForIdle()

        val beforeSliderSwipeHueTop = composeRule.onNodeWithTag("font_hue_slider")
            .fetchSemanticsNode().boundsInRoot.top

        composeRule.onNodeWithTag("font_hue_slider").performTouchInput {
            down(center)
            moveBy(Offset(0f, -140f))
            advanceEventTime(16L)
            moveBy(Offset(0f, -140f))
            up()
        }
        composeRule.waitForIdle()

        assertEquals("Vertical swipe on slider must not change color/hue", 0, colorUpdates)
        val afterSliderSwipeHueTop = composeRule.onNodeWithTag("font_hue_slider")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Swiping vertically on slider must scroll dialog content (before=$beforeSliderSwipeHueTop, after=$afterSliderSwipeHueTop)",
            afterSliderSwipeHueTop < beforeSliderSwipeHueTop - 20f,
        )
    }

    @Test
    fun shortTap_belowHoldThreshold_doesNotActivateSettingControls() {
        var fontSelectCount = 0
        var colorUpdateCount = 0
        var styleSelectCount = 0
        var strengthUpdateCount = 0
        var fontResetCount = 0

        var clock12hToggles = 0
        var clockResetCount = 0

        var alphabetVibrationToggles = 0
        var alphabetSliderUpdates = 0
        var alphabetResetCount = 0

        var languageSelectCount = 0
        var iconStyleSelectCount = 0
        var indicatorPresetSelectCount = 0
        var indicatorResetCount = 0

        var mode by mutableStateOf(0)

        composeRule.setContent {
            VoidHomeTheme {
                when (mode) {
                    0 -> FontSettingsDialog(
                        settings = LauncherFontSettings(
                            fontOption = LauncherFontOption.ROBOTO_MONO,
                            textStyle = LauncherTextStyle.GLOW,
                        ),
                        onSelectFont = { fontSelectCount += 1 },
                        onUpdateFontColor = { _, _ -> colorUpdateCount += 1 },
                        onSelectTextStyle = { styleSelectCount += 1 },
                        onUpdateTextStyleStrength = { _, _ -> strengthUpdateCount += 1 },
                        onReset = { fontResetCount += 1 },
                        onDismiss = {},
                    )
                    1 -> ClockSettingsDialog(
                        settings = ClockSettings(is12Hour = true),
                        fontSettings = LauncherFontSettings(),
                        clockFlow = MutableStateFlow("14:25"),
                        dateFlow = MutableStateFlow("SUN, 29 NOV"),
                        screenOnFlow = MutableStateFlow(true),
                        onToggle12Hour = { clock12hToggles += 1 },
                        onToggleShowSeconds = {},
                        onToggleShowDateNearClock = {},
                        onReset = { clockResetCount += 1 },
                        onDismiss = {},
                    )
                    2 -> AlphabetSettingsDialog(
                        settings = LauncherFontSettings(alphabetTextSizeSp = 15f),
                        onUpdateAlphabetSettings = { _, _, _ -> alphabetSliderUpdates += 1 },
                        onToggleAlphabetVibration = { alphabetVibrationToggles += 1 },
                        onResetAlphabet = { alphabetResetCount += 1 },
                        onDismiss = {},
                    )
                    3 -> LanguageSelectionDialog(
                        selectedLanguage = AppLanguage.ENGLISH,
                        onSelectLanguage = { languageSelectCount += 1 },
                        onDismiss = {},
                    )
                    4 -> IconStylePickerDialog(
                        selectedStyle = HomeIconStyle.SYSTEM,
                        fontFamily = LauncherFontOption.DEFAULT.fontFamily,
                        fontColor = Color.White,
                        onSelectStyle = { iconStyleSelectCount += 1 },
                        onDismiss = {},
                    )
                    else -> IndicatorColorsDialog(
                        settings = IndicatorColorSettings(selectedPreset = IndicatorPalettePreset.COOL),
                        onSelectPreset = { indicatorPresetSelectCount += 1 },
                        onUpdateCustomColors = { _, _ -> },
                        onResetToClassic = { indicatorResetCount += 1 },
                        onDismiss = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Short taps (< 450 ms) in FontSettingsDialog
        composeRule.onNodeWithTag("font_option_default").performClick()
        composeRule.onNodeWithTag("font_color_swatch_4").performScrollTo().performTouchInput {
            down(center)
            advanceEventTime(200L)
            up()
        }
        composeRule.onNodeWithTag("font_text_style_outline").performScrollTo().performClick()
        composeRule.onNodeWithTag("font_text_style_strength_slider").performScrollTo().performTouchInput {
            down(center)
            advanceEventTime(200L)
            up()
        }
        composeRule.onNodeWithTag("font_reset_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(0, fontSelectCount)
        assertEquals(0, colorUpdateCount)
        assertEquals(0, styleSelectCount)
        assertEquals(0, strengthUpdateCount)
        assertEquals(0, fontResetCount)

        // ClockSettingsDialog: reset still requires hold, while switch toggles immediately on short tap
        mode = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_reset_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, clockResetCount)
        composeRule.onNodeWithTag("clock_switch_12h_row").performClick()
        composeRule.waitForIdle()
        assertEquals(1, clock12hToggles)

        // AlphabetSettingsDialog: sliders & reset still require hold, while switch toggles immediately on short tap
        mode = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("alphabet_letter_size_slider").performTouchInput {
            down(center)
            advanceEventTime(250L)
            up()
        }
        composeRule.onNodeWithTag("alphabet_reset_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, alphabetSliderUpdates)
        assertEquals(0, alphabetResetCount)
        composeRule.onNodeWithTag("alphabet_vibration_row").performClick()
        composeRule.waitForIdle()
        assertEquals(1, alphabetVibrationToggles)

        // LanguageSelectionDialog short tap
        mode = 3
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("language_option_ru").performClick()
        composeRule.waitForIdle()
        assertEquals(0, languageSelectCount)

        // IconStylePickerDialog short tap
        mode = 4
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("icon_style_option_monogram").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, iconStyleSelectCount)

        // IndicatorColorsDialog short taps
        mode = 5
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("indicator_palette_neon").performScrollTo().performClick()
        composeRule.onNodeWithTag("indicator_reset_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, indicatorPresetSelectCount)
        assertEquals(0, indicatorResetCount)
    }

    @Test
    fun holdAtLeast450ms_armsHighlightsAndActivatesControls() {
        var fontSettings by mutableStateOf(LauncherFontSettings())
        var clock12h = false
        var selectedLanguage = AppLanguage.ENGLISH
        var mode by mutableStateOf(0)

        composeRule.setContent {
            VoidHomeTheme {
                when (mode) {
                    0 -> FontSettingsDialog(
                        settings = fontSettings,
                        onSelectFont = { fontSettings = fontSettings.copy(fontOption = it) },
                        onUpdateFontColor = { c, _ -> fontSettings = fontSettings.copy(fontColor = c) },
                        onSelectTextStyle = { fontSettings = fontSettings.copy(textStyle = it) },
                        onUpdateTextStyleStrength = { _, _ -> },
                        onReset = { fontSettings = LauncherFontSettings() },
                        onDismiss = {},
                    )
                    1 -> ClockSettingsDialog(
                        settings = ClockSettings(is12Hour = clock12h),
                        fontSettings = LauncherFontSettings(),
                        clockFlow = MutableStateFlow("14:25"),
                        dateFlow = MutableStateFlow("SUN, 29 NOV"),
                        screenOnFlow = MutableStateFlow(true),
                        onToggle12Hour = { clock12h = it },
                        onToggleShowSeconds = {},
                        onToggleShowDateNearClock = {},
                        onReset = {},
                        onDismiss = {},
                    )
                    else -> LanguageSelectionDialog(
                        selectedLanguage = selectedLanguage,
                        onSelectLanguage = { selectedLanguage = it },
                        onDismiss = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Hold on text style card -> becomes armed + activates, then clears armed state on lift
        val outlineNode = composeRule.onNodeWithTag("font_text_style_outline").performScrollTo()
        assertEquals(false, outlineNode.fetchSemanticsNode().config.getOrNull(HoldArmedKey))

        outlineNode.performTouchInput {
            down(center)
            advanceEventTime(HOLD_MS + 30L)
            moveBy(Offset.Zero)
        }
        composeRule.mainClock.advanceTimeBy(HOLD_MS + 30L)
        composeRule.waitForIdle()
        assertEquals(LauncherTextStyle.OUTLINE, fontSettings.textStyle)
        assertEquals(true, outlineNode.fetchSemanticsNode().config.getOrNull(HoldArmedKey))

        outlineNode.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(false, outlineNode.fetchSemanticsNode().config.getOrNull(HoldArmedKey))

        // Hold on color swatch -> updates color
        composeRule.onNodeWithTag("font_color_swatch_4").performScrollTo().performTouchInput {
            down(center)
            advanceEventTime(HOLD_MS + 30L)
            up()
        }
        composeRule.waitForIdle()
        assertTrue(fontSettings.fontColor.toArgb() != Color.White.toArgb())

        // ClockSettingsDialog: Reset button still activates after >= 450ms hold
        mode = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_switch_12h_row").performClick()
        composeRule.waitForIdle()
        assertTrue(clock12h)

        // Hold on language option -> updates language
        mode = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("language_option_ru").performTouchInput {
            down(center)
            advanceEventTime(HOLD_MS + 30L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(AppLanguage.RUSSIAN, selectedLanguage)
    }

    @Test
    fun sliderHold_tracksDragAndReturnsToSleepAfterRelease() {
        var fontSettings by mutableStateOf(
            LauncherFontSettings(
                textStyle = LauncherTextStyle.GLOW,
                textStyleStrength = 0.25f,
            ),
        )
        var finishCount = 0

        composeRule.setContent {
            VoidHomeTheme {
                FontSettingsDialog(
                    settings = fontSettings,
                    onSelectFont = {},
                    onUpdateFontColor = { _, _ -> },
                    onSelectTextStyle = {},
                    onUpdateTextStyleStrength = { strength, isFinished ->
                        fontSettings = fontSettings.copy(textStyleStrength = strength)
                        if (isFinished) {
                            finishCount += 1
                        }
                    },
                    onReset = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        val sliderNode = composeRule.onNodeWithTag("font_text_style_strength_slider").performScrollTo()
        assertEquals(false, sliderNode.fetchSemanticsNode().config.getOrNull(HoldArmedKey))

        // Step 1: hold on left (~20%) for >= HOLD_MS -> slider arms
        sliderNode.performTouchInput {
            down(Offset(width * 0.20f, centerY))
            advanceEventTime(HOLD_MS + 30L)
            moveBy(Offset.Zero)
        }
        composeRule.mainClock.advanceTimeBy(HOLD_MS + 30L)
        composeRule.waitForIdle()
        assertEquals(true, sliderNode.fetchSemanticsNode().config.getOrNull(HoldArmedKey))

        // Step 2: drag while finger remains down -> waits 250ms idle, then emits strength near high end (~88%)
        sliderNode.performTouchInput {
            moveTo(Offset(width * 0.88f, centerY), delayMillis = 16L)
        }
        composeRule.waitForIdle()
        assertEquals(true, sliderNode.fetchSemanticsNode().config.getOrNull(HoldArmedKey))
        composeRule.mainClock.advanceTimeBy(SLIDER_IDLE_EMIT_MS + 30L)
        composeRule.waitForIdle()
        val valueAfterDrag = fontSettings.textStyleStrength
        assertTrue("Expected strength near high end after 250ms pause, got $valueAfterDrag", valueAfterDrag > 0.70f)

        // Step 3: release finger -> returns to sleep and persists finished value
        sliderNode.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(false, sliderNode.fetchSemanticsNode().config.getOrNull(HoldArmedKey))
        assertEquals(1, finishCount)

        // Step 4: subsequent short tap/drag on slider must NOT change value
        sliderNode.performTouchInput {
            down(Offset(width * 0.15f, centerY))
            advanceEventTime(150L)
            moveTo(Offset(width * 0.10f, centerY))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(valueAfterDrag, fontSettings.textStyleStrength, 0.001f)
        assertEquals(1, finishCount)
    }

    @Test
    fun settingsHubNavigationRows_stillActivateOnNormalTap() {
        val clicks = mutableListOf<String>()
        composeRule.setContent {
            VoidHomeTheme {
                SettingsHubDialog(
                    currentLanguage = AppLanguage.RUSSIAN,
                    onOpenLanguage = { clicks += "language" },
                    onOpenFontSettings = { clicks += "font" },
                    onOpenClockSettings = { clicks += "clock" },
                    onOpenAlphabetSettings = { clicks += "alphabet" },
                    onOpenIndicators = { clicks += "indicators" },
                    onOpenIconStyle = { clicks += "icon_style" },
                    onOpenWallpaper = { clicks += "wallpaper" },
                    onOpenAbout = { clicks += "about" },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        val rowTags = listOf(
            "settings_hub_row_language" to "language",
            "settings_hub_row_font" to "font",
            "settings_hub_row_clock" to "clock",
            "settings_hub_row_alphabet" to "alphabet",
            "settings_hub_row_indicators" to "indicators",
            "settings_hub_row_icon_style" to "icon_style",
            "settings_hub_row_wallpaper" to "wallpaper",
            "settings_hub_row_about" to "about",
        )
        rowTags.forEach { (tag, _) ->
            composeRule.onNodeWithTag(tag).performScrollTo().performClick()
        }
        composeRule.waitForIdle()

        assertEquals(rowTags.map { it.second }, clicks)
    }

    @Test
    fun talkBackSemanticsOnClick_and_gesturesHintHoldLine_workInRuAndEn() {
        var fontSettings by mutableStateOf(LauncherFontSettings())
        val baseContext = ApplicationProvider.getApplicationContext<android.content.Context>()
        val ruContext = createLocalizedContext(baseContext, AppLanguage.RUSSIAN)
        var showHintRu by mutableStateOf(false)
        var showHintEn by mutableStateOf(false)

        composeRule.setContent {
            VoidHomeTheme {
                when {
                    showHintRu -> CompositionLocalProvider(LocalContext provides ruContext) {
                        LauncherScreen(
                            uiState = LauncherUiState(showGesturesHint = true),
                            deviceStatus = DeviceStatus(),
                            statusStreams = DeviceStatusStreams(DeviceStatus()),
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
                            onDismissGesturesHint = {},
                        )
                    }
                    showHintEn -> {
                        val enContext = createLocalizedContext(baseContext, AppLanguage.ENGLISH)
                        CompositionLocalProvider(LocalContext provides enContext) {
                            LauncherScreen(
                                uiState = LauncherUiState(showGesturesHint = true),
                                deviceStatus = DeviceStatus(),
                                statusStreams = DeviceStatusStreams(DeviceStatus()),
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
                                onDismissGesturesHint = {},
                            )
                        }
                    }
                    else -> FontSettingsDialog(
                        settings = fontSettings,
                        onSelectFont = {},
                        onUpdateFontColor = { _, _ -> },
                        onSelectTextStyle = { fontSettings = fontSettings.copy(textStyle = it) },
                        onUpdateTextStyleStrength = { _, _ -> },
                        onReset = {},
                        onDismiss = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // TalkBack / accessibility action activates without 450ms hold
        composeRule.onNodeWithTag("font_text_style_outline")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals(LauncherTextStyle.OUTLINE, fontSettings.textStyle)

        // Gestures hint RU check
        showHintRu = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gestures_hint_line_hold", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("Удерживайте элемент около полсекунды, чтобы изменить настройку")

        // Gestures hint EN check
        showHintRu = false
        showHintEn = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gestures_hint_line_hold", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("Hold an item for about half a second to change a setting")
    }

    @Test
    fun cityPickerDialog_shortTap_doesNotSelectCityOrSwitchMode() {
        val cities = listOf(
            CitySearchResult(1L, "Alpha City", "Region A", "Country A", 10.0, 10.0),
            CitySearchResult(2L, "Beta City", "Region B", "Country B", 20.0, 20.0),
        )
        var selectedCity: CitySearchResult? = null
        var selectedMode = WeatherLocationMode.MANUAL

        composeRule.setContent {
            VoidHomeTheme {
                CityPickerDialog(
                    pickerState = CityPickerUiState(
                        isOpen = true,
                        query = "City",
                        hasSearched = true,
                        results = StableList.from(cities),
                    ),
                    weatherState = StoredWeatherState(mode = selectedMode),
                    onDismiss = {},
                    onQueryChange = {},
                    onSubmitSearch = {},
                    onSelectCity = { selectedCity = it },
                    onSelectLocationMode = { selectedMode = it },
                    onLocationPermissionResult = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("city_result_1").performClick()
        composeRule.onNodeWithTag("weather_mode_auto").performClick()
        composeRule.onNodeWithTag("weather_mode_manual").performTouchInput {
            down(center)
            advanceEventTime(200L)
            up()
        }
        composeRule.waitForIdle()

        assertEquals(null, selectedCity)
        assertEquals(WeatherLocationMode.MANUAL, selectedMode)
    }

    @Test
    fun cityPickerDialog_holdAtLeast450ms_armsHighlightsAndActivatesCityAndMode() {
        val cities = listOf(
            CitySearchResult(1L, "Alpha City", "Region A", "Country A", 10.0, 10.0),
            CitySearchResult(2L, "Beta City", "Region B", "Country B", 20.0, 20.0),
        )
        var selectedCity: CitySearchResult? = null
        var selectedMode by mutableStateOf(WeatherLocationMode.MANUAL)

        composeRule.setContent {
            VoidHomeTheme {
                CityPickerDialog(
                    pickerState = CityPickerUiState(
                        isOpen = true,
                        query = "City",
                        hasSearched = true,
                        results = StableList.from(cities),
                    ),
                    weatherState = StoredWeatherState(mode = selectedMode),
                    onDismiss = {},
                    onQueryChange = {},
                    onSubmitSearch = {},
                    onSelectCity = { selectedCity = it },
                    onSelectLocationMode = { selectedMode = it },
                    onLocationPermissionResult = {},
                )
            }
        }
        composeRule.waitForIdle()

        val cityNode = composeRule.onNodeWithTag("city_result_1")
        assertEquals(false, cityNode.fetchSemanticsNode().config.getOrNull(HoldArmedKey))

        cityNode.performTouchInput {
            down(center)
            advanceEventTime(HOLD_MS + 30L)
            moveBy(Offset.Zero)
        }
        composeRule.mainClock.advanceTimeBy(HOLD_MS + 30L)
        composeRule.waitForIdle()
        assertEquals(cities[0], selectedCity)
        assertEquals(true, cityNode.fetchSemanticsNode().config.getOrNull(HoldArmedKey))

        cityNode.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(false, cityNode.fetchSemanticsNode().config.getOrNull(HoldArmedKey))

        // Hold Auto mode -> switches to AUTO
        val autoNode = composeRule.onNodeWithTag("weather_mode_auto")
        autoNode.performTouchInput {
            down(center)
            advanceEventTime(HOLD_MS + 30L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(WeatherLocationMode.AUTO, selectedMode)

        // Hold Manual mode -> switches back to MANUAL
        composeRule.onNodeWithTag("weather_mode_manual").performTouchInput {
            down(center)
            advanceEventTime(HOLD_MS + 30L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(WeatherLocationMode.MANUAL, selectedMode)
    }

    @Test
    fun cityPickerDialog_verticalSwipeOnCityList_scrollsWithoutSelecting() {
        val cities = (1L..15L).map { idx ->
            CitySearchResult(idx, "City $idx", "Region $idx", "Country", 10.0 + idx, 20.0 + idx)
        }
        var selectedCount = 0

        composeRule.setContent {
            VoidHomeTheme {
                CityPickerDialog(
                    pickerState = CityPickerUiState(
                        isOpen = true,
                        query = "City",
                        hasSearched = true,
                        results = StableList.from(cities),
                    ),
                    weatherState = StoredWeatherState(mode = WeatherLocationMode.MANUAL),
                    onDismiss = {},
                    onQueryChange = {},
                    onSubmitSearch = {},
                    onSelectCity = { selectedCount += 1 },
                    onSelectLocationMode = {},
                    onLocationPermissionResult = {},
                )
            }
        }
        composeRule.waitForIdle()

        val initialTop = composeRule.onNodeWithTag("city_result_3")
            .fetchSemanticsNode().boundsInRoot.top

        composeRule.onNodeWithTag("city_result_3").performTouchInput {
            down(center)
            moveBy(Offset(0f, -180f))
            advanceEventTime(16L)
            moveBy(Offset(0f, -180f))
            up()
        }
        composeRule.waitForIdle()

        assertEquals("Vertical swipe must not select a city", 0, selectedCount)
        val afterTop = composeRule.onNodeWithTag("city_result_3")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Vertical swipe on city row must scroll city list (before=$initialTop, after=$afterTop)",
            afterTop < initialTop - 20f,
        )
    }

    @Test
    fun switchPills_shortTap_togglesImmediately() {
        var clock12h by mutableStateOf(false)
        var clockSeconds by mutableStateOf(false)
        var clockDate by mutableStateOf(false)
        var alphabetVibration by mutableStateOf(true)
        var wallpaperSettings by mutableStateOf(
            WallpaperSettings(hasWallpaper = true, vignette = VignetteSettings(enabled = false)),
        )
        var mode by mutableStateOf(0)

        composeRule.setContent {
            VoidHomeTheme {
                when (mode) {
                    0 -> ClockSettingsDialog(
                        settings = ClockSettings(
                            is12Hour = clock12h,
                            showSeconds = clockSeconds,
                            showDateNearClock = clockDate,
                        ),
                        fontSettings = LauncherFontSettings(),
                        clockFlow = MutableStateFlow("14:25"),
                        dateFlow = MutableStateFlow("SUN, 29 NOV"),
                        screenOnFlow = MutableStateFlow(true),
                        onToggle12Hour = { clock12h = it },
                        onToggleShowSeconds = { clockSeconds = it },
                        onToggleShowDateNearClock = { clockDate = it },
                        onReset = {},
                        onDismiss = {},
                    )
                    1 -> AlphabetSettingsDialog(
                        settings = LauncherFontSettings(alphabetVibrationEnabled = alphabetVibration),
                        onUpdateAlphabetSettings = { _, _, _ -> },
                        onToggleAlphabetVibration = { alphabetVibration = it },
                        onResetAlphabet = {},
                        onDismiss = {},
                    )
                    else -> WallpaperSettingsDialog(
                        bitmap = null,
                        settings = wallpaperSettings,
                        errorMessage = null,
                        isLoading = false,
                        onPickImageUri = {},
                        onPickFailed = {},
                        onClearError = {},
                        onRemoveWallpaper = {},
                        onAdjustmentsChange = { _, _, _, _ -> },
                        onResetAdjustments = {},
                        onVignetteChange = { next, _ ->
                            wallpaperSettings = wallpaperSettings.copy(vignette = next)
                        },
                        onResetVignette = {},
                        onDismiss = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Short taps on Clock switches toggle immediately without hold
        composeRule.onNodeWithTag("clock_switch_12h_row").performClick()
        composeRule.onNodeWithTag("clock_switch_seconds_row").performClick()
        composeRule.onNodeWithTag("clock_switch_date_row").performClick()
        composeRule.waitForIdle()
        assertTrue(clock12h)
        assertTrue(clockSeconds)
        assertTrue(clockDate)

        // Short touch (50ms) on Alphabet vibration switch toggles immediately
        mode = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("alphabet_vibration_row").performTouchInput {
            down(center)
            advanceEventTime(50L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(false, alphabetVibration)

        // Short tap on Vignette switch row toggles immediately
        mode = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vignette_enable_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(wallpaperSettings.vignette.enabled)
    }

    @Test
    @Config(qualifiers = "en-w360dp-h340dp-xhdpi")
    fun switchPills_verticalSwipe_scrollsListWithoutToggling() {
        var clock12hToggles = 0
        var vignetteToggles = 0
        var mode by mutableStateOf(0)

        composeRule.setContent {
            VoidHomeTheme {
                when (mode) {
                    0 -> Box(modifier = Modifier.size(width = 360.dp, height = 340.dp)) {
                        ClockSettingsDialog(
                            settings = ClockSettings(),
                            fontSettings = LauncherFontSettings(),
                            clockFlow = MutableStateFlow("14:25"),
                            dateFlow = MutableStateFlow("SUN, 29 NOV"),
                            screenOnFlow = MutableStateFlow(true),
                            onToggle12Hour = { clock12hToggles += 1 },
                            onToggleShowSeconds = {},
                            onToggleShowDateNearClock = {},
                            onReset = {},
                            onDismiss = {},
                        )
                    }
                    else -> Box(modifier = Modifier.size(width = 360.dp, height = 440.dp)) {
                        WallpaperSettingsDialog(
                            bitmap = null,
                            settings = WallpaperSettings(hasWallpaper = true),
                            errorMessage = null,
                            isLoading = false,
                            onPickImageUri = {},
                            onPickFailed = {},
                            onClearError = {},
                            onRemoveWallpaper = {},
                            onAdjustmentsChange = { _, _, _, _ -> },
                            onResetAdjustments = {},
                            onVignetteChange = { _, _ -> vignetteToggles += 1 },
                            onResetVignette = {},
                            onDismiss = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val initialClockSwitchTop = composeRule.onNodeWithTag("clock_switch_12h_row")
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("clock_switch_12h_row").performTouchInput {
            down(center)
            moveBy(Offset(0f, -120f))
            advanceEventTime(16L)
            moveBy(Offset(0f, -120f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0, clock12hToggles)
        val afterClockSwitchTop = composeRule.onNodeWithTag("clock_switch_12h_row")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Vertical swipe on clock switch row must scroll dialog (before=$initialClockSwitchTop, after=$afterClockSwitchTop)",
            afterClockSwitchTop < initialClockSwitchTop - 20f,
        )

        mode = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vignette_enable_row").performScrollTo()
        composeRule.waitForIdle()
        val initialVignetteTop = composeRule.onNodeWithTag("vignette_enable_row")
            .fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("vignette_enable_row").performTouchInput {
            down(center)
            moveBy(Offset(0f, -140f))
            advanceEventTime(16L)
            moveBy(Offset(0f, -140f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0, vignetteToggles)
        val afterVignetteTop = composeRule.onNodeWithTag("vignette_enable_row")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Vertical swipe on vignette switch row must scroll dialog (before=$initialVignetteTop, after=$afterVignetteTop)",
            afterVignetteTop < initialVignetteTop - 20f,
        )
    }

    @Test
    fun appTouchSlider_100ConsecutiveMoves_emitsNothingWhileMoving_andFlushesOnceOnRelease() {
        assertEquals(250L, SLIDER_IDLE_EMIT_MS)
        val events = mutableListOf<String>()
        val changeEmissions = mutableListOf<Float>()
        val finishEmissions = mutableListOf<Float>()
        var sliderValue by mutableStateOf(0f)

        composeRule.setContent {
            VoidHomeTheme {
                Box(modifier = Modifier.size(width = 320.dp, height = 64.dp)) {
                    AppTouchSlider(
                        value = sliderValue,
                        valueRange = 0f..100f,
                        contentDescription = "test_slider_moves",
                        onValueChange = { next ->
                            sliderValue = next
                            changeEmissions += next
                            events += "change:$next"
                        },
                        onValueChangeFinished = { finalVal ->
                            finishEmissions += finalVal
                            events += "finish:$finalVal"
                        },
                        modifier = Modifier.testTag("idle_emit_test_slider"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val node = composeRule.onNodeWithTag("idle_emit_test_slider")
        node.performTouchInput {
            down(Offset(width * 0.05f, centerY))
            advanceEventTime(HOLD_MS + 30L)
            moveBy(Offset.Zero)
        }
        composeRule.mainClock.advanceTimeBy(HOLD_MS + 30L)
        composeRule.waitForIdle()

        // Reset counters right after arming; run 100 rapid moves without any 250ms pause
        changeEmissions.clear()
        finishEmissions.clear()
        events.clear()
        node.performTouchInput {
            for (step in 1..100) {
                val targetX = width * (0.05f + 0.90f * (step / 100f))
                moveTo(Offset(targetX, centerY), delayMillis = 2L)
            }
        }
        composeRule.waitForIdle()
        assertEquals(
            "Expected ZERO onValueChange calls during 100 continuous moves",
            0,
            changeEmissions.size,
        )
        assertEquals(0, finishEmissions.size)

        // Release: exactly 1 onValueChange with final value, followed by onValueChangeFinished
        node.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(1, changeEmissions.size)
        assertEquals(1, finishEmissions.size)
        val finalValue = finishEmissions.single()
        assertTrue("Expected final value near high end (> 90f), got $finalValue", finalValue > 90f)
        assertEquals(finalValue, changeEmissions.single(), 0.001f)
        assertEquals(listOf("change:$finalValue", "finish:$finalValue"), events)
    }

    @Test
    fun appTouchSlider_pause300ms_emitsOnceOnPause_andAvoidsDuplicateEmitOnRelease() {
        val changeEmissions = mutableListOf<Float>()
        val finishEmissions = mutableListOf<Float>()
        var sliderValue by mutableStateOf(0f)

        composeRule.setContent {
            VoidHomeTheme {
                Box(modifier = Modifier.size(width = 320.dp, height = 64.dp)) {
                    AppTouchSlider(
                        value = sliderValue,
                        valueRange = 0f..100f,
                        contentDescription = "test_slider_pause",
                        onValueChange = { next ->
                            sliderValue = next
                            changeEmissions += next
                        },
                        onValueChangeFinished = { finalVal ->
                            finishEmissions += finalVal
                        },
                        modifier = Modifier.testTag("pause_emit_test_slider"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val node = composeRule.onNodeWithTag("pause_emit_test_slider")

        // Case 1: drag -> pause 300ms -> drag further -> release
        node.performTouchInput {
            down(Offset(width * 0.10f, centerY))
            advanceEventTime(HOLD_MS + 30L)
            moveBy(Offset.Zero)
        }
        composeRule.mainClock.advanceTimeBy(HOLD_MS + 30L)
        composeRule.waitForIdle()
        changeEmissions.clear()
        finishEmissions.clear()

        node.performTouchInput {
            moveTo(Offset(width * 0.45f, centerY), delayMillis = 16L)
        }
        composeRule.waitForIdle()
        assertEquals("Move itself must not emit onValueChange", 0, changeEmissions.size)

        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals("300ms pause must emit once", 1, changeEmissions.size)
        val pauseValue = changeEmissions.single()
        assertTrue("Expected pause value around mid range (35..55), got $pauseValue", pauseValue in 35f..55f)

        node.performTouchInput {
            moveTo(Offset(width * 0.85f, centerY), delayMillis = 16L)
        }
        composeRule.waitForIdle()
        assertEquals("Move after pause must not emit immediately", 1, changeEmissions.size)

        node.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals("Release after new move must emit changed final value once", 2, changeEmissions.size)
        assertEquals(1, finishEmissions.size)
        assertTrue("Expected final value > 75f, got ${changeEmissions[1]}", changeEmissions[1] > 75f)
        assertEquals(changeEmissions[1], finishEmissions.single(), 0.001f)

        // Case 2: drag -> pause 300ms -> release without moving again (no duplicate emit)
        node.performTouchInput {
            down(Offset(width * 0.10f, centerY))
            advanceEventTime(HOLD_MS + 30L)
            moveBy(Offset.Zero)
        }
        composeRule.mainClock.advanceTimeBy(HOLD_MS + 30L)
        composeRule.waitForIdle()
        changeEmissions.clear()
        finishEmissions.clear()

        node.performTouchInput {
            moveTo(Offset(width * 0.60f, centerY), delayMillis = 16L)
        }
        composeRule.waitForIdle()
        assertEquals(0, changeEmissions.size)

        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(1, changeEmissions.size)

        node.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(
            "Release without movement after pause must NOT send duplicate identical value",
            1,
            changeEmissions.size,
        )
        assertEquals(1, finishEmissions.size)
        assertEquals(changeEmissions.single(), finishEmissions.single(), 0.001f)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun appTouchSlider_thumbLocalValueUpdatesEveryMoveEventWithoutRecomposition() {
        val changeEmissions = mutableListOf<Float>()
        var sliderValue by mutableStateOf(0f)
        var recompositionCount = 0
        var hostView: View? = null

        composeRule.setContent {
            hostView = LocalView.current
            VoidHomeTheme {
                Box(modifier = Modifier.size(width = 320.dp, height = 64.dp)) {
                    SideEffect { recompositionCount += 1 }
                    AppTouchSlider(
                        value = sliderValue,
                        valueRange = 0f..100f,
                        contentDescription = "test_slider_thumb",
                        onValueChange = { next ->
                            sliderValue = next
                            changeEmissions += next
                        },
                        onValueChangeFinished = {},
                        modifier = Modifier.testTag("thumb_draw_test_slider"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        fun captureNodeBitmap(rootView: View, targetNode: SemanticsNodeInteraction): Bitmap {
            val bounds = targetNode.fetchSemanticsNode().boundsInRoot
            return composeRule.runOnIdle {
                val fullBitmap = Bitmap.createBitmap(
                    rootView.width.coerceAtLeast(1),
                    rootView.height.coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888,
                )
                val canvas = Canvas(fullBitmap)
                rootView.draw(canvas)
                val left = bounds.left.roundToInt().coerceIn(0, fullBitmap.width - 1)
                val top = bounds.top.roundToInt().coerceIn(0, fullBitmap.height - 1)
                val cropW = bounds.width.roundToInt().coerceIn(1, fullBitmap.width - left)
                val cropH = bounds.height.roundToInt().coerceIn(1, fullBitmap.height - top)
                Bitmap.createBitmap(fullBitmap, left, top, cropW, cropH)
            }
        }

        fun measureThumbCenterX(bitmap: Bitmap): Float {
            // Sample band above the 6dp center track but inside the 11dp white thumb circle
            val yStart = (bitmap.height * 0.30f).roundToInt().coerceIn(0, bitmap.height - 1)
            val yEnd = (bitmap.height * 0.40f).roundToInt().coerceIn(yStart, bitmap.height - 1)
            var sumX = 0L
            var count = 0
            for (y in yStart..yEnd) {
                for (x in 0 until bitmap.width) {
                    val p = bitmap.getPixel(x, y)
                    if (android.graphics.Color.alpha(p) > 200 &&
                        android.graphics.Color.red(p) > 220 &&
                        android.graphics.Color.green(p) > 220 &&
                        android.graphics.Color.blue(p) > 220
                    ) {
                        sumX += x
                        count += 1
                    }
                }
            }
            assertTrue("Expected white thumb pixels in band $yStart..$yEnd, found $count", count > 0)
            return sumX.toFloat() / count.toFloat()
        }

        val node = composeRule.onNodeWithTag("thumb_draw_test_slider")
        node.performTouchInput {
            down(Offset(width * 0.05f, centerY))
            advanceEventTime(HOLD_MS + 30L)
            moveBy(Offset.Zero)
        }
        composeRule.mainClock.advanceTimeBy(HOLD_MS + 30L)
        composeRule.waitForIdle()

        changeEmissions.clear()
        val recompositionsBeforeMoves = recompositionCount
        val root = hostView!!
        val thumbXs = mutableListOf<Float>()
        val targetFractions = listOf(0.25f, 0.55f, 0.85f)
        for (fraction in targetFractions) {
            node.performTouchInput {
                moveTo(Offset(width * fraction, centerY), delayMillis = 16L)
            }
            composeRule.waitForIdle()
            assertEquals(
                "Moving finger to $fraction must NOT emit onValueChange",
                0,
                changeEmissions.size,
            )
            thumbXs += measureThumbCenterX(captureNodeBitmap(root, node))
        }

        assertEquals(
            "Moving slider thumb must NOT recompose parent scope",
            recompositionsBeforeMoves,
            recompositionCount,
        )
        assertTrue(
            "Thumb rendered X must advance on each move event: $thumbXs",
            thumbXs[0] < thumbXs[1] - 40f && thumbXs[1] < thumbXs[2] - 40f,
        )

        node.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(1, changeEmissions.size)
    }

    @Test
    fun launcherViewModel_sliders_doNotPersistWhileDragging_andPersistOnceOnFinish(): Unit = runBlocking {
        class CountingWallpaperRepo : WallpaperRepository {
            override val settings: Flow<WallpaperSettings> = MutableStateFlow(WallpaperSettings(hasWallpaper = true))
            override val wallpaperBitmap: StateFlow<ImageBitmap?> = MutableStateFlow(null)
            var adjustmentsSaveCount = 0
            var vignetteSaveCount = 0
            override suspend fun setWallpaperFromUri(uri: android.net.Uri) = WallpaperLoadResult.Success
            override suspend fun preparePendingSourceFromUri(uri: android.net.Uri) = WallpaperCropSourceResult.Failure("unused")
            override suspend fun loadExistingSourceForCrop() = WallpaperCropSourceResult.Failure("unused")
            override suspend fun applyCroppedWallpaper(
                transform: WallpaperCropTransform,
                fromPendingSource: Boolean,
                targetWidthPx: Int,
                targetHeightPx: Int,
            ) = WallpaperLoadResult.Success
            override suspend fun removeWallpaper() {}
            override suspend fun saveAdjustments(brightness: Float, saturation: Float, contrast: Float) {
                adjustmentsSaveCount += 1
            }
            override suspend fun resetAdjustments() {}
            override suspend fun saveVignette(vignette: VignetteSettings) {
                vignetteSaveCount += 1
            }
            override suspend fun resetVignette() {}
        }

        class CountingIndicatorRepo : IndicatorColorRepository {
            override val settings: Flow<IndicatorColorSettings> = MutableStateFlow(IndicatorColorSettings())
            var customColorsSaveCount = 0
            override suspend fun selectPreset(preset: IndicatorPalettePreset) {}
            override suspend fun updateCustomColors(colors: IndicatorPaletteColors) {
                customColorsSaveCount += 1
            }
            override suspend fun resetToClassic() {}
            override suspend fun selectBatteryStyle(style: BatteryIndicatorStyle) {}
            override suspend fun selectWifiStyle(style: SignalIndicatorStyle) {}
            override suspend fun selectMobileSignalStyle(style: SignalIndicatorStyle) {}
        }

        class CountingFontRepo : FontSettingsRepository {
            override val settings: Flow<LauncherFontSettings> = MutableStateFlow(LauncherFontSettings())
            var fontColorSaveCount = 0
            var textStrengthSaveCount = 0
            var alphabetSaveCount = 0
            override suspend fun selectFont(option: LauncherFontOption) {}
            override suspend fun updateFontColor(color: Color) {
                fontColorSaveCount += 1
            }
            override suspend fun selectTextStyle(style: LauncherTextStyle) {}
            override suspend fun updateTextStyleStrength(strength: Float) {
                textStrengthSaveCount += 1
            }
            override suspend fun resetToDefault() {}
            override suspend fun updateAlphabetSettings(textSizeSp: Float, touchWidthDp: Float) {
                alphabetSaveCount += 1
            }
            override suspend fun updateAlphabetVibration(enabled: Boolean) {}
            override suspend fun resetAlphabetSettings() {}
        }

        class MinimalAppsRepo : AppsRepository {
            override val homeAppKeys: Flow<List<String>> = MutableStateFlow(emptyList())
            override val homeIconStyle: Flow<HomeIconStyle> = MutableStateFlow(HomeIconStyle.SYSTEM)
            override suspend fun loadInstalledApps() = emptyList<InstalledApp>()
            override fun getCachedAppIcon(app: InstalledApp): ImageBitmap? = null
            override fun getCachedAppColor(app: InstalledApp): Color? = null
            override suspend fun preloadAppIconsChanged(apps: List<InstalledApp>) = false
            override suspend fun addHomeApp(componentKey: String): Boolean = true
            override suspend fun removeHomeApp(componentKey: String) {}
            override suspend fun saveHomeAppOrder(orderedKeys: List<String>) {}
            override suspend fun setHomeIconStyle(style: HomeIconStyle) {}
            override fun launchApp(app: InstalledApp) = true
            override fun openAppInfo(packageName: String) {}
            override fun uninstallApp(packageName: String) {}
            override fun isDefaultLauncher(): Boolean = true
            override fun openHomeSettings() {}
        }

        val wallpaperRepo = CountingWallpaperRepo()
        val indicatorRepo = CountingIndicatorRepo()
        val fontRepo = CountingFontRepo()
        val vm = LauncherViewModel(
            repository = MinimalAppsRepo(),
            wallpaperRepository = wallpaperRepo,
            indicatorColorRepository = indicatorRepo,
            fontSettingsRepository = fontRepo,
        )

        // All 6 slider methods with persistNow = false must NOT write to repositories even after >200ms
        vm.onWallpaperAdjustmentsChanged(brightness = 0.8f, persistNow = false)
        vm.onVignetteChanged(VignetteSettings(enabled = true, strength = 0.7f), persistNow = false)
        vm.onUpdateCustomIndicatorColorsChange(IndicatorPaletteColors(Color.Cyan, Color.Yellow, Color.Red), persistNow = false)
        vm.onUpdateFontColorChange(Color.Green, persistNow = false)
        vm.onUpdateTextStyleStrengthChange(0.85f, persistNow = false)
        vm.onUpdateAlphabetSettingsChange(textSizeSp = 15f, touchWidthDp = 50f, persistNow = false)
        delay(250L)

        assertEquals(0, wallpaperRepo.adjustmentsSaveCount)
        assertEquals(0, wallpaperRepo.vignetteSaveCount)
        assertEquals(0, indicatorRepo.customColorsSaveCount)
        assertEquals(0, fontRepo.fontColorSaveCount)
        assertEquals(0, fontRepo.textStrengthSaveCount)
        assertEquals(0, fontRepo.alphabetSaveCount)

        // With persistNow = true each writes cleanly once
        vm.onWallpaperAdjustmentsChanged(brightness = 0.75f, persistNow = true)
        vm.onVignetteChanged(VignetteSettings(enabled = true, strength = 0.8f), persistNow = true)
        vm.onUpdateCustomIndicatorColorsChange(IndicatorPaletteColors(Color.Magenta, Color.Yellow, Color.Red), persistNow = true)
        vm.onUpdateFontColorChange(Color.Cyan, persistNow = true)
        vm.onUpdateTextStyleStrengthChange(0.90f, persistNow = true)
        vm.onUpdateAlphabetSettingsChange(textSizeSp = 16f, touchWidthDp = 54f, persistNow = true)
        delay(50L)

        assertEquals(1, wallpaperRepo.adjustmentsSaveCount)
        assertEquals(1, wallpaperRepo.vignetteSaveCount)
        assertEquals(1, indicatorRepo.customColorsSaveCount)
        assertEquals(1, fontRepo.fontColorSaveCount)
        assertEquals(1, fontRepo.textStrengthSaveCount)
        assertEquals(1, fontRepo.alphabetSaveCount)
    }

    @Test
    fun hideImeHard_doesNotCrashInRobolectric() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val unattachedView = View(context)
        hideImeHard(unattachedView)

        var attachedView: View? = null
        composeRule.setContent {
            attachedView = LocalView.current
        }
        composeRule.waitForIdle()
        hideImeHard(attachedView!!)
    }

    @Test
    fun launcherScreen_emergencyImeExit_firesOnlyWhenImeVisibleWithoutSearchFocusOrCityDialog() {
        var imeVisibleOverride by mutableStateOf(true)
        var cityPickerOpen by mutableStateOf(true)
        var hideImeHardCalls = 0

        composeRule.setContent {
            VoidHomeTheme {
                LauncherScreen(
                    uiState = LauncherUiState(
                        cityPickerState = CityPickerUiState(isOpen = cityPickerOpen),
                    ),
                    deviceStatus = DeviceStatus(),
                    statusStreams = DeviceStatusStreams(DeviceStatus()),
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
                    isImeVisibleOverride = imeVisibleOverride,
                    onHideImeHard = { hideImeHardCalls += 1 },
                )
            }
        }
        composeRule.waitForIdle()

        // 1. CityPickerDialog is open + IME visible -> emergency exit must NOT fire
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        assertEquals(0, hideImeHardCalls)

        // 2. CityPickerDialog closes while search is unfocused and IME remains visible ->
        //    only LaunchedEffect emergency exit can fire after 400ms
        cityPickerOpen = false
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(0, hideImeHardCalls)
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()
        assertEquals(1, hideImeHardCalls)

        // 3. When search field IS focused while IME is visible -> emergency exit must NOT fire
        imeVisibleOverride = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_field").performClick()
        composeRule.waitForIdle()
        imeVisibleOverride = true
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        assertEquals(1, hideImeHardCalls)
    }

    @Test
    fun aboutDialog_displaysVersionRowFromBuildConfig_en() {
        val baseContext = ApplicationProvider.getApplicationContext<android.content.Context>()
        @Suppress("DEPRECATION")
        val pkgVersionName = baseContext.packageManager.getPackageInfo(baseContext.packageName, 0).versionName
        assertEquals(BuildConfig.VERSION_NAME, pkgVersionName)

        composeRule.setContent {
            VoidHomeTheme {
                AboutVoidHomeDialog(onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("about_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("about_version_row")
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText("Version ${BuildConfig.VERSION_NAME}")))
        composeRule.onNodeWithTag("about_app_version")
            .assertTextEquals("Version ${BuildConfig.VERSION_NAME}")
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h640dp-xhdpi")
    fun aboutDialog_displaysVersionRowFromBuildConfig_ru() {
        val baseContext = ApplicationProvider.getApplicationContext<android.content.Context>()
        @Suppress("DEPRECATION")
        val pkgVersionName = baseContext.packageManager.getPackageInfo(baseContext.packageName, 0).versionName
        assertEquals(BuildConfig.VERSION_NAME, pkgVersionName)

        composeRule.setContent {
            VoidHomeTheme {
                AboutVoidHomeDialog(onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("about_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("about_version_row")
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText("Версия ${BuildConfig.VERSION_NAME}")))
        composeRule.onNodeWithTag("about_app_version")
            .assertTextEquals("Версия ${BuildConfig.VERSION_NAME}")
    }
}
