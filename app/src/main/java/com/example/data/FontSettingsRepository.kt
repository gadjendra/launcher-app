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

enum class LauncherFontCategory {
    DEFAULT,
    STRICT,
    HACKER,
}

enum class LauncherFontOption(
    val id: String,
    val displayName: String,
    val category: LauncherFontCategory,
    @FontRes val regularRes: Int?,
    @FontRes val boldRes: Int?,
) {
    DEFAULT(
        id = "default",
        displayName = "По умолчанию",
        category = LauncherFontCategory.DEFAULT,
        regularRes = null,
        boldRes = null,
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
    JETBRAINS_MONO(
        id = "jetbrains_mono",
        displayName = "JetBrains Mono",
        category = LauncherFontCategory.HACKER,
        regularRes = R.font.jetbrains_mono,
        boldRes = R.font.jetbrains_mono_bold,
    ),
    FIRA_CODE(
        id = "fira_code",
        displayName = "Fira Code",
        category = LauncherFontCategory.HACKER,
        regularRes = R.font.fira_code,
        boldRes = R.font.fira_code_bold,
    ),
    IBM_PLEX_MONO(
        id = "ibm_plex_mono",
        displayName = "IBM Plex Mono",
        category = LauncherFontCategory.HACKER,
        regularRes = R.font.ibm_plex_mono,
        boldRes = R.font.ibm_plex_mono_bold,
    ),
    SOURCE_CODE_PRO(
        id = "source_code_pro",
        displayName = "Source Code Pro",
        category = LauncherFontCategory.HACKER,
        regularRes = R.font.source_code_pro,
        boldRes = R.font.source_code_pro_bold,
    ),
    PT_MONO(
        id = "pt_mono",
        displayName = "PT Mono",
        category = LauncherFontCategory.HACKER,
        regularRes = R.font.pt_mono,
        boldRes = null,
    );

    val isMonospace: Boolean
        get() = category == LauncherFontCategory.HACKER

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
    val alphabetTextSizeSp: Float = DEFAULT_ALPHABET_TEXT_SIZE_SP,
    val alphabetTouchWidthDp: Float = DEFAULT_ALPHABET_TOUCH_WIDTH_DP,
) {
    val isDefault: Boolean
        get() = fontOption == LauncherFontOption.DEFAULT &&
            fontColor.toArgb() == PureWhite.toArgb()

    val isAlphabetDefault: Boolean
        get() = abs(alphabetTextSizeSp - DEFAULT_ALPHABET_TEXT_SIZE_SP) < 0.05f &&
            abs(alphabetTouchWidthDp - DEFAULT_ALPHABET_TOUCH_WIDTH_DP) < 0.05f
}

interface FontSettingsRepository {
    val settings: Flow<LauncherFontSettings>
    suspend fun selectFont(option: LauncherFontOption)
    suspend fun updateFontColor(color: Color)
    suspend fun resetToDefault()
    suspend fun updateAlphabetSettings(textSizeSp: Float, touchWidthDp: Float) {}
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
    private val alphabetTextSizeKey = floatPreferencesKey("launcher_alphabet_text_size_sp")
    private val alphabetTouchWidthKey = floatPreferencesKey("launcher_alphabet_touch_width_dp")

    override val settings: Flow<LauncherFontSettings> =
        context.launcherDataStore.data.map { prefs ->
            LauncherFontSettings(
                fontOption = LauncherFontOption.fromId(prefs[fontIdKey]),
                fontColor = prefs[fontColorKey]?.let(::Color) ?: PureWhite,
                alphabetTextSizeSp = (prefs[alphabetTextSizeKey] ?: DEFAULT_ALPHABET_TEXT_SIZE_SP)
                    .coerceIn(MIN_ALPHABET_TEXT_SIZE_SP, MAX_ALPHABET_TEXT_SIZE_SP),
                alphabetTouchWidthDp = (prefs[alphabetTouchWidthKey] ?: DEFAULT_ALPHABET_TOUCH_WIDTH_DP)
                    .coerceIn(MIN_ALPHABET_TOUCH_WIDTH_DP, MAX_ALPHABET_TOUCH_WIDTH_DP),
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

    override suspend fun resetToDefault() {
        context.launcherDataStore.edit { prefs ->
            prefs[fontIdKey] = LauncherFontOption.DEFAULT.id
            prefs[fontColorKey] = PureWhite.toArgb()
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

    override suspend fun resetAlphabetSettings() {
        context.launcherDataStore.edit { prefs ->
            prefs[alphabetTextSizeKey] = DEFAULT_ALPHABET_TEXT_SIZE_SP
            prefs[alphabetTouchWidthKey] = DEFAULT_ALPHABET_TOUCH_WIDTH_DP
        }
    }
}
