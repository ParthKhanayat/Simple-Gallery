package com.modulargallery.core.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "starred_media")
data class StarredEntity(
    @PrimaryKey
    val stableKey: String,
    val starredAt: Long
)
