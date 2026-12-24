package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val name: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = ROLE_STUDENT,
    val grade: Long = DEFAULT_GRADE,
    val consentVersion: String? = null,
    val consentAcceptedAt: Timestamp? = null,
    val onboardingComplete: Boolean = false,
    val onboardingStep: Long = 1L,
    val onboardingSubjectIndex: Long = 0L,
    val currentStatusNote: String? = null,
    val activeSubjectIds: List<String> = emptyList(),
    val additionalNote: String? = null,
    val lastStudiedSubjectId: String? = null,
    val lastStudiedActivity: String? = null,
    val lastStudiedAt: Timestamp? = null,
    val rankRecordId: String? = null,
    val friendsEnabled: Boolean = false,
    val friendCode: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasAcceptedConsent: Boolean
        get() = !consentVersion.isNullOrBlank() && consentAcceptedAt != null

    val isEditor: Boolean
        get() = role == ROLE_EDITOR

    val isTeacher: Boolean
        get() = role == ROLE_TEACHER

    companion object {
        const val ROLE_STUDENT = "student"
        const val ROLE_EDITOR = "editor"
        const val ROLE_TEACHER = "teacher"
        const val DEFAULT_GRADE = 10L
        const val TOTAL_ONBOARDING_STEPS = 6
    }
}

@Keep
@IgnoreExtraProperties
data class StudentSubject(
    @DocumentId val id: String = "",
    val subjectName: String? = null,
    val rating: Long? = null,
    val lastYearScore: Long? = null,
    val lastYearNotTaken: Boolean = false,
    val goalScore: Long? = null,
    val targetScore: Long? = null,
    val studyHoursPerWeek: Double? = null,
    val notesCount: Long? = null,
    val progressPercent: Long? = null,
    val quizAverage: Double? = null,
    val quizAttemptsCount: Long? = null,
    val quizScoreSum: Double? = null,
    val bookmarkedNoteIds: List<String> = emptyList(),
    val readNoteIds: List<String> = emptyList(),
    val completedObjectiveIds: List<String> = emptyList(),
    val masteredFlashcardIds: List<String> = emptyList(),
    val lastExplainedTopic: String? = null,
    val lastExplainedLevel: String? = null,
    val lastActivityType: String? = null,
    val weeklyReadingMinutes: Double? = null,
    val readingWeekKey: String? = null,
    val totalReadingMinutes: Double? = null,
    val lastStudiedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveGoalScore: Int?
        get() = (goalScore ?: targetScore)?.toInt()
}

