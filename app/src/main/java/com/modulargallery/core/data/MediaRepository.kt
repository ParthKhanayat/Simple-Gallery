package com.modulargallery.core.data

import com.modulargallery.core.data.local.GalleryDao
import com.modulargallery.core.data.local.StarredEntity
import com.modulargallery.core.data.local.TrashedEntity
import com.modulargallery.core.data.media.MediaStoreDataSource
import com.modulargallery.core.model.Album
import com.modulargallery.core.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray

class MediaRepository(
    private val mediaStoreDataSource: MediaStoreDataSource,
    private val galleryDao: GalleryDao
) {

    private val rawMedia = MutableStateFlow<List<MediaItem>>(emptyList())

    fun observeGalleryMedia(): Flow<List<MediaItem>> {
        return combine(
            rawMedia,
            galleryDao.observeStarredKeys(),
            galleryDao.observeTrashedEntries()
        ) { media, starredKeys, trashedEntries ->
            val starredSet = starredKeys.toHashSet()
            val trashedKeys = trashedEntries.mapTo(HashSet()) { it.stableKey }

            media.mapNotNull { item ->
                if (item.stableKey in trashedKeys) {
                    null
                } else {
                    item.copy(
                        isStarred = item.stableKey in starredSet,
                        trashedAt = null
                    )
                }
            }
        }
    }

    fun observeAlbums(): Flow<List<Album>> {
        return observeGalleryMedia().map { items ->
            items
                .groupBy { it.bucketId }
                .map { (bucketId, bucketItems) ->
                    val coverItem = bucketItems.first()
                    Album(
                        bucketId = bucketId,
                        name = coverItem.bucketName.ifBlank { "Unnamed Album" },
                        coverUri = coverItem.uri,
                        itemCount = bucketItems.size
                    )
                }
        }
    }

    fun observeStarredMedia(): Flow<List<MediaItem>> {
        return observeGalleryMedia().map { items ->
            items.filter { it.isStarred }
        }
    }

    fun observeTrashedMedia(): Flow<List<MediaItem>> {
        return combine(
            rawMedia,
            galleryDao.observeStarredKeys(),
            galleryDao.observeTrashedEntries()
        ) { media, starredKeys, trashedEntries ->
            val starredSet = starredKeys.toHashSet()
            val trashedByKey = trashedEntries.associateBy { it.stableKey }

            media
                .mapNotNull { item ->
                    val trashedEntry = trashedByKey[item.stableKey] ?: return@mapNotNull null
                    item.copy(
                        isStarred = item.stableKey in starredSet,
                        trashedAt = trashedEntry.trashedAt
                    )
                }
                .sortedByDescending { it.trashedAt ?: 0L }
        }
    }

    suspend fun toggleStar(stableKey: String) {
        if (galleryDao.isStarred(stableKey)) {
            galleryDao.unstar(stableKey)
        } else {
            galleryDao.star(
                StarredEntity(
                    stableKey = stableKey,
                    starredAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun setStarredBatch(stableKeys: Collection<String>, starred: Boolean) {
        val uniqueKeys = stableKeys.distinct()
        if (uniqueKeys.isEmpty()) return

        if (starred) {
            val now = System.currentTimeMillis()
            val entities = uniqueKeys.map { key ->
                StarredEntity(stableKey = key, starredAt = now)
            }
            galleryDao.starAll(entities)
        } else {
            uniqueKeys.chunked(SQLITE_BATCH_CHUNK_SIZE).forEach { chunk ->
                galleryDao.unstarAll(chunk)
            }
        }
    }

    suspend fun moveToBin(item: MediaItem) {
        galleryDao.moveToBin(
            TrashedEntity(
                stableKey = item.stableKey,
                mediaId = item.id,
                trashedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun moveToBinBatch(items: Collection<MediaItem>) {
        if (items.isEmpty()) return

        val now = System.currentTimeMillis()
        val entities = items
            .distinctBy { it.stableKey }
            .map { item ->
                TrashedEntity(
                    stableKey = item.stableKey,
                    mediaId = item.id,
                    trashedAt = now
                )
            }
        galleryDao.moveToBinAll(entities)
    }

    suspend fun restoreFromBin(stableKey: String) {
        galleryDao.restoreFromBin(stableKey)
    }

    suspend fun restoreFromBinBatch(stableKeys: Collection<String>) {
        val uniqueKeys = stableKeys.distinct()
        if (uniqueKeys.isEmpty()) return

        uniqueKeys.chunked(SQLITE_BATCH_CHUNK_SIZE).forEach { chunk ->
            galleryDao.restoreFromBinAll(chunk)
        }
    }

    suspend fun removeTrashedEntry(stableKey: String) {
        galleryDao.removeTrashedEntry(stableKey)
    }

    suspend fun removeTrashedEntries(stableKeys: List<String>) {
        stableKeys.forEach { key ->
            galleryDao.removeTrashedEntry(key)
        }
    }

    suspend fun refreshMedia() {
        rawMedia.value = mediaStoreDataSource.getImages()
    }

    suspend fun exportStarredKeysJson(): String = withContext(Dispatchers.IO) {
        val keys = galleryDao.getAllStarredKeys()
        JSONArray(keys).toString()
    }

    suspend fun importStarredKeysJson(json: String) = withContext(Dispatchers.IO) {
        val jsonArray = JSONArray(json)
        val now = System.currentTimeMillis()
        val entities = buildList {
            for (index in 0 until jsonArray.length()) {
                val value = if (!jsonArray.isNull(index)) jsonArray.opt(index) else null
                if (value is String && value.isNotBlank()) {
                    add(StarredEntity(stableKey = value, starredAt = now))
                }
            }
        }.distinctBy { it.stableKey }

        if (entities.isNotEmpty()) {
            galleryDao.starAll(entities)
        }
    }

    private companion object {
        const val SQLITE_BATCH_CHUNK_SIZE = 500
    }
}
