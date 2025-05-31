package com.airob.robocontroller

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.components.containers.Detection
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.support.image.TensorImage

class PersonDetector(context: Context) {
    private var detector: ObjectDetector

    init {
        val compatList = CompatibilityList()
        val interpreterOptions = Interpreter.Options()

        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("ssd_mobilenet_v2.tflite")  // Ensure this matches your model file in asset
            .build()

        val options = ObjectDetector.ObjectDetectorOptions.builder()
            .setBaseOptions(baseOptions)
            .setMaxResults(5)
            .setScoreThreshold(0.5f)
            .build()

        detector = ObjectDetector.createFromOptions(context,
            options)
    }

    fun detect(image: ImageProxy): List<DetectionResult> {

        return detector.detect(image.toMpImage()).detections().map {
            DetectionResult(it.boundingBox(), it.categories().first().categoryName().lowercase())
        }
    }

    fun ImageProxy.toMpImage(): MPImage {
        val bitmap = this.toBitmap()  // Convert ImageProxy to Bitmap
        return BitmapImageBuilder(bitmap).build()
    }

    data class DetectionResult(val boundingBox: RectF, val label: String)
}
