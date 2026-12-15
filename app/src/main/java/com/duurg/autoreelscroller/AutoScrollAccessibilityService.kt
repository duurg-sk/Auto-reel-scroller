package com.duurg.autoreelscroller

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

class AutoScrollAccessibilityService : AccessibilityService() {
    companion object {
        const val ACTION_START = "com.duurg.autoreelscroller.START"
        const val ACTION_STOP = "com.duurg.autoreelscroller.STOP"
    }

    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var intervalMs = 20_000L

    private val controlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_START -> {
                    intervalMs = (intent.getIntExtra("interval_seconds", 20).coerceIn(5, 60) * 1000L)
                    startScrolling()
                }
                ACTION_STOP -> stopScrolling()
            }
        }
    }

    private val scrollTask = object : Runnable {
        override fun run() {
            if (!running) return
            performSwipe()
            handler.postDelayed(this, intervalMs)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter().apply {
            addAction(ACTION_START)
            addAction(ACTION_STOP)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(controlReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(controlReceiver, filter)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Playback completion is not exposed consistently by third-party video apps.
    }

    override fun onInterrupt() = stopScrolling()

    private fun startScrolling() {
        running = true
        handler.removeCallbacks(scrollTask)
        handler.postDelayed(scrollTask, intervalMs)
    }

    private fun stopScrolling() {
        running = false
        handler.removeCallbacks(scrollTask)
    }

    private fun performSwipe() {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = metrics.heightPixels * 0.78f
        val endY = metrics.heightPixels * 0.25f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 350))
            .build()
        dispatchGesture(gesture, null, null)
    }

    override fun onDestroy() {
        stopScrolling()
        try { unregisterReceiver(controlReceiver) } catch (_: IllegalArgumentException) {}
        super.onDestroy()
    }
}
