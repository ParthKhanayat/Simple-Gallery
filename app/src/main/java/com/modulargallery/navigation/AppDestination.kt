package com.modulargallery.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.ui.graphics.vector.ImageVector

sealed class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Gallery : AppDestination(
        route = "gallery",
        label = "Gallery",
        selectedIcon = Icons.Filled.PhotoLibrary,
        unselectedIcon = Icons.Outlined.PhotoLibrary
    )

    data object Albums : AppDestination(
        route = "albums",
        label = "Albums",
        selectedIcon = Icons.Filled.PhotoAlbum,
        unselectedIcon = Icons.Outlined.PhotoAlbum
    )

    data object Starred : AppDestination(
        route = "starred",
        label = "Starred",
        selectedIcon = Icons.Filled.Star,
        unselectedIcon = Icons.Outlined.StarOutline
    )

    data object Bin : AppDestination(
        route = "bin",
        label = "Bin",
        selectedIcon = Icons.Filled.Delete,
        unselectedIcon = Icons.Outlined.DeleteOutline
    )

    companion object {
        val bottomBarDestinations = listOf(Gallery, Albums, Starred, Bin)

        const val VIEWER_ARG_SOURCE = "source"
        const val VIEWER_ARG_INITIAL_MEDIA_ID = "initialMediaId"
        const val VIEWER_ROUTE =
            "viewer?$VIEWER_ARG_SOURCE={$VIEWER_ARG_SOURCE}&$VIEWER_ARG_INITIAL_MEDIA_ID={$VIEWER_ARG_INITIAL_MEDIA_ID}"

        fun viewerRoute(source: String, initialMediaId: Long): String {
            return "viewer?$VIEWER_ARG_SOURCE=${Uri.encode(source)}&$VIEWER_ARG_INITIAL_MEDIA_ID=$initialMediaId"
        }

        const val ALBUM_DETAIL_ARG_BUCKET_ID = "bucketId"
        const val ALBUM_DETAIL_ARG_NAME = "albumName"
        const val ALBUM_DETAIL_ROUTE =
            "album_detail?$ALBUM_DETAIL_ARG_BUCKET_ID={$ALBUM_DETAIL_ARG_BUCKET_ID}&$ALBUM_DETAIL_ARG_NAME={$ALBUM_DETAIL_ARG_NAME}"

        fun albumDetailRoute(bucketId: String, albumName: String): String {
            return "album_detail?$ALBUM_DETAIL_ARG_BUCKET_ID=${Uri.encode(bucketId)}&$ALBUM_DETAIL_ARG_NAME=${Uri.encode(albumName)}"
        }
    }
}
