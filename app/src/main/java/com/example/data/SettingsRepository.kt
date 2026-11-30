package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AirGestureType
import com.example.model.AirSettings
import com.example.model.SystemTouchAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.airTouchDataStore: DataStore<Preferences> by preferencesDataStore(name = "airtouch_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SENSITIVITY = floatPreferencesKey("sensitivity")
        val SCROLL_STRENGTH = floatPreferencesKey("scroll_strength")
        val DWELL_ENABLED = booleanPreferencesKey("dwell_enabled")
        val DWELL_DURATION_MS = intPreferencesKey("dwell_duration_ms")
        val PUSH_TAP_ENABLED = booleanPreferencesKey("push_tap_enabled")
        val COOLDOWN_MS = intPreferencesKey("cooldown_ms")
        val SHOW_CURSOR = booleanPreferencesKey("show_floating_cursor")
        val SHOW_HUD_PILL = booleanPreferencesKey("show_hud_pill")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val CURSOR_SIZE_SCALE = floatPreferencesKey("cursor_size_scale")

        fun mappingKey(gesture: AirGestureType) = stringPreferencesKey("map_${gesture.name}")
    }

    val settingsFlow: Flow<AirSettings> = context.airTouchDataStore.data.map { prefs ->
        val mappings = AirGestureType.entries.associateWith { gesture ->
            val raw = prefs[Keys.mappingKey(gesture)]
            raw?.let { name -> SystemTouchAction.entries.firstOrNull { it.name == name } }
                ?: gesture.defaultAction
        }
        AirSettings(
            sensitivity = prefs[Keys.SENSITIVITY] ?: 1.0f,
            scrollStrength = prefs[Keys.SCROLL_STRENGTH] ?: 1.0f,
            dwellEnabled = prefs[Keys.DWELL_ENABLED] ?: true,
            dwellDurationMs = prefs[Keys.DWELL_DURATION_MS] ?: 900,
            pushTapEnabled = prefs[Keys.PUSH_TAP_ENABLED] ?: true,
            cooldownMs = prefs[Keys.COOLDOWN_MS] ?: 550,
            showFloatingCursor = prefs[Keys.SHOW_CURSOR] ?: true,
            showHudPill = prefs[Keys.SHOW_HUD_PILL] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            cursorSizeScale = prefs[Keys.CURSOR_SIZE_SCALE] ?: 1.0f,
            mappings = mappings
        )
    }

    suspend fun updateSensitivity(value: Float) {
        context.airTouchDataStore.edit { it[Keys.SENSITIVITY] = value.coerceIn(0.5f, 2.0f) }
    }

    suspend fun updateScrollStrength(value: Float) {
        context.airTouchDataStore.edit { it[Keys.SCROLL_STRENGTH] = value.coerceIn(0.6f, 1.6f) }
    }

    suspend fun updateDwellEnabled(enabled: Boolean) {
        context.airTouchDataStore.edit { it[Keys.DWELL_ENABLED] = enabled }
    }

    suspend fun updateDwellDurationMs(ms: Int) {
        context.airTouchDataStore.edit { it[Keys.DWELL_DURATION_MS] = ms.coerceIn(500, 1800) }
    }

    suspend fun updatePushTapEnabled(enabled: Boolean) {
        context.airTouchDataStore.edit { it[Keys.PUSH_TAP_ENABLED] = enabled }
    }

    suspend fun updateCooldownMs(ms: Int) {
        context.airTouchDataStore.edit { it[Keys.COOLDOWN_MS] = ms.coerceIn(350, 1000) }
    }

    suspend fun updateShowFloatingCursor(show: Boolean) {
        context.airTouchDataStore.edit { it[Keys.SHOW_CURSOR] = show }
    }

    suspend fun updateShowHudPill(show: Boolean) {
        context.airTouchDataStore.edit { it[Keys.SHOW_HUD_PILL] = show }
    }

    suspend fun updateHapticFeedback(enabled: Boolean) {
        context.airTouchDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun updateCursorSizeScale(scale: Float) {
        context.airTouchDataStore.edit { it[Keys.CURSOR_SIZE_SCALE] = scale.coerceIn(0.75f, 1.5f) }
    }

    suspend fun updateGestureMapping(gesture: AirGestureType, action: SystemTouchAction) {
        context.airTouchDataStore.edit { it[Keys.mappingKey(gesture)] = action.name }
    }

    suspend fun resetDefaults() {
        context.airTouchDataStore.edit { it.clear() }
    }
}
