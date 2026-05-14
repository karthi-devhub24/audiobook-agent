package com.aivar.audiobookagent.di

import android.content.Context
import com.aivar.audiobookagent.data.dao.BookDao
import com.aivar.audiobookagent.data.dao.ChapterDao
import com.aivar.audiobookagent.data.database.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return AppDatabase.getInstance(context)
    }

    @Provides
    @Singleton
    fun provideBookDao(db: AppDatabase): BookDao = db.bookDao()

    @Provides
    @Singleton
    fun provideChapterDao(db: AppDatabase): ChapterDao = db.chapterDao()
}
