package com.aurix.camera

import android.graphics.Bitmap
import android.hardware.camera2.CaptureRequest
import androidx.annotation.DrawableRes
import androidx.camera.core.ImageCapture
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun IconControl(
    @DrawableRes icon: Int, label: String, state: String, active: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, badge: String? = null
) {
    val c = Aurix.colors
    val tint by animateColorAsState(if (active) c.accent else c.text, label = "tint")
    Box(
        modifier.size(46.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label; stateDescription = state },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(24.dp))
        if (badge != null) Text(badge, color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 2.dp))
    }
}

@Composable
internal fun TopBar(
    settings: CameraSettings, geoEnabled: Boolean, geoReady: Boolean,
    onFlash: () -> Unit, onTimer: () -> Unit, onGrid: () -> Unit, onGeo: () -> Unit, modifier: Modifier = Modifier
) {
    val c = Aurix.colors
    Row(modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(26.dp)) { drawIris(center, size.minDimension / 2, 0.42f, IrisColors, c.chassis) }
        Spacer(Modifier.width(9.dp))
        Text("AURIX", color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
        Spacer(Modifier.weight(1f))
        if (settings.mode != CaptureMode.VIDEO) {
            val (icon, state) = when (settings.flash) {
                ImageCapture.FLASH_MODE_ON -> R.drawable.ic_flash_on to "On"
                ImageCapture.FLASH_MODE_OFF -> R.drawable.ic_flash_off to "Off"
                else -> R.drawable.ic_flash_auto to "Automatic"
            }
            IconControl(icon, "Flash", state, settings.flash == ImageCapture.FLASH_MODE_ON, onFlash)
            IconControl(R.drawable.ic_timer, "Timer", if (settings.timerSeconds == 0) "Off" else "${settings.timerSeconds} seconds",
                settings.timerSeconds > 0, onTimer, badge = settings.timerSeconds.takeIf { it > 0 }?.toString())
        }
        IconControl(R.drawable.ic_grid, "Grid", if (settings.grid) "On" else "Off", settings.grid, onGrid)
        Box {
            IconControl(R.drawable.ic_place, "Save location in photos", if (geoEnabled) "On" else "Off", geoEnabled, onGeo)
            if (geoEnabled) Box(Modifier.align(Alignment.TopEnd).padding(9.dp).size(7.dp)
                .background(if (geoReady) c.good else c.accent, CircleShape))
        }
    }
}

/** The shutter button is the logo's iris: it closes while a photo is taken. */
@Composable
internal fun IrisShutter(video: Boolean, recording: Boolean, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = Aurix.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val open by animateFloatAsState(if (pressed || busy) 0f else 0.5f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "iris")
    val square by animateFloatAsState(if (recording) 1f else 0f, tween(220), label = "record")
    val label = when { video && recording -> "Stop recording"; video -> "Start recording"; else -> "Take photo" }
    Canvas(
        Modifier.size(84.dp).clip(CircleShape)
            .clickable(source, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        val alpha = if (enabled || busy) 1f else 0.4f
        drawCircle(c.text.copy(alpha = alpha), size.minDimension / 2 - 2.dp.toPx(), style = Stroke(3.dp.toPx()))
        val r = size.minDimension / 2 - 8.dp.toPx()
        if (video) {
            val side = r * 2 * (1f - 0.42f * square)
            drawRoundRect(c.record.copy(alpha = alpha), Offset(center.x - side / 2, center.y - side / 2), Size(side, side),
                CornerRadius(side / 2 * (1f - 0.72f * square)))
        } else drawIris(center, r, open.coerceIn(0f, 1f), IrisColors.map { it.copy(alpha = alpha) }, c.chassis)
    }
}

@Composable
internal fun GalleryButton(thumbnail: Bitmap?, onClick: () -> Unit) {
    val c = Aurix.colors
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.size(56.dp).clip(shape).background(c.panel).border(2.dp, c.line, shape)
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = "Open gallery" },
        contentAlignment = Alignment.Center
    ) {
        if (thumbnail != null) Image(thumbnail.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(painterResource(R.drawable.ic_photos), null, tint = c.text, modifier = Modifier.size(24.dp))
    }
}

@Composable
internal fun FlipButton(enabled: Boolean, onClick: () -> Unit) {
    val c = Aurix.colors
    Box(
        Modifier.size(56.dp).clip(CircleShape).background(c.panel).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Switch camera" },
        contentAlignment = Alignment.Center
    ) { Icon(painterResource(R.drawable.ic_flip), null, tint = c.text.copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(26.dp)) }
}

