package com.example.data

import android.content.Context
import com.example.R
import com.example.model.WebProject
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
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

class WebProjectRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProjects(userId: String): Flow<List<WebProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch; refusing cross-user query." }
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WebProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending {
                        it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L
                    }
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

    suspend fun saveProject(project: WebProject): Result<String> {
        val uid = auth.currentUser?.uid
        val isCreate = project.id.isBlank()
        val basePath = "users/${uid ?: "unauthenticated"}/projects"
        var targetPath = if (isCreate) basePath else "$basePath/${project.id}"
        return try {
            val verifiedUid = requireUserId()
            val validationError = WebProject.validateForSave(project)
            require(validationError == null) { validationError ?: "Invalid project configuration." }

            val projectsCol = db.collection("users").document(verifiedUid).collection("projects")
            if (isCreate) {
                val docRef = projectsCol.document()
                targetPath = docRef.path
                docRef.set(project.toCreateMap(verifiedUid)).await()
                Result.success(docRef.id)
            } else {
                val docRef = projectsCol.document(project.id)
                targetPath = docRef.path
                docRef.update(project.toUpdateMap()).await()
                Result.success(project.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isCreate) OperationType.CREATE else OperationType.UPDATE,
                targetPath,
            )
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        var targetPath = "users/${uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val verifiedUid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID cannot be blank." }
            val docRef = db.collection("users").document(verifiedUid)
                .collection("projects").document(projectId)
            targetPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, targetPath)
            Result.failure(e)
        }
    }
}
