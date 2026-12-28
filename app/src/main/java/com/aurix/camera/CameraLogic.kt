package com.aurix.camera

import android.view.Surface
import androidx.camera.video.VideoRecordEvent
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

private const val MAX_FIX_AGE_NS = 120_000_000_000L
private const val MAX_FIX_ACCURACY_M = 100f

/** Uses the monotonic clock: a phone clock running behind GPS time must not reject a fresh fix. */
internal fun isUsableFix(fixElapsedNs: Long, nowElapsedNs: Long, accuracyM: Float?): Boolean =
    accuracyM != null && accuracyM <= MAX_FIX_ACCURACY_M && nowElapsedNs - fixElapsedNs <= MAX_FIX_AGE_NS

/** Shutter speeds span several orders of magnitude, so the slider position (0..1) is logarithmic. */
internal fun shutterToSlider(exposureNs: Long, range: LongRange): Float {
    if (range.last <= range.first) return 0f
    val low = ln(range.first.coerceAtLeast(1L).toDouble())
    val high = ln(range.last.toDouble())
    return ((ln(exposureNs.coerceAtLeast(1L).toDouble()) - low) / (high - low)).toFloat().coerceIn(0f, 1f)
}

internal fun sliderToShutter(position: Float, range: LongRange): Long {
    val low = ln(range.first.coerceAtLeast(1L).toDouble())
    val high = ln(range.last.coerceAtLeast(1L).toDouble())
    return exp(low + (high - low) * position).toLong().coerceIn(range.first, range.last)
}

internal fun formatShutter(exposureTimeNs: Long): String {
    if (exposureTimeNs <= 0L) return "—"
    val seconds = exposureTimeNs / 1_000_000_000.0
    return if (seconds >= 0.3) String.format(java.util.Locale.US, "%.1fs", seconds)
    else "1/" + (1.0 / seconds).roundToInt()
}

/** Maps OrientationEventListener degrees to the rotation CameraX should write into the file. */
internal fun surfaceRotationFor(degrees: Int): Int = when (degrees) {
    in 45..134 -> Surface.ROTATION_270
    in 135..224 -> Surface.ROTATION_180
    in 225..314 -> Surface.ROTATION_90
    else -> Surface.ROTATION_0
}

/** Some finalize "errors" only mean recording ended early; the file is complete and playable. */
internal fun isVideoSaved(error: Int): Boolean = when (error) {
    VideoRecordEvent.Finalize.ERROR_NONE,
    VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE,
    VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED,
    VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED -> true
    else -> false
}
