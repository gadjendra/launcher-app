package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.Calendar

@Immutable
data class ClockSettings(
    val is12Hour: Boolean = false,
    val showSeconds: Boolean = false,
    val showDateNearClock: Boolean = false,
) {
    val isDefault: Boolean
        get() = !is12Hour && !showSeconds && !showDateNearClock
}

@Immutable
data class FormattedClockDisplay(
    val digitsText: String,
    val periodLabel: String?,
)

fun formatClockTimeAndPeriod(
    time24: String,
    is12Hour: Boolean,
): FormattedClockDisplay {
    if (!is12Hour) {
        return FormattedClockDisplay(digitsText = time24, periodLabel = null)
    }
    val trimmed = time24.trim()
    val colonIndex = trimmed.indexOf(':')
    if (colonIndex <= 0 || colonIndex >= trimmed.lastIndex) {
        return FormattedClockDisplay(digitsText = time24, periodLabel = null)
    }
    val hour24 = trimmed.substring(0, colonIndex).trim().toIntOrNull()
    val minutePart = trimmed.substring(colonIndex + 1).trim()
    val minute = minutePart.take(2).toIntOrNull()
    if (hour24 == null || minute == null || hour24 !in 0..23 || minute !in 0..59) {
        return FormattedClockDisplay(digitsText = time24, periodLabel = null)
    }
    val hour12 = when (val mod = hour24 % 12) {
        0 -> 12
        else -> mod
    }
    val period = if (hour24 < 12) "AM" else "PM"
    return FormattedClockDisplay(
        digitsText = "$hour12:${minute.toString().padStart(2, '0')}",
        periodLabel = period,
    )
}

fun formatTwoDigitSeconds(epochMillis: Long): String {
    val calendar = Calendar.getInstance()
    calendar.timeInMillis = epochMillis
    val seconds = calendar.get(Calendar.SECOND).coerceIn(0, 59)
    return seconds.toString().padStart(2, '0')
}

interface ClockSettingsRepository {
    val settings: Flow<ClockSettings>
    suspend fun set12Hour(enabled: Boolean)
    suspend fun setShowSeconds(enabled: Boolean)
    suspend fun setShowDateNearClock(enabled: Boolean)
    suspend fun resetToDefault()
}

object NoOpClockSettingsRepository : ClockSettingsRepository {
    override val settings: Flow<ClockSettings> = flowOf(ClockSettings())
    override suspend fun set12Hour(enabled: Boolean) {}
    override suspend fun setShowSeconds(enabled: Boolean) {}
    override suspend fun setShowDateNearClock(enabled: Boolean) {}
    override suspend fun resetToDefault() {}
}

class DefaultClockSettingsRepository(
    private val context: Context,
) : ClockSettingsRepository {

    private val is12HourKey = booleanPreferencesKey("clock_is_12_hour")
    private val showSecondsKey = booleanPreferencesKey("clock_show_seconds")
    private val showDateNearClockKey = booleanPreferencesKey("clock_show_date_near_clock")

    override val settings: Flow<ClockSettings> =
        context.launcherDataStore.data.map { prefs ->
            ClockSettings(
                is12Hour = prefs[is12HourKey] ?: false,
                showSeconds = prefs[showSecondsKey] ?: false,
                showDateNearClock = prefs[showDateNearClockKey] ?: false,
            )
        }

    override suspend fun set12Hour(enabled: Boolean) {
        context.launcherDataStore.edit { prefs ->
            prefs[is12HourKey] = enabled
        }
    }

    override suspend fun setShowSeconds(enabled: Boolean) {
        context.launcherDataStore.edit { prefs ->
            prefs[showSecondsKey] = enabled
        }
    }

    override suspend fun setShowDateNearClock(enabled: Boolean) {
        context.launcherDataStore.edit { prefs ->
            prefs[showDateNearClockKey] = enabled
        }
    }

    override suspend fun resetToDefault() {
        context.launcherDataStore.edit { prefs ->
            prefs[is12HourKey] = false
            prefs[showSecondsKey] = false
            prefs[showDateNearClockKey] = false
        }
    }
}
