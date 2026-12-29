package com.aurix.camera

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal class ArtPalette(val top: Color, val horizon: Color, val ground: Color, val light: Color)

private fun palette(top: Long, horizon: Long, ground: Long, light: Long) =
    ArtPalette(Color(top), Color(horizon), Color(ground), Color(light))

/** Colours of a small picture that shows what each look does. */
internal fun lookPalette(look: Look): ArtPalette = when (look) {
    Look.NONE -> palette(0xFF9DB4CE, 0xFFD5DCE2, 0xFF5E6B55, 0xFFFFFFFF)
    Look.MISTY -> palette(0xFFE9F0EC, 0xFFFFFFFF, 0xFF3F7A4A, 0xFFFFF4D6)
    Look.GOLDEN -> palette(0xFFC9713A, 0xFFFFC05A, 0xFF3E5A22, 0xFFFFF0B8)
    Look.DEEP_GREEN -> palette(0xFF8DB08A, 0xFFD6DFB4, 0xFF144A27, 0xFFF4F1C8)
    Look.TEAL_SUNSET -> palette(0xFF14606C, 0xFFFFB45C, 0xFF123A3E, 0xFFFFE6A6)
    Look.BLUE_SKY -> palette(0xFF2E8DF0, 0xFFCBE8FF, 0xFF6FA82E, 0xFFFFFFFF)
    Look.VILLAGE_GOLD -> palette(0xFF0C2E2B, 0xFF6E6A3A, 0xFFB06A1E, 0xFFFFC766)
    Look.BLUE_HOUR -> palette(0xFF26397D, 0xFFC79AC0, 0xFF161F45, 0xFFFFD79A)
    Look.NIGHT -> palette(0xFF0B1230, 0xFF24346B, 0xFF070B1C, 0xFFFFC36B)
    Look.BEACH -> palette(0xFF4FB2E8, 0xFFE3F7F8, 0xFFE9CF9C, 0xFFFFFFFF)
    Look.MONSOON -> palette(0xFF52626F, 0xFFB7C5C9, 0xFF23663B, 0xFFE4EEF2)
    Look.AUTUMN -> palette(0xFFE0B27A, 0xFFFBE3B0, 0xFFB4531C, 0xFFFFF3CF)
    Look.WINTER -> palette(0xFFB9CBDD, 0xFFF2F6FA, 0xFF8397AB, 0xFFFFFFFF)
    Look.PORTRAIT -> palette(0xFFD9B8A6, 0xFFF6E3D6, 0xFF8A5A4A, 0xFFFFF7EF)
    Look.VIVID -> palette(0xFF6A4BE8, 0xFFFF86B0, 0xFF1F9E5A, 0xFFFFE04F)
    Look.FILM -> palette(0xFF7F9A97, 0xFFE9DDBE, 0xFF4C5A50, 0xFFFFF6DC)
    Look.MONO -> palette(0xFF6D6D70, 0xFFDDDDDF, 0xFF1D1D20, 0xFFFFFFFF)
}

@Composable
internal fun SceneArt(art: Art, colors: ArtPalette, modifier: Modifier = Modifier) {
    Canvas(modifier.clipToBounds()) {
        drawRect(Brush.verticalGradient(listOf(colors.top, colors.horizon), endY = size.height * 0.75f))
        motif(art, colors)
    }
}

private fun DrawScope.at(x: Float, y: Float) = Offset(size.width * x, size.height * y)

private fun DrawScope.sun(x: Float, y: Float, r: Float, color: Color) {
    val center = at(x, y); val radius = size.minDimension * r
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), center, radius * 2.6f), radius * 2.6f, center)
    drawCircle(color, radius, center)
}

private fun DrawScope.hill(from: Float, peakX: Float, peakY: Float, to: Float, color: Color) {
    drawPath(Path().apply {
        moveTo(0f, size.height); lineTo(0f, size.height * from)
        quadraticTo(size.width * peakX, size.height * peakY, size.width, size.height * to)
        lineTo(size.width, size.height); close()
    }, color)
}

private fun DrawScope.ground(color: Color, y: Float = 0.74f) =
    drawRect(color, Offset(0f, size.height * y), Size(size.width, size.height * (1 - y)))