@Keep
@IgnoreExtraProperties
data class Subject(
    @DocumentId val id: String = "",
    val name: String = "",
    val icon: String = "menu_book",
    val order: Long = 0L,
    val grade: Long = UserProfile.DEFAULT_GRADE,
    val bookTitle: String = "",
    val bookUrl: String = "",
    val bookPageOffset: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Chapter(
    @DocumentId val id: String = "",
    val number: Long = 0L,
    val title: String = "",
    val firstPage: Long = 0L,
    val lastPage: Long = 0L,
    val topics: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentItem(
    @DocumentId val id: String = "",
    val subject: String = "",
    val chapter: String = "",
    val type: String = TYPE_NOTE,
    val topic: String = "",
    val pageStart: Long? = null,
    val pageEnd: Long? = null,
    val difficulty: String? = null,
    val level: String? = null,
    val title: String = "",
    val body: String = "",
    val options: List<String>? = null,
    val answerIndex: Long? = null,
    val url: String? = null,
    val source: String? = null,
    val reviewed: Boolean = false,
    val isSample: Boolean = false,
    val reviewedBy: String? = null,
    val reviewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun matchesChapterOrPages(selectedChapters: Set<String>, fromPage: Int?, toPage: Int?): Boolean {
        if (selectedChapters.isNotEmpty() && chapter !in selectedChapters) {
            return false
        }
        if (fromPage != null || toPage != null) {
            val itemStart = pageStart?.toInt() ?: return false
            val itemEnd = (pageEnd ?: pageStart)?.toInt() ?: itemStart
            val rangeStart = fromPage ?: Int.MIN_VALUE
            val rangeEnd = toPage ?: Int.MAX_VALUE
            if (itemEnd < rangeStart || itemStart > rangeEnd) return false
        }
        return true
    }

    fun pageLabel(): String? {
        val start = pageStart?.toInt() ?: return null
        val end = pageEnd?.toInt()
        return if (end == null || end <= start) "p. $start" else "p. $start–$end"
    }

    companion object {
        const val TYPE_QUESTION = "question"
        const val TYPE_NOTE = "note"
        const val TYPE_EXPLANATION = "explanation"
        const val TYPE_FLASHCARD = "flashcard"
        const val TYPE_OBJECTIVE = "objective"
        const val TYPE_TIP = "tip"
        const val TYPE_VIDEO = "video"

        val ALL_TYPES = setOf(
            TYPE_QUESTION, TYPE_NOTE, TYPE_EXPLANATION,
            TYPE_FLASHCARD, TYPE_OBJECTIVE, TYPE_TIP, TYPE_VIDEO
        )
        val ALL_DIFFICULTIES = setOf("easy", "medium", "hard")
        val ALL_LEVELS = setOf("light", "medium", "detailed")
    }
}

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val score: Long = 0L,
    val totalQuestions: Long = 0L,
    val percentage: Double = 0.0,
    val difficulty: String = "mixed",
    val topics: List<String> = emptyList(),
    val missedQuestionIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReadingSession(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val durationSeconds: Long = 0L,
    val minutes: Double = 0.0,
    val weekKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RevisionItem(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val contentId: String = "",
    val sourceType: String = ContentItem.TYPE_QUESTION,
    val topic: String = "",
    val chapter: String = "",
    val title: String = "",
    val body: String = "",
    val options: List<String>? = null,
    val answerIndex: Long? = null,
    val pageStart: Long? = null,
    val pageEnd: Long? = null,
    val consecutiveCorrect: Long = 0L,
    val due: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyEvent(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val type: String = TYPE_QUIZ,
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    companion object {
        const val TYPE_QUIZ = "quiz"
        const val TYPE_FLASHCARD_SET = "flashcard_set"
        const val TYPE_NOTE_READ = "note_read"
        const val TYPE_READING_10M = "reading_10m"
        const val TYPE_OBJECTIVES_CHAPTER = "objectives_chapter"
    }
}

@Keep
@IgnoreExtraProperties
data class AchievementRecord(
    @DocumentId val id: String = "",
    val code: String = "",
    @ServerTimestamp val earnedAt: Timestamp? = null
)

object AchievementCodes {
    const val FIRST_QUIZ = "first_quiz"
    const val FIRST_FLASHCARD_SET = "first_flashcard_set"
    const val SEVEN_ACTIVE_DAYS = "seven_active_days"
    const val CHAPTER_OBJECTIVES = "chapter_objectives"
    const val WEEKLY_GOAL_REACHED = "weekly_goal_reached"
    const val PERSONAL_BEST_IMPROVED = "personal_best_improved"
}

object StudyActivityTypes {
    const val OVERVIEW = "overview"
    const val QUIZ = "quiz"
    const val NOTES = "notes"
    const val EXPLANATION = "explanation"
    const val FLASHCARDS = "flashcards"
    const val OBJECTIVES = "objectives"
    const val READING = "reading"
    const val TIPS = "tips"
    const val REVISE = "revise"
    const val BOOK = "book"
}

/**
 * Official 13 Ethiopian Grade 10 subject definitions (names, icons, order only — no chapters).
 */
object SubjectCatalog {
    val officialSubjects: List<Subject> = listOf(
        Subject(id = "afaan_oromoo", name = "Afaan Oromoo", icon = "translate", order = 1L),
        Subject(id = "english", name = "English", icon = "menu_book", order = 2L),
        Subject(id = "amharic", name = "Amharic", icon = "forum", order = 3L),
        Subject(id = "mathematics", name = "Mathematics", icon = "functions", order = 4L),
        Subject(id = "physics", name = "Physics", icon = "bolt", order = 5L),
        Subject(id = "chemistry", name = "Chemistry", icon = "science", order = 6L),
        Subject(id = "biology", name = "Biology", icon = "biotech", order = 7L),
        Subject(id = "geography", name = "Geography", icon = "public", order = 8L),
        Subject(id = "history", name = "History", icon = "history_edu", order = 9L),
        Subject(id = "information_technology", name = "Information Technology", icon = "computer", order = 10L),
        Subject(id = "economics", name = "Economics", icon = "trending_up", order = 11L),
        Subject(id = "citizenship", name = "Citizenship", icon = "gavel", order = 12L),
        Subject(id = "hpe", name = "HPE", icon = "directions_run", order = 13L)
    )

    fun resolveSubjectId(rawNameOrId: String): String? {
        val cleaned = rawNameOrId.trim().lowercase()
        return officialSubjects.firstOrNull {
            it.id == cleaned || it.name.lowercase() == cleaned
        }?.id
    }
}

data class SubjectStrengthSummary(
    val strongest: List<Subject>,
    val weakest: List<Subject>
)

fun computeStrengthSummary(
    subjects: List<Subject>,
    assessments: Map<String, StudentSubject>
): SubjectStrengthSummary {
    val ranked = subjects.sortedWith(
        compareByDescending<Subject> { subject ->
            assessments[subject.id]?.rating ?: 3L
        }.thenByDescending { subject ->
            val record = assessments[subject.id]
            if (record != null && !record.lastYearNotTaken && record.lastYearScore != null) {
                record.lastYearScore
            } else {
                50L
            }
        }.thenByDescending { subject ->
            assessments[subject.id]?.goalScore ?: 0L
        }.thenBy { subject -> subject.order }
    )
    val strongest = ranked.take(2)
    val strongestIds = strongest.map { it.id }.toSet()
    val weakest = ranked.asReversed().filter { it.id !in strongestIds }.take(2)
    return SubjectStrengthSummary(strongest = strongest, weakest = weakest)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class RankingRecord(
    @DocumentId val id: String = "",
    val overallScore: Double = 0.0,
    val subjectBest: Map<String, Double> = emptyMap(),
    val subjectCount: Long = 0L,
    val grade: Long = UserProfile.DEFAULT_GRADE,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val users: List<String> = emptyList(),
    val requesterUid: String = "",
    val receiverUid: String = "",
    val status: String = STATUS_PENDING,
    val targetCode: String = "",
    val blockedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherUserId(myUid: String): String =
        users.firstOrNull { it != myUid } ?: if (requesterUid == myUid) receiverUid else requesterUid

    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_ACCEPTED = "accepted"
        const val STATUS_BLOCKED = "blocked"

        fun pairIdFor(uidA: String, uidB: String): String =
            if (uidA < uidB) "${uidA}_$uidB" else "${uidB}_$uidA"

        fun sortedUsers(uidA: String, uidB: String): List<String> =
            if (uidA < uidB) listOf(uidA, uidB) else listOf(uidB, uidA)
    }
}

@Keep
@IgnoreExtraProperties
data class FriendProfile(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val overallScore: Double? = null,
    val overallRank: Long? = null,
    val overallTotal: Long? = null,
    val subjectBest: Map<String, Double> = emptyMap(),
    val friendsEnabled: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ClassCodePreview(
    @DocumentId val joinCode: String = "",
    val classId: String = "",
    val className: String = "",
    val teacherName: String = "",
    val teacherIds: List<String> = emptyList(),
    val grade: Long = UserProfile.DEFAULT_GRADE
)

@Keep
@IgnoreExtraProperties
data class ClassMembership(
    @DocumentId val id: String = "",
    val classId: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val grade: Long = UserProfile.DEFAULT_GRADE,
    val className: String = "",
    val teacherName: String = "",
    val teacherIds: List<String> = emptyList(),
    val joinCode: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null
) {
    companion object {
        fun membershipIdFor(classId: String, studentUid: String): String = "${classId}_$studentUid"
    }
}

@Keep
@IgnoreExtraProperties
data class TeacherSummary(
    @DocumentId val studentUid: String = "",
    val name: String = "",
    val grade: Long = UserProfile.DEFAULT_GRADE,
    val activeSubjectIds: List<String> = emptyList(),
    val teacherIds: List<String> = emptyList(),
    val classIds: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookAnnotation(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val type: String = TYPE_HIGHLIGHT,
    val pageNumber: Long = 1L,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val width: Double = 0.0,
    val height: Double = 0.0,
    val color: String = COLOR_YELLOW,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isHighlight: Boolean get() = type == TYPE_HIGHLIGHT
    val isComment: Boolean get() = type == TYPE_COMMENT

    companion object {
        const val TYPE_HIGHLIGHT = "highlight"
        const val TYPE_COMMENT = "comment"
        const val COLOR_YELLOW = "yellow"
        const val COLOR_GREEN = "green"
        const val COLOR_BLUE = "blue"
        const val MAX_COMMENT_LENGTH = 1000
        const val MAX_PAGE_NUMBER = 5000L

        val ALL_TYPES = listOf(TYPE_HIGHLIGHT, TYPE_COMMENT)
        val ALL_COLORS = listOf(COLOR_YELLOW, COLOR_GREEN, COLOR_BLUE)
    }
}

