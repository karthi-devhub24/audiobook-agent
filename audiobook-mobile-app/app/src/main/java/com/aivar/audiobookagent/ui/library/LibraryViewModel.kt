package com.aivar.audiobookagent.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aivar.audiobookagent.data.entity.Book
import com.aivar.audiobookagent.data.entity.Chapter
import com.aivar.audiobookagent.data.entity.COVER_COLORS
import com.aivar.audiobookagent.data.repository.BookRepository
import com.aivar.audiobookagent.scraper.NovelScraper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

sealed class ImportState {
    object Idle : ImportState()
    object Previewing : ImportState()
    data class Preview(
        val suggestedTitle: String,
        val detectedChapter: Int
    ) : ImportState()
    data class Importing(
        val fetched: Int,
        val currentTitle: String
    ) : ImportState()
    object Done : ImportState()
    data class Error(val message: String) : ImportState()
}

data class BookWithChapterInfo(
    val book: Book,
    val lastReadChapterTitle: String?
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: BookRepository,
    private val scraper: NovelScraper
) : ViewModel() {

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    val books: StateFlow<List<BookWithChapterInfo>> = repository.getAllBooks()
        .map { bookList ->
            bookList.map { book ->
                val lastChapterTitle = book.lastReadChapterId?.let { chapterId ->
                    repository.getChapterById(chapterId)?.title
                }
                BookWithChapterInfo(book, lastChapterTitle)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var importJob: Job? = null

    fun previewUrl(url: String) {
        viewModelScope.launch {
            _importState.value = ImportState.Previewing
            try {
                val meta = scraper.scrapeBookMeta(url)
                val chapterNum = scraper.extractChapterNumber(url)
                _importState.value = ImportState.Preview(
                    suggestedTitle = meta.suggestedTitle,
                    detectedChapter = chapterNum
                )
            } catch (e: Exception) {
                _importState.value = ImportState.Error(e.message ?: "Failed to preview URL")
            }
        }
    }

    fun createBook(
        url: String,
        title: String,
        coverColor: Int,
        fromChapter: Int,
        toChapter: Int
    ) {
        val bookId = UUID.randomUUID().toString()
        val book = Book(
            id = bookId,
            title = title,
            coverColor = coverColor,
            createdAt = System.currentTimeMillis(),
            lastReadChapterId = null,
            lastReadPosition = 0
        )

        importJob = viewModelScope.launch {
            try {
                repository.insertBook(book)
                _importState.value = ImportState.Importing(fetched = 0, currentTitle = "Starting...")

                var currentUrl: String? = url
                var position = scraper.extractChapterNumber(url)
                var fetched = 0
                var chapterOrder = 0

                while (currentUrl != null) {
                    val scraped = scraper.scrapeChapter(currentUrl)

                    if (position in fromChapter..toChapter) {
                        val chapter = Chapter(
                            id = UUID.randomUUID().toString(),
                            bookId = bookId,
                            order = chapterOrder,
                            title = scraped.title,
                            body = scraped.body,
                            wordCount = scraped.body.split(Regex("\\s+")).size,
                            completedAt = null
                        )
                        repository.insertChapter(chapter)
                        fetched++
                        chapterOrder++
                        _importState.value = ImportState.Importing(
                            fetched = fetched,
                            currentTitle = scraped.title
                        )
                    }

                    if (position >= toChapter || scraped.nextUrl == null) break
                    position++
                    currentUrl = scraped.nextUrl
                }

                _importState.value = ImportState.Done
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) {
                    _importState.value = ImportState.Idle
                } else {
                    _importState.value = ImportState.Error(e.message ?: "Import failed")
                }
            }
        }
    }

    fun cancelImport() {
        importJob?.cancel()
        importJob = null
        _importState.value = ImportState.Idle
    }

    fun resetImportState() {
        _importState.value = ImportState.Idle
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            repository.deleteBook(bookId)
        }
    }

    fun getRandomCoverColor(): Int {
        return COVER_COLORS.random()
    }
}
