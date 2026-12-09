package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.MultiParagraph
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppsRepository
import com.example.data.DEFAULT_TEXT_STYLE_STRENGTH
import com.example.data.DefaultFontSettingsRepository
import com.example.data.DefaultGesturesHintRepository
import com.example.data.DefaultLanguageRepository
import com.example.data.DeviceStatus
import com.example.data.LauncherFontOption
import com.example.data.LauncherTextStyle
import com.example.data.VignetteSettings
import com.example.data.WallpaperSettings
import com.example.model.HomeIconStyle
import com.example.model.InstalledApp
import com.example.ui.LauncherScreen
import com.example.ui.LauncherViewModel
import com.example.ui.RailGlyphLayoutsCache
import com.example.ui.buildLauncherTextRenderSpec
import com.example.ui.buildRailGlyphLayoutsCache
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.VoidHomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ru-w360dp-h640dp-xhdpi")
class UiFixesNew28RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class TestAppsRepo(
        private val apps: List<InstalledApp>,
        initialHomeKeys: List<String>,
    ) : AppsRepository {
        private val homeKeys = MutableStateFlow(initialHomeKeys)
        private val iconStyle = MutableStateFlow(HomeIconStyle.MONOGRAM)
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

    @Test
    fun `buildRailGlyphLayoutsCache across style chain with shared TextMeasurer updates layoutInput style and never reuses stale MultiParagraph`() {
        lateinit var sharedMeasurer: TextMeasurer
        lateinit var density: Density

        composeRule.setContent {
            sharedMeasurer = rememberTextMeasurer(cacheSize = 256)
            density = LocalDensity.current
        }
        composeRule.waitForIdle()

        val symbols = listOf('A', 'B', 'C', 'Ж', 'Ш')
        val fontFamily = LauncherFontOption.ROBOTO.fontFamily
        val textSizeSp = 13f
        val badgeSizePx = with(density) { 42.dp.toPx() }
        val styleChain = listOf(
            LauncherTextStyle.NONE,
            LauncherTextStyle.GLOW,
            LauncherTextStyle.SHADOW,
            LauncherTextStyle.GLOW,
            LauncherTextStyle.OUTLINE,
            LauncherTextStyle.NONE,
        )

        var previousNormalParagraphs: List<MultiParagraph>? = null
        var previousActiveParagraphs: List<MultiParagraph>? = null
        var previousBadgeParagraphs: List<MultiParagraph>? = null

        for ((stepIndex, style) in styleChain.withIndex()) {
            val spec = buildLauncherTextRenderSpec(
                textStyle = style,
                strength = DEFAULT_TEXT_STYLE_STRENGTH,
                fontColor = PureWhite,
                density = density,
            )
            val isOutline = style == LauncherTextStyle.OUTLINE
            val inactiveColor = if (isOutline) SoftWhite.copy(alpha = 1f) else SoftWhite.copy(alpha = 0.85f)
            val activeColor = if (isOutline) PureWhite.copy(alpha = 1f) else PureWhite
            val glyphTier = spec.tierForFontSizeSp(textSizeSp)
            val badgeTier = spec.tierForFontSizeSp(19f)

            val cache: RailGlyphLayoutsCache = buildRailGlyphLayoutsCache(
                symbols = symbols,
                effectiveTextSizeSp = textSizeSp,
                fontFamily = fontFamily,
                resolvedBadgeTypeface = null,
                activeSymbolColor = activeColor,
                inactiveSymbolColor = inactiveColor,
                textRenderSpec = spec,
                density = density,
                badgeSizePx = badgeSizePx,
                textMeasurer = sharedMeasurer,
            )

            fun verifyFillLayouts(
                kind: String,
                layouts: Array<TextLayoutResult>,
                expectedColor: Color,
                expectedShadow: androidx.compose.ui.graphics.Shadow?,
                previousParagraphs: List<MultiParagraph>?,
            ) {
                for (i in symbols.indices) {
                    val layout = layouts[i]
                    val measuredStyle = layout.layoutInput.style
                    assertEquals(
                        "Step $stepIndex ($style) $kind[$i] color mismatch",
                        expectedColor,
                        measuredStyle.color,
                    )
                    assertEquals(
                        "Step $stepIndex ($style) $kind[$i] shadow mismatch",
                        expectedShadow,
                        measuredStyle.shadow,
                    )
                    val isFill = measuredStyle.drawStyle == null || measuredStyle.drawStyle == Fill
                    assertTrue(
                        "Step $stepIndex ($style) $kind[$i] must not carry outline drawStyle=${measuredStyle.drawStyle}",
                        isFill,
                    )
                    if (style == LauncherTextStyle.NONE || style == LauncherTextStyle.OUTLINE) {
                        assertNull(
                            "Step $stepIndex ($style) $kind[$i] must have shadow == null",
                            measuredStyle.shadow,
                        )
                    } else {
                        assertNotNull(
                            "Step $stepIndex ($style) $kind[$i] must have non-null shadow",
                            measuredStyle.shadow,
                        )
                    }
                    if (previousParagraphs != null) {
                        assertNotSame(
                            "Step $stepIndex ($style) $kind[$i] hit TextMeasurer cache and reused MultiParagraph from previous style!",
                            previousParagraphs[i],
                            layout.multiParagraph,
                        )
                    }
                }
            }

            verifyFillLayouts("normal", cache.normalLayouts, inactiveColor, glyphTier.shadow, previousNormalParagraphs)
            verifyFillLayouts("active", cache.activeLayouts, activeColor, glyphTier.shadow, previousActiveParagraphs)
            verifyFillLayouts("badge", cache.badgeLayouts, activeColor, badgeTier.shadow, previousBadgeParagraphs)

            if (style == LauncherTextStyle.OUTLINE) {
                val normalOutlines = cache.normalOutlineLayouts!!
                val activeOutlines = cache.activeOutlineLayouts!!
                val badgeOutlines = cache.badgeOutlineLayouts!!
                for (i in symbols.indices) {
                    assertEquals(spec.outlineColor, normalOutlines[i].layoutInput.style.color)
                    assertNull(normalOutlines[i].layoutInput.style.shadow)
                    assertEquals(glyphTier.outlineStroke, normalOutlines[i].layoutInput.style.drawStyle)

                    assertEquals(spec.outlineColor, activeOutlines[i].layoutInput.style.color)
                    assertNull(activeOutlines[i].layoutInput.style.shadow)
                    assertEquals(glyphTier.outlineStroke, activeOutlines[i].layoutInput.style.drawStyle)

                    assertEquals(spec.outlineColor, badgeOutlines[i].layoutInput.style.color)
                    assertNull(badgeOutlines[i].layoutInput.style.shadow)
                    assertEquals(badgeTier.outlineStroke, badgeOutlines[i].layoutInput.style.drawStyle)
                }
            } else {
                assertNull(cache.normalOutlineLayouts)
                assertNull(cache.activeOutlineLayouts)
                assertNull(cache.badgeOutlineLayouts)
            }

            previousNormalParagraphs = cache.normalLayouts.map { it.multiParagraph }
            previousActiveParagraphs = cache.activeLayouts.map { it.multiParagraph }
            previousBadgeParagraphs = cache.badgeLayouts.map { it.multiParagraph }
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `switching GLOW to OUTLINE and GLOW to NONE on alphabet rail without changing font leaves zero stale white glow pixels`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = DefaultFontSettingsRepository(context)
        val langRepo = DefaultLanguageRepository(context) { Locale.US }
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            fontRepo.selectFont(LauncherFontOption.ROBOTO)
            fontRepo.selectTextStyle(LauncherTextStyle.NONE)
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

        val midGrayWallpaper = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(90, 90, 90))
        }.asImageBitmap()
        lateinit var hostView: View
        composeRule.setContent {
            hostView = LocalView.current.rootView
            val state by viewModel.uiState.collectAsState()
            VoidHomeTheme(fontOption = state.fontSettings.fontOption) {
                LauncherScreen(
                    uiState = state.copy(
                        wallpaperBitmap = midGrayWallpaper,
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
        composeRule.waitForIdle()

        fun countLightHaloPixels(bmp: Bitmap): Int {
            // Pixels brighter than background (around 102..210) caused by white glow halo
            var count = 0
            for (y in 0 until bmp.height) {
                for (x in 0 until bmp.width) {
                    val p = bmp.getPixel(x, y)
                    val r = android.graphics.Color.red(p)
                    if (r in 135..210) count++
                }
            }
            return count
        }

        val railNode = composeRule.onNodeWithTag("alphabet_rail")
        val baselineNoneHalo = countLightHaloPixels(captureNodeBitmap(hostView, railNode))

        // Switch NONE -> GLOW -> SHADOW -> GLOW -> NONE without changing font
        for (style in listOf(
            LauncherTextStyle.GLOW,
            LauncherTextStyle.SHADOW,
            LauncherTextStyle.GLOW,
            LauncherTextStyle.NONE,
        )) {
            runBlocking { fontRepo.selectTextStyle(style) }
            composeRule.waitForIdle()
        }

        val afterGlowNoneHalo = countLightHaloPixels(captureNodeBitmap(hostView, railNode))
        assertTrue(
            "After GLOW -> NONE without font change, halo pixel count ($afterGlowNoneHalo) must match baseline NONE ($baselineNoneHalo)",
            abs(afterGlowNoneHalo - baselineNoneHalo) <= 10,
        )
    }
}
