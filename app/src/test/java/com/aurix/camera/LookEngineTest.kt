package com.aurix.camera

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookEngineTest {
    private val w = 60
    private val h = 80
    private val skyBlue = 0xFF9CC4F0.toInt()
    private val grass = 0xFF5F7A3A.toInt()

    /** Pale sky above, grass below. */
    private fun scene() = IntArray(w * h) { if (it / w < h / 2) skyBlue else grass }

    private fun run(look: Look, strength: Float, px: IntArray, width: Int = w, height: Int = h, orientation: Int = 1): IntArray {
        LookEngine(look, strength, width, height, orientation,
            { y, row -> px.copyInto(row, 0, y * width, (y + 1) * width) },
            { y, row -> row.copyInto(px, y * width) }).run()
        return px
    }

    private fun red(p: Int) = p shr 16 and 255
    private fun blue(p: Int) = p and 255

    @Test fun originalLeavesPixelsAlone() = assertArrayEquals(scene(), run(Look.NONE, 1f, scene()))

    @Test fun everyLookChangesThePhotoAndKeepsItOpaque() {
        for (look in Look.entries - Look.NONE) {
            val out = run(look, 1f, scene())
            assertTrue(look.name, out.indices.any { out[it] != scene()[it] })
            assertTrue(look.name, out.all { it ushr 24 == 255 })
        }
    }

    @Test fun strengthScalesTheEffect() {
        fun change(s: Float) = Math.abs(red(run(Look.GOLDEN, s, scene())[w * 5 + 5]) - red(skyBlue))
        assertTrue(change(0.3f) in 1 until change(1f))
    }

    @Test fun goldenWarmsTheSky() {
        val sky = run(Look.GOLDEN, 1f, scene())[w * 10 + 30]
        assertTrue(red(sky) > blue(sky) + 40)
    }

    @Test fun sidewaysPhotosAreGradedTheRightWayUp() {
        val upright = run(Look.TEAL_SUNSET, 1f, scene())
        // Orientation 6 stores the photo rotated: stored (x, y) is shown at (h - 1 - y, x).
        val stored = IntArray(w * h)
        for (y in 0 until w) for (x in 0 until h) stored[y * h + x] = scene()[x * w + (w - 1 - y)]
        run(Look.TEAL_SUNSET, 1f, stored, width = h, height = w, orientation = 6)
        for ((ux, uy) in listOf(30 to 5, 10 to 20, 50 to 70)) {
            val a = upright[uy * w + ux]; val b = stored[(w - 1 - ux) * h + uy]
            assertEquals(red(a).toDouble(), red(b).toDouble(), 6.0)
            assertEquals(blue(a).toDouble(), blue(b).toDouble(), 6.0)
        }
    }

    @Test fun previewMatrixIsNeutralWithoutALook() {
        val identity = FloatArray(20) { if (it % 6 == 0) 1f else 0f }
        assertArrayEquals(identity, previewMatrix(Look.NONE, 1f), 1e-3f)
    }

    @Test fun previewNeverTintsBlack() {
        for (look in Look.entries) {
            val m = previewMatrix(look, 1f)
            assertTrue(look.name, m[4] <= 0f && m[9] <= 0f && m[14] <= 0f)
        }
    }
}
