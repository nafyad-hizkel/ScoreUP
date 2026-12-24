package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class ClassRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing classes.")
    }

    fun observeMyMemberships(userId: String): Flow<List<ClassMembership>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch while observing class memberships." }
        val path = "classMemberships"
        emitAll(
            db.collection(path)
                .whereEqualTo("studentUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ClassMembership::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.className.lowercase(Locale.ROOT) }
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

    suspend fun lookupClassByCode(rawCode: String): Result<ClassCodePreview?> {
        val code = rawCode.trim().uppercase(Locale.ROOT)
        if (!CODE_REGEX.matches(code)) {
            return Result.failure(IllegalArgumentException("INVALID_CODE"))
        }
        val path = "classCodes/$code"
        return try {
            requireUserId()
            val doc = db.collection("classCodes").document(code).get(Source.SERVER).await()
            if (!doc.exists()) {
                Result.success(null)
            } else {
                val preview = doc.toObject(ClassCodePreview::class.java)?.copy(joinCode = code)
                Result.success(preview)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinClass(
        preview: ClassCodePreview,
        profile: UserProfile,
        existingMemberships: List<ClassMembership>
    ): Result<Unit> {
        var path = "classMemberships"
        return try {
            val uid = requireUserId()
            val membershipId = ClassMembership.membershipIdFor(preview.classId, uid)
            path = "classMemberships/$membershipId"
            if (existingMemberships.any { it.classId == preview.classId }) {
                return Result.failure(IllegalStateException("ALREADY_JOINED"))
            }

            val safeName = profile.name.trim().ifBlank { "Student" }.take(120)
            val safeGrade = profile.grade.coerceIn(1L, 12L)
            val allTeacherIds = (existingMemberships.flatMap { it.teacherIds } + preview.teacherIds)
                .distinct()
                .take(30)
            val allClassIds = (existingMemberships.map { it.classId } + preview.classId)
                .distinct()
                .take(20)

            val batch = db.batch()
            batch.set(
                db.collection("classMemberships").document(membershipId),
                mapOf(
                    "classId" to preview.classId,
                    "studentUid" to uid,
                    "studentName" to safeName,
                    "grade" to safeGrade,
                    "className" to preview.className.take(100),
                    "teacherName" to preview.teacherName.take(100),
                    "teacherIds" to preview.teacherIds,
                    "joinCode" to preview.joinCode,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("teacherSummaries").document(uid),
                buildTeacherSummaryPayload(
                    uid = uid,
                    name = safeName,
                    grade = safeGrade,
                    activeSubjectIds = profile.activeSubjectIds,
                    teacherIds = allTeacherIds,
                    classIds = allClassIds
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveClass(
        membership: ClassMembership,
        profile: UserProfile,
        allMemberships: List<ClassMembership>
    ): Result<Unit> {
        val path = "classMemberships/${membership.id}"
        return try {
            val uid = requireUserId()
            val remaining = allMemberships.filter { it.id != membership.id && it.classId != membership.classId }
            val batch = db.batch()
            batch.delete(db.collection("classMemberships").document(membership.id))
            val summaryRef = db.collection("teacherSummaries").document(uid)
            if (remaining.isEmpty()) {
                batch.delete(summaryRef)
            } else {
                batch.set(
                    summaryRef,
                    buildTeacherSummaryPayload(
                        uid = uid,
                        name = profile.name.trim().ifBlank { "Student" }.take(120),
                        grade = profile.grade.coerceIn(1L, 12L),
                        activeSubjectIds = profile.activeSubjectIds,
                        teacherIds = remaining.flatMap { it.teacherIds }.distinct().take(30),
                        classIds = remaining.map { it.classId }.distinct().take(20)
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncTeacherSummary(
        profile: UserProfile,
        memberships: List<ClassMembership>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "teacherSummaries/$uid"
        return try {
            val summaryRef = db.collection("teacherSummaries").document(uid)
            if (memberships.isEmpty()) {
                return Result.success(Unit)
            }
            summaryRef.set(
                buildTeacherSummaryPayload(
                    uid = uid,
                    name = profile.name.trim().ifBlank { "Student" }.take(120),
                    grade = profile.grade.coerceIn(1L, 12L),
                    activeSubjectIds = profile.activeSubjectIds,
                    teacherIds = memberships.flatMap { it.teacherIds }.distinct().take(30),
                    classIds = memberships.map { it.classId }.distinct().take(20)
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun buildTeacherSummaryPayload(
        uid: String,
        name: String,
        grade: Long,
        activeSubjectIds: List<String>,
        teacherIds: List<String>,
        classIds: List<String>
    ): Map<String, Any> = mapOf(
        "studentUid" to uid,
        "name" to name,
        "grade" to grade,
        "activeSubjectIds" to activeSubjectIds.distinct().take(20),
        "teacherIds" to teacherIds,
        "classIds" to classIds,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        val CODE_REGEX = Regex("^[A-Z0-9]{8}$")
    }
}
