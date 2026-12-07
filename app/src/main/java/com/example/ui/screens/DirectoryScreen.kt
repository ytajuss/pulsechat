package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatRoom
import com.example.data.local.OwnerAvatarState
import com.example.data.remote.ChatThread
import com.example.data.remote.PublicProfile
import com.example.data.remote.UserContact
import com.example.qr.QrCodeHelper
import com.example.ui.UiState
import com.example.ui.theme.LocalChatPalette
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun DirectoryScreen(
    currentProfile: PublicProfile,
    usersState: UiState<List<PublicProfile>>,
    threadsState: UiState<List<ChatThread>>,
    contactsState: UiState<List<UserContact>>,
    ownerAvatarState: OwnerAvatarState,
    alertsEnabled: Boolean,
    onSelectUser: (PublicProfile) -> Unit,
    onSelectSavedContact: (UserContact) -> Unit,
    onToggleSaveContact: (PublicProfile) -> Unit,
    onToggleBlockUser: (PublicProfile) -> Unit,
    onOpenMyCodeClick: () -> Unit,
    onOpenConnectClick: () -> Unit,
    onSelectSandbox: (ChatRoom) -> Unit,
    onAboutOwnerClick: () -> Unit,
    onEditNameClick: () -> Unit,
    onToggleAlerts: () -> Unit,
    onSignOutClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalChatPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    val effectiveUserCode = remember(currentProfile.userCode, currentProfile.userId) {
        currentProfile.userCode.ifBlank { QrCodeHelper.generateUserCodeFromUid(currentProfile.userId) }
    }

    val contactsList = (contactsState as? UiState.Success)?.data ?: emptyList()
    val contactsByPeerId = remember(contactsList) {
        contactsList.associateBy { it.peerId }
    }
    val savedContacts = remember(contactsList) {
        contactsList.filter { it.saved }
    }

    val onlineByPeerId = remember(usersState) {
        val list = (usersState as? UiState.Success)?.data ?: emptyList()
        list.associate { it.userId to it.online }
    }

    val threadsByPeer = remember(threadsState, currentProfile.userId) {
        val list = (threadsState as? UiState.Success)?.data ?: emptyList()
        list.mapNotNull { thread ->
            val peerId = thread.participantIds.firstOrNull { it != currentProfile.userId }
            peerId?.let { it to thread }
        }.toMap()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        // Top Menu Bar
        Surface(
            color = palette.topBarBackground,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.topBarContent
                    )
                    Text(
                        text = "${currentProfile.displayName} • Code $effectiveUserCode",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.topBarSubtleContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                AboutOwnerTopChip(
                    avatarState = ownerAvatarState,
                    onClick = onAboutOwnerClick
                )

                IconButton(
                    onClick = onToggleAlerts,
                    modifier = Modifier.testTag("toggle_alerts_button")
                ) {
                    Icon(
                        imageVector = if (alertsEnabled) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Rounded.NotificationsOff
                        },
                        contentDescription = stringResource(R.string.enable_alerts),
                        tint = palette.topBarContent
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("directory_more_button")
                    ) {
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
                            text = { Text(stringResource(R.string.my_code_qr_title)) },
                            leadingIcon = { Icon(Icons.Rounded.QrCode2, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenMyCodeClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.add_friend_title)) },
                            leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenConnectClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Edit my name") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEditNameClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.install_share_app)) },
                            leadingIcon = { Icon(Icons.Rounded.InstallMobile, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                shareAppLink(context)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.sign_out)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onSignOutClick()
                            }
                        )
                    }
                }
            }
        }

        // Dedicated Top Saved IDs & Contacts Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("saved_contacts_bar")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.saved_contacts_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accentSend
                    )
                    Text(
                        text = "${savedContacts.size} saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.timestampText
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (savedContacts.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.no_saved_contacts_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.timestampText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(savedContacts, key = { it.peerId }) { contact ->
                            val isOnline = onlineByPeerId[contact.peerId] == true
                            SavedContactChip(
                                contact = contact,
                                isOnline = isOnline,
                                onClick = { onSelectSavedContact(contact) }
                            )
                        }
                    }
                }
            }
        }

        // Body
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
            ) {
                // Quick QR & Code Connect Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionCard(
                            title = stringResource(R.string.my_code_qr_title),
                            subtitle = effectiveUserCode,
                            icon = Icons.Rounded.QrCode2,
                            onClick = onOpenMyCodeClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_my_code_button")
                        )
                        QuickActionCard(
                            title = stringResource(R.string.add_friend_title),
                            subtitle = "Code or Scan QR",
                            icon = Icons.Rounded.PersonAdd,
                            onClick = onOpenConnectClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_connect_code_button")
                        )
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.live_users_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.accentSend,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                when (usersState) {
                    UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = palette.accentSend)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = usersState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        val users = usersState.data
                        if (users.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonSearch,
                                            contentDescription = null,
                                            tint = palette.accentSend,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = stringResource(R.string.empty_users_hint),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.timestampText
                                        )
                                    }
                                }
                            }
                        } else {
                            items(users, key = { it.userId }) { peer ->
                                val thread = threadsByPeer[peer.userId]
                                val contact = contactsByPeerId[peer.userId]
                                UserDirectoryCard(
                                    peer = peer,
                                    thread = thread,
                                    isSaved = contact?.saved == true,
                                    isBlocked = contact?.blocked == true,
                                    onClick = { onSelectUser(peer) },
                                    onToggleSave = { onToggleSaveContact(peer) },
                                    onToggleBlock = { onToggleBlockUser(peer) }
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.ai_demo_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.accentSend,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                item {
                    SandboxChatCard(
                        title = stringResource(R.string.tab_ai_friend),
                        subtitle = "Chat with Nova AI • Sample preview mode",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = { onSelectSandbox(ChatRoom.AI_FRIEND) }
                    )
                }

                item {
                    SandboxChatCard(
                        title = stringResource(R.string.tab_group_chat),
                        subtitle = "Simulated group banter with Alex, Maya & Leo",
                        icon = Icons.Rounded.Groups,
                        onClick = { onSelectSandbox(ChatRoom.GROUP_CHAT) }
                    )
                }

                item {
                    SandboxChatCard(
                        title = stringResource(R.string.install_share_app),
                        subtitle = "Share PulseChat preview / web install link",
                        icon = Icons.Rounded.InstallMobile,
                        onClick = { shareAppLink(context) }
                    )
                }
            }
        }
    }
}

