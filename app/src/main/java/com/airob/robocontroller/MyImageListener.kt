package com.airob.robocontroller

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.view.PreviewView
import com.airob.robocontroller.robo_interface.RobotControl
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import androidx.core.graphics.set
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import android.graphics.Matrix
import org.opencv.android.OpenCVLoader
import kotlin.math.pow
import kotlin.math.sqrt

class MyImageAnalyzer(
    private val resultListener: OverlayResultListener,
    private val previewView: PreviewView
    ) : ImageAnalysis.Analyzer {
    private val options = SelfieSegmenterOptions.Builder()
        .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
        .build()
    private val segmenter: Segmenter = Segmentation.getClient(options)
    private var centroid: Pair<Float, Float>? = null
    private var thresholdWindowSize = 200
    private var previewWidth = 0
    private var previewHeight = 0
    private val robotControl: RobotControl = RobotControl()
    private var isProcessingFrame = false
    private lateinit var kalmanFilter: KalmanTracker
    private var frameCount = 1;
    private var previousBitmap: Bitmap? = null


    init {
        previewWidth = previewView.width
        previewHeight = previewView.height
        if (!OpenCVLoader.initLocal()) {
            Log.e("OpenCV", "Unable to load OpenCV")
        } else {
            Log.d("OpenCV", "OpenCV loaded successfully")
            kalmanFilter = KalmanTracker()
        }
    }

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(imageProxy: ImageProxy) {
        if(frameCount % 5 == 0){
            if (isProcessingFrame) {
                // If we are still processing the last frame, discard this one
                resultListener.updateResult(Overlay.OverlayResult(previewView.bitmap, null, "stop"))
                imageProxy.close()
                return
            }
            isProcessingFrame = true
            val mediaImage = imageProxy.image
            val inputImage = mediaImage?.let { InputImage.fromMediaImage(it, imageProxy.imageInfo.rotationDegrees) }
            if (inputImage != null) {
                segment(inputImage, imageProxy)
            } else{
                resultListener.updateResult(Overlay.OverlayResult(previewView.bitmap, null, "stop"))
                imageProxy.close()
                isProcessingFrame = false
                return
            }
        }
        else{
           if (previousBitmap != null) {
               val newCentroid = kalmanFilter.predict()
               centroid = Pair(newCentroid.x.toFloat(), newCentroid.y.toFloat())
               val command = sendMoveCommand(centroid!!)
               resultListener.updateResult(Overlay.OverlayResult(previousBitmap!!, centroid, command))
           }
           else{
               resultListener.updateResult(Overlay.OverlayResult(null, null, "stop"))
           }
            imageProxy.close()
        }
        frameCount++
    }

    private fun segment(
        inputImage: InputImage,
        imageProxy: ImageProxy
    ) {
        segmenter.process(inputImage)
            .addOnSuccessListener { results ->
                // Handle the segmentation mask
                handleSegmentationMask(results, imageProxy)
            }
            .addOnFailureListener { e ->
                e.printStackTrace()
                imageProxy.close()
            }
            .addOnCompleteListener {
                imageProxy.close()
                isProcessingFrame = false
            }
    }

    private fun handleSegmentationMask(
        segmentationMask: SegmentationMask,
        imageProxy: ImageProxy
    ) {
        val maskInfo = extractMaskInfo(segmentationMask)
        var command = "stop"
        if (maskInfo != null) {
            val (bitmap, maskWidth, maskHeight, newCentroid) = maskInfo

            if (newCentroid != null) {
                centroid = newCentroid
                command = sendMoveCommand(newCentroid)
                kalmanFilter.correct(newCentroid.first, newCentroid.second)
            }
            previousBitmap = bitmap
            val result = Overlay.OverlayResult(bitmap, newCentroid, command)
            resultListener.updateResult(result)
        }
        imageProxy.close()
    }

    private fun extractMaskInfo(segmentationMask: SegmentationMask): MaskInfo? {
        val buffer = segmentationMask.buffer
        val maskWidth = segmentationMask.width
        val maskHeight = segmentationMask.height
        var sumX = 0f
        var sumY = 0f
        var count = 0
        val previewWidth = previewView.width
        val previewHeight = previewView.height
        val scaleX = previewWidth.toFloat() / maskWidth
        val scaleY = previewHeight.toFloat() / maskHeight


        val bitmap = createBitmap(maskWidth, maskHeight)
        for (y in 0 until maskHeight) {
            for (x in 0 until maskWidth) {
                val confidence = buffer.float

                if (confidence > 0.5f) {
                    sumX += x
                    sumY += y
                    count++
                    bitmap[x, y] = Color.GREEN
                } else {
                    bitmap[x, y] = Color.TRANSPARENT
                }
            }
        }

        val centroid = if (count > 0) {
            Pair(previewWidth - (sumX / count)*scaleX, (sumY / count)*scaleY)  //flipped
        } else {
            null
        }
        val scaledBitmap = flipBitmapHorizontal(bitmap.scale(previewWidth, previewHeight))

        return MaskInfo(scaledBitmap, maskWidth, maskHeight, centroid)
    }

    private fun sendMoveCommand(predicted: Pair<Float, Float>): String {
        val centerX = predicted.first
        val centerY = predicted.second

        val screenCenterX = previewView.width / 2.0
        val screenCenterY = previewView.height / 2.0

        val deltaX = (centerX - screenCenterX) // Flipped for selfie camera
        val deltaY = centerY - screenCenterY

        val distance = sqrt(deltaX.pow(2) + deltaY.pow(2))
        val movementThreshold = thresholdWindowSize

        val horizontalTolerance = 300 // 20% of screen width, tweakable

        Log.e("tracking_point", "($centerX, $centerY)")
        Log.e("center_x", (screenCenterX - horizontalTolerance).toString() +","+ (screenCenterX + horizontalTolerance).toString())
        Log.e("distance", distance.toString())

        if (distance < movementThreshold) {
            robotControl.sendCommand("stop")
            return "stop"
        } else {
            if (centerX > screenCenterX + horizontalTolerance) {
                robotControl.sendCommand("right")
                return "right"
            } else if (centerX < screenCenterX - horizontalTolerance) {
                robotControl.sendCommand("left")
                return "left"
            } else {
                robotControl.sendCommand("forward")
                return "forward"
            }
        }

    }

    private fun flipBitmapHorizontal(original: Bitmap): Bitmap {
        val matrix = Matrix()
        matrix.preScale(-1f, 1f)  // Mirror horizontally
        return Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
    }

    private data class MaskInfo(
        val bitmap: Bitmap,
        val width: Int,
        val height: Int,
        val centroid: Pair<Float, Float>?
    )
}