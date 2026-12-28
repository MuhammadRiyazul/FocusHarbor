package com.focusharbor.ui.clock

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.R
import kotlin.random.Random

/** Values shown by a design face. Hours/minutes are two-digit strings (clock: HH:MM; timer and stopwatch: MM:SS). */
internal data class DesignClockData(
    val isClock: Boolean,
    val hh: String,
    val mm: String,
    val label: String,
    val sub: String,
    val fraction: Float,
    val analogHour: Int,
    val analogMinute: Int,
    val analogSecond: Float,
    val running: Boolean,
)

internal val CLOCK_DESIGN_STYLES: List<String> = listOf(
    "design01", "design02", "design03", "design04", "design05",
    "design06", "design07", "design08", "design09", "design10",
    "design11", "design12", "design13", "design14", "design15",
)

internal fun isDesignStyle(style: String): Boolean = style in CLOCK_DESIGN_STYLES

internal fun designLabelResource(style: String): Int? = when (style) {
    "design01" -> R.string.clock_design_01
    "design02" -> R.string.clock_design_02
    "design03" -> R.string.clock_design_03
    "design04" -> R.string.clock_design_04
    "design05" -> R.string.clock_design_05
    "design06" -> R.string.clock_design_06
    "design07" -> R.string.clock_design_07
    "design08" -> R.string.clock_design_08
    "design09" -> R.string.clock_design_09
    "design10" -> R.string.clock_design_10
    "design11" -> R.string.clock_design_11
    "design12" -> R.string.clock_design_12
    "design13" -> R.string.clock_design_13
    "design14" -> R.string.clock_design_14
    "design15" -> R.string.clock_design_15
    else -> null
}

/**
 * Digit sizes for one face. Landscape and single-line designs use [fs] (side by side).
 * Portrait stacked designs use [stackFs]: hour above minute, colon hidden, as in the HTML preview.
 */
private class FaceMetrics(val fs: Dp, val stackFs: Dp, val stacked: Boolean) {
    fun stackable(): Dp = if (stacked) stackFs else fs
}

/** Smaller of two Dp values (plain comparison, avoids generic minOf on inline Dp). */
private fun smallerDp(a: Dp, b: Dp): Dp = if (a < b) a else b

/** Digit sizes for a face, from the real box size. Landscape uses height as well as width. */
private fun faceMetrics(isLandscape: Boolean, boxWidth: Dp, boxHeight: Dp): FaceMetrics = FaceMetrics(
    fs = if (isLandscape) {
        smallerDp(boxWidth * 0.30f, boxHeight * 0.52f)
    } else {
        smallerDp(boxWidth * 0.30f, boxHeight * 0.50f)
    },
    stackFs = smallerDp(boxWidth * 0.72f, boxHeight * 0.30f),
    stacked = !isLandscape,
)

/**
 * Background for the whole clock screen. The design color covers the full screen, so the controls area
 * in landscape matches the face instead of showing a rectangle.
 */
internal fun designScreenBrush(style: String, fallback: Color): Brush =
    if (isDesignStyle(style)) designBackground(style) else SolidColor(fallback)

@Composable
internal fun DesignClockFace(
    style: String,
    data: DesignClockData,
    modifier: Modifier,
    isLandscape: Boolean,
) {
    // The screen paints the background (see designScreenBrush). Layout follows the real orientation,
    // not the size of this box, which is narrower in landscape because of the controls' column.
    // The box size is measured with onSizeChanged; nothing is drawn until the first measurement.
    val density = LocalDensity.current
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it },
        contentAlignment = Alignment.Center,
    ) {
        if (boxSize.width > 0 && boxSize.height > 0) {
            val boxWidth: Dp = with(density) { boxSize.width.toDp() }
            val boxHeight: Dp = with(density) { boxSize.height.toDp() }
            val metrics = faceMetrics(isLandscape, boxWidth, boxHeight)
            DesignFaceContent(style, data, metrics)
        }
    }
}

@Composable
private fun DesignFaceContent(style: String, data: DesignClockData, metrics: FaceMetrics) {
    when (style) {
        "design02" -> LedDesign(data, metrics)
        "design03" -> TerminalDesign(data, metrics)
        "design04" -> PastelDesign(data, metrics)
        "design05" -> CalendarDesign(data, metrics)
        "design06" -> TimelineDesign(data, metrics)
        "design07" -> OrigamiDesign(data, metrics)
        "design08" -> WoodDeskDesign(data, metrics)
        "design09" -> ScoreboardDesign(data, metrics)
        "design10" -> BrushedMetalDesign(data, metrics)
        "design11" -> LanternDesign(data, metrics)
        "design12" -> EditorialDesign(data, metrics)
        "design13" -> RailwayDesign(data, metrics)
        "design14" -> StarryDesign(data, metrics)
        "design15" -> TerracottaDesign(data, metrics)
        else -> AnalogDesign(data, metrics)
    }
}

