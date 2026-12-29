package com.aurix.camera

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Scene choices. The first tab, null, holds suggestions for the current hour and month. */
@Composable
internal fun ScenePicker(selected: Scene?, suggestions: List<Scene>, onSelect: (Scene) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val c = Aurix.colors
    var tab by rememberSaveable { mutableStateOf<SceneGroup?>(null) }
    BackHandler(onBack = onDismiss)
    Surface(
        modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) {},
        color = c.chassis, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(Modifier.navigationBarsPadding()) {
            Row(Modifier.padding(start = 20.dp, end = 10.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("What are you shooting?", color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconControl(R.drawable.ic_close, "Close scenes", "", false, onDismiss)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                (listOf<SceneGroup?>(null) + SceneGroup.entries).forEach { group ->
                    val on = group == tab
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).selectable(on, role = Role.Tab) { tab = group }.padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(group?.label ?: "Now", color = if (on) c.accent else c.muted, fontSize = 16.sp,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                        Box(Modifier.padding(top = 5.dp).size(width = 22.dp, height = 3.dp).clip(RoundedCornerShape(50))
                            .background(if (on) c.accent else c.chassis))
                    }
                }
            }
            val scenes = tab?.let { group -> Scene.entries.filter { it.group == group } } ?: suggestions
            LazyVerticalGrid(
                GridCells.Adaptive(150.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (tab == null) item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("Picked for this hour and month", color = c.muted, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
                }
                items(scenes, key = { it.name }) { scene -> SceneTile(scene, scene == selected) { onSelect(scene) } }
            }
        }
    }
}

@Composable
private fun SceneTile(scene: Scene, on: Boolean, onClick: () -> Unit) {
    val c = Aurix.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.clip(shape).background(c.panel).then(if (on) Modifier.border(3.dp, c.accent, shape) else Modifier)
            .selectable(on, role = Role.RadioButton, onClick = onClick)
    ) {
        SceneArt(scene.art, lookPalette(scene.look), Modifier.fillMaxWidth().height(76.dp))
        Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Text(scene.label, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text((if (scene.look == Look.NONE) "" else scene.look.title + "  ·  ") + scene.summary(), color = c.muted, fontSize = 12.sp, lineHeight = 16.sp, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
