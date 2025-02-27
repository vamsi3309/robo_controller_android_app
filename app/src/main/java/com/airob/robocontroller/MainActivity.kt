package com.airob.robocontroller

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.airob.robocontroller.Command
import com.airob.robocontroller.RetrofitClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ControlUI()
        }
    }

    @Composable
    fun ControlUI() {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(onClick = { sendCommand("forward") }) {
                Text("Move Forward")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row {
                Button(onClick = { sendCommand("left") }) {
                    Text("Left")
                }
                Spacer(modifier = Modifier.width(16.dp))
                Button(onClick = { sendCommand("right") }) {
                    Text("Right")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { sendCommand("backward") }) {
                Text("Move Backward")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { sendCommand("stop") }) {
                Text("Stop")
            }
        }
    }

    private fun sendCommand(command: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                RetrofitClient.apiService.sendCommand(Command(command))
            } catch (e: Exception) {
                e.printStackTrace()
                runOnUiThread {
                    Toast.makeText(this@MainActivity, "Failed to send command", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
