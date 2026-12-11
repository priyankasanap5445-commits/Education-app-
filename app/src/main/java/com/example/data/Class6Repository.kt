package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class Class6Repository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing Class 6 Hub.")
    }

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email == ADMIN_EMAIL
    }

    fun observeLessons(): Flow<List<Lesson>> = flow {
        val uid = requireUserId()
        val path = "lessons"
        emitAll(
            db.collection(path)
                .whereEqualTo("grade", GRADE_CLASS_6)
                .whereEqualTo("published", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Lesson::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<Lesson> { it.chapterNumber }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    fun observeProgress(userId: String): Flow<Map<String, LessonProgress>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/progress"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("progress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LessonProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associateBy { it.lessonId.ifBlank { it.id } }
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

    suspend fun syncUserProfile(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeName = displayName.trim().ifBlank { "Class 6 Learner" }.take(80)
            val role = if (isCurrentUserAdmin()) "ADMIN" else "STUDENT"
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "role" to role,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "role" to role,
                        "grade" to GRADE_CLASS_6,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createLesson(
        title: String,
        description: String,
        subject: Subject,
        chapterNumber: Long,
        mediaType: MediaType,
        mediaUrl: String,
        thumbnailUrl: String?,
        durationMinutes: Long?
    ): Result<String> {
        var docPath = "lessons"
        return try {
            val uid = requireUserId()
            check(isCurrentUserAdmin()) { "Only the Class 6 admin can upload videos or photos." }

            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanMediaUrl = mediaUrl.trim()
            val cleanThumb = thumbnailUrl?.trim()?.takeIf { it.isNotEmpty() }

            require(cleanTitle.length in 3..120) { "Title must be between 3 and 120 characters." }
            require(cleanDesc.length <= 1000) { "Notes cannot exceed 1000 characters." }
            require(chapterNumber in 1L..50L) { "Chapter number must be between 1 and 50." }
            require(cleanMediaUrl.isNotEmpty() && cleanMediaUrl.length <= 900_000) {
                "Media content is required and must fit within the 900 KB cloud document limit."
            }
            if (cleanThumb != null) {
                require(cleanThumb.length <= 400_000) { "Thumbnail exceeds 400 KB limit." }
            }
            if (durationMinutes != null) {
                require(durationMinutes in 0L..300L) { "Duration must be between 0 and 300 minutes." }
            }

            val docRef = db.collection("lessons").document()
            docPath = docRef.path

            val rawPayload: Map<String, Any?> = mapOf(
                "title" to cleanTitle,
                "description" to cleanDesc,
                "subject" to subject.name,
                "chapterNumber" to chapterNumber,
                "mediaType" to mediaType.name,
                "mediaUrl" to cleanMediaUrl,
                "thumbnailUrl" to cleanThumb,
                "durationMinutes" to durationMinutes,
                "grade" to GRADE_CLASS_6,
                "published" to true,
                "authorId" to uid,
                "authorName" to "Class 6 Admin",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLesson(
        lessonId: String,
        title: String,
        description: String,
        subject: Subject,
        chapterNumber: Long,
        mediaType: MediaType,
        mediaUrl: String,
        thumbnailUrl: String?,
        durationMinutes: Long?
    ): Result<Unit> {
        val docPath = "lessons/$lessonId"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "Only the Class 6 admin can edit lessons." }
            require(lessonId.isNotBlank()) { "Lesson ID cannot be blank." }

            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanMediaUrl = mediaUrl.trim()
            val cleanThumb = thumbnailUrl?.trim()?.takeIf { it.isNotEmpty() }

            require(cleanTitle.length in 3..120) { "Title must be between 3 and 120 characters." }
            require(cleanDesc.length <= 1000) { "Notes cannot exceed 1000 characters." }
            require(chapterNumber in 1L..50L) { "Chapter number must be between 1 and 50." }
            require(cleanMediaUrl.isNotEmpty() && cleanMediaUrl.length <= 900_000) {
                "Media content is required and must fit within the 900 KB limit."
            }
            if (cleanThumb != null) {
                require(cleanThumb.length <= 400_000) { "Thumbnail exceeds 400 KB limit." }
            }
            if (durationMinutes != null) {
                require(durationMinutes in 0L..300L) { "Duration must be between 0 and 300 minutes." }
            }

            val updates = mapOf<String, Any>(
                "title" to cleanTitle,
                "description" to cleanDesc,
                "subject" to subject.name,
                "chapterNumber" to chapterNumber,
                "mediaType" to mediaType.name,
                "mediaUrl" to cleanMediaUrl,
                "thumbnailUrl" to (cleanThumb ?: FieldValue.delete()),
                "durationMinutes" to (durationMinutes ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.collection("lessons").document(lessonId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLesson(lessonId: String): Result<Unit> {
        val docPath = "lessons/$lessonId"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "Only the Class 6 admin can delete lessons." }
            require(lessonId.isNotBlank()) { "Lesson ID cannot be blank." }
            db.collection("lessons").document(lessonId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLessonProgress(
        userId: String,
        lessonId: String,
        completed: Boolean,
        bookmarked: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/progress/$lessonId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(lessonId.isNotBlank()) { "Lesson ID cannot be blank." }
            val payload = mapOf(
                "lessonId" to lessonId,
                "completed" to completed,
                "bookmarked" to bookmarked,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users")
                .document(uid)
                .collection("progress")
                .document(lessonId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