private fun shareAppLink(context: Context) {
    val url = context.getString(R.string.install_share_app_url)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "PulseChat Messaging App")
        putExtra(Intent.EXTRA_TEXT, "Join me on PulseChat!\n$url")
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.install_share_app)))
}

@Composable
private fun SavedContactChip(
    contact: UserContact,
    isOnline: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalChatPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("saved_contact_chip_${contact.peerId}")
    ) {
        Box(modifier = Modifier.size(48.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        if (contact.blocked) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            palette.noticeBackground
                        }
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (contact.blocked) MaterialTheme.colorScheme.error else palette.accentSend,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = contact.peerName.take(1).uppercase().ifEmpty { "?" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (contact.blocked) MaterialTheme.colorScheme.error else palette.accentSend
                )
            }
            if (isOnline && !contact.blocked) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(palette.onlineDot)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = contact.peerName.ifBlank { "Saved" },
            style = MaterialTheme.typography.labelSmall,
            color = if (contact.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalChatPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 1.dp,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(palette.accentSend.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accentSend,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accentSend,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UserDirectoryCard(
    peer: PublicProfile,
    thread: ChatThread?,
    isSaved: Boolean,
    isBlocked: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleBlock: () -> Unit
) {
    val palette = LocalChatPalette.current
    val formattedTime = remember(thread?.updatedAt) {
        thread?.updatedAt?.toDate()?.let {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(it)
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("user_card_${peer.userId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(50.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(
                            if (isBlocked) MaterialTheme.colorScheme.errorContainer else palette.noticeBackground
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = peer.displayName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isBlocked) MaterialTheme.colorScheme.error else palette.accentSend
                    )
                }
                if (peer.online && !isBlocked) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(palette.onlineDot)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = peer.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (formattedTime != null) {
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.timestampText
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        isBlocked -> stringResource(R.string.blocked_badge)
                        !thread?.lastMessageText.isNullOrBlank() -> thread?.lastMessageText ?: peer.statusText
                        peer.userCode.isNotBlank() -> "Code ${peer.userCode} • ${peer.statusText}"
                        else -> peer.statusText
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isBlocked) MaterialTheme.colorScheme.error else palette.timestampText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleSave,
                modifier = Modifier.testTag("card_save_${peer.userId}")
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (isSaved) {
                        stringResource(R.string.saved_contact)
                    } else {
                        stringResource(R.string.save_contact)
                    },
                    tint = if (isSaved) palette.accentSend else palette.timestampText
                )
            }

            IconButton(
                onClick = onToggleBlock,
                modifier = Modifier.testTag("card_block_${peer.userId}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = if (isBlocked) {
                        stringResource(R.string.unblock_user)
                    } else {
                        stringResource(R.string.block_user)
                    },
                    tint = if (isBlocked) MaterialTheme.colorScheme.error else palette.timestampText
                )
            }
        }
    }
}

@Composable
private fun SandboxChatCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val palette = LocalChatPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.accentSend.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accentSend,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.timestampText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
