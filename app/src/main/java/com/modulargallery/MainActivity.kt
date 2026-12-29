package com.modulargallery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.modulargallery.navigation.AppNavGraph
import com.modulargallery.ui.theme.ModularGalleryTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ModularGalleryTheme {
                AppNavGraph()
            }
        }
    }
}