private fun designBackground(style: String): Brush = when (style) {
    "design01" -> SolidColor(Color(0xFFF4F1EC))
    "design02" -> SolidColor(Color(0xFF050A07))
    "design03" -> SolidColor(Color(0xFF060A06))
    "design04" -> SolidColor(Color(0xFFFFF8F0))
    "design05" -> SolidColor(Color(0xFFE9E4DA))
    "design06" -> Brush.verticalGradient(0f to Color(0xFF1E2A44), 1f to Color(0xFF0B1020))
    "design07" -> Brush.linearGradient(0f to Color(0xFFE07A5F), 1f to Color(0xFFB5543C))
    "design08" -> Brush.radialGradient(listOf(Color(0xFFC9936B), Color(0xFF8F5B41)))
    "design09" -> SolidColor(Color(0xFF0C0A05))
    "design10" -> Brush.linearGradient(0f to Color(0xFF3A3F47), 1f to Color(0xFF1E2228))
    "design11" -> Brush.radialGradient(listOf(Color(0xFF7A3B12), Color(0xFF2A1205)))
    "design12" -> SolidColor(Color(0xFFF7F3EA))
    "design13" -> SolidColor(Color(0xFF0F3B2E))
    "design14" -> SolidColor(Color(0xFF05071A))
    "design15" -> SolidColor(Color(0xFFC86B4A))
    else -> SolidColor(Color(0xFFF4F1EC))
}

/** Two digit groups in one font. Side by side with a colon, or stacked (hour above minute) in portrait. */
@Composable
private fun DigitPair(
    data: DesignClockData,
    digit: Dp,
    color: Color,
    family: FontFamily = FontFamily.Monospace,
    weight: FontWeight = FontWeight.Bold,
    shadow: Shadow? = null,
    colonColor: Color = color,
    stacked: Boolean = false,
) {
    val textStyle = TextStyle(shadow = shadow)
    if (stacked) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(digit * 0.06f),
        ) {
            Text(
                text = data.hh,
                fontSize = digit.value.sp,
                fontFamily = family,
                fontWeight = weight,
                color = color,
                maxLines = 1,
                softWrap = false,
                style = textStyle,
            )
            Text(
                text = data.mm,
                fontSize = digit.value.sp,
                fontFamily = family,
                fontWeight = weight,
                color = color,
                maxLines = 1,
                softWrap = false,
                style = textStyle,
            )
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = data.hh,
                fontSize = digit.value.sp,
                fontFamily = family,
                fontWeight = weight,
                color = color,
                maxLines = 1,
                softWrap = false,
                style = textStyle,
            )
            Text(
                text = ":",
                fontSize = digit.value.sp,
                fontFamily = family,
                fontWeight = weight,
                color = colonColor,
                maxLines = 1,
                softWrap = false,
                style = textStyle,
            )
            Text(
                text = data.mm,
                fontSize = digit.value.sp,
                fontFamily = family,
                fontWeight = weight,
                color = color,
                maxLines = 1,
                softWrap = false,
                style = textStyle,
            )
        }
    }
}

/** Each digit in its own tile. Tiles for hours use palette index 0,1 and minutes use 2,3. Stacked in portrait. */
@Composable
private fun TileTime(
    data: DesignClockData,
    gap: Dp,
    colon: @Composable () -> Unit,
    stacked: Boolean = false,
    tile: @Composable (Char, Int) -> Unit,
) {
    if (stacked) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                data.hh.forEachIndexed { index, ch -> tile(ch, index) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                data.mm.forEachIndexed { index, ch -> tile(ch, index + 2) }
            }
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                data.hh.forEachIndexed { index, ch -> tile(ch, index) }
            }
            Spacer(modifier = Modifier.width(gap * 2f))
            colon()
            Spacer(modifier = Modifier.width(gap * 2f))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                data.mm.forEachIndexed { index, ch -> tile(ch, index + 2) }
            }
        }
    }
}

