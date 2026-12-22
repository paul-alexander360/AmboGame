package com.cpd360.ambulancerun

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.hypot
import kotlin.math.min

// Ambulance designs: what goes over the paint, on the sides and on the roof.
// Side art is drawn in the same 1780 x 880 box as ambulanceSide. The patient box is x 42..1177, y 58..725.
// Roof art is seen from above with the rear at x 42 and the cab at the right; the box is y 0..640.

const val GROUP_EVERYDAY = 0
const val GROUP_CAMO = 1
const val GROUP_HOLIDAY = 2
val designGroups = listOf("Everyday", "Camo", "Holiday")

// paint and second are set for designs that come in their own colors.
// When they are null the player picks the paint and the design color.
class AmbDesign(
    val id: String, val name: String, val group: Int, val cost: Int,
    val paint: Color?, val second: Color?,
    val side: DrawScope.(Color) -> Unit,
    val roof: DrawScope.(Color) -> Unit
)

// Colors for the design. The names are for screen labels.
val DesignColors = listOf(
    Color(0xFFEE1010), Color(0xFFF4F4F4), Color(0xFFFFC107), Color(0xFF1E88E5),
    Color(0xFF43A047), Color(0xFFF4511E), Color(0xFF7E57C2), Color(0xFF263238)
)
val DesignColorNames = listOf("Red", "White", "Yellow", "Blue", "Green", "Orange", "Purple", "Midnight")

const val EMBLEM_UNIT = 5
val emblemNames = listOf("Cross", "Star of Life", "Heart", "Shield", "Paw", "My unit")

// Everything needed to draw one ambulance. tag is the short unit name, like M7 for Medic 7.
data class AmbLook(val paint: Color, val design: AmbDesign, val second: Color, val emblem: Int, val tag: String)

fun ambLook(p: PlayerData, design: AmbDesign = designById(p.design)): AmbLook = AmbLook(
    design.paint ?: AmbColors[p.ambColor.coerceIn(0, AmbColors.size - 1)],
    design,
    design.second ?: DesignColors[p.designColor.coerceIn(0, DesignColors.size - 1)],
    p.emblem.coerceIn(0, emblemNames.size - 1),
    p.unitTag
)

fun designById(id: String): AmbDesign = ambDesigns.firstOrNull { it.id == id } ?: ambDesigns[0]

// ---- drawing helpers ----

private val Ink = Color(0xFF111111)
private val PaleW = Color(0xFFF4F4F4)
private val GoldC = Color(0xFFFFD54A)
private val Amber = Color(0xFFFFC107)

// Paths are written the way SVG writes them. Each one is only read once.
private val artCache = HashMap<String, Path>()

private fun art(d: String): Path = artCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

private fun DrawScope.fill(d: String, c: Color, a: Float = 1f) = drawPath(art(d), c, alpha = a)

private fun DrawScope.pen(d: String, c: Color, w: Float, round: Boolean = false) = drawPath(
    art(d), c,
    style = Stroke(w, cap = if (round) StrokeCap.Round else StrokeCap.Butt, join = if (round) StrokeJoin.Round else StrokeJoin.Miter)
)

private fun DrawScope.dot(x: Float, y: Float, rx: Float, ry: Float, c: Color) =
    drawOval(c, Offset(x - rx, y - ry), Size(rx * 2f, ry * 2f))

private fun DrawScope.bar(x: Float, y: Float, w: Float, h: Float, c: Color, r: Float = 0f) =
    drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(r, r))

private inline fun DrawScope.at(x: Float, y: Float, k: Float, r: Float = 0f, crossinline fn: DrawScope.() -> Unit) =
    withTransform({
        translate(x, y)
        rotate(r, Offset.Zero)
        scale(k, k, Offset.Zero)
    }) { fn() }

// One piece of art at several spots: x, y, size, turn
private inline fun DrawScope.put(vararg spots: FloatArray, crossinline fn: DrawScope.(Int) -> Unit) {
    for (i in spots.indices) {
        val s = spots[i]
        at(s[0], s[1], s[2], if (s.size > 3) s[3] else 0f) { fn(i) }
    }
}

private fun s(x: Int, y: Int, k: Float, r: Int = 0) = floatArrayOf(x.toFloat(), y.toFloat(), k, r.toFloat())

// Turns art 90 degrees clockwise so its top points at the cab. In here x is 0..640 across the roof
// and y is 0 at the cab end to 1135 at the rear. The hood is around y -450.
// The air conditioner covers x 210..430, y 852..1047 and the emblem is centered on 320, 537.
private inline fun DrawScope.toCab(crossinline fn: DrawScope.() -> Unit) = withTransform({
    translate(1177f, 0f)
    rotate(90f, Offset.Zero)
}) { fn() }

// The same art again on the other side of the roof
private inline fun DrawScope.bothEdges(crossinline fn: DrawScope.() -> Unit) {
    fn()
    withTransform({ scale(1f, -1f, Offset(0f, 320f)) }) { fn() }
}

private fun DrawScope.edges(x: Float, w: Float, c: Color) {
    bar(x, -700f, w, 1900f, c)
    bar(640f - x - w, -700f, w, 1900f, c)
}

private fun DrawScope.starAt(x: Float, y: Float, r: Float, c: Color) = at(x, y, r / 100f) {
    fill("M0 -100L24.7 -34L95.1 -30.9L39.9 13L58.8 80.9L0 42L-58.8 80.9L-39.9 13L-95.1 -30.9L-24.7 -34Z", c)
}

private fun DrawScope.starsAt(c: Color, r: Float, vararg xy: Int) {
    for (i in 0 until xy.size / 2) starAt(xy[i * 2].toFloat(), xy[i * 2 + 1].toFloat(), r, c)
}

