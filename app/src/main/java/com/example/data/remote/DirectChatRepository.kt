package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.qr.QrCodeHelper
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DirectChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun deterministicChatId(uidA: String, uidB: String): String =
        listOf(uidA, uidB).sorted().joinToString("_")

    fun observeCurrentProfile(userId: String): Flow<PublicProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "publicProfiles/$uid"
        emitAll(
            db.collection("publicProfiles").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PublicProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeDiscoverableUsers(currentUid: String): Flow<List<PublicProfile>> = flow {
        val uid = requireUserId()
        check(uid == currentUid) { "Signed-in user mismatch" }
        val path = "publicProfiles"
        emitAll(
            db.collection("publicProfiles")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublicProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.userId != currentUid && it.displayName.isNotBlank() }
                        .sortedWith(
                            compareByDescending<PublicProfile> { it.online }
                                .thenBy { it.displayName.lowercase() }
                        )
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeContacts(currentUid: String): Flow<List<UserContact>> = flow {
        val uid = requireUserId()
        check(uid == currentUid) { "Signed-in user mismatch" }
        val path = "users/$uid/contacts"
        emitAll(
            db.collection("users").document(uid).collection("contacts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserContact::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.peerName.lowercase() }
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUserThreads(currentUid: String): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        check(uid == currentUid) { "Signed-in user mismatch" }
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantIds", currentUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatThread::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeChatThread(chatId: String, currentUid: String): Flow<ChatThread?> = flow {
        val uid = requireUserId()
        check(uid == currentUid) { "Signed-in user mismatch" }
        val path = "chats/$chatId"
        emitAll(
            db.collection("chats").document(chatId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            ChatThread::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    // Ignore initial non-existent document get error if thread hasn't been created yet
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        emit(null)
                    } else {
                        unwrapAndLog(error, OperationType.GET, path, uid)
                        throw error
                    }
                }
        )
    }

    fun observeDirectMessages(chatId: String, currentUid: String): Flow<List<DirectChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == currentUid) { "Signed-in user mismatch" }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantIds", currentUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DirectChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveDisplayName(
        displayName: String,
        statusText: String = "Available"
    ): Result<Unit> {
        val trimmedName = displayName.trim().take(40)
        val trimmedStatus = statusText.trim().take(80).ifEmpty { "Available" }
        var docPath = "publicProfiles"
        return try {
            require(trimmedName.isNotEmpty()) { "Please enter a name (1–40 characters)." }
            val uid = requireUserId()
            val docRef = db.collection("publicProfiles").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            val code = existing.getString("userCode")?.takeIf { it.matches(Regex("^[A-Z0-9]{6}$")) }
                ?: QrCodeHelper.generateUserCodeFromUid(uid)

            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to trimmedName,
                        "online" to true,
                        "statusText" to trimmedStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to trimmedName,
                        "userCode" to code,
                        "online" to true,
                        "discoverable" to true,
                        "statusText" to trimmedStatus,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Keep /userCodes/{code} lookup doc synced
            val codeRef = db.collection("userCodes").document(code)
            docPath = codeRef.path
            val codeSnap = codeRef.get().await()
            if (codeSnap.exists()) {
                codeRef.update(
                    mapOf(
                        "displayName" to trimmedName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                codeRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to trimmedName,
                        "userCode" to code,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun lookupUserByCode(rawCode: String): Result<PublicProfile> {
        val code = rawCode.trim().uppercase()
        var opPath = "userCodes/$code"
        return try {
            val uid = requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{6}$"))) { "Enter a valid 6-character code." }
            val lookupSnap = db.collection("userCodes").document(code).get().await()
            if (!lookupSnap.exists()) {
                return Result.failure(IllegalArgumentException("No user found with code $code"))
            }
            val lookup = lookupSnap.toObject(
                UserCodeLookup::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalArgumentException("Invalid code record"))

            if (lookup.userId == uid) {
                return Result.failure(IllegalArgumentException("That is your own User Code!"))
            }

            opPath = "publicProfiles/${lookup.userId}"
            val profileSnap = db.collection("publicProfiles").document(lookup.userId).get().await()
            val profile = profileSnap.toObject(
                PublicProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: PublicProfile(
                userId = lookup.userId,
                displayName = lookup.displayName,
                userCode = lookup.userCode
            )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, opPath)
            Result.failure(e)
        }
    }

    suspend fun setContactSaved(peer: PublicProfile, saved: Boolean): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            require(peer.userId.isNotBlank() && peer.userId != uid)
            val contactRef = db.collection("users").document(uid)
                .collection("contacts").document(peer.userId)
            docPath = contactRef.path
            val snap = contactRef.get().await()
            if (snap.exists()) {
                contactRef.update(
                    mapOf(
                        "peerName" to peer.displayName.take(40),
                        "peerCode" to peer.userCode.take(6),
                        "saved" to saved,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                contactRef.set(
                    mapOf(
                        "peerId" to peer.userId,
                        "peerName" to peer.displayName.take(40),
                        "peerCode" to peer.userCode.take(6),
                        "saved" to saved,
                        "blocked" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setUserBlocked(
        peer: PublicProfile,
        currentUserName: String,
        blocked: Boolean
    ): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            require(peer.userId.isNotBlank() && peer.userId != uid)

            // 1. Update private contact record
            val contactRef = db.collection("users").document(uid)
                .collection("contacts").document(peer.userId)
            docPath = contactRef.path
            val snap = contactRef.get().await()
            if (snap.exists()) {
                contactRef.update(
                    mapOf(
                        "peerName" to peer.displayName.take(40),
                        "peerCode" to peer.userCode.take(6),
                        "blocked" to blocked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                contactRef.set(
                    mapOf(
                        "peerId" to peer.userId,
                        "peerName" to peer.displayName.take(40),
                        "peerCode" to peer.userCode.take(6),
                        "saved" to false,
                        "blocked" to blocked,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 2. Enforce block on /chats/{chatId}.blockedBy so Firestore rejects messages from blocked peer
            val chatId = deterministicChatId(uid, peer.userId)
            val participants = listOf(uid, peer.userId).sorted()
            val chatRef = db.collection("chats").document(chatId)
            docPath = chatRef.path
            val chatSnap = try {
                chatRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (chatSnap != null && chatSnap.exists()) {
                val existingBlocked = (chatSnap.get("blockedBy") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.toMutableSet() ?: mutableSetOf()
                if (blocked) existingBlocked.add(uid) else existingBlocked.remove(uid)
                chatRef.update(
                    mapOf(
                        "blockedBy" to existingBlocked.toList(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (blocked) {
                chatRef.set(
                    mapOf(
                        "participantIds" to participants,
                        "blockedBy" to listOf(uid),
                        "lastMessageText" to "",
                        "lastSenderId" to uid,
                        "lastSenderName" to currentUserName.trim().take(40).ifEmpty { "User" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        var docPath = "publicProfiles"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val docRef = db.collection("publicProfiles").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "online" to online,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendDirectMessage(
        peerUserId: String,
        senderName: String,
        messageType: MessageType,
        text: String,
        mediaName: String? = null,
        mediaMimeType: String? = null,
        mediaSizeBytes: Long? = null,
        voiceDurationSec: Long? = null,
        localMediaUri: String? = null
    ): Result<Unit> {
        var opPath = "chats"
        return try {
            val uid = requireUserId()
            require(peerUserId.isNotBlank() && peerUserId != uid) { "Invalid recipient user." }
            val cleanSenderName = senderName.trim().take(40).ifEmpty { "User" }
            val cleanText = text.trim().take(2000)
            require(cleanText.isNotEmpty() || mediaName != null) { "Message cannot be empty." }

            val participants = listOf(uid, peerUserId).sorted()
            val chatId = deterministicChatId(uid, peerUserId)
            val previewText = when (messageType) {
                MessageType.TEXT -> cleanText.take(1000)
                MessageType.IMAGE -> "📷 ${mediaName ?: "Photo"}"
                MessageType.DOCUMENT -> "📄 ${mediaName ?: "Document"}"
                MessageType.VOICE -> "🎤 Voice (${voiceDurationSec ?: 0}s)"
            }.take(1000)

            val chatRef = db.collection("chats").document(chatId)
            opPath = chatRef.path
            val chatSnapshot = try {
                chatRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (chatSnapshot != null && chatSnapshot.exists()) {
                val blockedBy = (chatSnapshot.get("blockedBy") as? List<*>) ?: emptyList<Any>()
                if (blockedBy.isNotEmpty()) {
                    return Result.failure(IllegalStateException("Messaging is disabled because one of you has blocked this chat."))
                }
                chatRef.update(
                    mapOf(
                        "lastMessageText" to previewText,
                        "lastSenderId" to uid,
                        "lastSenderName" to cleanSenderName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                chatRef.set(
                    mapOf(
                        "participantIds" to participants,
                        "blockedBy" to emptyList<String>(),
                        "lastMessageText" to previewText,
                        "lastSenderId" to uid,
                        "lastSenderName" to cleanSenderName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val messageRef = chatRef.collection("messages").document()
            opPath = messageRef.path
            val messagePayload = mapOf(
                "chatId" to chatId,
                "senderId" to uid,
                "senderName" to cleanSenderName,
                "participantIds" to participants,
                "messageType" to messageType.name,
                "text" to cleanText,
                "mediaName" to mediaName?.take(200),
                "mediaMimeType" to mediaMimeType?.take(100),
                "mediaSizeBytes" to mediaSizeBytes?.coerceIn(0L, 104_857_600L),
                "voiceDurationSec" to voiceDurationSec?.coerceIn(0L, 600L),
                "localMediaUri" to localMediaUri?.take(500),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            messageRef.set(messagePayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, opPath)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        chatId: String,
        messageId: String,
        currentEmoji: String?,
        tappedEmoji: String
    ): Result<Unit> {
        var docPath = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            require(chatId.isNotBlank() && messageId.isNotBlank())
            val msgRef = db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
            docPath = msgRef.path
            val value: Any = if (currentEmoji == tappedEmoji) {
                FieldValue.delete()
            } else {
                tappedEmoji.take(16)
            }
            msgRef.update(mapOf("reactionEmoji" to value)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun unwrapAndLog(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
