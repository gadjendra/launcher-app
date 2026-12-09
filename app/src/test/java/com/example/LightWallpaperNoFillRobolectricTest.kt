package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.data.BatteryIndicatorStyle
import com.example.data.DEFAULT_TEXT_STYLE_STRENGTH
import com.example.data.IndicatorPalettePreset
import com.example.data.LauncherFontOption
import com.example.data.LauncherTextStyle
import com.example.data.MobileDataIndicatorState
import com.example.data.SignalIndicatorStyle
import com.example.ui.BatteryStyledIndicator
import com.example.ui.CellularSignalIconGlyph
import com.example.ui.CellularStyledSignalIndicator
import com.example.ui.MinimalSearchBar
import com.example.ui.MobileDataIndicatorStateKey
import com.example.ui.MobileDataPulseAlphaProviderKey
import com.example.ui.MobileDataTrafficIndicator
import com.example.ui.SignalStylePreviewThumbnail
import com.example.ui.WifiStyledSignalIndicator
import com.example.ui.buildLauncherTextRenderSpec
import com.example.ui.rememberLauncherTextRenderSpec
import com.example.ui.resolveGraphicOutlineStyle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.VoidHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ru-w360dp-h640dp-xhdpi")
class LightWallpaperNoFillRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun captureNodeBitmap(rootView: View, node: SemanticsNodeInteraction): Bitmap {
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

    @Test
    fun `resolveGraphicOutlineStyle provides dark contour ONLY at OUTLINE and preserves shadow or glow effects`() {
        val density = composeRule.density
        val noneSpec = buildLauncherTextRenderSpec(LauncherTextStyle.NONE, 0.5f, PureWhite, density)
        val outlineSpec = buildLauncherTextRenderSpec(LauncherTextStyle.OUTLINE, 0.8f, PureWhite, density)
        val shadowSpec = buildLauncherTextRenderSpec(LauncherTextStyle.SHADOW, 0.6f, PureWhite, density)
        val glowSpec = buildLauncherTextRenderSpec(LauncherTextStyle.GLOW, 0.6f, PureWhite, density)

        val noneGraphic = resolveGraphicOutlineStyle(noneSpec)
        val outlineGraphic = resolveGraphicOutlineStyle(outlineSpec)
        val shadowGraphic = resolveGraphicOutlineStyle(shadowSpec)
        val glowGraphic = resolveGraphicOutlineStyle(glowSpec)

        assertEquals(false, noneGraphic.hasOutline)
        assertEquals(0f, noneGraphic.outlineColor.alpha, 0.001f)
        assertNull(noneGraphic.shadowOffset)
        assertNull(noneGraphic.glowColor)

        assertEquals(true, outlineGraphic.hasOutline)
        assertTrue(outlineGraphic.outlineWidthMultiplier > noneGraphic.outlineWidthMultiplier)
        assertTrue(outlineGraphic.outlineColor.alpha >= 0.84f)

        assertEquals(false, shadowGraphic.hasOutline)
        assertEquals(0f, shadowGraphic.outlineColor.alpha, 0.001f)
        assertNotNull(shadowGraphic.shadowOffset)
        assertNotNull(shadowGraphic.shadowColor)

        assertEquals(false, glowGraphic.hasOutline)
        assertEquals(0f, glowGraphic.outlineColor.alpha, 0.001f)
        assertNotNull(glowGraphic.glowColor)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `MinimalSearchBar has transparent interior over white wallpaper and keeps outline, search text, and close button`() {
        var currentQuery = ""
        var closedCount = 0
        lateinit var hostView: View

        composeRule.setContent {
            VoidHomeTheme {
                hostView = LocalView.current.rootView
                var query by remember { mutableStateOf("") }
                var searchActive by remember { mutableStateOf(true) }
                val textMeasurer = rememberTextMeasurer()
                val textRenderSpec = rememberLauncherTextRenderSpec(
                    textStyle = LauncherTextStyle.OUTLINE,
                    strength = DEFAULT_TEXT_STYLE_STRENGTH,
                    fontColor = PureWhite,
                )
                Box(
                    modifier = Modifier
                        .size(width = 300.dp, height = 80.dp)
                        .background(Color.White)
                        .padding(12.dp)
                        .testTag("white_bg_host"),
                    contentAlignment = Alignment.Center,
                ) {
                    MinimalSearchBar(
                        query = query,
                        isSearchActive = searchActive,
                        fontColor = PureWhite,
                        textMeasurer = textMeasurer,
                        interactive = true,
                        tagPrefix = "probe_",
                        onQueryChange = {
                            query = it
                            currentQuery = it
                        },
                        onCloseSearch = {
                            closedCount += 1
                            query = ""
                            searchActive = false
                        },
                        onSearchAction = {},
                        textRenderSpec = textRenderSpec,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val searchContainer = composeRule.onNodeWithTag("probe_search_bar_container", useUnmergedTree = true)
        searchContainer.assertIsDisplayed()
        composeRule.onNodeWithTag("probe_search_leading_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("search_field", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("clear_search_button", useUnmergedTree = true).assertIsDisplayed()

        val bitmap = captureNodeBitmap(hostView, searchContainer)

        // Interior far-right of text placeholder and left of clear button must stay bright white (no ObsidianSurface #0D0D10 fill).
        val interiorSampleX = (bitmap.width * 0.72f).toInt()
        val interiorSampleY = (bitmap.height * 0.50f).toInt()
        val interiorPixel = bitmap.getPixel(interiorSampleX, interiorSampleY)
        assertTrue(
            "Expected transparent search pill interior to show white background (pixel=0x${Integer.toHexString(interiorPixel)})",
            android.graphics.Color.red(interiorPixel) > 235 &&
                android.graphics.Color.green(interiorPixel) > 235 &&
                android.graphics.Color.blue(interiorPixel) > 235,
        )

        // Top border contour must contain dark outline pixels so the pill is visible on white wallpaper.
        var hasDarkBorder = false
        for (y in 0 until (bitmap.height / 5).coerceAtLeast(5)) {
            val px = bitmap.getPixel(bitmap.width / 2, y)
            if (android.graphics.Color.red(px) < 120 &&
                android.graphics.Color.green(px) < 120 &&
                android.graphics.Color.blue(px) < 120
            ) {
                hasDarkBorder = true
                break
            }
        }
        assertTrue("Expected dark outer contour along search pill edge on white wallpaper", hasDarkBorder)

        composeRule.onNodeWithTag("clear_search_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(1, closedCount)
        assertEquals("", currentQuery)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `MobileDataTrafficIndicator renders all 3 states without dark plate fill and preserves pulse`() {
        var indicatorState by mutableStateOf(MobileDataIndicatorState.OFFLINE_OR_DISABLED)
        val palette = IndicatorPalettePreset.CLASSIC.colors
        lateinit var hostView: View

        composeRule.setContent {
            VoidHomeTheme {
                hostView = LocalView.current.rootView
                val textRenderSpec = rememberLauncherTextRenderSpec(
                    textStyle = LauncherTextStyle.OUTLINE,
                    strength = 0.65f,
                    fontColor = PureWhite,
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    MobileDataTrafficIndicator(
                        state = indicatorState,
                        activeColor = palette.high,
                        plateSize = 34.dp,
                        disableAnimations = false,
                        textRenderSpec = textRenderSpec,
                        testTagName = "probe_traffic_indicator",
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val node = composeRule.onNodeWithTag("probe_traffic_indicator", useUnmergedTree = true)
        node.assertIsDisplayed()
        node.assertContentDescriptionEquals("Мобильный интернет: отключён")

        fun assertPlateInteriorTransparentAndOutlined() {
            val bitmap = captureNodeBitmap(hostView, node)
            // Sample upper-middle inside the rounded square (away from arrows at 0.30/0.70 and slash)
            val interiorX = (bitmap.width * 0.50f).toInt()
            val interiorY = (bitmap.height * 0.22f).toInt()
            val interiorPixel = bitmap.getPixel(interiorX, interiorY)
            assertTrue(
                "Expected transparent plate interior without DimTrack/0xFF103A22 (got 0x${Integer.toHexString(interiorPixel)})",
                android.graphics.Color.red(interiorPixel) > 235 &&
                    android.graphics.Color.green(interiorPixel) > 235 &&
                    android.graphics.Color.blue(interiorPixel) > 235,
            )

            // Border around x = center, y = 0..5 must include dark contour pixels
            var foundOutline = false
            for (y in 0 until (bitmap.height / 4).coerceAtLeast(6)) {
                val borderPx = bitmap.getPixel(bitmap.width / 2, y)
                if (android.graphics.Color.red(borderPx) < 120 &&
                    android.graphics.Color.green(borderPx) < 120 &&
                    android.graphics.Color.blue(borderPx) < 120
                ) {
                    foundOutline = true
                    break
                }
            }
            assertTrue("Expected dark border contour on MobileDataTrafficIndicator", foundOutline)
        }

        // State 1: OFFLINE_OR_DISABLED
        assertPlateInteriorTransparentAndOutlined()
        assertEquals(
            MobileDataIndicatorState.OFFLINE_OR_DISABLED,
            node.fetchSemanticsNode().config[MobileDataIndicatorStateKey],
        )

        // State 2: ENABLED_IDLE
        indicatorState = MobileDataIndicatorState.ENABLED_IDLE
        composeRule.waitForIdle()
        node.assertContentDescriptionEquals("Мобильный интернет: простой")
        assertEquals(0.50f, node.fetchSemanticsNode().config[MobileDataPulseAlphaProviderKey](), 0.01f)
        assertPlateInteriorTransparentAndOutlined()

        // State 3: TRAFFIC_ACTIVE pulsing
        composeRule.mainClock.autoAdvance = false
        try {
            indicatorState = MobileDataIndicatorState.TRAFFIC_ACTIVE
            Snapshot.sendApplyNotifications()
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            node.assertContentDescriptionEquals("Мобильный интернет: идёт трафик")
            composeRule.mainClock.advanceTimeBy(400L)
            val midAlpha = node.fetchSemanticsNode().config[MobileDataPulseAlphaProviderKey]()
            assertTrue("Expected smooth pulse alpha > 0.60, got $midAlpha", midAlpha in 0.60f..0.95f)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `BatteryStyledIndicator renders all 12 styles without DimTrack or dark percent badge over white wallpaper`() {
        var currentStyle by mutableStateOf(BatteryIndicatorStyle.LIQUID_LEVEL)
        var isPreview by mutableStateOf(false)
        val palette = IndicatorPalettePreset.CLASSIC.colors
        lateinit var hostView: View

        composeRule.setContent {
            VoidHomeTheme {
                hostView = LocalView.current.rootView
                val textRenderSpec = rememberLauncherTextRenderSpec(
                    textStyle = LauncherTextStyle.OUTLINE,
                    strength = 0.7f,
                    fontColor = PureWhite,
                )
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .background(if (isPreview) VoidBlack else Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    BatteryStyledIndicator(
                        style = currentStyle,
                        percent = 30,
                        isCharging = true,
                        paletteColors = palette,
                        fontFamily = LauncherFontOption.DEFAULT.fontFamily,
                        isMonospace = false,
                        fontColor = PureWhite,
                        disableAnimations = true,
                        isPreview = isPreview,
                        tagPrefix = "probe_",
                        textRenderSpec = textRenderSpec,
                        modifier = Modifier
                            .size(96.dp)
                            .testTag("probe_battery_ring"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val ringNode = composeRule.onNodeWithTag("probe_battery_ring", useUnmergedTree = true)

        // Verify LIQUID_LEVEL and HONEYCOMB_12 do not paint opaque dark capsules/tracks when isPreview = false
        for (style in listOf(BatteryIndicatorStyle.LIQUID_LEVEL, BatteryIndicatorStyle.HONEYCOMB_12)) {
            currentStyle = style
            isPreview = false
            composeRule.waitForIdle()

            val bitmap = captureNodeBitmap(hostView, ringNode)
            // Sample unfilled interior: top-center (above fill) for LIQUID_LEVEL, top-left outer hex center (0.314, 0.178) for HONEYCOMB_12
            val sampleX = if (style == BatteryIndicatorStyle.HONEYCOMB_12) {
                (bitmap.width * 0.314f).toInt()
            } else {
                (bitmap.width * 0.50f).toInt()
            }
            val sampleY = (bitmap.height * 0.178f).toInt()
            val pixel = bitmap.getPixel(sampleX, sampleY)
            assertTrue(
                "Expected backgroundless unfilled region in $style (got 0x${Integer.toHexString(pixel)})",
                android.graphics.Color.red(pixel) > 210 &&
                    android.graphics.Color.green(pixel) > 210 &&
                    android.graphics.Color.blue(pixel) > 210,
            )
            composeRule.onNodeWithTag("probe_battery_percent_text", useUnmergedTree = true)
                .assertIsDisplayed()
                .assertTextEquals("30%")
            composeRule.onNodeWithTag("probe_battery_charging_bolt", useUnmergedTree = true)
                .assertIsDisplayed()
        }

        // Smoke-check all 12 styles in both live (isPreview = false) and dialog preview (isPreview = true) modes
        for (previewMode in listOf(false, true)) {
            isPreview = previewMode
            for (style in BatteryIndicatorStyle.entries) {
                currentStyle = style
                composeRule.waitForIdle()
                ringNode.assertIsDisplayed()
                if (previewMode) {
                    composeRule.onNodeWithTag("probe_battery_percent_text", useUnmergedTree = true).assertDoesNotExist()
                } else {
                    composeRule.onNodeWithTag("probe_battery_percent_text", useUnmergedTree = true).assertIsDisplayed()
                    composeRule.onNodeWithTag("probe_battery_charging_bolt", useUnmergedTree = true).assertIsDisplayed()
                }
            }
        }
    }

    @Test
    fun `All 12 wifi and mobile signal styles and leading glyphs render cleanly across text styles and previews`() {
        var signalStyle by mutableStateOf(SignalIndicatorStyle.CLASSIC)
        var textStyle by mutableStateOf(LauncherTextStyle.NONE)
        var signalPercent by mutableStateOf(40f)
        val palette = IndicatorPalettePreset.CLASSIC.colors

        composeRule.setContent {
            VoidHomeTheme {
                val spec = rememberLauncherTextRenderSpec(
                    textStyle = textStyle,
                    strength = 0.7f,
                    fontColor = PureWhite,
                )
                val percentState = remember(signalPercent) { mutableStateOf(signalPercent) }
                Box(
                    modifier = Modifier
                        .size(width = 160.dp, height = 100.dp)
                        .background(Color.White),
                ) {
                    WifiStyledSignalIndicator(
                        style = signalStyle,
                        percentState = percentState,
                        paletteColors = palette,
                        barWidth = 36.dp,
                        textRenderSpec = spec,
                        modifier = Modifier.testTag("probe_wifi_signal"),
                    )
                    CellularStyledSignalIndicator(
                        style = signalStyle,
                        signalPercentState = percentState,
                        paletteColors = palette,
                        barWidth = 36.dp,
                        displayedPercent = signalPercent.toInt(),
                        isSignalLost = signalPercent <= 0f,
                        textRenderSpec = spec,
                        modifier = Modifier.testTag("probe_cell_signal"),
                    )
                    CellularSignalIconGlyph(
                        percentState = percentState,
                        paletteColors = palette,
                        textRenderSpec = spec,
                        modifier = Modifier.testTag("probe_cell_glyph"),
                    )
                    SignalStylePreviewThumbnail(
                        style = signalStyle,
                        percent = signalPercent.toInt(),
                        paletteColors = palette,
                        modifier = Modifier.testTag("probe_signal_preview"),
                    )
                }
            }
        }

        for (styleOption in listOf(
            LauncherTextStyle.NONE,
            LauncherTextStyle.OUTLINE,
            LauncherTextStyle.SHADOW,
            LauncherTextStyle.GLOW,
        )) {
            textStyle = styleOption
            for (pct in listOf(0f, 50f, 100f)) {
                signalPercent = pct
                for (sig in SignalIndicatorStyle.entries) {
                    signalStyle = sig
                    composeRule.waitForIdle()
                    composeRule.onNodeWithTag("probe_wifi_signal", useUnmergedTree = true).assertIsDisplayed()
                    composeRule.onNodeWithTag("probe_cell_signal", useUnmergedTree = true).assertIsDisplayed()
                    composeRule.onNodeWithTag("probe_cell_glyph", useUnmergedTree = true).assertIsDisplayed()
                    composeRule.onNodeWithTag("probe_signal_preview", useUnmergedTree = true).assertIsDisplayed()
                }
            }
        }
    }
}
