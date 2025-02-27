package com.airob.robocontroller

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import androidx.navigation.compose.*
import androidx.navigation.compose.rememberNavController
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppNavigation()
        }
    }
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    NavHost(navController, startDestination = "control") {
        composable("control") { ControlUI(navController) }
        composable("camera") { PhoneCameraUI(navController) }
    }
}

@Composable
fun ControlUI(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val context = LocalContext.current
        Button(onClick = { sendCommand("forward", context) }) { Text("Move Forward") }
        Spacer(modifier = Modifier.height(16.dp))
        Row {
            Button(onClick = { sendCommand("left", context) }) { Text("Left") }
            Spacer(modifier = Modifier.width(16.dp))
            Button(onClick = { sendCommand("right", context) }) { Text("Right") }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = { sendCommand("backward", context) }) { Text("Move Backward") }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = { sendCommand("stop", context) }) { Text("Stop") }
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = { navController.navigate("camera") }) { Text("Use Phone Camera") }
    }
}

@Composable
fun PhoneCameraUI(navController: NavController) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Back Camera Feed")
        Spacer(modifier = Modifier.height(16.dp))

        CameraPreview() // Only opens the back camera

        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = { navController.navigate("control") }) {
            Text("Back to Control")
        }
    }
}

@Composable
fun CameraPreview() {
    val lifecycleOwner = LocalContext.current as LifecycleOwner

    AndroidView(
        factory = { ctx ->
            androidx.camera.view.PreviewView(ctx).apply {
                val cameraProviderFuture: ListenableFuture<ProcessCameraProvider> =
                    ProcessCameraProvider.getInstance(ctx)

                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()

                    // Ensure all previous bindings are cleared before binding again
                    cameraProvider.unbindAll()

                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(surfaceProvider)
                    }

                    val cameraSelector = CameraSelector.Builder()
                        .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                        .build()

                    try {
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview
                        )
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }, ContextCompat.getMainExecutor(ctx))
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}



    private fun sendCommand(command: String, context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                RetrofitClient.apiService.sendCommand(Command(command))
            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, "Failed to send command: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }




