package com.surdoplay.app

import com.surdoplay.app.data.model.KeyboardSize
import com.surdoplay.app.data.model.PianoMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PianoMathTest {

    @Test
    fun keyboardSizesHaveExactKeyCounts() {
        assertEquals(25, PianoMath.allKeysInRange(KeyboardSize.KEYS_25.startMidi, KeyboardSize.KEYS_25.endMidi).size)
        assertEquals(49, PianoMath.allKeysInRange(KeyboardSize.KEYS_49.startMidi, KeyboardSize.KEYS_49.endMidi).size)
        assertEquals(61, PianoMath.allKeysInRange(KeyboardSize.KEYS_61.startMidi, KeyboardSize.KEYS_61.endMidi).size)
    }

    @Test
    fun whiteAndBlackKeyClassificationMatchesStandardPiano() {
        assertTrue(PianoMath.isWhiteKey(60))  // C4
        assertTrue(PianoMath.isBlackKey(61))  // C#4
        assertTrue(PianoMath.isWhiteKey(64))  // E4
        assertFalse(PianoMath.isBlackKey(65)) // F4
        assertTrue(PianoMath.isBlackKey(66))  // F#4
        assertTrue(PianoMath.isWhiteKey(71))  // B4
    }

    @Test
    fun noteLabelsSupportCdeAndDoReMi() {
        assertEquals("C4", PianoMath.labelFor(60, useDoReMi = false))
        assertEquals("D4", PianoMath.labelFor(62, useDoReMi = false))
        assertEquals("A4", PianoMath.labelFor(69, useDoReMi = false))

        assertEquals("Do", PianoMath.labelFor(60, useDoReMi = true))
        assertEquals("Re", PianoMath.labelFor(62, useDoReMi = true))
        assertEquals("Mi", PianoMath.labelFor(64, useDoReMi = true))
        assertEquals("Sol", PianoMath.labelFor(67, useDoReMi = true))
        assertEquals("Si", PianoMath.labelFor(71, useDoReMi = true))
    }

    @Test
    fun fitAllKeysShowsCompleteRange() {
        val totalWhites49 = PianoMath.whiteKeysInRange(
            KeyboardSize.KEYS_49.startMidi,
            KeyboardSize.KEYS_49.endMidi
        ).size
        assertEquals(29, totalWhites49)
        assertEquals(29, PianoMath.visibleWhiteKeyCount(totalWhites49, 0.5f, fitAllKeys = true))
        assertEquals(0, PianoMath.viewportStartWhiteIndex(totalWhites49, 29, 0.9f))
    }
}
