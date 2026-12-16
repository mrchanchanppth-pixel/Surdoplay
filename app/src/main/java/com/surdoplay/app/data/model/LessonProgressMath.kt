package com.surdoplay.app.data.model

object LessonProgressMath {

    /**
     * Computes updated daily practice streak when the user completes an exercise today.
     * - Same day as last practice: streak stays unchanged (at least 1).
     * - Consecutive next day (today == last + 1): increments streak by 1.
     * - First practice or missed a day: resets streak to 1.
     */
    fun updateDailyStreak(
        currentStreak: Int,
        lastPracticeEpochDay: Long,
        todayEpochDay: Long
    ): Pair<Int, Long> {
        if (lastPracticeEpochDay <= 0L) {
            return 1 to todayEpochDay
        }
        return when {
            todayEpochDay <= lastPracticeEpochDay -> currentStreak.coerceAtLeast(1) to lastPracticeEpochDay
            todayEpochDay == lastPracticeEpochDay + 1L -> (currentStreak.coerceAtLeast(1) + 1) to todayEpochDay
            else -> 1 to todayEpochDay
        }
    }

    /**
     * Returns exercises for a given roadmap step, falling back cleanly to bundle.fingerGuideSteps.
     */
    fun exercisesForStep(bundle: LessonsBundle, step: RoadmapStep): List<FingerGuideStep> =
        step.exercises.ifEmpty { bundle.fingerGuideSteps }

    /**
     * Computes overall completion percentage (0..100) across all exercises in the 4-step roadmap.
     */
    fun overallCompletionPercent(bundle: LessonsBundle, progress: LessonProgress): Int {
        val allExerciseIds = bundle.roadmapSteps.flatMap { step ->
            exercisesForStep(bundle, step).map { it.resolvedId(step.id) }
        }
        if (allExerciseIds.isEmpty()) return 0
        val completed = allExerciseIds.count { it in progress.completedExerciseIds }
        return ((completed * 100f) / allExerciseIds.size.toFloat()).toInt().coerceIn(0, 100)
    }

    /**
     * Returns true when every exercise in [step] has been completed (or step is recorded complete).
     */
    fun isStepCompleted(bundle: LessonsBundle, step: RoadmapStep, progress: LessonProgress): Boolean {
        if (step.id in progress.completedStepIds) return true
        val exs = exercisesForStep(bundle, step)
        return exs.isNotEmpty() && exs.all { it.resolvedId(step.id) in progress.completedExerciseIds }
    }

    /**
     * Returns the index of the first incomplete roadmap step (or last step if all 4 are finished).
     */
    fun currentActiveStepIndex(bundle: LessonsBundle, progress: LessonProgress): Int {
        val steps = bundle.roadmapSteps
        if (steps.isEmpty()) return 0
        val firstIncomplete = steps.indexOfFirst { !isStepCompleted(bundle, it, progress) }
        return if (firstIncomplete >= 0) firstIncomplete else steps.lastIndex
    }
}
