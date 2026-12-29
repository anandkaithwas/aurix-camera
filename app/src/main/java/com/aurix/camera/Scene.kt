package com.aurix.camera

import android.hardware.camera2.CaptureRequest
import android.util.Range
import androidx.camera.core.ImageCapture

internal enum class SceneGroup(val label: String) { TIME("Time"), PLACE("Place"), SEASON("Season"), SUBJECT("Subject") }

/** How the camera may trade shutter speed against noise. */
internal enum class Motion { NORMAL, FAST, STEADY }

internal enum class Art { SUN_LOW, SUN_HIGH, MOON, HILLS, WAVES, TOWERS, TREES, RAIN, SNOW, LEAF, PERSON, SPEED, PLATE, FLOWER, PAGE, LIGHTS }

private const val WB_AUTO = CaptureRequest.CONTROL_AWB_MODE_AUTO
private const val WB_LAMP = CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
private const val WB_SUN = CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
private const val WB_CLOUD = CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
private const val F_AUTO = ImageCapture.FLASH_MODE_AUTO
private const val F_ON = ImageCapture.FLASH_MODE_ON
private const val F_OFF = ImageCapture.FLASH_MODE_OFF

/** A one-tap recipe: real camera settings (exposure, white balance, flash, zoom, frame rate) plus a finishing look. */
internal enum class Scene(
    val group: SceneGroup, val label: String, val art: Art, val look: Look, val strength: Float,
    val ev: Float, val whiteBalance: Int, val flash: Int, val tip: String,
    val zoom: Float = 1f, val motion: Motion = Motion.NORMAL
) {
    SUNRISE(SceneGroup.TIME, "Sunrise", Art.SUN_LOW, Look.GOLDEN, 0.6f, -0.3f, WB_CLOUD, F_OFF, "Put the sun at the edge of the frame, not the centre."),
    MORNING_FOG(SceneGroup.TIME, "Morning fog", Art.TREES, Look.MISTY, 0.85f, 0.3f, WB_AUTO, F_OFF, "Face the sun and keep trees behind your subject."),
    MIDDAY(SceneGroup.TIME, "Midday sun", Art.SUN_HIGH, Look.BLUE_SKY, 0.6f, -0.3f, WB_SUN, F_OFF, "Keep the sun behind you. Move faces into shade."),
    GOLDEN_HOUR(SceneGroup.TIME, "Golden hour", Art.SUN_LOW, Look.GOLDEN, 0.8f, -0.3f, WB_CLOUD, F_OFF, "Side light is best in the last hour before sunset."),
    SUNSET(SceneGroup.TIME, "Sunset silhouette", Art.TOWERS, Look.TEAL_SUNSET, 0.8f, -1f, WB_CLOUD, F_OFF, "Place a clear shape in front of the bright sky."),
    BLUE_HOUR(SceneGroup.TIME, "Blue hour", Art.TOWERS, Look.BLUE_HOUR, 0.8f, -0.3f, WB_SUN, F_OFF, "Rest the phone on something solid and use the timer.", motion = Motion.STEADY),
    NIGHT(SceneGroup.TIME, "Night lights", Art.MOON, Look.NIGHT, 0.8f, -0.3f, WB_AUTO, F_OFF, "Hold still for a second after you tap the shutter.", motion = Motion.STEADY),

    VILLAGE(SceneGroup.PLACE, "Village and fields", Art.HILLS, Look.DEEP_GREEN, 0.85f, -0.3f, WB_SUN, F_OFF, "Use a path or canal to lead into the picture."),
    RIVER(SceneGroup.PLACE, "River or lake", Art.WAVES, Look.TEAL_SUNSET, 0.75f, -0.3f, WB_SUN, F_OFF, "Get low so the reflection fills the lower half."),
    MOUNTAINS(SceneGroup.PLACE, "Mountains", Art.HILLS, Look.BLUE_SKY, 0.6f, -0.3f, WB_SUN, F_OFF, "Add a person or tree in front to show the scale."),
    BEACH(SceneGroup.PLACE, "Beach", Art.WAVES, Look.BEACH, 0.8f, 0.3f, WB_SUN, F_OFF, "Keep the horizon level. The grid helps."),
    TEMPLE(SceneGroup.PLACE, "Temple or monument", Art.TOWERS, Look.TEAL_SUNSET, 0.8f, -0.3f, WB_CLOUD, F_OFF, "Step back and hold the phone upright, so walls stay straight."),
    STREET(SceneGroup.PLACE, "City street", Art.TOWERS, Look.FILM, 0.85f, 0f, WB_AUTO, F_OFF, "Find good light first, then wait for someone to walk in.", motion = Motion.FAST),
    FOREST(SceneGroup.PLACE, "Forest", Art.TREES, Look.DEEP_GREEN, 0.7f, -0.3f, WB_CLOUD, F_OFF, "Cloudy days give cleaner greens than strong sun."),
    INDOORS(SceneGroup.PLACE, "Indoors", Art.LIGHTS, Look.PORTRAIT, 0.6f, 0.3f, WB_AUTO, F_OFF, "Turn your subject towards a window."),

    SPRING(SceneGroup.SEASON, "Spring", Art.FLOWER, Look.VIVID, 0.6f, 0.3f, WB_SUN, F_OFF, "Shoot through flowers close to the lens for soft colour."),
    SUMMER(SceneGroup.SEASON, "Summer", Art.SUN_HIGH, Look.BLUE_SKY, 0.7f, -0.3f, WB_SUN, F_OFF, "Before 9 am and after 5 pm the light is much softer."),
    MONSOON(SceneGroup.SEASON, "Monsoon", Art.RAIN, Look.MONSOON, 0.85f, 0f, WB_CLOUD, F_OFF, "Look for reflections in puddles. Keep the lens dry."),
    AUTUMN(SceneGroup.SEASON, "Autumn and harvest", Art.LEAF, Look.AUTUMN, 0.85f, 0f, WB_CLOUD, F_OFF, "Light from behind makes leaves and crops glow."),
    WINTER(SceneGroup.SEASON, "Winter", Art.SNOW, Look.WINTER, 0.8f, 0.7f, WB_SUN, F_OFF, "One strong colour stands out well in fog or snow."),

    PORTRAIT(SceneGroup.SUBJECT, "Portrait", Art.PERSON, Look.PORTRAIT, 0.85f, 0.3f, WB_AUTO, F_OFF, "Tap the eyes to focus. Step back rather than going close.", zoom = 2f),
    BACKLIT(SceneGroup.SUBJECT, "Person against light", Art.PERSON, Look.PORTRAIT, 0.7f, 0.7f, WB_AUTO, F_ON, "The flash fills the face. Stay within two metres."),
    ACTION(SceneGroup.SUBJECT, "Kids, pets, sport", Art.SPEED, Look.VIVID, 0.5f, -0.7f, WB_AUTO, F_OFF, "Works best in bright light. Move the phone with them.", motion = Motion.FAST),
    FOOD(SceneGroup.SUBJECT, "Food", Art.PLATE, Look.VIVID, 0.6f, 0.3f, WB_AUTO, F_OFF, "Use window light from the side, never the flash.", zoom = 1.5f),
    FLOWERS(SceneGroup.SUBJECT, "Flowers, close-ups", Art.FLOWER, Look.VIVID, 0.7f, -0.3f, WB_SUN, F_OFF, "Stay 15 cm or more away, then tap to focus.", zoom = 2f),
    PRODUCT(SceneGroup.SUBJECT, "Product", Art.PLATE, Look.NONE, 0.85f, 0.7f, WB_AUTO, F_OFF, "A plain white sheet behind it is enough.", zoom = 2f),
    DOCUMENT(SceneGroup.SUBJECT, "Document", Art.PAGE, Look.NONE, 0.85f, 0.7f, WB_AUTO, F_OFF, "Hold the phone flat above the page, clear of its shadow."),
    MOON(SceneGroup.SUBJECT, "Moon", Art.MOON, Look.MONO, 0.6f, -2f, WB_SUN, F_OFF, "Tap the moon to focus, and lean on a wall.", zoom = 10f),
    DIYAS(SceneGroup.SUBJECT, "Diyas and lamps", Art.LIGHTS, Look.GOLDEN, 0.45f, -0.7f, WB_LAMP, F_OFF, "Let the flames light the face. Turn off room lights.", motion = Motion.STEADY),
    DRAMA(SceneGroup.SUBJECT, "Black and white", Art.PERSON, Look.MONO, 1f, -0.3f, WB_AUTO, F_OFF, "Look for one light source and deep shadow.")
}