@Composable
private fun GlyphTile(
    ch: Char,
    width: Dp,
    height: Dp,
    radius: Dp,
    bg: Brush,
    ink: Color,
    fontSize: TextUnit,
    family: FontFamily,
    weight: FontWeight,
    borderColor: Color? = null,
    borderWidth: Dp = 0.dp,
    shadow: Shadow? = null,
) {
    val base = Modifier
        .size(width, height)
        .clip(RoundedCornerShape(radius))
        .background(bg)
    val framed = if (borderColor != null) {
        base.border(borderWidth, borderColor, RoundedCornerShape(radius))
    } else {
        base
    }
    Box(modifier = framed, contentAlignment = Alignment.Center) {
        Text(
            text = ch.toString(),
            fontSize = fontSize,
            fontFamily = family,
            fontWeight = weight,
            color = ink,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(shadow = shadow),
        )
    }
}

@Composable
private fun AnalogDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.fs
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        AnalogDial(
            size = fs * 1.5f,
            hour = data.analogHour,
            minute = data.analogMinute,
            second = data.analogSecond,
            showSecondHand = true,
        )
        Spacer(modifier = Modifier.height(fs * 0.12f))
        Text(
            text = data.hh + ":" + data.mm,
            fontSize = (fs.value * 0.22f).sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF222222),
        )
    }
}

@Composable
private fun LedDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.stackable()
    val led = Color(0xFF39FF88)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val step = 7.dp.toPx()
        var y = step / 2f
        while (y < size.height) {
            var x = step / 2f
            while (x < size.width) {
                drawCircle(color = led.copy(alpha = 0.12f), radius = 1.2.dp.toPx(), center = Offset(x, y))
                x += step
            }
            y += step
        }
    }
    DigitPair(
        data = data,
        stacked = metrics.stacked,
        digit = fs * 0.92f,
        color = led,
        weight = FontWeight.Bold,
        shadow = Shadow(color = led, blurRadius = 24f),
    )
}

@Composable
private fun TerminalDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.fs
    val green = Color(0xFF7CFF7C)
    val transition = rememberInfiniteTransition(label = "terminal")
    val blink by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes<Float> {
                durationMillis = 1000
                1f at 0
                1f at 499
                0f at 500
                0f at 999
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "blink",
    )
    val termSize = (fs.value * 0.45f).sp
    Column(horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "> " + data.hh,
                fontSize = termSize,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = green,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = ":",
                fontSize = termSize,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = green.copy(alpha = blink),
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = data.mm,
                fontSize = termSize,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = green,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = "_",
                fontSize = termSize,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = green.copy(alpha = blink),
                maxLines = 1,
                softWrap = false,
            )
        }
        Text(
            text = data.label.lowercase() + " --" + (if (data.running) "running" else "idle"),
            fontSize = (fs.value * 0.14f).sp,
            fontFamily = FontFamily.Monospace,
            color = green.copy(alpha = 0.6f),
        )
    }
}

@Composable
private fun PastelDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.stackable()
    val palette = listOf(
        Color(0xFFFFD6E0),
        Color(0xFFFFE8B0),
        Color(0xFFC8F0D8),
        Color(0xFFCFE3FF),
    )
    val ink = Color(0xFF3D3D5C)
    TileTime(
        data = data,
        stacked = metrics.stacked,
        gap = fs * 0.06f,
        colon = {
            Text(text = ":", fontSize = (fs.value * 0.7f).sp, fontWeight = FontWeight.Bold, color = ink)
        },
    ) { ch, index ->
        GlyphTile(
            ch = ch,
            width = fs * 0.62f,
            height = fs * 0.9f,
            radius = fs * 0.2f,
            bg = SolidColor(palette[index % palette.size]),
            ink = ink,
            fontSize = (fs.value * 0.7f).sp,
            family = FontFamily.Default,
            weight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CalendarDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.fs
    Column(
        modifier = Modifier
            .width(fs * 3f)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(fs * 0.1f))
        Row(horizontalArrangement = Arrangement.spacedBy(fs * 0.2f)) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(8.dp, 14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF8A8A8A)),
                )
            }
        }
        Spacer(modifier = Modifier.height(fs * 0.06f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFE0523F))
                .padding(vertical = fs * 0.04f),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = data.label.uppercase(),
                fontSize = (fs.value * 0.14f).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                color = Color.White,
                maxLines = 1,
            )
        }
        Text(
            text = data.hh + ":" + data.mm,
            modifier = Modifier.padding(top = fs * 0.04f),
            fontSize = (fs.value * 0.42f).sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF2B2B2B),
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = data.sub,
            modifier = Modifier.padding(top = fs * 0.02f, bottom = fs * 0.14f),
            fontSize = (fs.value * 0.11f).sp,
            color = Color(0xFF777777),
            maxLines = 1,
        )
    }
}

