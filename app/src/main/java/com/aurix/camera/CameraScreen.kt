package com.aurix.camera

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

internal data class ProCameraCapabilities(
    val manualSensorSupported: Boolean,
    val isoRange: IntRange?,
    val exposureTimeRangeNs: LongRange?,
    val whiteBalanceModes: Set<Int>,
    val frameRates: List<IntRange> = emptyList()
)

@OptIn(ExperimentalCamera2Interop::class)
private fun readProCameraCapabilities(camera: Camera): ProCameraCapabilities {
    val info = Camera2CameraInfo.from(camera.cameraInfo)
    val capabilities = info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toSet().orEmpty()
    val iso = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
    val exposure = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
    val awb = info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)?.toSet().orEmpty()
    val rates = info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
        ?.map { it.lower..it.upper }.orEmpty()
    val manual = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in capabilities
    return ProCameraCapabilities(manual && iso != null && exposure != null, iso?.let { it.lower..it.upper },
        exposure?.let { it.lower..it.upper }, awb, rates)
}

/** Sends every setting at once. An option left out returns to CameraX, which is what lets automatic flash work. */
@OptIn(ExperimentalCamera2Interop::class)
private fun applySettings(camera: Camera, capabilities: ProCameraCapabilities, settings: CameraSettings) {
    val builder = CaptureRequestOptions.Builder()
    val manual = settings.manualExposure && capabilities.manualSensorSupported
    if (manual) {
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
        builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, settings.iso)
        builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, settings.shutterNs)
    } else frameRateFor(settings.motion, capabilities.frameRates)?.let {
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it.toCameraRange())
    }
    if (settings.whiteBalance != CaptureRequest.CONTROL_AWB_MODE_AUTO && settings.whiteBalance in capabilities.whiteBalanceModes) {
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, settings.whiteBalance)
    }
    Camera2CameraControl.from(camera.cameraControl).setCaptureRequestOptions(builder.build())
    if (!manual) {
        val exposure = camera.cameraInfo.exposureState
        val step = exposure.exposureCompensationStep.toFloat()
        if (exposure.isExposureCompensationSupported && step > 0f) camera.cameraControl.setExposureCompensationIndex(
            (settings.ev / step).roundToInt().coerceIn(exposure.exposureCompensationRange.lower, exposure.exposureCompensationRange.upper))
    }
}

