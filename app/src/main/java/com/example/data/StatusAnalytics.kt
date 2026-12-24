package com.example.data

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class SubjectStatusLabel {
    ON_TRACK,
    NEEDS_ATTENTION,
    NOT_ENOUGH_DATA
}

enum class ActionSeverity {
    INFO,
    ATTENTION,
    ENCOURAGE
}

data class TopicMissCount(
    val topic: String,
    val missedCount: Int
)

data class SubjectStatusSummary(
    val subject: Subject,
    val rating: Int?,
    val lastYearScore: Int?,
    val lastYearNotTaken: Boolean,
    val quizAverage: Double?,
    val quizCount: Int,
    val goalScore: Int?,
    val gapToGoal: Double?,
    val weeklyReadingMinutes: Double,
    val plannedWeeklyMinutes: Double,
    val totalReadingMinutes: Double,
    val objectivesCompleted: Int,
    val mostMissedTopics: List<TopicMissCount>,
    val lastStudiedAt: Timestamp?,
    val daysSinceLastStudied: Int?,
    val statusLabel: SubjectStatusLabel,
    val chronologicalAttempts: List<QuizAttempt>,
    val isActive: Boolean
)

data class NextActionRecommendation(
    val id: String,
    val subjectId: String,
    val subjectName: String,
    val activityType: String,
    val title: String,
    val reason: String,
    val buttonLabel: String,
    val severity: ActionSeverity
)

data class StreakSummary(
    val currentStreakDays: Int,
    val totalActiveDays: Int,
    val restDayUsedThisWeek: Boolean,
    val todayIsActive: Boolean
)

data class AchievementStatus(
    val code: String,
    val title: String,
    val howToEarn: String,
    val earned: Boolean,
    val earnedAt: Timestamp?
)

data class OverallStatusSummary(
    val overallQuizAverage: Double?,
    val weeklyReadingMinutes: Double,
    val plannedWeeklyMinutes: Double,
    val quizzesCompleted: Int,
    val streak: StreakSummary,
    val subjectSummaries: List<SubjectStatusSummary>,
    val scoreTimeline: List<QuizAttempt>,
    val strongestSubjects: List<SubjectStatusSummary>,
    val weakestSubjects: List<SubjectStatusSummary>,
    val nextActions: List<NextActionRecommendation>,
    val achievements: List<AchievementStatus>,
    val newlyEarnedCodes: List<String>
)

object StatusAnalytics {

    fun formatDateKey(date: Date = Date()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
    }

