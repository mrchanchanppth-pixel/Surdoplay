package com.surdoplay.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.surdoplay.app.data.model.InstrumentSound
import com.surdoplay.app.data.model.KeyboardSize
import com.surdoplay.app.data.model.RhythmStyle
import com.surdoplay.app.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "surdoplay_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val KEYBOARD_SIZE = intPreferencesKey("keyboard_size")
        val INSTRUMENT = stringPreferencesKey("instrument")
        val AUTO_BY_SONG = booleanPreferencesKey("auto_by_song")
        val RHYTHM_STYLE = stringPreferencesKey("rhythm_style")
        val BPM = intPreferencesKey("bpm")
        val KEY_SIZE_ZOOM = floatPreferencesKey("key_size_zoom")
        val FIT_ALL_KEYS = booleanPreferencesKey("fit_all_keys")
        val TWO_ROW_MODE = booleanPreferencesKey("two_row_mode")
        val DO_RE_MI_LABELS = booleanPreferencesKey("do_re_mi_labels")
        val BASS = floatPreferencesKey("bass")
        val REVERB = floatPreferencesKey("reverb")
        val VOLUME = floatPreferencesKey("volume")
        val SHOW_HAND_OVERLAY = booleanPreferencesKey("show_hand_overlay")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            keyboardSize = KeyboardSize.fromKeyCount(prefs[Keys.KEYBOARD_SIZE] ?: 49),
            instrument = InstrumentSound.fromName(prefs[Keys.INSTRUMENT] ?: InstrumentSound.GRAND_PIANO.name),
            autoBySong = prefs[Keys.AUTO_BY_SONG] ?: true,
            rhythmStyle = RhythmStyle.fromName(prefs[Keys.RHYTHM_STYLE] ?: RhythmStyle.OFF.name),
            bpm = (prefs[Keys.BPM] ?: 85).coerceIn(40, 200),
            keySizeZoom = (prefs[Keys.KEY_SIZE_ZOOM] ?: 0.52f).coerceIn(0f, 1f),
            fitAllKeys = prefs[Keys.FIT_ALL_KEYS] ?: false,
            twoRowMode = prefs[Keys.TWO_ROW_MODE] ?: false,
            doReMiLabels = prefs[Keys.DO_RE_MI_LABELS] ?: false,
            bass = (prefs[Keys.BASS] ?: 0.62f).coerceIn(0f, 1f),
            reverb = (prefs[Keys.REVERB] ?: 0.45f).coerceIn(0f, 1f),
            volume = (prefs[Keys.VOLUME] ?: 0.78f).coerceIn(0f, 1f),
            showHandOverlay = prefs[Keys.SHOW_HAND_OVERLAY] ?: true
        )
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        context.dataStore.edit { prefs ->
            val current = UserSettings(
                keyboardSize = KeyboardSize.fromKeyCount(prefs[Keys.KEYBOARD_SIZE] ?: 49),
                instrument = InstrumentSound.fromName(prefs[Keys.INSTRUMENT] ?: InstrumentSound.GRAND_PIANO.name),
                autoBySong = prefs[Keys.AUTO_BY_SONG] ?: true,
                rhythmStyle = RhythmStyle.fromName(prefs[Keys.RHYTHM_STYLE] ?: RhythmStyle.OFF.name),
                bpm = prefs[Keys.BPM] ?: 85,
                keySizeZoom = prefs[Keys.KEY_SIZE_ZOOM] ?: 0.52f,
                fitAllKeys = prefs[Keys.FIT_ALL_KEYS] ?: false,
                twoRowMode = prefs[Keys.TWO_ROW_MODE] ?: false,
                doReMiLabels = prefs[Keys.DO_RE_MI_LABELS] ?: false,
                bass = prefs[Keys.BASS] ?: 0.62f,
                reverb = prefs[Keys.REVERB] ?: 0.45f,
                volume = prefs[Keys.VOLUME] ?: 0.78f,
                showHandOverlay = prefs[Keys.SHOW_HAND_OVERLAY] ?: true
            )
            val updated = transform(current)
            prefs[Keys.KEYBOARD_SIZE] = updated.keyboardSize.keyCount
            prefs[Keys.INSTRUMENT] = updated.instrument.name
            prefs[Keys.AUTO_BY_SONG] = updated.autoBySong
            prefs[Keys.RHYTHM_STYLE] = updated.rhythmStyle.name
            prefs[Keys.BPM] = updated.bpm.coerceIn(40, 200)
            prefs[Keys.KEY_SIZE_ZOOM] = updated.keySizeZoom.coerceIn(0f, 1f)
            prefs[Keys.FIT_ALL_KEYS] = updated.fitAllKeys
            prefs[Keys.TWO_ROW_MODE] = updated.twoRowMode
            prefs[Keys.DO_RE_MI_LABELS] = updated.doReMiLabels
            prefs[Keys.BASS] = updated.bass.coerceIn(0f, 1f)
            prefs[Keys.REVERB] = updated.reverb.coerceIn(0f, 1f)
            prefs[Keys.VOLUME] = updated.volume.coerceIn(0f, 1f)
            prefs[Keys.SHOW_HAND_OVERLAY] = updated.showHandOverlay
        }
    }
}
