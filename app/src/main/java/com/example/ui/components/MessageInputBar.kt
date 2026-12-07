package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatRoom
import com.example.ui.theme.LocalChatPalette

@Composable
fun MessageInputBar(
    activeRoom: ChatRoom,
    inputText: String,
    isEmojiPickerOpen: Boolean,
    onInputChange: (String) -> Unit,
    onToggleEmojiPicker: () -> Unit,
    onSendClick: () -> Unit,
    onQuickPromptClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChatPalette.current
    val hasText = inputText.isNotBlank()

    val sendButtonBg by animateColorAsState(
        targetValue = if (hasText) palette.accentSend else palette.accentSend.copy(alpha = 0.45f),
        label = "sendBtnColor"
    )

    val quickPrompts = if (activeRoom == ChatRoom.AI_FRIEND) {
        listOf("Tell me a joke 😂", "Inspire me ✨", "Who is TA]? 👤", "Music vibes 🎧")
    } else {
        listOf("Hey squad! 👋", "Who wants pizza? 🍕", "Tell a joke 😂", "Big shoutout TA]! 🚀")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.composerBackground)
            .padding(top = 6.dp, bottom = 8.dp)
    ) {
        // Quick Suggestion Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { prompt ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.inputPillBackground,
                    shadowElevation = 1.dp,
                    modifier = Modifier.clickable { onQuickPromptClick(prompt) }
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onBubbleText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Composer Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.inputPillBackground,
                shadowElevation = 1.dp,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleEmojiPicker,
                        modifier = Modifier.testTag("emoji_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isEmojiPickerOpen) {
                                Icons.Rounded.Keyboard
                            } else {
                                Icons.Rounded.SentimentSatisfiedAlt
                            },
                            contentDescription = stringResource(R.string.toggle_emoji_picker),
                            tint = if (isEmojiPickerOpen) palette.accentSend else palette.timestampText
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.message_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.timestampText
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = onInputChange,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.onBubbleText),
                            cursorBrush = SolidColor(palette.accentSend),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = { if (hasText) onSendClick() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("message_input_field")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(sendButtonBg)
                    .clickable(enabled = hasText, onClick = onSendClick)
                    .testTag("send_message_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.send_message),
                    tint = palette.topBarContent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
