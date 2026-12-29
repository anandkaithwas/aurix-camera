package com.aurix.camera

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.OrientationEventListener
import android.view.View
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.video.FallbackStrategy
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Job
import kotlin.math.roundToInt
import android.content.Context
import android.content.pm.PackageManager
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.widget.Toast
import android.view.MotionEvent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

private val Ink = Color(0xFF080A0E)
private val Panel = Color(0xE612161D)
private val Amber = Color(0xFFFFC36B)
private val Muted = Color(0xFF9BA3AE)
private val Mint = Color(0xFF8BD5C5)

internal data class ProCameraCapabilities(
    val manualSensorSupported: Boolean,
    val isoRange: IntRange?,
    val exposureTimeRangeNs: LongRange?,
    val whiteBalanceModes: Set<Int>
)

@OptIn(ExperimentalCamera2Interop::class)
private fun readProCameraCapabilities(camera: Camera): ProCameraCapabilities {
    val info = Camera2CameraInfo.from(camera.cameraInfo)
    val capabilities = info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toSet().orEmpty()
    val iso = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
    val exposure = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
    val awb = info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)?.toSet().orEmpty()
    val manual = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in capabilities
    return ProCameraCapabilities(manual && iso != null && exposure != null, iso?.let { it.lower..it.upper }, exposure?.let { it.lower..it.upper }, awb)
}

@OptIn(ExperimentalCamera2Interop::class)
private fun applyCamera2ProControls(camera: Camera, iso: Int, exposureTimeNs: Long, whiteBalanceMode: Int, manual: Boolean) {
    val builder = CaptureRequestOptions.Builder()
    if (manual) {
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
        builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso)
        builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposureTimeNs)
    } else {
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
    }
    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, whiteBalanceMode)
    Camera2CameraControl.from(camera.cameraControl).setCaptureRequestOptions(builder.build())
}


