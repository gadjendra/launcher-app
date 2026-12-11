package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.data.LauncherFontOption
import com.example.data.LauncherTextStyle
import com.example.ui.MinimalSearchBar
import com.example.ui.rememberLauncherTextRenderSpec
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.VoidHomeTheme
import org.junit.Assert.assertEquals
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
class UiFixesNew32RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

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
            rootView.draw(Canvas(fullBitmap))
            val left = bounds.left.roundToInt().coerceIn(0, fullBitmap.width - 1)
            val top = bounds.top.roundToInt().coerceIn(0, fullBitmap.height - 1)
            val width = (bounds.right - bounds.left).roundToInt().coerceIn(1, fullBitmap.width - left)
            val height = (bounds.bottom - bounds.top).roundToInt().coerceIn(1, fullBitmap.height - top)
            Bitmap.createBitmap(fullBitmap, left, top, width, height)
        }
    }

    private fun countDarkPixels(bitmap: Bitmap, maxRgb: Int): Int {
        var count = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val p = bitmap.getPixel(x, y)
                if (android.graphics.Color.red(p) <= maxRgb &&
                    android.graphics.Color.green(p) <= maxRgb &&
                    android.graphics.Color.blue(p) <= maxRgb
                ) {
                    count++
                }
            }
        }
        return count
    }

    private fun countCyanGlowPixels(bitmap: Bitmap): Int {
        var count = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val p = bitmap.getPixel(x, y)
                val r = android.graphics.Color.red(p)
                val g = android.graphics.Color.green(p)
                val b = android.graphics.Color.blue(p)
                // Non-black colored halo pixels (either dim glow halo or tinted outline/fill)
                if (b > 25 && g > 20 && r < 220) {
                    count++
                }
            }
        }
        return count
    }

    private fun readTextLayoutResult(node: SemanticsNodeInteraction): TextLayoutResult {
        val list = mutableListOf<TextLayoutResult>()
        val action = node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
        assertTrue("Expected GetTextLayoutResult action on search_field", action?.invoke(list) == true)
        assertTrue("Expected non-empty TextLayoutResult list", list.isNotEmpty())
        return list.first()
    }

    @Test
    fun `search input font size matches home app headlineLarge across font options`() {
        var fontOption by mutableStateOf(LauncherFontOption.DEFAULT)
        var query by mutableStateOf("Alpha")
        var expectedHeadlineSp = 0f

        composeRule.setContent {
            VoidHomeTheme(fontOption = fontOption) {
                expectedHeadlineSp = MaterialTheme.typography.headlineLarge.fontSize.value
                val measurer = rememberTextMeasurer()
                val spec = rememberLauncherTextRenderSpec(
                    textStyle = LauncherTextStyle.NONE,
                    strength = 0.8f,
                    fontColor = PureWhite,
                )
                Box(modifier = Modifier.size(width = 320.dp, height = 80.dp)) {
                    MinimalSearchBar(
                        query = query,
                        isSearchActive = true,
                        fontColor = PureWhite,
                        textMeasurer = measurer,
                        interactive = true,
                        tagPrefix = "new32_",
                        onQueryChange = { query = it },
                        onCloseSearch = { query = "" },
                        onSearchAction = {},
                        textRenderSpec = spec,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        for (option in listOf(
            LauncherFontOption.DEFAULT,
            LauncherFontOption.OSWALD,
            LauncherFontOption.JETBRAINS_MONO,
        )) {
            fontOption = option
            composeRule.waitForIdle()
            val layout = readTextLayoutResult(composeRule.onNodeWithTag("search_field", useUnmergedTree = true))
            val actualSp = layout.layoutInput.style.fontSize.value
            assertEquals(
                "Expected search_field fontSize to match headlineLarge for $option",
                expectedHeadlineSp,
                actualSp,
                0.01f,
            )
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `search typed text applies OUTLINE and SHADOW over white background and NONE has zero dark pixels`() {
        var textStyle by mutableStateOf(LauncherTextStyle.NONE)
        var query by mutableStateOf("HMW")
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current.rootView
            VoidHomeTheme {
                val measurer = rememberTextMeasurer()
                val spec = rememberLauncherTextRenderSpec(
                    textStyle = textStyle,
                    strength = 0.85f,
                    fontColor = PureWhite,
                )
                Box(
                    modifier = Modifier
                        .size(width = 320.dp, height = 80.dp)
                        .background(Color.White)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MinimalSearchBar(
                        query = query,
                        isSearchActive = true,
                        fontColor = PureWhite,
                        textMeasurer = measurer,
                        interactive = true,
                        tagPrefix = "s32_",
                        onQueryChange = { query = it },
                        onCloseSearch = { query = "" },
                        onSearchAction = {},
                        textRenderSpec = spec,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val searchNode = composeRule.onNodeWithTag("search_field", useUnmergedTree = true)
        searchNode.assertIsDisplayed()

        // NONE: white typed text on white background -> 0 dark outline/shadow pixels inside search_field
        val noneBmp = captureNodeBitmap(hostView, searchNode)
        assertEquals(
            "Expected 0 dark pixels inside search_field in NONE mode",
            0,
            countDarkPixels(noneBmp, maxRgb = 120),
        )

        // SHADOW: drop shadow produces dark/gray shadow pixels around white typed glyphs
        textStyle = LauncherTextStyle.SHADOW
        composeRule.waitForIdle()
        val shadowBmp = captureNodeBitmap(hostView, searchNode)
        val shadowDark = countDarkPixels(shadowBmp, maxRgb = 190)
        assertTrue(
            "Expected shadow pixels inside search_field in SHADOW mode (got $shadowDark)",
            shadowDark > 40,
        )

        // OUTLINE: crisp dark stroke outline around white typed glyphs produces high-contrast dark contour pixels
        textStyle = LauncherTextStyle.OUTLINE
        composeRule.waitForIdle()
        val outlineBmp = captureNodeBitmap(hostView, searchNode)
        val outlineDark = countDarkPixels(outlineBmp, maxRgb = 90)
        assertTrue(
            "Expected crisp dark outline pixels inside search_field in OUTLINE mode (got $outlineDark)",
            outlineDark > 80,
        )
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `search typed text applies GLOW halo over dark background`() {
        var textStyle by mutableStateOf(LauncherTextStyle.NONE)
        var query by mutableStateOf("WWW")
        val glowAccent = Color(0xFF00E5FF)
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current.rootView
            VoidHomeTheme {
                val measurer = rememberTextMeasurer()
                val spec = rememberLauncherTextRenderSpec(
                    textStyle = textStyle,
                    strength = 0.90f,
                    fontColor = glowAccent,
                )
                Box(
                    modifier = Modifier
                        .size(width = 320.dp, height = 80.dp)
                        .background(VoidBlack)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MinimalSearchBar(
                        query = query,
                        isSearchActive = true,
                        fontColor = glowAccent,
                        textMeasurer = measurer,
                        interactive = true,
                        tagPrefix = "g32_",
                        onQueryChange = { query = it },
                        onCloseSearch = { query = "" },
                        onSearchAction = {},
                        textRenderSpec = spec,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val searchNode = composeRule.onNodeWithTag("search_field", useUnmergedTree = true)
        val noneBmp = captureNodeBitmap(hostView, searchNode)
        val noneCyanCount = countCyanGlowPixels(noneBmp)

        textStyle = LauncherTextStyle.GLOW
        composeRule.waitForIdle()
        val glowBmp = captureNodeBitmap(hostView, searchNode)
        val glowCyanCount = countCyanGlowPixels(glowBmp)

        assertTrue(
            "Expected GLOW mode to expand colored halo pixels around typed search text (none=$noneCyanCount, glow=$glowCyanCount)",
            glowCyanCount > noneCyanCount + 100,
        )
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `long typed query scrolls horizontally with OUTLINE active and external clear restores placeholder`() {
        var query by mutableStateOf("")
        var active by mutableStateOf(true)
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current.rootView
            VoidHomeTheme {
                val measurer = rememberTextMeasurer()
                val spec = rememberLauncherTextRenderSpec(
                    textStyle = LauncherTextStyle.OUTLINE,
                    strength = 0.8f,
                    fontColor = PureWhite,
                )
                Column(
                    modifier = Modifier
                        .size(width = 240.dp, height = 80.dp)
                        .background(Color.White)
                        .padding(8.dp),
                ) {
                    MinimalSearchBar(
                        query = query,
                        isSearchActive = active,
                        fontColor = PureWhite,
                        textMeasurer = measurer,
                        interactive = true,
                        tagPrefix = "long32_",
                        onQueryChange = { query = it },
                        onCloseSearch = {
                            query = ""
                            active = false
                        },
                        onSearchAction = {},
                        textRenderSpec = spec,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val searchNode = composeRule.onNodeWithTag("search_field", useUnmergedTree = true)
        searchNode.performClick()
        searchNode.performTextInput("VeryLongApplicationNameQuery123456")
        composeRule.waitForIdle()

        assertEquals("VeryLongApplicationNameQuery123456", query)
        searchNode.assertTextEquals("VeryLongApplicationNameQuery123456")

        // Verify outline still renders cleanly on visible scrolled portion
        val bmp = captureNodeBitmap(hostView, searchNode)
        val dark = countDarkPixels(bmp, maxRgb = 90)
        assertTrue("Expected OUTLINE dark contour on scrolled long query (got $dark)", dark > 80)

        // External clear restores placeholder
        composeRule.runOnUiThread {
            query = ""
        }
        composeRule.waitForIdle()
        searchNode.assertTextEquals("")
        val expectedPlaceholder = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.content.Context>()
            .getString(R.string.search_placeholder)
        composeRule.onNodeWithText(expectedPlaceholder).assertIsDisplayed()
    }
}
