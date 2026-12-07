package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isFromUser: Boolean,
    val reactionEmoji: String? = null,
    val isRead: Boolean = true,
    val isSampleAi: Boolean = false
)
