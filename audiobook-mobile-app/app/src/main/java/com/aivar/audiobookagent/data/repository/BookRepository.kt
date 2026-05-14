package com.aivar.audiobookagent.data.repository

import com.aivar.audiobookagent.data.dao.BookDao
import com.aivar.audiobookagent.data.dao.ChapterDao
import com.aivar.audiobookagent.data.entity.Book
import com.aivar.audiobookagent.data.entity.Chapter
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookRepository @Inject constructor(
    private val bookDao: BookDao,
    private val chapterDao: ChapterDao
) {

    fun getAllBooks(): Flow<List<Book>> = bookDao.getAllSortedByCreatedAt()

    suspend fun getBookById(id: String): Book? = bookDao.getById(id)

    suspend fun insertBook(book: Book) = bookDao.insert(book)

    suspend fun updateBook(book: Book) = bookDao.update(book)

    suspend fun deleteBook(bookId: String) {
        chapterDao.deleteByBookId(bookId)
        bookDao.deleteById(bookId)
    }

    suspend fun updateLastRead(bookId: String, chapterId: String, position: Int) =
        bookDao.updateLastRead(bookId, chapterId, position)

    fun getChaptersByBookId(bookId: String): Flow<List<Chapter>> =
        chapterDao.getByBookId(bookId)

    suspend fun getChaptersByBookIdOnce(bookId: String): List<Chapter> =
        chapterDao.getByBookIdOnce(bookId)

    suspend fun getChapterById(id: String): Chapter? = chapterDao.getById(id)

    suspend fun insertChapter(chapter: Chapter) = chapterDao.insert(chapter)

    suspend fun updateChapter(chapter: Chapter) = chapterDao.update(chapter)

    suspend fun deleteChapter(chapter: Chapter) = chapterDao.delete(chapter)

    suspend fun deleteChaptersByBookId(bookId: String) = chapterDao.deleteByBookId(bookId)
}
