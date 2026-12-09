package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppsRepository
import com.example.data.BatteryIndicatorStyle
import com.example.data.DEFAULT_TEXT_STYLE_STRENGTH
import com.example.data.DefaultFontSettingsRepository
import com.example.data.DefaultGesturesHintRepository
import com.example.data.DefaultLanguageRepository
import com.example.data.DeviceStatus
import com.example.data.IndicatorPalettePreset
import com.example.data.LauncherFontOption
import com.example.data.LauncherTextStyle
import com.example.data.MobileDataIndicatorState
import com.example.data.SignalIndicatorStyle
import com.example.data.VignetteSettings
import com.example.data.WallpaperSettings
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.ui.BatteryStyledIndicator
import com.example.ui.CellularSignalIconGlyph
import com.example.ui.CellularStyledSignalIndicator
import com.example.ui.HomeAppIconStyled
import com.example.ui.LauncherScreen
import com.example.ui.LauncherViewModel
import com.example.ui.MinimalSearchBar
import com.example.ui.MobileDataTrafficIndicator
import com.example.ui.WifiStyledSignalIndicator
import com.example.ui.rememberLauncherTextRenderSpec
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidHomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ru-w360dp-h640dp-xhdpi")
class UiFixesNew27RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class TestAppsRepo(
        private val apps: List<InstalledApp>,
        initialHomeKeys: List<String>,
        initialStyle: HomeIconStyle = HomeIconStyle.MONOGRAM,
    ) : AppsRepository {
        private val homeKeys = MutableStateFlow(initialHomeKeys)
        private val iconStyle = MutableStateFlow(initialStyle)
        override val homeAppKeys: Flow<List<String>> = homeKeys
        override val homeIconStyle: Flow<HomeIconStyle> = iconStyle
        override suspend fun loadInstalledApps(): List<InstalledApp> = apps
        override suspend fun addHomeApp(componentKey: String): Boolean = false
        override suspend fun removeHomeApp(componentKey: String) {}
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

    private fun captureNodeBitmap(
        rootView: View,
        node: SemanticsNodeInteraction,
    ): Bitmap {
        val bounds = node.fetchSemanticsNode().boundsInRoot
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

    private fun countDarkPixels(bitmap: Bitmap, maxRgb: Int = 90): Int {
        var dark = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val p = bitmap.getPixel(x, y)
                if (android.graphics.Color.alpha(p) > 20 &&
                    android.graphics.Color.red(p) < maxRgb &&
                    android.graphics.Color.green(p) < maxRgb &&
                    android.graphics.Color.blue(p) < maxRgb
                ) {
                    dark += 1
                }
            }
        }
        return dark
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `alphabet rail draws dark glyph outline in OUTLINE mode and zero dark contour in NONE or GLOW`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = DefaultFontSettingsRepository(context)
        val langRepo = DefaultLanguageRepository(context) { Locale.US }
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            fontRepo.selectTextStyle(LauncherTextStyle.OUTLINE)
            fontRepo.updateTextStyleStrength(DEFAULT_TEXT_STYLE_STRENGTH)
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }
        val apps = listOf(
            InstalledApp("Alpha", "com.alpha", "Main"),
            InstalledApp("Bravo", "com.bravo", "Main"),
            InstalledApp("Charlie", "com.charlie", "Main"),
        )
        val viewModel = LauncherViewModel(
            repository = TestAppsRepo(apps, listOf(apps.first().componentKey)),
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = langRepo,
        )

        val greenWallpaper = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(0, 200, 83))
        }.asImageBitmap()
        lateinit var hostView: View
        composeRule.setContent {
            hostView = LocalView.current.rootView
            val state by viewModel.uiState.collectAsState()
            VoidHomeTheme(fontOption = state.fontSettings.fontOption) {
                LauncherScreen(
                    uiState = state.copy(
                        wallpaperBitmap = greenWallpaper,
                        wallpaperSettings = state.wallpaperSettings.copy(
                            hasWallpaper = true,
                            brightness = WallpaperSettings.MAX_BRIGHTNESS,
                            vignette = VignetteSettings(enabled = false),
                        ),
                    ),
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
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes().isNotEmpty()
        }

        // OUTLINE: must actually draw visible dark pixels around rail letters (fixed TextMeasurer cache collision)
        val railNode = composeRule.onNodeWithTag("alphabet_rail")
        val outlineBmp = captureNodeBitmap(hostView, railNode)
        val outlineDarkPixels = countDarkPixels(outlineBmp, maxRgb = 95)
        var outlineBrightPixels = 0
        var sampleMinGreen = 255
        var sampleMinRgbSum = 765
        var sampleMinPixel = 0
        for (y in 0 until outlineBmp.height) {
            for (x in 0 until outlineBmp.width) {
                val p = outlineBmp.getPixel(x, y)
                val r = android.graphics.Color.red(p)
                val g = android.graphics.Color.green(p)
                val b = android.graphics.Color.blue(p)
                if (r > 200 && g > 200 && b > 200) outlineBrightPixels++
                if (g < sampleMinGreen) sampleMinGreen = g
                if (r + g + b < sampleMinRgbSum) {
                    sampleMinRgbSum = r + g + b
                    sampleMinPixel = p
                }
            }
        }
        val railSemantics = railNode.fetchSemanticsNode()
        assertTrue(
            "Alphabet rail in OUTLINE mode must render visible dark outline pixels (got dark=$outlineDarkPixels, bright=$outlineBrightPixels, size=${outlineBmp.width}x${outlineBmp.height}, minGreen=$sampleMinGreen, darkest=0x${Integer.toHexString(sampleMinPixel)}, hasOutline=${railSemantics.config.getOrElse(com.example.ui.AlphabetRailHasOutlineKey) { false }}, stroke=${railSemantics.config.getOrElse(com.example.ui.AlphabetRailOutlineWidthPxKey) { -1f }})",
            outlineDarkPixels > 40,
        )

        // NONE & GLOW: must have zero dark contour pixels on the rail
        for (style in listOf(LauncherTextStyle.NONE, LauncherTextStyle.GLOW)) {
            runBlocking { fontRepo.selectTextStyle(style) }
            composeRule.waitForIdle()
            val bmp = captureNodeBitmap(hostView, railNode)
            val darkPixels = countDarkPixels(bmp, maxRgb = 70)
            assertEquals(
                "Alphabet rail in $style mode must have 0 dark outline pixels",
                0,
                darkPixels,
            )
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `ScrubberActiveBadge has exact 42dp bounds and centers wide and narrow glyphs in both OUTLINE and NONE`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = DefaultFontSettingsRepository(context)
        val langRepo = DefaultLanguageRepository(context) { Locale.forLanguageTag("ru-RU") }
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            fontRepo.selectTextStyle(LauncherTextStyle.OUTLINE)
            fontRepo.updateTextStyleStrength(0.6f)
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }
        // Build index buckets in deterministic order: I, R, W, Ж, Л, М, Р, Ф, Ш
        val targetChars = listOf('I', 'R', 'W', 'Ж', 'Л', 'М', 'Р', 'Ф', 'Ш')
        val apps = targetChars.mapIndexed { idx, ch ->
            InstalledApp("${ch}App$idx", "com.probe.char$idx", "Main")
        }
        val viewModel = LauncherViewModel(
            repository = TestAppsRepo(apps, emptyList()),
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = langRepo,
        )

        val greenWallpaper = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(0, 200, 83))
        }.asImageBitmap()
        lateinit var hostView: View
        composeRule.setContent {
            hostView = LocalView.current.rootView
            val state by viewModel.uiState.collectAsState()
            VoidHomeTheme(fontOption = state.fontSettings.fontOption) {
                LauncherScreen(
                    uiState = state.copy(
                        wallpaperBitmap = greenWallpaper,
                        wallpaperSettings = state.wallpaperSettings.copy(
                            hasWallpaper = true,
                            brightness = WallpaperSettings.MAX_BRIGHTNESS,
                            vignette = VignetteSettings(enabled = false),
                        ),
                    ),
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
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes().isNotEmpty()
        }

        val railBounds = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode().boundsInRoot
        val railNode = composeRule.onNodeWithTag("alphabet_rail")
        val badgeNode = composeRule.onNodeWithTag("niagara_active_badge", useUnmergedTree = true)
        val expectedBadgePx = with(composeRule.density) { 42.dp.toPx() }.roundToInt()
        val railSymbols = viewModel.uiState.value.indexData.railSymbols
        assertTrue("Expected all target chars in railSymbols=$railSymbols", railSymbols.containsAll(targetChars))

        for (style in listOf(LauncherTextStyle.OUTLINE, LauncherTextStyle.NONE)) {
            runBlocking { fontRepo.selectTextStyle(style) }
            for (font in listOf(LauncherFontOption.DEFAULT, LauncherFontOption.ROBOTO, LauncherFontOption.JETBRAINS_MONO)) {
                runBlocking { fontRepo.selectFont(font) }
                composeRule.waitForIdle()

                for (ch in targetChars) {
                    val idx = railSymbols.indexOf(ch)
                    val slotFraction = (idx + 0.5f) / railSymbols.size
                    val touchY = (railBounds.height * slotFraction).coerceIn(4f, railBounds.height - 4f)
                    railNode.performTouchInput {
                        down(Offset(railBounds.width * 0.5f, touchY))
                    }
                    composeRule.waitForIdle()

                    val bmp = captureNodeBitmap(hostView, badgeNode)
                    assertEquals(
                        "Badge width must equal full 42.dp ($expectedBadgePx px) regardless of 38.dp rail",
                        expectedBadgePx,
                        bmp.width,
                    )
                    assertEquals(expectedBadgePx, bmp.height)

                    // Find white glyph pixels inside the ring interior (skip outer ring margin of 18 px)
                    var minWX = Int.MAX_VALUE
                    var maxWX = -1
                    var minWY = Int.MAX_VALUE
                    var maxWY = -1
                    for (y in 18 until bmp.height - 18) {
                        for (x in 18 until bmp.width - 18) {
                            val p = bmp.getPixel(x, y)
                            if (android.graphics.Color.red(p) > 220 &&
                                android.graphics.Color.green(p) > 220 &&
                                android.graphics.Color.blue(p) > 220
                            ) {
                                minWX = minOf(minWX, x)
                                maxWX = maxOf(maxWX, x)
                                minWY = minOf(minWY, y)
                                maxWY = maxOf(maxWY, y)
                            }
                        }
                    }
                    assertTrue("Expected white glyph pixels for $ch ($font / $style)", minWX <= maxWX)
                    val glyphCenterX = (minWX + maxWX) / 2f
                    val glyphCenterY = (minWY + maxWY) / 2f
                    val ringCenterX = (bmp.width - 1) / 2f
                    val ringCenterY = (bmp.height - 1) / 2f
                    val diffX = abs(glyphCenterX - ringCenterX)
                    val diffY = abs(glyphCenterY - ringCenterY)
                    assertTrue(
                        "Horizontal centering error too high for '$ch' ($font, $style): diffX=$diffX (glyph [$minWX..$maxWX] vs center $ringCenterX)",
                        diffX <= 1.5f,
                    )
                    assertTrue(
                        "Vertical centering error too high for '$ch' ($font, $style): diffY=$diffY (glyph [$minWY..$maxWY] vs center $ringCenterY)",
                        diffY <= 1.5f,
                    )

                    railNode.performTouchInput { up() }
                    composeRule.waitForIdle()
                }
            }
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `search pill, mobile data, battery, signal indicators, and linear icons render dark outline ONLY at OUTLINE`() {
        var textStyle by mutableStateOf(LauncherTextStyle.OUTLINE)
        val palette = IndicatorPalettePreset.CLASSIC.colors
        val viber = InstalledApp("Viber", "com.viber.voip", "Main")
        val unknown = InstalledApp("Custom", "com.custom.app", "Main")
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current.rootView
            val spec = rememberLauncherTextRenderSpec(
                textStyle = textStyle,
                strength = 0.7f,
                fontColor = PureWhite,
            )
            val measurer = rememberTextMeasurer()
            val percent50 = remember { mutableStateOf(50f) }
            VoidHomeTheme {
                Column(
                    modifier = Modifier
                        .size(width = 320.dp, height = 420.dp)
                        .background(Color.White)
                        .padding(12.dp),
                ) {
                    MinimalSearchBar(
                        query = "",
                        isSearchActive = false,
                        fontColor = PureWhite,
                        textMeasurer = measurer,
                        interactive = false,
                        tagPrefix = "new27_",
                        onQueryChange = {},
                        onCloseSearch = {},
                        onSearchAction = {},
                        textRenderSpec = spec,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MobileDataTrafficIndicator(
                            state = MobileDataIndicatorState.OFFLINE_OR_DISABLED,
                            activeColor = palette.high,
                            plateSize = 34.dp,
                            disableAnimations = true,
                            textRenderSpec = spec,
                            testTagName = "new27_mobile_data",
                        )
                        BatteryStyledIndicator(
                            style = BatteryIndicatorStyle.RAYS_20,
                            percent = 50,
                            isCharging = false,
                            paletteColors = palette,
                            fontFamily = LauncherFontOption.DEFAULT.fontFamily,
                            isMonospace = false,
                            fontColor = PureWhite,
                            disableAnimations = true,
                            tagPrefix = "new27_",
                            textRenderSpec = spec,
                            modifier = Modifier
                                .size(96.dp)
                                .testTag("new27_battery_rays"),
                        )
                        BatteryStyledIndicator(
                            style = BatteryIndicatorStyle.RING,
                            percent = 50,
                            isCharging = false,
                            paletteColors = palette,
                            fontFamily = LauncherFontOption.DEFAULT.fontFamily,
                            isMonospace = false,
                            fontColor = PureWhite,
                            disableAnimations = true,
                            tagPrefix = "new27_ring_",
                            textRenderSpec = spec,
                            modifier = Modifier
                                .size(64.dp)
                                .testTag("new27_battery_ring"),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WifiStyledSignalIndicator(
                            style = SignalIndicatorStyle.ARCS,
                            percentState = percent50,
                            paletteColors = palette,
                            barWidth = 36.dp,
                            textRenderSpec = spec,
                            modifier = Modifier.testTag("new27_wifi_arcs"),
                        )
                        CellularStyledSignalIndicator(
                            style = SignalIndicatorStyle.CUBE,
                            signalPercentState = percent50,
                            paletteColors = palette,
                            barWidth = 36.dp,
                            displayedPercent = 50,
                            isSignalLost = false,
                            textRenderSpec = spec,
                            modifier = Modifier.testTag("new27_cell_cube"),
                        )
                        CellularSignalIconGlyph(
                            percentState = percent50,
                            paletteColors = palette,
                            textRenderSpec = spec,
                            modifier = Modifier.testTag("new27_cell_glyph"),
                        )
                        HomeAppIconStyled(
                            app = viber,
                            style = HomeIconStyle.MONOGRAM,
                            cachedSystemIcon = null,
                            textRenderSpec = spec,
                            modifier = Modifier
                                .size(24.dp)
                                .testTag("new27_viber_icon"),
                        )
                        HomeAppIconStyled(
                            app = unknown,
                            style = HomeIconStyle.SYSTEM,
                            cachedSystemIcon = null,
                            textRenderSpec = spec,
                            modifier = Modifier
                                .size(24.dp)
                                .testTag("new27_system_icon"),
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val tags = listOf(
            "new27_search_bar_container",
            "new27_mobile_data",
            "new27_battery_rays",
            "new27_battery_ring",
            "new27_wifi_arcs",
            "new27_cell_cube",
            "new27_cell_glyph",
            "new27_viber_icon",
            "new27_system_icon",
        )

        // At OUTLINE, every element has dark contour pixels over white background
        for (tag in tags) {
            val bmp = captureNodeBitmap(hostView, composeRule.onNodeWithTag(tag, useUnmergedTree = true))
            val dark = countDarkPixels(bmp, maxRgb = 100)
            assertTrue("Expected dark outline pixels on $tag in OUTLINE mode (got $dark)", dark > 8)
        }

        // At NONE and GLOW, NONE of these elements may draw any dark outline pixels
        for (nonOutline in listOf(LauncherTextStyle.NONE, LauncherTextStyle.GLOW)) {
            textStyle = nonOutline
            composeRule.waitForIdle()
            for (tag in tags) {
                val bmp = captureNodeBitmap(hostView, composeRule.onNodeWithTag(tag, useUnmergedTree = true))
                val dark = countDarkPixels(bmp, maxRgb = 80)
                val samples = buildList {
                    for (y in 0 until bmp.height) {
                        for (x in 0 until bmp.width) {
                            val p = bmp.getPixel(x, y)
                            if (android.graphics.Color.red(p) < 80 &&
                                android.graphics.Color.green(p) < 80 &&
                                android.graphics.Color.blue(p) < 80
                            ) {
                                add("($x,$y)=0x${Integer.toHexString(p)}")
                                if (size >= 6) break
                            }
                        }
                        if (size >= 6) break
                    }
                }
                assertEquals(
                    "Expected 0 dark outline pixels on $tag in $nonOutline mode (got $dark, samples=$samples)",
                    0,
                    dark,
                )
            }
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `RAYS_20 charging BatteryPercentLabel in SHADOW and GLOW produces no dark rectangular box across blink frames`() {
        val palette = IndicatorPalettePreset.CLASSIC.colors
        var textStyle by mutableStateOf(LauncherTextStyle.SHADOW)
        lateinit var hostView: View

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.setContent {
                hostView = LocalView.current.rootView
                val spec = rememberLauncherTextRenderSpec(
                    textStyle = textStyle,
                    strength = 0.8f,
                    fontColor = PureWhite,
                )
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .background(Color(0xFF80C0FF)),
                    contentAlignment = Alignment.Center,
                ) {
                    BatteryStyledIndicator(
                        style = BatteryIndicatorStyle.RAYS_20,
                        percent = 25,
                        isCharging = true,
                        paletteColors = palette,
                        fontFamily = LauncherFontOption.DEFAULT.fontFamily,
                        isMonospace = false,
                        fontColor = PureWhite,
                        disableAnimations = false,
                        tagPrefix = "blink_",
                        textRenderSpec = spec,
                        modifier = Modifier
                            .size(96.dp)
                            .testTag("blink_rays_20"),
                    )
                }
            }

            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()

            for (style in listOf(LauncherTextStyle.SHADOW, LauncherTextStyle.GLOW)) {
                textStyle = style
                composeRule.mainClock.advanceTimeByFrame()
                composeRule.waitForIdle()

                for (advanceMs in longArrayOf(0L, 250L, 325L, 450L)) {
                    if (advanceMs > 0L) {
                        composeRule.mainClock.advanceTimeBy(advanceMs)
                        composeRule.waitForIdle()
                    }
                    val pctNode = composeRule.onNodeWithTag("blink_battery_percent_text", useUnmergedTree = true)
                    val pctBmp = captureNodeBitmap(hostView, pctNode)
                    // In the 4 outer corners of the text bounding box (away from glyph stroke centers),
                    // pixels must remain light blue background (~0x80C0FF: R~128, G~192, B~255), NOT darkened into a rectangular slab!
                    val corners = listOf(
                        0 to 0,
                        pctBmp.width - 1 to 0,
                        0 to pctBmp.height - 1,
                        pctBmp.width - 1 to pctBmp.height - 1,
                    )
                    for ((cx, cy) in corners) {
                        val px = pctBmp.getPixel(cx, cy)
                        val blue = android.graphics.Color.blue(px)
                        val green = android.graphics.Color.green(px)
                        assertTrue(
                            "Expected clean background without rectangular layer artifact at corner ($cx,$cy) of % label in $style @ +${advanceMs}ms, got 0x${Integer.toHexString(px)}",
                            blue > 210 && green > 155,
                        )
                    }
                }
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }
}
