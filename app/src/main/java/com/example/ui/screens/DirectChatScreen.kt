package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.OwnerAvatarState
import com.example.data.remote.ChatThread
import com.example.data.remote.DirectChatMessage
import com.example.data.remote.MessageType
import com.example.data.remote.PublicProfile
import com.example.data.remote.UserContact
import com.example.media.MediaAttachmentHelper
import com.example.ui.UiState
import com.example.ui.components.ChatWallpaperBox
import com.example.ui.components.EmojiPickerPanel
import com.example.ui.theme.LocalChatPalette
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

private val DIRECT_REACTIONS = listOf("❤️", "😂", "👍", "🔥", "😮")

@Composable
fun DirectChatScreen(
    currentUserId: String,
    peer: PublicProfile,
    contact: UserContact?,
    activeThread: ChatThread?,
    messagesState: UiState<List<DirectChatMessage>>,
    messageInput: String,
    isEmojiPickerOpen: Boolean,
    isRecordingVoice: Boolean,
    recordingSeconds: Int,
    playingVoicePath: String?,
    errorMessage: String?,
    ownerAvatarState: OwnerAvatarState,
    onBackClick: () -> Unit,
    onAboutOwnerClick: () -> Unit,
    onToggleSaveContact: () -> Unit,
    onToggleBlockUser: () -> Unit,
    onInputChange: (String) -> Unit,
    onToggleEmojiPicker: () -> Unit,
    onCloseEmojiPicker: () -> Unit,
    onEmojiSelected: (String) -> Unit,
    onBackspaceInput: () -> Unit,
    onSendTextClick: () -> Unit,
    onPhotoPicked: (android.net.Uri) -> Unit,
    onDocumentPicked: (android.net.Uri) -> Unit,
    onStartVoiceRecording: () -> Unit,
    onStopAndSendVoice: () -> Unit,
    onCancelVoice: () -> Unit,
    onToggleVoicePlayback: (String) -> Unit,
    onToggleReaction: (DirectChatMessage, String) -> Unit,
    onDismissError: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalChatPalette.current
    val listState = rememberLazyListState()
    val isSaved = contact?.saved == true
    val blockedByCurrentUser = contact?.blocked == true || (activeThread?.blockedBy?.contains(currentUserId) == true)
    val isChatBlocked = blockedByCurrentUser || (activeThread?.blockedBy?.isNotEmpty() == true)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onPhotoPicked(uri) }
    )

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) onDocumentPicked(uri) }
    )

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) onStartVoiceRecording()
        }
    )

    BackHandler {
        if (isEmojiPickerOpen) {
            onCloseEmojiPicker()
        } else {
            onBackClick()
        }
    }

    val messageList = (messagesState as? UiState.Success)?.data ?: emptyList()
    LaunchedEffect(messageList.size) {
        if (messageList.isNotEmpty()) {
            listState.animateScrollToItem(messageList.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvasBackground)
    ) {
        // Top App Bar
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
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("direct_chat_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to users",
                        tint = palette.topBarContent
                    )
                }

                Box(modifier = Modifier.size(38.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(palette.ownerChipBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = peer.displayName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.topBarContent
                        )
                    }
                    if (peer.online) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(palette.onlineDot)
                                .border(2.dp, palette.topBarBackground, CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = peer.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.topBarContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (peer.online) "Online • 1-on-1 Live" else peer.statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (peer.online) palette.onlineDot else palette.topBarSubtleContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                AboutOwnerTopChip(
                    avatarState = ownerAvatarState,
                    onClick = onAboutOwnerClick
                )
            }
        }

        // Save Contact & Block User Action Strip
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (peer.userCode.isNotBlank()) {
                    Text(
                        text = "Code: ${peer.userCode}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.timestampText,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                OutlinedButton(
                    onClick = onToggleSaveContact,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("chat_save_contact_button")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isSaved) {
                            stringResource(R.string.saved_contact)
                        } else {
                            stringResource(R.string.save_contact)
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = onToggleBlockUser,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (blockedByCurrentUser) MaterialTheme.colorScheme.error else palette.accentSend
                    ),
                    modifier = Modifier.testTag("chat_block_user_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (blockedByCurrentUser) {
                            stringResource(R.string.unblock_user)
                        } else {
                            stringResource(R.string.block_user)
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // Chat Body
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
                    // Storage info banner
                    Surface(
                        color = palette.noticeBackground,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = palette.noticeText,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.storage_notice_banner),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.noticeText
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onDismissError, modifier = Modifier.size(24.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    when (messagesState) {
                        UiState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = palette.accentSend)
                            }
                        }
                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = messagesState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        is UiState.Success -> {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                if (messageList.isEmpty()) {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(32.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = palette.incomingBubble,
                                                shadowElevation = 1.dp
                                            ) {
                                                Text(
                                                    text = "Say hello to ${peer.displayName}! 👋 Send a message, emoji, picture, document, or voice note.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = palette.timestampText,
                                                    modifier = Modifier.padding(14.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    items(messageList, key = { it.id }) { msg ->
                                        DirectMessageBubble(
                                            message = msg,
                                            isFromCurrentUser = msg.senderId == currentUserId,
                                            isVoicePlaying = msg.localMediaUri != null && msg.localMediaUri == playingVoicePath,
                                            onToggleVoicePlay = { path -> onToggleVoicePlayback(path) },
                                            onToggleReaction = { emoji -> onToggleReaction(msg, emoji) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isChatBlocked) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_blocked_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (blockedByCurrentUser) {
                                        stringResource(R.string.chat_blocked_by_you)
                                    } else {
                                        stringResource(R.string.chat_blocked_notice)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                if (blockedByCurrentUser) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = onToggleBlockUser,
                                        modifier = Modifier.testTag("banner_unblock_button")
                                    ) {
                                        Text(stringResource(R.string.unblock_user))
                                    }
                                }
                            }
                        }
                    } else {
                        // Composer with Picture, Document, Emoji, and Mic Voice Recording
                        DirectMessageComposer(
                            inputText = messageInput,
                            isEmojiPickerOpen = isEmojiPickerOpen,
                            isRecordingVoice = isRecordingVoice,
                            recordingSeconds = recordingSeconds,
                            onInputChange = onInputChange,
                            onToggleEmojiPicker = onToggleEmojiPicker,
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onPickDocument = {
                                documentPickerLauncher.launch(arrayOf("*/*"))
                            },
                            onStartVoice = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onStartVoiceRecording()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onStopAndSendVoice = onStopAndSendVoice,
                            onCancelVoice = onCancelVoice,
                            onSendClick = onSendTextClick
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DirectMessageBubble(
    message: DirectChatMessage,
    isFromCurrentUser: Boolean,
    isVoicePlaying: Boolean,
    onToggleVoicePlay: (String) -> Unit,
    onToggleReaction: (String) -> Unit
) {
    val palette = LocalChatPalette.current
    var showReactions by remember { mutableStateOf(false) }

    val formattedTime = remember(message.createdAt) {
        val date = message.createdAt?.toDate()
        if (date != null) SimpleDateFormat("h:mm a", Locale.getDefault()).format(date) else "Sending…"
    }

    val bubbleShape = if (isFromCurrentUser) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp),
        horizontalAlignment = if (isFromCurrentUser) Alignment.End else Alignment.Start
    ) {
        AnimatedVisibility(visible = showReactions) {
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
                    DIRECT_REACTIONS.forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 20.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    onToggleReaction(emoji)
                                    showReactions = false
                                }
                                .padding(4.dp)
                        )
                    }
                }
            }
        }

        Box(contentAlignment = Alignment.BottomEnd) {
            Surface(
                shape = bubbleShape,
                color = if (isFromCurrentUser) palette.outgoingBubble else palette.incomingBubble,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .widthIn(min = 84.dp, max = 300.dp)
                    .combinedClickable(
                        onClick = { showReactions = !showReactions },
                        onLongClick = { showReactions = true }
                    )
            ) {
                Column(
                    modifier = Modifier.padding(
                        start = 10.dp,
                        end = 10.dp,
                        top = 8.dp,
                        bottom = if (message.reactionEmoji != null) 14.dp else 8.dp
                    )
                ) {
                    when (message.resolvedType()) {
                        MessageType.TEXT -> {
                            val trimmed = message.text.trim()
                            val isShortEmoji = trimmed.isNotEmpty() &&
                                trimmed.codePointCount(0, trimmed.length) <= 3 &&
                                trimmed.none { it.isLetterOrDigit() }
                            Text(
                                text = message.text,
                                style = if (isShortEmoji) {
                                    MaterialTheme.typography.headlineSmall.copy(fontSize = 30.sp, lineHeight = 36.sp)
                                } else {
                                    MaterialTheme.typography.bodyLarge
                                },
                                color = palette.onBubbleText
                            )
                        }
                        MessageType.IMAGE -> {
                            val localFile = message.localMediaUri?.let { File(it) }?.takeIf { it.exists() }
                            if (localFile != null) {
                                AsyncImage(
                                    model = localFile,
                                    contentDescription = message.mediaName ?: "Shared picture",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = null,
                                    tint = palette.accentSend,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = message.mediaName ?: "Picture",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.onBubbleText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    message.mediaSizeBytes?.let { bytes ->
                                        Text(
                                            text = MediaAttachmentHelper.formatFileSize(bytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.timestampText
                                        )
                                    }
                                }
                            }
                        }
                        MessageType.DOCUMENT -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.noticeBackground,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        tint = palette.accentSend,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = message.mediaName ?: "Document",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.onBubbleText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        message.mediaSizeBytes?.let { bytes ->
                                            Text(
                                                text = MediaAttachmentHelper.formatFileSize(bytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.timestampText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        MessageType.VOICE -> {
                            val localFile = message.localMediaUri?.let { File(it) }?.takeIf { it.exists() }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(palette.accentSend)
                                        .clickable(enabled = localFile != null) {
                                            localFile?.let { onToggleVoicePlay(it.absolutePath) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isVoicePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isVoicePlaying) "Pause voice note" else "Play voice note",
                                        tint = palette.topBarContent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = palette.accentSend,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column {
                                    Text(
                                        text = "Voice message",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.onBubbleText
                                    )
                                    Text(
                                        text = "${message.voiceDurationSec ?: 1}s" + if (localFile == null) " • Local only" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.timestampText
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.timestampText
                        )
                        if (isFromCurrentUser) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = "Sent",
                                tint = palette.readTick,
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
private fun DirectMessageComposer(
    inputText: String,
    isEmojiPickerOpen: Boolean,
    isRecordingVoice: Boolean,
    recordingSeconds: Int,
    onInputChange: (String) -> Unit,
    onToggleEmojiPicker: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickDocument: () -> Unit,
    onStartVoice: () -> Unit,
    onStopAndSendVoice: () -> Unit,
    onCancelVoice: () -> Unit,
    onSendClick: () -> Unit
) {
    val palette = LocalChatPalette.current
    val hasText = inputText.isNotBlank()

    Surface(
        color = palette.composerBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isRecordingVoice) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onCancelVoice,
                    modifier = Modifier.testTag("cancel_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel recording",
                        tint = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                    )
                    Text(
                        text = "Recording voice… ${recordingSeconds}s",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.accentSend)
                        .clickable(onClick = onStopAndSendVoice)
                        .testTag("stop_send_voice_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = stringResource(R.string.stop_recording),
                        tint = palette.topBarContent
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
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
                                .padding(vertical = 10.dp, horizontal = 2.dp),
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

                        IconButton(
                            onClick = onPickDocument,
                            modifier = Modifier.testTag("attach_document_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = stringResource(R.string.attach_document),
                                tint = palette.timestampText
                            )
                        }

                        IconButton(
                            onClick = onPickPhoto,
                            modifier = Modifier.testTag("attach_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = stringResource(R.string.attach_photo),
                                tint = palette.timestampText
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.accentSend)
                        .clickable {
                            if (hasText) onSendClick() else onStartVoice()
                        }
                        .testTag(if (hasText) "send_message_button" else "mic_voice_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hasText) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic,
                        contentDescription = if (hasText) {
                            stringResource(R.string.send_message)
                        } else {
                            stringResource(R.string.record_voice)
                        },
                        tint = palette.topBarContent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
