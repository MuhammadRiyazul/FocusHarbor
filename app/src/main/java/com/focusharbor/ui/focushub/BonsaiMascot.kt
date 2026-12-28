package com.focusharbor.ui.focushub

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// Bonsai mascots for the Lock Phone screen, ported from Lock-My-Phone-Bonsai-Realistic.html.
// Mascots have no eyes or mouth. Drawing uses a 160 x 160 design grid and a seeded generator.

internal data class BonsaiPalette(val dark: Color, val pal: List<Color>, val light: List<Color>)
internal data class BonsaiBranch(val pts: List<Offset>, val w0: Float, val w1: Float, val color: Color)
internal data class BonsaiPad(val x: Float, val y: Float, val r: Float)
internal data class BonsaiRock(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val color: Color, val alpha: Float)
internal data class BonsaiSpec(
    val id: String,
    val name: String,
    val seed: Long,
    val palette: BonsaiPalette,
    val branches: List<BonsaiBranch>,
    val pads: List<BonsaiPad>,
    val rocks: List<BonsaiRock>,
)

internal val BONSAI_MASCOTS: List<BonsaiSpec> = listOf(
    BonsaiSpec(
        id = "pine",
        name = "পাইন",
        seed = 11,
        palette = BonsaiPalette(
            dark = Color(0xFF1F3F2A),
            pal = listOf(Color(0xFF2E5A3A), Color(0xFF3A6E45), Color(0xFF264F33)),
            light = listOf(Color(0xFF6E9A6E)),
        ),
        branches = listOf(
            BonsaiBranch(listOf(Offset(80f, 126f), Offset(78f, 100f), Offset(84f, 80f), Offset(80f, 60f)), 7f, 2.5f, Color(0xFF4E3A2A)),
            BonsaiBranch(listOf(Offset(80f, 104f), Offset(64f, 98f), Offset(52f, 92f), Offset(44f, 86f)), 3f, 1f, Color(0xFF4E3A2A)),
            BonsaiBranch(listOf(Offset(82f, 86f), Offset(98f, 82f), Offset(110f, 76f), Offset(118f, 70f)), 3f, 1f, Color(0xFF4E3A2A)),
            BonsaiBranch(listOf(Offset(80f, 70f), Offset(70f, 62f), Offset(64f, 54f), Offset(60f, 46f)), 2.5f, 1f, Color(0xFF4E3A2A))
        ),
        pads = listOf(BonsaiPad(44f, 84f, 9f), BonsaiPad(56f, 92f, 9f), BonsaiPad(118f, 68f, 10f), BonsaiPad(108f, 78f, 9f), BonsaiPad(60f, 46f, 10f), BonsaiPad(68f, 58f, 9f), BonsaiPad(80f, 44f, 10f), BonsaiPad(80f, 30f, 8f)),
        rocks = listOf(),
    ),
    BonsaiSpec(
        id = "maple",
        name = "মেপল",
        seed = 12,
        palette = BonsaiPalette(
            dark = Color(0xFF7A3A1E),
            pal = listOf(Color(0xFFD9733C), Color(0xFFE88B4C), Color(0xFFC4522E)),
            light = listOf(Color(0xFFF2B872)),
        ),
        branches = listOf(
            BonsaiBranch(listOf(Offset(80f, 126f), Offset(72f, 104f), Offset(86f, 86f), Offset(78f, 66f)), 7f, 2.5f, Color(0xFF6B4A2E)),
            BonsaiBranch(listOf(Offset(76f, 96f), Offset(60f, 86f), Offset(50f, 78f), Offset(42f, 70f)), 3.5f, 1.2f, Color(0xFF6B4A2E)),
            BonsaiBranch(listOf(Offset(82f, 80f), Offset(98f, 70f), Offset(108f, 62f), Offset(116f, 56f)), 3.5f, 1.2f, Color(0xFF6B4A2E)),
            BonsaiBranch(listOf(Offset(78f, 66f), Offset(72f, 54f), Offset(70f, 44f), Offset(66f, 34f)), 2.5f, 1f, Color(0xFF6B4A2E))
        ),
        pads = listOf(BonsaiPad(42f, 68f, 14f), BonsaiPad(116f, 54f, 14f), BonsaiPad(66f, 32f, 14f), BonsaiPad(80f, 58f, 15f), BonsaiPad(60f, 82f, 11f), BonsaiPad(98f, 64f, 12f)),
        rocks = listOf(),
    ),
    BonsaiSpec(
        id = "cherry",
        name = "চেরি ফুল",
        seed = 13,
        palette = BonsaiPalette(
            dark = Color(0xFFB05A72),
            pal = listOf(Color(0xFFF9C3D2), Color(0xFFFBD5DF), Color(0xFFEE9AB2)),
            light = listOf(Color(0xFFFFF6F8)),
        ),
        branches = listOf(
            BonsaiBranch(listOf(Offset(80f, 126f), Offset(84f, 104f), Offset(74f, 86f), Offset(80f, 64f)), 7f, 2.5f, Color(0xFF4A3228)),
            BonsaiBranch(listOf(Offset(82f, 94f), Offset(98f, 88f), Offset(110f, 80f), Offset(118f, 74f)), 3f, 1f, Color(0xFF4A3228)),
            BonsaiBranch(listOf(Offset(78f, 76f), Offset(62f, 70f), Offset(52f, 64f), Offset(46f, 56f)), 3f, 1f, Color(0xFF4A3228))
        ),
        pads = listOf(BonsaiPad(46f, 54f, 13f), BonsaiPad(118f, 72f, 13f), BonsaiPad(80f, 52f, 16f), BonsaiPad(64f, 70f, 10f), BonsaiPad(96f, 82f, 11f), BonsaiPad(82f, 38f, 11f)),
        rocks = listOf(),
    ),
    BonsaiSpec(
        id = "juniper",
        name = "জুনিপার",
        seed = 14,
        palette = BonsaiPalette(
            dark = Color(0xFF2E5C5A),
            pal = listOf(Color(0xFF4C8C86), Color(0xFF5FA39B), Color(0xFF3A7470)),
            light = listOf(Color(0xFF9ED3C8)),
        ),
        branches = listOf(
            BonsaiBranch(listOf(Offset(80f, 126f), Offset(68f, 104f), Offset(76f, 84f), Offset(70f, 64f)), 9f, 3f, Color(0xFF5A4A3A)),
            BonsaiBranch(listOf(Offset(72f, 100f), Offset(88f, 94f), Offset(100f, 86f), Offset(108f, 78f)), 3f, 1f, Color(0xFF5A4A3A)),
            BonsaiBranch(listOf(Offset(70f, 80f), Offset(56f, 74f), Offset(46f, 70f), Offset(40f, 62f)), 2.5f, 1f, Color(0xFF5A4A3A))
        ),
        pads = listOf(BonsaiPad(40f, 60f, 11f), BonsaiPad(108f, 76f, 11f), BonsaiPad(70f, 62f, 14f), BonsaiPad(84f, 88f, 10f), BonsaiPad(52f, 76f, 10f), BonsaiPad(92f, 66f, 9f)),
        rocks = listOf(),
    ),
    BonsaiSpec(
        id = "leaning",
        name = "বাঁকা হেলান",
        seed = 15,
        palette = BonsaiPalette(
            dark = Color(0xFF2B5A33),
            pal = listOf(Color(0xFF4B8B4B), Color(0xFF60A25C), Color(0xFF3A7444)),
            light = listOf(Color(0xFFA2D090)),
        ),
        branches = listOf(
            BonsaiBranch(listOf(Offset(84f, 126f), Offset(70f, 112f), Offset(54f, 100f), Offset(40f, 90f)), 8f, 2.5f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(66f, 106f), Offset(60f, 90f), Offset(56f, 76f), Offset(52f, 66f)), 3.5f, 1.4f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(54f, 98f), Offset(40f, 96f), Offset(32f, 90f), Offset(26f, 84f)), 2.5f, 1f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(60f, 88f), Offset(72f, 76f), Offset(80f, 68f), Offset(88f, 60f)), 2.5f, 1f, Color(0xFF5A4030))
        ),
        pads = listOf(BonsaiPad(26f, 82f, 11f), BonsaiPad(52f, 64f, 14f), BonsaiPad(88f, 58f, 13f), BonsaiPad(40f, 94f, 10f), BonsaiPad(74f, 70f, 10f), BonsaiPad(60f, 44f, 9f)),
        rocks = listOf(),
    ),
    BonsaiSpec(
        id = "ginkgo",
        name = "সোনালি গিঙ্কো",
        seed = 16,
        palette = BonsaiPalette(
            dark = Color(0xFF8A6A1E),
            pal = listOf(Color(0xFFE0B040), Color(0xFFEDC459), Color(0xFFC99A2E)),
            light = listOf(Color(0xFFFBE38E)),
        ),
        branches = listOf(
            BonsaiBranch(listOf(Offset(80f, 126f), Offset(80f, 100f), Offset(78f, 78f), Offset(82f, 56f)), 7f, 2.5f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(80f, 92f), Offset(94f, 84f), Offset(104f, 76f), Offset(112f, 68f)), 3f, 1.2f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(80f, 80f), Offset(66f, 72f), Offset(56f, 64f), Offset(50f, 56f)), 3f, 1.2f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(82f, 58f), Offset(92f, 50f), Offset(98f, 44f), Offset(104f, 38f)), 2.5f, 1f, Color(0xFF5A4030))
        ),
        pads = listOf(BonsaiPad(50f, 54f, 14f), BonsaiPad(112f, 66f, 14f), BonsaiPad(104f, 36f, 13f), BonsaiPad(82f, 46f, 16f), BonsaiPad(84f, 28f, 11f), BonsaiPad(68f, 70f, 10f)),
        rocks = listOf(),
    ),
    BonsaiSpec(
        id = "rockgarden",
        name = "পাথর বাগান",
        seed = 17,
        palette = BonsaiPalette(
            dark = Color(0xFF2F5A3A),
            pal = listOf(Color(0xFF4F8A4F), Color(0xFF66A060)),
            light = listOf(Color(0xFFB0D89A)),
        ),
        branches = listOf(
            BonsaiBranch(listOf(Offset(78f, 122f), Offset(72f, 104f), Offset(80f, 86f), Offset(76f, 66f)), 7f, 2.5f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(74f, 96f), Offset(90f, 88f), Offset(100f, 80f), Offset(108f, 76f)), 3f, 1.2f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(76f, 84f), Offset(62f, 76f), Offset(54f, 70f), Offset(48f, 64f)), 2.5f, 1f, Color(0xFF5A4030))
        ),
        pads = listOf(BonsaiPad(48f, 62f, 12f), BonsaiPad(108f, 74f, 12f), BonsaiPad(76f, 58f, 15f), BonsaiPad(90f, 84f, 10f), BonsaiPad(64f, 78f, 9f)),
        rocks = listOf(BonsaiRock(90f, 121f, 22f, 7f, Color(0xFF7A746A), 1f), BonsaiRock(62f, 124f, 16f, 5f, Color(0xFF5E5850), 1f), BonsaiRock(86f, 118f, 8f, 2.5f, Color(0xFF97907F), 0.7f)),
    ),
    BonsaiSpec(
        id = "grove",
        name = "তিন কাণ্ড",
        seed = 18,
        palette = BonsaiPalette(
            dark = Color(0xFF24582E),
            pal = listOf(Color(0xFF3E8A3E), Color(0xFF56A24E), Color(0xFF2F6E36)),
            light = listOf(Color(0xFF8CCB74)),
        ),
        branches = listOf(
            BonsaiBranch(listOf(Offset(60f, 126f), Offset(56f, 104f), Offset(62f, 84f), Offset(58f, 66f)), 5f, 2f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(84f, 126f), Offset(80f, 100f), Offset(90f, 80f), Offset(86f, 54f)), 7f, 2.5f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(108f, 126f), Offset(112f, 106f), Offset(104f, 90f), Offset(108f, 74f)), 5f, 2f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(84f, 84f), Offset(96f, 76f), Offset(106f, 70f), Offset(112f, 62f)), 2.5f, 1f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(60f, 84f), Offset(48f, 78f), Offset(40f, 72f), Offset(36f, 64f)), 2.5f, 1f, Color(0xFF5A4030))
        ),
        pads = listOf(BonsaiPad(36f, 62f, 11f), BonsaiPad(112f, 60f, 11f), BonsaiPad(86f, 50f, 15f), BonsaiPad(58f, 64f, 12f), BonsaiPad(108f, 72f, 10f), BonsaiPad(70f, 40f, 10f)),
        rocks = listOf(),
    ),
    BonsaiSpec(
        id = "slim",
        name = "ঋজু",
        seed = 19,
        palette = BonsaiPalette(
            dark = Color(0xFF1F4A2C),
            pal = listOf(Color(0xFF2E6E3E), Color(0xFF3D8048)),
            light = listOf(Color(0xFF7DBB78)),
        ),
        branches = listOf(
            BonsaiBranch(listOf(Offset(80f, 126f), Offset(80f, 100f), Offset(80f, 70f), Offset(80f, 36f)), 5f, 1.5f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(80f, 96f), Offset(92f, 90f), Offset(100f, 86f), Offset(104f, 80f)), 2.5f, 1f, Color(0xFF5A4030)),
            BonsaiBranch(listOf(Offset(80f, 72f), Offset(68f, 66f), Offset(62f, 60f), Offset(58f, 54f)), 2.5f, 1f, Color(0xFF5A4030))
        ),
        pads = listOf(BonsaiPad(104f, 78f, 9f), BonsaiPad(58f, 52f, 9f), BonsaiPad(80f, 30f, 10f), BonsaiPad(84f, 60f, 12f), BonsaiPad(70f, 86f, 10f), BonsaiPad(92f, 48f, 10f)),
        rocks = listOf(),
    ),
    BonsaiSpec(
        id = "snow",
        name = "তুষার",
        seed = 20,
        palette = BonsaiPalette(
            dark = Color(0xFF4A5A56),
            pal = listOf(Color(0xFF5E7A6A), Color(0xFF6F8C7A), Color(0xFF4C6A5C)),
            light = listOf(Color(0xFFF4F8F6)),
        ),
        branches = listOf(
            BonsaiBranch(listOf(Offset(80f, 126f), Offset(76f, 104f), Offset(84f, 84f), Offset(80f, 62f)), 7f, 2.5f, Color(0xFF4A3A2E)),
            BonsaiBranch(listOf(Offset(78f, 96f), Offset(62f, 90f), Offset(52f, 84f), Offset(46f, 76f)), 3f, 1.2f, Color(0xFF4A3A2E)),
            BonsaiBranch(listOf(Offset(84f, 80f), Offset(100f, 74f), Offset(108f, 68f), Offset(114f, 60f)), 3f, 1.2f, Color(0xFF4A3A2E))
        ),
        pads = listOf(BonsaiPad(46f, 74f, 13f), BonsaiPad(114f, 58f, 13f), BonsaiPad(80f, 52f, 16f), BonsaiPad(64f, 84f, 11f), BonsaiPad(98f, 78f, 11f)),
        rocks = listOf(),
    ),
)

