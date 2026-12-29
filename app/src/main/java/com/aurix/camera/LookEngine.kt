package com.aurix.camera

import java.util.stream.IntStream
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

internal class Rgb(val r: Float, val g: Float, val b: Float)

/** Change applied to one family of colours: hue in degrees, saturation and lightness as multipliers. */
internal class Band(val hue: Float = 0f, val sat: Float = 1f, val lum: Float = 1f)

/**
 * One colour grade. All amounts are for 100% strength.
 * sky* recolours only bright, neutral or blue areas in the upper part of the frame.
 */
internal enum class Look(
    val label: String,
    val tip: String,
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 1f,
    val balance: Rgb = Rgb(1f, 1f, 1f),
    val greens: Band = Band(),
    val blues: Band = Band(),
    val warms: Band = Band(),
    val shadowTint: Rgb = Rgb(0f, 0f, 0f),
    val highlightTint: Rgb = Rgb(0f, 0f, 0f),
    val skyTop: Rgb = Rgb(1f, 1f, 1f),
    val skyHorizon: Rgb = Rgb(1f, 1f, 1f),
    val sky: Float = 0f,
    val mist: Float = 0f,
    val glow: Float = 0f,
    val groundDark: Float = 0f,
    val vignette: Float = 0f
) {
    NONE("ORIGINAL", ""),
    MISTY(
        "MISTY", "Early morning, facing a low sun, with trees behind your subject",
        exposure = 0.32f, contrast = 0.2f, saturation = 1.08f, balance = Rgb(0.95f, 1.02f, 1.03f),
        greens = Band(hue = 26f, sat = 2.1f, lum = 1.12f), warms = Band(sat = 1.1f, lum = 1.04f),
        shadowTint = Rgb(-0.012f, 0.006f, 0.0f),
        skyTop = Rgb(0.97f, 0.98f, 0.98f), skyHorizon = Rgb(0.95f, 0.96f, 0.94f), sky = 0.85f,
        mist = 0.62f, glow = 0.35f, groundDark = 0.3f
    ),
    GOLDEN(
        "GOLDEN", "Sunrise or sunset over water, fields or flowers",
        exposure = -0.2f, contrast = 0.62f, saturation = 1.45f, balance = Rgb(1.05f, 1.0f, 0.92f),
        greens = Band(hue = 8f, sat = 1.5f, lum = 0.95f), warms = Band(hue = -8f, sat = 1.5f),
        highlightTint = Rgb(0.03f, 0.0f, -0.05f),
        skyTop = Rgb(0.78f, 0.47f, 0.24f), skyHorizon = Rgb(1.0f, 0.68f, 0.26f), sky = 0.85f,
        glow = 0.12f, vignette = 0.12f
    ),
    DEEP_GREEN(
        "DEEP GREEN", "Ponds, fields and villages in soft or cloudy light",
        exposure = -0.12f, contrast = 0.42f, saturation = 1.18f, balance = Rgb(0.97f, 1.0f, 0.95f),
        greens = Band(hue = 12f, sat = 1.4f, lum = 0.88f), warms = Band(sat = 1.3f, lum = 1.02f),
        shadowTint = Rgb(-0.015f, 0.008f, 0.004f), vignette = 0.18f
    ),
    TEAL_SUNSET(
        "TEAL SUNSET", "Temples and buildings by water, with clouds in the sky",
        exposure = -0.12f, contrast = 0.32f, saturation = 1.15f, balance = Rgb(1.08f, 1.0f, 0.86f),
        greens = Band(hue = -4f, sat = 1.1f, lum = 0.92f), blues = Band(hue = -22f, sat = 0.95f, lum = 0.72f),
        warms = Band(sat = 1.3f, lum = 1.04f),
        shadowTint = Rgb(-0.03f, 0.01f, 0.02f), highlightTint = Rgb(0.06f, 0.0f, -0.08f),
        skyTop = Rgb(0.10f, 0.42f, 0.47f), skyHorizon = Rgb(1.0f, 0.70f, 0.34f), sky = 0.75f,
        glow = 0.08f, vignette = 0.15f
    ),
    BLUE_SKY(
        "BLUE SKY", "Daytime village roads and fields, sun behind you",
        exposure = 0.18f, contrast = 0.3f, saturation = 1.25f, balance = Rgb(1.03f, 1.0f, 0.95f),
        greens = Band(hue = -4f, sat = 1.45f, lum = 1.08f), blues = Band(sat = 1.25f),
        warms = Band(sat = 1.25f, lum = 1.05f),
        skyTop = Rgb(0.18f, 0.55f, 0.95f), skyHorizon = Rgb(0.80f, 0.92f, 1.0f), sky = 0.8f
    ),
    VILLAGE_GOLD(
        "VILLAGE GOLD", "One clear subject against open sky, best with a reflection",
        exposure = -0.3f, contrast = 0.45f, saturation = 1.05f, balance = Rgb(1.10f, 0.98f, 0.82f),
        greens = Band(sat = 1.0f, lum = 0.8f), blues = Band(hue = -35f, sat = 0.7f, lum = 0.6f),
        warms = Band(sat = 1.25f),
        shadowTint = Rgb(-0.04f, 0.01f, 0.012f), highlightTint = Rgb(0.07f, 0.0f, -0.1f),
        skyTop = Rgb(0.03f, 0.17f, 0.16f), skyHorizon = Rgb(0.30f, 0.34f, 0.24f), sky = 0.95f,
        glow = 0.2f, vignette = 0.45f
    ),
    BLUE_HOUR(
        "BLUE HOUR", "The 20 minutes after sunset, with a few lamps in frame",
        exposure = 0.05f, contrast = 0.25f, saturation = 1.1f, balance = Rgb(0.88f, 0.96f, 1.16f),
        warms = Band(sat = 1.35f, lum = 1.05f), shadowTint = Rgb(-0.02f, 0.0f, 0.04f),
        highlightTint = Rgb(0.03f, 0.0f, 0.0f),
        skyTop = Rgb(0.16f, 0.24f, 0.52f), skyHorizon = Rgb(0.72f, 0.58f, 0.74f), sky = 0.7f, glow = 0.12f, vignette = 0.15f
    ),
    NIGHT(
        "NIGHT", "City lights and markets after dark",
        exposure = 0.12f, contrast = 0.5f, saturation = 1.15f, balance = Rgb(0.98f, 1.0f, 1.04f),
        blues = Band(hue = -5f, sat = 1.1f), warms = Band(sat = 1.25f, lum = 1.04f),
        shadowTint = Rgb(-0.03f, 0.0f, 0.02f), glow = 0.2f, vignette = 0.2f
    ),
    BEACH(
        "BEACH", "Sea, sand and open sky in strong sun",
        exposure = 0.15f, contrast = 0.2f, saturation = 1.12f, balance = Rgb(1.03f, 1.0f, 0.98f),
        blues = Band(hue = -18f, sat = 1.2f, lum = 1.05f), warms = Band(sat = 0.95f, lum = 1.05f),
        skyTop = Rgb(0.30f, 0.66f, 0.90f), skyHorizon = Rgb(0.88f, 0.96f, 0.97f), sky = 0.55f
    ),
    MONSOON(
        "MONSOON", "Rain clouds, wet roads and washed leaves",
        exposure = -0.08f, contrast = 0.4f, saturation = 1.02f, balance = Rgb(0.95f, 1.0f, 1.05f),
        greens = Band(hue = 12f, sat = 1.5f, lum = 0.94f), shadowTint = Rgb(-0.02f, 0.004f, 0.015f),
        skyTop = Rgb(0.32f, 0.39f, 0.46f), skyHorizon = Rgb(0.72f, 0.77f, 0.79f), sky = 0.6f, vignette = 0.18f
    ),
    AUTUMN(
        "AUTUMN", "Dry leaves, harvest fields and low light",
        exposure = 0.0f, contrast = 0.32f, saturation = 1.1f, balance = Rgb(1.07f, 1.0f, 0.88f),
        greens = Band(hue = -42f, sat = 1.3f, lum = 1.0f), warms = Band(sat = 1.3f),
        shadowTint = Rgb(0.01f, 0.0f, -0.005f), highlightTint = Rgb(0.03f, 0.01f, -0.04f), vignette = 0.15f
    ),
    WINTER(
        "WINTER", "Fog, snow and bare trees",
        exposure = 0.18f, contrast = 0.1f, saturation = 0.78f, balance = Rgb(0.95f, 1.0f, 1.07f),
        warms = Band(sat = 1.15f), shadowTint = Rgb(0.0f, 0.01f, 0.03f),
        skyTop = Rgb(0.80f, 0.86f, 0.92f), skyHorizon = Rgb(0.93f, 0.95f, 0.97f), sky = 0.6f, mist = 0.3f, glow = 0.15f
    ),
    PORTRAIT(
        "PORTRAIT", "Faces in open shade or window light",
        exposure = 0.1f, contrast = 0.14f, saturation = 1.0f, balance = Rgb(1.03f, 1.0f, 0.96f),
        greens = Band(sat = 0.78f, lum = 0.94f), blues = Band(sat = 0.85f), warms = Band(sat = 1.04f, lum = 1.04f),
        glow = 0.1f, vignette = 0.14f
    ),
    VIVID(
        "VIVID", "Flowers, food, festivals and markets",
        exposure = 0.06f, contrast = 0.3f, saturation = 1.35f, balance = Rgb(1.02f, 1.0f, 0.98f),
        greens = Band(sat = 1.1f, lum = 0.96f)
    ),
    FILM(
        "FILM", "Streets, travel and everyday moments",
        exposure = 0.04f, contrast = 0.12f, saturation = 0.88f, balance = Rgb(1.03f, 1.0f, 0.95f),
        greens = Band(hue = -8f, sat = 0.85f), blues = Band(hue = -14f, sat = 0.9f),
        shadowTint = Rgb(0.035f, 0.04f, 0.055f), highlightTint = Rgb(0.0f, -0.01f, -0.05f), vignette = 0.12f
    ),
    MONO(
        "MONO", "Strong shapes, shadows and expressions",
        contrast = 0.5f, saturation = 0f, vignette = 0.15f
    )
}

