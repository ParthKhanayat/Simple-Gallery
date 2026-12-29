package com.modulargallery.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        StarredEntity::class,
        TrashedEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GalleryDatabase : RoomDatabase() {
    abstract fun galleryDao(): GalleryDao

    companion object {
        const val DATABASE_NAME = "modular_gallery.db"
    }
}