@Composable
internal fun ModeBar(settings: CameraSettings, enabled: Boolean, onMode: (CaptureMode) -> Unit, onScenes: () -> Unit) {
    val c = Aurix.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val scene = settings.scene
        Surface(onClick = onScenes, enabled = enabled, shape = RoundedCornerShape(50),
            color = if (scene != null) c.accent else c.raised, modifier = Modifier.weight(1f)) {
            Row(Modifier.height(44.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                val tint = if (scene != null) c.onAccent else c.text
                Icon(painterResource(R.drawable.ic_scenes), null, tint = tint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(scene?.label ?: "Scenes", color = tint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.clip(RoundedCornerShape(50)).background(c.panel)) {
            CaptureMode.entries.forEach { mode ->
                val selected = settings.mode == mode
                val fill by animateColorAsState(if (selected) c.text else Color.Transparent, label = "mode")
                Box(
                    Modifier.height(44.dp).widthIn(min = 58.dp).clip(RoundedCornerShape(50)).background(fill)
                        .selectable(selected, enabled = enabled, role = Role.Tab) { onMode(mode) }.padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(when (mode) { CaptureMode.PHOTO -> "Photo"; CaptureMode.VIDEO -> "Video"; CaptureMode.PRO -> "Pro" },
                        color = if (selected) c.chassis else c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun ZoomPills(zoom: Float, maxZoom: Float, onZoom: (Float) -> Unit) {
    val c = Aurix.colors
    val steps = listOf(1f, 2f, 5f, 10f).filter { it <= maxZoom + 0.01f }
    if (steps.size < 2) return
    val nearest = steps.lastOrNull { zoom >= it - 0.05f } ?: steps.first()
    Row(Modifier.clip(RoundedCornerShape(50)).background(c.chassis.copy(alpha = 0.6f)).padding(horizontal = 2.dp)) {
        steps.forEach { step ->
            val selected = step == nearest
            Box(Modifier.size(width = 46.dp, height = 40.dp).clip(CircleShape).selectable(selected, role = Role.RadioButton) { onZoom(step) },
                contentAlignment = Alignment.Center) {
                val exact = abs(zoom - step) < 0.05f
                Text(if (selected && !exact) formatZoom((zoom * 10).roundToInt() / 10f) else formatZoom(step),
                    color = if (selected) c.accent else c.text, fontSize = if (selected) 15.sp else 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun FloatingCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), color = Aurix.colors.panel.copy(alpha = 0.94f), shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Aurix.colors.line)) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), content = content)
    }
}

@Composable
internal fun SceneCard(scene: Scene, onClear: () -> Unit) {
    val c = Aurix.colors
    FloatingCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(scene.summary(), color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(scene.tip, color = c.text, fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
            }
            IconControl(R.drawable.ic_close, "Clear scene", scene.label, false, onClear)
        }
    }
}

@Composable
internal fun ProPanel(
    settings: CameraSettings, capabilities: ProCameraCapabilities?, evRange: ClosedFloatingPointRange<Float>, maxZoom: Float,
    onChange: (CameraSettings.() -> CameraSettings) -> Unit, modifier: Modifier = Modifier
) {
    val c = Aurix.colors
    FloatingCard(modifier) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(end = 8.dp)) {
            val iso = capabilities?.isoRange; val exposure = capabilities?.exposureTimeRangeNs
            val manual = capabilities?.manualSensorSupported == true && iso != null && exposure != null
            if (manual) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Manual exposure", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Switch(settings.manualExposure, { on -> onChange { copy(manualExposure = on) } },
                    modifier = Modifier.semantics { contentDescription = "Manual exposure" })
            } else Text("This camera does not support manual ISO and shutter.", color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
            if (manual && settings.manualExposure) {
                ProSlider("ISO", settings.iso.toString(), settings.iso.toFloat(), iso!!.first.toFloat()..iso.last.toFloat()) { v ->
                    onChange { copy(iso = v.roundToInt()) }
                }
                ProSlider("Shutter", formatShutter(settings.shutterNs), shutterToSlider(settings.shutterNs, exposure!!), 0f..1f) { v ->
                    onChange { copy(shutterNs = sliderToShutter(v, exposure)) }
                }
            } else if (evRange.endInclusive > evRange.start) {
                ProSlider("Exposure", formatEv(settings.ev), settings.ev.coerceIn(evRange), evRange) { v -> onChange { copy(ev = v) } }
            }
            if (maxZoom > 1.01f) ProSlider("Zoom", String.format(java.util.Locale.US, "%.1f×", settings.zoom), settings.zoom.coerceIn(1f, maxZoom), 1f..maxZoom) { v ->
                onChange { copy(zoom = v) }
            }
            val modes = listOf(CaptureRequest.CONTROL_AWB_MODE_AUTO, CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT,
                CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT, CaptureRequest.CONTROL_AWB_MODE_SHADE,
                CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT, CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
            ).filter { capabilities?.whiteBalanceModes?.contains(it) == true }
            if (modes.size > 1) {
                Text("White balance", color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    modes.forEach { mode ->
                        val on = settings.whiteBalance == mode
                        Box(Modifier.height(40.dp).clip(RoundedCornerShape(50)).background(if (on) c.accent else c.raised)
                            .selectable(on, role = Role.RadioButton) { onChange { copy(whiteBalance = mode) } }.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center) {
                            Text(whiteBalanceLabel(mode), color = if (on) c.onAccent else c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProSlider(label: String, value: String, position: Float, range: ClosedFloatingPointRange<Float>,
    onFinished: (() -> Unit)? = null, onChange: (Float) -> Unit) {
    val c = Aurix.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.muted, fontSize = 13.sp, modifier = Modifier.width(62.dp))
        Slider(position, onChange, onValueChangeFinished = onFinished, valueRange = range,
            modifier = Modifier.weight(1f).semantics { contentDescription = label })
        Text(value, color = c.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(58.dp))
    }
}
