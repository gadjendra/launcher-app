package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.AlphabetBadgeHasOutlineKey
import com.example.ui.AlphabetBadgeOutlineWidthPxKey
import com.example.ui.AlphabetRailHasOutlineKey
import com.example.ui.AlphabetRailInactiveFillAlphaKey
import com.example.ui.AlphabetRailOutlineWidthPxKey
import com.example.ui.HomeAppIconStyled
import com.example.ui.LauncherScreen
import com.example.ui.LauncherStyledText
import com.example.ui.LauncherViewModel
import com.example.ui.buildLauncherTextRenderSpec
import com.example.ui.rememberLauncherTextRenderSpec
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidHomeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class UiFixesNew26RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class TestAppsRepo(
        private val apps: List<InstalledApp>,
        initialHomeKeys: List<String>,
        initialStyle: HomeIconStyle = HomeIconStyle.MONOGRAM,
    ) : AppsRepository {
        private val homeKeys = MutableStateFlow(initialHomeKeys)
        private val iconStyle = MutableStateFlow(initialStyle)
        var lastLaunched: InstalledApp? = null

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

        override fun launchApp(app: InstalledApp): Boolean {
            lastLaunched = app
            return true
        }

        override fun openAppInfo(packageName: String) {}
        override fun uninstallApp(packageName: String) {}
        override fun isDefaultLauncher(): Boolean = true
        override fun openHomeSettings() {}
    }

    private fun captureNodeBitmap(
        rootView: View,
        node: androidx.compose.ui.test.SemanticsNodeInteraction,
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

    private fun countDarkAndBrightPixels(bitmap: Bitmap): Pair<Int, Int> {
        var dark = 0
        var bright = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val p = bitmap.getPixel(x, y)
                val r = android.graphics.Color.red(p)
                val g = android.graphics.Color.green(p)
                val b = android.graphics.Color.blue(p)
                if (r < 85 && g < 85 && b < 85) {
                    dark += 1
                } else if (r > 235 && g > 235 && b > 235) {
                    bright += 1
                }
            }
        }
        return dark to bright
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `LauncherStyledText OUTLINE with bottom padding centers both stroke and fill identically without vertical drift`() {
        lateinit var hostView: View
        composeRule.setContent {
            VoidHomeTheme(fontOption = LauncherFontOption.JETBRAINS_MONO) {
                hostView = LocalView.current.rootView
                val spec = rememberLauncherTextRenderSpec(
                    textStyle = LauncherTextStyle.OUTLINE,
                    strength = 0.7f,
                    fontColor = PureWhite,
                )
                Box(
                    modifier = Modifier
                        .size(width = 120.dp, height = 100.dp)
                        .background(Color(0xFF00C853))
                        .padding(16.dp)
                        .testTag("styled_text_host"),
                    contentAlignment = Alignment.TopStart,
                ) {
                    LauncherStyledText(
                        text = "H",
                        style = TextStyle(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = PureWhite,
                        textRenderSpec = spec,
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .testTag("heading_probe"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Verify unmerged semantics still resolve text & layout result in OUTLINE mode
        val headingNode = composeRule.onNodeWithTag("heading_probe", useUnmergedTree = true)
        headingNode.assertIsDisplayed().assertTextEquals("H")
        val layouts = mutableListOf<TextLayoutResult>()
        headingNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.size)

        // Verify top and bottom dark outline overhang around white fill are symmetric (no 5dp downward shift)
        val hostBmp = captureNodeBitmap(hostView, composeRule.onNodeWithTag("styled_text_host"))
        var minDarkY = Int.MAX_VALUE
        var maxDarkY = -1
        var minWhiteY = Int.MAX_VALUE
        var maxWhiteY = -1
        for (y in 0 until hostBmp.height) {
            for (x in 0 until hostBmp.width) {
                val p = hostBmp.getPixel(x, y)
                val r = android.graphics.Color.red(p)
                val g = android.graphics.Color.green(p)
                val b = android.graphics.Color.blue(p)
                val isDark = r < 70 && g < 70 && b < 70
                val isWhite = r > 235 && g > 235 && b > 235
                if (isDark) {
                    minDarkY = minOf(minDarkY, y)
                    maxDarkY = maxOf(maxDarkY, y)
                }
                if (isWhite) {
                    minWhiteY = minOf(minWhiteY, y)
                    maxWhiteY = maxOf(maxWhiteY, y)
                }
            }
        }
        assertTrue("Expected white fill glyph pixels", minWhiteY <= maxWhiteY)
        assertTrue("Expected dark outline above glyph top (minDarkY=$minDarkY, minWhiteY=$minWhiteY)", minDarkY < minWhiteY)
        assertTrue("Expected dark outline below glyph bottom (maxDarkY=$maxDarkY, maxWhiteY=$maxWhiteY)", maxDarkY > maxWhiteY)
        val topOverhang = minWhiteY - minDarkY
        val bottomOverhang = maxDarkY - maxWhiteY
        assertTrue(
            "Top ($topOverhang px) and bottom ($bottomOverhang px) outline overhangs must match cleanly",
            abs(topOverhang - bottomOverhang) <= 3,
        )
    }

    @Test
    fun `alphabet rail uses boosted stroke and opaque fill only in OUTLINE mode, keeping NONE SHADOW GLOW unchanged`() {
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
            InstalledApp("Viber", "com.viber.voip", "Main"),
        )
        val viewModel = LauncherViewModel(
            repository = TestAppsRepo(apps, listOf(apps.first().componentKey)),
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = langRepo,
        )

        composeRule.setContent {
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
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes().isNotEmpty()
        }

        val expectedSpec = buildLauncherTextRenderSpec(
            textStyle = LauncherTextStyle.OUTLINE,
            strength = DEFAULT_TEXT_STYLE_STRENGTH,
            fontColor = PureWhite,
            density = composeRule.density,
        )
        val expectedRailStrokePx = requireNotNull(expectedSpec.compact.outlineStroke).width
        val expectedBadgeStrokePx = requireNotNull(expectedSpec.body.outlineStroke).width
        val outlineRail = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode()
        val outlineBadge = composeRule.onNodeWithTag("niagara_active_badge", useUnmergedTree = true).fetchSemanticsNode()
        assertEquals(true, outlineRail.config.getOrElse(AlphabetRailHasOutlineKey) { false })
        assertEquals(
            expectedRailStrokePx,
            outlineRail.config.getOrElse(AlphabetRailOutlineWidthPxKey) { 0f },
            0.1f,
        )
        assertEquals(
            1.0f,
            outlineRail.config.getOrElse(AlphabetRailInactiveFillAlphaKey) { 0f },
            0.001f,
        )
        assertEquals(true, outlineBadge.config.getOrElse(AlphabetBadgeHasOutlineKey) { false })
        assertEquals(
            expectedBadgeStrokePx,
            outlineBadge.config.getOrElse(AlphabetBadgeOutlineWidthPxKey) { 0f },
            0.1f,
        )

        // Verify popup heading unmerged semantics work in OUTLINE mode
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(centerX, bottom - 4f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_popup_heading", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("V")
        composeRule.onNodeWithTag("popup_dismiss_scrim").performClick()
        composeRule.waitForIdle()

        // Verify NONE, SHADOW, GLOW stay unchanged (no outline, 0.85 inactive alpha)
        for (style in listOf(LauncherTextStyle.NONE, LauncherTextStyle.SHADOW, LauncherTextStyle.GLOW)) {
            runBlocking { fontRepo.selectTextStyle(style) }
            composeRule.waitForIdle()
            val rail = composeRule.onNodeWithTag("alphabet_rail").fetchSemanticsNode()
            val badge = composeRule.onNodeWithTag("niagara_active_badge", useUnmergedTree = true).fetchSemanticsNode()
            assertEquals(false, rail.config.getOrElse(AlphabetRailHasOutlineKey) { true })
            assertEquals(0f, rail.config.getOrElse(AlphabetRailOutlineWidthPxKey) { -1f }, 0.001f)
            assertEquals(0.85f, rail.config.getOrElse(AlphabetRailInactiveFillAlphaKey) { 0f }, 0.001f)
            assertEquals(false, badge.config.getOrElse(AlphabetBadgeHasOutlineKey) { true })
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `ScrubberActiveBadge has transparent background over white wallpaper and renders circle contour`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = DefaultFontSettingsRepository(context)
        val langRepo = DefaultLanguageRepository(context) { Locale.US }
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            fontRepo.selectTextStyle(LauncherTextStyle.OUTLINE)
            fontRepo.updateTextStyleStrength(0.6f)
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }
        val apps = listOf(
            InstalledApp("Alpha", "com.alpha", "Main"),
            InstalledApp("Bravo", "com.bravo", "Main"),
            InstalledApp("Zulu", "com.zulu", "Main"),
        )
        val viewModel = LauncherViewModel(
            repository = TestAppsRepo(apps, listOf(apps.first().componentKey)),
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = langRepo,
        )

        val whiteWallpaper = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.WHITE)
        }.asImageBitmap()
        lateinit var hostView: View
        composeRule.setContent {
            hostView = LocalView.current.rootView
            val state by viewModel.uiState.collectAsState()
            VoidHomeTheme(fontOption = state.fontSettings.fontOption) {
                LauncherScreen(
                    uiState = state.copy(
                        wallpaperBitmap = whiteWallpaper,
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

        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            down(Offset(centerX, centerY))
        }
        composeRule.waitForIdle()

        val badgeNode = composeRule.onNodeWithTag("niagara_active_badge", useUnmergedTree = true)
        badgeNode.assertIsDisplayed()
        val bmp = captureNodeBitmap(hostView, badgeNode)

        // Check corner pixel (outside circle) & interior annulus pixels (between letter & circle ring) stay bright (no dark 0x17171C fill)
        val corner = bmp.getPixel(1, 1)
        assertTrue(
            "Badge corner must reflect light wallpaper background, got #${Integer.toHexString(corner)}",
            android.graphics.Color.red(corner) > 190 &&
                android.graphics.Color.green(corner) > 190 &&
                android.graphics.Color.blue(corner) > 190,
        )
        val cx = bmp.width / 2f
        val cy = bmp.height / 2f
        val minDim = minOf(bmp.width, bmp.height).toFloat()
        val rAnnulusMin = minDim * 0.32f
        val rAnnulusMax = minDim * 0.38f
        val rRingMin = minDim * 0.39f
        val rRingMax = minDim * 0.49f
        var darkRingPixels = 0
        var lightGapPixels = 0
        var darkAnnulusFillPixels = 0
        for (y in 0 until bmp.height) {
            for (x in 0 until bmp.width) {
                val dist = hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
                val p = bmp.getPixel(x, y)
                val r = android.graphics.Color.red(p)
                val g = android.graphics.Color.green(p)
                val b = android.graphics.Color.blue(p)
                if (dist in rAnnulusMin..rAnnulusMax) {
                    if (r < 120 && g < 120 && b < 120) {
                        darkAnnulusFillPixels += 1
                    } else if (r > 190 && g > 190 && b > 190) {
                        lightGapPixels += 1
                    }
                }
                if (dist in rRingMin..rRingMax && r < 110 && g < 110 && b < 110) {
                    darkRingPixels += 1
                }
            }
        }
        assertEquals("Badge annulus must not contain dark solid fill", 0, darkAnnulusFillPixels)
        assertTrue("Badge interior must remain transparent over light wallpaper (got $lightGapPixels)", lightGapPixels > 30)
        assertTrue("Badge must render dark circular contour (got $darkRingPixels)", darkRingPixels > 20)

        composeRule.onNodeWithTag("alphabet_rail").performTouchInput { up() }
        composeRule.waitForIdle()
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `linear app icons, SYSTEM fallback vector, and search row icon render dark outline contour`() {
        val viber = InstalledApp("Viber", "com.viber.voip", "Main")
        val unknown = InstalledApp("CustomApp", "com.custom.unknown", "Main")
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current.rootView
            VoidHomeTheme {
                val outlineSpec = rememberLauncherTextRenderSpec(
                    textStyle = LauncherTextStyle.OUTLINE,
                    strength = 0.7f,
                    fontColor = PureWhite,
                )
                Box(
                    modifier = Modifier
                        .size(width = 160.dp, height = 80.dp)
                        .background(Color.White)
                        .padding(12.dp),
                ) {
                    HomeAppIconStyled(
                        app = viber,
                        style = HomeIconStyle.MONOGRAM,
                        cachedSystemIcon = null,
                        textRenderSpec = outlineSpec,
                        modifier = Modifier
                            .size(28.dp)
                            .align(Alignment.CenterStart)
                            .testTag("linear_icon_probe"),
                    )
                    HomeAppIconStyled(
                        app = unknown,
                        style = HomeIconStyle.SYSTEM,
                        cachedSystemIcon = null,
                        textRenderSpec = outlineSpec,
                        modifier = Modifier
                            .size(28.dp)
                            .align(Alignment.CenterEnd)
                            .testTag("system_fallback_probe"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val linearBmp = captureNodeBitmap(hostView, composeRule.onNodeWithTag("linear_icon_probe"))
        val (linearDark, linearWhite) = countDarkAndBrightPixels(linearBmp)
        assertTrue("Linear icon must have dark outline pixels (got $linearDark)", linearDark > 30)
        assertTrue("Linear icon must keep white foreground/bg (got $linearWhite)", linearWhite > 50)

        val fallbackBmp = captureNodeBitmap(hostView, composeRule.onNodeWithTag("system_fallback_probe"))
        val (fallbackDark, fallbackWhite) = countDarkAndBrightPixels(fallbackBmp)
        assertTrue("SYSTEM fallback icon must have dark outline pixels (got $fallbackDark)", fallbackDark > 30)
        assertTrue("SYSTEM fallback icon must keep white foreground/bg (got $fallbackWhite)", fallbackWhite > 50)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `search result AppListRow icon renders dark outline contour over white wallpaper`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = DefaultFontSettingsRepository(context)
        val langRepo = DefaultLanguageRepository(context) { Locale.US }
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            fontRepo.selectTextStyle(LauncherTextStyle.OUTLINE)
            fontRepo.updateTextStyleStrength(0.7f)
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }
        val viber = InstalledApp("Viber", "com.viber.voip", "Main")
        val viewModel = LauncherViewModel(
            repository = TestAppsRepo(listOf(viber), listOf(viber.componentKey)),
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = langRepo,
        )

        val whiteWallpaper = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.WHITE)
        }.asImageBitmap()
        lateinit var hostView: View
        composeRule.setContent {
            hostView = LocalView.current.rootView
            val state by viewModel.uiState.collectAsState()
            VoidHomeTheme(fontOption = state.fontSettings.fontOption) {
                LauncherScreen(
                    uiState = state.copy(
                        wallpaperBitmap = whiteWallpaper,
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
        composeRule.waitForIdle()

        viewModel.onSearchQueryChange("Viber")
        composeRule.waitUntil(3_000L) {
            composeRule.onAllNodesWithTag("search_item_icon_com.viber.voip", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        val searchIconNode = composeRule.onNodeWithTag("search_item_icon_com.viber.voip", useUnmergedTree = true)
        searchIconNode.assertIsDisplayed()
        val bmp = captureNodeBitmap(hostView, searchIconNode)
        val (darkCount, whiteCount) = countDarkAndBrightPixels(bmp)
        assertTrue("Search row linear icon must have dark outline pixels (got $darkCount)", darkCount > 25)
        assertTrue("Search row linear icon must keep white pixels (got $whiteCount)", whiteCount > 40)
    }

    @Test
    fun `alphabet rail and index buckets never include favorites star even with pinned home apps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontRepo = DefaultFontSettingsRepository(context)
        val langRepo = DefaultLanguageRepository(context) { Locale.US }
        val gesturesRepo = DefaultGesturesHintRepository(context)
        runBlocking {
            gesturesRepo.dismiss()
            gesturesRepo.dismissBeerTip()
        }
        val apps = listOf(
            InstalledApp("1Password", "com.onepassword", "Main"),
            InstalledApp("Alpha", "com.alpha", "Main"),
            InstalledApp("Bravo", "com.bravo", "Main"),
        )
        val viewModel = LauncherViewModel(
            repository = TestAppsRepo(apps, listOf(apps[1].componentKey, apps[2].componentKey)),
            fontSettingsRepository = fontRepo,
            gesturesHintRepository = gesturesRepo,
            languageRepository = langRepo,
        )

        composeRule.setContent {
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
        composeRule.waitForIdle()

        val indexData = viewModel.uiState.value.indexData
        assertFalse("railSymbols must not contain ☆", '☆' in indexData.railSymbols)
        assertFalse("buckets must not contain ☆", '☆' in indexData.buckets.keys)
        assertEquals(listOf('#', 'A', 'B'), indexData.railSymbols)

        // Tapping top of rail opens '#' bucket directly instead of dismissing to home favorites
        composeRule.onNodeWithTag("alphabet_rail").performTouchInput {
            click(Offset(centerX, top + 4f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("niagara_popup_heading", useUnmergedTree = true).assertTextEquals("#")
        composeRule.onNodeWithTag("popup_dismiss_scrim").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("niagara_bucket_popup").assertDoesNotExist()
    }
}
