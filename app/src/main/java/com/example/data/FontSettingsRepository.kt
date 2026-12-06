package com.example.data

import android.content.Context
import androidx.annotation.FontRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.R
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlin.math.abs

const val MIN_ALPHABET_TEXT_SIZE_SP = 10f
const val MAX_ALPHABET_TEXT_SIZE_SP = 22f
const val DEFAULT_ALPHABET_TEXT_SIZE_SP = 13f

const val MIN_ALPHABET_TOUCH_WIDTH_DP = 38f
const val MAX_ALPHABET_TOUCH_WIDTH_DP = 80f
const val DEFAULT_ALPHABET_TOUCH_WIDTH_DP = 38f
const val DEFAULT_ALPHABET_VIBRATION_ENABLED = true

const val MIN_TEXT_STYLE_STRENGTH = 0.1f
const val MAX_TEXT_STYLE_STRENGTH = 1.0f
const val DEFAULT_TEXT_STYLE_STRENGTH = 0.6f

enum class LauncherFontCategory {
    DEFAULT,
    STRICT,
    CONSOLE,
}

enum class LauncherTextStyle(
    val id: String,
) {
    NONE("none"),
    SHADOW("shadow"),
    GLOW("glow"),
    OUTLINE("outline");

    companion object {
        fun fromId(id: String?): LauncherTextStyle =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class LauncherFontOption(
    val id: String,
    val displayName: String,
    val category: LauncherFontCategory,
    @FontRes val regularRes: Int?,
    @FontRes val boldRes: Int?,
    val displayNameRes: Int? = null,
) {
    DEFAULT(
        id = "default",
        displayName = "Default",
        category = LauncherFontCategory.DEFAULT,
        regularRes = null,
        boldRes = null,
        displayNameRes = R.string.font_option_default,
    ),
    ROBOTO(
        id = "roboto",
        displayName = "Roboto",
        category = LauncherFontCategory.STRICT,
        regularRes = R.font.roboto,
        boldRes = R.font.roboto_bold,
    ),
    INTER(
        id = "inter",
        displayName = "Inter",
        category = LauncherFontCategory.STRICT,
        regularRes = R.font.inter,
        boldRes = R.font.inter_bold,
    ),
    IBM_PLEX_SANS(
        id = "ibm_plex_sans",
        displayName = "IBM Plex Sans",
        category = LauncherFontCategory.STRICT,
        regularRes = R.font.ibm_plex_sans,
        boldRes = R.font.ibm_plex_sans_bold,
    ),
    MONTSERRAT(
        id = "montserrat",
        displayName = "Montserrat",
        category = LauncherFontCategory.STRICT,
        regularRes = R.font.montserrat,
        boldRes = R.font.montserrat_bold,
    ),
    OSWALD(
        id = "oswald",
        displayName = "Oswald",
        category = LauncherFontCategory.STRICT,
        regularRes = R.font.oswald,
        boldRes = R.font.oswald_bold,
    ),
    NOTO_SANS(
        id = "noto_sans",
        displayName = "Noto Sans",
        category = LauncherFontCategory.STRICT,
        regularRes = R.font.noto_sans,
        boldRes = R.font.noto_sans_bold,
    ),
    PT_SANS(
        id = "pt_sans",
        displayName = "PT Sans",
        category = LauncherFontCategory.STRICT,
        regularRes = R.font.pt_sans,
        boldRes = R.font.pt_sans_bold,
    ),
    RUBIK(
        id = "rubik",
        displayName = "Rubik",
        category = LauncherFontCategory.STRICT,
        regularRes = R.font.rubik,
        boldRes = R.font.rubik_bold,
    ),
    MANROPE(
        id = "manrope",
        displayName = "Manrope",
        category = LauncherFontCategory.STRICT,
        regularRes = R.font.manrope,
        boldRes = R.font.manrope_bold,
    ),
    EXO_2(
        id = "exo_2",
        displayName = "Exo 2",
        category = LauncherFontCategory.STRICT,
        regularRes = R.font.exo_2,
        boldRes = R.font.exo_2_bold,
    ),
    JETBRAINS_MONO(
        id = "jetbrains_mono",
        displayName = "JetBrains Mono",
        category = LauncherFontCategory.CONSOLE,
        regularRes = R.font.jetbrains_mono,
        boldRes = R.font.jetbrains_mono_bold,
    ),
    FIRA_CODE(
        id = "fira_code",
        displayName = "Fira Code",
        category = LauncherFontCategory.CONSOLE,
        regularRes = R.font.fira_code,
        boldRes = R.font.fira_code_bold,
    ),
    IBM_PLEX_MONO(
        id = "ibm_plex_mono",
        displayName = "IBM Plex Mono",
        category = LauncherFontCategory.CONSOLE,
        regularRes = R.font.ibm_plex_mono,
        boldRes = R.font.ibm_plex_mono_bold,
    ),
    SOURCE_CODE_PRO(
        id = "source_code_pro",
        displayName = "Source Code Pro",
        category = LauncherFontCategory.CONSOLE,
        regularRes = R.font.source_code_pro,
        boldRes = R.font.source_code_pro_bold,
    ),
    PT_MONO(
        id = "pt_mono",
        displayName = "PT Mono",
        category = LauncherFontCategory.CONSOLE,
        regularRes = R.font.pt_mono,
        boldRes = null,
    ),
    ROBOTO_MONO(
        id = "roboto_mono",
        displayName = "Roboto Mono",
        category = LauncherFontCategory.CONSOLE,
        regularRes = R.font.roboto_mono,
        boldRes = R.font.roboto_mono_bold,
    ),
    NOTO_SANS_MONO(
        id = "noto_sans_mono",
        displayName = "Noto Sans Mono",
        category = LauncherFontCategory.CONSOLE,
        regularRes = R.font.noto_sans_mono,
        boldRes = R.font.noto_sans_mono_bold,
    ),
    UBUNTU_MONO(
        id = "ubuntu_mono",
        displayName = "Ubuntu Mono",
        category = LauncherFontCategory.CONSOLE,
        regularRes = R.font.ubuntu_mono,
        boldRes = R.font.ubuntu_mono_bold,
    ),
    MARTIAN_MONO(
        id = "martian_mono",
        displayName = "Martian Mono",
        category = LauncherFontCategory.CONSOLE,
        regularRes = R.font.martian_mono,
        boldRes = R.font.martian_mono_bold,
    ),
    CASCADIA_CODE(
        id = "cascadia_code",
        displayName = "Cascadia Code",
        category = LauncherFontCategory.CONSOLE,
        regularRes = R.font.cascadia_code,
        boldRes = R.font.cascadia_code_bold,
    );

    val isMonospace: Boolean
        get() = category == LauncherFontCategory.CONSOLE

    val fontFamily: FontFamily by lazy {
        if (regularRes == null) {
            FontFamily.SansSerif
        } else if (boldRes != null) {
            FontFamily(
                Font(regularRes, FontWeight.Normal, FontStyle.Normal),
                Font(boldRes, FontWeight.Bold, FontStyle.Normal),
            )
        } else {
            FontFamily(
                Font(regularRes, FontWeight.Normal, FontStyle.Normal),
            )
        }
    }

    companion object {
        fun fromId(id: String?): LauncherFontOption =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

@Immutable
data class LauncherFontSettings(
    val fontOption: LauncherFontOption = LauncherFontOption.DEFAULT,
    val fontColor: Color = PureWhite,
    val textStyle: LauncherTextStyle = LauncherTextStyle.NONE,
    val textStyleStrength: Float = DEFAULT_TEXT_STYLE_STRENGTH,
    val alphabetTextSizeSp: Float = DEFAULT_ALPHABET_TEXT_SIZE_SP,
    val alphabetTouchWidthDp: Float = DEFAULT_ALPHABET_TOUCH_WIDTH_DP,
    val alphabetVibrationEnabled: Boolean = DEFAULT_ALPHABET_VIBRATION_ENABLED,
) {
    val isDefault: Boolean
        get() = fontOption == LauncherFontOption.DEFAULT &&
            fontColor.toArgb() == PureWhite.toArgb() &&
            textStyle == LauncherTextStyle.NONE

    val isAlphabetDefault: Boolean
        get() = abs(alphabetTextSizeSp - DEFAULT_ALPHABET_TEXT_SIZE_SP) < 0.05f &&
            abs(alphabetTouchWidthDp - DEFAULT_ALPHABET_TOUCH_WIDTH_DP) < 0.05f &&
            alphabetVibrationEnabled == DEFAULT_ALPHABET_VIBRATION_ENABLED
}

interface FontSettingsRepository {
    val settings: Flow<LauncherFontSettings>
    suspend fun selectFont(option: LauncherFontOption)
    suspend fun updateFontColor(color: Color)
    suspend fun selectTextStyle(style: LauncherTextStyle) {}
    suspend fun updateTextStyleStrength(strength: Float) {}
    suspend fun resetToDefault()
    suspend fun updateAlphabetSettings(textSizeSp: Float, touchWidthDp: Float) {}
    suspend fun updateAlphabetVibration(enabled: Boolean) {}
    suspend fun resetAlphabetSettings() {}
}

object NoOpFontSettingsRepository : FontSettingsRepository {
    override val settings: Flow<LauncherFontSettings> = flowOf(LauncherFontSettings())
    override suspend fun selectFont(option: LauncherFontOption) {}
    override suspend fun updateFontColor(color: Color) {}
    override suspend fun resetToDefault() {}
}

class DefaultFontSettingsRepository(
    private val context: Context,
) : FontSettingsRepository {

    private val fontIdKey = stringPreferencesKey("launcher_font_id")
    private val fontColorKey = intPreferencesKey("launcher_font_color_argb")
    private val textStyleIdKey = stringPreferencesKey("launcher_text_style_id")
    private val textStyleStrengthKey = floatPreferencesKey("launcher_text_style_strength")
    private val alphabetTextSizeKey = floatPreferencesKey("launcher_alphabet_text_size_sp")
    private val alphabetTouchWidthKey = floatPreferencesKey("launcher_alphabet_touch_width_dp")
    private val alphabetVibrationEnabledKey = booleanPreferencesKey("launcher_alphabet_vibration_enabled")

    override val settings: Flow<LauncherFontSettings> =
        context.launcherDataStore.data.map { prefs ->
            LauncherFontSettings(
                fontOption = LauncherFontOption.fromId(prefs[fontIdKey]),
                fontColor = prefs[fontColorKey]?.let(::Color) ?: PureWhite,
                textStyle = LauncherTextStyle.fromId(prefs[textStyleIdKey]),
                textStyleStrength = (prefs[textStyleStrengthKey] ?: DEFAULT_TEXT_STYLE_STRENGTH)
                    .coerceIn(MIN_TEXT_STYLE_STRENGTH, MAX_TEXT_STYLE_STRENGTH),
                alphabetTextSizeSp = (prefs[alphabetTextSizeKey] ?: DEFAULT_ALPHABET_TEXT_SIZE_SP)
                    .coerceIn(MIN_ALPHABET_TEXT_SIZE_SP, MAX_ALPHABET_TEXT_SIZE_SP),
                alphabetTouchWidthDp = (prefs[alphabetTouchWidthKey] ?: DEFAULT_ALPHABET_TOUCH_WIDTH_DP)
                    .coerceIn(MIN_ALPHABET_TOUCH_WIDTH_DP, MAX_ALPHABET_TOUCH_WIDTH_DP),
                alphabetVibrationEnabled = prefs[alphabetVibrationEnabledKey] ?: DEFAULT_ALPHABET_VIBRATION_ENABLED,
            )
        }

    override suspend fun selectFont(option: LauncherFontOption) {
        context.launcherDataStore.edit { prefs ->
            prefs[fontIdKey] = option.id
        }
    }

    override suspend fun updateFontColor(color: Color) {
        context.launcherDataStore.edit { prefs ->
            prefs[fontColorKey] = color.toArgb()
        }
    }

    override suspend fun selectTextStyle(style: LauncherTextStyle) {
        context.launcherDataStore.edit { prefs ->
            prefs[textStyleIdKey] = style.id
        }
    }

    override suspend fun updateTextStyleStrength(strength: Float) {
        val clamped = strength.coerceIn(MIN_TEXT_STYLE_STRENGTH, MAX_TEXT_STYLE_STRENGTH)
        context.launcherDataStore.edit { prefs ->
            prefs[textStyleStrengthKey] = clamped
        }
    }

    override suspend fun resetToDefault() {
        context.launcherDataStore.edit { prefs ->
            prefs[fontIdKey] = LauncherFontOption.DEFAULT.id
            prefs[fontColorKey] = PureWhite.toArgb()
            prefs[textStyleIdKey] = LauncherTextStyle.NONE.id
            prefs[textStyleStrengthKey] = DEFAULT_TEXT_STYLE_STRENGTH
        }
    }

    override suspend fun updateAlphabetSettings(textSizeSp: Float, touchWidthDp: Float) {
        val clampedSize = textSizeSp.coerceIn(MIN_ALPHABET_TEXT_SIZE_SP, MAX_ALPHABET_TEXT_SIZE_SP)
        val clampedWidth = touchWidthDp.coerceIn(MIN_ALPHABET_TOUCH_WIDTH_DP, MAX_ALPHABET_TOUCH_WIDTH_DP)
        context.launcherDataStore.edit { prefs ->
            prefs[alphabetTextSizeKey] = clampedSize
            prefs[alphabetTouchWidthKey] = clampedWidth
        }
    }

    override suspend fun updateAlphabetVibration(enabled: Boolean) {
        context.launcherDataStore.edit { prefs ->
            prefs[alphabetVibrationEnabledKey] = enabled
        }
    }

    override suspend fun resetAlphabetSettings() {
        context.launcherDataStore.edit { prefs ->
            prefs[alphabetTextSizeKey] = DEFAULT_ALPHABET_TEXT_SIZE_SP
            prefs[alphabetTouchWidthKey] = DEFAULT_ALPHABET_TOUCH_WIDTH_DP
            prefs[alphabetVibrationEnabledKey] = DEFAULT_ALPHABET_VIBRATION_ENABLED
        }
    }
}
