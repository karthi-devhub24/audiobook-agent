package com.aivar.audiobookagent.ui.book

import android.app.Application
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
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PlayerState { IDLE, PLAYING, PAUSED }

data class BookUiState(
    val book: Book? = null,
    val chapters: List<Chapter> = emptyList(),
    val activeChapter: Chapter? = null,
    val sentences: List<String> = emptyList(),
    val currentSentenceIndex: Int = 0,
    val playerState: PlayerState = PlayerState.IDLE,
    val settings: AppSettings = AppSettings(),
    val isLoading: Boolean = true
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

    init {
        initTTS()
        loadData()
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
                if (currentIndex >= 0 && currentIndex < state.chapters.size - 1) {
                    val nextChapter = state.chapters[currentIndex + 1]
                    viewModelScope.launch {
                        selectChapterInternal(nextChapter, autoPlay = true)
                    }
                } else {
                    _uiState.update { it.copy(playerState = PlayerState.IDLE) }
                }
            } else {
                _uiState.update { it.copy(playerState = PlayerState.IDLE) }
            }
        }
        ttsEngine.onError = {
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

                val sentences = if (activeChapter != null) {
                    // Strip double quotes so display is clean for both new and old chapters
                    TextSplitter.splitText(
                        TextSplitter.stripDoubleQuotes(activeChapter.body),
                        settings.chunkMode
                    )
                } else emptyList()

                // Apply TTS settings changes
                ttsEngine.speechRate = settings.rate
                ttsEngine.pitch = settings.pitch
                ttsEngine.volume = settings.volume
                if (settings.voiceName.isNotBlank()) {
                    ttsEngine.voiceName = settings.voiceName
                }

                _uiState.update { current ->
                    current.copy(
                        book = book,
                        chapters = chapters,
                        activeChapter = activeChapter,
                        sentences = sentences,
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
        val sentences = TextSplitter.splitText(
            TextSplitter.stripDoubleQuotes(chapter.body),
            settings.chunkMode
        )

        _uiState.update {
            it.copy(
                activeChapter = chapter,
                sentences = sentences,
                currentSentenceIndex = 0,
                playerState = if (autoPlay) PlayerState.PLAYING else PlayerState.IDLE
            )
        }

        repository.updateLastRead(bookId, chapter.id, 0)

        if (autoPlay && ttsReady) {
            ttsEngine.play(sentences.map { TextSplitter.sanitizeForTTS(it) }, 0)
        }
    }

    fun togglePlay() {
        val state = _uiState.value
        when (state.playerState) {
            PlayerState.IDLE -> {
                if (state.sentences.isEmpty()) return
                _uiState.update { it.copy(playerState = PlayerState.PLAYING) }
                // Sentences in state are display-clean; sanitize per-sentence for TTS
                ttsEngine.play(
                    state.sentences.map { TextSplitter.sanitizeForTTS(it) },
                    state.currentSentenceIndex
                )
            }
            PlayerState.PLAYING -> {
                _uiState.update { it.copy(playerState = PlayerState.PAUSED) }
                ttsEngine.pause()
            }
            PlayerState.PAUSED -> {
                _uiState.update { it.copy(playerState = PlayerState.PLAYING) }
                ttsEngine.resume()
            }
        }
    }

    fun stop() {
        ttsEngine.stop()
        _uiState.update { it.copy(playerState = PlayerState.IDLE, currentSentenceIndex = 0) }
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

    fun getAvailableVoices() = ttsEngine.getAvailableVoices()

    override fun onCleared() {
        super.onCleared()
        ttsEngine.destroy()
    }
}
