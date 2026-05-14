package com.aivar.audiobookagent.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.aivar.audiobookagent.utils.ChunkMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class AppSettings(
    val voiceName: String = "",
    val rate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val volume: Float = 1.0f,
    val autoPlayNext: Boolean = true,
    val highlightSentences: Boolean = true,
    val chunkMode: ChunkMode = ChunkMode.SENTENCE
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val RATE = floatPreferencesKey("rate")
        val PITCH = floatPreferencesKey("pitch")
        val VOLUME = floatPreferencesKey("volume")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val HIGHLIGHT_SENTENCES = booleanPreferencesKey("highlight_sentences")
        val CHUNK_MODE = stringPreferencesKey("chunk_mode")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            voiceName = prefs[Keys.VOICE_NAME] ?: "",
            rate = prefs[Keys.RATE] ?: 1.0f,
            pitch = prefs[Keys.PITCH] ?: 1.0f,
            volume = prefs[Keys.VOLUME] ?: 1.0f,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            highlightSentences = prefs[Keys.HIGHLIGHT_SENTENCES] ?: true,
            chunkMode = ChunkMode.valueOf(prefs[Keys.CHUNK_MODE] ?: ChunkMode.SENTENCE.name)
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                voiceName = prefs[Keys.VOICE_NAME] ?: "",
                rate = prefs[Keys.RATE] ?: 1.0f,
                pitch = prefs[Keys.PITCH] ?: 1.0f,
                volume = prefs[Keys.VOLUME] ?: 1.0f,
                autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
                highlightSentences = prefs[Keys.HIGHLIGHT_SENTENCES] ?: true,
                chunkMode = ChunkMode.valueOf(prefs[Keys.CHUNK_MODE] ?: ChunkMode.SENTENCE.name)
            )
            val updated = transform(current)
            prefs[Keys.VOICE_NAME] = updated.voiceName
            prefs[Keys.RATE] = updated.rate
            prefs[Keys.PITCH] = updated.pitch
            prefs[Keys.VOLUME] = updated.volume
            prefs[Keys.AUTO_PLAY_NEXT] = updated.autoPlayNext
            prefs[Keys.HIGHLIGHT_SENTENCES] = updated.highlightSentences
            prefs[Keys.CHUNK_MODE] = updated.chunkMode.name
        }
    }
}