// ---- pieces of art, each centered on 0, 0 ----

private fun DrawScope.heartArt(c: Color) = fill("M0 40C-62 0 -45 -42 -19 -38C-8 -37 0 -28 0 -22C0 -28 8 -37 19 -38C45 -42 62 0 0 40Z", c)

private fun DrawScope.shamrock(c: Color) {
    for (r in intArrayOf(0, -105, 105)) at(0f, 0f, 1f, r.toFloat()) { at(0f, -34f, 1f) { heartArt(c) } }
    pen("M0 0Q4 45 26 66", c, 13f)
}

private fun DrawScope.egg(c: Color, d: Color) {
    fill("M0 -55C32 -55 45 -5 45 15C45 42 25 55 0 55S-45 42 -45 15C-45 -5 -32 -55 0 -55Z", c)
    pen("M-43 5L-28 -12L-14 5L0 -12L14 5L28 -12L43 5", d, 9f)
    pen("M-40 30H40", d, 9f)
}

private fun DrawScope.flower() {
    for (k in 0..4) at(0f, 0f, 1f, 72f * k) { dot(0f, -30f, 17f, 25f, Color.White) }
    dot(0f, 0f, 15f, 15f, Amber)
}

private val Night = Color(0xFF241A2E)
private val BatInk = Color(0xFF120C1C)

private fun DrawScope.pumpkin() {
    fill("M-5 -40L-2 -68L16 -66L10 -40Z", Color(0xFF4E7A2E))
    dot(-38f, 8f, 38f, 48f, Color(0xFFE65100))
    dot(38f, 8f, 38f, 48f, Color(0xFFE65100))
    dot(0f, 8f, 38f, 52f, Color(0xFFFB8C00))
    fill("M-40 -2L-26 -24L-12 -2ZM12 -2L26 -24L40 -2ZM-46 14L-28 22L-18 14L-6 24L6 14L18 24L28 14L46 14C36 48 -36 48 -46 14Z", Night)
}

private fun DrawScope.bat() = fill(
    "M0 -14L-8 -28L-14 -12C-40 -34 -75 -34 -100 -18C-82 -14 -76 0 -76 14C-60 2 -46 4 -38 18C-26 6 -10 10 0 30" +
        "C10 10 26 6 38 18C46 4 60 2 76 14C76 0 82 -14 100 -18C75 -34 40 -34 14 -12L8 -28Z", BatInk
)

private fun DrawScope.ghost(boo: Boolean) {
    fill(
        "M0 -66C38 -66 50 -34 50 0C50 26 54 46 62 62C44 66 38 48 26 50C14 52 12 68 0 68S-14 52 -26 50" +
            "C-38 48 -44 66 -62 62C-54 46 -50 26 -50 0C-50 -34 -38 -66 0 -66Z", Color.White
    )
    fill("M-50 2C-66 0 -74 -12 -80 -24C-66 -26 -56 -22 -48 -16ZM50 2C66 0 74 -12 80 -24C66 -26 56 -22 48 -16Z", Color.White)
    dot(-17f, -22f, 9f, 13f, Night)
    dot(17f, -22f, 9f, 13f, Night)
    if (boo) dot(0f, 10f, 11f, 15f, Night) else pen("M-15 4Q0 20 15 4", Night, 7f, true)
    dot(-31f, -3f, 8f, 8f, Color(0xFFF8BBD0))
    dot(31f, -3f, 8f, 8f, Color(0xFFF8BBD0))
}

private fun DrawScope.flake() {
    for (k in 0..2) at(0f, 0f, 1f, 60f * k) {
        pen("M0 -50V50M-14 -44L0 -28L14 -44M-14 44L0 28L14 44", Color.White, 9f, true)
    }
}

private fun DrawScope.leaf(c: Color) = fill(
    "M0 -60L14 -34L32 -42L28 -14L56 -18L46 4L58 16L22 34L26 46L5 42V68H-5V42L-26 46L-22 34L-58 16L-46 4L-56 -18L-28 -14L-32 -42L-14 -34Z", c
)

private fun DrawScope.starOfDavid() = pen("M0 -52L45 26H-45ZM0 52L45 -26H-45Z", Color.White, 11f, true)

private fun DrawScope.menorah() {
    for (i in 0..8) at(-152f + i * 38f, if (i == 4) -110f else -50f, 1f) {
        bar(-9f, 0f, 18f, if (i == 4) 220f else 160f, Color.White)
        fill("M0 -52C20 -20 10 -6 0 -6S-20 -20 0 -52Z", Amber)
    }
    bar(-170f, 110f, 340f, 20f, GoldC, 9f)
}

private fun DrawScope.tree() {
    fill("M0 -80L48 -5H20L62 65H-62L-20 -5H-48Z", Color(0xFF1B7A3A))
    starAt(0f, -84f, 18f, GoldC)
}

private fun DrawScope.mask() {
    fill("M-120 0C-90 -70 -30 -50 0 -20C30 -50 90 -70 120 0C110 80 40 80 0 30C-40 80 -110 80 -120 0Z", Amber)
    dot(-55f, 5f, 28f, 17f, Color(0xFF4A2380))
    dot(55f, 5f, 28f, 17f, Color(0xFF4A2380))
    pen("M0 -28Q-10 -90 -40 -120M0 -28V-130M0 -28Q10 -90 40 -120", Color(0xFF2E9E48), 16f, true)
}

private fun DrawScope.burst(c: Color, d: Color) {
    for (i in 0..11) at(0f, 0f, 1f, i * 30f) {
        val odd = i % 2 == 1
        drawLine(if (odd) d else c, Offset(0f, -22f), Offset(0f, if (odd) -52f else -70f), 9f, StrokeCap.Round)
        dot(0f, if (odd) -66f else -84f, 6f, 6f, if (odd) d else c)
    }
}