private const val BONSAI_GRID = 160f

// Same generator as the HTML preview (Park-Miller LCG), so each mascot keeps its exact leaf layout.
private class BonsaiRandom(seed: Long) {
    private var state: Long = seed

    fun next(): Double {
        state = (state * 16807L) % 2147483647L
        return state.toDouble() / 2147483647.0
    }
}

private data class BonsaiCurvePoint(val x: Double, val y: Double, val t: Double)

private fun bonsaiCurve(p: List<Offset>, segments: Int = 14): List<BonsaiCurvePoint> {
    val p0 = p[0]
    val p1 = p[1]
    val p2 = p[2]
    val p3 = p[3]
    return (0..segments).map { i ->
        val t = i.toDouble() / segments
        val u = 1.0 - t
        BonsaiCurvePoint(
            x = u * u * u * p0.x + 3.0 * u * u * t * p1.x + 3.0 * u * t * t * p2.x + t * t * t * p3.x,
            y = u * u * u * p0.y + 3.0 * u * u * t * p1.y + 3.0 * u * t * t * p2.y + t * t * t * p3.y,
            t = t,
        )
    }
}

private fun bonsaiNormals(s: List<BonsaiCurvePoint>): List<Pair<Double, Double>> = s.indices.map { i ->
    val a = s[maxOf(0, i - 1)]
    val b = s[minOf(s.size - 1, i + 1)]
    val dx = b.x - a.x
    val dy = b.y - a.y
    val raw = hypot(dx, dy)
    val len = if (raw == 0.0) 1.0 else raw
    Pair(-dy / len, dx / len)
}

