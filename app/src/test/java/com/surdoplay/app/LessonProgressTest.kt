package com.surdoplay.app

import com.surdoplay.app.data.model.CoachRound
import com.surdoplay.app.data.model.CurriculumLesson
import com.surdoplay.app.data.model.LessonProgress
import com.surdoplay.app.data.model.LessonProgressMath
import com.surdoplay.app.data.model.LessonTrack
import com.surdoplay.app.data.model.LessonTrackMode
import com.surdoplay.app.data.model.LessonsBundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonProgressTest {

    @Test
    fun dailyStreakUpdatesCorrectlyAcrossDays() {
        // First ever practice -> streak 1
        assertEquals(1 to 20000L, LessonProgressMath.updateDailyStreak(0, 0L, 20000L))
        // Second round same day -> stays 1
        assertEquals(1 to 20000L, LessonProgressMath.updateDailyStreak(1, 20000L, 20000L))
        // Next consecutive day -> increments to 2
        assertEquals(2 to 20001L, LessonProgressMath.updateDailyStreak(1, 20000L, 20001L))
        // Skipped a day -> resets to 1
        assertEquals(1 to 20003L, LessonProgressMath.updateDailyStreak(5, 20001L, 20003L))
    }

    @Test
    fun masteryBasedUnlockRulesGateSequentialLessons() {
        val track = LessonTrack(
            id = "track_melody",
            order = 1,
            mode = LessonTrackMode.ONE_FINGER_MELODY,
            titleEn = "1-Finger Melody",
            lessons = listOf(
                CurriculumLesson(id = "m1", number = 1, titleEn = "Lesson 1"),
                CurriculumLesson(id = "m2", number = 2, titleEn = "Lesson 2"),
                CurriculumLesson(id = "m3", number = 3, titleEn = "Lesson 3")
            )
        )

        val initial = LessonProgress()
        assertTrue(LessonProgressMath.isLessonUnlocked(track, 0, initial))
        assertFalse(LessonProgressMath.isLessonUnlocked(track, 1, initial))
        assertFalse(LessonProgressMath.isLessonUnlocked(track, 2, initial))

        // Passing Round 2 of Lesson 1 does NOT unlock Lesson 2 until Round 3 mastery
        val round2Only = LessonProgress(lessonRounds = mapOf("m1" to 2))
        assertFalse(LessonProgressMath.isLessonMastered("m1", round2Only))
        assertFalse(LessonProgressMath.isLessonUnlocked(track, 1, round2Only))

        // Mastering Lesson 1 unlocks Lesson 2, while Lesson 3 stays locked
        val masteredL1 = LessonProgress(
            masteredLessonIds = setOf("m1"),
            lessonRounds = mapOf("m1" to 3)
        )
        assertTrue(LessonProgressMath.isLessonMastered("m1", masteredL1))
        assertTrue(LessonProgressMath.isLessonUnlocked(track, 1, masteredL1))
        assertFalse(LessonProgressMath.isLessonUnlocked(track, 2, masteredL1))

        // Mastering Lesson 2 unlocks Lesson 3
        val masteredL1L2 = LessonProgress(
            masteredLessonIds = setOf("m1", "m2"),
            lessonRounds = mapOf("m1" to 3, "m2" to 3)
        )
        assertTrue(LessonProgressMath.isLessonUnlocked(track, 2, masteredL1L2))
    }

    @Test
    fun threeRoundCoachLoopEvaluatesAccuracyAndTimingThresholds() {
        // Round 1 (Guided Learn) passes even with mistakes and slow/uneven timing
        val round1Eval = LessonProgressMath.evaluateRound(
            round = CoachRound.ROUND_1_LEARN,
            totalSteps = 8,
            mistakes = 6,
            onTimeSteps = 1
        )
        assertTrue(round1Eval.passed)
        assertFalse(round1Eval.failedAccuracy)
        assertFalse(round1Eval.failedTiming)

        // Round 2 (Muscle Memory) requires >= 75% accuracy
        val round2Pass = LessonProgressMath.evaluateRound(
            round = CoachRound.ROUND_2_MEMORY,
            totalSteps = 8,
            mistakes = 2,
            onTimeSteps = 2
        )
        assertTrue(round2Pass.passed)
        assertFalse(round2Pass.failedAccuracy)

        val round2Fail = LessonProgressMath.evaluateRound(
            round = CoachRound.ROUND_2_MEMORY,
            totalSteps = 8,
            mistakes = 4,
            onTimeSteps = 8
        )
        assertFalse(round2Fail.passed)
        assertTrue(round2Fail.failedAccuracy)
        assertFalse(round2Fail.failedTiming)

        // Round 3 (Solo Test) passes at >= 85% accuracy and >= 70% timing
        val round3Pass = LessonProgressMath.evaluateRound(
            round = CoachRound.ROUND_3_TEST,
            totalSteps = 10,
            mistakes = 1,
            onTimeSteps = 8
        )
        assertTrue(round3Pass.passed)
        assertFalse(round3Pass.failedAccuracy)
        assertFalse(round3Pass.failedTiming)
        assertTrue(round3Pass.accuracyPercent >= LessonProgressMath.SOLO_TEST_MIN_ACCURACY)
        assertTrue(round3Pass.timingPercent >= LessonProgressMath.SOLO_TEST_MIN_TIMING)

        // Round 3 fails at 80% accuracy (8 / 10 attempts)
        val round3FailAccuracy = LessonProgressMath.evaluateRound(
            round = CoachRound.ROUND_3_TEST,
            totalSteps = 8,
            mistakes = 2,
            onTimeSteps = 8
        )
        assertFalse(round3FailAccuracy.passed)
        assertTrue(round3FailAccuracy.failedAccuracy)
        assertFalse(round3FailAccuracy.failedTiming)
        assertTrue(round3FailAccuracy.accuracyPercent < LessonProgressMath.SOLO_TEST_MIN_ACCURACY)

        // Round 3 fails when timing is below 70% even with 100% accuracy
        val round3FailTiming = LessonProgressMath.evaluateRound(
            round = CoachRound.ROUND_3_TEST,
            totalSteps = 10,
            mistakes = 0,
            onTimeSteps = 5
        )
        assertFalse(round3FailTiming.passed)
        assertFalse(round3FailTiming.failedAccuracy)
        assertTrue(round3FailTiming.failedTiming)
        assertTrue(round3FailTiming.timingPercent < LessonProgressMath.SOLO_TEST_MIN_TIMING)

        assertEquals(CoachRound.ROUND_2_MEMORY, CoachRound.ROUND_1_LEARN.nextOrNull())
        assertEquals(CoachRound.ROUND_3_TEST, CoachRound.ROUND_2_MEMORY.nextOrNull())
        assertNull(CoachRound.ROUND_3_TEST.nextOrNull())
    }

    @Test
    fun lessonRoundsEncodingAndOverallMasteryProgressWorkAccurately() {
        val originalRounds = mapOf("m1" to 3, "m2" to 2, "t1" to 1)
        val encoded = LessonProgressMath.encodeLessonRounds(originalRounds)
        val decoded = LessonProgressMath.decodeLessonRounds(encoded)
        assertEquals(originalRounds, decoded)

        val track1 = LessonTrack(
            id = "t1",
            order = 1,
            mode = LessonTrackMode.ONE_FINGER_MELODY,
            titleEn = "Track 1",
            lessons = listOf(
                CurriculumLesson(id = "m1", number = 1, titleEn = "L1"),
                CurriculumLesson(id = "m2", number = 2, titleEn = "L2")
            )
        )
        val track2 = LessonTrack(
            id = "t2",
            order = 2,
            mode = LessonTrackMode.TWO_THUMB_SPLIT,
            titleEn = "Track 2",
            lessons = listOf(
                CurriculumLesson(id = "tt1", number = 1, titleEn = "L1"),
                CurriculumLesson(id = "tt2", number = 2, titleEn = "L2")
            )
        )
        val bundle = LessonsBundle(tracks = listOf(track1, track2))

        val empty = LessonProgress()
        assertEquals(0, LessonProgressMath.overallMasteryPercent(bundle, empty))
        assertEquals(0, LessonProgressMath.trackMasteredCount(track1, empty))
        assertEquals("m1", LessonProgressMath.nextPlayableLesson(track1, empty)?.id)

        val oneMastered = LessonProgress(
            masteredLessonIds = setOf("m1"),
            lessonRounds = mapOf("m1" to 3, "m2" to 2)
        )
        assertEquals(25, LessonProgressMath.overallMasteryPercent(bundle, oneMastered))
        assertEquals(1, LessonProgressMath.trackMasteredCount(track1, oneMastered))
        assertEquals(3, LessonProgressMath.passedRoundsFor("m1", oneMastered))
        assertEquals(2, LessonProgressMath.passedRoundsFor("m2", oneMastered))
        assertEquals("m2", LessonProgressMath.nextPlayableLesson(track1, oneMastered)?.id)
        assertEquals("m2", LessonProgressMath.nextLessonAfter(track1, "m1")?.id)
        assertNull(LessonProgressMath.nextLessonAfter(track1, "m2"))

        val allMastered = LessonProgress(
            masteredLessonIds = setOf("m1", "m2", "tt1", "tt2")
        )
        assertEquals(100, LessonProgressMath.overallMasteryPercent(bundle, allMastered))
        assertEquals(2, LessonProgressMath.trackMasteredCount(track1, allMastered))
        assertEquals(3, LessonProgressMath.passedRoundsFor("tt2", allMastered))
    }
}