// A firework: a streak that starts at x0, y0, bends by cx, cy and widens up to its burst at x, y
private fun DrawScope.firework(x0: Int, y0: Int, cx: Int, cy: Int, x: Int, y: Int, k: Float, c: Color, d: Color) {
    fun px(u: Float) = (1 - u) * (1 - u) * x0 + 2 * u * (1 - u) * cx + u * u * x
    fun py(u: Float) = (1 - u) * (1 - u) * y0 + 2 * u * (1 - u) * cy + u * u * y
    val wide = 20f * min(1.1f, k + 0.1f)
    val steps = 20
    val lx = FloatArray(steps + 1)
    val ly = FloatArray(steps + 1)
    val p = Path()
    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val dx = px(u + 0.01f) - px(u - 0.01f)
        val dy = py(u + 0.01f) - py(u - 0.01f)
        val l = hypot(dx, dy).coerceAtLeast(0.001f)
        val h = wide * u / 2f + 1.5f
        lx[i] = px(u) + dy / l * h
        ly[i] = py(u) - dx / l * h
        val rx = px(u) - dy / l * h
        val ry = py(u) + dx / l * h
        if (i == 0) p.moveTo(rx, ry) else p.lineTo(rx, ry)
    }
    for (i in steps downTo 0) p.lineTo(lx[i], ly[i])
    p.close()
    drawPath(p, c)
    for (i in 1..6) drawCircle(c, 4f + i * 0.7f, Offset(px(i / 8f) + (if (i % 2 == 1) 26f else -26f), py(i / 8f) + 12f), alpha = 0.85f)
    at(x.toFloat(), y.toFloat(), k) { burst(c, d) }
}

// Ground along the bottom of the side, with a gentle wave
private fun DrawScope.ground(y: Int, h: Int, c: Color) =
    fill("M0 ${y}C300 ${y - h} 600 ${y + h} 900 ${y}S1500 ${y - h} 1800 ${y}V900H0Z", c)

// String lights: n loops, each step wide
private fun DrawScope.lights(cols: List<Color>, y: Float, step: Float, n: Int, sag: Float, drop: Float, rx: Float, ry: Float, outline: Boolean) {
    val p = Path()
    p.moveTo(0f, y)
    for (i in 0 until n) p.quadraticTo(i * step + step / 2f, y + sag, i * step + step, y)
    drawPath(p, Color(0xFF14532D), style = Stroke(9f))
    for (i in 0 until n * 2) {
        val x = (i / 2 + (if (i % 2 == 1) 0.75f else 0.25f)) * step
        dot(x, y + drop, rx, ry, cols[i % cols.size])
        if (outline) drawOval(Ink, Offset(x - rx, y + drop - ry), Size(rx * 2f, ry * 2f), style = Stroke(4f))
    }
}

private val leafCols = listOf(Color(0xFFD84315), Color(0xFFF9A825), Color(0xFF8D3B12))
private val loveCols = listOf(Color(0xFFE91E63), Color.White, Color(0xFFC2185B))
private val Clover = Color(0xFFA5E887)
private val Sky80 = Color(0xFF80DEEA)
private val Rose = Color(0xFFFF80AB)

// ---- camouflage ----

private val camoSpots = arrayOf(
    intArrayOf(150, 260, 170, 80), intArrayOf(420, 575, 200, 70), intArrayOf(330, 170, 130, 50), intArrayOf(840, 240, 190, 75),
    intArrayOf(1050, 440, 170, 85), intArrayOf(720, 630, 190, 55), intArrayOf(1330, 560, 140, 55), intArrayOf(1620, 500, 140, 55),
    intArrayOf(110, 600, 130, 60), intArrayOf(760, 440, 120, 50), intArrayOf(260, 430, 150, 55), intArrayOf(1060, 620, 130, 50),
    intArrayOf(1500, 610, 120, 40), intArrayOf(600, 150, 130, 40), intArrayOf(1290, 250, 90, 30)
)

private val camoShapes: List<Path> by lazy {
    camoSpots.map { v ->
        val x = v[0].toFloat()
        val y = v[1].toFloat()
        val p = v[2].toFloat()
        val q = v[3].toFloat()
        Path().apply {
            moveTo(x - p, y)
            cubicTo(x - p, y - q, x - p * 0.3f, y - q * 1.3f, x, y - q * 0.6f)
            cubicTo(x + p * 0.3f, y + q * 0.1f, x + p, y - q, x + p, y)
            cubicTo(x + p, y + q, x + p * 0.4f, y + q * 1.2f, x, y + q * 0.7f)
            cubicTo(x - p * 0.4f, y + q * 0.2f, x - p, y + q, x - p, y)
            close()
        }
    }
}

private fun DrawScope.camo(cols: List<Color>) {
    for (i in camoShapes.indices) drawPath(camoShapes[i], cols[i % cols.size])
}

private fun camoDesign(id: String, name: String, paint: Long, a: Long, b: Long, c: Long): AmbDesign {
    val cols = listOf(Color(a), Color(b), Color(c))
    return AmbDesign(id, name, GROUP_CAMO, 80, Color(paint), Color(a), { camo(cols) }, {
        translate(0f, -60f) { camo(cols) }
        withTransform({
            translate(1180f, 640f)
            rotate(180f, Offset.Zero)
        }) { camo(cols) }
    })
}

private fun holiday(
    id: String, name: String, paint: Long, second: Long,
    side: DrawScope.(Color) -> Unit, roof: DrawScope.() -> Unit
) = AmbDesign(id, name, GROUP_HOLIDAY, 100, Color(paint), Color(second), side, { toCab { roof() } })

