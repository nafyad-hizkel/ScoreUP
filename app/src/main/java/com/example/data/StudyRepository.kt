package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.Locale

data class EnglishLoadSummary(
    val added: Int,
    val removedSamples: Int
)

class StudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    /**
     * Students must query only reviewed == true items so Firestore security rules allow the read.
     * Editors may read both pending and reviewed items.
     */
    fun observeSubjectContent(subjectId: String, includeUnreviewed: Boolean): Flow<List<ContentItem>> = flow {
        val uid = requireUserId()
        val path = "subjects/$subjectId/content"
        val collectionRef = db.collection("subjects").document(subjectId).collection("content")
        val query = if (includeUnreviewed) {
            collectionRef
        } else {
            collectionRef.whereEqualTo("reviewed", true)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ContentItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.chapter }, { it.pageStart ?: 0L }, { it.type }, { it.title }))
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChapters(subjectId: String): Flow<List<Chapter>> = flow {
        val uid = requireUserId()
        val path = "subjects/$subjectId/chapters"
        emitAll(
            db.collection("subjects").document(subjectId).collection("chapters")
                .orderBy("number", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Chapter::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.number }, { it.firstPage }))
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeQuizAttempts(userId: String): Flow<List<QuizAttempt>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/quizAttempts"
        emitAll(
            db.collection("users").document(uid).collection("quizAttempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        QuizAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRevisionItems(userId: String): Flow<List<RevisionItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/revisionItems"
        emitAll(
            db.collection("users").document(uid).collection("revisionItems")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RevisionItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeReadingSessions(userId: String): Flow<List<ReadingSession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/readingSessions"
        emitAll(
            db.collection("users").document(uid).collection("readingSessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReadingSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeStudyEvents(userId: String): Flow<List<StudyEvent>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/studyEvents"
        emitAll(
            db.collection("users").document(uid).collection("studyEvents")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAchievements(userId: String): Flow<List<AchievementRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/achievements"
        emitAll(
            db.collection("users").document(uid).collection("achievements")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AchievementRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordStudyEvent(
        subjectId: String,
        eventType: String
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "users/${auth.currentUser?.uid}/studyEvents") {
        val uid = requireUserId()
        val evRef = db.collection("users").document(uid).collection("studyEvents").document()
        evRef.set(
            mapOf(
                "subjectId" to subjectId.take(80),
                "type" to eventType,
                "dateKey" to StatusAnalytics.formatDateKey(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun persistEarnedAchievements(
        codes: List<String>
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "users/${auth.currentUser?.uid}/achievements") {
        val uid = requireUserId()
        if (codes.isEmpty()) return@runCatchingFirestore
        val colRef = db.collection("users").document(uid).collection("achievements")
        for (code in codes.distinct()) {
            val docRef = colRef.document(code)
            try {
                // Create-only: never overwrite existing earnedAt timestamp!
                val existing = docRef.get().await()
                if (!existing.exists()) {
                    docRef.set(
                        mapOf(
                            "code" to code,
                            "earnedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Ignore if already exists or offline conflict; will sync when online.
            }
        }
    }

    suspend fun setSubjectActive(
        subjectId: String,
        active: Boolean,
        currentActiveIds: List<String>
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "users/${auth.currentUser?.uid}") {
        val uid = requireUserId()
        val updated = if (active) {
            (currentActiveIds + subjectId).distinct().take(20)
        } else {
            currentActiveIds.filterNot { it == subjectId }
        }
        db.collection("users").document(uid).update(
            mapOf(
                "activeSubjectIds" to updated,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun markLastStudied(
        subjectId: String,
        subjectName: String,
        activityType: String,
        docExists: Boolean
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "users/${auth.currentUser?.uid}") {
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        val subjRef = userRef.collection("subjects").document(subjectId)
        val batch = db.batch()
        batch.update(
            userRef,
            mapOf(
                "lastStudiedSubjectId" to subjectId,
                "lastStudiedActivity" to activityType,
                "lastStudiedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (docExists) {
            batch.update(
                subjRef,
                mapOf(
                    "lastActivityType" to activityType,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                subjRef,
                mapOf(
                    "subjectName" to subjectName.take(80),
                    "lastActivityType" to activityType,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    suspend fun saveQuizAttempt(
        subjectId: String,
        subjectName: String,
        score: Int,
        totalQuestions: Int,
        difficulty: String,
        topics: List<String>,
        missedQuestions: List<ContentItem>,
        existingSubject: StudentSubject?,
        existingRevisionMap: Map<String, RevisionItem>
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "users/${auth.currentUser?.uid}/quizAttempts") {
        val uid = requireUserId()
        require(totalQuestions > 0 && score in 0..totalQuestions)
        val pct = (score.toDouble() / totalQuestions.toDouble()) * 100.0
        val userRef = db.collection("users").document(uid)
        val attemptRef = userRef.collection("quizAttempts").document()
        val subjRef = userRef.collection("subjects").document(subjectId)

        val prevCount = (existingSubject?.quizAttemptsCount ?: 0L).toInt()
        val prevSum = existingSubject?.quizScoreSum ?: 0.0
        val newCount = prevCount + 1
        val newSum = prevSum + pct
        val newAvg = (newSum / newCount).coerceIn(0.0, 100.0)

        val batch = db.batch()
        batch.set(
            attemptRef,
            mapOf(
                "subjectId" to subjectId,
                "score" to score.toLong(),
                "totalQuestions" to totalQuestions.toLong(),
                "percentage" to pct,
                "difficulty" to difficulty,
                "topics" to topics.distinct().take(100),
                "missedQuestionIds" to missedQuestions.map { it.id }.distinct().take(200),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )

        if (existingSubject != null) {
            batch.update(
                subjRef,
                mapOf(
                    "quizAverage" to newAvg,
                    "quizAttemptsCount" to newCount.toLong(),
                    "quizScoreSum" to newSum,
                    "progressPercent" to newAvg.toLong().coerceIn(0L, 100L),
                    "lastActivityType" to StudyActivityTypes.QUIZ,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                subjRef,
                mapOf(
                    "subjectName" to subjectName.take(80),
                    "quizAverage" to newAvg,
                    "quizAttemptsCount" to newCount.toLong(),
                    "quizScoreSum" to newSum,
                    "progressPercent" to newAvg.toLong().coerceIn(0L, 100L),
                    "lastActivityType" to StudyActivityTypes.QUIZ,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        batch.update(
            userRef,
            mapOf(
                "lastStudiedSubjectId" to subjectId,
                "lastStudiedActivity" to StudyActivityTypes.QUIZ,
                "lastStudiedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        for (question in missedQuestions.take(50)) {
            val revDocId = revisionDocId(subjectId, question.id)
            val revRef = userRef.collection("revisionItems").document(revDocId)
            val existingRev = existingRevisionMap[revDocId]
            if (existingRev != null) {
                val updates = buildRevisionUpdateMap(question, consecutiveCorrect = 0L, due = true)
                batch.update(revRef, updates)
            } else {
                batch.set(revRef, buildRevisionCreateMap(subjectId, question, consecutiveCorrect = 0L, due = true))
            }
        }
        val evRef = userRef.collection("studyEvents").document()
        batch.set(
            evRef,
            mapOf(
                "subjectId" to subjectId.take(80),
                "type" to StudyEvent.TYPE_QUIZ,
                "dateKey" to StatusAnalytics.formatDateKey(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun saveNoteLists(
        subjectId: String,
        subjectName: String,
        bookmarkedIds: List<String>,
        readIds: List<String>,
        docExists: Boolean
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "users/${auth.currentUser?.uid}/subjects/$subjectId") {
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        val subjRef = userRef.collection("subjects").document(subjectId)
        val cleanBookmarks = bookmarkedIds.distinct().take(500)
        val cleanRead = readIds.distinct().take(500)
        if (docExists) {
            subjRef.update(
                mapOf(
                    "bookmarkedNoteIds" to cleanBookmarks,
                    "readNoteIds" to cleanRead,
                    "lastActivityType" to StudyActivityTypes.NOTES,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            subjRef.set(
                mapOf(
                    "subjectName" to subjectName.take(80),
                    "bookmarkedNoteIds" to cleanBookmarks,
                    "readNoteIds" to cleanRead,
                    "lastActivityType" to StudyActivityTypes.NOTES,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun saveLastExplained(
        subjectId: String,
        subjectName: String,
        topic: String,
        level: String,
        docExists: Boolean
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "users/${auth.currentUser?.uid}/subjects/$subjectId") {
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        val subjRef = userRef.collection("subjects").document(subjectId)
        val batch = db.batch()
        if (docExists) {
            batch.update(
                subjRef,
                mapOf(
                    "lastExplainedTopic" to topic.take(160),
                    "lastExplainedLevel" to level,
                    "lastActivityType" to StudyActivityTypes.EXPLANATION,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                subjRef,
                mapOf(
                    "subjectName" to subjectName.take(80),
                    "lastExplainedTopic" to topic.take(160),
                    "lastExplainedLevel" to level,
                    "lastActivityType" to StudyActivityTypes.EXPLANATION,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.update(
            userRef,
            mapOf(
                "lastStudiedSubjectId" to subjectId,
                "lastStudiedActivity" to StudyActivityTypes.EXPLANATION,
                "lastStudiedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun saveObjectives(
        subjectId: String,
        subjectName: String,
        completedIds: List<String>,
        docExists: Boolean
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "users/${auth.currentUser?.uid}/subjects/$subjectId") {
        val uid = requireUserId()
        val subjRef = db.collection("users").document(uid).collection("subjects").document(subjectId)
        val clean = completedIds.distinct().take(500)
        if (docExists) {
            subjRef.update(
                mapOf(
                    "completedObjectiveIds" to clean,
                    "lastActivityType" to StudyActivityTypes.OBJECTIVES,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            subjRef.set(
                mapOf(
                    "subjectName" to subjectName.take(80),
                    "completedObjectiveIds" to clean,
                    "lastActivityType" to StudyActivityTypes.OBJECTIVES,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun recordFlashcardResponse(
        subjectId: String,
        subjectName: String,
        card: ContentItem,
        knewIt: Boolean,
        existingSubject: StudentSubject?,
        existingRevisionMap: Map<String, RevisionItem>
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "users/${auth.currentUser?.uid}/revisionItems") {
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        val subjRef = userRef.collection("subjects").document(subjectId)
        val revDocId = revisionDocId(subjectId, card.id)
        val revRef = userRef.collection("revisionItems").document(revDocId)
        val existingRev = existingRevisionMap[revDocId]

        val mastered = existingSubject?.masteredFlashcardIds.orEmpty().toMutableSet()
        if (knewIt) mastered.add(card.id) else mastered.remove(card.id)

        val batch = db.batch()
        if (existingSubject != null) {
            batch.update(
                subjRef,
                mapOf(
                    "masteredFlashcardIds" to mastered.toList().take(500),
                    "lastActivityType" to StudyActivityTypes.FLASHCARDS,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                subjRef,
                mapOf(
                    "subjectName" to subjectName.take(80),
                    "masteredFlashcardIds" to mastered.toList().take(500),
                    "lastActivityType" to StudyActivityTypes.FLASHCARDS,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        if (!knewIt) {
            if (existingRev != null) {
                batch.update(revRef, buildRevisionUpdateMap(card, consecutiveCorrect = 0L, due = true))
            } else {
                batch.set(revRef, buildRevisionCreateMap(subjectId, card, consecutiveCorrect = 0L, due = true))
            }
        } else if (existingRev != null && existingRev.due) {
            val newStreak = existingRev.consecutiveCorrect + 1L
            val stillDue = newStreak < 2L
            batch.update(revRef, buildRevisionUpdateMap(card, consecutiveCorrect = newStreak, due = stillDue))
        }
        batch.commit().await()
    }

    suspend fun answerRevisionItem(
        item: RevisionItem,
        correct: Boolean
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "users/${auth.currentUser?.uid}/revisionItems/${item.id}") {
        val uid = requireUserId()
        val revRef = db.collection("users").document(uid).collection("revisionItems").document(item.id)
        val newStreak = if (correct) item.consecutiveCorrect + 1L else 0L
        val stillDue = newStreak < 2L
        revRef.update(
            mapOf(
                "consecutiveCorrect" to newStreak,
                "due" to stillDue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun saveReadingSession(
        subjectId: String,
        subjectName: String,
        durationSeconds: Long,
        existingSubject: StudentSubject?
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "users/${auth.currentUser?.uid}/readingSessions") {
        val uid = requireUserId()
        if (durationSeconds < 1L) return@runCatchingFirestore
        val minutes = durationSeconds.toDouble() / 60.0
        val weekKey = currentWeekKey()
        val userRef = db.collection("users").document(uid)
        val sessionRef = userRef.collection("readingSessions").document()
        val subjRef = userRef.collection("subjects").document(subjectId)

        val prevWeekly = if (existingSubject?.readingWeekKey == weekKey) {
            existingSubject.weeklyReadingMinutes ?: 0.0
        } else {
            0.0
        }
        val prevTotal = existingSubject?.totalReadingMinutes ?: 0.0

        val batch = db.batch()
        batch.set(
            sessionRef,
            mapOf(
                "subjectId" to subjectId,
                "durationSeconds" to durationSeconds,
                "minutes" to minutes,
                "weekKey" to weekKey,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        if (existingSubject != null) {
            batch.update(
                subjRef,
                mapOf(
                    "weeklyReadingMinutes" to (prevWeekly + minutes).coerceAtMost(10080.0),
                    "readingWeekKey" to weekKey,
                    "totalReadingMinutes" to (prevTotal + minutes).coerceAtMost(1000000.0),
                    "lastActivityType" to StudyActivityTypes.READING,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                subjRef,
                mapOf(
                    "subjectName" to subjectName.take(80),
                    "weeklyReadingMinutes" to minutes.coerceAtMost(10080.0),
                    "readingWeekKey" to weekKey,
                    "totalReadingMinutes" to minutes.coerceAtMost(1000000.0),
                    "lastActivityType" to StudyActivityTypes.READING,
                    "lastStudiedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.update(
            userRef,
            mapOf(
                "lastStudiedSubjectId" to subjectId,
                "lastStudiedActivity" to StudyActivityTypes.READING,
                "lastStudiedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (durationSeconds >= 600L) {
            val evRef = userRef.collection("studyEvents").document()
            batch.set(
                evRef,
                mapOf(
                    "subjectId" to subjectId.take(80),
                    "type" to StudyEvent.TYPE_READING_10M,
                    "dateKey" to StatusAnalytics.formatDateKey(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    // --- EDITOR-ONLY CONTENT MANAGEMENT ---

    suspend fun importContentItems(
        subjectId: String,
        items: List<ContentItem>
    ): Result<Int> = runCatchingFirestore(OperationType.WRITE, "subjects/$subjectId/content") {
        requireUserId()
        val colRef = db.collection("subjects").document(subjectId).collection("content")
        val chunks = items.chunked(400)
        var written = 0
        for (chunk in chunks) {
            val batch = db.batch()
            for (item in chunk) {
                val docRef = colRef.document()
                val payload = linkedMapOf<String, Any?>(
                    "subject" to item.subject,
                    "chapter" to item.chapter,
                    "type" to item.type,
                    "topic" to item.topic,
                    "pageStart" to item.pageStart,
                    "pageEnd" to item.pageEnd,
                    "difficulty" to item.difficulty,
                    "level" to item.level,
                    "title" to item.title.takeIf { it.isNotEmpty() },
                    "body" to item.body.takeIf { it.isNotEmpty() },
                    "options" to item.options,
                    "answerIndex" to item.answerIndex,
                    "url" to item.url,
                    "source" to item.source,
                    "reviewed" to false,
                    "isSample" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                batch.set(docRef, payload)
                written++
            }
            batch.commit().await()
        }
        written
    }

    suspend fun setContentReviewed(
        subjectId: String,
        contentId: String,
        reviewed: Boolean
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "subjects/$subjectId/content/$contentId") {
        val uid = requireUserId()
        val docRef = db.collection("subjects").document(subjectId).collection("content").document(contentId)
        val updates = linkedMapOf<String, Any>(
            "reviewed" to reviewed,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (reviewed) {
            updates["reviewedBy"] = uid
            updates["reviewedAt"] = FieldValue.serverTimestamp()
        } else {
            updates["reviewedBy"] = FieldValue.delete()
            updates["reviewedAt"] = FieldValue.delete()
        }
        docRef.update(updates).await()
    }

    suspend fun markAllPendingReviewed(
        subjectId: String,
        pendingIds: List<String>
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "subjects/$subjectId/content") {
        val uid = requireUserId()
        val colRef = db.collection("subjects").document(subjectId).collection("content")
        for (chunk in pendingIds.chunked(400)) {
            val batch = db.batch()
            for (id in chunk) {
                batch.set(
                    colRef.document(id),
                    mapOf(
                        "reviewed" to true,
                        "reviewedBy" to uid,
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
            }
            batch.commit().await()
        }
    }

    suspend fun deleteContentItem(
        subjectId: String,
        contentId: String
    ): Result<Unit> = runCatchingFirestore(OperationType.DELETE, "subjects/$subjectId/content/$contentId") {
        requireUserId()
        db.collection("subjects").document(subjectId).collection("content").document(contentId).delete().await()
    }

    suspend fun saveChapter(
        subjectId: String,
        chapterId: String,
        number: Long,
        title: String,
        firstPage: Long,
        lastPage: Long,
        topics: List<String>
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "subjects/$subjectId/chapters/$chapterId") {
        requireUserId()
        require(chapterId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "Invalid chapter ID." }
        require(number in 1L..100L) { "Chapter number must be 1..100." }
        val cleanTitle = title.trim()
        require(cleanTitle.length in 1..200) { "Chapter title must be 1..200 characters." }
        require(firstPage in 1L..2000L && lastPage in firstPage..2000L) { "Invalid printed page range." }
        val cleanTopics = topics.map { it.trim() }.filter { it.isNotEmpty() }.take(100)
        require(cleanTopics.isNotEmpty()) { "At least one topic is required." }

        val payload = mapOf(
            "number" to number,
            "title" to cleanTitle,
            "firstPage" to firstPage,
            "lastPage" to lastPage,
            "topics" to cleanTopics,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("subjects").document(subjectId)
            .collection("chapters").document(chapterId)
            .set(payload)
            .await()
    }

    suspend fun deleteChapter(
        subjectId: String,
        chapterId: String
    ): Result<Unit> = runCatchingFirestore(OperationType.DELETE, "subjects/$subjectId/chapters/$chapterId") {
        requireUserId()
        db.collection("subjects").document(subjectId)
            .collection("chapters").document(chapterId)
            .delete()
            .await()
    }

    suspend fun saveSubjectBook(
        subject: Subject,
        bookTitle: String,
        bookUrl: String,
        bookPageOffset: Long
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "subjects/${subject.id}") {
        requireUserId()
        val cleanTitle = bookTitle.trim().take(200)
        val cleanUrl = bookUrl.trim()
        require(cleanUrl.length <= 1000) { "Book link is too long (max 1000 characters)." }
        require(cleanUrl.isEmpty() || cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true)) {
            "Book link must start with http:// or https://."
        }
        require(bookPageOffset in -500L..500L) { "Page offset must be between -500 and 500." }

        val order = subject.order.coerceIn(1L, 100L)
        val grade = subject.grade.coerceIn(1L, 12L)
        val icon = subject.icon.ifBlank { "menu_book" }.take(50)
        val name = subject.name.ifBlank { subject.id }.take(80)

        val payload = mapOf(
            "name" to name,
            "icon" to icon,
            "order" to order,
            "grade" to grade,
            "bookTitle" to cleanTitle,
            "bookUrl" to cleanUrl,
            "bookPageOffset" to bookPageOffset,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("subjects").document(subject.id)
            .set(payload, SetOptions.merge())
            .await()
    }

    /**
     * Idempotent one-time loader run from an editor account.
     * Deletes only sample chapter docs in English and adds missing ch_01..ch_10 docs.
     * Never overwrites existing chapters, never touches reviewed content, other subjects, or user records.
     */
    suspend fun loadEnglishChaptersOnce(): Result<EnglishLoadSummary> =
        runCatchingFirestore(OperationType.WRITE, "subjects/${EnglishChaptersSeed.ENGLISH_SUBJECT_ID}/chapters") {
            requireUserId()
            val chaptersRef = db.collection("subjects")
                .document(EnglishChaptersSeed.ENGLISH_SUBJECT_ID)
                .collection("chapters")
            val existingSnap = chaptersRef.get().await()

            val sampleDocsToDelete = existingSnap.documents.filter { doc ->
                doc.id.startsWith("sample", ignoreCase = true) ||
                    (doc.getString("title") ?: "").contains("sample", ignoreCase = true)
            }
            val sampleIds = sampleDocsToDelete.map { it.id }.toSet()
            val retainedIds = existingSnap.documents
                .map { it.id }
                .filterNot { it in sampleIds }
                .toSet()

            val chaptersToAdd = EnglishChaptersSeed.chapters.filterNot { it.id in retainedIds }
            if (sampleDocsToDelete.isEmpty() && chaptersToAdd.isEmpty()) {
                return@runCatchingFirestore EnglishLoadSummary(added = 0, removedSamples = 0)
            }

            val batch = db.batch()
            for (sampleDoc in sampleDocsToDelete) {
                batch.delete(sampleDoc.reference)
            }
            for (chapter in chaptersToAdd) {
                val payload = mapOf(
                    "number" to chapter.number,
                    "title" to chapter.title,
                    "firstPage" to chapter.firstPage,
                    "lastPage" to chapter.lastPage,
                    "topics" to chapter.topics,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(chaptersRef.document(chapter.id), payload)
            }
            batch.commit().await()
            EnglishLoadSummary(added = chaptersToAdd.size, removedSamples = sampleDocsToDelete.size)
        }

    private fun buildRevisionCreateMap(
        subjectId: String,
        item: ContentItem,
        consecutiveCorrect: Long,
        due: Boolean
    ): Map<String, Any> {
        return linkedMapOf<String, Any?>(
            "subjectId" to subjectId,
            "contentId" to item.id,
            "sourceType" to item.type,
            "topic" to item.topic.take(160),
            "chapter" to item.chapter.take(200),
            "title" to item.title.take(1000).ifBlank { item.topic.take(160) },
            "body" to item.body.take(12000),
            "options" to item.options,
            "answerIndex" to item.answerIndex,
            "pageStart" to item.pageStart,
            "pageEnd" to item.pageEnd,
            "consecutiveCorrect" to consecutiveCorrect,
            "due" to due,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    private fun buildRevisionUpdateMap(
        item: ContentItem,
        consecutiveCorrect: Long,
        due: Boolean
    ): Map<String, Any> {
        return linkedMapOf<String, Any?>(
            "topic" to item.topic.take(160),
            "chapter" to item.chapter.take(200),
            "title" to item.title.take(1000).ifBlank { item.topic.take(160) },
            "body" to item.body.take(12000),
            "options" to item.options,
            "answerIndex" to item.answerIndex,
            "pageStart" to item.pageStart,
            "pageEnd" to item.pageEnd,
            "consecutiveCorrect" to consecutiveCorrect,
            "due" to due,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    fun observeBookAnnotations(userId: String, subjectId: String): Flow<List<BookAnnotation>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/bookAnnotations"
        emitAll(
            db.collection("users").document(uid).collection("bookAnnotations")
                .whereEqualTo("subjectId", subjectId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BookAnnotation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<BookAnnotation> { it.pageNumber }
                            .thenBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                            .thenBy { it.id }
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addBookAnnotation(
        userId: String,
        subjectId: String,
        type: String,
        pageNumber: Long,
        x: Double,
        y: Double,
        width: Double,
        height: Double,
        color: String,
        text: String
    ): Result<String> = runCatchingFirestore(OperationType.CREATE, "users/$userId/bookAnnotations") {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val cleanType = if (type in BookAnnotation.ALL_TYPES) type else BookAnnotation.TYPE_HIGHLIGHT
        val cleanColor = if (color in BookAnnotation.ALL_COLORS) color else BookAnnotation.COLOR_YELLOW
        val cleanText = text.trim().take(BookAnnotation.MAX_COMMENT_LENGTH)
        require(cleanType != BookAnnotation.TYPE_COMMENT || cleanText.isNotEmpty()) {
            "Comment text cannot be empty."
        }
        val clampedX = BookAnnotationGeometry.clamp01(x)
        val clampedY = BookAnnotationGeometry.clamp01(y)
        val clampedW = BookAnnotationGeometry.clamp01(width).coerceAtMost(1.0 - clampedX)
        val clampedH = BookAnnotationGeometry.clamp01(height).coerceAtMost(1.0 - clampedY)
        val safePage = pageNumber.coerceIn(1L, BookAnnotation.MAX_PAGE_NUMBER)
        val docRef = db.collection("users").document(uid).collection("bookAnnotations").document()
        docRef.set(
            mapOf(
                "subjectId" to subjectId.take(80),
                "type" to cleanType,
                "pageNumber" to safePage,
                "x" to clampedX,
                "y" to clampedY,
                "width" to clampedW,
                "height" to clampedH,
                "color" to cleanColor,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        docRef.id
    }

    suspend fun updateBookAnnotationComment(
        userId: String,
        annotationId: String,
        text: String,
        color: String? = null
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "users/$userId/bookAnnotations/$annotationId") {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val cleanText = text.trim().take(BookAnnotation.MAX_COMMENT_LENGTH)
        require(cleanText.isNotEmpty()) { "Comment text cannot be empty." }
        val updates = mutableMapOf<String, Any>(
            "text" to cleanText,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (color != null && color in BookAnnotation.ALL_COLORS) {
            updates["color"] = color
        }
        db.collection("users").document(uid).collection("bookAnnotations")
            .document(annotationId)
            .update(updates)
            .await()
    }

    suspend fun deleteBookAnnotation(
        userId: String,
        annotationId: String
    ): Result<Unit> = runCatchingFirestore(OperationType.DELETE, "users/$userId/bookAnnotations/$annotationId") {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        db.collection("users").document(uid).collection("bookAnnotations")
            .document(annotationId)
            .delete()
            .await()
    }

    private inline fun <T> runCatchingFirestore(
        op: OperationType,
        path: String,
        block: () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    companion object {
        fun revisionDocId(subjectId: String, contentId: String): String {
            val sanitized = "${subjectId}__${contentId}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            return sanitized.take(120)
        }

        fun currentWeekKey(): String {
            val cal = Calendar.getInstance()
            val year = cal.get(Calendar.YEAR)
            val week = cal.get(Calendar.WEEK_OF_YEAR)
            return String.format(Locale.US, "%d-W%02d", year, week)
        }
    }
}
