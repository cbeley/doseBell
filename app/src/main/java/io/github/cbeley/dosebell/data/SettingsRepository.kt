package io.github.cbeley.dosebell.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dosebell_settings"
)

enum class ConfirmationMode {
    /** Direct "Taken" & "Snooze" buttons in the notification shade (with quick Undo). */
    FAST,
    /** Opens a Slide-to-Confirm screen to prevent accidental sleepy taps. */
    SLIDE_TO_CONFIRM
}

data class DoseBellSettings(
    val confirmationMode: ConfirmationMode = ConfirmationMode.FAST,
    /** Re-pins the notification if swiped away while unlocked on Android 14+. */
    val antiSwipeRePin: Boolean = true,
    /**
     * Enables Wear OS / Pixel Watch notification bridging (keeps alerts non-ongoing so Wear OS
     * delivers them to the watch with native Taken & Snooze wrist buttons, while anti-swipe
     * re-pinning still protects the phone).
     */
    val watchBridgingEnabled: Boolean = true,
    /** 0 = off; otherwise periodic reminder re-alert interval in minutes (e.g. 10, 15, 30). */
    val nagIntervalMinutes: Int = 15,
    /** Default snooze duration in minutes. */
    val snoozeMinutes: Int = 15,
    /** Query free NIH NLM RxTerms API while typing prescription names. */
    val autocompleteEnabled: Boolean = true
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val CONFIRMATION_MODE = stringPreferencesKey("confirmation_mode")
        val ANTI_SWIPE_REPIN = booleanPreferencesKey("anti_swipe_repin")
        val WATCH_BRIDGING_ENABLED = booleanPreferencesKey("watch_bridging_enabled")
        val NAG_INTERVAL_MINUTES = intPreferencesKey("nag_interval_minutes")
        val SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")
        val AUTOCOMPLETE_ENABLED = booleanPreferencesKey("autocomplete_enabled")
    }

    val settings: Flow<DoseBellSettings> = context.settingsDataStore.data.map { prefs ->
        val mode = prefs[Keys.CONFIRMATION_MODE]
            ?.let { runCatching { ConfirmationMode.valueOf(it) }.getOrNull() }
            ?: ConfirmationMode.FAST
        DoseBellSettings(
            confirmationMode = mode,
            antiSwipeRePin = prefs[Keys.ANTI_SWIPE_REPIN] ?: true,
            watchBridgingEnabled = prefs[Keys.WATCH_BRIDGING_ENABLED] ?: true,
            nagIntervalMinutes = prefs[Keys.NAG_INTERVAL_MINUTES] ?: 15,
            snoozeMinutes = prefs[Keys.SNOOZE_MINUTES] ?: 15,
            autocompleteEnabled = prefs[Keys.AUTOCOMPLETE_ENABLED] ?: true
        )
    }

    suspend fun getCurrent(): DoseBellSettings = settings.first()

    suspend fun setConfirmationMode(mode: ConfirmationMode) {
        context.settingsDataStore.edit { it[Keys.CONFIRMATION_MODE] = mode.name }
    }

    suspend fun setAntiSwipeRePin(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ANTI_SWIPE_REPIN] = enabled }
    }

    suspend fun setWatchBridgingEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WATCH_BRIDGING_ENABLED] = enabled }
    }

    suspend fun setNagIntervalMinutes(minutes: Int) {
        context.settingsDataStore.edit { it[Keys.NAG_INTERVAL_MINUTES] = minutes.coerceAtLeast(0) }
    }

    suspend fun setSnoozeMinutes(minutes: Int) {
        context.settingsDataStore.edit { it[Keys.SNOOZE_MINUTES] = minutes.coerceIn(5, 120) }
    }

    suspend fun setAutocompleteEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTOCOMPLETE_ENABLED] = enabled }
    }
}
