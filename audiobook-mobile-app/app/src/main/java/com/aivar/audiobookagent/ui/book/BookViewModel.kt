package com.aivar.audiobookagent.ui.book

import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.aivar.audiobookagent.data.entity.Book
import com.aivar.audiobookagent.data.entity.Chapter
import com.aivar.audiobookagent.data.repository.BookRepository
import com.aivar.audiobookagent.data.settings.AppSettings
import com.aivar.audiobookagent.data.settings.SettingsRepository
import com.aivar.audiobookagent.tts.TTSEngine
import com.aivar.audiobookagent.utils.ChunkMode
import com.aivar.audiobookagent.utils.TextSplitter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

enum class PlayerState { IDLE, PLAYING, PAUSED }

data class BookUiState(
    val book: Book? = null,
    val chapters: List<Chapter> = emptyList(),
    val activeChapter: Chapter? = null,
    val sentences: List<String> = emptyList(),
    val paragraphSentences: List<List<String>> = emptyList(),
    val currentSentenceIndex: Int = 0,
    val playerState: PlayerState = PlayerState.IDLE,
    val settings: AppSettings = AppSettings(),
    val isLoading: Boolean = true,
    // Sleep timer: 0 = no active timer; >0 = epoch-ms when playback will stop.
    val sleepTimerEndsAtMs: Long = 0L,
    val sleepTimerMinutes: Int = 0
)