@SuppressLint("MissingPermission") // audio is only enabled after RECORD_AUDIO was granted
@Composable
fun CameraScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cameraGranted by remember { mutableStateOf(hasCameraPermission(context)) }
    var locationGranted by remember { mutableStateOf(hasLocationPermission(context)) }
    var geoEnabled by remember { mutableStateOf(false) }
    var currentLocation by remember { mutableStateOf<Location?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var cameraMode by remember { mutableStateOf("PHOTO") }
    val videoMode = cameraMode == "VIDEO"
    val proMode = cameraMode == "PRO"
    var cameraReady by remember { mutableStateOf(false) }
    var flashMode by remember { mutableStateOf(ImageCapture.FLASH_MODE_AUTO) }
    var isCapturing by remember { mutableStateOf(false) }
    var showGallery by remember { mutableStateOf(false) }
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var zoomRatio by remember { mutableStateOf(1f) }
    var maxZoomRatio by remember { mutableStateOf(1f) }
    var showGrid by remember { mutableStateOf(false) }
    var timerSeconds by remember { mutableStateOf(0) }
    var countdown by remember { mutableStateOf<Int?>(null) }
    var exposureMin by remember { mutableStateOf(0) }
    var exposureMax by remember { mutableStateOf(0) }
    var exposureIndex by remember { mutableStateOf(0f) }
    var exposureStep by remember { mutableStateOf(1f) }
    var proCapabilities by remember { mutableStateOf<ProCameraCapabilities?>(null) }
    var manualExposureEnabled by remember { mutableStateOf(false) }
    var manualIso by remember { mutableStateOf(100) }
    var manualExposureTimeNs by remember { mutableStateOf(16_666_667L) }
    var whiteBalanceMode by remember { mutableStateOf(CaptureRequest.CONTROL_AWB_MODE_AUTO) }
    val lookStore = remember { context.getSharedPreferences("looks", Context.MODE_PRIVATE) }
    var look by remember {
        mutableStateOf(Look.entries.find { it.name == lookStore.getString("look", null) } ?: Look.NONE)
    }
    var lookStrength by remember { mutableStateOf(lookStore.getFloat("strength", 0.85f)) }
    val activeLook = if (videoMode) Look.NONE else look
    val locationForPhoto = currentLocation?.takeIf(::isUsableFix)
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraFailed by remember { mutableStateOf(false) }
    var bindAttempt by remember { mutableStateOf(0) }
    var countdownJob by remember { mutableStateOf<Job?>(null) }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        countdown = null
    }

    fun updateProControls() {
        val camera = activeCamera ?: return
        val capabilities = proCapabilities ?: return
        runCatching { applyCamera2ProControls(camera, manualIso, manualExposureTimeNs, whiteBalanceMode, manualExposureEnabled && capabilities.manualSensorSupported) }
            .onFailure { Toast.makeText(context, "Camera rejected this manual setting", Toast.LENGTH_SHORT).show() }
    }

    // PRO settings must not keep affecting PHOTO and VIDEO, where their controls are hidden.
    fun resetProControls() {
        manualExposureEnabled = false
        whiteBalanceMode = CaptureRequest.CONTROL_AWB_MODE_AUTO
        exposureIndex = 0f
        activeCamera?.cameraControl?.setExposureCompensationIndex(0)
        updateProControls()
    }

    fun beginVideoRecording(withAudio: Boolean) {
        val capture = videoCapture ?: return
        if (recording != null) return
        val name = "AURIX_VIDEO_" + java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date()) + ".mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/AURIX Camera")
            }
        }
        val output = MediaStoreOutputOptions.Builder(
            context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(values).build()
        try {
            var pending = capture.output.prepareRecording(context, output)
            if (withAudio) pending = pending.withAudioEnabled()
            recording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                if (event is VideoRecordEvent.Finalize) {
                    recording = null
                    isRecording = false
                    Toast.makeText(context,
                        if (isVideoSaved(event.error)) "Video saved to Movies/AURIX Camera" else "Video recording failed (error ${event.error})",
                        Toast.LENGTH_LONG).show()
                }
            }
            isRecording = true
        } catch (error: Exception) {
            recording = null
            isRecording = false
            Toast.makeText(context, "Unable to start video: ${error.message}", Toast.LENGTH_LONG).show()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) Toast.makeText(context, "Microphone not allowed: recording without sound", Toast.LENGTH_LONG).show()
        beginVideoRecording(granted)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
        // Once Android stops showing the prompt, only the settings page can grant the permission.
        val activity = context as? Activity
        if (!granted && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)) {
            Toast.makeText(context, "Allow Camera under Permissions", Toast.LENGTH_LONG).show()
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)))
        }
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        locationGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (locationGranted) geoEnabled = true
        else Toast.makeText(context, "Geotagging needs precise location permission", Toast.LENGTH_LONG).show()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    cameraGranted = hasCameraPermission(context)
                    locationGranted = hasLocationPermission(context)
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

    if (showGallery) { GalleryScreen(onBack = { showGallery = false }); return }

    LaunchedEffect(flashMode, imageCapture) { imageCapture?.flashMode = flashMode }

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
                val providers = manager.allProviders.filter {
                    it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER
                }
                providers.forEach { provider ->
                    manager.getLastKnownLocation(provider)?.let { last ->
                        if (currentLocation == null || last.elapsedRealtimeNanos > (currentLocation?.elapsedRealtimeNanos ?: 0L)) currentLocation = last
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

    fun performCapture() {
        val capture = imageCapture ?: return
        if (isCapturing) return
        val captureLocation = if (geoEnabled) currentLocation?.takeIf(::isUsableFix) else null
        val captureLook = activeLook
        val captureStrength = lookStrength
        isCapturing = true
        val temp = File(context.cacheDir, "capture_" + System.currentTimeMillis() + ".jpg")
        val options = ImageCapture.OutputFileOptions.Builder(temp).build()
        capture.takePicture(options, ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    scope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) { PhotoSaver.publishJpeg(context, temp, captureLocation) }
                        }
                        // The untouched photo is already safe, so a failure here never loses the shot.
                        val graded = if (result.isSuccess && captureLook != Look.NONE) runCatching {
                            withContext(Dispatchers.Default) {
                                val output = File(context.cacheDir, "look_" + temp.name)
                                try {
                                    LookProcessor.process(temp, output, captureLook, captureStrength)
                                    PhotoSaver.publishJpeg(context, output, null, "_" + captureLook.name)
                                } finally { output.delete() }
                            }
                        } else null
                        temp.delete()
                        isCapturing = false
                        Toast.makeText(context,
                            if (graded?.isFailure == true) "Original saved, but the ${captureLook.label} look failed"
                            else if (graded != null && geoEnabled && captureLocation == null) "Original + ${captureLook.label} saved without GPS"
                            else if (graded != null) "Original + ${captureLook.label} saved"
                            else if (result.isSuccess && geoEnabled && captureLocation != null) "Saved with GPS geotag"
                            else if (result.isSuccess && geoEnabled) "Saved without GPS — waiting for an accurate fix"
                            else if (result.isSuccess) "Photo saved to gallery"
                            else "Could not save photo: " + result.exceptionOrNull()?.message,
                            Toast.LENGTH_LONG).show()
                    }
                }
                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    temp.delete()
                    Toast.makeText(context, "Capture failed: " + exception.message, Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    Box(Modifier.fillMaxSize().background(Ink)) {
        if (cameraGranted) {
            key(lensFacing, bindAttempt) {
                CameraPreview(
                    lensFacing = lensFacing,
                    colorMatrix = remember(activeLook, lookStrength) {
                        if (activeLook == Look.NONE) null else previewMatrix(activeLook, lookStrength)
                    },
                    onCaptureReady = { capture, boundCamera, video ->
                        videoCapture = video
                        imageCapture = capture
                        activeCamera = boundCamera
                        maxZoomRatio = boundCamera.cameraInfo.zoomState.value?.maxZoomRatio ?: 1f
                        zoomRatio = 1f
                        val exposureRange = boundCamera.cameraInfo.exposureState.exposureCompensationRange
                        exposureMin = exposureRange.lower
                        exposureMax = exposureRange.upper
                        exposureIndex = boundCamera.cameraInfo.exposureState.exposureCompensationIndex.toFloat()
                        exposureStep = boundCamera.cameraInfo.exposureState.exposureCompensationStep.toFloat().coerceAtLeast(0.1f)
                        proCapabilities = readProCameraCapabilities(boundCamera)
                        proCapabilities?.isoRange?.let { manualIso = 100.coerceIn(it) }
                        proCapabilities?.exposureTimeRangeNs?.let { manualExposureTimeNs = 16_666_667L.coerceIn(it) }
                        manualExposureEnabled = false
                        whiteBalanceMode = CaptureRequest.CONTROL_AWB_MODE_AUTO
                        cameraReady = true
                        cameraFailed = false
                    },
                    onCameraUnavailable = { cameraReady = false; cameraFailed = true; activeCamera = null; imageCapture = null; videoCapture = null }
                )
            }
        } else PermissionBackdrop()

        if (cameraReady && activeLook.sky > 0f) {
            // Rough stand-in for the sky recolouring, which is only done properly on the saved photo.
            val top = activeLook.skyTop
            val horizon = activeLook.skyHorizon
            val alpha = activeLook.sky * lookStrength * 0.5f
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to Color(top.r, top.g, top.b, alpha),
                0.4f to Color(horizon.r, horizon.g, horizon.b, alpha * 0.6f),
                0.6f to Color(horizon.r, horizon.g, horizon.b, 0f)
            )))
        }

        if (showGrid && cameraGranted) {
            Canvas(Modifier.fillMaxSize()) {
                for (i in 1..2) {
                    val x = size.width * i / 3f
                    val y = size.height * i / 3f
                    drawLine(Color.White.copy(alpha = 0.42f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    drawLine(Color.White.copy(alpha = 0.42f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
            }
        }

        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color(0xB8080A0E),
                        0.18f to Color.Transparent,
                        0.58f to Color.Transparent,
                        1f to Color(0xF2080A0E)
                    )
                )
            )
        )

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            TopBar(
                geoEnabled = geoEnabled,
                locationReady = locationForPhoto != null,
                flashMode = flashMode,
                onGeoClick = {
                    if (geoEnabled) geoEnabled = false
                    else if (locationGranted) geoEnabled = true
                    else locationPermissionLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
                },
                onFlashClick = {
                    flashMode = when (flashMode) {
                        ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                        ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_OFF
                        else -> ImageCapture.FLASH_MODE_AUTO
                    }
                }
            )

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!cameraGranted) {
                    Surface(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        shape = RoundedCornerShape(18.dp),
                        color = Amber
                    ) {
                        Text(
                            "Enable camera",
                            color = Color(0xFF201407),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                        )
                    }
                } else {
                    if (cameraFailed) {
                        Surface(onClick = { cameraFailed = false; bindAttempt++ }, color = Panel,
                            shape = RoundedCornerShape(18.dp), modifier = Modifier.padding(bottom = 14.dp)) {
                            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Camera unavailable", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("Close other camera apps, then tap to retry", color = Muted, fontSize = 12.sp)
                            }
                        }
                    }
                    if (geoEnabled) {
                        Surface(color = Panel, shape = RoundedCornerShape(50), modifier = Modifier.padding(bottom = 14.dp)) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(7.dp).background(if (locationForPhoto != null) Mint else Amber, CircleShape))
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    if (locationForPhoto != null) "GPS READY  •  ±${locationForPhoto.accuracy.toInt()} m"
                                    else "WAITING FOR ACCURATE GPS",
                                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp
                                )
                            }
                        }
                    }
                    if (cameraReady && maxZoomRatio > 1.01f) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("ZOOM", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Slider(value = zoomRatio, onValueChange = { value ->
                                zoomRatio = value
                                activeCamera?.cameraControl?.setZoomRatio(value)
                            }, valueRange = 1f..maxZoomRatio, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                            Text(String.format(java.util.Locale.US, "%.1fx", zoomRatio), color = Color.White, fontSize = 11.sp)
                        }
                    }
                    if (cameraReady && exposureMax > exposureMin && proMode && !manualExposureEnabled) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("EV", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Slider(value = exposureIndex, onValueChange = { value ->
                                exposureIndex = value
                                activeCamera?.cameraControl?.setExposureCompensationIndex(value.roundToInt())
                            }, valueRange = exposureMin.toFloat()..exposureMax.toFloat(),
                                modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                            Text(String.format(java.util.Locale.US, "%+.1f", exposureIndex.roundToInt() * exposureStep),
                                color = Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (proMode) {
                        ProPanel(
                            capabilities = proCapabilities,
                            zoomRatio = zoomRatio,
                            manualExposureEnabled = manualExposureEnabled,
                            iso = manualIso,
                            shutterNs = manualExposureTimeNs,
                            whiteBalanceMode = whiteBalanceMode,
                            onManualToggle = { manualExposureEnabled = !manualExposureEnabled; updateProControls() },
                            onIsoChange = { manualIso = it },
                            onShutterChange = { manualExposureTimeNs = it },
                            onExposureChangeFinished = { if (manualExposureEnabled) updateProControls() },
                            onWhiteBalanceChange = { whiteBalanceMode = it; updateProControls() },
                            modifier = Modifier.weight(1f, fill = false).heightIn(max = 300.dp)
                        )
                    }
                    if (!videoMode) {
                        LookPicker(
                            look = look,
                            strength = lookStrength,
                            showDetails = !proMode,
                            onLookChange = { look = it; lookStore.edit().putString("look", it.name).apply() },
                            onStrengthChange = { lookStrength = it },
                            onStrengthChangeFinished = { lookStore.edit().putFloat("strength", lookStrength).apply() }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        listOf("PHOTO", "VIDEO", "PRO").forEach { mode ->
                            val selectedMode = cameraMode == mode
                            Surface(
                                onClick = {
                                    if (!isRecording && mode != cameraMode) {
                                        cancelCountdown()
                                        if (proMode) resetProControls()
                                        cameraMode = mode
                                    }
                                },
                                enabled = !isRecording,
                                modifier = Modifier.weight(1f),
                                color = if (selectedMode) Amber else Panel,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, if (selectedMode) Amber else Color.White.copy(alpha = 0.12f))
                            ) {
                                Text(mode, modifier = Modifier.padding(vertical = 11.dp),
                                    color = if (selectedMode) Ink else Color.White,
                                    fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.2.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                        Surface(onClick = { showGrid = !showGrid }, color = if (showGrid) Color(0xFF23433D) else Panel,
                            shape = RoundedCornerShape(50), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))) {
                            Text(if (showGrid) "GRID ON" else "GRID",
                                color = if (showGrid) Mint else Color.White, fontSize = 9.sp,
                                fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp))
                        }
                        if (cameraMode == "PHOTO") {
                            Surface(onClick = { timerSeconds = when (timerSeconds) { 0 -> 3; 3 -> 10; else -> 0 } },
                                color = if (timerSeconds > 0) Color(0xFF23433D) else Panel,
                                shape = RoundedCornerShape(50), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))) {
                                Text(if (timerSeconds == 0) "TIMER" else "${timerSeconds}s",
                                    color = if (timerSeconds > 0) Mint else Color.White, fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SideControl("▣", "GALLERY", Modifier.weight(1f)) {
                            // Leaving the viewfinder unbinds the camera, which would lose the shot or cut the video.
                            if (isRecording) Toast.makeText(context, "Stop recording first", Toast.LENGTH_SHORT).show()
                            else if (!isCapturing) {
                                cancelCountdown()
                                cameraReady = false
                                showGallery = true
                            }
                        }
                        Surface(
                            onClick = {
                                if (videoMode) {
                                    if (isRecording) recording?.stop()
                                    else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) beginVideoRecording(true)
                                    else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else if (cameraMode == "PHOTO" && timerSeconds > 0) {
                                    if (isCapturing || countdown != null) return@Surface
                                    countdownJob = scope.launch {
                                        for (remaining in timerSeconds downTo 1) {
                                            countdown = remaining
                                            kotlinx.coroutines.delay(1000)
                                        }
                                        countdown = null
                                        performCapture()
                                    }
                                } else performCapture()
                            },
                            enabled = cameraReady && (if (videoMode) true else (!isCapturing && countdown == null)),
                            shape = CircleShape,
                            color = Color.Transparent
                        ) {
                            Box(
                                Modifier.size(82.dp).background(if (videoMode && isRecording) Color(0xFFE34B4B) else Amber, CircleShape).padding(6.dp)
                                    .background(Ink, CircleShape).padding(5.dp).background(if (videoMode) Color(0xFFE34B4B) else Amber, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(if (videoMode) if (isRecording) "■" else "●" else countdown?.toString() ?: if (isCapturing) "…" else "●", color = Ink, fontSize = 20.sp)
                            }
                        }
                        SideControl("↻", if (isRecording) "LOCKED" else "FLIP", Modifier.weight(1f)) {
                            if (isRecording || isCapturing) return@SideControl
                            cancelCountdown()
                            cameraFailed = false
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK)
                                CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                            cameraReady = false
                            imageCapture = null
                            zoomRatio = 1f
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("AURIX", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text("  /  CAMERA", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                        Text("     •     OFFLINE BY DESIGN", color = Muted.copy(alpha = 0.75f), fontSize = 9.sp, letterSpacing = 0.8.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProPanel(
    capabilities: ProCameraCapabilities?,
    zoomRatio: Float,
    manualExposureEnabled: Boolean,
    iso: Int,
    shutterNs: Long,
    whiteBalanceMode: Int,
    onManualToggle: () -> Unit,
    onIsoChange: (Int) -> Unit,
    onShutterChange: (Long) -> Unit,
    onExposureChangeFinished: () -> Unit,
    onWhiteBalanceChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        color = Color(0xD910141B),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Amber.copy(alpha = 0.35f))
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text("PRO CONTROLS", color = Amber, fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(10.dp))
            val isoRange = capabilities?.isoRange
            val exposureRangeNs = capabilities?.exposureTimeRangeNs
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ProReadout("ZOOM", String.format(java.util.Locale.US, "%.1fx", zoomRatio))
                ProReadout("ISO", if (manualExposureEnabled) iso.toString() else "AUTO")
                ProReadout("SHUTTER", if (manualExposureEnabled) formatShutter(shutterNs) else "AUTO")
            }
            if (capabilities?.manualSensorSupported == true && isoRange != null && exposureRangeNs != null) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("MANUAL EXPOSURE", color = if (manualExposureEnabled) Amber else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Surface(onClick = onManualToggle,
                        color = if (manualExposureEnabled) Amber else Color(0xFF303640), shape = RoundedCornerShape(50)) {
                        Text(if (manualExposureEnabled) "ON" else "OFF", color = if (manualExposureEnabled) Ink else Color.White,
                            fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                    }
                }
                Text("ISO  $iso", color = Color.White, fontSize = 10.sp)
                Slider(value = iso.toFloat(), onValueChange = { onIsoChange(it.roundToInt()) },
                    onValueChangeFinished = onExposureChangeFinished, enabled = manualExposureEnabled,
                    valueRange = isoRange.first.toFloat()..isoRange.last.toFloat())
                Text("SHUTTER  " + formatShutter(shutterNs), color = Color.White, fontSize = 10.sp)
                Slider(value = shutterToSlider(shutterNs, exposureRangeNs),
                    onValueChange = { onShutterChange(sliderToShutter(it, exposureRangeNs)) },
                    onValueChangeFinished = onExposureChangeFinished, enabled = manualExposureEnabled)
            } else {
                Text("This camera does not support manual ISO and shutter.",
                    color = Muted, fontSize = 10.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 8.dp))
            }
            val wbChoices = listOf(
                CaptureRequest.CONTROL_AWB_MODE_AUTO to "AUTO",
                CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT to "DAY",
                CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT to "CLOUDY",
                CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT to "FLUOR.",
                CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT to "TUNGSTEN"
            ).filter { capabilities?.whiteBalanceModes?.contains(it.first) == true }
            if (wbChoices.isNotEmpty()) {
                Text("WHITE BALANCE", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 7.dp, bottom = 5.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    wbChoices.forEach { (mode, label) ->
                        val selected = whiteBalanceMode == mode
                        Surface(onClick = { onWhiteBalanceChange(mode) },
                            modifier = Modifier.weight(1f), color = if (selected) Amber else Color(0xFF252B34), shape = RoundedCornerShape(9.dp)) {
                            Text(label, color = if (selected) Ink else Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, softWrap = false,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
            }
            Text("Tap the viewfinder to focus.",
                color = Muted, fontSize = 9.sp, lineHeight = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun ProReadout(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        Text(value, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun TopBar(
    geoEnabled: Boolean,
    locationReady: Boolean,
    flashMode: Int,
    onGeoClick: () -> Unit,
    onFlashClick: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).background(Amber, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                Text("A", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.size(10.dp))
            Column {
                Text("AURIX", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, letterSpacing = 2.2.sp)
                Text("CAMERA", color = Muted, fontSize = 9.sp, letterSpacing = 2.8.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(onClick = onFlashClick, color = Panel, shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))) {
                Text(
                    when (flashMode) {
                        ImageCapture.FLASH_MODE_AUTO -> "FLASH A"
                        ImageCapture.FLASH_MODE_ON -> "FLASH ON"
                        else -> "FLASH OFF"
                    },
                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
            Surface(onClick = onGeoClick, color = if (geoEnabled) Color(0xFF23433D) else Panel,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, if (geoEnabled) Mint.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.10f))) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("⌖", color = if (geoEnabled) Mint else Color.White, fontSize = 14.sp)
                    Spacer(Modifier.size(5.dp))
                    Text(
                        if (!geoEnabled) "GEO OFF" else if (locationReady) "GEO ON" else "GEO …",
                        color = if (geoEnabled) Mint else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SideControl(symbol: String, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(onClick = onClick, shape = CircleShape, color = Panel,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Text(symbol, color = Color.White, fontSize = 23.sp)
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(label, color = Muted, fontSize = 8.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PermissionBackdrop() {
    Box(
        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF222A34), Ink, Color(0xFF30251B)))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("A", color = Amber, fontSize = 76.sp, fontWeight = FontWeight.Black)
            Text("SEE THE MOMENT.", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Capture it your way.", color = Muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun CameraPreview(
    lensFacing: Int,
    colorMatrix: FloatArray?,
    onCaptureReady: (ImageCapture, Camera, VideoCapture<Recorder>) -> Unit,
    onCameraUnavailable: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val disposed = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { viewContext ->
            val previewView = PreviewView(viewContext).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
            var boundCamera: Camera? = null
            previewView.setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_UP) {
                    val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                    val action = FocusMeteringAction.Builder(point)
                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                        .build()
                    boundCamera?.cameraControl?.startFocusAndMetering(action)
                    true
                } else true
            }
            val future = ProcessCameraProvider.getInstance(viewContext)
            future.addListener({
                if (disposed.get()) return@addListener
                try {
                    val provider = future.get()
                    cameraProvider = provider
                    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                    val capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)))
                        .build()
                    val video = VideoCapture.withOutput(recorder)
                    provider.unbindAll()
                    val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                    boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, video)
                    onCaptureReady(capture, boundCamera!!, video)
                } catch (_: Exception) {
                    onCameraUnavailable()
                }
            }, ContextCompat.getMainExecutor(viewContext))
            previewView
        },
        update = { view ->
            if (colorMatrix == null) view.setLayerType(View.LAYER_TYPE_NONE, null)
            else view.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply {
                colorFilter = ColorMatrixColorFilter(colorMatrix)
            })
        }
    )
    DisposableEffect(lifecycleOwner) {
        onDispose { disposed.set(true); cameraProvider?.unbindAll(); cameraProvider = null }
    }
}

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

private fun isUsableFix(location: Location): Boolean = isUsableFix(
    location.elapsedRealtimeNanos, SystemClock.elapsedRealtimeNanos(),
    if (location.hasAccuracy()) location.accuracy else null
)
