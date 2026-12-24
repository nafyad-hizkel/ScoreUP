package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.UUID
import kotlin.math.abs

data class QualifyingScoreSummary(
    val overallScore: Double?,
    val subjectBest: Map<String, Double>,
    val qualifyingAttemptCount: Int
)

data class RankPosition(
    val position: Int,
    val total: Int,
    val score: Double,
    val subjectCount: Int
) {
    fun ordinalLabel(): String {
        val rem100 = position % 100
        val suffix = if (rem100 in 11..13) {
            "th"
        } else {
            when (position % 10) {
                1 -> "st"
                2 -> "nd"
                3 -> "rd"
                else -> "th"
            }
        }
        return "$position$suffix"
    }
}

object RankingCalculator {
    const val MIN_QUALIFYING_QUESTIONS = 10L
    const val QUALIFYING_DIFFICULTY = "mixed"

    /**
     * Computes qualifying scores strictly from saved Mixed-difficulty quizzes with >= 10 questions.
     * Takes the student's best qualifying percentage in each subject, then averages across attempted subjects.
     * Self-reported scores (lastYearScore, rating, goalScore) never count.
     */
    fun computeQualifyingScores(attempts: List<QuizAttempt>): QualifyingScoreSummary {
        val qualifying = attempts.filter {
            it.difficulty.equals(QUALIFYING_DIFFICULTY, ignoreCase = true) &&
                it.totalQuestions >= MIN_QUALIFYING_QUESTIONS
        }
        if (qualifying.isEmpty()) {
            return QualifyingScoreSummary(
                overallScore = null,
                subjectBest = emptyMap(),
                qualifyingAttemptCount = 0
            )
        }
        val subjectBest = linkedMapOf<String, Double>()
        for (attempt in qualifying) {
            val pct = attempt.percentage.coerceIn(0.0, 100.0)
            val prev = subjectBest[attempt.subjectId]
            if (prev == null || pct > prev) {
                subjectBest[attempt.subjectId] = pct
            }
        }
        val overall = if (subjectBest.isNotEmpty()) {
            subjectBest.values.average().coerceIn(0.0, 100.0)
        } else {
            null
        }
        return QualifyingScoreSummary(
            overallScore = overall,
            subjectBest = subjectBest,
            qualifyingAttemptCount = qualifying.size
        )
    }

    /**
     * Computes ONLY the caller's own position against anonymous score records.
     * Never returns any other student's score, ID, or position.
     */
    fun computeOverallPosition(
        myRankRecordId: String?,
        myScore: Double?,
        allRecords: List<RankingRecord>
    ): RankPosition? {
        if (myScore == null) return null
        val others = if (!myRankRecordId.isNullOrBlank()) {
            allRecords.filter { it.id != myRankRecordId }
        } else {
            allRecords
        }
        val higherCount = others.count { it.overallScore > myScore + 0.0001 }
        return RankPosition(
            position = higherCount + 1,
            total = others.size + 1,
            score = myScore,
            subjectCount = allRecords.firstOrNull { it.id == myRankRecordId }?.subjectCount?.toInt() ?: 0
        )
    }

    fun computeSubjectPosition(
        myRankRecordId: String?,
        subjectId: String,
        mySubjectScore: Double?,
        allRecords: List<RankingRecord>
    ): RankPosition? {
        if (mySubjectScore == null) return null
        val others = allRecords.mapNotNull { record ->
            if (!myRankRecordId.isNullOrBlank() && record.id == myRankRecordId) null
            else record.subjectBest[subjectId]
        }
        val higherCount = others.count { it > mySubjectScore + 0.0001 }
        return RankPosition(
            position = higherCount + 1,
            total = others.size + 1,
            score = mySubjectScore,
            subjectCount = 1
        )
    }

    /**
     * Generates an unambiguous 8-character random friend code (e.g., 4H7K9M2P).
     */
    fun generateFriendCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return buildString(8) {
            repeat(8) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }
    }

    fun normalizeFriendCode(raw: String): String =
        raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(8)

    fun formatFriendCodeDisplay(code: String?): String {
        val clean = normalizeFriendCode(code.orEmpty())
        return if (clean.length == 8) "${clean.substring(0, 4)}-${clean.substring(4)}" else clean
    }

    fun safeFirstDisplayName(fullName: String): String {
        val trimmed = fullName.trim()
        return trimmed.substringBefore(" ").ifBlank { trimmed }.ifBlank { "Student" }.take(60)
    }
}

