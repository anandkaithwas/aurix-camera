package com.aurix.camera

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val Ink = Color(0xFF080A0E)
private val Panel = Color(0xE612161D)
private val Amber = Color(0xFFFFC36B)
private val Muted = Color(0xFFB4BBC5)

private fun Rgb.toColor() = Color(r, g, b)

/** Colours shown on each look's swatch: the sky it makes, over the ground it makes. */
private fun swatch(look: Look): List<Color> = when (look) {
    Look.NONE -> listOf(Color(0xFF8D96A3), Color(0xFF4A515C))
    Look.DEEP_GREEN -> listOf(Color(0xFF7FA65A), Color(0xFF0F3D1E))
    Look.MISTY -> listOf(Color(0xFFF4F7F4), Color(0xFF3F7A4A))
    else -> listOf(look.skyTop.toColor(), look.skyHorizon.toColor())
}

@Composable
internal fun LookPicker(
    look: Look,
    strength: Float,
    showDetails: Boolean,
    onLookChange: (Look) -> Unit,
    onStrengthChange: (Float) -> Unit,
    onStrengthChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        if (showDetails && look != Look.NONE) {
            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(look.tip, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("STRENGTH", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Slider(
                            value = strength, onValueChange = onStrengthChange,
                            onValueChangeFinished = onStrengthChangeFinished, valueRange = 0.2f..1f,
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                                .semantics { contentDescription = "Look strength" }
                        )
                        Text("${(strength * 100).roundToInt()}%", color = Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Look.entries.forEach { item ->
                val isSelected = item == look
                Surface(
                    onClick = { onLookChange(item) },
                    modifier = Modifier.semantics { selected = isSelected },
                    color = if (isSelected) Amber else Panel,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (isSelected) Amber else Color.White.copy(alpha = 0.12f))
                ) {
                    Row(
                        Modifier.heightIn(min = 40.dp).padding(start = 8.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.size(22.dp).background(Brush.verticalGradient(swatch(item)), CircleShape))
                        Text(item.label, color = if (isSelected) Ink else Color.White, fontSize = 10.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
