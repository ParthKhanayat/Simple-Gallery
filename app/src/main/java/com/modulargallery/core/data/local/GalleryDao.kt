package com.modulargallery.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GalleryDao {

    @Query("SELECT stableKey FROM starred_media")
    fun observeStarredKeys(): Flow<List<String>>

    @Query("SELECT stableKey FROM starred_media")
    suspend fun getAllStarredKeys(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM starred_media WHERE stableKey = :stableKey)")
    suspend fun isStarred(stableKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun star(entity: StarredEntity)

    @Query("DELETE FROM starred_media WHERE stableKey = :stableKey")
    suspend fun unstar(stableKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun starAll(entities: List<StarredEntity>)

    @Query("DELETE FROM starred_media WHERE stableKey IN (:stableKeys)")
    suspend fun unstarAll(stableKeys: List<String>)

    @Query("SELECT * FROM trashed_media ORDER BY trashedAt DESC")
    fun observeTrashedEntries(): Flow<List<TrashedEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun moveToBin(entity: TrashedEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun moveToBinAll(entities: List<TrashedEntity>)

    @Query("DELETE FROM trashed_media WHERE stableKey = :stableKey")
    suspend fun restoreFromBin(stableKey: String)

    @Query("DELETE FROM trashed_media WHERE stableKey IN (:stableKeys)")
    suspend fun restoreFromBinAll(stableKeys: List<String>)

    @Query("DELETE FROM trashed_media WHERE stableKey = :stableKey")
    suspend fun removeTrashedEntry(stableKey: String)
}