    private fun parseDateKey(dateKey: String): Calendar? {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: return null
            Calendar.getInstance().apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun weekBucket(cal: Calendar): String {
        val copy = cal.clone() as Calendar
        copy.firstDayOfWeek = Calendar.MONDAY
        return "${copy.get(Calendar.YEAR)}-W${copy.get(Calendar.WEEK_OF_YEAR)}"
    }

    /**
     * Computes streak from real qualifying study dates.
     * - Opening the app does NOT add a date here.
     * - Allows 1 rest day per calendar week without breaking the streak.
     * - Never punishes today if the student hasn't studied yet today (starts checking yesterday).
     */
    fun computeStreak(
        activeDateKeys: Set<String>,
        todayCal: Calendar = Calendar.getInstance()
    ): StreakSummary {
        val today = (todayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayKey = formatDateKey(today.time)
        val todayIsActive = todayKey in activeDateKeys
        val thisWeek = weekBucket(today)

        val restDaysUsedByWeek = mutableMapOf<String, Int>()
        var streak = 0

        val cursor = today.clone() as Calendar
        if (!todayIsActive) {
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }

        // Walk backward up to 400 days safely.
        for (i in 0 until 400) {
            val key = formatDateKey(cursor.time)
            val week = weekBucket(cursor)
            if (key in activeDateKeys) {
                streak++
            } else {
                val used = restDaysUsedByWeek[week] ?: 0
                if (used < 1 && streak > 0) {
                    // Spend the weekly rest day only if there is an earlier active day continuing the streak.
                    val prev = (cursor.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                    val prevKey = formatDateKey(prev.time)
                    if (prevKey in activeDateKeys) {
                        restDaysUsedByWeek[week] = used + 1
                    } else {
                        break
                    }
                } else {
                    break
                }
            }
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }

        // Also check if current week has already used a rest day earlier (Mon..yesterday).
        val restUsedThisWeek = (restDaysUsedByWeek[thisWeek] ?: 0) > 0

        return StreakSummary(
            currentStreakDays = streak,
            totalActiveDays = activeDateKeys.size,
            restDayUsedThisWeek = restUsedThisWeek,
            todayIsActive = todayIsActive
        )
    }

    fun computeOverallStatus(
        profile: UserProfile?,
        subjects: List<Subject>,
        studentSubjects: List<StudentSubject>,
        quizAttempts: List<QuizAttempt>,
        readingSessions: List<ReadingSession>,
        revisionItems: List<RevisionItem>,
        studyEvents: List<StudyEvent>,
        persistedAchievements: List<AchievementRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): OverallStatusSummary {
        val currentWeekKey = StudyRepository.currentWeekKey()
        val activeIds = profile?.activeSubjectIds.orEmpty().toSet()
        val recordMap = studentSubjects.associateBy { it.id }

        val attemptsBySubject = quizAttempts.groupBy { it.subjectId }
        val sessionsBySubject = readingSessions.groupBy { it.subjectId }
        val revisionBySubject = revisionItems.groupBy { it.subjectId }

        val subjectSummaries = subjects.sortedBy { it.order }.map { subject ->
            val record = recordMap[subject.id]
            val subAttempts = attemptsBySubject[subject.id].orEmpty()
                .sortedBy { it.createdAt?.seconds ?: 0L }
            val quizAvg = if (subAttempts.isNotEmpty()) {
                subAttempts.map { it.percentage }.average()
            } else {
                null
            }
            val goal = record?.effectiveGoalScore
            val gap = if (quizAvg != null && goal != null) quizAvg - goal else null

            val subSessions = sessionsBySubject[subject.id].orEmpty()
            val weeklyMins = subSessions
                .filter { it.weekKey == currentWeekKey }
                .sumOf { it.minutes }
                .coerceAtLeast(
                    if (record?.readingWeekKey == currentWeekKey) record.weeklyReadingMinutes ?: 0.0 else 0.0
                )
            val totalMins = subSessions.sumOf { it.minutes }
                .coerceAtLeast(record?.totalReadingMinutes ?: 0.0)
            val plannedMins = (record?.studyHoursPerWeek ?: 0.0) * 60.0

            val missedTopicCounts = revisionBySubject[subject.id].orEmpty()
                .filter { it.sourceType == ContentItem.TYPE_QUESTION && it.topic.isNotBlank() }
                .groupingBy { it.topic }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { TopicMissCount(it.key, it.value) }

            val lastStudiedTs = record?.lastStudiedAt
            val daysAgo = lastStudiedTs?.let { ts ->
                val diff = (nowMillis - ts.toDate().time).coerceAtLeast(0L)
                TimeUnit.MILLISECONDS.toDays(diff).toInt()
            }

            val label = when {
                gap != null && gap < -15.0 -> SubjectStatusLabel.NEEDS_ATTENTION
                plannedMins > 0.0 && weeklyMins < plannedMins * 0.5 && subSessions.isNotEmpty() ->
                    SubjectStatusLabel.NEEDS_ATTENTION
                subject.id in activeIds && daysAgo != null && daysAgo >= 7 ->
                    SubjectStatusLabel.NEEDS_ATTENTION
                subAttempts.size >= 3 && (gap == null || gap >= -15.0) ->
                    SubjectStatusLabel.ON_TRACK
                else -> SubjectStatusLabel.NOT_ENOUGH_DATA
            }

            SubjectStatusSummary(
                subject = subject,
                rating = record?.rating?.toInt(),
                lastYearScore = if (record != null && !record.lastYearNotTaken) record.lastYearScore?.toInt() else null,
                lastYearNotTaken = record?.lastYearNotTaken ?: false,
                quizAverage = quizAvg,
                quizCount = subAttempts.size,
                goalScore = goal,
                gapToGoal = gap,
                weeklyReadingMinutes = weeklyMins,
                plannedWeeklyMinutes = plannedMins,
                totalReadingMinutes = totalMins,
                objectivesCompleted = record?.completedObjectiveIds?.size ?: 0,
                mostMissedTopics = missedTopicCounts,
                lastStudiedAt = lastStudiedTs,
                daysSinceLastStudied = daysAgo,
                statusLabel = label,
                chronologicalAttempts = subAttempts,
                isActive = subject.id in activeIds
            )
        }

        val overallQuizAvg = if (quizAttempts.isNotEmpty()) {
            quizAttempts.map { it.percentage }.average()
        } else {
            null
        }
        val totalWeeklyMins = readingSessions
            .filter { it.weekKey == currentWeekKey }
            .sumOf { it.minutes }
            .coerceAtLeast(subjectSummaries.sumOf { it.weeklyReadingMinutes })
        val totalPlannedMins = subjectSummaries.sumOf { it.plannedWeeklyMinutes }

        val scoreTimeline = quizAttempts.sortedBy { it.createdAt?.seconds ?: 0L }

        // Strongest & weakest strictly from subjects with real quiz attempts.
        val quizzed = subjectSummaries.filter { it.quizAverage != null }
            .sortedByDescending { it.quizAverage!! }
        val strongest = if (quizzed.size >= 2) quizzed.take(2) else emptyList()
        val strongestIds = strongest.map { it.subject.id }.toSet()
        val weakest = if (quizzed.size >= 2) {
            quizzed.asReversed().filter { it.subject.id !in strongestIds }.take(2)
        } else {
            emptyList()
        }

        // Collect real qualifying active dates (never app opens!).
        val activeDateKeys = mutableSetOf<String>()
        quizAttempts.forEach { it.createdAt?.let { ts -> activeDateKeys.add(formatDateKey(ts.toDate())) } }
        readingSessions.filter { it.durationSeconds >= 600L }.forEach {
            it.createdAt?.let { ts -> activeDateKeys.add(formatDateKey(ts.toDate())) }
        }
        studyEvents.forEach { ev ->
            if (ev.dateKey.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                activeDateKeys.add(ev.dateKey)
            }
        }
        val streak = computeStreak(activeDateKeys)

        // Build at most 3 rule-explained next actions.
        val actions = buildNextActions(subjectSummaries, totalWeeklyMins, totalPlannedMins)

        // Evaluate 6 permanent achievements.
        val persistedMap = persistedAchievements.associateBy { it.code.ifBlank { it.id } }
        val personalBestImproved = subjectSummaries.any { summary ->
            val list = summary.chronologicalAttempts
            if (list.size < 2) false
            else {
                var runningBest = list.first().percentage
                var improved = false
                for (attempt in list.drop(1)) {
                    if (attempt.percentage > runningBest) {
                        improved = true
                        break
                    }
                    runningBest = maxOf(runningBest, attempt.percentage)
                }
                improved
            }
        }
        val hasFlashcardSet = studyEvents.any { it.type == StudyEvent.TYPE_FLASHCARD_SET }
        val hasChapterObjectives = studyEvents.any { it.type == StudyEvent.TYPE_OBJECTIVES_CHAPTER }
        val weeklyGoalReached = totalPlannedMins > 0.0 && totalWeeklyMins >= totalPlannedMins

        val earnedChecks = mapOf(
            AchievementCodes.FIRST_QUIZ to quizAttempts.isNotEmpty(),
            AchievementCodes.FIRST_FLASHCARD_SET to hasFlashcardSet,
            AchievementCodes.SEVEN_ACTIVE_DAYS to (activeDateKeys.size >= 7),
            AchievementCodes.CHAPTER_OBJECTIVES to hasChapterObjectives,
            AchievementCodes.WEEKLY_GOAL_REACHED to weeklyGoalReached,
            AchievementCodes.PERSONAL_BEST_IMPROVED to personalBestImproved
        )

        val newlyEarned = earnedChecks.filter { (code, met) -> met && code !in persistedMap }.keys.toList()

        val achievements = listOf(
            AchievementStatus(
                code = AchievementCodes.FIRST_QUIZ,
                title = "First quiz",
                howToEarn = "Complete your first quiz in any subject.",
                earned = AchievementCodes.FIRST_QUIZ in persistedMap || earnedChecks[AchievementCodes.FIRST_QUIZ] == true,
                earnedAt = persistedMap[AchievementCodes.FIRST_QUIZ]?.earnedAt
            ),
            AchievementStatus(
                code = AchievementCodes.FIRST_FLASHCARD_SET,
                title = "First flashcard set",
                howToEarn = "Finish a full flashcard practice set in any subject.",
                earned = AchievementCodes.FIRST_FLASHCARD_SET in persistedMap || earnedChecks[AchievementCodes.FIRST_FLASHCARD_SET] == true,
                earnedAt = persistedMap[AchievementCodes.FIRST_FLASHCARD_SET]?.earnedAt
            ),
            AchievementStatus(
                code = AchievementCodes.SEVEN_ACTIVE_DAYS,
                title = "7 active days",
                howToEarn = "Finish a quiz, note, flashcard set, or 10-min reading session on 7 different days.",
                earned = AchievementCodes.SEVEN_ACTIVE_DAYS in persistedMap || earnedChecks[AchievementCodes.SEVEN_ACTIVE_DAYS] == true,
                earnedAt = persistedMap[AchievementCodes.SEVEN_ACTIVE_DAYS]?.earnedAt
            ),
            AchievementStatus(
                code = AchievementCodes.CHAPTER_OBJECTIVES,
                title = "Chapter objectives completed",
                howToEarn = "Check off all learning objectives for any chapter.",
                earned = AchievementCodes.CHAPTER_OBJECTIVES in persistedMap || earnedChecks[AchievementCodes.CHAPTER_OBJECTIVES] == true,
                earnedAt = persistedMap[AchievementCodes.CHAPTER_OBJECTIVES]?.earnedAt
            ),
            AchievementStatus(
                code = AchievementCodes.WEEKLY_GOAL_REACHED,
                title = "Weekly study goal reached",
                howToEarn = "Read enough minutes this week to meet your planned weekly hours.",
                earned = AchievementCodes.WEEKLY_GOAL_REACHED in persistedMap || earnedChecks[AchievementCodes.WEEKLY_GOAL_REACHED] == true,
                earnedAt = persistedMap[AchievementCodes.WEEKLY_GOAL_REACHED]?.earnedAt
            ),
            AchievementStatus(
                code = AchievementCodes.PERSONAL_BEST_IMPROVED,
                title = "Personal best improved",
                howToEarn = "Beat your previous best quiz percentage in the same subject.",
                earned = AchievementCodes.PERSONAL_BEST_IMPROVED in persistedMap || earnedChecks[AchievementCodes.PERSONAL_BEST_IMPROVED] == true,
                earnedAt = persistedMap[AchievementCodes.PERSONAL_BEST_IMPROVED]?.earnedAt
            )
        )

        return OverallStatusSummary(
            overallQuizAverage = overallQuizAvg,
            weeklyReadingMinutes = totalWeeklyMins,
            plannedWeeklyMinutes = totalPlannedMins,
            quizzesCompleted = quizAttempts.size,
            streak = streak,
            subjectSummaries = subjectSummaries,
            scoreTimeline = scoreTimeline,
            strongestSubjects = strongest,
            weakestSubjects = weakest,
            nextActions = actions,
            achievements = achievements,
            newlyEarnedCodes = newlyEarned
        )
    }

    private fun buildNextActions(
        summaries: List<SubjectStatusSummary>,
        totalWeeklyMins: Double,
        totalPlannedMins: Double
    ): List<NextActionRecommendation> {
        val actions = mutableListOf<NextActionRecommendation>()
        val activeFirst = summaries.sortedWith(
            compareByDescending<SubjectStatusSummary> { it.isActive }
                .thenBy { it.subject.order }
        )

        // Rule 1: Average more than 15 points below goal -> read notes for most missed topic, then retake quiz.
        val belowGoal = activeFirst.firstOrNull { it.gapToGoal != null && it.gapToGoal < -15.0 }
        if (belowGoal != null) {
            val topTopic = belowGoal.mostMissedTopics.firstOrNull()?.topic
            val avgInt = belowGoal.quizAverage?.roundToInt() ?: 0
            val goalInt = belowGoal.goalScore ?: 0
            val ptsBelow = (goalInt - avgInt).coerceAtLeast(1)
            actions.add(
                NextActionRecommendation(
                    id = "gap_${belowGoal.subject.id}",
                    subjectId = belowGoal.subject.id,
                    subjectName = belowGoal.subject.name,
                    activityType = StudyActivityTypes.NOTES,
                    title = if (topTopic != null) {
                        "Review \"$topTopic\" in ${belowGoal.subject.name}"
                    } else {
                        "Read short notes in ${belowGoal.subject.name}"
                    },
                    reason = "Because your average ($avgInt%) is $ptsBelow points below your goal ($goalInt%). Read the notes, then retake the quiz.",
                    buttonLabel = "Open notes",
                    severity = ActionSeverity.ATTENTION
                )
            )
        }

        // Rule 2: Fewer than 3 quiz attempts -> take a quiz to measure your level.
        val needsQuiz = activeFirst.firstOrNull { it.quizCount < 3 }
        if (needsQuiz != null && actions.size < 3) {
            actions.add(
                NextActionRecommendation(
                    id = "quiz_${needsQuiz.subject.id}",
                    subjectId = needsQuiz.subject.id,
                    subjectName = needsQuiz.subject.name,
                    activityType = StudyActivityTypes.QUIZ,
                    title = "Take a quiz in ${needsQuiz.subject.name}",
                    reason = "Because you have ${needsQuiz.quizCount} of 3 quiz attempts needed to measure your real level accurately.",
                    buttonLabel = "Start quiz",
                    severity = ActionSeverity.INFO
                )
            )
        }

        // Rule 3: Study time under half of the plan this week -> schedule a 25 minute session.
        if (totalPlannedMins > 0.0 && totalWeeklyMins < totalPlannedMins * 0.5 && actions.size < 3) {
            val targetSubj = activeFirst.firstOrNull { it.plannedWeeklyMinutes > 0.0 } ?: activeFirst.firstOrNull()
            if (targetSubj != null) {
                actions.add(
                    NextActionRecommendation(
                        id = "reading_${targetSubj.subject.id}",
                        subjectId = targetSubj.subject.id,
                        subjectName = targetSubj.subject.name,
                        activityType = StudyActivityTypes.READING,
                        title = "Try a 25-minute reading session",
                        reason = "Because you have read ${totalWeeklyMins.roundToInt()} min of your ${totalPlannedMins.roundToInt()} min weekly plan (under half).",
                        buttonLabel = "Open timer",
                        severity = ActionSeverity.ENCOURAGE
                    )
                )
            }
        }

        // Rule 4: Subject not studied for 7 days -> review it.
        val stale = activeFirst.firstOrNull {
            it.isActive && it.daysSinceLastStudied != null && it.daysSinceLastStudied >= 7 &&
                actions.none { a -> a.subjectId == it.subject.id }
        }
        if (stale != null && actions.size < 3) {
            actions.add(
                NextActionRecommendation(
                    id = "stale_${stale.subject.id}",
                    subjectId = stale.subject.id,
                    subjectName = stale.subject.name,
                    activityType = StudyActivityTypes.OVERVIEW,
                    title = "Check in on ${stale.subject.name}",
                    reason = "Because you have not studied this subject for ${stale.daysSinceLastStudied} days. A short review keeps it fresh.",
                    buttonLabel = "Review subject",
                    severity = ActionSeverity.ATTENTION
                )
            )
        }

        return actions.take(3)
    }
}
