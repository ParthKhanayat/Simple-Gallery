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
import com.modulargallery.feature.albums.AlbumDetailScreen
import com.modulargallery.feature.albums.AlbumDetailViewModel
import com.modulargallery.feature.albums.AlbumsScreen
import com.modulargallery.feature.albums.AlbumsViewModel
import com.modulargallery.feature.bin.RecycleBinScreen
import com.modulargallery.feature.bin.RecycleBinViewModel
import com.modulargallery.feature.gallery.GalleryScreen
import com.modulargallery.feature.gallery.GalleryViewModel
import com.modulargallery.feature.starred.StarredScreen
import com.modulargallery.feature.starred.StarredViewModel
import com.modulargallery.feature.viewer.ViewerScreen
import com.modulargallery.feature.viewer.ViewerViewModel

@Composable
fun AppNavGraph(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = currentDestination?.route != AppDestination.VIEWER_ROUTE

    Scaffold(
        modifier = modifier,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    AppDestination.bottomBarDestinations.forEach { destination ->
                        val isSelected = currentDestination?.hierarchy?.any {
                            it.route == destination.route
                        } == true || (
                            destination == AppDestination.Albums &&
                                currentDestination?.route == AppDestination.ALBUM_DETAIL_ROUTE
                            )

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
                val context = LocalContext.current
                val mediaRepository =
                    (context.applicationContext as ModularGalleryApp).appContainer.mediaRepository
                val albumsViewModel: AlbumsViewModel = viewModel(
                    factory = AlbumsViewModel.factory(mediaRepository)
                )
                AlbumsScreen(
                    viewModel = albumsViewModel,
                    onAlbumClick = { bucketId, albumName ->
                        navController.navigate(
                            AppDestination.albumDetailRoute(
                                bucketId = bucketId,
                                albumName = albumName
                            )
                        )
                    }
                )
            }
            composable(
                route = AppDestination.ALBUM_DETAIL_ROUTE,
                arguments = listOf(
                    navArgument(AppDestination.ALBUM_DETAIL_ARG_BUCKET_ID) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(AppDestination.ALBUM_DETAIL_ARG_NAME) {
                        type = NavType.StringType
                        defaultValue = "Album"
                    }
                )
            ) { backStackEntry ->
                val bucketId = backStackEntry.arguments
                    ?.getString(AppDestination.ALBUM_DETAIL_ARG_BUCKET_ID)
                    .orEmpty()
                val albumName = backStackEntry.arguments
                    ?.getString(AppDestination.ALBUM_DETAIL_ARG_NAME)
                    .orEmpty()
                    .ifBlank { "Album" }
                val context = LocalContext.current
                val mediaRepository =
                    (context.applicationContext as ModularGalleryApp).appContainer.mediaRepository
                val albumDetailViewModel: AlbumDetailViewModel = viewModel(
                    factory = AlbumDetailViewModel.factory(
                        mediaRepository = mediaRepository,
                        bucketId = bucketId
                    )
                )
                AlbumDetailScreen(
                    albumName = albumName,
                    viewModel = albumDetailViewModel,
                    onBackClick = { navController.popBackStack() },
                    onImageClick = { mediaId ->
                        navController.navigate(
                            AppDestination.viewerRoute(
                                source = ViewerViewModel.albumSource(bucketId),
                                initialMediaId = mediaId
                            )
                        )
                    }
                )
            }
            composable(AppDestination.Starred.route) {
                val context = LocalContext.current
                val mediaRepository =
                    (context.applicationContext as ModularGalleryApp).appContainer.mediaRepository
                val starredViewModel: StarredViewModel = viewModel(
                    factory = StarredViewModel.factory(mediaRepository)
                )
                StarredScreen(
                    viewModel = starredViewModel,
                    onImageClick = { mediaId ->
                        navController.navigate(
                            AppDestination.viewerRoute(
                                source = ViewerViewModel.SOURCE_STARRED,
                                initialMediaId = mediaId
                            )
                        )
                    }
                )
            }
            composable(AppDestination.Bin.route) {
                val context = LocalContext.current
                val mediaRepository =
                    (context.applicationContext as ModularGalleryApp).appContainer.mediaRepository
                val recycleBinViewModel: RecycleBinViewModel = viewModel(
                    factory = RecycleBinViewModel.factory(mediaRepository)
                )
                RecycleBinScreen(viewModel = recycleBinViewModel)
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
