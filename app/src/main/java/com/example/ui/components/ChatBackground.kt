package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalChatPalette

@Composable
fun ChatWallpaperBox(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalChatPalette.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvasBackground)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 56.dp.toPx()
            val stroke = Stroke(width = 1.2.dp.toPx())
            val patternColor = palette.canvasPattern.copy(alpha = 0.45f)

            val cols = (size.width / step).toInt() + 2
            val rows = (size.height / step).toInt() + 2

            for (row in 0..rows) {
                for (col in 0..cols) {
                    val cx = col * step + if (row % 2 == 1) step * 0.5f else 0f
                    val cy = row * step
                    when ((row + col) % 3) {
                        0 -> drawCircle(
                            color = patternColor,
                            radius = 7.dp.toPx(),
                            center = Offset(cx, cy),
                            style = stroke
                        )
                        1 -> drawCircle(
                            color = patternColor,
                            radius = 2.5.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                        else -> {
                            val half = 5.dp.toPx()
                            drawLine(
                                color = patternColor,
                                start = Offset(cx - half, cy),
                                end = Offset(cx + half, cy),
                                strokeWidth = 1.2.dp.toPx()
                            )
                            drawLine(
                                color = patternColor,
                                start = Offset(cx, cy - half),
                                end = Offset(cx, cy + half),
                                strokeWidth = 1.2.dp.toPx()
                            )
                        }
                    }
                }
            }
        }
        content()
    }
}
