package com.aurix.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LookProcessorTest {
    @Test fun gradesARealJpegAndKeepsItsMetadata() {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val source = File(dir, "source.jpg"); val target = File(dir, "target.jpg")
        val bitmap = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.rgb(95, 122, 58))
            drawRect(0f, 0f, 1600f, 600f, Paint().apply { color = Color.rgb(156, 196, 240) })
        }
        source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        ExifInterface(source).apply {
            setLatLong(26.85, 80.95)
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            saveAttributes()
        }
        for (look in Look.entries - Look.NONE) {
            LookProcessor.process(source, target, look, 1f)
            val out = BitmapFactory.decodeFile(target.path)
            assertEquals(look.name, 1600, out.width)
            assertEquals(look.name, 1200, out.height)
            assertTrue(look.name, out.getPixel(800, 100) != bitmap.getPixel(800, 100))
            val position = ExifInterface(target).latLong
            assertNotNull(look.name, position)
            assertEquals(26.85, position!![0], 0.001)
        }
        source.delete(); target.delete()
    }
}
