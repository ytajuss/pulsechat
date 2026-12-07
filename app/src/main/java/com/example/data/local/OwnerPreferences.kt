package com.example.data.local

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.ownerDataStore: DataStore<Preferences> by preferencesDataStore(name = "owner_profile")

sealed interface OwnerAvatarState {
    data class CustomPhoto(val filePath: String) : OwnerAvatarState
    data object DefaultBundledPhoto : OwnerAvatarState
    data object MonogramPlaceholder : OwnerAvatarState
}

class OwnerPreferences(private val context: Context) {
    private object Keys {
        val PHOTO_PATH = stringPreferencesKey("owner_photo_path")
        val USE_PLACEHOLDER = booleanPreferencesKey("use_placeholder")
    }

    val avatarState: Flow<OwnerAvatarState> = context.ownerDataStore.data.map { prefs ->
        val usePlaceholder = prefs[Keys.USE_PLACEHOLDER] ?: false
        val savedPath = prefs[Keys.PHOTO_PATH]
        when {
            usePlaceholder -> OwnerAvatarState.MonogramPlaceholder
            !savedPath.isNullOrBlank() && File(savedPath).exists() ->
                OwnerAvatarState.CustomPhoto(savedPath)
            else -> OwnerAvatarState.DefaultBundledPhoto
        }
    }

    suspend fun savePickedPhoto(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = File(context.filesDir, "owner_avatar_${System.currentTimeMillis()}.jpg")
            // Remove older custom avatar files to keep app storage tidy
            context.filesDir.listFiles { file ->
                file.name.startsWith("owner_avatar_") && file.name.endsWith(".jpg")
            }?.forEach { old ->
                if (old.absolutePath != destFile.absolutePath) {
                    old.delete()
                }
            }

            val input = context.contentResolver.openInputStream(uri)
                ?: error("Unable to open selected image")
            input.use { stream ->
                destFile.outputStream().use { out ->
                    stream.copyTo(out)
                }
            }

            context.ownerDataStore.edit { prefs ->
                prefs[Keys.PHOTO_PATH] = destFile.absolutePath
                prefs[Keys.USE_PLACEHOLDER] = false
            }
            destFile.absolutePath
        }
    }

    suspend fun setUsePlaceholder(usePlaceholder: Boolean) {
        context.ownerDataStore.edit { prefs ->
            prefs[Keys.USE_PLACEHOLDER] = usePlaceholder
            if (usePlaceholder) {
                prefs.remove(Keys.PHOTO_PATH)
            }
        }
    }
}
