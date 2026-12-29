package com.modulargallery

import android.app.Application
import com.modulargallery.core.di.AppContainer

class ModularGalleryApp : Application() {

    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
    }
}