@HiltViewModel
class BookViewModel @Inject constructor(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
    private val settingsRepository: SettingsRepository
) : AndroidViewModel(application) {

    private val bookId: String = savedStateHandle["bookId"] ?: ""

    private val _uiState = MutableStateFlow(BookUiState())
    val uiState: StateFlow<BookUiState> = _uiState.asStateFlow()

    private val ttsEngine = TTSEngine(application.applicationContext)
    private var ttsReady = false
    private var sleepTimerJob: Job? = null

    private val mediaSession = MediaSession(application, "AudiobookSession").also { session ->
        session.setCallback(object : MediaSession.Callback() {
            // Called by Android when headphone button pressed while paused/stopped
            override fun onPlay() { togglePlay() }
            // Called by Android when headphone button pressed while playing
            override fun onPause() { togglePlay() }
        }, Handler(Looper.getMainLooper()))
        session.setPlaybackState(buildPlaybackState(PlaybackState.STATE_STOPPED))
        session.isActive = true
    }

    init {
        initTTS()
        loadData()
        // Keep MediaSession PlaybackState in sync so Android routes button events correctly
        viewModelScope.launch {
            _uiState.map { it.playerState }.distinctUntilChanged().collect { state ->
                mediaSession.setPlaybackState(buildPlaybackState(when (state) {
                    PlayerState.PLAYING -> PlaybackState.STATE_PLAYING
                    PlayerState.PAUSED  -> PlaybackState.STATE_PAUSED
                    PlayerState.IDLE    -> PlaybackState.STATE_STOPPED
                }))
            }
        }
    }

    private fun buildPlaybackState(state: Int): PlaybackState =
        PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE
            )
            .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)
            .build()

    private val audioManager =
        application.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        .setOnAudioFocusChangeListener({ focusChange ->
            // Pause on any audio focus loss (phone call, navigation, other apps).
            // No auto-resume — user must press play again manually.
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    if (_uiState.value.playerState == PlayerState.PLAYING) {
                        ttsEngine.pause()
                        _uiState.update { it.copy(playerState = PlayerState.PAUSED) }
                    }
                }
            }
        }, Handler(Looper.getMainLooper()))
        .build()

    private fun requestAudioFocus() {
        audioManager.requestAudioFocus(audioFocusRequest)
    }

    private fun abandonAudioFocus() {
        audioManager.abandonAudioFocusRequest(audioFocusRequest)
    }

    private fun initTTS() {
        ttsEngine.onSentenceStart = { index ->
            _uiState.update { it.copy(currentSentenceIndex = index) }
        }
        ttsEngine.onEnd = {
            val state = _uiState.value
            val settings = state.settings
            if (settings.autoPlayNext) {
                val currentIndex = state.chapters.indexOfFirst { it.id == state.activeChapter?.id }
                val nextNonEmpty = (currentIndex + 1 until state.chapters.size).firstOrNull { idx ->
                    state.chapters[idx].body.isNotBlank()
                }
                if (nextNonEmpty != null) {
                    viewModelScope.launch {
                        selectChapterInternal(state.chapters[nextNonEmpty], autoPlay = true)
                    }
                } else {
                    abandonAudioFocus()
                    _uiState.update { it.copy(playerState = PlayerState.IDLE) }
                }
            } else {
                abandonAudioFocus()
                _uiState.update { it.copy(playerState = PlayerState.IDLE) }
            }
        }
        ttsEngine.onError = {
            abandonAudioFocus()
            _uiState.update { it.copy(playerState = PlayerState.IDLE) }
        }

        ttsEngine.initialize {
            ttsReady = true
            // Apply saved settings
            val current = _uiState.value.settings
            ttsEngine.speechRate = current.rate
            ttsEngine.pitch = current.pitch
            ttsEngine.volume = current.volume
            ttsEngine.voiceName = current.voiceName.ifBlank { null }
        }
    }

    private fun loadData() {
        viewModelScope.launch {
            combine(
                repository.getAllBooks().map { books -> books.find { it.id == bookId } },
                repository.getChaptersByBookId(bookId),
                settingsRepository.settings
            ) { book, chapters, settings ->
                Triple(book, chapters, settings)
            }.collect { (book, chapters, settings) ->
                val currentActiveId = _uiState.value.activeChapter?.id
                val activeChapter = if (currentActiveId != null) {
                    chapters.find { it.id == currentActiveId }
                } else {
                    val lastReadId = book?.lastReadChapterId
                    if (lastReadId != null) chapters.find { it.id == lastReadId } else chapters.firstOrNull()
                }

                val strippedBody = if (activeChapter != null)
                    TextSplitter.stripDoubleQuotes(activeChapter.body) else ""
                val sentences = if (activeChapter != null)
                    TextSplitter.splitText(strippedBody, settings.chunkMode)
                else emptyList()
                val paragraphSentences = if (activeChapter != null)
                    TextSplitter.splitTextByParagraphs(strippedBody, settings.chunkMode)
                else emptyList()

                // Apply TTS settings changes
                ttsEngine.speechRate = settings.rate
                ttsEngine.pitch = settings.pitch
                ttsEngine.volume = settings.volume
                if (settings.voiceName.isNotBlank()) {
                    ttsEngine.voiceName = settings.voiceName
                }

                _uiState.update { current ->
                    val isFirstLoad = current.isLoading
                    val savedIndex = if (isFirstLoad && activeChapter?.id == book?.lastReadChapterId) {
                        (book?.lastReadPosition ?: 0).coerceIn(0, (sentences.size - 1).coerceAtLeast(0))
                    } else {
                        current.currentSentenceIndex
                    }
                    current.copy(
                        book = book,
                        chapters = chapters,
                        activeChapter = activeChapter,
                        sentences = sentences,
                        paragraphSentences = paragraphSentences,
                        currentSentenceIndex = savedIndex,
                        settings = settings,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun selectChapter(chapter: Chapter) {
        viewModelScope.launch {
            selectChapterInternal(chapter, autoPlay = false)
        }
    }

    private suspend fun selectChapterInternal(chapter: Chapter, autoPlay: Boolean) {
        ttsEngine.stop()
        val settings = _uiState.value.settings
        val strippedBody = TextSplitter.stripDoubleQuotes(chapter.body)
        val sentences = TextSplitter.splitText(strippedBody, settings.chunkMode)
        val paragraphSentences = TextSplitter.splitTextByParagraphs(strippedBody, settings.chunkMode)

        _uiState.update {
            it.copy(
                activeChapter = chapter,
                sentences = sentences,
                paragraphSentences = paragraphSentences,
                currentSentenceIndex = 0,
                playerState = if (autoPlay) PlayerState.PLAYING else PlayerState.IDLE
            )
        }

        repository.updateLastRead(bookId, chapter.id, 0)

        if (autoPlay && ttsReady) {
            requestAudioFocus()
            ttsEngine.play(sentences.map { TextSplitter.sanitizeForTTS(it) }, 0)
        }
    }

    fun togglePlay() {
        val state = _uiState.value
        when (state.playerState) {
            PlayerState.IDLE -> {
                if (state.sentences.isEmpty()) return
                requestAudioFocus()
                _uiState.update { it.copy(playerState = PlayerState.PLAYING) }
                // Sentences in state are display-clean; sanitize per-sentence for TTS
                ttsEngine.play(
                    state.sentences.map { TextSplitter.sanitizeForTTS(it) },
                    state.currentSentenceIndex
                )
            }
            PlayerState.PLAYING -> {
                val chapter = state.activeChapter
                val rewindedIdx = (state.currentSentenceIndex - 2).coerceAtLeast(0)
                _uiState.update { it.copy(playerState = PlayerState.PAUSED) }
                ttsEngine.pause()
                if (chapter != null) {
                    viewModelScope.launch {
                        repository.updateLastRead(bookId, chapter.id, rewindedIdx)
                    }
                }
            }
            PlayerState.PAUSED -> {
                requestAudioFocus()
                _uiState.update { it.copy(playerState = PlayerState.PLAYING) }
                ttsEngine.resume()
            }
        }
    }

    fun stop() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        ttsEngine.stop()
        abandonAudioFocus()
        _uiState.update { it.copy(playerState = PlayerState.IDLE, currentSentenceIndex = 0, sleepTimerEndsAtMs = 0L, sleepTimerMinutes = 0) }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes <= 0) {
            _uiState.update { it.copy(sleepTimerEndsAtMs = 0L, sleepTimerMinutes = 0) }
            return
        }
        val endsAt = System.currentTimeMillis() + minutes * 60_000L
        _uiState.update { it.copy(sleepTimerEndsAtMs = endsAt, sleepTimerMinutes = minutes) }
        sleepTimerJob = viewModelScope.launch {
            delay(minutes * 60_000L)
            sleepTimerFired()
        }
    }

    private fun sleepTimerFired() {
        val state = _uiState.value
        val chapter = state.activeChapter
        val rewindedIdx = (state.currentSentenceIndex - 2).coerceAtLeast(0)
        sleepTimerJob = null
        ttsEngine.stop()
        abandonAudioFocus()
        if (chapter != null) {
            viewModelScope.launch {
                repository.updateLastRead(bookId, chapter.id, rewindedIdx)
            }
        }
        _uiState.update {
            it.copy(
                playerState = PlayerState.IDLE,
                currentSentenceIndex = rewindedIdx,
                sleepTimerEndsAtMs = 0L,
                sleepTimerMinutes = 0
            )
        }
    }

    fun nextSentence() {
        val state = _uiState.value
        val nextIdx = (state.currentSentenceIndex + 1).coerceAtMost(state.sentences.size - 1)
        if (state.playerState == PlayerState.PLAYING) {
            ttsEngine.seekTo(nextIdx)
        } else {
            _uiState.update { it.copy(currentSentenceIndex = nextIdx) }
        }
    }

    fun prevSentence() {
        val state = _uiState.value
        val prevIdx = (state.currentSentenceIndex - 1).coerceAtLeast(0)
        if (state.playerState == PlayerState.PLAYING) {
            ttsEngine.seekTo(prevIdx)
        } else {
            _uiState.update { it.copy(currentSentenceIndex = prevIdx) }
        }
    }

    fun nextChapter() {
        val state = _uiState.value
        val currentIndex = state.chapters.indexOfFirst { it.id == state.activeChapter?.id }
        if (currentIndex >= 0 && currentIndex < state.chapters.size - 1) {
            selectChapter(state.chapters[currentIndex + 1])
        }
    }

    fun prevChapter() {
        val state = _uiState.value
        val currentIndex = state.chapters.indexOfFirst { it.id == state.activeChapter?.id }
        if (currentIndex > 0) {
            selectChapter(state.chapters[currentIndex - 1])
        }
    }

    fun seekTo(index: Int) {
        val state = _uiState.value
        val clamped = index.coerceIn(0, (state.sentences.size - 1).coerceAtLeast(0))
        if (state.playerState == PlayerState.PLAYING) {
            ttsEngine.seekTo(clamped)
        } else {
            _uiState.update { it.copy(currentSentenceIndex = clamped) }
        }
    }

    fun updateRate(rate: Float) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(rate = rate) }
        }
    }

    fun updatePitch(pitch: Float) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(pitch = pitch) }
        }
    }

    fun updateVolume(volume: Float) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(volume = volume) }
        }
    }

    fun updateVoice(voiceName: String) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(voiceName = voiceName) }
        }
    }

    fun updateAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(autoPlayNext = enabled) }
        }
    }

    fun updateHighlightSentences(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(highlightSentences = enabled) }
        }
    }

    fun updateChunkMode(mode: ChunkMode) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(chunkMode = mode) }
        }
    }

    fun updateDarkMode(dark: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(darkMode = dark) }
        }
    }

    fun updateFontSize(size: Float) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(fontSize = size) }
        }
    }

    fun updateFontFamily(family: String) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(fontFamily = family) }
        }
    }

    fun getAvailableVoices() = ttsEngine.getAvailableVoices()

    override fun onCleared() {
        val state = _uiState.value
        val chapter = state.activeChapter
        if (chapter != null && state.playerState != PlayerState.IDLE) {
            val rewindedIdx = (state.currentSentenceIndex - 2).coerceAtLeast(0)
            runBlocking(Dispatchers.IO) {
                repository.updateLastRead(bookId, chapter.id, rewindedIdx)
            }
        }
        super.onCleared()
        sleepTimerJob?.cancel()
        ttsEngine.destroy()
        abandonAudioFocus()
        mediaSession.isActive = false
        mediaSession.release()
    }
}
