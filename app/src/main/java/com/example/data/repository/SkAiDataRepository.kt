package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ActivityLogRecord
import com.example.data.model.AgentRunRecord
import com.example.data.model.ChatMessageRecord
import com.example.data.model.Conversation
import com.example.data.model.FinanceEntry
import com.example.data.model.MemoryItem
import com.example.data.model.StudySessionRecord
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class SkAiDataRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> safeCollectionFlow(
        userId: String,
        path: String,
        query: Query,
        mapper: (List<DocumentSnapshot>) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User session changed" }
        emitAll(
            query.snapshots()
                .map { snapshot -> mapper(snapshot.documents) }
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

    // --- User Profile ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User session changed" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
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

    suspend fun ensureUserProfile(userId: String, defaultOwnerName: String = "Salman"): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user profile init denied" }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeOwner = defaultOwnerName.trim().ifBlank { "Salman" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "ownerName" to safeOwner,
                    "preferredLanguage" to "EN",
                    "pashtoDialect" to "YOUSAFZAI",
                    "speechSpeed" to 1.0,
                    "voiceName" to "Default",
                    "responseLength" to "BALANCED",
                    "personalityStyle" to "PROFESSIONAL",
                    "pinEnabled" to false,
                    "biometricEnabled" to false,
                    "wakeWordEnabled" to false,
                    "voiceIdEnrolled" to false,
                    "avatarStyle" to "NEON_ORB",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(userId: String, updates: Map<String, Any?>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeUpdates = mutableMapOf<String, Any>()
            updates.forEach { (key, value) ->
                if (key != "userId" && key != "createdAt" && key != "id" && value != null) {
                    safeUpdates[key] = value
                }
            }
            safeUpdates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("users").document(uid).update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Conversations & Messages ---
    fun observeConversations(userId: String): Flow<List<Conversation>> {
        val path = "users/$userId/conversations"
        val query = db.collection("users").document(userId)
            .collection("conversations")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
        return safeCollectionFlow(userId, path, query) { docs ->
            docs.mapNotNull { it.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessageRecord>> {
        val path = "users/$userId/conversations/$conversationId/messages"
        val query = db.collection("users").document(userId)
            .collection("conversations").document(conversationId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
        return safeCollectionFlow(userId, path, query) { docs ->
            docs.mapNotNull { it.toObject(ChatMessageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }
    }

    suspend fun createConversation(
        title: String,
        mode: String,
        language: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/conversations"
        return try {
            val authedUid = requireUserId()
            val docRef = db.collection("users").document(authedUid).collection("conversations").document()
            val cleanTitle = title.trim().ifBlank { "New SK AI Session" }.take(120)
            val payload = mapOf(
                "userId" to authedUid,
                "title" to cleanTitle,
                "mode" to mode,
                "language" to language.take(32),
                "starred" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        conversationId: String,
        role: String,
        text: String,
        language: String,
        mode: String,
        sourcesJson: String? = null,
        confidenceNote: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/conversations/$conversationId/messages"
        return try {
            val authedUid = requireUserId()
            require(conversationId.isNotBlank())
            val trimmedText = text.trim().ifBlank { "(empty)" }.take(20000)
            val msgRef = db.collection("users").document(authedUid)
                .collection("conversations").document(conversationId)
                .collection("messages").document()
            val msgPayload = mapOf(
                "userId" to authedUid,
                "role" to role,
                "text" to trimmedText,
                "language" to language.take(32),
                "mode" to mode.take(32),
                "sourcesJson" to sourcesJson?.take(8000),
                "confidenceNote" to confidenceNote?.take(1000),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            msgRef.set(msgPayload).await()

            val convRef = db.collection("users").document(authedUid)
                .collection("conversations").document(conversationId)
            convRef.update(
                mapOf(
                    "lastMessagePreview" to trimmedText.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConversationMeta(
        conversationId: String,
        starred: Boolean? = null,
        summary: String? = null,
        title: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/conversations/$conversationId"
        return try {
            val authedUid = requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (starred != null) updates["starred"] = starred
            if (summary != null) updates["summary"] = summary.take(2000)
            if (title != null) updates["title"] = title.trim().ifBlank { "Conversation" }.take(120)
            db.collection("users").document(authedUid)
                .collection("conversations").document(conversationId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/conversations/$conversationId"
        return try {
            val authedUid = requireUserId()
            val convRef = db.collection("users").document(authedUid)
                .collection("conversations").document(conversationId)
            val msgs = convRef.collection("messages").get().await()
            for (doc in msgs.documents) {
                doc.reference.delete().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Personal Memory ---
    fun observeMemories(userId: String): Flow<List<MemoryItem>> {
        val path = "users/$userId/memories"
        val query = db.collection("users").document(userId)
            .collection("memories")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
        return safeCollectionFlow(userId, path, query) { docs ->
            docs.mapNotNull { it.toObject(MemoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }
    }

    suspend fun saveMemory(
        category: String,
        title: String,
        content: String,
        importance: String = "MEDIUM"
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/memories"
        return try {
            val authedUid = requireUserId()
            val docRef = db.collection("users").document(authedUid).collection("memories").document()
            val payload = mapOf(
                "userId" to authedUid,
                "category" to category,
                "title" to title.trim().ifBlank { "Memory" }.take(120),
                "content" to content.trim().ifBlank { "-" }.take(4000),
                "importance" to importance,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(memoryId: String, title: String, content: String, category: String, importance: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/memories/$memoryId"
        return try {
            val authedUid = requireUserId()
            db.collection("users").document(authedUid).collection("memories").document(memoryId)
                .update(
                    mapOf(
                        "title" to title.trim().ifBlank { "Memory" }.take(120),
                        "content" to content.trim().ifBlank { "-" }.take(4000),
                        "category" to category,
                        "importance" to importance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/memories/$memoryId"
        return try {
            val authedUid = requireUserId()
            db.collection("users").document(authedUid).collection("memories").document(memoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Tasks, Reminders, Meetings, Alarms, Diary ---
    fun observeTasks(userId: String): Flow<List<TaskItem>> {
        val path = "users/$userId/tasks"
        val query = db.collection("users").document(userId)
            .collection("tasks")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
        return safeCollectionFlow(userId, path, query) { docs ->
            docs.mapNotNull { it.toObject(TaskItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }
    }

    suspend fun addTask(
        title: String,
        description: String?,
        category: String,
        priority: String,
        dueLabel: String?,
        alarmHour: Int? = null,
        alarmMinute: Int? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/tasks"
        return try {
            val authedUid = requireUserId()
            val docRef = db.collection("users").document(authedUid).collection("tasks").document()
            val payload = mapOf(
                "userId" to authedUid,
                "title" to title.trim().ifBlank { "Untitled Task" }.take(200),
                "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(2000),
                "category" to category,
                "priority" to priority,
                "status" to "PENDING",
                "dueLabel" to dueLabel?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                "alarmHour" to alarmHour?.coerceIn(0, 23),
                "alarmMinute" to alarmMinute?.coerceIn(0, 59),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskStatus(taskId: String, currentlyCompleted: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/tasks/$taskId"
        return try {
            val authedUid = requireUserId()
            val nextStatus = if (currentlyCompleted) "PENDING" else "COMPLETED"
            db.collection("users").document(authedUid).collection("tasks").document(taskId)
                .update(mapOf("status" to nextStatus, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/tasks/$taskId"
        return try {
            val authedUid = requireUserId()
            db.collection("users").document(authedUid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Study Sessions ---
    fun observeStudySessions(userId: String): Flow<List<StudySessionRecord>> {
        val path = "users/$userId/studySessions"
        val query = db.collection("users").document(userId)
            .collection("studySessions")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
        return safeCollectionFlow(userId, path, query) { docs ->
            docs.mapNotNull { it.toObject(StudySessionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }
    }

    suspend fun saveStudySession(
        subject: String,
        topic: String,
        language: String,
        explanation: String,
        quizJson: String?
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/studySessions"
        return try {
            val authedUid = requireUserId()
            val docRef = db.collection("users").document(authedUid).collection("studySessions").document()
            val payload = mapOf(
                "userId" to authedUid,
                "subject" to subject.trim().ifBlank { "General Knowledge" }.take(80),
                "topic" to topic.trim().ifBlank { "Lesson" }.take(200),
                "language" to language.take(32),
                "explanation" to explanation.trim().ifBlank { "-" }.take(12000),
                "quizJson" to quizJson?.take(12000),
                "scorePercent" to 0,
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudyProgress(sessionId: String, scorePercent: Int, completed: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/studySessions/$sessionId"
        return try {
            val authedUid = requireUserId()
            db.collection("users").document(authedUid).collection("studySessions").document(sessionId)
                .update(
                    mapOf(
                        "scorePercent" to scorePercent.coerceIn(0, 100),
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudySession(sessionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/studySessions/$sessionId"
        return try {
            val authedUid = requireUserId()
            db.collection("users").document(authedUid).collection("studySessions").document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Finance Entries ---
    fun observeFinanceEntries(userId: String): Flow<List<FinanceEntry>> {
        val path = "users/$userId/financeEntries"
        val query = db.collection("users").document(userId)
            .collection("financeEntries")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
        return safeCollectionFlow(userId, path, query) { docs ->
            docs.mapNotNull { it.toObject(FinanceEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }
    }

    suspend fun addFinanceEntry(
        title: String,
        entryType: String,
        amount: Double,
        currency: String,
        notes: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/financeEntries"
        return try {
            val authedUid = requireUserId()
            val docRef = db.collection("users").document(authedUid).collection("financeEntries").document()
            val payload = mapOf(
                "userId" to authedUid,
                "title" to title.trim().ifBlank { "Entry" }.take(150),
                "entryType" to entryType,
                "amount" to amount.coerceAtLeast(0.0),
                "currency" to currency.trim().ifBlank { "PKR" }.take(10),
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFinanceEntry(entryId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/financeEntries/$entryId"
        return try {
            val authedUid = requireUserId()
            db.collection("users").document(authedUid).collection("financeEntries").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Autonomous Agent Runs ---
    fun observeAgentRuns(userId: String): Flow<List<AgentRunRecord>> {
        val path = "users/$userId/agentRuns"
        val query = db.collection("users").document(userId)
            .collection("agentRuns")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
        return safeCollectionFlow(userId, path, query) { docs ->
            docs.mapNotNull { it.toObject(AgentRunRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }
    }

    suspend fun createAgentRun(goal: String, status: String, stepsJson: String): Result<String> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/agentRuns"
        return try {
            val authedUid = requireUserId()
            val docRef = db.collection("users").document(authedUid).collection("agentRuns").document()
            val payload = mapOf(
                "userId" to authedUid,
                "goal" to goal.trim().ifBlank { "Agent Task" }.take(500),
                "status" to status,
                "stepsJson" to stepsJson.take(15000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAgentRun(runId: String, status: String, stepsJson: String, resultSummary: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/agentRuns/$runId"
        return try {
            val authedUid = requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "stepsJson" to stepsJson.take(15000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (resultSummary != null) {
                updates["resultSummary"] = resultSummary.take(4000)
            }
            db.collection("users").document(authedUid).collection("agentRuns").document(runId)
                .update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAgentRun(runId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/agentRuns/$runId"
        return try {
            val authedUid = requireUserId()
            db.collection("users").document(authedUid).collection("agentRuns").document(runId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Activity Logs ---
    fun observeActivityLogs(userId: String): Flow<List<ActivityLogRecord>> {
        val path = "users/$userId/activityLogs"
        val query = db.collection("users").document(userId)
            .collection("activityLogs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(60)
        return safeCollectionFlow(userId, path, query) { docs ->
            docs.mapNotNull { it.toObject(ActivityLogRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        }
    }

    suspend fun logActivity(actionType: String, detail: String, authorized: Boolean = true): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/activityLogs"
        return try {
            val authedUid = requireUserId()
            val docRef = db.collection("users").document(authedUid).collection("activityLogs").document()
            val payload = mapOf(
                "userId" to authedUid,
                "actionType" to actionType.trim().ifBlank { "ACTION" }.take(60),
                "detail" to detail.trim().ifBlank { "-" }.take(1000),
                "authorized" to authorized,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Privacy: Export & Delete All User Data ---
    suspend fun exportUserDataJson(): Result<String> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val authedUid = requireUserId()
            val userDoc = db.collection("users").document(authedUid)
            val root = JSONObject()
            root.put("exportedAt", Timestamp.now().toDate().toString())
            root.put("profile", JSONObject(userDoc.get().await().data ?: emptyMap<String, Any>()))

            val subcollections = listOf("memories", "tasks", "studySessions", "financeEntries", "agentRuns", "activityLogs", "conversations")
            for (sub in subcollections) {
                val snap = userDoc.collection(sub).get().await()
                val arr = JSONArray()
                for (doc in snap.documents) {
                    val obj = JSONObject(doc.data ?: emptyMap<String, Any>())
                    obj.put("_docId", doc.id)
                    arr.put(obj)
                }
                root.put(sub, arr)
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val authedUid = requireUserId()
            val userDoc = db.collection("users").document(authedUid)
            val convs = userDoc.collection("conversations").get().await()
            for (conv in convs.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                for (m in msgs.documents) m.reference.delete().await()
                conv.reference.delete().await()
            }
            val subcollections = listOf("memories", "tasks", "studySessions", "financeEntries", "agentRuns", "activityLogs")
            for (sub in subcollections) {
                val snap = userDoc.collection(sub).get().await()
                for (doc in snap.documents) doc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
