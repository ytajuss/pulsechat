package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ChatMessageEntity
import com.example.ui.theme.LocalChatPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_REACTIONS = listOf("❤️", "😂", "👍", "🔥", "😮")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubbleRow(
    message: ChatMessageEntity,
    showSenderName: Boolean,
    onToggleReaction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChatPalette.current
    var showReactionBar by remember { mutableStateOf(false) }

    val formattedTime = remember(message.timestampMillis) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(message.timestampMillis))
    }

    val bubbleShape = if (message.isFromUser) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
    }

    val senderColor = when (message.senderId) {
        "alex" -> palette.alexAccent
        "maya" -> palette.mayaAccent
        "leo" -> palette.leoAccent
        else -> palette.novaAiAccent
    }

    val isPureShortEmoji = remember(message.text) {
        val trimmed = message.text.trim()
        trimmed.isNotEmpty() &&
            trimmed.codePointCount(0, trimmed.length) <= 3 &&
            trimmed.none { it.isLetterOrDigit() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp),
        horizontalAlignment = if (message.isFromUser) Alignment.End else Alignment.Start
    ) {
        AnimatedVisibility(visible = showReactionBar) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.incomingBubble,
                shadowElevation = 4.dp,
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QUICK_REACTIONS.forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 20.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = {
                                        onToggleReaction(emoji)
                                        showReactionBar = false
                                    }
                                )
                                .padding(4.dp)
                        )
                    }
                }
            }
        }

        Box(contentAlignment = Alignment.BottomEnd) {
            Surface(
                shape = bubbleShape,
                color = if (message.isFromUser) palette.outgoingBubble else palette.incomingBubble,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .widthIn(min = 76.dp, max = 300.dp)
                    .combinedClickable(
                        onClick = { showReactionBar = !showReactionBar },
                        onLongClick = { showReactionBar = true }
                    )
            ) {
                Column(
                    modifier = Modifier.padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = 8.dp,
                        bottom = if (message.reactionEmoji != null) 14.dp else 8.dp
                    )
                ) {
                    if (showSenderName && !message.isFromUser) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.titleSmall,
                                color = senderColor
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    Text(
                        text = message.text,
                        style = if (isPureShortEmoji) {
                            MaterialTheme.typography.headlineSmall.copy(fontSize = 30.sp, lineHeight = 36.sp)
                        } else {
                            MaterialTheme.typography.bodyLarge
                        },
                        color = palette.onBubbleText
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (message.isSampleAi) {
                            Text(
                                text = "Sample AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.novaAiAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.timestampText
                            )
                        }
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.timestampText
                        )
                        if (message.isFromUser) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = "Read",
                                tint = if (message.isRead) palette.readTick else palette.timestampText,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            if (message.reactionEmoji != null) {
                Surface(
                    shape = CircleShape,
                    color = palette.incomingBubble,
                    shadowElevation = 2.dp,
                    modifier = Modifier.offset(x = (-6).dp, y = 10.dp)
                ) {
                    Text(
                        text = message.reactionEmoji,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (message.reactionEmoji != null) {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun TypingIndicatorBubble(
    senderLabel: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalChatPalette.current
    val transition = rememberInfiniteTransition(label = "typingDots")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
            color = palette.incomingBubble,
            shadowElevation = 1.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = senderLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.timestampText
                )
                Spacer(modifier = Modifier.width(2.dp))
                repeat(3) { index ->
                    val alpha by transition.animateFloat(
                        initialValue = 0.25f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 480, delayMillis = index * 140),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "dot$index"
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(palette.accentSend.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}