// All drawing below runs inside scale(k), so coordinates and stroke widths use the 160 x 160 grid.
private fun DrawScope.gridEllipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, alpha: Float = 1f) {
    drawOval(
        color = color,
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f),
        alpha = alpha,
    )
}

private fun DrawScope.gridRotatedEllipse(
    cx: Double,
    cy: Double,
    rx: Double,
    ry: Double,
    degrees: Double,
    color: Color,
    alpha: Float = 1f,
) {
    rotate(degrees = degrees.toFloat(), pivot = Offset(cx.toFloat(), cy.toFloat())) {
        drawOval(
            color = color,
            topLeft = Offset((cx - rx).toFloat(), (cy - ry).toFloat()),
            size = Size((rx * 2.0).toFloat(), (ry * 2.0).toFloat()),
            alpha = alpha,
        )
    }
}

private fun DrawScope.drawBonsaiPot() {
    gridEllipse(80f, 155f, 44f, 5f, Color.Black, alpha = 0.3f)
    drawPath(
        Path().apply {
            moveTo(46f, 128f)
            quadraticBezierTo(42f, 146f, 56f, 154f)
            lineTo(104f, 154f)
            quadraticBezierTo(118f, 146f, 114f, 128f)
            close()
        },
        Color(0xFFA4562F),
    )
    drawPath(
        Path().apply {
            moveTo(46f, 128f)
            quadraticBezierTo(42f, 146f, 56f, 154f)
            lineTo(68f, 154f)
            quadraticBezierTo(54f, 146f, 56f, 128f)
            close()
        },
        Color(0xFFCC7F4F).copy(alpha = 0.6f),
    )
    drawPath(
        Path().apply {
            moveTo(114f, 128f)
            quadraticBezierTo(118f, 146f, 104f, 154f)
            lineTo(94f, 154f)
            quadraticBezierTo(106f, 146f, 108f, 128f)
            close()
        },
        Color(0xFF7E3F22).copy(alpha = 0.6f),
    )
    drawPath(
        Path().apply {
            moveTo(50f, 140f)
            quadraticBezierTo(80f, 150f, 110f, 140f)
        },
        Color(0xFF8E4A26).copy(alpha = 0.5f),
        style = Stroke(width = 1.2f),
    )
    gridEllipse(80f, 128f, 36f, 6f, Color(0xFFC47A4C))
    gridEllipse(80f, 128.5f, 31f, 4f, Color(0xFF8E4A26))
    gridEllipse(80f, 126f, 32f, 4.5f, Color(0xFF3E2A1C))
    drawCircle(Color(0xFF6B5440), radius = 1.2f, center = Offset(66f, 125f))
    drawCircle(Color(0xFF6B5440), radius = 1.4f, center = Offset(92f, 127f))
    drawCircle(Color(0xFF6B5440), radius = 1f, center = Offset(78f, 128f))
    drawCircle(Color(0xFF5E8F3A), radius = 1.6f, center = Offset(60f, 126f))
    drawCircle(Color(0xFF5E8F3A), radius = 1.2f, center = Offset(98f, 124f))
    drawCircle(Color(0xFF6FA048), radius = 1f, center = Offset(84f, 123f))
}

