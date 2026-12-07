package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.remote.PublicProfile
import com.example.data.remote.UserContact
import com.example.ui.theme.LocalChatPalette

sealed interface CodeLookupState {
    data object Idle : CodeLookupState
    data object Loading : CodeLookupState
    data class Found(val peer: PublicProfile) : CodeLookupState
    data class Error(val message: String) : CodeLookupState
}

@Composable
fun ConnectByCodeDialog(
    lookupState: CodeLookupState,
    contactsByPeerId: Map<String, UserContact>,
    onLookupCode: (String) -> Unit,
    onOpenScanner: () -> Unit,
    onUploadQrImage: (Uri) -> Unit,
    onToggleSaveContact: (PublicProfile) -> Unit,
    onToggleBlockUser: (PublicProfile) -> Unit,
    onOpenChat: (PublicProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalChatPalette.current
    var codeInput by remember { mutableStateOf("") }

    val qrUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) onUploadQrImage(uri)
        }
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("connect_by_code_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.add_friend_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close_dialog)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.add_friend_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.timestampText
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { raw ->
                            codeInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                        },
                        label = { Text(stringResource(R.string.enter_user_code_label)) },
                        placeholder = { Text("A7K9P2") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (codeInput.length == 6) onLookupCode(codeInput)
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("friend_code_input")
                    )

                    Button(
                        onClick = { onLookupCode(codeInput) },
                        enabled = codeInput.length == 6 && lookupState !is CodeLookupState.Loading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentSend,
                            contentColor = palette.topBarContent
                        ),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("lookup_code_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.find_user)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenScanner,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_qr_scanner_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.scan_qr))
                    }

                    OutlinedButton(
                        onClick = {
                            qrUploadLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("upload_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.upload_qr))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                when (lookupState) {
                    CodeLookupState.Idle -> Unit
                    CodeLookupState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.accentSend)
                        }
                    }
                    is CodeLookupState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = lookupState.message,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    is CodeLookupState.Found -> {
                        val peer = lookupState.peer
                        val contact = contactsByPeerId[peer.userId]
                        val isSaved = contact?.saved == true
                        val isBlocked = contact?.blocked == true

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = palette.noticeBackground,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("connected_user_preview")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(palette.accentSend),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = peer.displayName.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.topBarContent
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = peer.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Code: ${peer.userCode.ifBlank { codeInput }} • ${peer.statusText}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.timestampText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onToggleSaveContact(peer) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("preview_save_contact_button")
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
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { onToggleBlockUser(peer) },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = if (isBlocked) MaterialTheme.colorScheme.error else palette.accentSend
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("preview_block_user_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Block,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isBlocked) {
                                                stringResource(R.string.unblock_user)
                                            } else {
                                                stringResource(R.string.block_user)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Button(
                                    onClick = { onOpenChat(peer) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accentSend,
                                        contentColor = palette.topBarContent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("preview_open_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.open_chat))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
