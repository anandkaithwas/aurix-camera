package com.aurix.camera

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.util.Size
import androidx.exifinterface.media.ExifInterface

internal data class GalleryPhoto(val uri: Uri, val name: String, val time: Long, val bytes: Long)

/** Reads the photos this app has saved. Call from a background dispatcher. */
internal class PhotoRepository(private val context: Context) {
    fun photos(): List<GalleryPhoto> {
        val list = mutableListOf<GalleryPhoto>()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val columns = arrayOf(
            MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN, MediaStore.Images.Media.DATE_ADDED, MediaStore.Images.Media.SIZE
        )
        context.contentResolver.query(
            collection, columns, MediaStore.Images.Media.RELATIVE_PATH + "=?",
            arrayOf("Pictures/AURIX Camera/"), MediaStore.Images.Media.DATE_ADDED + " DESC"
        )?.use { cursor ->
            val id = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val name = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val taken = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val added = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val size = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            while (cursor.moveToNext()) {
                val date = cursor.getLong(taken).takeIf { it > 0 } ?: (cursor.getLong(added) * 1000)
                list.add(GalleryPhoto(ContentUris.withAppendedId(collection, cursor.getLong(id)),
                    cursor.getString(name) ?: "AURIX photo", date, cursor.getLong(size)))
            }
        }
        return list
    }

    fun thumbnail(uri: Uri, size: Int): Bitmap? =
        runCatching { context.contentResolver.loadThumbnail(uri, Size(size, size), null) }.getOrNull()

    fun latestThumbnail(): Bitmap? = runCatching { photos().firstOrNull()?.let { thumbnail(it.uri, 192) } }.getOrNull()

    /** Latitude and longitude, or null when the photo carries none. */
    fun position(uri: Uri): DoubleArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).latLong }
    }.getOrNull()
}
