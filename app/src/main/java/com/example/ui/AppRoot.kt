package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutUser
import com.example.data.local.OwnerAvatarState
import com.example.data.local.OwnerPreferences
import com.example.notifications.MessageAlertManager
import com.example.ui.components.AboutOwnerDialog
import com.example.ui.components.ConnectByCodeDialog
import com.example.ui.components.MyCodeQrDialog
import com.example.ui.components.QrScannerDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DirectoryScreen
import com.example.ui.screens.DirectChatScreen
import com.example.ui.screens.NameSetupScreen
import com.example.ui.screens.SandboxChatScreen
import com.example.ui.theme.LocalChatPalette
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        UnauthenticatedShell(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedChatHost(
                currentUserId = user.uid,
                defaultGoogleName = user.displayName.orEmpty()
            )
        }
    }
}

@Composable
private fun UnauthenticatedShell(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ownerPreferences = remember(context) { OwnerPreferences(context.applicationContext) }
    val avatarState by ownerPreferences.avatarState
        .collectAsStateWithLifecycle(initialValue = OwnerAvatarState.DefaultBundledPhoto)
    var showOwnerDialog by remember { mutableStateOf(false) }
    var photoStatus by remember { mutableStateOf<String?>(null) }

    AuthScreen(
        ownerAvatarState = avatarState,
        onAboutOwnerClick = {
            photoStatus = null
            showOwnerDialog = true
        },
        onAuthSuccess = onAuthSuccess
    )

    if (showOwnerDialog) {
        AboutOwnerDialog(
            avatarState = avatarState,
            statusMessage = photoStatus,
            onPhotoSelected = { uri ->
                scope.launch {
                    ownerPreferences.savePickedPhoto(uri)
                        .onSuccess { photoStatus = "TAJ's photo updated from gallery" }
                        .onFailure { photoStatus = "Could not load selected image" }
                }
            },
            onTogglePlaceholder = { usePlaceholder ->
                scope.launch {
                    ownerPreferences.setUsePlaceholder(usePlaceholder)
                    photoStatus = if (usePlaceholder) "Showing circular placeholder" else "Restored TAJ's photo"
                }
            },
            onDismiss = { showOwnerDialog = false }
        )
    }
}

