package com.airob.robocontroller

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner

import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.opencv.android.OpenCVLoader
import java.util.concurrent.Executors
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.compose.ui.graphics.asAndroidBitmap
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenterResult
import kotlin.math.sqrt
import kotlin.math.pow

class MainActivity : ComponentActivity(), PersonSegmentation.SegmenterListener {
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val REQUEST_CODE_PERMISSIONS = 10
    private val REQUIRED_PERMISSIONS = arrayOf(Manifest.permission.CAMERA)
    private var lastCommand = "stop"
    private lateinit var personDetector: PersonDetector
    private lateinit var personSegmentation: PersonSegmentation
    private lateinit var kalmanFilter: KalmanTracker
    private var frameCount = 0
    private var trackerInitialized: Boolean = false
    private var overlay: Overlay = Overlay()
    private var results: PersonSegmentation.ResultBundle? = null
    private var lastCentroid: Pair<Float, Float>? = null;
    private var bitmap: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!OpenCVLoader.initLocal()) {
            Log.e("OpenCV", "Unable to load OpenCV")
        } else {
            Log.d("OpenCV", "OpenCV loaded successfully")
        }
        personDetector = PersonDetector(this)
        personSegmentation = PersonSegmentation(context = this)
        kalmanFilter = KalmanTracker()

        setContent {
            MainScreen()
        }


    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }

    @Composable
    fun MainScreen() {
        val navController = rememberNavController()
        NavHost(navController = navController, startDestination = "control") {
            composable("control") { ControlUI(navController) }
            composable("camera") { CameraUI() }
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    fun ControlUI(navController: NavHostController) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(onClick = {
                sendCommand("forward")
                lastCommand = "forward"
            }) {
                Text("Move Forward")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row {
                Button(
                    onClick = {
                    },
                    modifier = Modifier.pointerInteropFilter {
                        when (it.action) {
                            android.view.MotionEvent.ACTION_DOWN -> {
                                sendCommand("left")
                            }

                            android.view.MotionEvent.ACTION_UP -> {
                                sendCommand(lastCommand)
                            }
                        }
                        true
                    }
                ) {
                    Text("Left")
                }
                Spacer(modifier = Modifier.width(16.dp))
                Button(
                    onClick = {
                    },
                    modifier = Modifier.pointerInteropFilter {
                        when (it.action) {
                            android.view.MotionEvent.ACTION_DOWN -> {
                                sendCommand("right")
                            }

                            android.view.MotionEvent.ACTION_UP -> {
                                sendCommand(lastCommand)
                            }
                        }
                        true
                    }
                ) {
                    Text("Right")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = {
                sendCommand("backward")
                lastCommand = "backward"
            }) {
                Text("Move Backward")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = {
                sendCommand("stop")
                lastCommand = "stop"
            }) {
                Text("Stop")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { navController.navigate("camera") }) {
                Text("Open Camera")
            }
        }
    }

    @Composable
    fun CameraUI() {
        Log.d("CameraUI", "CameraUI() called")
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val preview = Preview.Builder().build()
        val cameraSelector = CameraSelector.Builder()
            .requireLensFacing(CameraSelector.LENS_FACING_BACK) // Changed to back camera
            .build()
        val imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        var results by remember {
            mutableStateOf<Overlay.OverlayResult>(
                Overlay.OverlayResult(
                    createBitmap(1, 1),
                    Pair(0f, 0f),
                    "stop"
                )
            )
        }
        val previewView = remember { PreviewView(context) }
        LaunchedEffect(Unit) {
            Log.d("CameraUI", "LaunchedEffect started")
            if (allPermissionsGranted()) {
                Log.d("CameraUI", "All permissions granted")
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                cameraProviderFuture.addListener({
                    Log.d("CameraUI", "cameraProviderFuture.addListener started")
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        Log.d("CameraUI", "cameraProviderFuture.get() success")
                        imageAnalysis.setAnalyzer(cameraExecutor) { image ->
                            Log.d("CameraUI", "imageAnalysis.setAnalyzer started")
                            try {
                                // Process your image...
                                results = processImageBySegmentation(image, previewView)
                            } catch (e: Exception) {
                                Log.e("CameraUI", "Error processing image", e)
                                e.printStackTrace()
                            } finally {
                                image.close() // Always close to allow the next frame
                            }
                        }
                        try {
                            cameraProvider.unbindAll()
                            Log.d("CameraUI", "cameraProvider.unbindAll() success")
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                cameraSelector,
                                preview,
                                imageAnalysis
                            )
                            Log.d("CameraUI", "cameraProvider.bindToLifecycle() success")
                        } catch (e: Exception) {
                            Log.e("CameraUI", "Use case binding failed", e)
                        }
                    } catch (e: Exception) {
                        Log.e("CameraUI", "cameraProviderFuture.get() failed", e)
                        e.printStackTrace()
                    } finally {
                        Log.d("CameraUI", "cameraProviderFuture.addListener finished")
                    }
                }, ContextCompat.getMainExecutor(context))
            } else {
                Log.d("CameraUI", "Permissions not granted")
                ActivityCompat.requestPermissions(
                    context as MainActivity,
                    REQUIRED_PERMISSIONS,
                    REQUEST_CODE_PERMISSIONS
                )
            }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { context ->
                    previewView.apply {
                        preview.setSurfaceProvider(surfaceProvider)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            overlay.OverlaySegmentation(results)
        }
    }

    private fun sendCommand(command: String) {
        Log.e("Robot Command", command)
//        CoroutineScope(Dispatchers.IO).launch {
//            try {
//                RetrofitClient.apiService.sendCommand(Command(command))
//            } catch (e: Exception) {
//                e.printStackTrace()
//                runOnUiThread {
//                    showToast("Failed to send command")
//                }
//            }
//        }
    }

    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(
            baseContext, it
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<String>, grantResults:
        IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_PERMISSIONS) {
            if (allPermissionsGranted()) {
                // Permissions granted, restart camera
                showToast("Permissions granted.")
            } else {
                showToast("Permissions not granted by the user.")
                finish()
            }
        }
    }

    private fun showToast(message: String) {
        val toast = Toast.makeText(this, message, Toast.LENGTH_SHORT)
        toast.show()
    }

    private fun processImageByDetection(
        image: ImageProxy,
        previewView: PreviewView
    ): List<PersonDetector.DetectionResult> {
        val results = personDetector.detect(image)
        val correctedResults = results?.map { result ->
            val boundingBox = result.boundingBox
            val imageWidth = image.width.toFloat()
            val imageHeight = image.height.toFloat()
            val previewWidth = previewView.width.toFloat()
            val previewHeight = previewView.height.toFloat()

            val scaleX = previewWidth / imageWidth
            val scaleY = previewHeight / imageHeight

            val scaledLeft = boundingBox.left * scaleX
            val scaledTop = boundingBox.top * scaleY
            val scaledRight = boundingBox.right * scaleX
            val scaledBottom = boundingBox.bottom * scaleY

            val correctedBoundingBox = RectF(scaledLeft, scaledTop, scaledRight, scaledBottom)
            PersonDetector.DetectionResult(correctedBoundingBox, result.label)
        }

        // Check if a person is detected and send commands to the robot
        if (correctedResults != null) {
            if (correctedResults.any { it.label == "person" }) {
                val personResult = correctedResults.first { it.label == "person" }
                val personCenterX = personResult.boundingBox.centerX()
                val personWidth = personResult.boundingBox.width()
                val previewCenterX = previewView.width / 2f
                val centerThreshold = previewView.width / 4f // Adjust this threshold as needed
                val minWidth = previewView.width / 4f // Adjust this threshold as needed
                val maxWidth = previewView.width / 2f // Adjust this threshold as needed

                if (personCenterX < previewCenterX - centerThreshold) {
                    sendCommand("left")
                    Log.e("Person detected", "left")
                } else if (personCenterX > previewCenterX + centerThreshold) {
                    sendCommand("right")
                    Log.e("Person detected", "right")
                } else {
                    if (personWidth < minWidth) {
                        sendCommand("forward")
                        Log.e("Person detected", "forward")
                    } else if (personWidth > maxWidth) {
                        sendCommand("backward")
                        Log.e("Person detected", "backward")
                    } else {
                        sendCommand("forward")
                        Log.e("Person detected", "forward")
                    }
                }
            } else {
                sendCommand("stop")
                Log.e("Not detected", "stop")
            }
        } else {
            sendCommand("stop")
            Log.e("Not detected", "stop")
        }
        image.close()
        return correctedResults ?: emptyList()
    }


    private fun processImageBySegmentation(
        image: ImageProxy,
        previewView: PreviewView,
    ): Overlay.OverlayResult {
        var centroid: Pair<Float, Float>? = null;
        if (frameCount % 1 == 0) {
            results = personSegmentation.segmentLiveStreamFrame(image, previewView)
            bitmap = results?.categoryMaskBitmap
            centroid = bitmap?.let { calculateCentroid(it, previewView.width, previewView.height) }
            Log.e(
                "centroid during detection",
                String.format(
                    "frame count: %s, centroid: %s",
                    frameCount.toString(),
                    centroid.toString()
                )
            )
            if (centroid != null) {
                if (!trackerInitialized) {
                    kalmanFilter.init(centroid.first, centroid.second)
                    trackerInitialized = true
                } else {
                    kalmanFilter.correct(centroid.first, centroid.second)
                }
            }
        } else {
            val prediction = kalmanFilter.predict()
            centroid = Pair(prediction.x.toFloat(), prediction.y.toFloat())
            Log.e(
                "centroid after detection",
                String.format(
                    "frame count: %s, centroid: %s",
                    frameCount.toString(),
                    centroid.toString()
                )
            )
        }
        frameCount += 1
        var command: String = "stop"
        if (centroid != null && centroid.first != 0f && centroid.second != 0f && results != null) {
                command = sendMoveCommand(centroid, previewView)
        } else
            sendCommand("stop")
        lastCentroid = centroid

        image.close()
        return Overlay.OverlayResult(bitmap, centroid, command);
    }


//    private fun sendMoveCommand(predicted: Pair<Float, Float>, previewView: PreviewView): String {
//        val centerX = predicted.first
//        val centerY = predicted.second
//
//        val screenCenterX = previewView.width / 2.0
//        val screenCenterY = 100
//
//        val deltaX = centerX - screenCenterX
//        val deltaY = centerY - screenCenterY
//
//        val thresholdX = threasholdWindowSize
//        val thresholdY = threasholdWindowSize
//
//        Log.e("tracking_point", String.format("%s, %s", centerX.toString(), centerY.toString()))
//        Log.e("delta", String.format("%s, %s", deltaX.toString(), deltaY.toString()))
//
//        when {
//            deltaX < -thresholdX -> {
//                sendCommand("left");
//                return "left";
//            }
//
//            deltaX > thresholdX -> {
//                sendCommand("right")
//                return "right"
//            }
//
//            deltaY < -thresholdY -> {
//                sendCommand("forward")
//                return "forward"
//            } // person is far (upper side)
//            deltaY > thresholdY -> {
//                sendCommand("backward")
//                return "backward"
//            } // person is too close (bottom side)
//            else -> {
//                sendCommand("stop")
//                return "stop"
//            }
//        }
//    }


    private fun sendMoveCommand(predicted: Pair<Float, Float>, previewView: PreviewView): String {
        val centerX = predicted.first
        val centerY = predicted.second

        val screenCenterX = previewView.width / 2.0
        val screenCenterY = previewView.height / 2.0// Use the center of the preview.

        val deltaX = centerX - screenCenterX
        val deltaY = centerY - screenCenterY

        // Calculate the Euclidean distance
        val distance = sqrt(deltaX.pow(2) + deltaY.pow(2))
        val thresholdDistance = threasholdWindowSize // You can adjust this based on your needs

        Log.e("tracking_point", String.format("%s, %s", centerX.toString(), centerY.toString()))
        Log.e("delta", String.format("%s, %s", deltaX.toString(), deltaY.toString()))
        Log.e("distance", String.format("%s", distance.toString()))
        return when {
            distance < thresholdDistance -> {
                sendCommand("stop")
                "stop" // Person is within the threshold, stop moving
            }

            deltaX < -0.1f * previewView.width -> {
                sendCommand("left")
                "left" // Person is to the left of the center
            }

            deltaX > 0.1f * previewView.width -> {
                sendCommand("right")
                "right" // Person is to the right of the center
            }

            deltaY < -0.1f * previewView.height -> {
                sendCommand("forward")
                "forward" // Person is above the center (farther away)
            }
            deltaY > 0.1f * previewView.height -> {
                sendCommand("backward")
                "backward" // Person is below the center (closer)
            }

            else -> {
                sendCommand("stop")
                "stop"//Default action
            }
        }
    }

    // Helper function to calculate centroid from the ByteBuffer mask
    private fun calculateCentroid(
        bitmap: Bitmap,
        previewWidth: Int,
        previewHeight: Int
    ): Pair<Float, Float>? {
        var topX = -1.0
        var topY = Float.MAX_VALUE
        var personDetected = false

        var sumX = 0.0
        var sumY = 0.0
        var pixelCount = 0

        val outputWidth = bitmap.width
        val outputHeight = bitmap.height
        val scaleX = outputWidth.toFloat() / previewWidth
        val scaleY = outputHeight.toFloat() / previewHeight
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val maskPixelValue = bitmap[x, y]
                if (maskPixelValue == android.graphics.Color.argb(128, 0, 255, 0)) {
                    personDetected = true
                    sumX += x * scaleX
                    sumY += y * scaleY
                    pixelCount++
                }
            }
        }
        return if (pixelCount > 0) {
            Pair((sumX / pixelCount).toFloat(), (sumY / pixelCount).toFloat())
        } else {
            null // No person detected
        }
    }


    companion object {
        const val threasholdWindowSize: Float = 100f
    }

    override fun onError(error: String, errorCode: Int) {
        TODO("Not yet implemented")
    }

    override fun onResults(result: PersonSegmentation.ResultBundle) {
        var centroid: Pair<Float, Float>? = null;
        bitmap = results?.categoryMaskBitmap
        centroid = bitmap?.let { calculateCentroid(it, result.width, result.height) }
        Log.e(
            "centroid during detection",
            String.format(
                "frame count: %s, centroid: %s",
                frameCount.toString(),
                centroid.toString()
            )
        )
        if (centroid != null) {
            if (!trackerInitialized) {
                kalmanFilter.init(centroid.first, centroid.second)
                trackerInitialized = true
            } else {
                kalmanFilter.correct(centroid.first, centroid.second)
            }
        }

        var command: String = "stop"
        if (centroid != null && centroid.first != 0f && centroid.second != 0f && results != null) {
            command = sendMoveCommand(centroid, previewView)
        } else
            sendCommand("stop")
        lastCentroid = centroid
    }
}