@SuppressLint("MissingPermission") // audio is only enabled after RECORD_AUDIO was granted
@Composable
internal fun CameraScreen(viewModel: CameraViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val videoMode = settings.mode == CaptureMode.VIDEO
    val repository = remember { PhotoRepository(context.applicationContext) }

    var cameraGranted by remember { mutableStateOf(hasPermission(context, Manifest.permission.CAMERA)) }
    var locationGranted by remember { mutableStateOf(hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)) }
    var geoEnabled by remember { mutableStateOf(false) }
    var currentLocation by remember { mutableStateOf<Location?>(null) }

    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var bindAttempt by remember { mutableStateOf(0) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var capabilities by remember { mutableStateOf<ProCameraCapabilities?>(null) }
    var evRange by remember { mutableStateOf(0f..0f) }
    var maxZoom by remember { mutableStateOf(1f) }
    var cameraReady by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }

    var recording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordedSeconds by remember { mutableStateOf(0L) }
    var isCapturing by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf<Int?>(null) }
    var countdownJob by remember { mutableStateOf<Job?>(null) }

    var showGallery by remember { mutableStateOf(false) }
    var showScenes by remember { mutableStateOf(false) }
    var showCard by remember { mutableStateOf(false) }
    var thumbnail by remember { mutableStateOf<Bitmap?>(null) }
    var savedCount by remember { mutableStateOf(0) }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        countdown = null
    }

    fun beginVideoRecording(withAudio: Boolean) {
        val capture = videoCapture ?: return
        if (recording != null) return
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "AURIX_VIDEO_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/AURIX Camera")
        }
        val output = MediaStoreOutputOptions.Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values).build()
        try {
            var pending = capture.output.prepareRecording(context, output)
            if (withAudio) pending = pending.withAudioEnabled()
            recordedSeconds = 0
            recording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                recordedSeconds = TimeUnit.NANOSECONDS.toSeconds(event.recordingStats.recordedDurationNanos)
                if (event is VideoRecordEvent.Finalize) {
                    recording = null
                    isRecording = false
                    toast(if (isVideoSaved(event.error)) "Video saved to Movies/AURIX Camera" else "Video recording failed (error ${event.error})")
                }
            }
            isRecording = true
        } catch (error: Exception) {
            recording = null
            isRecording = false
            toast("Unable to start video: ${error.message}")
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toast("Microphone not allowed: recording without sound")
        beginVideoRecording(granted)
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraGranted = granted
        // Once Android stops showing the prompt, only the settings page can grant the permission.
        val activity = context as? Activity
        if (!granted && activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)) {
            toast("Allow Camera under Permissions")
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        }
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        locationGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (locationGranted) geoEnabled = true else toast("Geotagging needs precise location permission")
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    cameraGranted = hasPermission(context, Manifest.permission.CAMERA)
                    locationGranted = hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                }
                Lifecycle.Event.ON_STOP -> cancelCountdown()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The screen is locked to portrait, so the real rotation has to come from the sensor.
    DisposableEffect(imageCapture, videoCapture) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(degrees: Int) {
                if (degrees == ORIENTATION_UNKNOWN) return
                val rotation = surfaceRotationFor(degrees)
                imageCapture?.targetRotation = rotation
                if (!isRecording) videoCapture?.targetRotation = rotation
            }
        }
        listener.enable()
        onDispose { listener.disable() }
    }

    DisposableEffect(geoEnabled, locationGranted) {
        if (geoEnabled && locationGranted) {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            // A lambda would crash on Android 10, where these callbacks have no default implementation.
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) { currentLocation = location }
                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            }
            try {
                manager.allProviders.filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }.forEach { provider ->
                    manager.getLastKnownLocation(provider)?.let { last ->
                        if (last.elapsedRealtimeNanos > (currentLocation?.elapsedRealtimeNanos ?: 0L)) currentLocation = last
                    }
                    manager.requestLocationUpdates(provider, 1500L, 0f, listener, Looper.getMainLooper())
                }
            } catch (_: SecurityException) {
                locationGranted = false
                geoEnabled = false
            }
            onDispose { manager.removeUpdates(listener) }
        } else onDispose { }
    }

    LaunchedEffect(savedCount, showGallery) {
        if (!showGallery) thumbnail = withContext(Dispatchers.IO) { repository.latestThumbnail() }
    }

    if (showGallery) {
        AurixTheme { GalleryScreen(repository, onBack = { showGallery = false }) }
        return
    }

    LaunchedEffect(settings.flash, imageCapture) { imageCapture?.flashMode = settings.flash }
    LaunchedEffect(settings.zoom, activeCamera) { activeCamera?.cameraControl?.setZoomRatio(settings.zoom.coerceIn(1f, maxZoom)) }
    LaunchedEffect(activeCamera, capabilities, settings.ev, settings.whiteBalance, settings.motion,
        settings.manualExposure, settings.iso, settings.shutterNs) {
        val camera = activeCamera ?: return@LaunchedEffect
        val known = capabilities ?: return@LaunchedEffect
        runCatching { applySettings(camera, known, settings) }.onFailure { toast("Camera rejected this setting") }
    }

    fun performCapture() {
        val capture = imageCapture ?: return
        if (isCapturing) return
        val location = if (geoEnabled) currentLocation?.takeIf(::isUsableFix) else null
        val look = settings.activeLook
        val strength = settings.strength
        isCapturing = true
        showCard = false
        val temp = File(context.cacheDir, "capture_" + System.currentTimeMillis() + ".jpg")
        capture.takePicture(ImageCapture.OutputFileOptions.Builder(temp).build(), ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    scope.launch {
                        val result = runCatching { withContext(Dispatchers.IO) { PhotoSaver.publishJpeg(context, temp, location) } }
                        // The untouched photo is already safe, so a failure here never loses the shot.
                        val graded = if (result.isSuccess && look != Look.NONE) runCatching {
                            withContext(Dispatchers.Default) {
                                val edited = File(context.cacheDir, "look_" + temp.name)
                                try {
                                    LookProcessor.process(temp, edited, look, strength)
                                    PhotoSaver.publishJpeg(context, edited, null, "_" + look.name)
                                } finally { edited.delete() }
                            }
                        } else null
                        temp.delete()
                        isCapturing = false
                        savedCount++
                        val saved = when {
                            result.isFailure -> "Could not save photo: " + result.exceptionOrNull()?.message
                            graded?.isFailure == true -> "Original saved, but the ${look.title} look failed"
                            graded != null -> "Original and ${look.title} saved"
                            else -> "Photo saved"
                        }
                        toast(saved + when {
                            result.isFailure || !geoEnabled -> ""
                            location != null -> " with location"
                            else -> " without location: no accurate GPS yet"
                        })
                    }
                }
                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    temp.delete()
                    toast("Capture failed: " + exception.message)
                }
            })
    }

    fun onShutter() {
        when {
            videoMode && isRecording -> recording?.stop()
            videoMode -> if (hasPermission(context, Manifest.permission.RECORD_AUDIO)) beginVideoRecording(true)
                else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            isCapturing || countdown != null -> Unit
            settings.timerSeconds > 0 -> countdownJob = scope.launch {
                for (remaining in settings.timerSeconds downTo 1) {
                    countdown = remaining
                    delay(1000)
                }
                countdown = null
                performCapture()
            }
            else -> performCapture()
        }
    }

    val colors = Aurix.colors
    Box(Modifier.fillMaxSize().background(colors.chassis)) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
            // The frame matches the saved picture: 3:4 for photos, 9:16 for video.
            if (cameraGranted) Box(
                Modifier.align(Alignment.TopCenter).padding(top = if (videoMode) 0.dp else 52.dp)
                    .then(if (videoMode) Modifier.fillMaxHeight().aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                        else Modifier.fillMaxWidth().widthIn(max = maxHeight * 0.75f).aspectRatio(3f / 4f))
                    .clip(RoundedCornerShape(24.dp)).background(Color.Black)
            ) {
                Box(Modifier.fillMaxSize()) {
                    val look = settings.activeLook
                    key(lensFacing, bindAttempt) {
                        CameraPreview(
                            lensFacing = lensFacing,
                            colorMatrix = remember(look, settings.strength) { if (look == Look.NONE) null else previewMatrix(look, settings.strength) },
                            onPinch = { factor -> viewModel.change { copy(zoom = (zoom * factor).coerceIn(1f, maxZoom)) } },
                            onCaptureReady = { capture, camera, video ->
                                imageCapture = capture
                                videoCapture = video
                                maxZoom = camera.cameraInfo.zoomState.value?.maxZoomRatio ?: 1f
                                val exposure = camera.cameraInfo.exposureState
                                val step = exposure.exposureCompensationStep.toFloat()
                                evRange = (exposure.exposureCompensationRange.lower * step)..(exposure.exposureCompensationRange.upper * step)
                                val known = readProCameraCapabilities(camera)
                                capabilities = known
                                viewModel.change {
                                    copy(iso = known.isoRange?.let { iso.coerceIn(it) } ?: iso,
                                        shutterNs = known.exposureTimeRangeNs?.let { shutterNs.coerceIn(it) } ?: shutterNs,
                                        zoom = zoom.coerceIn(1f, maxZoom))
                                }
                                activeCamera = camera
                                cameraReady = true
                                cameraFailed = false
                            },
                            onCameraUnavailable = {
                                cameraReady = false; cameraFailed = true
                                activeCamera = null; imageCapture = null; videoCapture = null
                            }
                        )
                    }
                    if (cameraReady && look.sky > 0f) {
                        // Rough stand-in for the sky recolouring, which is only done properly on the saved photo.
                        val alpha = look.sky * settings.strength * 0.5f
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                            0f to Color(look.skyTop.r, look.skyTop.g, look.skyTop.b, alpha),
                            0.4f to Color(look.skyHorizon.r, look.skyHorizon.g, look.skyHorizon.b, alpha * 0.6f),
                            0.6f to Color(look.skyHorizon.r, look.skyHorizon.g, look.skyHorizon.b, 0f)
                        )))
                    }
                    if (settings.grid) Canvas(Modifier.fillMaxSize()) {
                        for (i in 1..2) {
                            val x = size.width * i / 3f; val y = size.height * i / 3f
                            drawLine(Color.White.copy(alpha = 0.45f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                            drawLine(Color.White.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        }
                    }
                }
            }
        }

        // Keeps controls readable where they lie over the picture on shorter phones.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(330.dp).background(Brush.verticalGradient(
            0f to Color.Transparent, 0.35f to colors.chassis.copy(alpha = 0.72f), 1f to colors.chassis)))

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopBar(
                settings, geoEnabled, geoReady = currentLocation?.let(::isUsableFix) == true,
                onFlash = { viewModel.change { withNextFlash() } },
                onTimer = { cancelCountdown(); viewModel.change { withNextTimer() } },
                onGrid = { viewModel.change { copy(grid = !grid) } },
                onGeo = {
                    if (geoEnabled) geoEnabled = false
                    else if (locationGranted) geoEnabled = true
                    else locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
            )
            if (!cameraGranted) {
                PermissionPrompt(Modifier.weight(1f)) { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                return@Column
            }
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (isRecording) Row(Modifier.clip(CircleShape).background(colors.chassis.copy(alpha = 0.7f)).padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).background(colors.record, CircleShape))
                    Text(String.format(Locale.US, "%d:%02d", recordedSeconds / 60, recordedSeconds % 60), color = colors.text, fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
                }
                if (cameraFailed) Surface(onClick = { cameraFailed = false; bindAttempt++ }, color = colors.panel, shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Camera unavailable", color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text("Close other camera apps, then tap to retry", color = colors.muted, fontSize = 14.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (cameraReady && settings.mode != CaptureMode.PRO) ZoomPills(settings.zoom, maxZoom) { viewModel.change { copy(zoom = it) } }
                Spacer(Modifier.height(8.dp))
                val scene = settings.scene
                Box(Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp)) {
                    when {
                        settings.mode == CaptureMode.PRO -> ProPanel(settings, capabilities, evRange, maxZoom, { viewModel.change(it) }, Modifier.heightIn(max = 250.dp))
                        videoMode || !showCard -> Unit
                        scene != null && settings.look == scene.look -> SceneCard(scene) { showCard = false; viewModel.clearScene() }
                        settings.look != Look.NONE -> LookCard(settings.look, settings.strength,
                            { viewModel.change { copy(strength = it) } }, { viewModel.rememberLook() })
                    }
                }
                if (!videoMode) LookStrip(settings.look, { look ->
                    showCard = if (look == settings.look) !showCard else true
                    viewModel.chooseLook(look)
                }, Modifier.padding(top = 8.dp))
            }
            Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 520.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
                ModeBar(settings, enabled = !isRecording && !isCapturing,
                    onMode = { mode -> cancelCountdown(); showCard = false; viewModel.change { withMode(mode) } },
                    onScenes = { cancelCountdown(); showScenes = true })
            }
            Row(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 28.dp).padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                GalleryButton(thumbnail) {
                    // Leaving the viewfinder unbinds the camera, which would lose the shot or cut the video.
                    if (isRecording) toast("Stop recording first")
                    else if (!isCapturing) {
                        cancelCountdown()
                        cameraReady = false
                        activeCamera = null
                        showGallery = true
                    }
                }
                IrisShutter(videoMode, isRecording, busy = isCapturing || countdown != null,
                    enabled = cameraReady && !isCapturing && countdown == null, onClick = ::onShutter)
                FlipButton(enabled = !isRecording && !isCapturing) {
                    cancelCountdown()
                    cameraFailed = false
                    cameraReady = false
                    activeCamera = null
                    imageCapture = null
                    videoCapture = null
                    viewModel.change { copy(zoom = 1f) }
                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                }
            }
        }

        countdown?.let {
            Text(it.toString(), color = Color.White, fontSize = 120.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center).padding(bottom = 160.dp))
        }

        AnimatedVisibility(showScenes, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
                .clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Close scenes") { showScenes = false })
        }
        AnimatedVisibility(showScenes, Modifier.align(Alignment.BottomCenter), enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            val suggestions = remember { Calendar.getInstance().let { suggestedScenes(it.get(Calendar.MONTH) + 1, it.get(Calendar.HOUR_OF_DAY)) } }
            ScenePicker(settings.scene, suggestions, onSelect = { scene ->
                viewModel.change { withScene(scene) }
                showCard = true
                showScenes = false
            }, onDismiss = { showScenes = false }, Modifier.heightIn(max = 560.dp).fillMaxHeight(0.8f))
        }
    }
}