@Composable
private fun AuthenticatedChatHost(
    currentUserId: String,
    defaultGoogleName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalChatPalette.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: LiveChatViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                LiveChatViewModel.create(
                    context = app,
                    databaseId = dbId,
                    currentUserId = currentUserId,
                    defaultGoogleName = defaultGoogleName
                )
            }
        }
    )

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )

    LaunchedEffect(currentUserId) {
        MessageAlertManager.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.alertEvents.collect { event ->
            MessageAlertManager.showIncomingMessageNotification(
                context = context,
                senderName = event.senderName,
                messagePreview = event.preview
            )
        }
    }

    val currentProfileState by viewModel.currentProfileState.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsersState.collectAsStateWithLifecycle()
    val threadsState by viewModel.threadsState.collectAsStateWithLifecycle()
    val contactsState by viewModel.contactsState.collectAsStateWithLifecycle()
    val selectedPeer by viewModel.selectedPeer.collectAsStateWithLifecycle()
    val activeChatThread by viewModel.activeChatThreadState.collectAsStateWithLifecycle()
    val sandboxRoom by viewModel.sandboxRoom.collectAsStateWithLifecycle()
    val directMessagesState by viewModel.directMessagesState.collectAsStateWithLifecycle()
    val sandboxMessages by viewModel.sandboxMessages.collectAsStateWithLifecycle()
    val ownerAvatarState by viewModel.ownerAvatarState.collectAsStateWithLifecycle()
    val isOwnerDialogOpen by viewModel.isOwnerDialogOpen.collectAsStateWithLifecycle()
    val isMyCodeDialogOpen by viewModel.isMyCodeDialogOpen.collectAsStateWithLifecycle()
    val isConnectDialogOpen by viewModel.isConnectDialogOpen.collectAsStateWithLifecycle()
    val isScannerDialogOpen by viewModel.isScannerDialogOpen.collectAsStateWithLifecycle()
    val lookupState by viewModel.lookupState.collectAsStateWithLifecycle()
    val photoStatusMessage by viewModel.photoStatusMessage.collectAsStateWithLifecycle()
    val nameInput by viewModel.nameInput.collectAsStateWithLifecycle()
    val statusInput by viewModel.statusInput.collectAsStateWithLifecycle()
    val isSavingName by viewModel.isSavingName.collectAsStateWithLifecycle()
    val isEditingName by viewModel.isEditingName.collectAsStateWithLifecycle()
    val nameError by viewModel.nameError.collectAsStateWithLifecycle()
    val messageInput by viewModel.messageInput.collectAsStateWithLifecycle()
    val isEmojiPickerOpen by viewModel.isEmojiPickerOpen.collectAsStateWithLifecycle()
    val isRecordingVoice by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val recordingSeconds by viewModel.recordingSeconds.collectAsStateWithLifecycle()
    val playingVoicePath by viewModel.playingVoicePath.collectAsStateWithLifecycle()
    val chatErrorMessage by viewModel.chatErrorMessage.collectAsStateWithLifecycle()
    val sandboxTypingLabel by viewModel.sandboxTypingLabel.collectAsStateWithLifecycle()
    val alertsEnabled by viewModel.alertsEnabled.collectAsStateWithLifecycle()

    val contactsByPeerId = remember(contactsState) {
        ((contactsState as? UiState.Success)?.data ?: emptyList()).associateBy { it.peerId }
    }

    DisposableEffect(Unit) {
        onDispose { }
    }

    when (val profileState = currentProfileState) {
        UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accentSend)
            }
        }
        is UiState.Error -> {
            NameSetupScreen(
                nameInput = nameInput,
                statusInput = statusInput,
                isSaving = isSavingName,
                errorMessage = nameError ?: profileState.message,
                showCancel = false,
                ownerAvatarState = ownerAvatarState,
                onNameChange = viewModel::updateNameInput,
                onStatusChange = viewModel::updateStatusInput,
                onSaveClick = viewModel::saveProfileName,
                onCancelClick = {},
                onAboutOwnerClick = viewModel::openOwnerDialog
            )
        }
        is UiState.Success -> {
            val profile = profileState.data
            if (profile == null || isEditingName) {
                NameSetupScreen(
                    nameInput = nameInput,
                    statusInput = statusInput,
                    isSaving = isSavingName,
                    errorMessage = nameError,
                    showCancel = profile != null,
                    ownerAvatarState = ownerAvatarState,
                    onNameChange = viewModel::updateNameInput,
                    onStatusChange = viewModel::updateStatusInput,
                    onSaveClick = viewModel::saveProfileName,
                    onCancelClick = viewModel::cancelEditingName,
                    onAboutOwnerClick = viewModel::openOwnerDialog
                )
            } else if (selectedPeer != null) {
                val peer = selectedPeer!!
                DirectChatScreen(
                    currentUserId = currentUserId,
                    peer = peer,
                    contact = contactsByPeerId[peer.userId],
                    activeThread = activeChatThread,
                    messagesState = directMessagesState,
                    messageInput = messageInput,
                    isEmojiPickerOpen = isEmojiPickerOpen,
                    isRecordingVoice = isRecordingVoice,
                    recordingSeconds = recordingSeconds,
                    playingVoicePath = playingVoicePath,
                    errorMessage = chatErrorMessage,
                    ownerAvatarState = ownerAvatarState,
                    onBackClick = viewModel::closeActiveChat,
                    onAboutOwnerClick = viewModel::openOwnerDialog,
                    onToggleSaveContact = { viewModel.toggleSaveContact(peer) },
                    onToggleBlockUser = { viewModel.toggleBlockUser(peer) },
                    onInputChange = viewModel::updateMessageInput,
                    onToggleEmojiPicker = viewModel::toggleEmojiPicker,
                    onCloseEmojiPicker = viewModel::closeEmojiPicker,
                    onEmojiSelected = viewModel::appendEmoji,
                    onBackspaceInput = viewModel::backspaceInput,
                    onSendTextClick = { viewModel.sendDirectTextMessage() },
                    onPhotoPicked = { uri -> viewModel.sendPickedPhoto(context, uri) },
                    onDocumentPicked = { uri -> viewModel.sendPickedDocument(context, uri) },
                    onStartVoiceRecording = { viewModel.startVoiceRecording(context) },
                    onStopAndSendVoice = viewModel::stopAndSendVoiceRecording,
                    onCancelVoice = viewModel::cancelVoiceRecording,
                    onToggleVoicePlayback = viewModel::toggleVoicePlayback,
                    onToggleReaction = viewModel::toggleDirectReaction,
                    onDismissError = viewModel::dismissChatError
                )
            } else if (sandboxRoom != null) {
                SandboxChatScreen(
                    room = sandboxRoom!!,
                    messages = sandboxMessages,
                    messageInput = messageInput,
                    isEmojiPickerOpen = isEmojiPickerOpen,
                    typingLabel = sandboxTypingLabel,
                    ownerAvatarState = ownerAvatarState,
                    onBackClick = viewModel::closeActiveChat,
                    onAboutOwnerClick = viewModel::openOwnerDialog,
                    onInputChange = viewModel::updateMessageInput,
                    onToggleEmojiPicker = viewModel::toggleEmojiPicker,
                    onCloseEmojiPicker = viewModel::closeEmojiPicker,
                    onEmojiSelected = viewModel::appendEmoji,
                    onBackspaceInput = viewModel::backspaceInput,
                    onSendClick = viewModel::sendSandboxMessage,
                    onToggleReaction = viewModel::toggleSandboxReaction,
                    onSimulateGroupPing = viewModel::simulateGroupPing,
                    onClearChat = viewModel::clearSandboxChat
                )
            } else {
                DirectoryScreen(
                    currentProfile = profile,
                    usersState = usersState,
                    threadsState = threadsState,
                    contactsState = contactsState,
                    ownerAvatarState = ownerAvatarState,
                    alertsEnabled = alertsEnabled,
                    onSelectUser = viewModel::openPeerChat,
                    onSelectSavedContact = viewModel::openSavedContactChat,
                    onToggleSaveContact = viewModel::toggleSaveContact,
                    onToggleBlockUser = viewModel::toggleBlockUser,
                    onOpenMyCodeClick = viewModel::openMyCodeDialog,
                    onOpenConnectClick = viewModel::openConnectDialog,
                    onSelectSandbox = viewModel::openSandboxChat,
                    onAboutOwnerClick = viewModel::openOwnerDialog,
                    onEditNameClick = {
                        viewModel.startEditingName(profile.displayName, profile.statusText)
                    },
                    onToggleAlerts = viewModel::toggleAlertsEnabled,
                    onSignOutClick = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            beforeSignOut = { viewModel.prepareSignOut() }
                        )
                    }
                )
            }

            if (profile != null && isMyCodeDialogOpen) {
                MyCodeQrDialog(
                    profile = profile,
                    onDismiss = viewModel::closeMyCodeDialog
                )
            }

            if (isConnectDialogOpen) {
                ConnectByCodeDialog(
                    lookupState = lookupState,
                    contactsByPeerId = contactsByPeerId,
                    onLookupCode = viewModel::lookupFriendByCode,
                    onOpenScanner = viewModel::openQrScanner,
                    onUploadQrImage = { uri -> viewModel.handleUploadedQrImage(context, uri) },
                    onToggleSaveContact = viewModel::toggleSaveContact,
                    onToggleBlockUser = viewModel::toggleBlockUser,
                    onOpenChat = viewModel::openPeerChat,
                    onDismiss = viewModel::closeConnectDialog
                )
            }

            if (isScannerDialogOpen) {
                QrScannerDialog(
                    onQrCodeDetected = viewModel::handleScannedQrRaw,
                    onUploadQrImage = { uri -> viewModel.handleUploadedQrImage(context, uri) },
                    onDismiss = viewModel::closeQrScanner
                )
            }
        }
    }

    if (isOwnerDialogOpen) {
        AboutOwnerDialog(
            avatarState = ownerAvatarState,
            statusMessage = photoStatusMessage,
            onPhotoSelected = viewModel::onOwnerPhotoPicked,
            onTogglePlaceholder = viewModel::toggleOwnerPlaceholder,
            onDismiss = viewModel::closeOwnerDialog
        )
    }
}
