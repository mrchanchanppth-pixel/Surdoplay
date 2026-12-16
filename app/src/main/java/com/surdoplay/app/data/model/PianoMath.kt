package com.surdoplay.app.data.model

object PianoMath {
    private val NOTE_NAMES_CDE = arrayOf(
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    )
    private val NOTE_NAMES_SOLFEGE = arrayOf(
        "Do", "Do#", "Re", "Re#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si"
    )
    private val BLACK_KEY_OFFSETS = setOf(1, 3, 6, 8, 10)

    fun isBlackKey(midi: Int): Boolean = (midi % 12) in BLACK_KEY_OFFSETS

    fun isWhiteKey(midi: Int): Boolean = !isBlackKey(midi)

    fun octaveOf(midi: Int): Int = (midi / 12) - 1

    fun labelFor(midi: Int, useDoReMi: Boolean): String {
        val pitchClass = ((midi % 12) + 12) % 12
        val octave = octaveOf(midi)
        return if (useDoReMi) {
            NOTE_NAMES_SOLFEGE[pitchClass]
        } else {
            "${NOTE_NAMES_CDE[pitchClass]}$octave"
        }
    }

    fun whiteKeysInRange(startMidi: Int, endMidi: Int): List<Int> =
        (startMidi..endMidi).filter { isWhiteKey(it) }

    fun allKeysInRange(startMidi: Int, endMidi: Int): List<Int> =
        (startMidi..endMidi).toList()

    /**
     * Computes how many white keys should be visible on screen given keyboard size, zoom (0..1), and fitAllKeys.
     */
    fun visibleWhiteKeyCount(
        totalWhiteKeys: Int,
        keySizeZoom: Float,
        fitAllKeys: Boolean
    ): Int {
        if (fitAllKeys) return totalWhiteKeys.coerceAtLeast(8)
        // Zoom 0.0 -> up to 22 white keys (smaller keys); Zoom 1.0 -> 8 white keys (larger keys)
        // Default zoom ~0.52 -> 15 white keys (C3..C5, matching 02_play_piano.jpg!)
        val desired = (22f - keySizeZoom.coerceIn(0f, 1f) * 14f).toInt().coerceIn(8, 22)
        return desired.coerceAtMost(totalWhiteKeys).coerceAtLeast(8)
    }

    /**
     * Clamps a normalized viewport scroll offset (0f..1f) into a valid starting white-key index.
     */
    fun viewportStartWhiteIndex(
        totalWhiteKeys: Int,
        visibleWhiteKeys: Int,
        scrollFraction: Float
    ): Int {
        val maxStart = (totalWhiteKeys - visibleWhiteKeys).coerceAtLeast(0)
        return (scrollFraction.coerceIn(0f, 1f) * maxStart).toInt().coerceIn(0, maxStart)
    }
}
