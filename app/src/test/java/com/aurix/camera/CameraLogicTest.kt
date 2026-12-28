package com.aurix.camera

import android.view.Surface
import androidx.camera.video.VideoRecordEvent.Finalize
import org.junit.Assert.*
import org.junit.Test

class CameraLogicTest {
    private val range = 14_000L..30_000_000_000L

    @Test fun shutterLabelsAreRounded() {
        assertEquals("1/60", formatShutter(16_666_667L))
        assertEquals("1/1000", formatShutter(1_000_000L))
        assertEquals("0.7s", formatShutter(700_000_000L))
        assertEquals("30.0s", formatShutter(30_000_000_000L))
    }

    @Test fun shutterSliderRoundTripsAndStaysInRange() {
        assertEquals(range.first, sliderToShutter(0f, range))
        assertTrue(sliderToShutter(1f, range) in range)
        val position = shutterToSlider(16_666_667L, range)
        assertTrue("1/60 should sit mid-slider, was $position", position in 0.3f..0.7f)
        assertEquals("1/60", formatShutter(sliderToShutter(position, range)))
    }

    @Test fun locationFixRules() {
        assertTrue(isUsableFix(1_000L, 2_000L, 20f))
        assertTrue(isUsableFix(3_000L, 2_000L, 20f))
        assertFalse(isUsableFix(0L, 121_000_000_000L, 20f))
        assertFalse(isUsableFix(1_000L, 2_000L, 2000f))
        assertFalse(isUsableFix(1_000L, 2_000L, null))
    }

    @Test fun rotationMapping() {
        assertEquals(Surface.ROTATION_0, surfaceRotationFor(350))
        assertEquals(Surface.ROTATION_270, surfaceRotationFor(90))
        assertEquals(Surface.ROTATION_180, surfaceRotationFor(180))
        assertEquals(Surface.ROTATION_90, surfaceRotationFor(270))
    }

    @Test fun backgroundedVideoCountsAsSaved() {
        assertTrue(isVideoSaved(Finalize.ERROR_SOURCE_INACTIVE))
        assertFalse(isVideoSaved(Finalize.ERROR_NO_VALID_DATA))
    }
}
