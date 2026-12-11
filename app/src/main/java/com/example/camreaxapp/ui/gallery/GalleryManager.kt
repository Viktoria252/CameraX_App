package com.example.camreaxapp.ui.gallery

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

data class GalleryItem(
    val uri: Uri,
    val isVideo: Boolean,
    val dateAdded: Long
)

class GalleryManager(private val context: Context) {

    fun loadMedia(): List<GalleryItem> {
        val mediaList = mutableListOf<GalleryItem>()

        // --- Изображения ---
        val imageProjection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_ADDED
        )
        val imageSelection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        val imageSelectionArgs = arrayOf("%CameraX-App%")
        val imageSortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            imageProjection,
            imageSelection,
            imageSelectionArgs,
            imageSortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val dateAdded = cursor.getLong(dateColumn)
                val uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id
                )
                mediaList.add(GalleryItem(uri, isVideo = false, dateAdded = dateAdded))
            }
        }

        // --- Видео ---
        val videoProjection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DATE_ADDED
        )
        val videoSelection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
        val videoSelectionArgs = arrayOf("%CameraX-App%")
        val videoSortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            videoProjection,
            videoSelection,
            videoSelectionArgs,
            videoSortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val dateAdded = cursor.getLong(dateColumn)
                val uri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id
                )
                mediaList.add(GalleryItem(uri, isVideo = true, dateAdded = dateAdded))
            }
        }

        return mediaList.sortedByDescending { it.dateAdded }
    }

    fun deleteMedia(item: GalleryItem): Boolean {
        return try {
            val deleted = context.contentResolver.delete(item.uri, null, null)
            deleted > 0
        } catch (e: Exception) {
            false
        }
    }
}