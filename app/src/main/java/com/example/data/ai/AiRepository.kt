package com.example.data.ai

import com.example.data.local.ChatMessageEntity

data class AiReplyResult(
    val text: String,
    val isSampleMode: Boolean = true
)

data class GroupReply(
    val senderId: String,
    val senderName: String,
    val text: String,
    val delayMillis: Long,
    val isSampleMode: Boolean = true
)

interface AiRepository {
    suspend fun generateFriendReply(
        userMessage: String,
        history: List<ChatMessageEntity>
    ): AiReplyResult

    suspend fun generateGroupReplies(
        userMessage: String,
        history: List<ChatMessageEntity>
    ): List<GroupReply>
}
