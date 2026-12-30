package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.ReminderEntity
import com.example.data.model.AppThemeMode
import com.example.data.model.AssistantLanguage
import com.example.data.model.CosmicTheme
import com.example.data.model.PersonalityMode
import com.example.data.model.UserSettings
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val preferredLanguage: String? = null,
    val personalityMode: String? = null,
    val cosmicTheme: String? = null,
    val voiceName: String? = null,
    val speechRate: Double? = null,
    val speechPitch: Double? = null,
    val useNeuralVoice: Boolean? = null,
    val continuousVoiceMode: Boolean? = null,
    val proactiveAutoTalkEnabled: Boolean? = null,
    val proactiveIntervalSeconds: Long? = null,
    val autonomousPhoneActionsEnabled: Boolean? = null,
    @get:PropertyName("isAutoVoiceEnabled")
    @PropertyName("isAutoVoiceEnabled")
    val isAutoVoiceEnabled: Boolean? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun mergeIntoSettings(current: UserSettings): UserSettings {
        val lang = preferredLanguage?.let { code ->
            AssistantLanguage.entries.firstOrNull { it.code == code }
        } ?: current.preferredLanguage
        val personality = personalityMode?.let { name ->
            PersonalityMode.entries.firstOrNull { it.name == name }
        } ?: current.personalityMode
        val cosmic = cosmicTheme?.let { name ->
            CosmicTheme.entries.firstOrNull { it.name == name }
        } ?: current.cosmicTheme

        return current.copy(
            preferredLanguage = lang,
            personalityMode = personality,
            cosmicTheme = cosmic,
            voiceName = voiceName?.takeIf { it.isNotBlank() } ?: current.voiceName,
            speechRate = speechRate?.toFloat()?.coerceIn(0.5f, 2.0f) ?: current.speechRate,
            speechPitch = speechPitch?.toFloat()?.coerceIn(0.5f, 2.0f) ?: current.speechPitch,
            useNeuralVoice = useNeuralVoice ?: current.useNeuralVoice,
            continuousVoiceMode = continuousVoiceMode ?: current.continuousVoiceMode,
            proactiveAutoTalkEnabled = proactiveAutoTalkEnabled ?: current.proactiveAutoTalkEnabled,
            proactiveIntervalSeconds = proactiveIntervalSeconds?.toInt()?.coerceIn(20, 300)
                ?: current.proactiveIntervalSeconds,
            autonomousPhoneActionsEnabled = autonomousPhoneActionsEnabled
                ?: current.autonomousPhoneActionsEnabled,
            isAutoVoiceEnabled = isAutoVoiceEnabled ?: current.isAutoVoiceEnabled,
            themeMode = AppThemeMode.DARK
        )
    }
}

@Keep
@IgnoreExtraProperties
data class ConversationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Conversation",
    val languageCode: String = "auto",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): ConversationEntity {
        val createdMs = createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMs = updatedAt?.toDate()?.time ?: createdMs
        return ConversationEntity(
            id = id,
            title = title,
            createdAt = createdMs,
            updatedAt = updatedMs,
            languageCode = languageCode
        )
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = "user",
    val content: String = "",
    @get:PropertyName("isWebSearchUsed")
    @PropertyName("isWebSearchUsed")
    val isWebSearchUsed: Boolean = false,
    val citations: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toEntity(): ChatMessageEntity {
        return ChatMessageEntity(
            id = id,
            conversationId = conversationId,
            role = role,
            content = content,
            timestamp = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            isWebSearchUsed = isWebSearchUsed,
            citations = citations
        )
    }
}

@Keep
@IgnoreExtraProperties
data class MemoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "general",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): MemoryEntity {
        val ts = updatedAt?.toDate()?.time ?: createdAt?.toDate()?.time ?: System.currentTimeMillis()
        return MemoryEntity(
            id = id,
            title = title,
            content = content,
            category = category,
            timestamp = ts
        )
    }
}

@Keep
@IgnoreExtraProperties
data class ReminderDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val timeLabel: String = "",
    val description: String = "",
    @get:PropertyName("isCompleted")
    @PropertyName("isCompleted")
    val isCompleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): ReminderEntity {
        val ts = updatedAt?.toDate()?.time ?: createdAt?.toDate()?.time ?: System.currentTimeMillis()
        return ReminderEntity(
            id = id,
            title = title,
            timeLabel = timeLabel,
            description = description,
            isCompleted = isCompleted,
            timestamp = ts
        )
    }
}
