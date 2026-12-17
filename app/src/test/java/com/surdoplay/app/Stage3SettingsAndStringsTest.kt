package com.surdoplay.app

import com.surdoplay.app.data.model.AppLanguage
import com.surdoplay.app.data.model.UserSettings
import com.surdoplay.app.ui.theme.SurdoLocalization
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage3SettingsAndStringsTest {

    @Test
    fun resetKeyboardAndAudioRestoresDefaultsWhilePreservingGeneralPreferences() {
        val customized = UserSettings(
            keySizeZoom = 0.95f,
            fitAllKeys = true,
            twoRowMode = true,
            doReMiLabels = true,
            bass = 0.1f,
            reverb = 0.95f,
            volume = 0.2f,
            language = AppLanguage.KHMER,
            keepScreenAwake = false,
            dailyReminderEnabled = true
        )

        val reset = customized.withDefaultKeyboardAndAudio()
        assertEquals(0.52f, reset.keySizeZoom, 0.001f)
        assertFalse(reset.fitAllKeys)
        assertFalse(reset.twoRowMode)
        assertFalse(reset.doReMiLabels)
        assertEquals(0.62f, reset.bass, 0.001f)
        assertEquals(0.45f, reset.reverb, 0.001f)
        assertEquals(0.78f, reset.volume, 0.001f)

        // General preferences remain intact on Reset
        assertEquals(AppLanguage.KHMER, reset.language)
        assertFalse(reset.keepScreenAwake)
        assertTrue(reset.dailyReminderEnabled)
    }

    @Test
    fun englishAndKhmerLocalizationsProvideCompleteNonBlankStrings() {
        val en = SurdoLocalization.forLanguage(AppLanguage.ENGLISH)
        val km = SurdoLocalization.forLanguage(AppLanguage.KHMER)

        assertEquals("Home", en.tabHome)
        assertEquals("ទំព័រដើម", km.tabHome)
        assertEquals("Watch Demo", en.watchDemo)
        assertEquals("មើលគំរូ", km.watchDemo)
        assertEquals("Retry", en.retry)
        assertEquals("សាកម្តងទៀត", km.retry)
        assertTrue(km.startPlaying.isNotBlank())
        assertTrue(km.resetLessonProgress.isNotBlank())
    }

    @Test
    fun lessonsRedesignCoachLoopAndCheckInStringsAreLocalizedInEnglishAndKhmer() {
        val en = SurdoLocalization.forLanguage(AppLanguage.ENGLISH)
        val km = SurdoLocalization.forLanguage(AppLanguage.KHMER)

        // Exact Coach Round 2, Mistake, and Check-In Modal copy in EN & KM
        assertEquals("Repeat once more to build muscle memory!", en.coachRound2Prompt)
        assertEquals("ចុចម្តងទៀត ដើម្បីឱ្យចាំដៃ!", km.coachRound2Prompt)
        assertEquals("Almost! Try that round again", en.coachMistakeRetry)
        assertEquals("ខុសបន្តិចហើយ សាកម្តងទៀតដើម្បីឱ្យចាំដៃ!", km.coachMistakeRetry)
        assertEquals("Got it and feel confident?", en.checkInTitle)
        assertEquals("តើអ្នកយល់ និងចាំដៃហើយឬនៅ?", km.checkInTitle)
        assertEquals("Practice Again", en.practiceAgain)
        assertEquals("ហាត់ម្តងទៀត", km.practiceAgain)
        assertEquals("Next Lesson", en.nextLesson)
        assertEquals("មេរៀនបន្ទាប់", km.nextLesson)

        val allNewPairs = listOf(
            en.lessonsHubTitle to km.lessonsHubTitle,
            en.lessonsMasteredSummary to km.lessonsMasteredSummary,
            en.lessonsCountSuffix to km.lessonsCountSuffix,
            en.lessonPrefix to km.lessonPrefix,
            en.startLesson to km.startLesson,
            en.continueLesson to km.continueLesson,
            en.masteredBadge to km.masteredBadge,
            en.lockedLessonHint to km.lockedLessonHint,
            en.roundPrefix to km.roundPrefix,
            en.round1Title to km.round1Title,
            en.round2Title to km.round2Title,
            en.round3Title to km.round3Title,
            en.coachRound1Prompt to km.coachRound1Prompt,
            en.coachRound2Prompt to km.coachRound2Prompt,
            en.coachRound3Prompt to km.coachRound3Prompt,
            en.coachMistakeRetry to km.coachMistakeRetry,
            en.coachRoundPassed to km.coachRoundPassed,
            en.coachTimingRetry to km.coachTimingRetry,
            en.checkInTitle to km.checkInTitle,
            en.checkInSubtitle to km.checkInSubtitle,
            en.practiceAgain to km.practiceAgain,
            en.nextLesson to km.nextLesson,
            en.backToTrack to km.backToTrack,
            en.playPattern to km.playPattern,
            en.stopPattern to km.stopPattern,
            en.leftThumbLabel to km.leftThumbLabel,
            en.rightThumbLabel to km.rightThumbLabel,
            en.slowTempoLabel to km.slowTempoLabel,
            en.normalTempoLabel to km.normalTempoLabel,
            en.accuracyLabel to km.accuracyLabel,
            en.trackCompleteLabel to km.trackCompleteLabel,
            en.arrangementEasy to km.arrangementEasy,
            en.arrangementBallad to km.arrangementBallad,
            en.arrangementFull to km.arrangementFull,
            en.pianoOnlyAudio to km.pianoOnlyAudio,
            en.originalAudio to km.originalAudio
        )

        assertEquals("Easy", en.arrangementEasy)
        assertEquals("Ballad", en.arrangementBallad)
        assertEquals("Full", en.arrangementFull)
        assertEquals("Piano Only", en.pianoOnlyAudio)
        assertEquals("Original Audio", en.originalAudio)

        allNewPairs.forEach { (enValue, kmValue) ->
            assertTrue("Expected non-blank English localization string", enValue.isNotBlank())
            assertTrue("Expected non-blank Khmer localization string", kmValue.isNotBlank())
        }
    }
}