sealed interface FriendRequestResult {
    data object Sent : FriendRequestResult
    data object InvalidCode : FriendRequestResult
    data object CodeNotFound : FriendRequestResult
    data object CodeDisabled : FriendRequestResult
    data object CannotAddSelf : FriendRequestResult
    data object AlreadyLinked : FriendRequestResult
    data object Blocked : FriendRequestResult
    data object Failed : FriendRequestResult
}

class RankingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing rankings.")
    }

    fun observeAnonymousRankings(): Flow<List<RankingRecord>> = flow {
        val uid = requireUserId()
        val path = "rankings"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RankingRecord::class.java,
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

    fun observeFriendships(userId: String): Flow<List<Friendship>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch while observing friendships." }
        val path = "friendships"
        emitAll(
            db.collection(path)
                .whereArrayContains("users", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Friendship::class.java,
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

    /**
     * Creates or updates the student's zero-PII anonymous ranking record (`rankings/{randomId}`).
     * Returns the rankRecordId used so UI can compute position cleanly.
     */
    suspend fun syncOwnRankingRecord(
        profile: UserProfile,
        qualifying: QualifyingScoreSummary,
        existingRecords: List<RankingRecord>
    ): Result<String?> {
        var activePath = "rankings"
        return try {
            val uid = requireUserId()
            val overall = qualifying.overallScore ?: return Result.success(profile.rankRecordId)
            if (qualifying.subjectBest.isEmpty()) return Result.success(profile.rankRecordId)

            val currentRankId = profile.rankRecordId?.takeIf { it.length >= 8 }
            val existing = currentRankId?.let { id -> existingRecords.firstOrNull { it.id == id } }

            // Skip unnecessary writes when nothing meaningful changed
            if (existing != null &&
                abs(existing.overallScore - overall) < 0.01 &&
                existing.subjectBest.size == qualifying.subjectBest.size &&
                existing.grade == profile.grade &&
                existing.subjectBest.all { (k, v) ->
                    val target = qualifying.subjectBest[k]
                    target != null && abs(target - v) < 0.01
                }
            ) {
                return Result.success(currentRankId)
            }

            val recordPayload = mapOf(
                "overallScore" to overall,
                "subjectBest" to qualifying.subjectBest,
                "subjectCount" to qualifying.subjectBest.size.toLong(),
                "grade" to profile.grade.coerceIn(1L, 12L),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (currentRankId == null) {
                val newRankId = "rk_${UUID.randomUUID().toString().replace("-", "")}"
                activePath = "rankings/$newRankId"
                val batch = db.batch()
                batch.set(
                    db.collection("rankOwnership").document(newRankId),
                    mapOf(
                        "ownerUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("rankings").document(newRankId),
                    recordPayload
                )
                batch.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "rankRecordId" to newRankId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                Result.success(newRankId)
            } else {
                activePath = "rankings/$currentRankId"
                db.collection("rankings").document(currentRankId).update(recordPayload).await()
                Result.success(currentRankId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, activePath)
            Result.failure(e)
        }
    }

    suspend fun setFriendsEnabled(
        profile: UserProfile,
        enabled: Boolean,
        qualifying: QualifyingScoreSummary,
        overallPosition: RankPosition?
    ): Result<Unit> {
        var activePath = "users/${auth.currentUser?.uid}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val friendProfileRef = db.collection("friendProfiles").document(uid)
            val batch = db.batch()

            val code = if (enabled) {
                profile.friendCode?.takeIf { it.length == 8 } ?: RankingCalculator.generateFriendCode()
            } else {
                profile.friendCode
            }

            if (enabled && !code.isNullOrBlank()) {
                activePath = "friendCodes/$code"
                batch.set(
                    db.collection("friendCodes").document(code),
                    mapOf(
                        "ownerUid" to uid,
                        "enabled" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    userRef,
                    mapOf(
                        "friendsEnabled" to true,
                        "friendCode" to code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                if (!code.isNullOrBlank()) {
                    activePath = "friendCodes/$code"
                    batch.set(
                        db.collection("friendCodes").document(code),
                        mapOf(
                            "ownerUid" to uid,
                            "enabled" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.update(
                    userRef,
                    mapOf(
                        "friendsEnabled" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val fpPayload = buildFriendProfileMap(
                displayName = RankingCalculator.safeFirstDisplayName(profile.name),
                qualifying = qualifying,
                overallPosition = overallPosition,
                enabled = enabled
            )
            batch.set(friendProfileRef, fpPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, activePath)
            Result.failure(e)
        }
    }

    suspend fun regenerateFriendCode(profile: UserProfile): Result<String> {
        var activePath = "friendCodes"
        return try {
            val uid = requireUserId()
            val oldCode = profile.friendCode
            val newCode = RankingCalculator.generateFriendCode()
            val batch = db.batch()
            if (!oldCode.isNullOrBlank()) {
                batch.delete(db.collection("friendCodes").document(oldCode))
            }
            activePath = "friendCodes/$newCode"
            batch.set(
                db.collection("friendCodes").document(newCode),
                mapOf(
                    "ownerUid" to uid,
                    "enabled" to profile.friendsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "friendCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, activePath)
            Result.failure(e)
        }
    }

    suspend fun syncFriendProfile(
        profile: UserProfile,
        qualifying: QualifyingScoreSummary,
        overallPosition: RankPosition?
    ): Result<Unit> {
        if (!profile.friendsEnabled) return Result.success(Unit)
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val ref = db.collection("friendProfiles").document(uid)
        return try {
            ref.set(
                buildFriendProfileMap(
                    displayName = RankingCalculator.safeFirstDisplayName(profile.name),
                    qualifying = qualifying,
                    overallPosition = overallPosition,
                    enabled = true
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun sendFriendRequestByCode(
        rawCode: String,
        existingFriendships: List<Friendship>
    ): FriendRequestResult {
        val code = RankingCalculator.normalizeFriendCode(rawCode)
        if (code.length != 8) return FriendRequestResult.InvalidCode

        return try {
            val uid = requireUserId()
            val codeSnap = db.collection("friendCodes").document(code).get().await()
            if (!codeSnap.exists()) return FriendRequestResult.CodeNotFound

            val targetUid = codeSnap.getString("ownerUid") ?: return FriendRequestResult.CodeNotFound
            val enabled = codeSnap.getBoolean("enabled") ?: false
            if (!enabled) return FriendRequestResult.CodeDisabled
            if (targetUid == uid) return FriendRequestResult.CannotAddSelf

            val pairId = Friendship.pairIdFor(uid, targetUid)
            val existingLocal = existingFriendships.firstOrNull { it.id == pairId }
            if (existingLocal != null) {
                return if (existingLocal.status == Friendship.STATUS_BLOCKED) {
                    FriendRequestResult.Blocked
                } else {
                    FriendRequestResult.AlreadyLinked
                }
            }

            val remotePairSnap = db.collection("friendships").document(pairId).get().await()
            if (remotePairSnap.exists()) {
                val remoteStatus = remotePairSnap.getString("status")
                return if (remoteStatus == Friendship.STATUS_BLOCKED) {
                    FriendRequestResult.Blocked
                } else {
                    FriendRequestResult.AlreadyLinked
                }
            }

            db.collection("friendships").document(pairId).set(
                mapOf(
                    "users" to Friendship.sortedUsers(uid, targetUid),
                    "requesterUid" to uid,
                    "receiverUid" to targetUid,
                    "status" to Friendship.STATUS_PENDING,
                    "targetCode" to code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            FriendRequestResult.Sent
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "friendships")
            FriendRequestResult.Failed
        }
    }

    suspend fun acceptFriendRequest(pairId: String): Result<Unit> {
        val ref = db.collection("friendships").document(pairId)
        return try {
            requireUserId()
            ref.update(
                mapOf(
                    "status" to Friendship.STATUS_ACCEPTED,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun removeFriendship(pairId: String): Result<Unit> {
        val ref = db.collection("friendships").document(pairId)
        return try {
            requireUserId()
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun blockFriend(pairId: String): Result<Unit> {
        val ref = db.collection("friendships").document(pairId)
        return try {
            val uid = requireUserId()
            ref.update(
                mapOf(
                    "status" to Friendship.STATUS_BLOCKED,
                    "blockedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun fetchFriendProfiles(friendUids: List<String>): Map<String, FriendProfile> {
        if (friendUids.isEmpty()) return emptyMap()
        val result = linkedMapOf<String, FriendProfile>()
        for (friendUid in friendUids.distinct()) {
            try {
                val snap = db.collection("friendProfiles").document(friendUid).get().await()
                if (snap.exists()) {
                    snap.toObject(
                        FriendProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.let { result[friendUid] = it }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Gracefully skip if the friend turned Friends OFF or removed/blocked access.
            }
        }
        return result
    }

    private fun buildFriendProfileMap(
        displayName: String,
        qualifying: QualifyingScoreSummary,
        overallPosition: RankPosition?,
        enabled: Boolean
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any?>(
            "displayName" to displayName.take(60),
            "overallScore" to qualifying.overallScore,
            "overallRank" to overallPosition?.position?.toLong(),
            "overallTotal" to overallPosition?.total?.toLong(),
            "subjectBest" to qualifying.subjectBest.takeIf { it.isNotEmpty() },
            "friendsEnabled" to enabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return map.filterValues { it != null } as Map<String, Any>
    }
}
