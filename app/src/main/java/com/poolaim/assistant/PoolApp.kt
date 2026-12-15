package com.poolaim.assistant

import android.app.Application
import android.util.Log
import org.opencv.android.OpenCVLoader

class PoolApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Native OpenCV library must be loaded before any Mat() is created.
        val ok = OpenCVLoader.initLocal()
        Log.i("PoolAim", "OpenCV init: $ok")
    }
}