private fun everyday(id: String, name: String, cost: Int, side: DrawScope.(Color) -> Unit, roof: DrawScope.(Color) -> Unit) =
    AmbDesign(id, name, GROUP_EVERYDAY, cost, null, null, side, roof)

// ---- the designs, in the order the shop shows them ----

val ambDesigns: List<AmbDesign> = listOf(
    everyday("plain", "Plain", 0, { }, { }),
    everyday("band", "Classic band", 0, { c ->
        bar(0f, 548f, 1800f, 72f, c)
        bar(0f, 634f, 1800f, 16f, c)
    }, { c ->
        bothEdges {
            bar(0f, 60f, 1800f, 56f, c)
            bar(0f, 130f, 1800f, 14f, c)
        }
    }),
    everyday("two", "Two-tone", 40, { c -> fill("M0 535H1170L1800 505V900H0Z", c) }, { c -> bothEdges { bar(0f, 0f, 1800f, 95f, c) } }),
    everyday("check", "Checkers", 40, { c ->
        bar(0f, 530f, 1800f, 130f, Color.White)
        for (i in 0..27) bar(i * 65f, if (i % 2 == 1) 595f else 530f, 65f, 65f, c)
    }, { c ->
        bothEdges {
            bar(0f, 0f, 1800f, 120f, Color.White)
            for (i in 0..29) bar(i * 60f, if (i % 2 == 1) 60f else 0f, 60f, 60f, c)
        }
    }),
    everyday("swoosh", "Swoosh", 60, { c ->
        fill("M0 690C500 690 780 610 1010 430C1160 310 1400 440 1800 455V540C1500 520 1230 470 1110 560C900 720 500 740 0 740Z", c)
        pen("M0 640C440 640 720 570 930 400", c, 20f)
    }, { c ->
        bothEdges {
            fill("M0 40C500 40 750 70 960 170C1120 250 1400 230 1800 190V120C1450 150 1200 150 1040 80C920 20 700 0 0 0Z", c)
            pen("M0 85C420 85 660 105 850 190", c, 18f)
        }
    }),
    everyday("chev", "Tail chevrons", 60, { c ->
        for (i in 0..4) translate(i * 100f, 0f) { fill("M-60 0L170 390L-60 780H-5L225 390L-5 0Z", c, 1f - i * 0.17f) }
    }, { c ->
        for (i in 0..4) translate(i * 100f, 0f) { fill("M-60 -60L170 320L-60 700H-5L225 320L-5 -60Z", c, 1f - i * 0.17f) }
    }),
    everyday("beat", "Heartbeat", 80, { c ->
        pen("M0 590H215L255 545L300 590H760L800 625L870 215L950 700L1000 540L1030 590H1800", c, 30f, true)
    }, { c ->
        toCab {
            pen("M0 270H150L185 215L225 270H330L360 310L415 50L475 345L515 190L545 270H640", c, 28f, true)
            pen("M-60 -400H200L235 -455L275 -400H330L360 -370L395 -500L440 -350L465 -400H700", c, 22f, true)
        }
    }),
    everyday("flame", "Flames", 100, { c ->
        fill(
            "M1800 380C1600 430 1500 440 1390 440C1250 400 1100 420 880 330C960 400 1000 430 1040 450C850 440 620 440 380 380" +
                "C520 470 600 500 680 515C500 530 280 540 120 510C300 610 520 640 700 640C900 690 1100 690 1800 690Z", c
        )
        fill("M1800 520C1500 520 1200 530 960 475C1030 530 1060 545 1090 555C900 570 720 580 560 560C740 640 1000 650 1800 650Z", Color(0xFFFFE082))
    }, { c ->
        bothEdges {
            fill("M1800 0V300C1500 290 1250 270 1000 200C1040 230 1070 245 1100 255C900 260 700 200 480 110C600 130 700 135 790 125C560 100 330 70 120 0Z", c)
            fill("M1800 0V190C1500 180 1300 170 1080 100C1120 130 1150 140 1180 150C980 130 800 80 640 0Z", Color(0xFFFFE082))
        }
    }),
    everyday("stars", "Starry night", 100, { c ->
        starsAt(c, 72f, 250, 300, 900, 440)
        starsAt(c, 48f, 345, 500, 800, 270, 1060, 300, 760, 590, 1080, 590, 1590, 560, 1330, 590)
        starsAt(c, 38f, 130, 480, 560, 610, 640, 120, 420, 140)
        bar(0f, 668f, 1800f, 26f, c)
    }, { c ->
        toCab {
            starsAt(c, 58f, 90, 90, 400, 80, 560, 390, 110, 760, 540, 820, 560, 1010, 180, -450)
            starsAt(c, 47f, 250, 170, 560, 180, 90, 330, 70, 560, 570, 620, 330, 775, 90, 960, 450, -440)
            starAt(110f, 1090f, 34f, c)
        }
    }),

    camoDesign("wood", "Woodland", 0xFF4E7A45, 0xFF1D3B22, 0xFF8DA36B, 0xFF5B4326),
    camoDesign("desert", "Desert", 0xFFC9A66B, 0xFF8A6A3F, 0xFFEAD9B0, 0xFF6B4F2C),
    camoDesign("snow", "Snow", 0xFFDDE5EC, 0xFF9AA8B5, 0xFFFFFFFF, 0xFF5F6F7D),
    camoDesign("pinkcamo", "Pink camo", 0xFFEC407A, 0xFFAD1457, 0xFFF8BBD0, 0xFF5C2340),

    holiday("newyear", "New Year's", 0xFF1A1F4B, 0xFFFFD54A, {
        firework(150, 720, 170, 480, 255, 315, 1.3f, GoldC, Color.White)
        firework(1010, 720, 1000, 500, 925, 300, 1.4f, Rose, GoldC)
        firework(660, 720, 700, 650, 765, 560, 0.7f, Sky80, Color.White)
        firework(1290, 720, 1290, 620, 1345, 545, 0.65f, GoldC, Color.White)
        firework(400, 720, 380, 620, 400, 560, 0.5f, Rose, Color.White)
        starsAt(GoldC, 22f, 110, 420, 330, 480, 1120, 450, 1640, 560, 850, 480)
        starsAt(Color.White, 22f, 420, 220, 1080, 190, 1240, 600, 90, 240)
    }, {
        firework(60, 1150, 20, 700, 120, 250, 1.25f, GoldC, Color.White)
        firework(590, 1150, 640, 600, 510, 190, 1.45f, Rose, GoldC)
        firework(330, 350, 350, 250, 300, 110, 0.75f, Sky80, Color.White)
        firework(150, 1150, 190, 950, 140, 790, 0.75f, Sky80, GoldC)
        firework(490, 1150, 450, 1000, 500, 840, 0.7f, GoldC, Color.White)
        firework(330, -250, 350, -350, 310, -440, 0.7f, GoldC, Color.White)
        starsAt(GoldC, 22f, 50, 60, 400, 60, 120, 560, 540, 660, 560, 1020, 170, -430)
        starsAt(Color.White, 22f, 220, 330, 590, 400, 320, 770, 60, 900, 320, 1095, 470, -420)
    }),
    holiday("valentine", "Valentine's", 0xFFF8BBD0, 0xFFE91E63, {
        put(
            s(190, 280, 1.4f, -15), s(330, 430, 0.9f, 12), s(130, 480, 1.1f, 8), s(840, 260, 1.1f, 14), s(960, 400, 1.6f, -10),
            s(1090, 270, 0.9f, 10), s(780, 480, 0.9f, -12), s(1250, 570, 1f, 10), s(1640, 540, 1f, -10), s(400, 240, 0.6f), s(290, 570, 0.7f)
        ) { heartArt(loveCols[it % 3]) }
        ground(655, 25, Color(0xFFE91E63))
    }, {
        put(
            s(110, 110, 1.5f, -14), s(320, 160, 2f, 6), s(530, 110, 1.4f, 14), s(90, 290, 0.9f, 10), s(545, 300, 1.2f, -10),
            s(80, 480, 1.3f, -8), s(565, 520, 1.1f, 12), s(90, 680, 1f, 12), s(550, 720, 1.4f, -12), s(320, 780, 1.1f),
            s(110, 880, 1.4f, -10), s(540, 930, 1.1f, 10), s(90, 1060, 1f, 8), s(545, 1080, 1.2f, -8),
            s(200, -440, 1.1f, -10), s(440, -450, 1.3f, 10)
        ) { heartArt(loveCols[it % 3]) }
    }),
    holiday("mardigras", "Mardi Gras", 0xFF5E2CA5, 0xFFFFC107, {
        for (i in 0..18) translate(i * 100f, 590f) { fill("M-50 0L0 -90L50 0L0 90Z", if (i % 2 == 1) Color(0xFF2E9E48) else Amber) }
        put(s(230, 320, 1f), s(900, 320, 1f)) { mask() }
    }, {
        for (i in -7..11) for (x in intArrayOf(45, 595)) translate(x.toFloat(), i * 100f) {
            fill("M0 -50L55 0L0 50L-55 0Z", if (i and 1 == 1) Color(0xFF2E9E48) else Amber)
        }
        put(s(320, 235, 1.5f), s(320, 780, 0.65f), s(320, -420, 0.9f)) { mask() }
    }),
    holiday("stpatrick", "St. Patrick's", 0xFF2E8B3D, 0xFF1B5E20, {
        ground(560, 40, PaleW)
        ground(600, 40, Color(0xFFFFB300))
        ground(622, 40, Color(0xFF1B5E20))
        put(
            s(220, 330, 1.6f, -12), s(900, 320, 1.7f, 10), s(380, 500, 0.7f, 20), s(1080, 450, 0.8f, -15), s(760, 470, 0.8f), s(1400, 520, 0.6f)
        ) { shamrock(Clover) }
    }, {
        edges(0f, 40f, Color(0xFF1B5E20))
        edges(40f, 18f, Color(0xFFFFB300))
        edges(58f, 24f, PaleW)
        put(
            s(320, 190, 2.1f), s(125, 400, 0.7f, -14), s(515, 400, 0.7f, 14), s(140, 760, 1f, -10), s(500, 770, 1f, 10),
            s(320, 775, 0.7f), s(150, 1000, 0.7f, 12), s(500, 1010, 0.7f, -12), s(320, -440, 1.3f)
        ) { shamrock(Clover) }
    }),
    holiday("easter", "Easter", 0xFFA7DDF5, 0xFFF06292, {
        ground(625, 30, Color(0xFF7CC576))
        put(s(160, 570, 1.15f, -10), s(640, 600, 1.15f, 10), s(790, 585, 1.15f, -10), s(930, 600, 1.15f, 10), s(1080, 580, 1.15f, -10), s(1270, 600, 1.15f, 10)) {
            egg(eggCols[it], eggTrim[it])
        }
        put(s(210, 300, 1f), s(880, 300, 1f), s(1060, 420, 1f), s(360, 470, 1f), s(1400, 520, 1f), s(1640, 520, 1f)) { flower() }
    }, {
        fill("M0 1010C120 970 220 1040 330 1000S540 980 640 1010V1200H0Z", Color(0xFF7CC576))
        put(
            s(90, 1020, 1.2f, -10), s(180, 1070, 1f, 8), s(465, 1070, 1f, -8), s(555, 1015, 1.2f, 10), s(320, 170, 1.9f),
            s(90, 560, 1.1f, -12), s(555, 560, 1.1f, 12), s(320, -430, 1.3f)
        ) { egg(eggCols[it % 6], eggTrim[it % 6]) }
        put(
            s(110, 110, 1.2f), s(530, 120, 1.2f), s(130, 330, 0.9f), s(520, 340, 0.9f), s(110, 780, 1.2f), s(320, 770, 0.9f),
            s(530, 790, 1.2f), s(140, -430, 1f), s(500, -430, 1f)
        ) { flower() }
    }),
    holiday("july4", "4th of July", 0xFF1E3A8A, 0xFFD32F2F, {
        for (i in 0..6) translate(0f, i * 40f) {
            fill(
                "M0 470C400 430 700 520 1000 460S1500 430 1800 460V500C1500 470 1300 460 1000 500S400 470 0 510Z",
                if (i % 2 == 1) Color.White else Color(0xFFD32F2F)
            )
        }
        starsAt(Color.White, 40f, 130, 270, 260, 340, 350, 240, 140, 410, 340, 420, 810, 270, 930, 350, 1060, 260, 820, 420, 1080, 400)
    }, {
        for (i in 0..7) translate(0f, i * 56f) {
            fill(
                "M0 740C160 700 260 780 400 745S580 715 640 740V797C580 772 540 767 400 802S160 757 0 797Z",
                if (i % 2 == 1) Color.White else Color(0xFFD32F2F)
            )
        }
        starsAt(
            Color.White, 46f, 90, 80, 320, 80, 550, 80, 205, 170, 435, 170, 90, 260, 320, 265, 550, 260,
            90, 430, 550, 430, 90, 600, 550, 600, 160, -420, 320, -470, 480, -420
        )
    }),
    holiday("halloween", "Halloween", 0xFF6A3FA0, 0xFFFB8C00, {
        ground(640, 25, BatInk)
        put(s(150, 575, 1.2f), s(690, 585, 1.05f), s(1100, 575, 1.2f), s(1310, 605, 0.7f)) { pumpkin() }
        put(s(245, 350, 1.35f, -8), s(900, 330, 1.45f, 8), s(890, 565, 0.75f, -6), s(1595, 520, 0.45f)) { ghost(it == 1) }
        put(s(370, 235, 0.6f, 10), s(1085, 245, 0.75f, -6), s(385, 480, 0.55f, -8), s(1085, 420, 0.6f, 8)) { bat() }
    }, {
        put(s(320, 190, 1.9f), s(78, 560, 0.75f, -6), s(562, 560, 0.75f, 6), s(320, 775, 0.8f)) { ghost(it == 1 || it == 2) }
        put(s(110, 980, 1.35f), s(530, 980, 1.35f), s(95, 1100, 0.7f), s(545, 1100, 0.7f), s(320, -420, 1.2f)) { pumpkin() }
        put(
            s(110, 90, 0.9f, -10), s(530, 90, 0.9f, 10), s(90, 330, 0.7f, 8), s(555, 340, 0.7f, -8), s(110, 760, 0.8f, -8), s(535, 770, 0.8f, 8)
        ) { bat() }
    }),
    holiday("thanksgiving", "Thanksgiving", 0xFFF0D9A8, 0xFFD84315, {
        ground(560, 35, Color(0xFF8D3B12))
        ground(610, 35, Color(0xFFE08A1E))
        put(
            s(200, 310, 1.5f, -20), s(360, 460, 0.9f, 25), s(120, 480, 1f, 10), s(950, 390, 1.6f, -10), s(830, 250, 1f, 20),
            s(1090, 250, 1f, 30), s(1400, 500, 0.7f, 10), s(1090, 520, 0.8f, 10), s(790, 480, 0.8f, -30), s(1620, 520, 0.8f, -20)
        ) { leaf(leafCols[it % 3]) }
    }, {
        edges(0f, 26f, Color(0xFF8D3B12))
        edges(26f, 22f, Color(0xFFE08A1E))
        put(
            s(320, 190, 2.2f), s(130, 110, 1.1f, -20), s(520, 120, 1.1f, 18), s(120, 310, 0.8f, 15), s(530, 320, 0.9f, -14),
            s(105, 500, 1.1f, -10), s(540, 520, 1f, 16), s(120, 690, 0.8f, 18), s(530, 710, 1.1f, -12), s(320, 780, 0.9f),
            s(125, 860, 1.2f, -16), s(520, 900, 1f, 14), s(120, 1050, 0.9f, 10), s(525, 1070, 0.8f, -16),
            s(190, -430, 1.1f, -14), s(450, -440, 1.2f, 12)
        ) { leaf(leafCols[it % 3]) }
    }),
    holiday("hanukkah", "Hanukkah", 0xFF1E5FBF, 0xFF1E5FBF, {
        bar(0f, 555f, 1800f, 75f, Color.White)
        bar(0f, 645f, 1800f, 20f, GoldC)
        at(964f, 360f, 1f) { menorah() }
        at(230f, 350f, 2f) { starOfDavid() }
    }, {
        edges(30f, 46f, Color.White)
        edges(88f, 14f, GoldC)
        at(320f, 215f, 1.12f) { menorah() }
        put(s(320, 775, 0.95f), s(320, -440, 1.4f)) { starOfDavid() }
    }),
    holiday("christmas", "Christmas", 0xFFC62828, 0xFF1B7A3A, {
        fill("M0 590C200 540 330 620 520 585S900 550 1100 590S1500 560 1800 590V900H0Z", Color.White)
        lights(listOf(GoldC, Color(0xFF43A047), Color(0xFF42A5F5), Color.White), 205f, 210f, 9, 80f, 54f, 17f, 25f, false)
        put(
            s(200, 420, 1.2f), s(350, 370, 0.7f), s(860, 410, 1.2f), s(1060, 440, 0.9f), s(760, 500, 0.6f), s(1350, 520, 0.7f), s(1620, 510, 0.7f)
        ) { flake() }
        put(s(980, 560, 1f), s(1110, 560, 1f)) { tree() }
    }, {
        fill("M0 930C110 880 220 950 330 915S540 890 640 930V1200H0Z", Color.White)
        put(s(100, 870, 1.5f), s(545, 870, 1.5f), s(320, 225, 1.85f)) { tree() }
        lights(listOf(Amber, Color(0xFF43A047), Color(0xFF1E88E5), Color(0xFFE53935)), 1068f, 128f, 5, 44f, 36f, 15f, 22f, true)
        put(
            s(110, 110, 1.2f), s(530, 120, 1.2f), s(130, 310, 0.8f), s(510, 320, 0.8f), s(90, 510, 1.1f), s(550, 530, 1.1f),
            s(110, 700, 0.8f), s(535, 700, 0.8f), s(320, 770, 0.7f), s(180, -430, 1f), s(460, -430, 1f)
        ) { flake() }
    })
)

