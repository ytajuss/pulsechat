package com.example.data.ai

import com.example.data.local.ChatMessageEntity
import kotlinx.coroutines.delay

/**
 * Sample-mode implementation used while Firebase AI Logic is not enabled.
 * All responses are clearly labeled as sample preview output.
 */
class PlaceholderAiRepository : AiRepository {

    private var turnCounter = 0

    override suspend fun generateFriendReply(
        userMessage: String,
        history: List<ChatMessageEntity>
    ): AiReplyResult {
        delay(650L)
        turnCounter++
        val lower = userMessage.lowercase()

        val body = when {
            lower.contains("hello") || lower.contains("hi") || lower.contains("hey") || lower.contains("salam") ->
                "Hey there! 👋 So good to hear from you. What's on your mind today — want to brainstorm, chat, or test out some emojis? 😄"
            lower.contains("joke") || lower.contains("funny") || lower.contains("laugh") ->
                "Here's a quick one: Why do programmers prefer dark mode? Because light attracts bugs! 🐛😂 Want another?"
            lower.contains("owner") || lower.contains("creator") || lower.contains("taj") || lower.contains("who made") ->
                "PulseChat was created by TAJ! Tap the \"About Owner\" button in the top bar anytime to view TAJ's profile card and customize the avatar. ✨"
            lower.contains("inspire") || lower.contains("quote") || lower.contains("motivate") ->
                "\"Great things are built one message, one idea, and one bold step at a time.\" Keep pushing forward! 🚀✨"
            lower.contains("how are you") || lower.contains("how r u") ->
                "Running smoothly and hyped to chat! ⚡ How's your day going so far?"
            lower.contains("music") || lower.contains("song") || lower.contains("vibe") ->
                "Lo-fi beats + late-night coding is undefeated 🎧🔥 What's on your playlist right now?"
            userMessage.any { Character.getType(it) == Character.SURROGATE.toInt() } ->
                "Love the emoji energy! 🎉✨ Feel free to drop more reactions or switch to Squad Lounge to see the group react!"
            else -> {
                val samples = listOf(
                    "That's a cool thought about \"${userMessage.take(40)}\"! 💡 Tell me more about what sparked that.",
                    "I hear you! 🙌 Especially when you look at it from a fresh angle — what would you try next?",
                    "Interesting point! 🌟 If we had to pick one highlight from that, what stands out most to you?",
                    "Haha, totally! 😄 Also, feel free to check out the Squad Lounge tab for live group banter."
                )
                samples[turnCounter % samples.size]
            }
        }

        return AiReplyResult(
            text = "$body\n\n[Sample AI Reply — Enable Firebase for live Gemini responses]",
            isSampleMode = true
        )
    }

    override suspend fun generateGroupReplies(
        userMessage: String,
        history: List<ChatMessageEntity>
    ): List<GroupReply> {
        val lower = userMessage.lowercase()

        return when {
            lower.contains("ping") || lower.contains("anyone") || lower.contains("wave") || lower.contains("hey") || lower.contains("hi") -> listOf(
                GroupReply("alex", "Alex", "Yo! 👋 Just grabbed coffee, what's the move today?", 600L),
                GroupReply("maya", "Maya", "I'm here! ✨ Ready whenever you guys are 🙌", 950L),
                GroupReply("leo", "Leo", "Count me in! Let's make today awesome 🔥", 850L)
            )
            lower.contains("joke") || lower.contains("😂") || lower.contains("🤣") || lower.contains("lol") -> listOf(
                GroupReply("leo", "Leo", "Okay that actually made me laugh out loud 😂😂", 650L),
                GroupReply("maya", "Maya", "Leo laughs at everything tho 😭💀", 900L)
            )
            lower.contains("food") || lower.contains("pizza") || lower.contains("coffee") || lower.contains("eat") -> listOf(
                GroupReply("alex", "Alex", "Did someone say food?! 🍕☕ I'm starving", 600L),
                GroupReply("maya", "Maya", "Same!! Let's order something spicy 🔥😋", 950L)
            )
            lower.contains("owner") || lower.contains("taj") -> listOf(
                GroupReply("maya", "Maya", "Shoutout to TAJ for building this clean chat space! 🚀", 650L),
                GroupReply("alex", "Alex", "Facts! The UI feels super crisp 💯", 900L)
            )
            else -> {
                val batchIndex = (history.size + userMessage.length) % 3
                when (batchIndex) {
                    0 -> listOf(
                        GroupReply("maya", "Maya", "Ooh love that! ✨ Tell us more 👀", 650L),
                        GroupReply("alex", "Alex", "100% agree with that vibe 🙌🔥", 950L)
                    )
                    1 -> listOf(
                        GroupReply("leo", "Leo", "Wait that's actually genius 💡😎", 650L),
                        GroupReply("maya", "Maya", "Right?! Big brain energy today 🚀", 900L)
                    )
                    else -> listOf(
                        GroupReply("alex", "Alex", "Haha good point 😄👍", 600L),
                        GroupReply("leo", "Leo", "Facts, let's keep the streak going! ⚡🎉", 950L)
                    )
                }
            }
        }
    }
}
