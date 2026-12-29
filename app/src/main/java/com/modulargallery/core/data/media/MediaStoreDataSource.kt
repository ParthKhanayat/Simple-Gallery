package com.modulargallery.core.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.os.Build
import android.provider.MediaStore
import com.modulargallery.core.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreDataSource(
    private val contentResolver: ContentResolver
) {

    suspend fun getImages(): List<MediaItem> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val isApi29OrAbove = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        @Suppress("DEPRECATION")
        val pathColumn = if (isApi29OrAbove) {
            MediaStore.Images.Media.RELATIVE_PATH
        } else {
            MediaStore.Images.Media.DATA
        }

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            pathColumn,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.MIME_TYPE
        )

        val sortOrder =
            "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"

        val items = mutableListOf<MediaItem>()

        contentResolver.query(
            collection,
            projection,
            null,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val displayNameCol = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
            val pathCol = cursor.getColumnIndex(pathColumn)
            val bucketIdCol = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val dateTakenCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
            val dateAddedCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
            val sizeCol = cursor.getColumnIndex(MediaStore.Images.Media.SIZE)
            val mimeTypeCol = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, id).toString()
                val displayName = cursor.getStringOrEmpty(displayNameCol)
                val rawPath = cursor.getStringOrEmpty(pathCol)
                val relativePath = if (isApi29OrAbove) {
                    rawPath
                } else {
                    rawPath.substringBeforeLast('/', missingDelimiterValue = "")
                }
                val stableKey = buildStableKey(
                    isApi29OrAbove = isApi29OrAbove,
                    relativePath = relativePath,
                    displayName = displayName,
                    legacyFilePath = if (isApi29OrAbove) "" else rawPath
                )

                items.add(
                    MediaItem(
                        id = id,
                        uri = uri,
                        stableKey = stableKey,
                        displayName = displayName,
                        relativePath = relativePath,
                        bucketId = cursor.getStringOrEmpty(bucketIdCol),
                        bucketName = cursor.getStringOrEmpty(bucketNameCol),
                        dateTaken = cursor.getLongOrZero(dateTakenCol),
                        dateAdded = cursor.getLongOrZero(dateAddedCol),
                        size = cursor.getLongOrZero(sizeCol),
                        mimeType = cursor.getStringOrEmpty(mimeTypeCol)
                    )
                )
            }
        }

        items
    }

    private fun buildStableKey(
        isApi29OrAbove: Boolean,
        relativePath: String,
        displayName: String,
        legacyFilePath: String
    ): String {
        return if (isApi29OrAbove) {
            val normalizedPath = relativePath.trimEnd('/')
            if (normalizedPath.isEmpty()) displayName else "$normalizedPath/$displayName"
        } else {
            legacyFilePath.ifBlank {
                val normalizedPath = relativePath.trimEnd('/')
                if (normalizedPath.isEmpty()) displayName else "$normalizedPath/$displayName"
            }
        }
    }

    private fun android.database.Cursor.getStringOrEmpty(columnIndex: Int): String {
        return if (columnIndex >= 0 && !isNull(columnIndex)) getString(columnIndex) ?: "" else ""
    }

    private fun android.database.Cursor.getLongOrZero(columnIndex: Int): Long {
        return if (columnIndex >= 0 && !isNull(columnIndex)) getLong(columnIndex) else 0L
    }
}