private val eggCols get() = listOf(Color(0xFFF48FB1), GoldC, Color(0xFFCE93D8), Color(0xFFFFAB91), Color(0xFFFFF59D), Color(0xFF81D4FA))
private val eggTrim get() = listOf(Color.White, Color(0xFFF06292), Color(0xFFFFF59D), Color.White, Color(0xFFCE93D8), Color(0xFFF06292))

// ---- emblems, about 330 wide, centered on 0, 0 with the top up ----

fun DrawScope.emblem(k: Int, tag: String) {
    when (k) {
        1 -> {
            for (i in 0..2) at(0f, 0f, 1f, 60f * i) { bar(-56f, -165f, 112f, 330f, Color.White) }
            for (i in 0..2) at(0f, 0f, 1f, 60f * i) { bar(-40f, -150f, 80f, 300f, Color(0xFF1E6FD9)) }
            pen("M0 -100V100M0 -70C50 -60 45 -20 0 -10C-40 0 -40 40 0 50", Color.White, 13f)
        }
        2 -> {
            val d = "M0 150C-230 0 -160 -150 -70 -140C-30 -138 0 -110 0 -85C0 -110 30 -138 70 -140C160 -150 230 0 0 150Z"
            fill(d, Color.White)
            pen(d, Ink, 10f)
            pen("M-120 0H-45L-20 -50L20 55L45 0H120", Color(0xFFE53935), 20f)
        }
        3 -> {
            val d = "M0 -160L140 -115V10C140 90 60 140 0 165C-60 140 -140 90 -140 10V-115Z"
            fill(d, Color.White)
            pen(d, Ink, 10f)
            fill("M-28 -85H28V-28H85V28H28V85H-28V28H-85V-28H-28Z", Color(0xFF1E6FD9))
        }
        4 -> {
            val pad = "M0 -10C60 -10 115 70 90 115C65 150 30 120 0 120S-65 150 -90 115C-115 70 -60 -10 0 -10Z"
            fill(pad, Color.White)
            pen(pad, Ink, 10f)
            for (t in pawToes) {
                dot(t[0], t[1], t[2] + 5f, t[3] + 5f, Ink)
                dot(t[0], t[1], t[2] - 5f, t[3] - 5f, Color.White)
            }
        }
        EMBLEM_UNIT -> unitText(tag)
        else -> {
            val d = "M-57 -153H57V-52H167V52H57V153H-57V52H-167V-52H-57Z"
            fill(d, Color.White)
            pen(d, Ink, 10f)
        }
    }
}

