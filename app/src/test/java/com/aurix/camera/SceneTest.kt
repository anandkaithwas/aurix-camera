package com.aurix.camera

import android.hardware.camera2.CaptureRequest
import androidx.camera.core.ImageCapture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneTest {
    @Test fun everyGroupHasSeveralScenes() =
        SceneGroup.entries.forEach { g -> assertTrue(g.name, Scene.entries.count { it.group == g } >= 5) }

    @Test fun sceneSetsTheCamera() {
        val s = CameraSettings(manualExposure = true).withScene(Scene.PORTRAIT)
        assertEquals(Look.PORTRAIT, s.look)
        assertEquals(2f, s.zoom)
        assertEquals(0.3f, s.ev)
        assertEquals(false, s.manualExposure)
    }

    @Test fun nothingHiddenStaysOnAfterLeavingASceneOrPro() {
        val video = CameraSettings().withScene(Scene.SUNSET).withMode(CaptureMode.VIDEO)
        assertEquals(0f, video.ev)
        assertEquals(CaptureRequest.CONTROL_AWB_MODE_AUTO, video.whiteBalance)
        assertEquals(ImageCapture.FLASH_MODE_AUTO, video.flash)
        assertNull(video.scene)
        assertEquals(Look.NONE, video.activeLook)
        val photo = CameraSettings(mode = CaptureMode.PRO, manualExposure = true, ev = 1f).withMode(CaptureMode.PHOTO)
        assertEquals(false, photo.manualExposure)
        assertEquals(0f, photo.ev)
    }

    @Test fun proStartsFromTheSceneValues() = assertEquals(-1f, CameraSettings().withScene(Scene.SUNSET).withMode(CaptureMode.PRO).ev)

    @Test fun suggestionsFollowClockAndSeason() {
        assertEquals(Scene.MORNING_FOG, suggestedScenes(12, 7).first())
        assertEquals(Scene.MIDDAY, suggestedScenes(5, 13).first())
        assertTrue(Scene.MONSOON in suggestedScenes(8, 11))
        for (m in 1..12) for (h in 0..23) assertEquals("$m $h", 3, suggestedScenes(m, h).distinct().size)
    }

    @Test fun frameRateStaysWithinWhatTheCameraOffers() {
        val rates = listOf(15..15, 7..30, 15..30, 30..30, 60..60)
        assertEquals(30..30, frameRateFor(Motion.FAST, rates))
        assertEquals(7..30, frameRateFor(Motion.STEADY, rates))
        assertNull(frameRateFor(Motion.NORMAL, rates))
        assertNull(frameRateFor(Motion.FAST, emptyList()))
    }

    @Test fun summariesReadWell() {
        assertEquals("EV +0.3  ·  2×", Scene.PORTRAIT.summary())
        assertEquals("EV −2.0  ·  Daylight WB  ·  10×", Scene.MOON.summary())
    }
}
