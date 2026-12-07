package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatRepository
import com.example.data.ChatRoom
import com.example.data.ai.PlaceholderAiRepository
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.OwnerAvatarState
import com.example.data.local.OwnerPreferences
import com.example.data.remote.ChatThread
import com.example.data.remote.DirectChatMessage
import com.example.data.remote.DirectChatRepository
import com.example.data.remote.MessageType
import com.example.data.remote.PublicProfile
import com.example.data.remote.UserContact
import com.example.media.MediaAttachmentHelper
import com.example.media.VoiceNotePlayer
import com.example.media.VoiceNoteRecorder
import com.example.qr.QrCodeHelper
import com.example.ui.components.CodeLookupState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class MessageAlertEvent(
    val senderName: String,
    val preview: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class LiveChatViewModel(
    private val directChatRepository: DirectChatRepository,
    private val localChatRepository: ChatRepository,
    private val ownerPreferences: OwnerPreferences,
    private val currentUserId: String,
    defaultGoogleName: String
) : ViewModel() {

    val currentProfileState: StateFlow<UiState<PublicProfile?>> =
        directChatRepository.observeCurrentProfile(currentUserId)
            .map<PublicProfile?, UiState<PublicProfile?>> { UiState.Success(it) }
            .catch { error -> emit(unwrapError(error, "Failed to load profile")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val discoverableUsersState: StateFlow<UiState<List<PublicProfile>>> =
        directChatRepository.observeDiscoverableUsers(currentUserId)
            .map<List<PublicProfile>, UiState<List<PublicProfile>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapError(error, "Failed to load users")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val threadsState: StateFlow<UiState<List<ChatThread>>> =
        directChatRepository.observeUserThreads(currentUserId)
            .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapError(error, "Failed to load chats")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val contactsState: StateFlow<UiState<List<UserContact>>> =
        directChatRepository.observeContacts(currentUserId)
            .map<List<UserContact>, UiState<List<UserContact>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapError(error, "Failed to load contacts")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _selectedPeer = MutableStateFlow<PublicProfile?>(null)
    val selectedPeer: StateFlow<PublicProfile?> = _selectedPeer.asStateFlow()

    private val _sandboxRoom = MutableStateFlow<ChatRoom?>(null)
    val sandboxRoom: StateFlow<ChatRoom?> = _sandboxRoom.asStateFlow()

    val activeChatThreadState: StateFlow<ChatThread?> = _selectedPeer
        .flatMapLatest { peer ->
            if (peer == null) {
                flowOf(null)
            } else {
                val chatId = directChatRepository.deterministicChatId(currentUserId, peer.userId)
                directChatRepository.observeChatThread(chatId, currentUserId)
                    .catch { emit(null) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null
        )

    val directMessagesState: StateFlow<UiState<List<DirectChatMessage>>> = _selectedPeer
        .flatMapLatest { peer ->
            if (peer == null) {
                flowOf<UiState<List<DirectChatMessage>>>(UiState.Success(emptyList()))
            } else {
                val chatId = directChatRepository.deterministicChatId(currentUserId, peer.userId)
                directChatRepository.observeDirectMessages(chatId, currentUserId)
                    .map<List<DirectChatMessage>, UiState<List<DirectChatMessage>>> { UiState.Success(it) }
                    .catch { error -> emit(unwrapError(error, "Failed to load messages")) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val sandboxMessages: StateFlow<List<ChatMessageEntity>> = _sandboxRoom
        .flatMapLatest { room ->
            if (room == null) flowOf(emptyList())
            else localChatRepository.observeMessages(room)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val ownerAvatarState: StateFlow<OwnerAvatarState> = ownerPreferences.avatarState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = OwnerAvatarState.DefaultBundledPhoto
        )

    private val _nameInput = MutableStateFlow(defaultGoogleName.take(40))
    val nameInput: StateFlow<String> = _nameInput.asStateFlow()

    private val _statusInput = MutableStateFlow("Available")
    val statusInput: StateFlow<String> = _statusInput.asStateFlow()

    private val _isSavingName = MutableStateFlow(false)
    val isSavingName: StateFlow<Boolean> = _isSavingName.asStateFlow()

    private val _isEditingName = MutableStateFlow(false)
    val isEditingName: StateFlow<Boolean> = _isEditingName.asStateFlow()

    private val _nameError = MutableStateFlow<String?>(null)
    val nameError: StateFlow<String?> = _nameError.asStateFlow()

    private val _messageInput = MutableStateFlow("")
    val messageInput: StateFlow<String> = _messageInput.asStateFlow()

    private val _isEmojiPickerOpen = MutableStateFlow(false)
    val isEmojiPickerOpen: StateFlow<Boolean> = _isEmojiPickerOpen.asStateFlow()

    private val _isOwnerDialogOpen = MutableStateFlow(false)
    val isOwnerDialogOpen: StateFlow<Boolean> = _isOwnerDialogOpen.asStateFlow()

    private val _isMyCodeDialogOpen = MutableStateFlow(false)
    val isMyCodeDialogOpen: StateFlow<Boolean> = _isMyCodeDialogOpen.asStateFlow()

    private val _isConnectDialogOpen = MutableStateFlow(false)
    val isConnectDialogOpen: StateFlow<Boolean> = _isConnectDialogOpen.asStateFlow()

    private val _isScannerDialogOpen = MutableStateFlow(false)
    val isScannerDialogOpen: StateFlow<Boolean> = _isScannerDialogOpen.asStateFlow()

    private val _lookupState = MutableStateFlow<CodeLookupState>(CodeLookupState.Idle)
    val lookupState: StateFlow<CodeLookupState> = _lookupState.asStateFlow()

    private val _photoStatusMessage = MutableStateFlow<String?>(null)
    val photoStatusMessage: StateFlow<String?> = _photoStatusMessage.asStateFlow()

    private val _chatErrorMessage = MutableStateFlow<String?>(null)
    val chatErrorMessage: StateFlow<String?> = _chatErrorMessage.asStateFlow()

    private val _sandboxTypingLabel = MutableStateFlow<String?>(null)
    val sandboxTypingLabel: StateFlow<String?> = _sandboxTypingLabel.asStateFlow()

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    private val _playingVoicePath = MutableStateFlow<String?>(null)
    val playingVoicePath: StateFlow<String?> = _playingVoicePath.asStateFlow()

    private val _alertsEnabled = MutableStateFlow(true)
    val alertsEnabled: StateFlow<Boolean> = _alertsEnabled.asStateFlow()

    private val _alertEvents = MutableSharedFlow<MessageAlertEvent>(extraBufferCapacity = 8)
    val alertEvents: SharedFlow<MessageAlertEvent> = _alertEvents.asSharedFlow()

    private var voiceRecorder: VoiceNoteRecorder? = null
    private val voicePlayer = VoiceNotePlayer()
    private var recordingTimerJob: Job? = null
    private var sandboxReplyJob: Job? = null

    private var initializedThreadsBaseline = false
    private val lastThreadTimestamps = mutableMapOf<String, Long>()

    init {
        viewModelScope.launch {
            localChatRepository.ensureSeeded()
        }
        viewModelScope.launch {
            threadsState.collect { state ->
                if (state is UiState.Success) {
                    val blockedPeers = (contactsState.value as? UiState.Success)?.data
                        ?.filter { it.blocked }
                        ?.map { it.peerId }
                        ?.toSet() ?: emptySet()
                    val threads = state.data
                    if (!initializedThreadsBaseline) {
                        threads.forEach { t ->
                            lastThreadTimestamps[t.id] = t.updatedAt?.toDate()?.time ?: 0L
                        }
                        initializedThreadsBaseline = true
                    } else {
                        for (thread in threads) {
                            val ts = thread.updatedAt?.toDate()?.time ?: 0L
                            val prev = lastThreadTimestamps[thread.id] ?: 0L
                            val isBlocked = thread.blockedBy.isNotEmpty() || thread.lastSenderId in blockedPeers
                            if (ts > prev &&
                                thread.lastSenderId != currentUserId &&
                                thread.lastMessageText.isNotBlank() &&
                                !isBlocked &&
                                _alertsEnabled.value
                            ) {
                                _alertEvents.tryEmit(
                                    MessageAlertEvent(
                                        senderName = thread.lastSenderName.ifBlank { "New Message" },
                                        preview = thread.lastMessageText
                                    )
                                )
                            }
                            lastThreadTimestamps[thread.id] = maxOf(prev, ts)
                        }
                    }
                }
            }
        }
    }

    fun updateNameInput(value: String) {
        _nameInput.value = value
        _nameError.value = null
    }

    fun updateStatusInput(value: String) {
        _statusInput.value = value
    }

    fun startEditingName(currentName: String, currentStatus: String) {
        _nameInput.value = currentName
        _statusInput.value = currentStatus
        _nameError.value = null
        _isEditingName.value = true
    }

    fun cancelEditingName() {
        _isEditingName.value = false
        _nameError.value = null
    }

    fun saveProfileName() {
        val trimmed = _nameInput.value.trim()
        if (trimmed.isEmpty()) {
            _nameError.value = "Please enter your name to continue."
            return
        }
        viewModelScope.launch {
            _isSavingName.value = true
            _nameError.value = null
            directChatRepository.saveDisplayName(trimmed, _statusInput.value)
                .onSuccess {
                    _isEditingName.value = false
                }
                .onFailure { error ->
                    _nameError.value = error.localizedMessage ?: "Failed to save profile"
                }
            _isSavingName.value = false
        }
    }

    fun openPeerChat(peer: PublicProfile) {
        _sandboxRoom.value = null
        _selectedPeer.value = peer
        _isConnectDialogOpen.value = false
        _isScannerDialogOpen.value = false
        _messageInput.value = ""
        _isEmojiPickerOpen.value = false
        _chatErrorMessage.value = null
    }

    fun openSavedContactChat(contact: UserContact) {
        val livePeer = (discoverableUsersState.value as? UiState.Success)?.data
            ?.firstOrNull { it.userId == contact.peerId }
            ?: PublicProfile(
                id = contact.peerId,
                userId = contact.peerId,
                displayName = contact.peerName.ifBlank { "Saved Contact" },
                userCode = contact.peerCode
            )
        openPeerChat(livePeer)
    }

    fun openMyCodeDialog() {
        _isMyCodeDialogOpen.value = true
    }

    fun closeMyCodeDialog() {
        _isMyCodeDialogOpen.value = false
    }

    fun openConnectDialog() {
        _lookupState.value = CodeLookupState.Idle
        _isConnectDialogOpen.value = true
    }

    fun closeConnectDialog() {
        _isConnectDialogOpen.value = false
        _isScannerDialogOpen.value = false
        _lookupState.value = CodeLookupState.Idle
    }

    fun openQrScanner() {
        _isScannerDialogOpen.value = true
    }

    fun closeQrScanner() {
        _isScannerDialogOpen.value = false
    }

    fun lookupFriendByCode(rawCode: String) {
        val normalized = QrCodeHelper.parseQrCodePayload(rawCode) ?: rawCode.trim().uppercase()
        if (!normalized.matches(Regex("^[A-Z0-9]{6}$"))) {
            _lookupState.value = CodeLookupState.Error("Please enter a valid 6-character code.")
            return
        }
        viewModelScope.launch {
            _lookupState.value = CodeLookupState.Loading
            directChatRepository.lookupUserByCode(normalized)
                .onSuccess { peer -> _lookupState.value = CodeLookupState.Found(peer) }
                .onFailure { err ->
                    _lookupState.value = CodeLookupState.Error(
                        err.localizedMessage ?: "No user found for code $normalized"
                    )
                }
        }
    }

    fun handleScannedQrRaw(rawPayload: String) {
        _isScannerDialogOpen.value = false
        val code = QrCodeHelper.parseQrCodePayload(rawPayload)
        if (code == null) {
            _lookupState.value = CodeLookupState.Error("Scanned QR is not a valid PulseChat User Code.")
        } else {
            lookupFriendByCode(code)
        }
    }

    fun handleUploadedQrImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isScannerDialogOpen.value = false
            _lookupState.value = CodeLookupState.Loading
            QrCodeHelper.decodeQrFromUri(context, uri)
                .onSuccess { code ->
                    lookupFriendByCode(code)
                }
                .onFailure { err ->
                    _lookupState.value = CodeLookupState.Error(
                        err.localizedMessage ?: "No valid PulseChat QR code found in that image."
                    )
                }
        }
    }

    fun toggleSaveContact(peer: PublicProfile) {
        val currentSaved = (contactsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.peerId == peer.userId }
            ?.saved == true
        viewModelScope.launch {
            directChatRepository.setContactSaved(peer, !currentSaved)
                .onFailure { err ->
                    _chatErrorMessage.value = err.localizedMessage ?: "Could not update saved contact"
                }
        }
    }

    fun toggleBlockUser(peer: PublicProfile) {
        val currentProfile = (currentProfileState.value as? UiState.Success)?.data
        val currentName = currentProfile?.displayName ?: _nameInput.value.ifBlank { "User" }
        val currentBlocked = (contactsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.peerId == peer.userId }
            ?.blocked == true
        viewModelScope.launch {
            directChatRepository.setUserBlocked(peer, currentName, !currentBlocked)
                .onFailure { err ->
                    _chatErrorMessage.value = err.localizedMessage ?: "Could not update block status"
                }
        }
    }

    fun openSandboxChat(room: ChatRoom) {
        _selectedPeer.value = null
        _sandboxRoom.value = room
        _messageInput.value = ""
        _isEmojiPickerOpen.value = false
        _chatErrorMessage.value = null
    }

    fun closeActiveChat() {
        voicePlayer.stop()
        _playingVoicePath.value = null
        _selectedPeer.value = null
        _sandboxRoom.value = null
        _isEmojiPickerOpen.value = false
        _chatErrorMessage.value = null
    }

    fun updateMessageInput(value: String) {
        _messageInput.value = value
    }

    fun appendEmoji(emoji: String) {
        _messageInput.value += emoji
    }

    fun backspaceInput() {
        val current = _messageInput.value
        if (current.isEmpty()) return
        val start = Character.offsetByCodePoints(current, current.length, -1)
        _messageInput.value = current.substring(0, start)
    }

    fun toggleEmojiPicker() {
        _isEmojiPickerOpen.value = !_isEmojiPickerOpen.value
    }

    fun closeEmojiPicker() {
        _isEmojiPickerOpen.value = false
    }

    fun openOwnerDialog() {
        _photoStatusMessage.value = null
        _isOwnerDialogOpen.value = true
    }

    fun closeOwnerDialog() {
        _isOwnerDialogOpen.value = false
    }

    fun toggleAlertsEnabled() {
        _alertsEnabled.value = !_alertsEnabled.value
    }

    fun dismissChatError() {
        _chatErrorMessage.value = null
    }

    fun sendDirectTextMessage(overrideText: String? = null) {
        val peer = _selectedPeer.value ?: return
        val profile = (currentProfileState.value as? UiState.Success)?.data ?: return
        val text = (overrideText ?: _messageInput.value).trim()
        if (text.isEmpty()) return
        if (overrideText == null) _messageInput.value = ""

        viewModelScope.launch {
            directChatRepository.sendDirectMessage(
                peerUserId = peer.userId,
                senderName = profile.displayName,
                messageType = MessageType.TEXT,
                text = text
            ).onFailure { err ->
                _chatErrorMessage.value = err.localizedMessage ?: "Failed to send message"
            }
        }
    }

    fun sendPickedPhoto(context: Context, uri: Uri) {
        val peer = _selectedPeer.value ?: return
        val profile = (currentProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            MediaAttachmentHelper.copyUriToChatMedia(
                context = context,
                uri = uri,
                fallbackName = "photo_${System.currentTimeMillis()}.jpg",
                fallbackMime = "image/jpeg"
            ).onSuccess { info ->
                directChatRepository.sendDirectMessage(
                    peerUserId = peer.userId,
                    senderName = profile.displayName,
                    messageType = MessageType.IMAGE,
                    text = "Shared a picture",
                    mediaName = info.fileName,
                    mediaMimeType = info.mimeType,
                    mediaSizeBytes = info.sizeBytes,
                    localMediaUri = info.localPath
                ).onFailure { err ->
                    _chatErrorMessage.value = err.localizedMessage ?: "Failed to send picture"
                }
            }.onFailure { err ->
                _chatErrorMessage.value = err.localizedMessage ?: "Could not load selected picture"
            }
        }
    }

    fun sendPickedDocument(context: Context, uri: Uri) {
        val peer = _selectedPeer.value ?: return
        val profile = (currentProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            MediaAttachmentHelper.copyUriToChatMedia(
                context = context,
                uri = uri,
                fallbackName = "document_${System.currentTimeMillis()}",
                fallbackMime = "application/octet-stream"
            ).onSuccess { info ->
                directChatRepository.sendDirectMessage(
                    peerUserId = peer.userId,
                    senderName = profile.displayName,
                    messageType = MessageType.DOCUMENT,
                    text = "Shared a document",
                    mediaName = info.fileName,
                    mediaMimeType = info.mimeType,
                    mediaSizeBytes = info.sizeBytes,
                    localMediaUri = info.localPath
                ).onFailure { err ->
                    _chatErrorMessage.value = err.localizedMessage ?: "Failed to send document"
                }
            }.onFailure { err ->
                _chatErrorMessage.value = err.localizedMessage ?: "Could not load selected document"
            }
        }
    }

    fun startVoiceRecording(context: Context) {
        if (_isRecordingVoice.value) return
        val recorder = VoiceNoteRecorder(context.applicationContext)
        recorder.startRecording()
            .onSuccess {
                voiceRecorder = recorder
                _isRecordingVoice.value = true
                _recordingSeconds.value = 0
                recordingTimerJob?.cancel()
                recordingTimerJob = viewModelScope.launch {
                    while (true) {
                        delay(1_000L)
                        _recordingSeconds.value += 1
                    }
                }
            }
            .onFailure { err ->
                Log.e(TAG, "Voice recording start failed", err)
                _chatErrorMessage.value = err.localizedMessage ?: "Microphone unavailable"
            }
    }

    fun stopAndSendVoiceRecording() {
        if (!_isRecordingVoice.value) return
        recordingTimerJob?.cancel()
        val durationSec = _recordingSeconds.value.coerceAtLeast(1).toLong()
        _isRecordingVoice.value = false
        _recordingSeconds.value = 0

        val recorder = voiceRecorder ?: return
        voiceRecorder = null
        val peer = _selectedPeer.value ?: run {
            recorder.stopSilently()
            return
        }
        val profile = (currentProfileState.value as? UiState.Success)?.data ?: run {
            recorder.stopSilently()
            return
        }

        recorder.stopRecording()
            .onSuccess { info ->
                viewModelScope.launch {
                    directChatRepository.sendDirectMessage(
                        peerUserId = peer.userId,
                        senderName = profile.displayName,
                        messageType = MessageType.VOICE,
                        text = "Voice message (${durationSec}s)",
                        mediaName = info.fileName,
                        mediaMimeType = info.mimeType,
                        mediaSizeBytes = info.sizeBytes,
                        voiceDurationSec = durationSec,
                        localMediaUri = info.localPath
                    ).onFailure { err ->
                        _chatErrorMessage.value = err.localizedMessage ?: "Failed to send voice message"
                    }
                }
            }
            .onFailure { err ->
                _chatErrorMessage.value = err.localizedMessage ?: "Could not save voice message"
            }
    }

    fun cancelVoiceRecording() {
        recordingTimerJob?.cancel()
        _isRecordingVoice.value = false
        _recordingSeconds.value = 0
        voiceRecorder?.stopSilently()
        voiceRecorder = null
    }

    fun toggleVoicePlayback(localPath: String) {
        voicePlayer.togglePlay(localPath) { playing ->
            _playingVoicePath.value = playing
        }
    }

    fun toggleDirectReaction(message: DirectChatMessage, emoji: String) {
        viewModelScope.launch {
            directChatRepository.toggleReaction(
                chatId = message.chatId,
                messageId = message.id,
                currentEmoji = message.reactionEmoji,
                tappedEmoji = emoji
            )
        }
    }

    // Sandbox AI / Group Chat actions
    fun sendSandboxMessage(overrideText: String? = null) {
        val room = _sandboxRoom.value ?: return
        val textToSend = (overrideText ?: _messageInput.value).trim()
        if (textToSend.isEmpty()) return
        if (overrideText == null) _messageInput.value = ""

        sandboxReplyJob?.cancel()
        sandboxReplyJob = viewModelScope.launch {
            val history = localChatRepository.sendUserMessage(room, textToSend)
            when (room) {
                ChatRoom.AI_FRIEND -> {
                    _sandboxTypingLabel.value = "Nova AI is typing…"
                    try {
                        localChatRepository.fetchAiFriendReply(textToSend, history)
                    } finally {
                        _sandboxTypingLabel.value = null
                    }
                }
                ChatRoom.GROUP_CHAT -> {
                    val replies = localChatRepository.fetchGroupReplies(textToSend, history)
                    try {
                        for (reply in replies) {
                            _sandboxTypingLabel.value = "${reply.senderName} is typing…"
                            delay(reply.delayMillis)
                            localChatRepository.insertGroupReply(reply)
                        }
                    } finally {
                        _sandboxTypingLabel.value = null
                    }
                }
            }
        }
    }

    fun toggleSandboxReaction(message: ChatMessageEntity, emoji: String) {
        viewModelScope.launch {
            localChatRepository.toggleReaction(message.id, message.reactionEmoji, emoji)
        }
    }

    fun clearSandboxChat() {
        val room = _sandboxRoom.value ?: return
        sandboxReplyJob?.cancel()
        _sandboxTypingLabel.value = null
        viewModelScope.launch {
            localChatRepository.clearAndReseed(room)
        }
    }

    fun simulateGroupPing() {
        _selectedPeer.value = null
        _sandboxRoom.value = ChatRoom.GROUP_CHAT
        sandboxReplyJob?.cancel()
        sandboxReplyJob = viewModelScope.launch {
            val replies = localChatRepository.fetchGroupReplies("hey anyone here", sandboxMessages.value)
            try {
                for (reply in replies) {
                    _sandboxTypingLabel.value = "${reply.senderName} is typing…"
                    delay(reply.delayMillis)
                    localChatRepository.insertGroupReply(reply)
                }
            } finally {
                _sandboxTypingLabel.value = null
            }
        }
    }

    fun onOwnerPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            ownerPreferences.savePickedPhoto(uri)
                .onSuccess { _photoStatusMessage.value = "TAJ's photo updated from gallery" }
                .onFailure { _photoStatusMessage.value = "Could not load selected image" }
        }
    }

    fun toggleOwnerPlaceholder(usePlaceholder: Boolean) {
        viewModelScope.launch {
            ownerPreferences.setUsePlaceholder(usePlaceholder)
            _photoStatusMessage.value = if (usePlaceholder) {
                "Showing circular placeholder"
            } else {
                "Restored TAJ's photo"
            }
        }
    }

    suspend fun prepareSignOut() {
        directChatRepository.setOnlineStatus(false)
    }

    override fun onCleared() {
        super.onCleared()
        voiceRecorder?.stopSilently()
        voicePlayer.stop()
    }

    private fun <T> unwrapError(error: Throwable, fallback: String): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, fallback, root)
        return UiState.Error(root.localizedMessage ?: fallback)
    }

    companion object {
        private const val TAG = "LiveChatVM"
        private const val STOP_TIMEOUT_MS = 5_000L

        fun create(
            context: Context,
            databaseId: String,
            currentUserId: String,
            defaultGoogleName: String
        ): LiveChatViewModel {
            val appContext = context.applicationContext
            val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance(databaseId)
            val directRepo = DirectChatRepository(firestore)
            val localRepo = ChatRepository(
                dao = AppDatabase.getInstance(appContext).chatMessageDao(),
                aiRepository = PlaceholderAiRepository()
            )
            val ownerPrefs = OwnerPreferences(appContext)
            return LiveChatViewModel(
                directChatRepository = directRepo,
                localChatRepository = localRepo,
                ownerPreferences = ownerPrefs,
                currentUserId = currentUserId,
                defaultGoogleName = defaultGoogleName
            )
        }
    }
}
