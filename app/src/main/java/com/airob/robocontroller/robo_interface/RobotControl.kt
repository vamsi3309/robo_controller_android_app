package com.airob.robocontroller.robo_interface

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class RobotControl {
    fun sendCommand(command: String) {
        Log.e("Robot Command", command)
//        CoroutineScope(Dispatchers.IO).launch {
//            try {
//                RetrofitClient.apiService.sendCommand(Command(command))
//            } catch (e: Exception) {
//                e.printStackTrace()
//            }
//        }
    }
}