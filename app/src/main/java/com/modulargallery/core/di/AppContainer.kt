package com.modulargallery.core.di

import android.content.Context
import androidx.room.Room
import com.modulargallery.core.data.MediaRepository
import com.modulargallery.core.data.local.GalleryDatabase
import com.modulargallery.core.data.media.MediaStoreDataSource

/**
 * Manual dependency injection container for ModularGallery.
 * Holds application-scoped database, MediaStore, and repository instances.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: GalleryDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            GalleryDatabase::class.java,
            GalleryDatabase.DATABASE_NAME
        ).build()
    }

    val mediaStoreDataSource: MediaStoreDataSource by lazy {
        MediaStoreDataSource(appContext.contentResolver)
    }

    val mediaRepository: MediaRepository by lazy {
        MediaRepository(
            mediaStoreDataSource = mediaStoreDataSource,
            galleryDao = database.galleryDao()
        )
    }
}
