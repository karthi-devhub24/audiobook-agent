package com.aivar.audiobookagent.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chapters")
data class Chapter(
    @PrimaryKey val id: String,
    val bookId: String,
    val order: Int,
    val title: String,
    val body: String,
    val wordCount: Int,
    val completedAt: Long?
)