@Composable
private fun TimelineDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.fs
    val ink = Color(0xFFF5F7FF)
    val frac = data.fraction.coerceIn(0f, 1f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        DigitPair(data = data, stacked = false, digit = fs * 0.6f, color = ink, weight = FontWeight.Light)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .padding(top = fs * 0.1f)
                .height(8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.15f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(frac)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF7FD1FF), Color(0xFFFFD27F)))),
            )
        }
        if (data.isClock) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("00", "06", "12", "18", "24").forEach { tick ->
                    Text(text = tick, fontSize = 10.sp, color = ink.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
private fun OrigamiDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.stackable()
    val ink = Color(0xFFFFF4E6)
    val fold = Brush.linearGradient(
        0f to Color(0xFFF59C7E),
        0.5f to Color(0xFFF59C7E),
        0.5f to Color(0xFFD96B4D),
        1f to Color(0xFFD96B4D),
    )
    TileTime(
        data = data,
        stacked = metrics.stacked,
        gap = fs * 0.06f,
        colon = {
            Text(text = ":", fontSize = (fs.value * 0.92f).sp, fontWeight = FontWeight.Bold, color = ink)
        },
    ) { ch, _ ->
        GlyphTile(
            ch = ch,
            width = fs * 0.62f,
            height = fs * 1.05f,
            radius = fs * 0.1f,
            bg = fold,
            ink = ink,
            fontSize = (fs.value * 0.92f).sp,
            family = FontFamily.Default,
            weight = FontWeight.Bold,
        )
    }
}

@Composable
private fun WoodDeskDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.fs
    Column(
        modifier = Modifier
            .graphicsLayer { rotationZ = -2f }
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFFFBF6EC))
            .padding(horizontal = fs * 0.2f, vertical = fs * 0.1f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(70.dp, 18.dp)
                .background(Color(0xB3FFF0C8)),
        )
        DigitPair(
            data = data,
            stacked = false,
            digit = fs * 0.62f,
            color = Color(0xFF3B2A1E),
            family = FontFamily.Serif,
            weight = FontWeight.SemiBold,
        )
        Text(
            text = data.sub,
            modifier = Modifier.padding(top = fs * 0.04f),
            fontFamily = FontFamily.Serif,
            fontStyle = FontStyle.Italic,
            fontSize = (fs.value * 0.12f).sp,
            color = Color(0xFF6B4B35),
            maxLines = 1,
        )
    }
}

@Composable
private fun ScoreboardDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.stackable()
    val amber = Color(0xFFFFB000)
    val glow = Shadow(color = amber, blurRadius = 10f)
    TileTime(
        data = data,
        stacked = metrics.stacked,
        gap = fs * 0.06f,
        colon = {
            Text(
                text = ":",
                fontSize = (fs.value * 0.8f).sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = amber,
                style = TextStyle(shadow = glow),
            )
        },
    ) { ch, _ ->
        GlyphTile(
            ch = ch,
            width = fs * 0.62f,
            height = fs * 1.0f,
            radius = 6.dp,
            bg = SolidColor(Color(0xFF1A1200)),
            ink = amber,
            fontSize = (fs.value * 0.8f).sp,
            family = FontFamily.Monospace,
            weight = FontWeight.Bold,
            borderColor = Color(0xFF3A2A00),
            borderWidth = 3.dp,
            shadow = glow,
        )
    }
}

@Composable
private fun BrushedMetalDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.stackable()
    val plate = Brush.verticalGradient(
        0f to Color(0xFFE4E8EE),
        0.48f to Color(0xFFA9B0BA),
        0.52f to Color(0xFFC9CED6),
        1f to Color(0xFFF2F4F7),
    )
    val ink = Color(0xFF2B2F36)
    TileTime(
        data = data,
        stacked = metrics.stacked,
        gap = fs * 0.06f,
        colon = {
            Text(text = ":", fontSize = (fs.value * 0.9f).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFE8ECF2))
        },
    ) { ch, _ ->
        GlyphTile(
            ch = ch,
            width = fs * 0.62f,
            height = fs * 1.05f,
            radius = fs * 0.1f,
            bg = plate,
            ink = ink,
            fontSize = (fs.value * 0.9f).sp,
            family = FontFamily.Default,
            weight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun LanternDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.stackable()
    DigitPair(
        data = data,
        stacked = metrics.stacked,
        digit = fs * 0.9f,
        color = Color(0xFFFFD08A),
        weight = FontWeight.Light,
        shadow = Shadow(color = Color(0xCCFFBE64), blurRadius = 28f),
        colonColor = Color(0xFFFFBE64),
    )
}

@Composable
private fun EditorialDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.stackable()
    val ink = Color(0xFF111111)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = data.label + " · " + data.sub,
            fontFamily = FontFamily.Serif,
            fontStyle = FontStyle.Italic,
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            color = Color(0xFF555555),
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .padding(vertical = 4.dp)
                .height(2.dp)
                .background(ink),
        )
        DigitPair(
            data = data,
        stacked = metrics.stacked,
            digit = fs * 0.9f,
            color = ink,
            family = FontFamily.Serif,
            weight = FontWeight.Bold,
            colonColor = Color(0xFFC0392B),
        )
    }
}

