package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.ReminderEntity
import com.example.data.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreChatRepository(context: Context) {

    private val databaseId: String = context.getString(R.string.firestore_database_id)
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)
    private val auth = Firebase.auth

    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun requireUserId(): String {
        return auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in")
    }

    private fun userDocRef(uid: String) =
        firestore.collection("users").document(uid)

    private fun conversationsCol(uid: String) =
        userDocRef(uid).collection("conversations")

    private fun messagesCol(uid: String, conversationId: String) =
        conversationsCol(uid).document(conversationId).collection("messages")

    private fun memoriesCol(uid: String) =
        userDocRef(uid).collection("memories")

    private fun remindersCol(uid: String) =
        userDocRef(uid).collection("reminders")

    // --- Profile & Synced Preferences ---

    fun observeUserProfile(uid: String): Flow<UserProfileDoc?> {
        return userDocRef(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserProfileDoc::class.java, estimate)
            }
    }

    suspend fun ensureUserProfile(localSettings: UserSettings): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val user = auth.currentUser
            val docRef = userDocRef(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to user?.displayName?.take(120),
                    "email" to user?.email?.take(254),
                    "photoUrl" to user?.photoUrl?.toString()?.take(1000),
                    "preferredLanguage" to localSettings.preferredLanguage.code,
                    "personalityMode" to localSettings.personalityMode.name,
                    "cosmicTheme" to localSettings.cosmicTheme.name,
                    "voiceName" to localSettings.voiceName.take(80),
                    "speechRate" to localSettings.speechRate.toDouble().coerceIn(0.5, 2.0),
                    "speechPitch" to localSettings.speechPitch.toDouble().coerceIn(0.5, 2.0),
                    "useNeuralVoice" to localSettings.useNeuralVoice,
                    "continuousVoiceMode" to localSettings.continuousVoiceMode,
                    "proactiveAutoTalkEnabled" to localSettings.proactiveAutoTalkEnabled,
                    "proactiveIntervalSeconds" to localSettings.proactiveIntervalSeconds.coerceIn(20, 300),
                    "autonomousPhoneActionsEnabled" to localSettings.autonomousPhoneActionsEnabled,
                    "isAutoVoiceEnabled" to localSettings.isAutoVoiceEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val update = mapOf(
                    "displayName" to user?.displayName?.take(120),
                    "email" to user?.email?.take(254),
                    "photoUrl" to user?.photoUrl?.toString()?.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(update).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun syncPreferences(settings: UserSettings): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val update = mapOf(
                "preferredLanguage" to settings.preferredLanguage.code,
                "personalityMode" to settings.personalityMode.name,
                "cosmicTheme" to settings.cosmicTheme.name,
                "voiceName" to settings.voiceName.take(80),
                "speechRate" to settings.speechRate.toDouble().coerceIn(0.5, 2.0),
                "speechPitch" to settings.speechPitch.toDouble().coerceIn(0.5, 2.0),
                "useNeuralVoice" to settings.useNeuralVoice,
                "continuousVoiceMode" to settings.continuousVoiceMode,
                "proactiveAutoTalkEnabled" to settings.proactiveAutoTalkEnabled,
                "proactiveIntervalSeconds" to settings.proactiveIntervalSeconds.coerceIn(20, 300),
                "autonomousPhoneActionsEnabled" to settings.autonomousPhoneActionsEnabled,
                "isAutoVoiceEnabled" to settings.isAutoVoiceEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userDocRef(uid).update(update).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(Exception(msg, e))
        }
    }

    // --- Conversations ---

    fun observeConversations(uid: String): Flow<List<ConversationEntity>> {
        return conversationsCol(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(ConversationDoc::class.java, estimate)?.toEntity()
                }
            }
    }

    suspend fun createConversation(
        title: String = "New Conversation",
        languageCode: String = "auto"
    ): Result<ConversationEntity> {
        val id = UUID.randomUUID().toString()
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/conversations/$id"
        val safeTitle = title.trim().ifBlank { "New Conversation" }.take(200)
        val safeLang = languageCode.trim().ifBlank { "auto" }.take(20)

        return try {
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "languageCode" to safeLang,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            conversationsCol(uid).document(id).set(payload).await()
            val now = System.currentTimeMillis()
            Result.success(
                ConversationEntity(
                    id = id,
                    title = safeTitle,
                    createdAt = now,
                    updatedAt = now,
                    languageCode = safeLang
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun renameConversation(conversationId: String, newTitle: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/conversations/$conversationId"
        val safeTitle = newTitle.trim().ifBlank { "New Conversation" }.take(200)
        return try {
            conversationsCol(uid).document(conversationId).update(
                mapOf(
                    "title" to safeTitle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun touchConversation(conversationId: String, autoTitleIfDefault: String? = null): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/conversations/$conversationId"
        return try {
            val docRef = conversationsCol(uid).document(conversationId)
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (!autoTitleIfDefault.isNullOrBlank()) {
                val snap = docRef.get().await()
                val existingTitle = snap.getString("title").orEmpty()
                if (existingTitle == "New Conversation" || existingTitle.isBlank()) {
                    updates["title"] = autoTitleIfDefault.trim().take(200)
                }
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/conversations/$conversationId"
        return try {
            val msgs = messagesCol(uid, conversationId).get().await()
            if (!msgs.isEmpty) {
                val batch = firestore.batch()
                msgs.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            conversationsCol(uid).document(conversationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun clearAllConversations(): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/conversations"
        return try {
            val convs = conversationsCol(uid).get().await()
            for (conv in convs.documents) {
                val msgs = messagesCol(uid, conv.id).get().await()
                if (!msgs.isEmpty) {
                    val batch = firestore.batch()
                    msgs.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
                conv.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(Exception(msg, e))
        }
    }

    // --- Messages ---

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessageEntity>> {
        return messagesCol(uid, conversationId)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(ChatMessageDoc::class.java, estimate)?.toEntity()
                }
            }
    }

    suspend fun getRecentMessages(conversationId: String): Result<List<ChatMessageEntity>> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/conversations/$conversationId/messages"
        return try {
            val snap = messagesCol(uid, conversationId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(ChatMessageDoc::class.java, estimate)?.toEntity()
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun addMessage(
        conversationId: String,
        role: String,
        content: String,
        isWebSearchUsed: Boolean,
        citations: String? = null
    ): Result<ChatMessageEntity> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val id = UUID.randomUUID().toString()
        val path = "users/$uid/conversations/$conversationId/messages/$id"
        val safeRole = if (role in listOf("user", "assistant", "error")) role else "assistant"
        val safeContent = content.trim().ifBlank { " " }.take(30_000)

        return try {
            val payload = mapOf(
                "userId" to uid,
                "conversationId" to conversationId,
                "role" to safeRole,
                "content" to safeContent,
                "isWebSearchUsed" to isWebSearchUsed,
                "citations" to citations?.take(10_000),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            messagesCol(uid, conversationId).document(id).set(payload).await()

            if (safeRole == "user") {
                val snippet = if (safeContent.length > 32) safeContent.take(30).trim() + "..." else safeContent
                touchConversation(conversationId, autoTitleIfDefault = snippet)
            } else {
                touchConversation(conversationId)
            }

            Result.success(
                ChatMessageEntity(
                    id = id,
                    conversationId = conversationId,
                    role = safeRole,
                    content = safeContent,
                    timestamp = System.currentTimeMillis(),
                    isWebSearchUsed = isWebSearchUsed,
                    citations = citations
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(Exception(msg, e))
        }
    }

    // --- Memories ---

    fun observeMemories(uid: String): Flow<List<MemoryEntity>> {
        return memoriesCol(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(MemoryDoc::class.java, estimate)?.toEntity()
                }
            }
    }

    suspend fun addMemory(title: String, content: String, category: String = "general"): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val id = UUID.randomUUID().toString()
        val path = "users/$uid/memories/$id"
        val safeTitle = title.trim().ifBlank { "Memory" }.take(200)
        val safeContent = content.trim().ifBlank { safeTitle }.take(5000)
        val safeCategory = category.trim().ifBlank { "general" }.take(60)
        return try {
            memoriesCol(uid).document(id).set(
                mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "content" to safeContent,
                    "category" to safeCategory,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun deleteMemory(id: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/memories/$id"
        return try {
            memoriesCol(uid).document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun clearAllMemories(): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/memories"
        return try {
            val snap = memoriesCol(uid).get().await()
            if (!snap.isEmpty) {
                val batch = firestore.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(Exception(msg, e))
        }
    }

    // --- Reminders ---

    fun observeReminders(uid: String): Flow<List<ReminderEntity>> {
        return remindersCol(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(ReminderDoc::class.java, estimate)?.toEntity()
                }
            }
    }

    suspend fun addReminder(title: String, timeLabel: String, description: String = ""): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val id = UUID.randomUUID().toString()
        val path = "users/$uid/reminders/$id"
        val safeTitle = title.trim().ifBlank { "Reminder" }.take(200)
        val safeTime = timeLabel.trim().ifBlank { "Today" }.take(100)
        val safeDesc = description.trim().take(1000)
        return try {
            remindersCol(uid).document(id).set(
                mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "timeLabel" to safeTime,
                    "description" to safeDesc,
                    "isCompleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun toggleReminder(id: String, completed: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/reminders/$id"
        return try {
            remindersCol(uid).document(id).update(
                mapOf(
                    "isCompleted" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(Exception(msg, e))
        }
    }

    suspend fun deleteReminder(id: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/reminders/$id"
        return try {
            remindersCol(uid).document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(Exception(msg, e))
        }
    }
}
