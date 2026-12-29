package com.aurix.camera

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** "TEAL SUNSET" -> "Teal sunset" */
internal val Look.title: String get() = label.lowercase().replaceFirstChar { it.uppercase() }

@Composable
internal fun LookStrip(selected: Look, onSelect: (Look) -> Unit, modifier: Modifier = Modifier) {
    val c = Aurix.colors
    val list = rememberLazyListState()
    // Keep the choice in sight, including when a scene makes it.
    LaunchedEffect(selected) { list.animateScrollToItem((selected.ordinal - 2).coerceAtLeast(0)) }
    LazyRow(modifier, state = list, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items(Look.entries, key = { it.name }) { look ->
            val on = look == selected
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier.width(64.dp).clip(shape).selectable(on, role = Role.RadioButton) { onSelect(look) }.padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SceneArt(Art.HILLS, lookPalette(look), Modifier.size(52.dp).clip(shape).then(if (on) Modifier.border(3.dp, c.accent, shape) else Modifier))
                Text(look.title, color = if (on) c.accent else c.text, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

@Composable
internal fun LookCard(look: Look, strength: Float, onStrength: (Float) -> Unit, onFinished: () -> Unit) {
    FloatingCard {
        Text(look.tip, color = Aurix.colors.text, fontSize = 14.sp, lineHeight = 18.sp)
        ProSlider("Strength", "${(strength * 100).roundToInt()}%", strength, 0.2f..1f, onFinished, onStrength)
    }
}
