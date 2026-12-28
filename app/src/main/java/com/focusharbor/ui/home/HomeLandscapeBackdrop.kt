package com.focusharbor.ui.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.focusharbor.ui.theme.FocusHarborColors

/** Subtle, theme-aware vector hills and trees used behind the lower part of Home. */
internal fun DrawScope.drawHomeLandscapeBackdrop(colors: FocusHarborColors) {
    val canvasWidth = size.width
    val canvasHeight = size.height
    if (canvasWidth <= 0f || canvasHeight <= 0f) return

    val landscapeHeight = 150.dp.toPx().coerceAtMost(canvasHeight)
    val landscapeTop = canvasHeight - landscapeHeight
    fun y(fraction: Float): Float = landscapeTop + landscapeHeight * fraction

    val distantHill = Path().apply {
        moveTo(0f, y(0.34f))
        cubicTo(canvasWidth * 0.17f, y(0.10f), canvasWidth * 0.34f, y(0.41f), canvasWidth * 0.52f, y(0.34f))
        cubicTo(canvasWidth * 0.72f, y(0.19f), canvasWidth * 0.86f, y(0.27f), canvasWidth, y(0.22f))
        lineTo(canvasWidth, canvasHeight)
        lineTo(0f, canvasHeight)
        close()
    }
    drawPath(distantHill, colors.hill1)

    val middleHill = Path().apply {
        moveTo(0f, y(0.51f))
        cubicTo(canvasWidth * 0.18f, y(0.34f), canvasWidth * 0.34f, y(0.57f), canvasWidth * 0.53f, y(0.52f))
        cubicTo(canvasWidth * 0.73f, y(0.46f), canvasWidth * 0.83f, y(0.35f), canvasWidth, y(0.46f))
        lineTo(canvasWidth, canvasHeight)
        lineTo(0f, canvasHeight)
        close()
    }
    drawPath(middleHill, colors.hill2)

    val foregroundHill = Path().apply {
        moveTo(0f, y(0.72f))
        cubicTo(canvasWidth * 0.20f, y(0.56f), canvasWidth * 0.39f, y(0.72f), canvasWidth * 0.57f, y(0.72f))
        cubicTo(canvasWidth * 0.76f, y(0.77f), canvasWidth * 0.87f, y(0.58f), canvasWidth, y(0.67f))
        lineTo(canvasWidth, canvasHeight)
        lineTo(0f, canvasHeight)
        close()
    }
    drawPath(foregroundHill, colors.hill3)

    val treeColor = colors.tree.copy(alpha = colors.tree.alpha * 0.82f)
    drawPineTree(canvasWidth * 0.17f, y(0.60f), landscapeHeight * 0.22f, treeColor)
    drawPineTree(canvasWidth * 0.28f, y(0.69f), landscapeHeight * 0.15f, treeColor)
    drawPineTree(canvasWidth * 0.76f, y(0.63f), landscapeHeight * 0.19f, treeColor)
    drawPineTree(canvasWidth * 0.89f, y(0.69f), landscapeHeight * 0.14f, treeColor)
}

private fun DrawScope.drawPineTree(centerX: Float, baseY: Float, treeHeight: Float, color: Color) {
    val crown = Path().apply {
        moveTo(centerX, baseY - treeHeight)
        lineTo(centerX - treeHeight * 0.24f, baseY - treeHeight * 0.56f)
        lineTo(centerX - treeHeight * 0.11f, baseY - treeHeight * 0.56f)
        lineTo(centerX - treeHeight * 0.38f, baseY - treeHeight * 0.17f)
        lineTo(centerX + treeHeight * 0.38f, baseY - treeHeight * 0.17f)
        lineTo(centerX + treeHeight * 0.11f, baseY - treeHeight * 0.56f)
        lineTo(centerX + treeHeight * 0.24f, baseY - treeHeight * 0.56f)
        close()
    }
    drawPath(crown, color)

    val trunkWidth = treeHeight * 0.075f
    val trunkHeight = treeHeight * 0.17f
    drawRect(
        color = color,
        topLeft = Offset(centerX - trunkWidth / 2f, baseY - trunkHeight),
        size = Size(trunkWidth, trunkHeight),
    )
}