private const val LUT = 33
private const val MAP = 48

private fun smooth(lo: Float, hi: Float, x: Float): Float {
    val t = ((x - lo) / (hi - lo)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun luma(r: Float, g: Float, b: Float) = 0.299f * r + 0.587f * g + 0.114f * b
private fun hueNear(h: Float, center: Float, width: Float): Float {
    val d = abs(h - center).let { min(it, 360f - it) }
    return 1f - smooth(width * 0.5f, width, d)
}

/** The position-independent part of a look. Writes the result into [out]; values are 0..1. */
internal fun gradeColor(look: Look, r0: Float, g0: Float, b0: Float, out: FloatArray) {
    val gain = 2f.pow(look.exposure)
    var r = (r0 * gain * look.balance.r).coerceIn(0f, 1f)
    var g = (g0 * gain * look.balance.g).coerceIn(0f, 1f)
    var b = (b0 * gain * look.balance.b).coerceIn(0f, 1f)

    // Contrast on brightness only, so colours do not shift.
    val y = luma(r, g, b)
    if (y > 1e-4f) {
        val k = mix(y, smooth(0f, 1f, y), look.contrast * 1.6f).coerceIn(0f, 1f) / y
        r *= k; g *= k; b *= k
    }

    // Decide the colour family from the original pixel, so white balance does not turn greens into yellows.
    val mx0 = max(r0, max(g0, b0)); val mn0 = min(r0, min(g0, b0)); val c0 = mx0 - mn0
    var hueShift = 0f; var sat = look.saturation; var lum = 1f
    if (c0 > 1e-4f) {
        var h = when (mx0) {
            r0 -> 60f * ((g0 - b0) / c0)
            g0 -> 60f * ((b0 - r0) / c0 + 2f)
            else -> 60f * ((r0 - g0) / c0 + 4f)
        }
        if (h < 0f) h += 360f
        val colourful = smooth(0.04f, 0.22f, c0 / max(mx0, 0.05f))
        val wg = hueNear(h, 98f, 66f) * colourful
        val wb = hueNear(h, 215f, 50f) * colourful
        val ww = hueNear(h, 18f, 38f) * colourful
        hueShift = look.greens.hue * wg + look.blues.hue * wb + look.warms.hue * ww
        sat *= mix(1f, look.greens.sat, wg) * mix(1f, look.blues.sat, wb) * mix(1f, look.warms.sat, ww)
        lum = mix(1f, look.greens.lum, wg) * mix(1f, look.blues.lum, wb) * mix(1f, look.warms.lum, ww)
    }
    if (hueShift != 0f) {
        // Rotation about the grey axis.
        val a = Math.toRadians(hueShift.toDouble())
        val cos = Math.cos(a).toFloat(); val sin = Math.sin(a).toFloat() * 0.57735f; val m = (1f - cos) / 3f
        val nr = r * (cos + m) + g * (m - sin) + b * (m + sin)
        val ng = r * (m + sin) + g * (cos + m) + b * (m - sin)
        val nb = r * (m - sin) + g * (m + sin) + b * (cos + m)
        r = nr; g = ng; b = nb
    }
    val y2 = luma(r, g, b)
    // Already vivid colours get less of a boost, which avoids neon reds and greens.
    val vivid = max(r, max(g, b)) - min(r, min(g, b))
    val s = if (sat > 1f) mix(sat, 1f, smooth(0.45f, 0.95f, vivid)) else sat
    r = (y2 + (r - y2) * s) * lum; g = (y2 + (g - y2) * s) * lum; b = (y2 + (b - y2) * s) * lum

    val hi = smooth(0.35f, 0.95f, y2); val lo = 1f - smooth(0.05f, 0.55f, y2)
    out[0] = (r + look.shadowTint.r * lo + look.highlightTint.r * hi).coerceIn(0f, 1f)
    out[1] = (g + look.shadowTint.g * lo + look.highlightTint.g * hi).coerceIn(0f, 1f)
    out[2] = (b + look.shadowTint.b * lo + look.highlightTint.b * hi).coerceIn(0f, 1f)
}

/** Converts a stored pixel position (0..1) to the position a viewer sees, for an EXIF orientation. */
internal fun uprightX(orientation: Int, x: Float, y: Float) = when (orientation) {
    2, 3 -> 1f - x
    5, 8 -> y
    6, 7 -> 1f - y
    else -> x
}

internal fun uprightY(orientation: Int, x: Float, y: Float) = when (orientation) {
    3, 4 -> 1f - y
    5, 6 -> x
    7, 8 -> 1f - x
    else -> y
}

/** Applies [look] to an image that is read and written in rows, so a full bitmap copy is never needed. */
internal class LookEngine(
    private val look: Look,
    private val strength: Float,
    private val width: Int,
    private val height: Int,
    private val orientation: Int,
    private val readRow: (y: Int, row: IntArray) -> Unit,
    private val writeRow: (y: Int, row: IntArray) -> Unit
) {
    private val lut = FloatArray(LUT * LUT * LUT * 3)
    private val map = FloatArray((MAP + 1) * (MAP + 1))
    private var darkSky = false

    fun run() {
        if (look == Look.NONE || strength <= 0f) return
        buildLut()
        buildBrightnessMap()
        // Under a dark sky, pale warm subjects such as cattle or skin must not be mistaken for sky.
        darkSky = luma(look.skyTop.r, look.skyTop.g, look.skyTop.b) < 0.25f
        val block = 32
        IntStream.range(0, (height + block - 1) / block).parallel().forEach { index ->
            val row = IntArray(width)
            for (y in index * block until min(height, (index + 1) * block)) {
                readRow(y, row)
                processRow(y, row)
                writeRow(y, row)
            }
        }
    }

    private fun buildLut() {
        val rgb = FloatArray(3)
        val n = (LUT - 1).toFloat()
        var i = 0
        for (r in 0 until LUT) for (g in 0 until LUT) for (b in 0 until LUT) {
            gradeColor(look, r / n, g / n, b / n, rgb)
            rgb.copyInto(lut, i); i += 3
        }
    }

    /** A tiny blurred brightness image: tells open sky from bright details and feeds the glow. */
    private fun buildBrightnessMap() {
        val sum = FloatArray(MAP * MAP); val count = IntArray(MAP * MAP)
        val row = IntArray(width)
        val stepY = max(1, height / (MAP * 6)); val stepX = max(1, width / (MAP * 6))
        for (y in 0 until height step stepY) {
            readRow(y, row)
            for (x in 0 until width step stepX) {
                val p = row[x]
                val cell = (y.toLong() * MAP / height).toInt() * MAP + (x.toLong() * MAP / width).toInt()
                sum[cell] += luma((p shr 16 and 255) / 255f, (p shr 8 and 255) / 255f, (p and 255) / 255f)
                count[cell]++
            }
        }
        var cells = FloatArray(MAP * MAP) { if (count[it] > 0) sum[it] / count[it] else 0f }
        repeat(2) {
            cells = FloatArray(MAP * MAP) { i ->
                var total = 0f; var n = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val cx = i % MAP + dx; val cy = i / MAP + dy
                    if (cx in 0 until MAP && cy in 0 until MAP) { total += cells[cy * MAP + cx]; n++ }
                }
                total / n
            }
        }
        for (y in 0..MAP) for (x in 0..MAP) {
            // Corner values, so that sampling between them is seamless.
            var total = 0f; var n = 0
            for (cy in y - 1..y) for (cx in x - 1..x) if (cx in 0 until MAP && cy in 0 until MAP) { total += cells[cy * MAP + cx]; n++ }
            map[y * (MAP + 1) + x] = total / n
        }
    }

    private fun processRow(y: Int, row: IntArray) {
        val rgb = FloatArray(3)
        val fy = (y + 0.5f) / height
        val my = fy * MAP; val my0 = my.toInt().coerceAtMost(MAP - 1); val ty = my - my0
        for (x in 0 until width) {
            val p = row[x]
            val r0 = (p shr 16 and 255) / 255f; val g0 = (p shr 8 and 255) / 255f; val b0 = (p and 255) / 255f
            sampleLut(r0, g0, b0, rgb)
            var r = rgb[0]; var g = rgb[1]; var b = rgb[2]

            val fx = (x + 0.5f) / width
            val mx = fx * MAP; val mx0 = mx.toInt().coerceAtMost(MAP - 1); val tx = mx - mx0
            val at = my0 * (MAP + 1) + mx0
            val area = mix(mix(map[at], map[at + 1], tx), mix(map[at + MAP + 1], map[at + MAP + 2], tx), ty)
            val u = uprightX(orientation, fx, fy); val v = uprightY(orientation, fx, fy)
            val y0 = luma(r0, g0, b0)

            if (look.sky > 0f) {
                val chroma = max(r0, max(g0, b0)) - min(r0, min(g0, b0))
                // Blue and grey can be sky; green and strong warm colours cannot.
                var notSky = if (b0 >= max(r0, g0) - 0.02f) 0f else smooth(0.12f, 0.42f, chroma)
                if (darkSky) notSky = max(notSky, smooth(0.02f, 0.1f, r0 - b0))
                val mask = look.sky * (1f - notSky) * smooth(0.36f, 0.62f, area) * smooth(0.3f, 0.6f, y0 + max(0f, b0 - r0) * 0.35f) *
                    (1f - smooth(0.42f, 0.66f, v))
                if (mask > 0f) {
                    val t = smooth(0.05f, 0.5f, v)
                    // Clouds stay lighter than the sky around them; deeper blue stays darker.
                    val whiteness = smooth(0.55f, 0.95f, min(r0, min(g0, b0)))
                    val shade = 0.78f + 0.36f * y0
                    val tr = mix(look.skyTop.r, look.skyHorizon.r, t); val tg = mix(look.skyTop.g, look.skyHorizon.g, t)
                    val tb = mix(look.skyTop.b, look.skyHorizon.b, t)
                    val lift = whiteness * 0.6f * (1f - t * 0.6f)
                    r = mix(r, mix(tr * shade, min(1f, look.skyHorizon.r * 1.05f), lift), mask)
                    g = mix(g, mix(tg * shade, min(1f, look.skyHorizon.g * 1.05f), lift), mask)
                    b = mix(b, mix(tb * shade, min(1f, look.skyHorizon.b * 1.05f), lift), mask)
                }
            }
            if (look.mist > 0f) {
                // Haze gathers where the background is bright, so a dark subject in front stays clear.
                val m = look.mist * (1f - smooth(0.25f, 0.74f, v)) * (0.3f + 0.7f * smooth(0.25f, 0.7f, area))
                r = mix(r, 0.93f, m); g = mix(g, 0.95f, m); b = mix(b, 0.93f, m)
            }
            if (look.glow > 0f) {
                val k = look.glow * smooth(0.5f, 0.95f, area)
                r += (1f - r) * k * r; g += (1f - g) * k * g; b += (1f - b) * k * b
            }
            var shade = 1f - look.groundDark * smooth(0.5f, 1f, v)
            if (look.vignette > 0f) {
                val dx = u - 0.5f; val dy = v - 0.5f
                shade *= 1f - look.vignette * smooth(0.1f, 0.5f, dx * dx + dy * dy)
            }
            r = mix(r0, r * shade, strength); g = mix(g0, g * shade, strength); b = mix(b0, b * shade, strength)
            row[x] = (p and -0x1000000) or (to8(r) shl 16) or (to8(g) shl 8) or to8(b)
        }
    }

    private fun to8(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)

    private fun sampleLut(r: Float, g: Float, b: Float, out: FloatArray) {
        val n = (LUT - 1).toFloat()
        val ri = min((r * n).toInt(), LUT - 2); val gi = min((g * n).toInt(), LUT - 2); val bi = min((b * n).toInt(), LUT - 2)
        val tr = r * n - ri; val tg = g * n - gi; val tb = b * n - bi
        val base = ((ri * LUT + gi) * LUT + bi) * 3
        val dr = LUT * LUT * 3; val dg = LUT * 3
        for (c in 0..2) {
            val i = base + c
            val low = mix(mix(lut[i], lut[i + 3], tb), mix(lut[i + dg], lut[i + dg + 3], tb), tg)
            val high = mix(mix(lut[i + dr], lut[i + dr + 3], tb), mix(lut[i + dr + dg], lut[i + dr + dg + 3], tb), tg)
            out[c] = mix(low, high, tr)
        }
    }
}

/**
 * Best 4x5 colour matrix for [look], for the live viewfinder, which cannot run the full grade.
 * Weighted least squares over the colour cube, favouring the muted colours that real scenes contain.
 */
internal fun previewMatrix(look: Look, strength: Float): FloatArray {
    val a = Array(4) { DoubleArray(7) }
    val rgb = FloatArray(3)
    for (ri in 0..8) for (gi in 0..8) for (bi in 0..8) {
        val v = floatArrayOf(ri / 8f, gi / 8f, bi / 8f, 1f)
        gradeColor(look, v[0], v[1], v[2], rgb)
        val chroma = max(v[0], max(v[1], v[2])) - min(v[0], min(v[1], v[2]))
        val w = exp(-6.0 * chroma * chroma)
        for (i in 0..3) {
            for (j in 0..3) a[i][j] += w * v[i] * v[j]
            for (c in 0..2) a[i][4 + c] += w * v[i] * (if (look == Look.NONE) v[c] else mix(v[c], rgb[c], strength))
        }
    }
    for (i in 0..3) {
        val pivot = a[i][i]
        for (j in 0..6) a[i][j] /= pivot
        for (k in 0..3) if (k != i) { val f = a[k][i]; for (j in 0..6) a[k][j] -= f * a[i][j] }
    }
    val m = FloatArray(20)
    for (c in 0..2) {
        for (i in 0..2) m[c * 5 + i] = a[i][4 + c].toFloat()
        // A positive offset would tint black areas of the viewfinder.
        m[c * 5 + 4] = (a[3][4 + c] * 255).toFloat().coerceAtMost(0f)
    }
    m[18] = 1f
    return m
}
