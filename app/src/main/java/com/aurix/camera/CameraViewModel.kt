package com.aurix.camera

import android.app.Application
import android.content.Context
import android.hardware.camera2.CaptureRequest
import androidx.camera.core.ImageCapture
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal enum class CaptureMode { PHOTO, VIDEO, PRO }

/** Everything the photographer has chosen. The camera is always set from this, never the other way round. */
internal data class CameraSettings(
    val mode: CaptureMode = CaptureMode.PHOTO,
    val scene: Scene? = null,
    val look: Look = Look.NONE,
    val strength: Float = 0.85f,
    val ev: Float = 0f,
    val whiteBalance: Int = CaptureRequest.CONTROL_AWB_MODE_AUTO,
    val flash: Int = ImageCapture.FLASH_MODE_AUTO,
    val zoom: Float = 1f,
    val motion: Motion = Motion.NORMAL,
    val manualExposure: Boolean = false,
    val iso: Int = 100,
    val shutterNs: Long = 16_666_667L,
    val grid: Boolean = false,
    val timerSeconds: Int = 0
) {
    /** Looks are applied to photos only. */
    val activeLook: Look get() = if (mode == CaptureMode.VIDEO) Look.NONE else look

    private fun automatic() = copy(
        scene = null, ev = 0f, whiteBalance = CaptureRequest.CONTROL_AWB_MODE_AUTO,
        motion = Motion.NORMAL, manualExposure = false
    )

    fun withMode(next: CaptureMode): CameraSettings = when {
        next == mode -> this
        // PRO starts from what the scene had set, where every value can be seen and changed.
        next == CaptureMode.PRO -> copy(mode = next, scene = null, motion = Motion.NORMAL)
        // Elsewhere those controls are hidden, so they must not stay in force.
        else -> automatic().copy(mode = next, flash = if (scene != null) ImageCapture.FLASH_MODE_AUTO else flash)
    }

    fun withScene(next: Scene): CameraSettings = automatic().copy(
        mode = CaptureMode.PHOTO, scene = next, look = next.look, strength = next.strength, ev = next.ev,
        whiteBalance = next.whiteBalance, flash = next.flash, zoom = next.zoom, motion = next.motion
    )

    fun withoutScene(): CameraSettings =
        automatic().copy(look = Look.NONE, flash = ImageCapture.FLASH_MODE_AUTO, zoom = 1f)

    fun withNextFlash(): CameraSettings = copy(
        flash = when (flash) {
            ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
            ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_OFF
            else -> ImageCapture.FLASH_MODE_AUTO
        }
    )

    fun withNextTimer(): CameraSettings = copy(timerSeconds = when (timerSeconds) { 0 -> 3; 3 -> 10; else -> 0 })
}

/** Remembers the last look between launches. */
internal class LookStore(context: Context) {
    private val prefs = context.getSharedPreferences("looks", Context.MODE_PRIVATE)
    fun look(): Look = Look.entries.find { it.name == prefs.getString("look", null) } ?: Look.NONE
    fun strength(): Float = prefs.getFloat("strength", 0.85f)
    fun save(look: Look, strength: Float) = prefs.edit().putString("look", look.name).putFloat("strength", strength).apply()
}

internal class CameraViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LookStore(application)
    private val state = MutableStateFlow(CameraSettings(look = store.look(), strength = store.strength()))
    val settings: StateFlow<CameraSettings> = state.asStateFlow()

    fun change(transform: CameraSettings.() -> CameraSettings) = state.update { it.transform() }

    fun chooseLook(look: Look) {
        change { copy(look = look) }
        rememberLook()
    }

    /** Leaves the scene and brings back the look the person last picked. */
    fun clearScene() = change { withoutScene().copy(look = store.look(), strength = store.strength()) }

    /** Scene looks are temporary; only looks picked by hand are kept for next time. */
    fun rememberLook() = state.value.let { store.save(it.look, it.strength) }
}
