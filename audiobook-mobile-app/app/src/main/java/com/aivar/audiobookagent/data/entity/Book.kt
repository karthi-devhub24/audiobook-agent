package com.aivar.audiobookagent.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

// 16 preset ARGB cover colors matching web app tailwind palette
val COVER_COLORS = listOf(
    0xFF6366F1.toInt(), // indigo-500
    0xFF8B5CF6.toInt(), // violet-500
    0xFFA855F7.toInt(), // purple-500
    0xFFD946EF.toInt(), // fuchsia-500
    0xFFEC4899.toInt(), // pink-500
    0xFFF43F5E.toInt(), // rose-500
    0xFFEF4444.toInt(), // red-500
    0xFFF97316.toInt(), // orange-500
    0xFFF59E0B.toInt(), // amber-500
    0xFFEAB308.toInt(), // yellow-500
    0xFF84CC16.toInt(), // lime-500
    0xFF10B981.toInt(), // emerald-500
    0xFF14B8A6.toInt(), // teal-500
    0xFF06B6D4.toInt(), // cyan-500
    0xFF0EA5E9.toInt(), // sky-500
    0xFF3B82F6.toInt()  // blue-500
)

@Entity(tableName = "books")
data class Book(
    @PrimaryKey val id: String,
    val title: String,
    val coverColor: Int,
    val coverImageUrl: String? = null,
    val createdAt: Long,
    val lastReadChapterId: String?,
    val lastReadPosition: Int = 0,
    val startChapterNumber: Int? = null,
    val endChapterNumber: Int? = null,
    val nextImportUrl: String? = null
)