private fun DrawScope.motif(art: Art, c: ArtPalette) {
    val u = size.minDimension
    val soft = c.ground.copy(alpha = 0.55f)
    when (art) {
        Art.SUN_LOW -> { sun(0.66f, 0.62f, 0.15f, c.light); hill(0.7f, 0.4f, 0.62f, 0.78f, soft); hill(0.86f, 0.6f, 0.7f, 0.8f, c.ground) }
        Art.SUN_HIGH -> { sun(0.72f, 0.28f, 0.14f, c.light); hill(0.72f, 0.3f, 0.6f, 0.76f, soft); hill(0.8f, 0.7f, 0.74f, 0.86f, c.ground) }
        Art.MOON -> {
            sun(0.7f, 0.32f, 0.14f, c.light)
            for ((x, y) in listOf(0.18f to 0.2f, 0.36f to 0.4f, 0.46f to 0.14f, 0.12f to 0.52f)) drawCircle(c.light, u * 0.014f, at(x, y))
            hill(0.8f, 0.5f, 0.68f, 0.84f, c.ground)
        }
        Art.HILLS -> { sun(0.24f, 0.3f, 0.1f, c.light); hill(0.8f, 0.62f, 0.12f, 0.66f, soft); hill(0.66f, 0.2f, 0.62f, 0.92f, c.ground) }
        Art.WAVES -> {
            sun(0.5f, 0.48f, 0.14f, c.light); ground(c.ground, 0.58f)
            for (i in 0..3) { val w = 0.34f - i * 0.06f; val y = 0.66f + i * 0.085f
                drawLine(c.light.copy(alpha = 0.8f - i * 0.15f), at(0.5f - w / 2, y), at(0.5f + w / 2, y), u * 0.028f, StrokeCap.Round) }
        }
        Art.TOWERS -> {
            sun(0.24f, 0.5f, 0.12f, c.light)
            val shape = Path().apply {
                moveTo(size.width * 0.5f, size.height * 0.76f); lineTo(size.width * 0.53f, size.height * 0.4f)
                quadraticTo(size.width * 0.6f, size.height * 0.3f, size.width * 0.62f, size.height * 0.16f)
                quadraticTo(size.width * 0.64f, size.height * 0.3f, size.width * 0.71f, size.height * 0.4f)
                lineTo(size.width * 0.74f, size.height * 0.76f); close()
            }
            drawPath(shape, c.ground)
            drawRect(c.ground, at(0.76f, 0.54f), Size(size.width * 0.14f, size.height * 0.24f))
            ground(c.ground, 0.76f)
        }
        Art.TREES -> {
            sun(0.66f, 0.3f, 0.12f, c.light); hill(0.78f, 0.5f, 0.7f, 0.8f, soft)
            for ((x, r) in listOf(0.22f to 0.15f, 0.48f to 0.11f, 0.82f to 0.17f)) {
                drawLine(c.ground, at(x, 0.9f), at(x, 0.55f), u * 0.03f); drawCircle(c.ground, u * r, at(x, 0.52f))
            }
            ground(c.ground, 0.86f)
        }
        Art.RAIN -> {
            for ((x, r) in listOf(0.34f to 0.13f, 0.5f to 0.17f, 0.67f to 0.12f)) drawCircle(c.light, u * r, at(x, 0.3f))
            for (i in 0..6) { val x = 0.24f + i * 0.09f; val y = 0.52f + (i % 3) * 0.06f
                drawLine(c.light, at(x, y), at(x - 0.03f, y + 0.1f), u * 0.018f, StrokeCap.Round) }
            hill(0.84f, 0.5f, 0.76f, 0.86f, c.ground)
        }
        Art.SNOW -> {
            hill(0.72f, 0.36f, 0.3f, 0.8f, soft); hill(0.86f, 0.7f, 0.64f, 0.76f, c.light)
            for ((x, y) in listOf(0.14f to 0.2f, 0.32f to 0.36f, 0.5f to 0.16f, 0.68f to 0.38f, 0.86f to 0.22f, 0.78f to 0.56f, 0.2f to 0.58f))
                drawCircle(c.light, u * 0.024f, at(x, y))
        }
        Art.LEAF -> rotate(-32f, at(0.5f, 0.48f)) {
            val leaf = Path().apply {
                moveTo(size.width * 0.5f - u * 0.34f, size.height * 0.48f)
                quadraticTo(size.width * 0.5f, size.height * 0.48f - u * 0.36f, size.width * 0.5f + u * 0.34f, size.height * 0.48f)
                quadraticTo(size.width * 0.5f, size.height * 0.48f + u * 0.36f, size.width * 0.5f - u * 0.34f, size.height * 0.48f)
            }
            drawPath(leaf, c.ground)
            drawLine(c.light, Offset(size.width * 0.5f - u * 0.44f, size.height * 0.48f), Offset(size.width * 0.5f + u * 0.22f, size.height * 0.48f), u * 0.022f, StrokeCap.Round)
        }
        Art.PERSON -> {
            drawCircle(c.light.copy(alpha = 0.6f), u * 0.36f, at(0.5f, 0.46f)); drawCircle(c.ground, u * 0.14f, at(0.5f, 0.42f))
            drawOval(c.ground, Offset(size.width * 0.5f - u * 0.29f, size.height * 0.68f), Size(u * 0.58f, u * 0.66f))
        }
        Art.SPEED -> {
            for ((y, x) in listOf(0.34f to 0.1f, 0.5f to 0.2f, 0.66f to 0.08f)) drawLine(c.light, at(x, y), at(0.5f, y), u * 0.034f, StrokeCap.Round)
            drawCircle(c.ground, u * 0.2f, at(0.68f, 0.5f)); drawCircle(c.light, u * 0.07f, at(0.72f, 0.46f))
        }
        Art.PLATE -> {
            drawCircle(c.light, u * 0.33f, at(0.5f, 0.5f)); drawCircle(c.horizon, u * 0.24f, at(0.5f, 0.5f))
            drawCircle(c.ground, u * 0.12f, at(0.45f, 0.47f)); drawCircle(c.top, u * 0.07f, at(0.59f, 0.56f))
        }
        Art.FLOWER -> {
            drawLine(c.ground, at(0.5f, 1f), at(0.5f, 0.5f), u * 0.04f)
            for (i in 0..5) { val a = i * PI.toFloat() / 3
                drawCircle(c.light, u * 0.12f, at(0.5f, 0.44f) + Offset(cos(a), sin(a)) * (u * 0.15f)) }
            drawCircle(c.ground, u * 0.09f, at(0.5f, 0.44f))
        }
        Art.PAGE -> {
            val w = u * 0.5f; val left = size.width * 0.5f - w / 2; val topY = size.height * 0.16f
            drawRoundRect(c.light, Offset(left, topY), Size(w, size.height * 0.7f), CornerRadius(u * 0.03f))
            for (i in 0..4) drawLine(c.ground.copy(alpha = 0.7f), Offset(left + w * 0.16f, topY + size.height * (0.13f + i * 0.11f)),
                Offset(left + w * (if (i == 4) 0.55f else 0.84f), topY + size.height * (0.13f + i * 0.11f)), u * 0.02f, StrokeCap.Round)
        }
        Art.LIGHTS -> {
            for ((x, y) in listOf(0.2f to 0.42f, 0.5f to 0.34f, 0.8f to 0.46f)) sun(x, y, 0.07f, c.light)
            ground(c.ground, 0.72f)
        }
    }
}

