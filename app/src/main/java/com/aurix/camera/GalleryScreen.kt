package com.aurix.camera


import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun GalleryScreen(repository: PhotoRepository, onBack: () -> Unit) {
    val c = Aurix.colors
    val activity = LocalActivity.current
    var photos by remember { mutableStateOf<List<GalleryPhoto>>(emptyList()) }
    var selected by remember { mutableStateOf<GalleryPhoto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        val result = withContext(Dispatchers.IO) { runCatching { repository.photos() } }
        photos = result.getOrDefault(emptyList())
        failed = result.isFailure
        loading = false
    }
    // The camera always has light bar icons; the gallery follows the phone's theme.
    DisposableEffect(c.isDark) {
        val bars = activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView) }
        bars?.isAppearanceLightStatusBars = !c.isDark
        bars?.isAppearanceLightNavigationBars = !c.isDark
        onDispose {
            bars?.isAppearanceLightStatusBars = false
            bars?.isAppearanceLightNavigationBars = false
        }
    }
    BackHandler { if (selected != null) selected = null else onBack() }

    Surface(Modifier.fillMaxSize(), color = c.chassis) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconControl(R.drawable.ic_back, "Back to camera", "", false, onBack)
                Text("Gallery", color = c.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 4.dp))
                if (photos.isNotEmpty()) Text("${photos.size}", color = c.muted, fontSize = 16.sp)
                IconControl(R.drawable.ic_refresh, "Refresh", "", false, { reload++ })
            }
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.accent) }
                failed -> GalleryMessage("Could not load photos", "Android's photo storage did not answer.", "Try again") { reload++ }
                photos.isEmpty() -> GalleryMessage("No photos yet", "Pictures you take with AURIX Camera appear here.", "Open camera", onBack)
                else -> LazyVerticalGrid(
                    GridCells.Adaptive(108.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
                ) { items(photos, key = { it.uri.toString() }) { photo -> GalleryTile(repository, photo) { selected = photo } } }
            }
        }
    }
    selected?.let { PhotoDetails(repository, it, onBack = { selected = null }) }
}

@Composable
private fun GalleryMessage(title: String, detail: String, action: String, onAction: () -> Unit) {
    val c = Aurix.colors
    Column(Modifier.fillMaxSize().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Canvas(Modifier.size(84.dp)) { drawIris(center, size.minDimension / 2, 0.42f, IrisColors, c.chassis) }
        Text(title, color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
        Text(detail, color = c.muted, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp))
        ActionPill(action, onAction)
    }
}

@Composable
private fun ActionPill(label: String, onClick: () -> Unit) {
    val c = Aurix.colors
    Surface(onClick = onClick, color = c.accent, shape = RoundedCornerShape(50)) {
        Text(label, color = c.onAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 13.dp))
    }
}

@Composable
private fun GalleryTile(repository: PhotoRepository, photo: GalleryPhoto, onClick: () -> Unit) {
    val c = Aurix.colors
    var loaded by remember(photo.uri) { mutableStateOf(false) }
    var bitmap by remember(photo.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(photo.uri) {
        bitmap = withContext(Dispatchers.IO) { repository.thumbnail(photo.uri, 360) }
        loaded = true
    }
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(c.raised).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it.asImageBitmap(), photo.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            ?: if (loaded) Text("Can't open", color = c.muted, fontSize = 13.sp)
            else CircularProgressIndicator(color = c.accent, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun PhotoDetails(repository: PhotoRepository, photo: GalleryPhoto, onBack: () -> Unit) {
    val c = Aurix.colors
    val context = LocalContext.current
    var loaded by remember(photo.uri) { mutableStateOf(false) }
    var bitmap by remember(photo.uri) { mutableStateOf<Bitmap?>(null) }
    var position by remember(photo.uri) { mutableStateOf<DoubleArray?>(null) }
    LaunchedEffect(photo.uri) {
        val result = withContext(Dispatchers.IO) { repository.thumbnail(photo.uri, 1400) to repository.position(photo.uri) }
        bitmap = result.first
        position = result.second
        loaded = true
    }
    Surface(Modifier.fillMaxSize(), color = c.chassis) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconControl(R.drawable.ic_back, "Back to gallery", "", false, onBack)
                Text(SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(photo.time)), color = c.text,
                    fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
            }
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                bitmap?.let { Image(it.asImageBitmap(), photo.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    ?: if (loaded) Text("This photo can't be opened", color = c.muted, fontSize = 16.sp) else CircularProgressIndicator(color = c.accent)
            }
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text(photo.name, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(String.format(Locale.getDefault(), "%.1f MB", photo.bytes / 1048576.0), color = c.muted, fontSize = 14.sp)
                val place = position
                if (place != null) {
                    Text(String.format(Locale.US, "Location %.5f, %.5f", place[0], place[1]), color = c.good, fontSize = 14.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                    ActionPill("Show on map") {
                        val map = Uri.parse("geo:${place[0]},${place[1]}?q=${place[0]},${place[1]}")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, map)) }
                            .onFailure { Toast.makeText(context, "No maps app found", Toast.LENGTH_SHORT).show() }
                    }
                } else if (loaded) Text("No location saved in this photo", color = c.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
