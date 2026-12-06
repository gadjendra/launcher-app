package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

interface GesturesHintRepository {
    val isDismissed: Flow<Boolean>
    val isBeerTipDismissed: Flow<Boolean>
        get() = flowOf(true)
    suspend fun dismiss()
    suspend fun dismissBeerTip() {}
}

object NoOpGesturesHintRepository : GesturesHintRepository {
    override val isDismissed: Flow<Boolean> = flowOf(true)
    override val isBeerTipDismissed: Flow<Boolean> = flowOf(true)
    override suspend fun dismiss() {}
    override suspend fun dismissBeerTip() {}
}

class DefaultGesturesHintRepository(
    private val context: Context,
) : GesturesHintRepository {

    private val dismissedKey = booleanPreferencesKey("gestures_hint_dismissed")
    private val beerTipDismissedKey = booleanPreferencesKey("beer_tip_v23_dismissed")

    override val isDismissed: Flow<Boolean> =
        context.launcherDataStore.data.map { prefs ->
            prefs[dismissedKey] ?: false
        }

    override val isBeerTipDismissed: Flow<Boolean> =
        context.launcherDataStore.data.map { prefs ->
            prefs[beerTipDismissedKey] ?: false
        }

    override suspend fun dismiss() {
        context.launcherDataStore.edit { prefs ->
            prefs[dismissedKey] = true
        }
    }

    override suspend fun dismissBeerTip() {
        context.launcherDataStore.edit { prefs ->
            prefs[beerTipDismissedKey] = true
        }
    }
}