internal fun whiteBalanceLabel(mode: Int) = when (mode) {
    CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT -> "Daylight"
    CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT -> "Cloudy"
    CaptureRequest.CONTROL_AWB_MODE_SHADE -> "Shade"
    CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT -> "Tube light"
    CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT -> "Bulb"
    else -> "Auto"
}

internal fun formatEv(stops: Float): String =
    if (kotlin.math.abs(stops) < 0.05f) "0" else String.format(java.util.Locale.US, "%+.1f", stops).replace('-', '−')

internal fun formatZoom(zoom: Float): String =
    (if (zoom % 1f == 0f) zoom.toInt().toString() else String.format(java.util.Locale.US, "%.1f", zoom)) + "×"

/** The settings a scene changes, in words. */
internal fun Scene.summary(): String = listOfNotNull(
    if (ev != 0f) "EV " + formatEv(ev) else null,
    if (whiteBalance != WB_AUTO) whiteBalanceLabel(whiteBalance) + " WB" else null,
    if (zoom != 1f) formatZoom(zoom) else null,
    if (flash == F_ON) "Flash on" else null,
    when (motion) { Motion.FAST -> "Fast"; Motion.STEADY -> "Slow shutter"; Motion.NORMAL -> null }
).joinToString("  ·  ").ifEmpty { "Auto exposure" }

