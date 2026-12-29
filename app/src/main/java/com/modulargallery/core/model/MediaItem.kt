package com.modulargallery.core.model

data class MediaItem(
    val id: Long,
    val uri: String,
    val stableKey: String,
    val displayName: String,
    val relativePath: String,
    val bucketId: String,
    val bucketName: String,
    val dateTaken: Long,
    val dateAdded: Long,
    val size: Long,
    val mimeType: String,
    val isStarred: Boolean = false,
    val trashedAt: Long? = null
)

data class Album(
    val bucketId: String,
    val name: String,
    val coverUri: String,
    val itemCount: Int
)
