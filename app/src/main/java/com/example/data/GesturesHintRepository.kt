package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

interface GesturesHintRepository {
    val isDismissed: Flow<Boolean>
    suspend fun dismiss()
}

object NoOpGesturesHintRepository : GesturesHintRepository {
    override val isDismissed: Flow<Boolean> = flowOf(true)
    override suspend fun dismiss() {}
}

class DefaultGesturesHintRepository(
    private val context: Context,
) : GesturesHintRepository {

    private val dismissedKey = booleanPreferencesKey("gestures_hint_dismissed")

    override val isDismissed: Flow<Boolean> =
        context.launcherDataStore.data.map { prefs ->
            prefs[dismissedKey] ?: false
        }

    override suspend fun dismiss() {
        context.launcherDataStore.edit { prefs ->
            prefs[dismissedKey] = true
        }
    }
}