/** Scenes that suit the clock and the Indian calendar. Offline, so it never needs a location. */
internal fun suggestedScenes(month: Int, hour: Int): List<Scene> {
    val foggy = month == 12 || month <= 2
    val time = when (hour) {
        in 5..6 -> if (foggy) Scene.MORNING_FOG else Scene.SUNRISE
        in 7..9 -> if (foggy) Scene.MORNING_FOG else Scene.VILLAGE
        in 10..15 -> Scene.MIDDAY
        in 16..17 -> Scene.GOLDEN_HOUR
        18 -> if (foggy) Scene.BLUE_HOUR else Scene.SUNSET
        19 -> if (foggy) Scene.NIGHT else Scene.BLUE_HOUR
        else -> Scene.NIGHT
    }
    val season = when (month) {
        12, 1, 2 -> Scene.WINTER
        3, 4 -> Scene.SPRING
        5, 6 -> Scene.SUMMER
        in 7..9 -> Scene.MONSOON
        else -> Scene.AUTUMN
    }
    val dark = hour >= 19 || hour < 5
    return listOf(time, if (dark) Scene.DIYAS else season, if (dark) Scene.INDOORS else Scene.PORTRAIT)
}

/** Picks a frame-rate range the camera really offers; null leaves the camera's own choice alone. */
internal fun frameRateFor(motion: Motion, available: List<IntRange>): IntRange? {
    val usable = available.filter { it.last in 24..30 }
    return when (motion) {
        Motion.NORMAL -> null
        // A high minimum rate stops the camera from choosing a slow, blurry shutter.
        Motion.FAST -> usable.maxWithOrNull(compareBy({ it.first }, { it.last }))
        // A low minimum rate lets the shutter stay open longer in the dark.
        Motion.STEADY -> usable.minWithOrNull(compareBy({ it.first }, { -it.last }))
    }
}

internal fun IntRange.toCameraRange(): Range<Int> = Range(first, last)
