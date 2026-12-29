package com.modulargallery.core.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trashed_media")
data class TrashedEntity(
    @PrimaryKey
    val stableKey: String,
    val mediaId: Long,
    val trashedAt: Long
)
