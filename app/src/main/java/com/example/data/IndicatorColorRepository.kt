package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpRgb
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.ui.theme.BatteryHighGreen
import com.example.ui.theme.BatteryLowRed
import com.example.ui.theme.BatteryMediumYellow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlin.math.abs

@Immutable
data class IndicatorPaletteColors(
    val high: Color,
    val medium: Color,
    val low: Color,
)

enum class IndicatorPalettePreset(
    val id: String,
    val colors: IndicatorPaletteColors,
) {
    CLASSIC(
        id = "classic",
        colors = IndicatorPaletteColors(
            high = BatteryHighGreen,
            medium = BatteryMediumYellow,
            low = BatteryLowRed,
        ),
    ),
    COOL(
        id = "cool",
        colors = IndicatorPaletteColors(
            high = Color(0xFF2DD4BF),
            medium = Color(0xFF3B82F6),
            low = Color(0xFFA855F7),
        ),
    ),
    NEON(
        id = "neon",
        colors = IndicatorPaletteColors(
            high = Color(0xFFA3E635),
            medium = Color(0xFFFB923C),
            low = Color(0xFFEC4899),
        ),
    ),
    AMBER(
        id = "amber",
        colors = IndicatorPaletteColors(
            high = Color(0xFFFDE047),
            medium = Color(0xFFF97316),
            low = Color(0xFFB91C1C),
        ),
    ),
    MONO(
        id = "mono",
        colors = IndicatorPaletteColors(
            high = Color(0xFFFFFFFF),
            medium = Color(0xFFB4B4B4),
            low = Color(0xFF525252),
        ),
    ),
    CUSTOM(
        id = "custom",
        colors = IndicatorPaletteColors(
            high = BatteryHighGreen,
            medium = BatteryMediumYellow,
            low = BatteryLowRed,
        ),
    );

    companion object {
        fun fromId(id: String?): IndicatorPalettePreset =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

enum class BatteryIndicatorStyle(val id: String) {
    RING("ring"),
    LIQUID_LEVEL("liquid_level"),
    HORIZONTAL_BAR("horizontal_bar"),
    SEGMENTS_10("segments_10"),
    VERTICAL_BAR("vertical_bar"),
    DOTS_10("dots_10"),
    RAYS_20("rays_20"),
    HONEYCOMB_12("honeycomb_12"),
    LEVEL_DIGITS("level_digits"),
    CUBE("cube"),
    MOON("moon"),
    VORTEX("vortex");

    companion object {
        fun fromId(id: String?): BatteryIndicatorStyle =
            entries.firstOrNull { it.id == id } ?: RING
    }
}

enum class SignalIndicatorStyle(val id: String) {
    CLASSIC("classic"),
    SEGMENTS_4("segments_4"),
    STEPS("steps"),
    DOTS_5("dots_5"),
    VERTICAL_BAR("vertical_bar"),
    ARCS("arcs"),
    SLASHES("slashes"),
    DIGITS("digits"),
    CUBE("cube"),
    MOON("moon"),
    VORTEX("vortex"),
    HONEYCOMB("honeycomb");

    val isHorizontal: Boolean
        get() = when (this) {
            CLASSIC, SEGMENTS_4, DOTS_5, SLASHES -> true
            STEPS, VERTICAL_BAR, ARCS, DIGITS, CUBE, MOON, VORTEX, HONEYCOMB -> false
        }

    companion object {
        val wifiStyles: List<SignalIndicatorStyle> = listOf(
            CLASSIC,
            SEGMENTS_4,
            STEPS,
            DOTS_5,
            VERTICAL_BAR,
            ARCS,
            SLASHES,
            DIGITS,
            CUBE,
            MOON,
            VORTEX,
            HONEYCOMB,
        )

        val mobileStyles: List<SignalIndicatorStyle> = listOf(
            STEPS,
            CLASSIC,
            SEGMENTS_4,
            DOTS_5,
            VERTICAL_BAR,
            SLASHES,
            ARCS,
            DIGITS,
            CUBE,
            MOON,
            VORTEX,
            HONEYCOMB,
        )

        fun wifiFromId(id: String?): SignalIndicatorStyle =
            wifiStyles.firstOrNull { it.id == id } ?: CLASSIC

        fun mobileFromId(id: String?): SignalIndicatorStyle =
            mobileStyles.firstOrNull { it.id == id } ?: STEPS

        fun migrateLegacy(oldId: String?): Pair<SignalIndicatorStyle, SignalIndicatorStyle> =
            when (oldId) {
                null, "default", "classic" -> CLASSIC to STEPS
                "arcs" -> ARCS to STEPS
                else -> wifiFromId(oldId) to mobileFromId(oldId)
            }
    }
}

@Immutable
data class IndicatorColorSettings(
    val selectedPreset: IndicatorPalettePreset = IndicatorPalettePreset.CLASSIC,
    val customColors: IndicatorPaletteColors = IndicatorPalettePreset.CLASSIC.colors,
    val batteryStyle: BatteryIndicatorStyle = BatteryIndicatorStyle.RING,
    val wifiStyle: SignalIndicatorStyle = SignalIndicatorStyle.CLASSIC,
    val mobileSignalStyle: SignalIndicatorStyle = SignalIndicatorStyle.STEPS,
    val batteryPreviewPercent: Int? = null,
    val wifiPreviewPercent: Int? = null,
    val mobilePreviewPercent: Int? = null,
) {
    val activeColors: IndicatorPaletteColors
        get() = if (selectedPreset == IndicatorPalettePreset.CUSTOM) {
            customColors
        } else {
            selectedPreset.colors
        }
}

interface IndicatorColorRepository {
    val settings: Flow<IndicatorColorSettings>
    suspend fun selectPreset(preset: IndicatorPalettePreset)
    suspend fun updateCustomColors(colors: IndicatorPaletteColors)
    suspend fun resetToClassic()
    suspend fun selectBatteryStyle(style: BatteryIndicatorStyle) {}
    suspend fun selectWifiStyle(style: SignalIndicatorStyle) {}
    suspend fun selectMobileSignalStyle(style: SignalIndicatorStyle) {}
    suspend fun updateBatteryPreviewPercent(percent: Int) {}
    suspend fun updateWifiPreviewPercent(percent: Int) {}
    suspend fun updateMobilePreviewPercent(percent: Int) {}
}

object NoOpIndicatorColorRepository : IndicatorColorRepository {
    override val settings: Flow<IndicatorColorSettings> = flowOf(IndicatorColorSettings())
    override suspend fun selectPreset(preset: IndicatorPalettePreset) {}
    override suspend fun updateCustomColors(colors: IndicatorPaletteColors) {}
    override suspend fun resetToClassic() {}
    override suspend fun selectBatteryStyle(style: BatteryIndicatorStyle) {}
    override suspend fun selectWifiStyle(style: SignalIndicatorStyle) {}
    override suspend fun selectMobileSignalStyle(style: SignalIndicatorStyle) {}
    override suspend fun updateBatteryPreviewPercent(percent: Int) {}
    override suspend fun updateWifiPreviewPercent(percent: Int) {}
    override suspend fun updateMobilePreviewPercent(percent: Int) {}
}

class DefaultIndicatorColorRepository(
    private val context: Context,
) : IndicatorColorRepository {

    private val presetKey = stringPreferencesKey("indicator_palette_id")
    private val customHighKey = intPreferencesKey("indicator_custom_high")
    private val customMediumKey = intPreferencesKey("indicator_custom_medium")
    private val customLowKey = intPreferencesKey("indicator_custom_low")
    private val batteryStyleKey = stringPreferencesKey("battery_indicator_style")
    private val wifiStyleKey = stringPreferencesKey("wifi_indicator_style")
    private val mobileSignalStyleKey = stringPreferencesKey("mobile_indicator_style")
    private val signalStyleMigratedKey = booleanPreferencesKey("signal_indicator_style_migrated")
    private val legacySignalStyleKey = stringPreferencesKey("signal_indicator_style")
    private val batteryPreviewPercentKey = intPreferencesKey("battery_preview_percent")
    private val wifiPreviewPercentKey = intPreferencesKey("wifi_preview_percent")
    private val mobilePreviewPercentKey = intPreferencesKey("mobile_preview_percent")

    private suspend fun migrateLegacySignalStyleIfNeeded() {
        context.launcherDataStore.edit { prefs ->
            val alreadyMigrated = prefs[signalStyleMigratedKey] == true ||
                (prefs[wifiStyleKey] != null && prefs[mobileSignalStyleKey] != null)
            if (!alreadyMigrated) {
                val (migratedWifi, migratedMobile) =
                    SignalIndicatorStyle.migrateLegacy(prefs[legacySignalStyleKey])
                if (prefs[wifiStyleKey] == null) {
                    prefs[wifiStyleKey] = migratedWifi.id
                }
                if (prefs[mobileSignalStyleKey] == null) {
                    prefs[mobileSignalStyleKey] = migratedMobile.id
                }
                prefs[signalStyleMigratedKey] = true
            }
        }
    }

    override val settings: Flow<IndicatorColorSettings> = flow {
        migrateLegacySignalStyleIfNeeded()
        emitAll(
            context.launcherDataStore.data.map { prefs ->
                val preset = IndicatorPalettePreset.fromId(prefs[presetKey])
                val defaults = IndicatorPalettePreset.CLASSIC.colors
                val customColors = IndicatorPaletteColors(
                    high = prefs[customHighKey]?.let(::Color) ?: defaults.high,
                    medium = prefs[customMediumKey]?.let(::Color) ?: defaults.medium,
                    low = prefs[customLowKey]?.let(::Color) ?: defaults.low,
                )
                val batteryStyle = BatteryIndicatorStyle.fromId(prefs[batteryStyleKey])
                val wifiStyle = SignalIndicatorStyle.wifiFromId(prefs[wifiStyleKey])
                val mobileSignalStyle = SignalIndicatorStyle.mobileFromId(prefs[mobileSignalStyleKey])
                IndicatorColorSettings(
                    selectedPreset = preset,
                    customColors = customColors,
                    batteryStyle = batteryStyle,
                    wifiStyle = wifiStyle,
                    mobileSignalStyle = mobileSignalStyle,
                    batteryPreviewPercent = prefs[batteryPreviewPercentKey]?.coerceIn(0, 100),
                    wifiPreviewPercent = prefs[wifiPreviewPercentKey]?.coerceIn(0, 100),
                    mobilePreviewPercent = prefs[mobilePreviewPercentKey]?.coerceIn(0, 100),
                )
            },
        )
    }

    override suspend fun selectPreset(preset: IndicatorPalettePreset) {
        context.launcherDataStore.edit { prefs ->
            prefs[presetKey] = preset.id
        }
    }

    override suspend fun updateCustomColors(colors: IndicatorPaletteColors) {
        context.launcherDataStore.edit { prefs ->
            prefs[presetKey] = IndicatorPalettePreset.CUSTOM.id
            prefs[customHighKey] = colors.high.toArgb()
            prefs[customMediumKey] = colors.medium.toArgb()
            prefs[customLowKey] = colors.low.toArgb()
        }
    }

    override suspend fun resetToClassic() {
        context.launcherDataStore.edit { prefs ->
            prefs[presetKey] = IndicatorPalettePreset.CLASSIC.id
        }
    }

    override suspend fun selectBatteryStyle(style: BatteryIndicatorStyle) {
        context.launcherDataStore.edit { prefs ->
            prefs[batteryStyleKey] = style.id
        }
    }

    override suspend fun selectWifiStyle(style: SignalIndicatorStyle) {
        val resolved = if (style in SignalIndicatorStyle.wifiStyles) style else SignalIndicatorStyle.CLASSIC
        context.launcherDataStore.edit { prefs ->
            if (prefs[signalStyleMigratedKey] != true && prefs[mobileSignalStyleKey] == null) {
                val (_, migratedMobile) = SignalIndicatorStyle.migrateLegacy(prefs[legacySignalStyleKey])
                prefs[mobileSignalStyleKey] = migratedMobile.id
            }
            prefs[wifiStyleKey] = resolved.id
            prefs[signalStyleMigratedKey] = true
        }
    }

    override suspend fun selectMobileSignalStyle(style: SignalIndicatorStyle) {
        val resolved = if (style in SignalIndicatorStyle.mobileStyles) style else SignalIndicatorStyle.STEPS
        context.launcherDataStore.edit { prefs ->
            if (prefs[signalStyleMigratedKey] != true && prefs[wifiStyleKey] == null) {
                val (migratedWifi, _) = SignalIndicatorStyle.migrateLegacy(prefs[legacySignalStyleKey])
                prefs[wifiStyleKey] = migratedWifi.id
            }
            prefs[mobileSignalStyleKey] = resolved.id
            prefs[signalStyleMigratedKey] = true
        }
    }

    override suspend fun updateBatteryPreviewPercent(percent: Int) {
        context.launcherDataStore.edit { prefs ->
            prefs[batteryPreviewPercentKey] = percent.coerceIn(0, 100)
        }
    }

    override suspend fun updateWifiPreviewPercent(percent: Int) {
        context.launcherDataStore.edit { prefs ->
            prefs[wifiPreviewPercentKey] = percent.coerceIn(0, 100)
        }
    }

    override suspend fun updateMobilePreviewPercent(percent: Int) {
        context.launcherDataStore.edit { prefs ->
            prefs[mobilePreviewPercentKey] = percent.coerceIn(0, 100)
        }
    }
}

fun indicatorColorForPercent(
    percent: Int,
    palette: IndicatorPaletteColors = IndicatorPalettePreset.CLASSIC.colors,
): Color = indicatorColorForPercent(percent.toFloat(), palette)

fun indicatorColorForPercent(
    percent: Float,
    palette: IndicatorPaletteColors = IndicatorPalettePreset.CLASSIC.colors,
): Color {
    val clamped = percent.coerceIn(0f, 100f)
    return when {
        clamped >= 70f -> palette.high
        clamped > 50f -> lerpIndicatorColor(palette.high, palette.medium, (70f - clamped) / 20f)
        clamped == 50f -> palette.medium
        clamped > 20f -> lerpIndicatorColor(palette.medium, palette.low, (50f - clamped) / 30f)
        else -> palette.low
    }
}

internal fun lerpIndicatorColor(
    start: Color,
    end: Color,
    t: Float,
): Color {
    val f = t.coerceIn(0f, 1f)
    val r1 = start.red
    val g1 = start.green
    val b1 = start.blue
    val max1 = maxOf(r1, g1, b1)
    val min1 = minOf(r1, g1, b1)
    val delta1 = max1 - min1
    val sat1 = if (max1 > 0f) delta1 / max1 else 0f

    val r2 = end.red
    val g2 = end.green
    val b2 = end.blue
    val max2 = maxOf(r2, g2, b2)
    val min2 = minOf(r2, g2, b2)
    val delta2 = max2 - min2
    val sat2 = if (max2 > 0f) delta2 / max2 else 0f

    // When either endpoint is grayscale/white (near-zero saturation), blend in sRGB to avoid phantom hue tints
    if (sat1 < 0.08f || sat2 < 0.08f) {
        return lerpRgb(start, end, f)
    }

    val hue1 = rgbDeltaToHue(r1, g1, b1, max1, delta1)
    val hue2 = rgbDeltaToHue(r2, g2, b2, max2, delta2)

    var deltaHue = hue2 - hue1
    if (abs(deltaHue) > 180f) {
        deltaHue += if (deltaHue > 0f) -360f else 360f
    }
    val hue = ((hue1 + deltaHue * f) % 360f + 360f) % 360f
    val sat = (sat1 + (sat2 - sat1) * f).coerceIn(0f, 1f)
    val value = (max1 + (max2 - max1) * f).coerceIn(0f, 1f)
    return Color.hsv(hue = hue, saturation = sat, value = value)
}

private fun rgbDeltaToHue(r: Float, g: Float, b: Float, max: Float, delta: Float): Float {
    if (delta <= 1e-6f) return 0f
    val raw = when (max) {
        r -> ((g - b) / delta) % 6f
        g -> ((b - r) / delta) + 2f
        else -> ((r - g) / delta) + 4f
    }
    val deg = raw * 60f
    return if (deg < 0f) deg + 360f else deg
}
