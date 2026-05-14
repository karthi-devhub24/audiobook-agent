package com.aivar.audiobookagent.data.dao

import androidx.room.*
import com.aivar.audiobookagent.data.entity.Book
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(book: Book)

    @Update
    suspend fun update(book: Book)

    @Delete
    suspend fun delete(book: Book)

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): Book?

    @Query("SELECT * FROM books ORDER BY createdAt DESC")
    fun getAllSortedByCreatedAt(): Flow<List<Book>>

    @Query("UPDATE books SET lastReadChapterId = :chapterId, lastReadPosition = :position WHERE id = :bookId")
    suspend fun updateLastRead(bookId: String, chapterId: String, position: Int)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteById(bookId: String)
}
