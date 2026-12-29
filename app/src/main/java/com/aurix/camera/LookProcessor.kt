package com.aurix.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException

/** Applies a [Look] to a captured JPEG and writes the result to a new file; the source is left as it is. */
internal object LookProcessor {
    private const val MAX_PIXELS = 26_000_000L

    private val copiedTags = listOf(
        ExifInterface.TAG_ORIENTATION, ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL,
        ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_OFFSET_TIME, ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_FLASH, ExifInterface.TAG_WHITE_BALANCE,
        ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_PROCESSING_METHOD, ExifInterface.TAG_GPS_TIMESTAMP, ExifInterface.TAG_GPS_DATESTAMP
    )

    @Throws(IOException::class)
    fun process(source: File, target: File, look: Look, strength: Float) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, bounds)
        val options = BitmapFactory.Options().apply {
            inMutable = true
            inPreferredConfig = Bitmap.Config.ARGB_8888
            // Very large sensors (50 MP and up) would need hundreds of MB; half size is still plenty.
            inSampleSize = if (bounds.outWidth.toLong() * bounds.outHeight > MAX_PIXELS) 2 else 1
        }
        val bitmap = BitmapFactory.decodeFile(source.path, options) ?: throw IOException("Photo could not be read")
        try {
            val sourceExif = ExifInterface(source)
            val width = bitmap.width
            LookEngine(
                look, strength, width, bitmap.height,
                sourceExif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL),
                readRow = { y, row -> bitmap.getPixels(row, 0, width, 0, y, width, 1) },
                writeRow = { y, row -> bitmap.setPixels(row, 0, width, 0, y, width, 1) }
            ).run()
            target.outputStream().use {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) throw IOException("Photo could not be written")
            }
            val exif = ExifInterface(target)
            copiedTags.forEach { tag -> sourceExif.getAttribute(tag)?.let { exif.setAttribute(tag, it) } }
            exif.setAttribute(ExifInterface.TAG_SOFTWARE, "AURIX Camera, ${look.label} look")
            exif.saveAttributes()
        } finally {
            bitmap.recycle()
        }
    }
}