@Composable
private fun PermissionPrompt(modifier: Modifier, onEnable: () -> Unit) {
    val c = Aurix.colors
    Column(modifier.fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Canvas(Modifier.size(112.dp)) { drawIris(center, size.minDimension / 2, 0.3f, IrisColors, c.chassis) }
        Text("Allow the camera to start", color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 26.dp))
        Text("Photos stay on this phone. AURIX Camera has no internet access.", color = c.muted, fontSize = 16.sp, lineHeight = 22.sp,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
        Surface(onClick = onEnable, color = c.accent, shape = RoundedCornerShape(50)) {
            Text("Enable camera", color = c.onAccent, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 30.dp, vertical = 15.dp))
        }
    }
}

@SuppressLint("ClickableViewAccessibility") // tap-to-focus and pinch have no meaning for a screen reader
@Composable
private fun CameraPreview(
    lensFacing: Int,
    colorMatrix: FloatArray?,
    onPinch: (Float) -> Unit,
    onCaptureReady: (ImageCapture, Camera, VideoCapture<Recorder>) -> Unit,
    onCameraUnavailable: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnPinch by rememberUpdatedState(onPinch)
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    val disposed = remember { AtomicBoolean(false) }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { viewContext ->
            val previewView = PreviewView(viewContext).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
            var boundCamera: Camera? = null
            var pinched = false
            val pinch = ScaleGestureDetector(viewContext, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    pinched = true
                    currentOnPinch(detector.scaleFactor)
                    return true
                }
            })
            previewView.setOnTouchListener { _, event ->
                pinch.onTouchEvent(event)
                if (event.actionMasked == MotionEvent.ACTION_DOWN) pinched = false
                if (event.actionMasked == MotionEvent.ACTION_UP && !pinched) boundCamera?.let { camera ->
                    val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                    camera.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(point).setAutoCancelDuration(3, TimeUnit.SECONDS).build())
                    focusPoint = Offset(event.x, event.y)
                }
                true
            }
            val future = ProcessCameraProvider.getInstance(viewContext)
            future.addListener({
                if (disposed.get()) return@addListener
                try {
                    val provider = future.get()
                    cameraProvider = provider
                    val shape = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
                    val preview = Preview.Builder().setResolutionSelector(shape).build().also { it.surfaceProvider = previewView.surfaceProvider }
                    val capture = ImageCapture.Builder().setResolutionSelector(shape)
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.HD))).build()
                    val video = VideoCapture.withOutput(recorder)
                    provider.unbindAll()
                    val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                    val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, video)
                    boundCamera = camera
                    onCaptureReady(capture, camera, video)
                } catch (_: Exception) {
                    onCameraUnavailable()
                }
            }, ContextCompat.getMainExecutor(viewContext))
            previewView
        },
        update = { view ->
            if (colorMatrix == null) view.setLayerType(View.LAYER_TYPE_NONE, null)
            else view.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = ColorMatrixColorFilter(colorMatrix) })
        }
    )
    focusPoint?.let { point ->
        val ring = remember(point) { Animatable(1.5f) }
        LaunchedEffect(point) {
            ring.animateTo(1f, tween(220))
            delay(900)
            focusPoint = null
        }
        val accent = Aurix.colors.accent
        Canvas(Modifier.fillMaxSize()) { drawCircle(accent, 34.dp.toPx() * ring.value, point, style = Stroke(2.dp.toPx())) }
    }
    DisposableEffect(lifecycleOwner) {
        onDispose { disposed.set(true); cameraProvider?.unbindAll(); cameraProvider = null }
    }
}

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun isUsableFix(location: Location): Boolean = isUsableFix(
    location.elapsedRealtimeNanos, SystemClock.elapsedRealtimeNanos(),
    if (location.hasAccuracy()) location.accuracy else null
)