@Composable
private fun RailwayDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.stackable()
    val cream = Color(0xFFF4EBD0)
    val yellow = Color(0xFFF4C542)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = data.label.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 4.sp,
            color = yellow,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(fs * 0.1f))
        TileTime(
            data = data,
        stacked = metrics.stacked,
            gap = fs * 0.06f,
            colon = {
                Text(
                    text = ":",
                    fontSize = (fs.value * 0.72f).sp,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    color = cream,
                )
            },
        ) { ch, _ ->
            GlyphTile(
                ch = ch,
                width = fs * 0.6f,
                height = fs * 0.9f,
                radius = 3.dp,
                bg = SolidColor(Color(0xFF0A2A20)),
                ink = cream,
                fontSize = (fs.value * 0.72f).sp,
                family = FontFamily.SansSerif,
                weight = FontWeight.Bold,
                borderColor = Color(0xFF2E6B56),
                borderWidth = 2.dp,
            )
        }
    }
}

@Composable
private fun StarryDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.stackable()
    val stars: List<Triple<Float, Float, Float>> = remember {
        val rnd = Random(42)
        List(60) { Triple(rnd.nextFloat(), rnd.nextFloat(), 0.6f + rnd.nextFloat() * 1.4f) }
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        stars.forEach { star ->
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = star.third.dp.toPx(),
                center = Offset(star.first * size.width, star.second * size.height),
            )
        }
    }
    DigitPair(
        data = data,
        stacked = metrics.stacked,
        digit = fs * 0.9f,
        color = Color(0xFFDDE6FF),
        weight = FontWeight.ExtraLight,
        shadow = Shadow(color = Color(0xB3B4C8FF), blurRadius = 20f),
    )
}

/** A clay tile pressed into the surface: dark inset shadow top-left, soft light inset bottom-right. */
@Composable
private fun ClayTile(ch: Char, width: Dp, height: Dp, radius: Dp, fontSize: TextUnit) {
    val ink = Color(0xFFF7D9C4)
    val shadowInk = Color(0xFF6E2E18)
    val light = Color(0xFFFFC8A0)
    Box(
        modifier = Modifier
            .size(width, height)
            .clip(RoundedCornerShape(radius))
            .background(Color(0xFFB85A3A))
            .drawWithContent {
                val w = size.width
                val h = size.height
                // Inset shadow along the top and left edges.
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(shadowInk.copy(alpha = 0.42f), Color.Transparent),
                        startY = 0f,
                        endY = h * 0.30f,
                    ),
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(shadowInk.copy(alpha = 0.30f), Color.Transparent),
                        startX = 0f,
                        endX = w * 0.24f,
                    ),
                )
                // Soft light along the bottom and right edges.
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, light.copy(alpha = 0.34f)),
                        startY = h * 0.84f,
                        endY = h,
                    ),
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, light.copy(alpha = 0.26f)),
                        startX = w * 0.90f,
                        endX = w,
                    ),
                )
                drawContent()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = ch.toString(),
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            color = ink,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(shadow = Shadow(color = Color(0x59000000), offset = Offset(1f, 1f), blurRadius = 0f)),
        )
    }
}

@Composable
private fun TerracottaDesign(data: DesignClockData, metrics: FaceMetrics) {
    val fs = metrics.stackable()
    val ink = Color(0xFFF7D9C4)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        TileTime(
            data = data,
            gap = fs * 0.10f,
            colon = {
                Text(
                    text = ":",
                    fontSize = (fs.value * 0.8f).sp,
                    fontWeight = FontWeight.Normal,
                    color = ink.copy(alpha = 0.5f),
                )
            },
            stacked = metrics.stacked,
        ) { ch, _ ->
            ClayTile(
                ch = ch,
                width = fs * 0.6f,
                height = fs * 0.95f,
                radius = fs * 0.14f,
                fontSize = (fs.value * 0.82f).sp,
            )
        }
        Spacer(modifier = Modifier.height(fs * 0.12f))
        Text(
            text = data.label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = ink.copy(alpha = 0.9f),
            maxLines = 1,
        )
    }
}
