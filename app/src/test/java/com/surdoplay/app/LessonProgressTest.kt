package com.surdoplay.app

import com.surdoplay.app.data.model.FingerGuideStep
import com.surdoplay.app.data.model.FingerNote
import com.surdoplay.app.data.model.LessonProgress
import com.surdoplay.app.data.model.LessonProgressMath
import com.surdoplay.app.data.model.LessonsBundle
import com.surdoplay.app.data.model.RoadmapStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonProgressTest {

    @Test
    fun dailyStreakUpdatesCorrectlyAcrossDays() {
        // First ever practice -> streak 1
        assertEquals(1 to 20000L, LessonProgressMath.updateDailyStreak(0, 0L, 20000L))
        // Second exercise same day -> stays 1
        assertEquals(1 to 20000L, LessonProgressMath.updateDailyStreak(1, 20000L, 20000L))
        // Next consecutive day -> increments to 2
        assertEquals(2 to 20001L, LessonProgressMath.updateDailyStreak(1, 20000L, 20001L))
        // Skipped a day -> resets to 1
        assertEquals(1 to 20003L, LessonProgressMath.updateDailyStreak(5, 20001L, 20003L))
    }

    @Test
    fun roadmapCompletionAndActiveStepTrackProgressAccurately() {
        val step1 = RoadmapStep(
            id = "s1", number = 1, title = "1. Keys", iconType = "KEYS",
            exercises = listOf(
                FingerGuideStep("e1", 1, "C", "", "", "", listOf(FingerNote(60, 1))),
                FingerGuideStep("e2", 2, "D", "", "", "", listOf(FingerNote(62, 2)))
            )
        )
        val step2 = RoadmapStep(
            id = "s2", number = 2, title = "2. Chords", iconType = "CHORDS",
            exercises = listOf(
                FingerGuideStep("e3", 1, "C Maj", "", "", "", listOf(FingerNote(60, 1))),
                FingerGuideStep("e4", 2, "G Maj", "", "", "", listOf(FingerNote(55, 1)))
            )
        )
        val bundle = LessonsBundle(roadmapSteps = listOf(step1, step2))

        val empty = LessonProgress()
        assertEquals(0, LessonProgressMath.overallCompletionPercent(bundle, empty))
        assertEquals(0, LessonProgressMath.currentActiveStepIndex(bundle, empty))
        assertFalse(LessonProgressMath.isStepCompleted(bundle, step1, empty))

        val halfDone = LessonProgress(completedExerciseIds = setOf("e1", "e2"))
        assertEquals(50, LessonProgressMath.overallCompletionPercent(bundle, halfDone))
        assertTrue(LessonProgressMath.isStepCompleted(bundle, step1, halfDone))
        assertEquals(1, LessonProgressMath.currentActiveStepIndex(bundle, halfDone))

        val allDone = LessonProgress(completedExerciseIds = setOf("e1", "e2", "e3", "e4"))
        assertEquals(100, LessonProgressMath.overallCompletionPercent(bundle, allDone))
        assertTrue(LessonProgressMath.isStepCompleted(bundle, step2, allDone))
    }
}
