package com.ba.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.ba.data.category.local.CategoryDao
import com.ba.data.note.local.NoteEntity
import com.ba.data.category.local.CategoryEntity
import com.ba.data.note.local.NoteDao


@Database(
    entities = [
        NoteEntity::class,
        CategoryEntity::class
    ],
    version = 5,
    exportSchema = false
)

abstract class AppDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao
    abstract fun categoryDao(): CategoryDao
}