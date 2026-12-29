package com.modulargallery.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.modulargallery.ModularGalleryApp
import com.modulargallery.feature.albums.AlbumsScreen
import com.modulargallery.feature.bin.BinScreen
import com.modulargallery.feature.gallery.GalleryScreen
import com.modulargallery.feature.gallery.GalleryViewModel
import com.modulargallery.feature.starred.StarredScreen
import com.modulargallery.feature.viewer.ViewerScreen
import com.modulargallery.feature.viewer.ViewerViewModel

@Composable
fun AppNavGraph(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = currentDestination == null ||
        AppDestination.bottomBarDestinations.any { destination ->
            currentDestination.hierarchy.any { it.route == destination.route }
        }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    AppDestination.bottomBarDestinations.forEach { destination ->
                        val isSelected = currentDestination?.hierarchy?.any {
                            it.route == destination.route
                        } == true

                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) {
                                        destination.selectedIcon
                                    } else {
                                        destination.unselectedIcon
                                    },
                                    contentDescription = destination.label
                                )
                            },
                            label = {
                                Text(text = destination.label)
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.Gallery.route,
            modifier = if (showBottomBar) Modifier.padding(innerPadding) else Modifier
        ) {
            composable(AppDestination.Gallery.route) {
                val context = LocalContext.current
                val mediaRepository =
                    (context.applicationContext as ModularGalleryApp).appContainer.mediaRepository
                val galleryViewModel: GalleryViewModel = viewModel(
                    factory = GalleryViewModel.factory(mediaRepository)
                )
                GalleryScreen(
                    viewModel = galleryViewModel,
                    onImageClick = { mediaId ->
                        navController.navigate(
                            AppDestination.viewerRoute(
                                source = ViewerViewModel.SOURCE_GALLERY,
                                initialMediaId = mediaId
                            )
                        )
                    }
                )
            }
            composable(AppDestination.Albums.route) {
                AlbumsScreen()
            }
            composable(AppDestination.Starred.route) {
                StarredScreen()
            }
            composable(AppDestination.Bin.route) {
                BinScreen()
            }
            composable(
                route = AppDestination.VIEWER_ROUTE,
                arguments = listOf(
                    navArgument(AppDestination.VIEWER_ARG_SOURCE) {
                        type = NavType.StringType
                        defaultValue = ViewerViewModel.SOURCE_GALLERY
                    },
                    navArgument(AppDestination.VIEWER_ARG_INITIAL_MEDIA_ID) {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { backStackEntry ->
                val source = backStackEntry.arguments
                    ?.getString(AppDestination.VIEWER_ARG_SOURCE)
                    ?: ViewerViewModel.SOURCE_GALLERY
                val initialMediaId = backStackEntry.arguments
                    ?.getLong(AppDestination.VIEWER_ARG_INITIAL_MEDIA_ID)
                    ?: -1L
                val context = LocalContext.current
                val mediaRepository =
                    (context.applicationContext as ModularGalleryApp).appContainer.mediaRepository
                val viewerViewModel: ViewerViewModel = viewModel(
                    factory = ViewerViewModel.factory(
                        mediaRepository = mediaRepository,
                        source = source,
                        initialMediaId = initialMediaId
                    )
                )
                ViewerScreen(
                    viewModel = viewerViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }
        }
    }
}
