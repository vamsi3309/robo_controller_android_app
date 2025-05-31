package com.airob.robocontroller

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.util.Log
import android.view.View
import com.airob.robocontroller.PersonDetector.*

class OverlayView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private var results: List<DetectionResult> = emptyList()

    private val boxPaint = Paint().apply {
        color = Color.RED
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }


    private val textPaint = Paint().apply {
        color = Color.YELLOW
        textSize = 40f
    }

    fun setResults(results: List<DetectionResult>) {
        Log.d("OverlayView", "setResults() called with ${results.size} results")
        this.results = results
        invalidate()
        Log.d("OverlayView", "invalidate() called")
    }

    @SuppressLint("DrawAllocation")
    override fun onDraw(canvas: Canvas) {
        Log.d("OverlayView", "onDraw() called")
        super.onDraw(canvas)
        results.forEach {
            canvas.drawRect(it.boundingBox, boxPaint)
            canvas.drawText(
                "${it.label}",
                it.boundingBox.left,
                it.boundingBox.top - 10,
                textPaint
            )
        }
    }
}