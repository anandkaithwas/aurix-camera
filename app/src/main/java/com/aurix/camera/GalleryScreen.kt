package com.aurix.camera

import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GalleryBg = Color(0xFF080A0E)
private val GalleryAccent = Color(0xFFFFC36B)
private val GalleryMuted = Color(0xFF9BA3AE)
private data class GalleryPhoto(val uri: Uri, val name: String, val time: Long, val bytes: Long)
private data class ExifDetails(val lat: Double?, val lon: Double?)

@Composable
fun GalleryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var photos by remember { mutableStateOf<List<GalleryPhoto>>(emptyList()) }
    var selected by remember { mutableStateOf<GalleryPhoto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        val result = withContext(Dispatchers.IO) { runCatching {
            val list = mutableListOf<GalleryPhoto>()
            val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val columns = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_TAKEN, MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.SIZE)
            context.contentResolver.query(collection, columns,
                MediaStore.Images.Media.RELATIVE_PATH + "=?",
                arrayOf("Pictures/AURIX Camera/"),
                MediaStore.Images.Media.DATE_ADDED + " DESC")?.use { cursor ->
                val id = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val name = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val taken = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                val added = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val size = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                while (cursor.moveToNext()) {
                    val date = cursor.getLong(taken).takeIf { it > 0 } ?: cursor.getLong(added) * 1000
                    list.add(GalleryPhoto(ContentUris.withAppendedId(collection, cursor.getLong(id)),
                        cursor.getString(name) ?: "AURIX photo", date, cursor.getLong(size)))
                }
            }
            list
        } }
        photos = result.getOrDefault(emptyList())
        failed = result.isFailure
        loading = false
    }

    BackHandler { if (selected != null) selected = null else onBack() }

    Surface(Modifier.fillMaxSize(), color = GalleryBg) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("YOUR MOMENTS", color = GalleryMuted, fontSize = 10.sp, letterSpacing = 2.sp)
                    Text("Gallery", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { reload++ }) { Text("REFRESH", color = GalleryAccent) }
                TextButton(onClick = onBack) { Text("CAMERA  ×", color = Color.White) }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GalleryAccent)
                }
                failed -> Box(Modifier.fillMaxSize().padding(30.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Could not load photos", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { reload++ }) { Text("TRY AGAIN", color = GalleryAccent) }
                    }
                }
                photos.isEmpty() -> Box(Modifier.fillMaxSize().padding(30.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("▧", color = GalleryAccent, fontSize = 52.sp)
                        Text("No photos yet", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Photos taken with AURIX Camera appear here.", color = GalleryMuted, fontSize = 13.sp)
                        TextButton(onClick = onBack) { Text("OPEN CAMERA", color = GalleryAccent) }
                    }
                }
                else -> LazyVerticalGrid(columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    items(photos, key = { it.uri.toString() }) { photo ->
                        GalleryTile(photo) { selected = photo }
                    }
                }
            }
        }
    }
    selected?.let { PhotoDetails(photo = it, onBack = { selected = null }) }
}

@Composable
private fun GalleryTile(photo: GalleryPhoto, onClick: () -> Unit) {
    val context = LocalContext.current
    var loaded by remember(photo.uri) { mutableStateOf(false) }
    var bitmap by remember(photo.uri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(photo.uri) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(photo.uri, Size(360, 360), null) }.getOrNull()
        }
        loaded = true
    }
    Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFF171C23)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it.asImageBitmap(), photo.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            ?: if (loaded) Text("!", color = GalleryMuted, fontSize = 20.sp)
            else CircularProgressIndicator(color = GalleryAccent, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun PhotoDetails(photo: GalleryPhoto, onBack: () -> Unit) {
    val context = LocalContext.current
    var loaded by remember(photo.uri) { mutableStateOf(false) }
    var bitmap by remember(photo.uri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var gps by remember(photo.uri) { mutableStateOf<ExifDetails?>(null) }
    LaunchedEffect(photo.uri) {
        val result = withContext(Dispatchers.IO) {
            val image = runCatching { context.contentResolver.loadThumbnail(photo.uri, Size(1400, 1400), null) }.getOrNull()
            val coordinates = runCatching {
                context.contentResolver.openInputStream(photo.uri)?.use { stream ->
                    ExifInterface(stream).latLong?.let { ExifDetails(it[0], it[1]) }
                }
            }.getOrNull()
            Pair(image, coordinates)
        }
        bitmap = result.first
        gps = result.second
        loaded = true
    }
    Surface(Modifier.fillMaxSize(), color = GalleryBg) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹  GALLERY", color = GalleryAccent) }
                Spacer(Modifier.weight(1f))
                Text("PHOTO DETAILS", color = GalleryMuted, fontSize = 10.sp, letterSpacing = 1.5.sp)
            }
            Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black), contentAlignment = Alignment.Center) {
                bitmap?.let { Image(it.asImageBitmap(), photo.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    ?: if (loaded) Text("This photo can't be opened", color = GalleryMuted, fontSize = 13.sp)
                    else CircularProgressIndicator(color = GalleryAccent)
            }
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text(photo.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault()).format(Date(photo.time)),
                    color = GalleryMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                Text(String.format(Locale.getDefault(), "%.1f MB", photo.bytes / 1048576.0),
                    color = GalleryMuted, fontSize = 11.sp)
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                Spacer(Modifier.height(12.dp))
                val location = gps
                if (location?.lat != null && location.lon != null) {
                    Text("GPS GEOTAG", color = Color(0xFF8BD5C5), fontSize = 10.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text(String.format(Locale.US, "%.6f, %.6f", location.lat, location.lon),
                        color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
                    Button(onClick = {
                        val map = Uri.parse("geo:" + location.lat + "," + location.lon + "?q=" + location.lat + "," + location.lon)
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, map)) }
                            .onFailure { Toast.makeText(context, "No maps app found", Toast.LENGTH_SHORT).show() }
                    }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GalleryAccent, contentColor = GalleryBg)) {
                        Text("VIEW LOCATION ON MAP", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text("NO GPS LOCATION", color = GalleryMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("No GPS coordinates are embedded in this photo.", color = GalleryMuted, fontSize = 12.sp)
                }
            }
        }
    }
}
