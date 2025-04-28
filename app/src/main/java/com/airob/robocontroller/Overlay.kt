package com.airob.robocontroller

import android.graphics.Bitmap
import android.graphics.Paint
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.graphics.scale

class Overlay {

    //    @Composable
//    fun OverlayDetection(results: List<PersonDetector.DetectionResult>) {
//        Canvas(modifier = Modifier.fillMaxSize()) {
//            results.forEach { result ->
//                drawRect(
//                    color = androidx.compose.ui.graphics.Color.Red,
//                    topLeft = Offset(result.boundingBox.left, result.boundingBox.top),
//                    size = Size(result.boundingBox.width(), result.boundingBox.height()),
//                    style = Stroke(width = 4f)
//                )
//                drawContext.canvas.nativeCanvas.drawText(
//                    "${result.label}",
//                    result.boundingBox.left,
//                    result.boundingBox.top - 10,
//                    android.graphics.Paint().apply {
//                        color = Color.YELLOW
//                        textSize = 40f
//                    }
//                )
//            }
//        }
//    }

    @Composable
    fun OverlaySegmentation(results: OverlayResult) {
        Canvas(modifier = Modifier.fillMaxSize()) {

            val squareSize = MainActivity.threasholdWindowSize
            val centerX = size.width / 2
            val centerY = size.height / 2
            Log.e("OverlaySegmentation", "centerX: $centerX, centerY: $centerY")
            Log.e("OverlaySegmentation", "squareSize: $squareSize")

            val bitmap = results.bitmap ?: return@Canvas
//
//            drawRect(
//                color = Color.Green.copy(alpha = 0.5f),
//                topLeft = Offset(centerX - squareSize / 2, centerY - squareSize / 2),
//                size = androidx.compose.ui.geometry.Size(squareSize, squareSize),
//                style = androidx.compose.ui.graphics.drawscope.Fill
//            )

            drawContext.canvas.nativeCanvas.drawBitmap(
                bitmap, 0f, 0f,
                Paint().apply { color = Color.Yellow.copy(alpha = 0.5f).toArgb() }
            )
            results.centroid?.let {
                drawContext.canvas.nativeCanvas.drawCircle(
                    it.first,
                    it.second,
                    20f,
                    Paint().apply { color = Color.Red.copy(alpha = 0.5f).toArgb() }
                )
            }

            drawRobotCommand(command = results.command)
        }
    }

    private fun DrawScope.drawRobotCommand(command: String){
        // Draw arrows at 50% transparency (alpha = 0.5f)
        val arrowColor = Color.Red.copy(alpha = 0.5f)
        val arrowSize = 50.dp.toPx()
        val arrowOffset = 100.dp.toPx()  // Distance from center

        when (command) {
            "forward" -> drawArrow(
                start = Offset(size.width / 2, size.height / 2 - arrowOffset),
                end = Offset(size.width / 2, size.height / 2 - arrowOffset - arrowSize),
                color = arrowColor
            )
            "left" -> drawArrow(
                start = Offset(size.width / 2 - arrowOffset, size.height / 2),
                end = Offset(size.width / 2 - arrowOffset - arrowSize, size.height / 2),
                color = arrowColor
            )
            "right" -> drawArrow(
                start = Offset(size.width / 2 + arrowOffset, size.height / 2),
                end = Offset(size.width / 2 + arrowOffset + arrowSize, size.height / 2),
                color = arrowColor
            )
            "backward" -> drawArrow(
                start = Offset(size.width / 2, size.height / 2 + arrowOffset),
                end = Offset(size.width / 2, size.height / 2 + arrowOffset + arrowSize),
                color = arrowColor
            )
            "stop" -> return // No arrow to draw for "stop" command"
        }
    }

    private fun DrawScope.drawArrow(start: Offset, end: Offset, color: Color) {
        val arrowHeadSize = 0.2f * 50.dp.toPx() // Size of the arrowhead relative to arrow size

        drawLine(
            start = start,
            end = end,
            color = color,
            strokeWidth = 4f
        )

        val angle =
            -Math.toDegrees(Math.atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble()))
                .toFloat()

        withTransform({
            rotate(angle, pivot = end)
        }) {
            val path = Path().apply {
                moveTo(end.x, end.y - arrowHeadSize / 2)
                lineTo(end.x + arrowHeadSize, end.y)
                lineTo(end.x, end.y + arrowHeadSize / 2)
                close()
            }
            drawPath(path, color)
        }
    }

    data class OverlayResult(
        val bitmap: Bitmap?,
        val centroid: Pair<Float, Float>?,
        val command: String
    )
}