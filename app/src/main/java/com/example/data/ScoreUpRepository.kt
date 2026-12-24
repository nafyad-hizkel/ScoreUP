package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

object FirestoreProvider {
    @Volatile
    private var configuredInstance: FirebaseFirestore? = null

    fun getInstance(context: Context): FirebaseFirestore {
        return configuredInstance ?: synchronized(this) {
            configuredInstance ?: run {
                val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                try {
                    db.firestoreSettings = firestoreSettings {
                        setLocalCacheSettings(
                            persistentCacheSettings {
                                setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                            }
                        )
                    }
                } catch (e: IllegalStateException) {
                    Log.w("FirestoreProvider", "Firestore settings already initialized: ${e.message}")
                }
                configuredInstance = db
                db
            }
        }
    }
}

class ScoreUpRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirestoreProvider.getInstance(context))

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch while observing profile." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeSubjects(): Flow<List<Subject>> = flow {
        val uid = requireUserId()
        val path = "subjects"
        emitAll(
            db.collection(path)
                .orderBy("order", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Subject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeStudentSubjects(userId: String): Flow<List<StudentSubject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch while observing student subjects." }
        val path = "users/$uid/subjects"
        emitAll(
            db.collection("users").document(uid).collection("subjects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudentSubject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        var docPath = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user changed before creating profile." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            val safeName = user.displayName?.trim().takeUnless { it.isNullOrBlank() }
                ?.take(120) ?: "Student"
            val safeEmail = user.email?.trim().takeUnless { it.isNullOrBlank() }
                ?.take(160) ?: ""
            require(safeEmail.length >= 3) { "Google account email is required." }
            val safePhotoUrl = user.photoUrl?.toString()?.take(1000)?.takeIf { it.isNotBlank() }

            val existing = try {
                docRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                try {
                    docRef.get(Source.CACHE).await()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
            }

            if (existing == null || !existing.exists()) {
                val payload = linkedMapOf<String, Any?>(
                    "name" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhotoUrl,
                    "role" to UserProfile.ROLE_STUDENT,
                    "grade" to UserProfile.DEFAULT_GRADE,
                    "onboardingComplete" to false,
                    "onboardingStep" to 1L,
                    "onboardingSubjectIndex" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                docRef.set(payload).await()
            } else {
                val currentName = existing.getString("name")
                val currentEmail = existing.getString("email")
                val currentPhoto = existing.getString("photoUrl")
                if (currentName != safeName || currentEmail != safeEmail || currentPhoto != safePhotoUrl) {
                    val updates = linkedMapOf<String, Any?>(
                        "name" to safeName,
                        "email" to safeEmail,
                        "photoUrl" to safePhotoUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    docRef.update(updates).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun acceptConsent(
        consentVersion: String,
        preserveOnboarding: Boolean = false,
        existingStep: Long = 1L,
        existingSubjectIndex: Long = 0L
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanVersion = consentVersion.trim()
            require(cleanVersion.isNotEmpty() && cleanVersion.length <= 32) {
                "Invalid consent version."
            }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val payload = if (preserveOnboarding) {
                mapOf(
                    "consentVersion" to cleanVersion,
                    "consentAcceptedAt" to FieldValue.serverTimestamp(),
                    "onboardingStep" to existingStep.coerceIn(1L, 6L),
                    "onboardingSubjectIndex" to existingSubjectIndex.coerceIn(0L, 12L),
                    "onboardingComplete" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "consentVersion" to cleanVersion,
                    "consentAcceptedAt" to FieldValue.serverTimestamp(),
                    "onboardingStep" to 1L,
                    "onboardingSubjectIndex" to 0L,
                    "onboardingComplete" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveOnboardingStatus(
        grade: Long,
        statusNote: String,
        nextStep: Long,
        persistStep: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(grade in 1L..12L) { "Grade must be between 1 and 12." }
            val trimmedNote = statusNote.trim().take(400)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val payload = linkedMapOf<String, Any>(
                "grade" to grade,
                "currentStatusNote" to trimmedNote,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (persistStep) {
                payload["onboardingStep"] = nextStep.coerceIn(1L, 6L)
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveActiveSubjects(
        subjectIds: List<String>,
        nextStep: Long,
        persistStep: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleaned = subjectIds.distinct().take(20)
            require(cleaned.isNotEmpty()) { "Select at least one subject." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val payload = linkedMapOf<String, Any>(
                "activeSubjectIds" to cleaned,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (persistStep) {
                payload["onboardingStep"] = nextStep.coerceIn(1L, 6L)
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSubjectAssessment(
        subjectId: String,
        subjectName: String,
        rating: Long,
        lastYearScore: Long?,
        lastYearNotTaken: Boolean,
        goalScore: Long,
        studyHoursPerWeek: Double,
        nextStep: Long,
        nextSubjectIndex: Long,
        persistProgress: Boolean,
        documentExists: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/subjects/$subjectId"
        return try {
            val uid = requireUserId()
            require(subjectId.isNotBlank()) { "Subject ID cannot be blank." }
            require(rating in 1L..5L) { "Rating must be 1 to 5." }
            require(goalScore in 0L..100L) { "Goal score must be 0 to 100." }
            require(studyHoursPerWeek in 0.0..60.0) { "Study hours must be 0 to 60." }
            if (!lastYearNotTaken) {
                require(lastYearScore != null && lastYearScore in 0L..100L) {
                    "Last year's score must be 0 to 100."
                }
            }

            val subjectRef = db.collection("users").document(uid).collection("subjects").document(subjectId)
            val userRef = db.collection("users").document(uid)
            docPath = subjectRef.path

            val batch = db.batch()
            if (documentExists) {
                val updates = linkedMapOf<String, Any>(
                    "subjectName" to subjectName.take(80),
                    "rating" to rating,
                    "lastYearNotTaken" to lastYearNotTaken,
                    "goalScore" to goalScore,
                    "targetScore" to goalScore,
                    "studyHoursPerWeek" to studyHoursPerWeek,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (lastYearNotTaken) {
                    updates["lastYearScore"] = FieldValue.delete()
                } else if (lastYearScore != null) {
                    updates["lastYearScore"] = lastYearScore
                }
                batch.update(subjectRef, updates)
            } else {
                val creates = linkedMapOf<String, Any?>(
                    "subjectName" to subjectName.take(80),
                    "rating" to rating,
                    "lastYearScore" to if (lastYearNotTaken) null else lastYearScore,
                    "lastYearNotTaken" to lastYearNotTaken,
                    "goalScore" to goalScore,
                    "targetScore" to goalScore,
                    "studyHoursPerWeek" to studyHoursPerWeek,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                batch.set(subjectRef, creates)
            }

            if (persistProgress) {
                batch.update(
                    userRef,
                    mapOf(
                        "onboardingStep" to nextStep.coerceIn(1L, 6L),
                        "onboardingSubjectIndex" to nextSubjectIndex.coerceIn(0L, 12L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveAdditionalNote(
        note: String,
        nextStep: Long,
        persistStep: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val trimmed = note.trim().take(600)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val payload = linkedMapOf<String, Any>(
                "additionalNote" to trimmed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (persistStep) {
                payload["onboardingStep"] = nextStep.coerceIn(1L, 6L)
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOnboardingStep(step: Long, subjectIndex: Long? = null): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val payload = linkedMapOf<String, Any>(
                "onboardingStep" to step.coerceIn(1L, 6L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (subjectIndex != null) {
                payload["onboardingSubjectIndex"] = subjectIndex.coerceIn(0L, 12L)
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeOnboarding(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "onboardingStep" to 6L,
                    "onboardingComplete" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun refreshSubjectsFromServer(): Result<Unit> {
        return try {
            requireUserId()
            db.collection("subjects")
                .orderBy("order", Query.Direction.ASCENDING)
                .get(Source.SERVER)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "subjects")
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(userId: String): Result<Unit> {
        var activePath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch during account deletion." }
            val userDocRef = db.collection("users").document(uid)
            val userSnapshot = userDocRef.get(Source.SERVER).await()
            val rankRecordId = userSnapshot.getString("rankRecordId")
            val friendCode = userSnapshot.getString("friendCode")

            // 1. Delete all owned subcollections
            for (subCol in listOf("subjects", "quizAttempts", "readingSessions", "revisionItems", "studyEvents", "achievements", "bookAnnotations")) {
                activePath = "users/$uid/$subCol"
                val docs = userDocRef.collection(subCol).get(Source.SERVER).await().documents
                if (docs.isNotEmpty()) {
                    for (chunk in docs.chunked(400)) {
                        val batch = db.batch()
                        chunk.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                }
            }

            // 2. Delete anonymous ranking record & unreadable ownership pointer
            if (!rankRecordId.isNullOrBlank()) {
                activePath = "rankings/$rankRecordId"
                runCatching {
                    db.collection("rankings").document(rankRecordId).delete().await()
                }
                activePath = "rankOwnership/$rankRecordId"
                runCatching {
                    db.collection("rankOwnership").document(rankRecordId).delete().await()
                }
            }

            // 3. Delete active friend code
            if (!friendCode.isNullOrBlank()) {
                activePath = "friendCodes/$friendCode"
                runCatching {
                    db.collection("friendCodes").document(friendCode).delete().await()
                }
            }

            // 4. Delete all friend links the student is permitted to remove
            //    (pending, accepted, or blocked by this user; blocks placed by another student
            //    cannot be removed client-side and should be purged by a future Cloud Function).
            activePath = "friendships"
            val friendDocs = db.collection("friendships")
                .whereArrayContains("users", uid)
                .get(Source.SERVER)
                .await()
                .documents
            val deletableLinks = friendDocs.filter { doc ->
                val status = doc.getString("status")
                val blockedBy = doc.getString("blockedBy")
                status != Friendship.STATUS_BLOCKED || blockedBy == uid
            }
            if (deletableLinks.isNotEmpty()) {
                for (chunk in deletableLinks.chunked(400)) {
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }

            // 5. Delete friend-visible minimal profile
            activePath = "friendProfiles/$uid"
            runCatching {
                db.collection("friendProfiles").document(uid).delete().await()
            }

            // 6. Delete class memberships and teacher summary (revokes all teacher access)
            activePath = "classMemberships"
            val classDocs = runCatching {
                db.collection("classMemberships")
                    .whereEqualTo("studentUid", uid)
                    .get(Source.SERVER)
                    .await()
                    .documents
            }.getOrDefault(emptyList())
            if (classDocs.isNotEmpty()) {
                for (chunk in classDocs.chunked(400)) {
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            activePath = "teacherSummaries/$uid"
            runCatching {
                db.collection("teacherSummaries").document(uid).delete().await()
            }

            // 7. Finally delete private user profile
            activePath = userDocRef.path
            userDocRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, activePath)
            Result.failure(e)
        }
    }
}
