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
}