private val pawToes = arrayOf(
    floatArrayOf(-115f, -15f, 32f, 45f), floatArrayOf(-48f, -90f, 34f, 50f), floatArrayOf(48f, -90f, 34f, 50f), floatArrayOf(115f, -15f, 32f, 45f)
)

// Block letters for the unit name, 100 tall, so it can be turned and stretched like the rest of the art.
// Units start with M (Medic), A (Aid) or U (Unit) and then up to 4 digits.
private val blockLetters = mapOf(
    'M' to "M5 100V0L40 62L75 0V100", 'A' to "M0 100L30 0L60 100M12 66H48", 'U' to "M5 0V68Q5 100 30 100Q55 100 55 68V0",
    '0' to "M30 0Q58 0 58 50Q58 100 30 100Q2 100 2 50Q2 0 30 0Z", '1' to "M12 22L34 2V100", '2' to "M5 26Q8 0 30 0Q55 0 55 27Q55 46 6 100H58",
    '3' to "M6 12Q14 0 30 0Q54 0 54 24Q54 46 26 47Q57 48 57 74Q57 100 30 100Q10 100 3 84", '4' to "M42 100V2L2 70H60",
    '5' to "M54 0H12L8 46Q18 38 32 38Q58 38 58 68Q58 100 30 100Q10 100 3 84", '6' to "M48 2Q4 30 4 68Q4 100 31 100Q58 100 58 70Q58 42 32 42Q10 42 4 66",
    '7' to "M3 0H57L22 100", '8' to "M30 46Q7 44 7 23Q7 0 30 0Q53 0 53 23Q53 44 30 46Q3 48 3 74Q3 100 30 100Q57 100 57 74Q57 48 30 46Z",
    '9' to "M12 98Q56 70 56 32Q56 0 29 0Q2 0 2 30Q2 58 28 58Q50 58 56 34"
)

