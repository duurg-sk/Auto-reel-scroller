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
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

class AutoScrollAccessibilityService : AccessibilityService() {
    companion object {
        const val ACTION_START = "com.duurg.autoreelscroller.START"
        const val ACTION_STOP = "com.duurg.autoreelscroller.STOP"
        private val SUPPORTED_PACKAGES = setOf(
            "com.google.android.youtube", "com.instagram.android",
            "com.zhiliaoapp.musically", "com.facebook.katana"
        )
        private val END_SCREEN_HINTS = listOf(
            "replay", "watch again", "video has ended",
            "this video is no longer available", "you've reached the end"
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var receiverRegistered = false
    private var intervalMs = 20_000L
    private var activePackage: String? = null
    private var endScreenDetected = false

    private val controlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_START -> {
                    intervalMs = intent.getIntExtra("interval_seconds", 20).coerceIn(5, 60) * 1000L
                    startScrolling()
                }
                ACTION_STOP -> stopScrolling()
                ScreenDetectionService.ACTION_END_DETECTED -> {
                    endScreenDetected = true
                    handler.removeCallbacks(scrollTask)
                    running = false
                    sendBroadcast(Intent("com.duurg.autoreelscroller.STATUS").setPackage(packageName)
                        .putExtra("message", "End screen detected — auto-scroll paused"))
                }
            }
        }
    }

    private val scrollTask = object : Runnable {
        override fun run() {
            if (!running) return
            if (activePackage in SUPPORTED_PACKAGES && !endScreenDetected) performSwipe()
            handler.postDelayed(this, intervalMs)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(ACTION_START)
                addAction(ACTION_STOP)
                addAction(ScreenDetectionService.ACTION_END_DETECTED)
            }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(controlReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            else {
                @Suppress("DEPRECATION")
                registerReceiver(controlReceiver, filter)
            }
            receiverRegistered = true
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val currentEvent = event ?: return
        activePackage = currentEvent.packageName?.toString()
        if (activePackage !in SUPPORTED_PACKAGES) {
            endScreenDetected = false
            return
        }
        if (currentEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            currentEvent.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (containsEndScreenHint(rootInActiveWindow, 0)) {
                endScreenDetected = true
                running = false
                handler.removeCallbacks(scrollTask)
            }
        }
    }

    private fun containsEndScreenHint(node: AccessibilityNodeInfo?, depth: Int): Boolean {
        if (node == null || depth > 12) return false
        val text = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
            .joinToString(" ").lowercase(Locale.ROOT)
        if (END_SCREEN_HINTS.any { text.contains(it) }) return true
        for (i in 0 until node.childCount) {
            if (containsEndScreenHint(node.getChild(i), depth + 1)) return true
        }
        return false
    }

    override fun onInterrupt() = stopScrolling()

    private fun startScrolling() {
        running = true
        endScreenDetected = false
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
        val path = Path().apply {
            moveTo(x, metrics.heightPixels * 0.78f)
            lineTo(x, metrics.heightPixels * 0.25f)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 350))
            .build()
        dispatchGesture(gesture, null, null)
    }

    override fun onDestroy() {
        stopScrolling()
        if (receiverRegistered) {
            try { unregisterReceiver(controlReceiver) } catch (_: IllegalArgumentException) {}
            receiverRegistered = false
        }
        super.onDestroy()
    }
}
