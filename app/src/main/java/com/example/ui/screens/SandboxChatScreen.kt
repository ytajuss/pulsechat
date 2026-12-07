package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatRoom
import com.example.data.local.ChatMessageEntity
import com.example.data.local.OwnerAvatarState
import com.example.ui.components.ChatWallpaperBox
import com.example.ui.components.EmojiPickerPanel
import com.example.ui.components.MessageBubbleRow
import com.example.ui.components.MessageInputBar
import com.example.ui.components.TypingIndicatorBubble
import com.example.ui.theme.LocalChatPalette

@Composable
fun SandboxChatScreen(
    room: ChatRoom,
    messages: List<ChatMessageEntity>,
    messageInput: String,
    isEmojiPickerOpen: Boolean,
    typingLabel: String?,
    ownerAvatarState: OwnerAvatarState,
    onBackClick: () -> Unit,
    onAboutOwnerClick: () -> Unit,
    onInputChange: (String) -> Unit,
    onToggleEmojiPicker: () -> Unit,
    onCloseEmojiPicker: () -> Unit,
    onEmojiSelected: (String) -> Unit,
    onBackspaceInput: () -> Unit,
    onSendClick: (String?) -> Unit,
    onToggleReaction: (ChatMessageEntity, String) -> Unit,
    onSimulateGroupPing: () -> Unit,
    onClearChat: () -> Unit
) {
    val palette = LocalChatPalette.current
    val listState = rememberLazyListState()
    var menuExpanded by remember { mutableStateOf(false) }

    BackHandler {
        if (isEmojiPickerOpen) {
            onCloseEmojiPicker()
        } else {
            onBackClick()
        }
    }

    LaunchedEffect(messages.size, typingLabel) {
        val total = messages.size + if (typingLabel != null) 1 else 0
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = palette.topBarBackground,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.topBarContent
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (room == ChatRoom.AI_FRIEND) {
                            stringResource(R.string.ai_friend_name)
                        } else {
                            stringResource(R.string.group_chat_name)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.topBarContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = typingLabel ?: if (room == ChatRoom.AI_FRIEND) {
                            stringResource(R.string.ai_friend_subtitle)
                        } else {
                            stringResource(R.string.group_chat_subtitle)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (typingLabel != null) palette.onlineDot else palette.topBarSubtleContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                AboutOwnerTopChip(
                    avatarState = ownerAvatarState,
                    onClick = onAboutOwnerClick
                )

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.more_options),
                            tint = palette.topBarContent
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.simulate_group_ping)) },
                            leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onSimulateGroupPing()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.clear_chat)) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onClearChat()
                            }
                        )
                    }
                }
            }
        }

        ChatWallpaperBox(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                ) {
                    if (room == ChatRoom.AI_FRIEND) {
                        Surface(
                            color = palette.noticeBackground,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = palette.noticeText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.firebase_notice_banner),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.noticeText
                                )
                            }
                        }
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            MessageBubbleRow(
                                message = msg,
                                showSenderName = room == ChatRoom.GROUP_CHAT,
                                onToggleReaction = { emoji -> onToggleReaction(msg, emoji) }
                            )
                        }
                        if (typingLabel != null) {
                            item(key = "sandbox_typing") {
                                TypingIndicatorBubble(senderLabel = typingLabel)
                            }
                        }
                    }

                    MessageInputBar(
                        activeRoom = room,
                        inputText = messageInput,
                        isEmojiPickerOpen = isEmojiPickerOpen,
                        onInputChange = onInputChange,
                        onToggleEmojiPicker = onToggleEmojiPicker,
                        onSendClick = { onSendClick(null) },
                        onQuickPromptClick = { prompt -> onSendClick(prompt) }
                    )

                    EmojiPickerPanel(
                        visible = isEmojiPickerOpen,
                        onEmojiSelected = onEmojiSelected,
                        onBackspace = onBackspaceInput
                    )
                }
            }
        }
    }
}