private fun DrawScope.unitText(tag: String) {
    val cs = tag.filter { blockLetters.containsKey(it) }
    if (cs == "") return
    fun wide(c: Char) = if (c == 'M') 80f else 60f
    val gap = 36f
    val total = cs.sumOf { wide(it).toDouble() }.toFloat() + gap * (cs.length - 1)
    val k = min(1.5f, 330f / (total + 50f))
    at(0f, 0f, k) {
        for (pass in 0..1) {
            var x = -total / 2f
            for (c in cs) {
                translate(x, -50f) {
                    pen(blockLetters.getValue(c), if (pass == 0) Ink else Color.White, if (pass == 0) 46f else 27f, true)
                }
                x += wide(c) + gap
            }
        }
    }
}

// ---- the roof, seen from above ----

private const val BODY_LINE = 22f

// The roof box and hood art with the air conditioner, in the y 0..640 roof space
private fun DrawScope.roofArt(l: AmbLook) {
    l.design.roof(this, l.second)
    drawRoundRect(Color(0xFFCFD8DC), Offset(130f, 210f), Size(195f, 220f), CornerRadius(16f, 16f))
    drawRoundRect(Ink, Offset(130f, 210f), Size(195f, 220f), CornerRadius(16f, 16f), style = Stroke(18f))
    for (i in 0..3) drawLine(Color(0xFF78909C), Offset(162f + i * 44f, 245f), Offset(162f + i * 44f, 395f), 12f)
    at(640f, 320f, 1f, 90f) { emblem(l.emblem, l.tag) }
}