/** The six-bladed iris from the logo. [open] runs from 0 (shut) to 1 (wide open). */
internal fun DrawScope.drawIris(center: Offset, radius: Float, open: Float, colors: List<Color>, gap: Color) {
    val inner = radius * (0.06f + 0.62f * open)
    fun vertex(i: Int): Offset {
        val a = ((60.0 * i - 20 + 40 * (1 - open)) * PI / 180).toFloat()
        return Offset(cos(a), sin(a)) * inner
    }
    fun edge(i: Int): Offset {
        val a = vertex(i); val d = (vertex(i + 1) - a) / inner
        val k = a.x * d.x + a.y * d.y
        return a + d * (-k + kotlin.math.sqrt(k * k - inner * inner + radius * radius))
    }
    val bounds = androidx.compose.ui.geometry.Rect(center, radius)
    for (i in 0..5) {
        val p = edge(i)
        val blade = Path().apply {
            val v = center + vertex(i + 1)
            moveTo(v.x, v.y); lineTo(center.x + p.x, center.y + p.y)
            arcTo(bounds, (kotlin.math.atan2(p.y, p.x) * 180 / PI).toFloat(), 60f, false)
            close()
        }
        drawPath(blade, colors[i % colors.size])
        drawPath(blade, gap, style = Stroke(radius * 0.055f))
    }
}
