package com.aivar.audiobookagent.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.aivar.audiobookagent.data.dao.BookDao
import com.aivar.audiobookagent.data.dao.ChapterDao
import com.aivar.audiobookagent.data.entity.Book
import com.aivar.audiobookagent.data.entity.Chapter

@Database(
    entities = [Book::class, Chapter::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun bookDao(): BookDao
    abstract fun chapterDao(): ChapterDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "audiobook_agent.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