private fun DrawScope.drawBonsaiBranch(branch: BonsaiBranch) {
    val curve = bonsaiCurve(branch.pts)
    val normals = bonsaiNormals(curve)
    val left = ArrayList<Offset>(curve.size)
    val right = ArrayList<Offset>(curve.size)
    val lineL = ArrayList<Offset>(curve.size)
    val lineD = ArrayList<Offset>(curve.size)
    curve.forEachIndexed { i, pt ->
        val w = (branch.w0 + (branch.w1 - branch.w0) * pt.t) / 2.0
        val nx = normals[i].first
        val ny = normals[i].second
        left.add(Offset((pt.x + nx * w).toFloat(), (pt.y + ny * w).toFloat()))
        right.add(Offset((pt.x - nx * w).toFloat(), (pt.y - ny * w).toFloat()))
        lineL.add(Offset((pt.x + nx * w * 0.45).toFloat(), (pt.y + ny * w * 0.45).toFloat()))
        lineD.add(Offset((pt.x - nx * w * 0.35).toFloat(), (pt.y - ny * w * 0.35).toFloat()))
    }
    val body = Path().apply {
        moveTo(left[0].x, left[0].y)
        for (i in 1 until left.size) lineTo(left[i].x, left[i].y)
        for (i in right.indices.reversed()) lineTo(right[i].x, right[i].y)
        close()
    }
    drawPath(body, branch.color)
    drawBonsaiLine(lineL, Color(0xFFA88862).copy(alpha = 0.55f), maxOf(0.6f, branch.w0 * 0.14f))
    drawBonsaiLine(lineD, Color(0xFF2E1F14).copy(alpha = 0.45f), maxOf(0.6f, branch.w0 * 0.12f))
}

