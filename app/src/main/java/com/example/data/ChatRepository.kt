package com.example.data

import com.example.data.ai.AiRepository
import com.example.data.ai.GroupReply
import com.example.data.local.ChatMessageDao
import com.example.data.local.ChatMessageEntity
import kotlinx.coroutines.flow.Flow

enum class ChatRoom(val id: String) {
    AI_FRIEND("ai_friend"),
    GROUP_CHAT("group_chat")
}

class ChatRepository(
    private val dao: ChatMessageDao,
    private val aiRepository: AiRepository
) {
    fun observeMessages(room: ChatRoom): Flow<List<ChatMessageEntity>> =
        dao.observeMessages(room.id)

    suspend fun ensureSeeded() {
        if (dao.countMessages(ChatRoom.AI_FRIEND.id) == 0) {
            val now = System.currentTimeMillis()
            dao.insertMessages(
                listOf(
                    ChatMessageEntity(
                        roomId = ChatRoom.AI_FRIEND.id,
                        senderId = "nova_ai",
                        senderName = "Nova AI",
                        text = "Hey! I'm Nova, your smart AI friend ✨\nAsk me anything, drop some emojis 😄, or switch to Group Chat anytime!\n\n[Sample AI Reply — Enable Firebase for live Gemini responses]",
                        timestampMillis = now - 120_000L,
                        isFromUser = false,
                        isSampleAi = true
                    )
                )
            )
        }

        if (dao.countMessages(ChatRoom.GROUP_CHAT.id) == 0) {
            val now = System.currentTimeMillis()
            dao.insertMessages(
                listOf(
                    ChatMessageEntity(
                        roomId = ChatRoom.GROUP_CHAT.id,
                        senderId = "alex",
                        senderName = "Alex",
                        text = "Welcome to Squad Lounge! 👋 Drop a message or emoji to get everyone talking.",
                        timestampMillis = now - 180_000L,
                        isFromUser = false,
                        reactionEmoji = "🔥"
                    ),
                    ChatMessageEntity(
                        roomId = ChatRoom.GROUP_CHAT.id,
                        senderId = "maya",
                        senderName = "Maya",
                        text = "Hey everyone! ✨ Who's up for a quick vibe check today? 😄☕",
                        timestampMillis = now - 120_000L,
                        isFromUser = false
                    ),
                    ChatMessageEntity(
                        roomId = ChatRoom.GROUP_CHAT.id,
                        senderId = "leo",
                        senderName = "Leo",
                        text = "Always ready! 🚀 Let's chat!",
                        timestampMillis = now - 60_000L,
                        isFromUser = false
                    )
                )
            )
        }
    }

    suspend fun sendUserMessage(room: ChatRoom, text: String): List<ChatMessageEntity> {
        val message = ChatMessageEntity(
            roomId = room.id,
            senderId = "user",
            senderName = "You",
            text = text,
            timestampMillis = System.currentTimeMillis(),
            isFromUser = true
        )
        dao.insertMessage(message)
        return dao.getMessagesSnapshot(room.id)
    }

    suspend fun fetchAiFriendReply(userMessage: String, history: List<ChatMessageEntity>) {
        val reply = aiRepository.generateFriendReply(userMessage, history)
        dao.insertMessage(
            ChatMessageEntity(
                roomId = ChatRoom.AI_FRIEND.id,
                senderId = "nova_ai",
                senderName = "Nova AI",
                text = reply.text,
                timestampMillis = System.currentTimeMillis(),
                isFromUser = false,
                isSampleAi = reply.isSampleMode
            )
        )
    }

    suspend fun fetchGroupReplies(userMessage: String, history: List<ChatMessageEntity>): List<GroupReply> {
        return aiRepository.generateGroupReplies(userMessage, history)
    }

    suspend fun insertGroupReply(reply: GroupReply) {
        dao.insertMessage(
            ChatMessageEntity(
                roomId = ChatRoom.GROUP_CHAT.id,
                senderId = reply.senderId,
                senderName = reply.senderName,
                text = reply.text,
                timestampMillis = System.currentTimeMillis(),
                isFromUser = false,
                isSampleAi = false
            )
        )
    }

    suspend fun toggleReaction(messageId: Long, currentEmoji: String?, tappedEmoji: String) {
        val nextEmoji = if (currentEmoji == tappedEmoji) null else tappedEmoji
        dao.updateReaction(messageId, nextEmoji)
    }

    suspend fun clearAndReseed(room: ChatRoom) {
        dao.clearRoom(room.id)
        ensureSeeded()
    }
}
