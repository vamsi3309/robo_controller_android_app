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

            // Draw the composite segmentation bitmap
            drawContext.canvas.nativeCanvas.drawBitmap(
                bitmap, 0f, 0f,
                Paint().apply { color = Color.Yellow.copy(alpha = 0.5f).toArgb() }
            )
            
            // Draw person information (centroids, IDs, dominant colors)
            results.people?.let { people ->
                for (person in people) {
                    // Draw centroid circle
                    val isTarget = person.id == results.targetPersonId
                    val centroidColor = if (isTarget) Color.Red else Color.Blue
                    val centroidRadius = if (isTarget) 30f else 20f
                    
                    drawContext.canvas.nativeCanvas.drawCircle(
                        person.centroid.first,
                        person.centroid.second,
                        centroidRadius,
                        Paint().apply { 
                            color = centroidColor.copy(alpha = 0.8f).toArgb()
                            style = Paint.Style.FILL
                        }
                    )
                    
                    // Draw person ID label
                    val labelText = "P${person.id}${if (isTarget) " ★" else ""}"
                    val textPaint = Paint().apply {
                        color = android.graphics.Color.WHITE
                        textSize = 40f
                        isFakeBoldText = true
                        setShadowLayer(4f, 2f, 2f, android.graphics.Color.BLACK)
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        labelText,
                        person.centroid.first - 20f,
                        person.centroid.second - centroidRadius - 10f,
                        textPaint
                    )
                    
                    // Draw similarity score (if person was matched, not new)
                    if (person.matchSimilarity > 0f) {
                        val similarityText = String.format("%.2f", person.matchSimilarity)
                        val similarityPaint = Paint().apply {
                            color = android.graphics.Color.YELLOW
                            textSize = 28f
                            setShadowLayer(3f, 1f, 1f, android.graphics.Color.BLACK)
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            similarityText,
                            person.centroid.first - 15f,
                            person.centroid.second - centroidRadius - 50f,
                            similarityPaint
                        )
                    }
                    
                    // Draw dominant color indicators (small circles)
                    val colorIndicatorRadius = 15f
                    val colorSpacing = 35f
                    person.dominantColors.forEachIndexed { index, dominantColor ->
                        drawContext.canvas.nativeCanvas.drawCircle(
                            person.centroid.first - colorSpacing + (index * colorSpacing),
                            person.centroid.second + centroidRadius + 25f,
                            colorIndicatorRadius,
                            Paint().apply { 
                                color = dominantColor
                                style = Paint.Style.FILL
                            }
                        )
                        // Draw border around color indicator
                        drawContext.canvas.nativeCanvas.drawCircle(
                            person.centroid.first - colorSpacing + (index * colorSpacing),
                            person.centroid.second + centroidRadius + 25f,
                            colorIndicatorRadius,
                            Paint().apply { 
                                color = android.graphics.Color.WHITE
                                style = Paint.Style.STROKE
                                strokeWidth = 2f
                            }
                        )
                    }
                }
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
        val people: List<PersonTracker.Person>?,
        val command: String,
        val targetPersonId: Int? = null
    )
}