private fun DrawScope.drawBonsaiLine(points: List<Offset>, color: Color, width: Float) {
    if (points.isEmpty()) return
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
    }
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round))
}

private fun DrawScope.drawBonsaiLeafPad(pad: BonsaiPad, palette: BonsaiPalette, seed: Long) {
    val rng = BonsaiRandom(seed)
    val x = pad.x.toDouble()
    val y = pad.y.toDouble()
    val r = pad.r.toDouble()
    gridEllipse((x + r * 0.06).toFloat(), (y + r * 0.42).toFloat(), (r * 0.98).toFloat(), (r * 0.55).toFloat(), palette.dark)
    val count = floor(18.0 + r * 2.4 + 0.5).toInt()
    val pal = palette.pal
    for (i in 0 until count) {
        val a = rng.next() * Math.PI * 2.0
        val d = sqrt(rng.next())
        val px = x + cos(a) * r * 0.95 * d
        val py = y + sin(a) * r * 0.72 * d
        val depth = (py - (y - r * 0.72)) / (r * 1.44)
        val ci = min(pal.size - 1, max(0, floor((1.0 - depth) * pal.size + (rng.next() - 0.5)).toInt()))
        val s = r * (0.11 + rng.next() * 0.13)
        val rot = rng.next() * 180.0
        gridRotatedEllipse(px, py, s, s * 0.52, rot, pal[ci])
    }
    val tips = floor(count / 5.0 + 0.5).toInt()
    for (i in 0 until tips) {
        val a = -0.9 + rng.next() * 1.6
        val d = 0.35 + rng.next() * 0.55
        val px = x + cos(a) * r * 0.8 * d
        val py = y - r * 0.3 + sin(a) * r * 0.5 * d
        val s = r * (0.07 + rng.next() * 0.06)
        val rot = rng.next() * 180.0
        gridRotatedEllipse(px, py, s, s * 0.5, rot, palette.light[0], alpha = 0.9f)
    }
}

private fun DrawScope.drawBonsai(spec: BonsaiSpec) {
    val k = size.minDimension / BONSAI_GRID
    scale(k, pivot = Offset.Zero) {
        drawBonsaiPot()
        for (rock in spec.rocks) {
            gridEllipse(rock.cx, rock.cy, rock.rx, rock.ry, rock.color, alpha = rock.alpha)
        }
        for (branch in spec.branches) {
            drawBonsaiBranch(branch)
        }
        spec.pads.forEachIndexed { i, pad ->
            drawBonsaiLeafPad(pad, spec.palette, spec.seed * 31L + i * 17L)
        }
    }
}

@Composable
internal fun BonsaiMascot(id: String, sizeDp: Dp, modifier: Modifier = Modifier) {
    val spec = BONSAI_MASCOTS.firstOrNull { it.id == id } ?: BONSAI_MASCOTS.first()
    Canvas(modifier = modifier.size(sizeDp)) {
        drawBonsai(spec)
    }
}
