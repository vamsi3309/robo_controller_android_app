package com.airob.robocontroller

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import java.util.concurrent.Executors
import androidx.core.view.WindowCompat
import com.airob.robocontroller.robo_interface.RobotControl
import com.airob.robocontroller.ui.theme.Pink40
import com.airob.robocontroller.ui.theme.Pink80
import com.airob.robocontroller.ui.theme.Purple40
import com.airob.robocontroller.ui.theme.Purple80
import com.airob.robocontroller.ui.theme.PurpleGrey40
import com.airob.robocontroller.ui.theme.PurpleGrey80


class MainActivity : ComponentActivity(), OverlayResultListener{
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val REQUEST_CODE_PERMISSIONS = 10
    private val REQUIRED_PERMISSIONS = arrayOf(Manifest.permission.CAMERA)
    private var lastCommand = "stop"
    private var robotControl: RobotControl = RobotControl()
    private var overlayResult: Overlay.OverlayResult? by mutableStateOf(null)
    private val overlay: Overlay = Overlay()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MyApplicationTheme {
                // A surface container using the 'background' color from the theme
                Surface(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val navController = rememberNavController()
                    val context = LocalContext.current
                    Box(modifier = Modifier.fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = "control"
                        ) {
                            composable("control") {
                                Log.d("MainActivity", "ManualControllerFragment composable called")
                                ControlUI(navController)
                            }
                            composable("automatic_controller") {
                                Log.d("MainActivity", "AutomaticControllerFragment composable called")
                                AutomaticController()
                            }

                        }
                    }
                    if (!allPermissionsGranted()) {
                        ActivityCompat.requestPermissions(
                            this@MainActivity,
                            REQUIRED_PERMISSIONS,
                            REQUEST_CODE_PERMISSIONS
                        )
                    }
                }
            }
        }


    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }


    private val DarkColorScheme = darkColorScheme(
        primary = Purple80,
        secondary = PurpleGrey80,
        tertiary = Pink80
    )

    private val LightColorScheme = lightColorScheme(
        primary = Purple40,
        secondary = PurpleGrey40,
        tertiary = Pink40
    )

    @Composable
    fun MyApplicationTheme(
        darkTheme: Boolean = isSystemInDarkTheme(),
        // Dynamic color is available on Android 12+
        dynamicColor: Boolean = true,
        content: @Composable () -> Unit
    ) {
        val colorScheme = when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as Activity).window
                window.statusBarColor = colorScheme.primary.toArgb()
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = darkTheme
            }
        }

        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }

    val Typography = Typography(
        bodyLarge = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.5.sp
        )
    )

    val Shapes = Shapes(
        small = RoundedCornerShape(4.dp),
        medium = RoundedCornerShape(4.dp),
        large = RoundedCornerShape(0.dp)
    )

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    fun ControlUI(navController: NavHostController) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(onClick = {
                robotControl.sendCommand("forward")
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
                                robotControl.sendCommand("left")
                            }

                            android.view.MotionEvent.ACTION_UP -> {
                                robotControl.sendCommand(lastCommand)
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
                                robotControl.sendCommand("right")
                            }

                            android.view.MotionEvent.ACTION_UP -> {
                                robotControl.sendCommand(lastCommand)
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
                robotControl.sendCommand("backward")
                lastCommand = "backward"
            }) {
                Text("Move Backward")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = {
                robotControl.sendCommand("stop")
                lastCommand = "stop"
            }) {
                Text("Stop")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { navController.navigate("automatic_controller") }) {
                Text("Automatic Controller")
            }
        }
    }

    @Composable
    fun AutomaticController() {
        Log.d("CameraUI", "CameraUI() called")
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val preview = Preview.Builder().build()
        val cameraSelector = CameraSelector.Builder()
            .requireLensFacing(CameraSelector.LENS_FACING_FRONT) // Changed to back camera
            .build()
        val imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        val previewView = remember { PreviewView(context) }
        val imageAnalyzer: MyImageAnalyzer = MyImageAnalyzer(this,  previewView)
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
                                imageAnalyzer.analyze(image)
                            } catch (e: Exception) {
                                Log.e("CameraUI", "Error processing image", e)
                                e.printStackTrace()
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
        
        // Cleanup when leaving the automatic controller screen
        DisposableEffect(Unit) {
            onDispose {
                Log.d("CameraUI", "AutomaticController disposed - cleaning up")
                imageAnalyzer.cleanup()
            }
        }
        Box(modifier = Modifier.fillMaxSize()){
            AndroidView(
                factory = { context ->
                    previewView.apply {
                        preview.setSurfaceProvider(surfaceProvider)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        if (overlayResult != null){
            if (overlayResult!!.bitmap != null){
                 overlay.OverlaySegmentation(overlayResult!!)
            } else {
                overlay.OverlaySegmentation(
                    Overlay.OverlayResult(previewView.bitmap,
                    overlayResult!!.people, overlayResult!!.command, overlayResult!!.targetPersonId))
            }
        }
        }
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

    companion object {
        const val threasholdWindowSize: Float = 200f
    }

    override fun updateResult(results: Overlay.OverlayResult) {
        runOnUiThread {
            overlayResult = results
        }
    }
}
