package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class CopiedMediaInfo(
    val localPath: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

object MediaAttachmentHelper {

    suspend fun copyUriToChatMedia(
        context: Context,
        uri: Uri,
        fallbackName: String,
        fallbackMime: String
    ): Result<CopiedMediaInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: fallbackMime
            var displayName = fallbackName
            var fileSize = 0L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: fallbackName
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            fileSize = cursor.getLong(sizeIdx)
                        }
                    }
                }

            val mediaDir = File(context.filesDir, "chat_media").apply { mkdirs() }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val destFile = File(mediaDir, "${System.currentTimeMillis()}_$safeName")

            val input = resolver.openInputStream(uri)
                ?: error("Could not read selected file")
            input.use { inStream ->
                destFile.outputStream().use { outStream ->
                    inStream.copyTo(outStream)
                }
            }

            if (fileSize <= 0L) {
                fileSize = destFile.length()
            }

            CopiedMediaInfo(
                localPath = destFile.absolutePath,
                fileName = displayName,
                mimeType = mimeType,
                sizeBytes = fileSize
            )
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format("%.1f MB", mb)
    }
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startMillis: Long = 0L

    fun startRecording(): Result<File> = runCatching {
        stopSilently()
        val mediaDir = File(context.filesDir, "chat_media").apply { mkdirs() }
        val file = File(mediaDir, "voice_${System.currentTimeMillis()}.m4a")
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mediaRecorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(96000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mediaRecorder
        outputFile = file
        startMillis = System.currentTimeMillis()
        file
    }

    fun stopRecording(): Result<CopiedMediaInfo> = runCatching {
        val activeRecorder = recorder ?: error("Recorder not active")
        val file = outputFile ?: error("Missing voice file")
        val elapsedSec = ((System.currentTimeMillis() - startMillis) / 1000L).coerceAtLeast(1L)
        activeRecorder.apply {
            stop()
            release()
        }
        recorder = null
        outputFile = null
        CopiedMediaInfo(
            localPath = file.absolutePath,
            fileName = "voice_${elapsedSec}s.m4a",
            mimeType = "audio/mp4",
            sizeBytes = file.length()
        )
    }.onFailure {
        stopSilently()
    }

    fun stopSilently() {
        try {
            recorder?.release()
        } catch (e: Exception) {
            Log.w("VoiceRecorder", "Release error: ${e.message}")
        } finally {
            recorder = null
        }
    }
}

class VoiceNotePlayer {
    private var player: MediaPlayer? = null
    private var currentPath: String? = null

    fun togglePlay(
        filePath: String,
        onStateChange: (playingPath: String?) -> Unit
    ) {
        if (currentPath == filePath && player?.isPlaying == true) {
            stop()
            onStateChange(null)
            return
        }
        stop()
        try {
            val file = File(filePath)
            if (!file.exists()) {
                onStateChange(null)
                return
            }
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                    onStateChange(null)
                }
                prepare()
                start()
            }
            player = mp
            currentPath = filePath
            onStateChange(filePath)
        } catch (e: Exception) {
            Log.e("VoicePlayer", "Playback failed", e)
            stop()
            onStateChange(null)
        }
    }

    fun stop() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        currentPath = null
    }
}
