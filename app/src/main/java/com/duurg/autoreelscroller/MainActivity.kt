package com.duurg.autoreelscroller

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {
    private var intervalSeconds = 20
    private lateinit var intervalLabel: TextView
    private lateinit var stateLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 40, 28, 28)
            setBackgroundColor(0xFF101820.toInt())
        }
        fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
            TextView(this).apply {
                text = value; textSize = size; setTextColor(color)
                if (bold) setTypeface(null, Typeface.BOLD)
                setPadding(0, 12, 0, 12)
            }
        root.addView(text("AUTO REEL SCROLLER", 25f, 0xFFFFFFFF.toInt(), true))
        root.addView(text("Automatic swipe assistant for Shorts and Reels", 15f, 0xFFB8C7D9.toInt()))
        root.addView(text("Scroll interval", 17f, 0xFFFFFFFF.toInt(), true))
        intervalLabel = text("$intervalSeconds seconds", 22f, 0xFF63D6B0.toInt(), true)
        root.addView(intervalLabel)
        val seek = SeekBar(this).apply {
            max = 55
            progress = 15
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                intervalSeconds = progress + 5
                intervalLabel.text = "$intervalSeconds seconds"
            }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        })
        root.addView(seek)
        stateLabel = text("Status: stopped", 16f, 0xFFFFFFFF.toInt())
        root.addView(stateLabel)
        val enable = Button(this).apply { text = "Enable Accessibility Service" }
        enable.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        root.addView(enable)
        val start = Button(this).apply { text = "START AUTO SCROLL" }
        start.setOnClickListener {
            sendControl(AutoScrollAccessibilityService.ACTION_START)
            stateLabel.text = "Status: running · every $intervalSeconds seconds"
        }
        root.addView(start)
        val stop = Button(this).apply { text = "STOP" }
        stop.setOnClickListener {
            sendControl(AutoScrollAccessibilityService.ACTION_STOP)
            stateLabel.text = "Status: stopped"
        }
        root.addView(stop)
        root.addView(text(
            "How to use\n1. Enable this app in Android Accessibility settings.\n2. Open YouTube Shorts or Instagram Reels.\n3. Return here, choose an interval and tap START.\n4. Switch back to the video app. Tap STOP here to end scrolling.",
            14f, 0xFFB8C7D9.toInt()
        ))
        root.addView(text(
            "Note: This first version uses timed swipes. It does not yet reliably know when a video has ended. Gestures may affect any app currently on screen while running.",
            13f, 0xFFFFD18A.toInt()
        ))
        setContentView(root)
    }

    private fun sendControl(action: String) {
        sendBroadcast(Intent(action).setPackage(packageName).putExtra("interval_seconds", intervalSeconds))
    }
}
