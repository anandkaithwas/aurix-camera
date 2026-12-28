package com.aurix.camera

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { AurixTheme { CameraScreen() } }
    }
}

@Composable
private fun AurixTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFFFC36B),
            onPrimary = Color(0xFF201407),
            secondary = Color(0xFF8BD5C5),
            background = Color(0xFF080A0E),
            surface = Color(0xFF12161D),
            onBackground = Color(0xFFF4F1EA),
            onSurface = Color(0xFFF4F1EA)
        ),
        content = content
    )
}
