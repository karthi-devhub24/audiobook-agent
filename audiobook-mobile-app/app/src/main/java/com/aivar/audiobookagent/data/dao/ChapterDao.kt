package com.aivar.audiobookagent.data.dao

import androidx.room.*
import com.aivar.audiobookagent.data.entity.Chapter
import kotlinx.coroutines.flow.Flow

@Dao
interface ChapterDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(chapter: Chapter)

    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY `order` ASC")
    fun getByBookId(bookId: String): Flow<List<Chapter>>

    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY `order` ASC")
    suspend fun getByBookIdOnce(bookId: String): List<Chapter>

    @Query("SELECT * FROM chapters WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): Chapter?

    @Delete
    suspend fun delete(chapter: Chapter)

    @Update
    suspend fun update(chapter: Chapter)

    @Query("DELETE FROM chapters WHERE bookId = :bookId")
    suspend fun deleteByBookId(bookId: String)

    @Query("DELETE FROM chapters WHERE id = :id")
    suspend fun deleteById(id: String)
}
