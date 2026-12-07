package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MessageType {
    TEXT,
    IMAGE,
    DOCUMENT,
    VOICE;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val userCode: String = "",
    val online: Boolean = false,
    val discoverable: Boolean = true,
    val statusText: String = "Available",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserCodeLookup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val userCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserContact(
    @DocumentId val id: String = "",
    val peerId: String = "",
    val peerName: String = "",
    val peerCode: String = "",
    val saved: Boolean = false,
    val blocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val blockedBy: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastSenderId: String = "",
    val lastSenderName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantIds: List<String> = emptyList(),
    val messageType: String = MessageType.TEXT.name,
    val text: String = "",
    val mediaName: String? = null,
    val mediaMimeType: String? = null,
    val mediaSizeBytes: Long? = null,
    val voiceDurationSec: Long? = null,
    val localMediaUri: String? = null,
    val reactionEmoji: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedType(): MessageType = MessageType.fromRaw(messageType)
}
