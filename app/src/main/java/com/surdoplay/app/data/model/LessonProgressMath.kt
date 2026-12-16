package com.surdoplay.app.data.model

import kotlin.math.roundToInt

enum class CoachRound(
    val number: Int,
    val tempoMultiplier: Float,
    val showFullHighlights: Boolean,
    val showSubtleHighlights: Boolean,
    val showNoteLabels: Boolean,
    val minAccuracyPercent: Int,
    val requireTiming: Boolean
) {
    ROUND_1_LEARN(
        number = 1,
        tempoMultiplier = 0.75f,
        showFullHighlights = true,
        showSubtleHighlights = false,
        showNoteLabels = true,
        minAccuracyPercent = 0,
        requireTiming = false
    ),
    ROUND_2_MEMORY(
        number = 2,
        tempoMultiplier = 0.90f,
        showFullHighlights = false,
        showSubtleHighlights = true,
        showNoteLabels = false,
        minAccuracyPercent = 75,
        requireTiming = false
    ),
    ROUND_3_TEST(
        number = 3,
        tempoMultiplier = 1.00f,
        showFullHighlights = false,
        showSubtleHighlights = false,
        showNoteLabels = false,
        minAccuracyPercent = 85,
        requireTiming = true
    );

    fun nextOrNull(): CoachRound? = when (this) {
        ROUND_1_LEARN -> ROUND_2_MEMORY
        ROUND_2_MEMORY -> ROUND_3_TEST
        ROUND_3_TEST -> null
    }
}

data class RoundEvaluation(
    val passed: Boolean,
    val accuracyPercent: Int,
    val timingPercent: Int,
    val failedAccuracy: Boolean,
    val failedTiming: Boolean
)

object LessonProgressMath {

    const val SOLO_TEST_MIN_ACCURACY = 85
    const val SOLO_TEST_MIN_TIMING = 70

    /**
     * Computes updated daily practice streak when the user passes a practice round today.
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

    fun isLessonMastered(lessonId: String, progress: LessonProgress): Boolean =
        lessonId in progress.masteredLessonIds

    fun passedRoundsFor(lessonId: String, progress: LessonProgress): Int =
        if (isLessonMastered(lessonId, progress)) {
            3
        } else {
            (progress.lessonRounds[lessonId] ?: 0).coerceIn(0, 3)
        }

    fun isLessonUnlocked(
        track: LessonTrack,
        lessonIndex: Int,
        progress: LessonProgress
    ): Boolean {
        if (lessonIndex < 0) return false
        if (lessonIndex == 0) return true
        val prevLessonId = track.lessons.getOrNull(lessonIndex - 1)?.id ?: return false
        return prevLessonId in progress.masteredLessonIds
    }

    fun nextLessonAfter(track: LessonTrack, lessonId: String): CurriculumLesson? {
        val index = track.lessons.indexOfFirst { it.id == lessonId }
        if (index < 0) return null
        return track.lessons.getOrNull(index + 1)
    }

    fun trackMasteredCount(track: LessonTrack, progress: LessonProgress): Int =
        track.lessons.count { isLessonMastered(it.id, progress) }

    fun trackCompletionFraction(track: LessonTrack, progress: LessonProgress): Float {
        if (track.lessons.isEmpty()) return 0f
        return (trackMasteredCount(track, progress).toFloat() / track.lessons.size.toFloat())
            .coerceIn(0f, 1f)
    }

    fun nextPlayableLesson(track: LessonTrack, progress: LessonProgress): CurriculumLesson? {
        if (track.lessons.isEmpty()) return null
        val firstUnmasteredUnlocked = track.lessons.withIndex().firstOrNull { (index, lesson) ->
            isLessonUnlocked(track, index, progress) && !isLessonMastered(lesson.id, progress)
        }?.value
        return firstUnmasteredUnlocked ?: track.lessons.lastOrNull()
    }

    fun overallMasteryPercent(bundle: LessonsBundle, progress: LessonProgress): Int {
        val total = bundle.totalLessonCount()
        if (total <= 0) return 0
        val mastered = bundle.tracks.sumOf { trackMasteredCount(it, progress) }
        return ((mastered * 100f) / total.toFloat()).toInt().coerceIn(0, 100)
    }

    fun computeAccuracyPercent(correctSteps: Int, mistakes: Int): Int {
        val safeCorrect = correctSteps.coerceAtLeast(0)
        val safeMistakes = mistakes.coerceAtLeast(0)
        val totalAttempts = safeCorrect + safeMistakes
        if (totalAttempts == 0) return 100
        return ((safeCorrect * 100f) / totalAttempts.toFloat()).roundToInt().coerceIn(0, 100)
    }

    fun isStepTimingAcceptable(
        elapsedMs: Long,
        expectedBeatDuration: Float,
        effectiveBpm: Int
    ): Boolean {
        if (elapsedMs < 0L) return false
        val safeBpm = effectiveBpm.coerceIn(30, 220)
        val safeBeats = expectedBeatDuration.coerceAtLeast(0.25f)
        val expectedMs = (60_000.0 / safeBpm.toDouble()) * safeBeats.toDouble()
        val minMs = (expectedMs * 0.35).toLong().coerceAtLeast(180L)
        val maxMs = (expectedMs * 2.6).toLong().coerceAtMost(4_500L).coerceAtLeast(minMs)
        return elapsedMs in minMs..maxMs
    }

    fun evaluateRound(
        round: CoachRound,
        totalSteps: Int,
        mistakes: Int,
        onTimeSteps: Int
    ): RoundEvaluation {
        if (totalSteps <= 0) {
            return RoundEvaluation(
                passed = false,
                accuracyPercent = 0,
                timingPercent = 0,
                failedAccuracy = true,
                failedTiming = round.requireTiming
            )
        }
        val accuracyPercent = computeAccuracyPercent(
            correctSteps = totalSteps,
            mistakes = mistakes
        )
        val timingPercent = ((onTimeSteps.coerceIn(0, totalSteps) * 100f) / totalSteps.toFloat())
            .roundToInt()
            .coerceIn(0, 100)
        val minAccuracy = if (round == CoachRound.ROUND_3_TEST) {
            SOLO_TEST_MIN_ACCURACY
        } else {
            round.minAccuracyPercent
        }
        val failedAccuracy = accuracyPercent < minAccuracy
        val failedTiming = round.requireTiming && timingPercent < SOLO_TEST_MIN_TIMING
        return RoundEvaluation(
            passed = !failedAccuracy && !failedTiming,
            accuracyPercent = accuracyPercent,
            timingPercent = timingPercent,
            failedAccuracy = failedAccuracy,
            failedTiming = failedTiming
        )
    }

    fun encodeLessonRounds(rounds: Map<String, Int>): Set<String> =
        rounds.mapNotNull { (lessonId, round) ->
            val trimmedId = lessonId.trim()
            val clampedRound = round.coerceIn(0, 3)
            if (trimmedId.isBlank() || clampedRound <= 0) null else "$trimmedId:$clampedRound"
        }.toSet()

    fun decodeLessonRounds(encoded: Set<String>): Map<String, Int> = buildMap {
        encoded.forEach { entry ->
            val sep = entry.lastIndexOf(':')
            if (sep > 0 && sep < entry.lastIndex) {
                val id = entry.substring(0, sep).trim()
                val round = entry.substring(sep + 1).trim().toIntOrNull()
                if (id.isNotBlank() && round != null) {
                    val clamped = round.coerceIn(0, 3)
                    if (clamped > 0) {
                        put(id, maxOf(this[id] ?: 0, clamped))
                    }
                }
            }
        }
    }
}
