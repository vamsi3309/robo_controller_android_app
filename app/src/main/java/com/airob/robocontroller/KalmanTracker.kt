package com.airob.robocontroller

import org.opencv.core.*
import org.opencv.video.KalmanFilter

class KalmanTracker {
    private val kalman = KalmanFilter(4, 2, 0, CvType.CV_32F)
    private val state = Mat(4, 1, CvType.CV_32F)  // [x, y, dx, dy]
    private val measurement = Mat(2, 1, CvType.CV_32F)

    init {

        kalman._transitionMatrix = Mat.eye(4, 4, CvType.CV_32F)

        kalman._measurementMatrix = Mat.zeros(2, 4, CvType.CV_32F).also {
            it.put(0, 0, 1.0)
            it.put(1, 1, 1.0)
        }

        Core.setIdentity(kalman._processNoiseCov, Scalar(1e-2))
        Core.setIdentity(kalman._measurementNoiseCov, Scalar(1e-1))
        Core.setIdentity(kalman._errorCovPost, Scalar(1.0))
    }

    fun init(x: Float, y: Float){
        state.put(0, 0, x.toDouble(), y.toDouble(), 0.0, 0.0)
        kalman._statePost = state.clone()
    }

    fun predict(): Point {
        val prediction = kalman.predict()
        return Point(prediction[0, 0][0], prediction[1, 0][0])
    }

    fun correct(x: Float, y: Float): Point {
        measurement.put(0, 0, x.toDouble())
        measurement.put(1, 0, y.toDouble())
        val estimate = kalman.correct(measurement)
        return Point(estimate[0, 0][0], estimate[1, 0][0])
    }
}
