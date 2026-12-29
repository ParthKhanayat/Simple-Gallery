package com.modulargallery.core.di

import android.content.Context

/**
 * Manual dependency injection container for ModularGallery.
 * Application-scoped dependencies (database, MediaStore sources, repositories)
 * will be wired here in subsequent steps.
 */
class AppContainer(
    @Suppress("UNUSED_PARAMETER") context: Context
)
