package com.surdoplay.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.surdoplay.app.data.model.AppLanguage
import com.surdoplay.app.data.model.InstrumentSound
import com.surdoplay.app.data.model.KeyboardSize
import com.surdoplay.app.data.model.LessonProgress
import com.surdoplay.app.data.model.LessonProgressMath
import com.surdoplay.app.data.model.RhythmStyle
import com.surdoplay.app.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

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
        val LANGUAGE = stringPreferencesKey("language")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")

        // Stage 2 Duolingo-style Lesson Progress & Daily Streak
        val COMPLETED_EXERCISE_IDS = stringSetPreferencesKey("completed_exercise_ids")
        val COMPLETED_STEP_IDS = stringSetPreferencesKey("completed_step_ids")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val LAST_PRACTICE_EPOCH_DAY = longPreferencesKey("last_practice_epoch_day")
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
            showHandOverlay = prefs[Keys.SHOW_HAND_OVERLAY] ?: true,
            language = AppLanguage.fromName(prefs[Keys.LANGUAGE] ?: AppLanguage.ENGLISH.name),
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
            dailyReminderEnabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: false
        )
    }

    val lessonProgressFlow: Flow<LessonProgress> = context.dataStore.data.map { prefs ->
        LessonProgress(
            completedExerciseIds = prefs[Keys.COMPLETED_EXERCISE_IDS] ?: emptySet(),
            completedStepIds = prefs[Keys.COMPLETED_STEP_IDS] ?: emptySet(),
            streakDays = prefs[Keys.STREAK_DAYS] ?: 0,
            lastPracticeEpochDay = prefs[Keys.LAST_PRACTICE_EPOCH_DAY] ?: 0L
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
                showHandOverlay = prefs[Keys.SHOW_HAND_OVERLAY] ?: true,
                language = AppLanguage.fromName(prefs[Keys.LANGUAGE] ?: AppLanguage.ENGLISH.name),
                keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
                dailyReminderEnabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: false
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
            prefs[Keys.LANGUAGE] = updated.language.name
            prefs[Keys.KEEP_SCREEN_AWAKE] = updated.keepScreenAwake
            prefs[Keys.DAILY_REMINDER_ENABLED] = updated.dailyReminderEnabled
        }
    }

    suspend fun resetLessonProgress() {
        context.dataStore.edit { prefs ->
            prefs[Keys.COMPLETED_EXERCISE_IDS] = emptySet()
            prefs[Keys.COMPLETED_STEP_IDS] = emptySet()
            prefs[Keys.STREAK_DAYS] = 0
            prefs[Keys.LAST_PRACTICE_EPOCH_DAY] = 0L
        }
    }

    suspend fun recordExerciseCompletion(
        stepId: String,
        exerciseId: String,
        allExerciseIdsInStep: List<String>,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ) {
        context.dataStore.edit { prefs ->
            val updatedExercises = (prefs[Keys.COMPLETED_EXERCISE_IDS] ?: emptySet()) + exerciseId
            val updatedSteps = (prefs[Keys.COMPLETED_STEP_IDS] ?: emptySet()).toMutableSet()
            if (allExerciseIdsInStep.isNotEmpty() && allExerciseIdsInStep.all { it in updatedExercises }) {
                updatedSteps += stepId
            }
            val (nextStreak, nextDay) = LessonProgressMath.updateDailyStreak(
                currentStreak = prefs[Keys.STREAK_DAYS] ?: 0,
                lastPracticeEpochDay = prefs[Keys.LAST_PRACTICE_EPOCH_DAY] ?: 0L,
                todayEpochDay = todayEpochDay
            )
            prefs[Keys.COMPLETED_EXERCISE_IDS] = updatedExercises
            prefs[Keys.COMPLETED_STEP_IDS] = updatedSteps
            prefs[Keys.STREAK_DAYS] = nextStreak
            prefs[Keys.LAST_PRACTICE_EPOCH_DAY] = nextDay
        }
    }
}
