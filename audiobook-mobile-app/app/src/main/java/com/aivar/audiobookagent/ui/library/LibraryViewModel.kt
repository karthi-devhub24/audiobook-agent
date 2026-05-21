package com.aivar.audiobookagent.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aivar.audiobookagent.data.entity.Book
import com.aivar.audiobookagent.data.entity.Chapter
import com.aivar.audiobookagent.data.entity.COVER_COLORS
import com.aivar.audiobookagent.data.repository.BookRepository
import com.aivar.audiobookagent.scraper.NovelScraper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.max
import java.util.UUID
import javax.inject.Inject

sealed class ImportState {
    object Idle : ImportState()
    object Previewing : ImportState()
    data class Preview(
        val suggestedTitle: String,
        val detectedChapter: Int,
        val coverImageUrl: String?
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

    private val _pendingDeleteId = MutableStateFlow<String?>(null)
    private var deleteJob: Job? = null

    val books: StateFlow<List<BookWithChapterInfo>> = combine(
        repository.getAllBooks(),
        _pendingDeleteId
    ) { bookList, pendingId ->
        bookList
            .filter { it.id != pendingId }
            .map { book ->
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
                    detectedChapter = chapterNum,
                    coverImageUrl = meta.coverImageUrl
                )
            } catch (e: Exception) {
                _importState.value = ImportState.Error(e.message ?: "Failed to preview URL")
            }
        }
    }

    /**
     * @param fromChapter null = start saving from the chapter number in the URL (same as web empty "From").
     * @param toChapter null = follow "Next" links until none remain (same as web empty "To").
     */
    fun createBook(
        url: String,
        title: String,
        coverColor: Int,
        coverImageUrl: String?,
        fromChapter: Int?,
        toChapter: Int?
    ) {
        val bookId = UUID.randomUUID().toString()
        val book = Book(
            id = bookId,
            title = title,
            coverColor = coverColor,
            coverImageUrl = coverImageUrl,
            createdAt = System.currentTimeMillis(),
            lastReadChapterId = null,
            lastReadPosition = 0
        )

        // Hoisted outside try so the cancellation catch can persist whatever was fetched.
        var fetched = 0
        var startAt = 0
        var lastSavedNextUrl: String? = null

        importJob = viewModelScope.launch {
            try {
                repository.insertBook(book)
                _importState.value = ImportState.Importing(fetched = 0, currentTitle = "Starting...")

                var currentUrl: String? = url
                val urlStart = scraper.extractChapterNumber(url)
                var position = urlStart
                startAt = fromChapter?.let { max(urlStart, it) } ?: urlStart
                val endAt = toChapter ?: Int.MAX_VALUE
                var chapterOrder = 0

                // Align with web CreateBookModal: fetch forward while URL exists and position <= endAt;
                // save only when position >= startAt (chapters before startAt are skipped but still fetched).
                while (currentUrl != null && position <= endAt) {
                    val pageUrl = currentUrl!!
                    _importState.value = ImportState.Importing(
                        fetched = fetched,
                        currentTitle = if (position < startAt) {
                            "Skipping to chapter $startAt… (at $position)"
                        } else {
                            "Fetching chapter $position…"
                        }
                    )

                    val scraped = scraper.scrapeChapter(pageUrl)

                    if (position >= startAt) {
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
                        lastSavedNextUrl = scraped.nextUrl
                        _importState.value = ImportState.Importing(
                            fetched = fetched,
                            currentTitle = scraped.title
                        )
                    }

                    val next = scraped.nextUrl
                    if (next == null) break
                    position++
                    currentUrl = next
                    if (position <= endAt) {
                        delay(600L)
                    }
                }

                if (fetched > 0) {
                    repository.updateBook(book.copy(
                        startChapterNumber = startAt,
                        endChapterNumber = startAt + fetched - 1,
                        nextImportUrl = lastSavedNextUrl
                    ))
                }
                _importState.value = ImportState.Done
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) {
                    // Persist however many chapters were saved before the user pressed Stop.
                    // withContext(NonCancellable) is required because the coroutine is already
                    // cancelling and normal suspend calls would throw immediately.
                    withContext(NonCancellable) {
                        if (fetched > 0) {
                            repository.updateBook(book.copy(
                                startChapterNumber = startAt,
                                endChapterNumber = startAt + fetched - 1,
                                nextImportUrl = lastSavedNextUrl
                            ))
                        }
                    }
                    _importState.value = ImportState.Idle
                } else {
                    _importState.value = ImportState.Error(e.message ?: "Import failed")
                }
            }
        }
    }

    fun resumeImport(bookId: String, url: String, fromChapter: Int?, toChapter: Int?) {
        // Hoisted outside try so the cancellation catch can persist whatever was fetched.
        var fetched = 0
        var startAt = 0
        var lastSavedNextUrl: String? = null
        var existingBook: Book? = null

        importJob = viewModelScope.launch {
            try {
                existingBook = repository.getBookById(bookId) ?: return@launch
                val existingChapters = repository.getChaptersByBookIdOnce(bookId)
                val maxOrder = existingChapters.maxOfOrNull { it.order } ?: -1
                var chapterOrder = maxOrder + 1

                _importState.value = ImportState.Importing(fetched = 0, currentTitle = "Starting...")

                var currentUrl: String? = url
                val urlStart = scraper.extractChapterNumber(url)
                var position = urlStart
                startAt = fromChapter?.let { max(urlStart, it) } ?: urlStart
                val endAt = toChapter ?: Int.MAX_VALUE

                while (currentUrl != null && position <= endAt) {
                    _importState.value = ImportState.Importing(
                        fetched = fetched,
                        currentTitle = if (position < startAt) {
                            "Skipping to chapter $startAt… (at $position)"
                        } else {
                            "Fetching chapter $position…"
                        }
                    )
                    val scraped = scraper.scrapeChapter(currentUrl!!)

                    if (position >= startAt) {
                        repository.insertChapter(Chapter(
                            id = UUID.randomUUID().toString(),
                            bookId = bookId,
                            order = chapterOrder,
                            title = scraped.title,
                            body = scraped.body,
                            wordCount = scraped.body.split(Regex("\\s+")).size,
                            completedAt = null
                        ))
                        fetched++
                        chapterOrder++
                        lastSavedNextUrl = scraped.nextUrl
                        _importState.value = ImportState.Importing(fetched, scraped.title)
                    }

                    val next = scraped.nextUrl
                    if (next == null) break
                    position++
                    currentUrl = next
                    if (position <= endAt) delay(600L)
                }

                if (fetched > 0) {
                    repository.updateBook(existingBook!!.copy(
                        endChapterNumber = startAt + fetched - 1,
                        nextImportUrl = lastSavedNextUrl
                    ))
                }
                _importState.value = ImportState.Done
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) {
                    withContext(NonCancellable) {
                        if (fetched > 0 && existingBook != null) {
                            repository.updateBook(existingBook!!.copy(
                                endChapterNumber = startAt + fetched - 1,
                                nextImportUrl = lastSavedNextUrl
                            ))
                        }
                    }
                    _importState.value = ImportState.Idle
                } else {
                    _importState.value = ImportState.Error(e.message ?: "Resume import failed")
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
        deleteJob?.cancel()
        val previousId = _pendingDeleteId.value
        if (previousId != null && previousId != bookId) {
            viewModelScope.launch { repository.deleteBook(previousId) }
        }
        _pendingDeleteId.value = bookId
        deleteJob = viewModelScope.launch {
            delay(10_000L)
            repository.deleteBook(bookId)
            _pendingDeleteId.value = null
        }
    }

    fun undoDelete() {
        deleteJob?.cancel()
        deleteJob = null
        _pendingDeleteId.value = null
    }

    override fun onCleared() {
        super.onCleared()
        val pendingId = _pendingDeleteId.value
        if (pendingId != null) {
            runBlocking(Dispatchers.IO) {
                repository.deleteBook(pendingId)
            }
        }
    }

    fun getRandomCoverColor(): Int {
        return COVER_COLORS.random()
    }
}
