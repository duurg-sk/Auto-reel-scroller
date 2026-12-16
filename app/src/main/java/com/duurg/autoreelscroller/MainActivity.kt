package com.duurg.autoreelscroller

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {
    companion object { private const val REQUEST_SCREEN_CAPTURE = 7001 }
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
                text = value
                textSize = size
                setTextColor(color)
                if (bold) setTypeface(null, Typeface.BOLD)
                setPadding(0, 12, 0, 12)
            }

        root.addView(text("AUTO REEL SCROLLER", 25f, 0xFFFFFFFF.toInt(), true))
        root.addView(text("Hybrid end-screen detection with on-device OCR", 15f, 0xFFB8C7D9.toInt()))
        root.addView(text("Fallback swipe interval", 17f, 0xFFFFFFFF.toInt(), true))
        intervalLabel = text("$intervalSeconds seconds", 22f, 0xFF63D6B0.toInt(), true)
        root.addView(intervalLabel)
        val seek = SeekBar(this).apply { max = 55; progress = 15 }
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

        root.addView(Button(this).apply {
            text = "Enable Accessibility Service"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text = "START HYBRID AUTO SCROLL"
            setOnClickListener {
                sendControl(AutoScrollAccessibilityService.ACTION_START)
                stateLabel.text = "Status: requesting screen detection permission…"
                val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_SCREEN_CAPTURE)
            }
        })
        root.addView(Button(this).apply {
            text = "STOP"
            setOnClickListener {
                sendControl(AutoScrollAccessibilityService.ACTION_STOP)
                stopScreenDetection()
                stateLabel.text = "Status: stopped"
            }
        })
        root.addView(text(
            "How it works\n• Accessibility checks visible UI text for end-screen labels.\n• Optional screen capture runs local OCR on sampled frames to find “Replay” or “Watch again”.\n• A timer is the fallback when no end cue is exposed.\n• Detection pauses scrolling when a cue is found.",
            14f, 0xFFB8C7D9.toInt()
        ))
        root.addView(text(
            "Screen capture requires your approval each time and shows an Android foreground notification. Frames are processed on-device and never uploaded. OCR can still miss end screens or match ordinary text; there is no guaranteed end-of-video signal in YouTube Shorts or other feeds.",
            13f, 0xFFFFD18A.toInt()
        ))
        setContentView(root)
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_SCREEN_CAPTURE) return
        if (resultCode == RESULT_OK && data != null) {
            val service = Intent(this, ScreenDetectionService::class.java).apply {
                action = ScreenDetectionService.ACTION_START
                putExtra(ScreenDetectionService.EXTRA_RESULT_CODE, resultCode)
                putExtra(ScreenDetectionService.EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
            stateLabel.text = "Status: running · visual detection active"
        } else {
            stateLabel.text = "Status: timer + accessibility only (screen capture declined)"
        }
    }

    private fun sendControl(action: String) {
        sendBroadcast(Intent(action).setPackage(packageName)
            .putExtra("interval_seconds", intervalSeconds))
    }

    private fun stopScreenDetection() {
        startService(Intent(this, ScreenDetectionService::class.java).setAction(ScreenDetectionService.ACTION_STOP))
    }
}
