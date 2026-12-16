package com.duurg.autoreelscroller

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale

/**
 * User-consented, on-device screen OCR. It samples the screen at a low rate
 * and looks only for explicit end-screen words; it does not upload frames.
 */
class ScreenDetectionService : Service() {
    companion object {
        const val ACTION_START = "com.duurg.autoreelscroller.SCREEN_START"
        const val ACTION_STOP = "com.duurg.autoreelscroller.SCREEN_STOP"
        const val ACTION_END_DETECTED = "com.duurg.autoreelscroller.END_DETECTED"
        const val EXTRA_RESULT_CODE = "projection_result_code"
        const val EXTRA_RESULT_DATA = "projection_result_data"
        private const val CHANNEL_ID = "screen_detection"
        private const val NOTIFICATION_ID = 42
        private val END_WORDS = listOf(
            "watch again", "replay", "video has ended",
            "this video has ended", "try again"
        )
    }

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var worker: HandlerThread? = null
    private var workerHandler: Handler? = null
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private var endBroadcastSent = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_START) {
            startForeground(NOTIFICATION_ID, buildNotification())
            startCapture(intent)
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Video end detection", NotificationManager.IMPORTANCE_LOW)
            )
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Auto Reel Scroller")
            .setContentText("On-device end-screen detection is active")
            .setOngoing(true)
            .build()
    }

    private fun startCapture(intent: Intent) {
        if (projection != null) return
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        } ?: return stopSelf()

        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mediaProjection = manager.getMediaProjection(resultCode, data) ?: return stopSelf()
        projection = mediaProjection
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        worker = HandlerThread("screen-ocr").also { it.start() }
        workerHandler = Handler(worker!!.looper)
        reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        reader?.setOnImageAvailableListener({ source ->
            val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                analyzeImage(image)
            } finally {
                image.close()
            }
        }, workerHandler)

        mediaProjection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopCapture()
                stopSelf()
            }
        }, workerHandler)
        virtualDisplay = mediaProjection.createVirtualDisplay(
            "AutoReelScreen", width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader?.surface, null, workerHandler
        )
    }

    private fun analyzeImage(image: Image) {
        if (endBroadcastSent) return
        val plane = image.planes.firstOrNull() ?: return
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val paddedWidth = image.width + rowPadding / pixelStride
        val pixels = IntArray(paddedWidth * image.height)
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        for (y in 0 until image.height) {
            for (x in 0 until paddedWidth) {
                val index = y * rowStride + x * pixelStride
                if (index + 2 < bytes.size) {
                    val r = bytes[index].toInt() and 0xff
                    val g = bytes[index + 1].toInt() and 0xff
                    val b = bytes[index + 2].toInt() and 0xff
                    pixels[y * paddedWidth + x] = (0xff shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, paddedWidth, image.height, Bitmap.Config.ARGB_8888)
            .let { padded -> Bitmap.createBitmap(padded, 0, 0, image.width, image.height) }
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                val text = result.text.lowercase(Locale.ROOT)
                if (END_WORDS.any { text.contains(it) }) {
                    endBroadcastSent = true
                    sendBroadcast(Intent(ACTION_END_DETECTED).setPackage(packageName))
                }
            }
            .addOnCompleteListener { bitmap.recycle() }
    }

    private fun stopCapture() {
        virtualDisplay?.release()
        virtualDisplay = null
        reader?.close()
        reader = null
        projection?.stop()
        projection = null
        worker?.quitSafely()
        worker = null
        workerHandler = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
        else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        if (::recognizer.isInitialized) recognizer.close()
    }

    override fun onDestroy() {
        stopCapture()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
