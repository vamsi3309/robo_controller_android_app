package com.airob.robocontroller

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.os.SystemClock
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import java.nio.ByteBuffer
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import android.util.Log
import androidx.camera.core.ImageProxy
import androidx.camera.view.PreviewView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenterResult
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.framework.image.BitmapImageBuilder
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.graphics.set
import java.nio.FloatBuffer
import kotlin.math.exp


class PersonSegmentation(
    var currentDelegate: Int = DELEGATE_GPU ,
    var runningMode: RunningMode = RunningMode.LIVE_STREAM,
    var currentModel: Int = MODEL_DEEPLABV3,
    val context: Context,
    var imageSegmenterListener: SegmenterListener? = null
) {


    // For this example this needs to be a var so it can be reset on changes. If the Imagesegmenter
    // will not change, a lazy val would be preferable.
    private var imagesegmenter: ImageSegmenter? = null

    init {
        setupImageSegmenter()
    }

    // Segmenter must be closed when creating a new one to avoid returning results to a
    // non-existent object
    fun clearImageSegmenter() {
        imagesegmenter?.close()
        imagesegmenter = null
    }

    fun setListener(listener: SegmenterListener) {
        imageSegmenterListener = listener
    }

    fun clearListener() {
        imageSegmenterListener = null
    }

    // Return running status of image segmenter helper
    fun isClosed(): Boolean {
        return imagesegmenter == null
    }

    fun setupImageSegmenter() {
        val baseOptionsBuilder = BaseOptions.builder()
        when (currentDelegate) {
            DELEGATE_CPU -> {
                baseOptionsBuilder.setDelegate(Delegate.CPU)
            }

            DELEGATE_GPU -> {
                baseOptionsBuilder.setDelegate(Delegate.GPU)
            }
        }

        when (currentModel) {
            MODEL_DEEPLABV3 -> {
                baseOptionsBuilder.setModelAssetPath(MODEL_DEEPLABV3_PATH)
            }

            MODEL_HAIR_SEGMENTER -> {
                baseOptionsBuilder.setModelAssetPath(MODEL_HAIR_SEGMENTER_PATH)
            }

            MODEL_SELFIE_SEGMENTER -> {
                baseOptionsBuilder.setModelAssetPath(MODEL_SELFIE_SEGMENTER_PATH)
            }

            MODEL_SELFIE_MULTICLASS -> {
                baseOptionsBuilder.setModelAssetPath(MODEL_SELFIE_MULTICLASS_PATH)
            }
        }

        try {
            val baseOptions = baseOptionsBuilder.build()
            val optionsBuilder = ImageSegmenter.ImageSegmenterOptions.builder()
                .setRunningMode(runningMode)
                .setBaseOptions(baseOptions)
                .setOutputCategoryMask(true)
                .setOutputConfidenceMasks(true)

            if (runningMode == RunningMode.LIVE_STREAM) {
                optionsBuilder.setResultListener(this::returnSegmentationResult)
                    .setErrorListener(this::returnSegmentationHelperError)
            }

            val options = optionsBuilder.build()
            imagesegmenter = ImageSegmenter.createFromOptions(context, options)
        } catch (e: IllegalStateException) {
            imageSegmenterListener?.onError(
                "Image segmenter failed to initialize. See error logs for details"
            )
            Log.e(
                TAG,
                "Image segmenter failed to load model with error: " + e.message
            )
        } catch (e: RuntimeException) {
            // This occurs if the model being used does not support GPU
            imageSegmenterListener?.onError(
                "Image segmenter failed to initialize. See error logs for " + "details",
                GPU_ERROR
            )
            Log.e(
                TAG,
                "Image segmenter failed to load model with error: " + e.message
            )
        }
    }


    // Runs image segmentation on live streaming cameras frame-by-frame and
    // returns the results asynchronously to the caller.
    fun segmentLiveStreamFrame(imageProxy: ImageProxy) {
        val rotationDegrees = imageProxy.imageInfo.rotationDegrees

        // Convert ImageProxy to Bitmap
        var bitmap = imageProxy.toBitmap()

        // Apply rotation to the bitmap
        if (rotationDegrees != 0) {
            val matrix = Matrix()
            matrix.postRotate(rotationDegrees.toFloat()) // Use negative value
            bitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
        }

//        val mpImage = imageProxy.toMpImage()
        val mpImage = BitmapImageBuilder(bitmap).build()
        //insert time taken for inference here
        val timestamp = SystemClock.uptimeMillis()
        imagesegmenter?.segmentAsync(mpImage, timestamp)
    }


    // Return errors thrown during segmentation to this
// ImageSegmenterHelper's caller
    private fun returnSegmentationHelperError(error: RuntimeException) {
        imageSegmenterListener?.onError(
            error.message ?: "An unknown error has occurred"
        )
    }


    fun ImageProxy.toMpImage(): MPImage {
        val bitmap = this.toBitmap()  // Convert ImageProxy to Bitmap
        return BitmapImageBuilder(bitmap).build()
    }

    companion object {
        const val DELEGATE_CPU = 0
        const val DELEGATE_GPU = 1
        const val OTHER_ERROR = 0
        const val GPU_ERROR = 1

        const val MODEL_DEEPLABV3 = 0
        const val MODEL_HAIR_SEGMENTER = 1
        const val MODEL_SELFIE_SEGMENTER = 2
        const val MODEL_SELFIE_MULTICLASS = 3

        const val MODEL_DEEPLABV3_PATH = "deeplabv3.tflite"
        const val MODEL_HAIR_SEGMENTER_PATH = "hair_segmenter.tflite"
        const val MODEL_SELFIE_MULTICLASS_PATH = "selfie_multiclass.tflite"
        const val MODEL_SELFIE_SEGMENTER_PATH = "selfie_segmenter.tflite"

        private const val TAG = "ImageSegmenterHelper"

        val labelColors = listOf(
            -16777216,
            -8388608,
            -16744448,
            -8355840,
            -16777088,
            -8388480,
            -16744320,
            -8355712,
            -12582912,
            -4194304,
            -12550144,
            -4161536,
            -12582784,
            -4194176,
            -12550016,
            -4161408,
            -16760832,
            -8372224,
            -16728064,
            -8339456,
            -16760704
        )
    }

    interface SegmenterListener {
        fun onError(error: String, errorCode: Int = OTHER_ERROR)
        fun onResults(result: ResultBundle)
    }

    private fun prepareResults(
                               segmentationResult: ImageSegmenterResult,
                               inferenceTime: Long,
                               confidenceThreshold: Float = 0.75f): ResultBundle {
        val categoryMask = segmentationResult.categoryMask().get()
        val previewWidth = categoryMask.width
        val previewHeight = categoryMask.height
        val outputWidth = categoryMask.width
        val outputHeight = categoryMask.height
        val categoryMaskBuffer = ByteBufferExtractor.extract(categoryMask)
        val categoryMaskBitmap = createBitmap(previewWidth, previewHeight)
        val confidenceMasks = segmentationResult.confidenceMasks().get()
        val confidenceMask = confidenceMasks[14]
        val confidenceMaskBuffer = ByteBufferExtractor.extract(confidenceMask)
        confidenceMaskBuffer.rewind()

        val scaleX = outputWidth.toFloat() / previewWidth
        val scaleY = outputHeight.toFloat() / previewHeight

        // Create a bitmap from the confidenceMaskBuffer
        // Iterate through the confidenceMaskBuffer and set pixel colors

        // Iterate through the categoryMaskBuffer and set pixel colors
        for (y in 0 until previewHeight) {
            for (x in 0 until previewWidth) {
                val originalX = (x * scaleX).toInt().coerceIn(0, outputWidth - 1)
                val originalY = (y * scaleY).toInt().coerceIn(0, outputHeight - 1)
                val byteBufferIndex = originalY * outputWidth + originalX
                val categoryValue = categoryMaskBuffer.get(byteBufferIndex).toInt() // Assuming uint8 format
                val color = when (categoryValue) {
                    15 -> {
                        if (confidenceMaskBuffer.get(byteBufferIndex) > confidenceThreshold){
                            Color.GREEN
                        } else {
                            Color.BLACK
                        }
                    }
                    else -> Color.BLACK // Unknown
                }
                categoryMaskBitmap[x, y] = color.toAlphaColor()
            }
        }

        confidenceMask.close()
        categoryMask.close()
        return ResultBundle(categoryMaskBuffer,outputWidth, outputHeight, categoryMaskBitmap, inferenceTime)

    }

    fun setResults(
        resultBundle: ResultBundle,
        previewView: PreviewView
    ): Bitmap? {  // Return Bitmap? to indicate potential failure
        val previewWidth = previewView.width
        val previewHeight = previewView.height
        val byteBuffer = resultBundle.results
        val outputWidth = resultBundle.width
        val outputHeight = resultBundle.height

        // Check if the buffer has the expected number of mask bytes
        if (byteBuffer.capacity() < outputWidth * outputHeight) {
            Log.e(
                "PersonSegmentation",
                "ByteBuffer too small. Expected: ${outputWidth * outputHeight}, Actual: ${byteBuffer.capacity()}"
            )
            return null  // Or handle the error as needed
        }

        val pixels = IntArray(previewWidth * previewHeight)
        val scaleX = outputWidth.toFloat() / previewWidth
        val scaleY = outputHeight.toFloat() / previewHeight
        byteBuffer.rewind() // Ensure we start reading from the beginning

        for (y in 0 until previewHeight) {
            for (x in 0 until previewWidth) {
                val originalX = (x * scaleX).toInt().coerceIn(0, outputWidth - 1)
                val originalY = (y * scaleY).toInt().coerceIn(0, outputHeight - 1)
                val byteBufferIndex = originalY * outputWidth + originalX

                // Handle potential IndexOutOfBoundsException during byteBuffer.get()
                try {
                    val index = byteBuffer.get(byteBufferIndex).toUInt() % 20U
                    if (index.toInt() == 15){
                        pixels[y * previewWidth + x] = Color.argb(180, 0, 255, 0)
                    }
                    else{
                        pixels[y * previewWidth + x] = Color.TRANSPARENT
                    }
                } catch (e: IndexOutOfBoundsException) {
                    Log.e(
                        "PersonSegmentation",
                        "ByteBuffer index out of bounds: $byteBufferIndex",
                        e
                    )
                    // You might want to set a default color or handle this more gracefully
                    pixels[y * previewWidth + x] = Color.TRANSPARENT
                }
            }
        }

        return Bitmap.createBitmap(pixels, previewWidth, previewHeight, Bitmap.Config.ARGB_8888)
    }

    private fun softmax(logits: FloatArray): FloatArray {
        val expLogits = logits.map{ exp(it) }
        val sumExpLogits = expLogits.sum()
        return expLogits.map { it / sumExpLogits }.toFloatArray()
    }

    private fun returnSegmentationResult(
        result: ImageSegmenterResult, image: MPImage
    ) {
        val finishTimeMs = SystemClock.uptimeMillis()

        val inferenceTime = finishTimeMs - result.timestampMs()

        val resultBundle = prepareResults(result, inferenceTime)

        imageSegmenterListener?.onResults(
            resultBundle
        )
    }


    interface SegmentationListener {
        fun onError(error: String)
        fun onResults(
            results: ImageSegmenterResult,
            inferenceTime: Long,
            imageHeight: Int,
            imageWidth: Int
        )
    }

    data class ResultBundle(
        val results: ByteBuffer,
        val width: Int,
        val height: Int,
        val categoryMaskBitmap: Bitmap?,
        val inferenceTime: Long
    )


}

fun Int.toAlphaColor(): Int {
    return Color.argb(
        128,
        Color.red(this),
        Color.green(this),
        Color.blue(this)
    )
}