// The ambulance from above, drawn in a 1780 x 700 box (starts 30 above the roof)
fun DrawScope.ambulanceTop(l: AmbLook) = translate(0f, 30f) {
    val grey = Color(0xFFD0D0D0)
    fun part(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float) {
        bar(x, y, w, h, c, r)
        drawRoundRect(Ink, Offset(x, y), Size(w, h), CornerRadius(r, r), style = Stroke(BODY_LINE))
    }
    part(Color(0xFF2B2B2B), 1400f, -10f, 60f, 70f, 16f)
    part(Color(0xFF2B2B2B), 1400f, 580f, 60f, 70f, 16f)
    part(grey, 14f, 60f, 60f, 520f, 0f)
    part(grey, 1715f, 110f, 50f, 420f, 16f)
    val cab = "M1170 45H1480C1640 55 1730 110 1745 200V440C1730 530 1640 585 1480 595H1170Z"
    fill(cab, l.paint)
    bar(42f, 0f, 1135f, 640f, l.paint, 30f)
    clipPath(art("$cab$ROOF_BOX")) { roofArt(l) }
    pen(cab, Ink, BODY_LINE, true)
    drawRoundRect(Ink, Offset(42f, 0f), Size(1135f, 640f), CornerRadius(30f, 30f), style = Stroke(BODY_LINE))
    val glass = "M1330 95C1390 85 1430 90 1470 80C1515 220 1515 420 1470 560C1430 550 1390 555 1330 545C1350 420 1350 220 1330 95Z"
    fill(glass, Color(0xFF7FD3FF))
    pen(glass, Ink, BODY_LINE, true)
    fill("M1375 480L1440 180L1465 190L1405 490Z", Color.White, 0.55f)
    part(Color(0xFFFFC94D), 1690f, 120f, 42f, 80f, 12f)
    part(Color(0xFFFFC94D), 1690f, 440f, 42f, 80f, 12f)
}

private const val ROOF_BOX = "M72 0H1147Q1177 0 1177 30V610Q1177 640 1147 640H72Q42 640 42 610V30Q42 0 72 0Z"

// ---- pictures of the design for the drone view, wrapped onto the 3D ambulance ----

class AmbWrap(val right: ImageBitmap, val left: ImageBitmap, val cabRight: ImageBitmap, val cabLeft: ImageBitmap, val roof: ImageBitmap)

private const val WRAP_SCALE = 0.35f

// A picture of the x0, y0, w, h part of the art. flip turns it around for the driver's side.
private fun picture(x0: Float, y0: Float, w: Float, h: Float, flip: Boolean, fn: DrawScope.() -> Unit): ImageBitmap {
    val iw = (w * WRAP_SCALE).toInt()
    val ih = (h * WRAP_SCALE).toInt()
    val img = ImageBitmap(iw, ih)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(img), Size(iw.toFloat(), ih.toFloat())) {
        withTransform({
            if (flip) scale(-1f, 1f, Offset(iw / 2f, 0f))
            scale(iw / w, ih / h, Offset.Zero)
            translate(-x0, -y0)
        }) { fn() }
    }
    return img
}

fun ambWrap(l: AmbLook): AmbWrap {
    fun side(flip: Boolean) = picture(42f, 58f, 1135f, 667f, flip) {
        drawRect(l.paint, Offset(0f, 0f), Size(1800f, 900f))
        l.design.side(this, l.second)
        // The emblem always reads the right way round, and is squeezed a little because the 3D box is taller
        withTransform({
            translate(582f, 358f)
            scale(if (flip) -1f else 1f, 0.84f, Offset.Zero)
        }) { emblem(l.emblem, l.tag) }
    }
    fun cab(flip: Boolean) = picture(1177f, 450f, 578f, 275f, flip) {
        drawRect(l.paint, Offset(0f, 0f), Size(1800f, 900f))
        l.design.side(this, l.second)
    }
    return AmbWrap(side(false), side(true), cab(false), cab(true), picture(42f, 0f, 1135f, 640f, false) {
        drawRect(l.paint, Offset(0f, 0f), Size(1800f, 900f))
        l.design.roof(this, l.second)
    })
}
