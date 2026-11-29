package com.naol.chickenbot

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button

class BotService : Service() {

    // ====== SETTINGS (screen kee irratti sirreessi) ======
    // Lane tokkoon tokkoon x (0..1). Lane 1 = 1.01x, lane 2 = 1.05x ...
    // Lane 2 booda game screen scroll yoo godhe, lane itti aanu iddoo tokko ta'a.
    private val LANE_X = floatArrayOf(0.432f, 0.6125f)
    private val TAP_Y = 0.672f        // coin irra y
    private val MIN_PIXELS = 25       // konkolaata mulata'uuf gadi aanaa
    private val COOLDOWN_MS = 700L    // tap booda eegu
    // =====================================================

    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var wm: WindowManager? = null
    private var btn: Button? = null

    private val ht = HandlerThread("bot").apply { start() }
    private val handler = Handler(ht.looper)

    @Volatile private var running = false
    @Volatile private var lastTap = 0L
    @Volatile private var lane = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startFg()

        val code = intent?.getIntExtra("code", 0) ?: 0
        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>("data")
        if (data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mpm.getMediaProjection(code, data)
        projection?.registerCallback(object : MediaProjection.Callback() {}, handler)

        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm!!.defaultDisplay.getRealMetrics(dm)

        reader = ImageReader.newInstance(
            dm.widthPixels, dm.heightPixels, PixelFormat.RGBA_8888, 2
        )
        projection?.createVirtualDisplay(
            "bot", dm.widthPixels, dm.heightPixels, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader!!.surface, null, handler
        )
        reader!!.setOnImageAvailableListener({ r ->
            val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                process(img)
            } finally {
                img.close()
            }
        }, handler)

        showButton()
        return START_NOT_STICKY
    }

    private fun laneX(i: Int): Float = LANE_X[i.coerceAtMost(LANE_X.size - 1)]

    private fun process(img: Image) {
        if (!running) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTap < COOLDOWN_MS) return

        val p = img.planes[0]
        val x = laneX(lane)
        val res = Detector.scan(p.buffer, p.rowStride, p.pixelStride, img.width, img.height, x)

        // Strategy 1 (lane 1): konkolaata kamiyyuu gubbaa mulate -> tap
        // Strategy 2 (lane 2+): konkolaata diimaa qofa mulate -> tap
        val go = if (lane == 0) res.any >= MIN_PIXELS else res.red >= MIN_PIXELS
        if (go) {
            TapService.tap(x * img.width, TAP_Y * img.height)
            lastTap = now
            lane++
        }
    }

    private fun showButton() {
        val b = Button(this).apply {
            text = "START"
            setOnClickListener {
                running = !running
                lane = 0
                text = if (running) "STOP" else "START"
            }
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            y = 300
        }
        wm!!.addView(b, lp)
        btn = b
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("bot", "Bot", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "bot")
            .setContentTitle("Chicken Bot hojjachaa jira")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
        startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    }

    override fun onDestroy() {
        btn?.let { wm?.removeView(it) }
        reader?.close()
        projection?.stop()
        ht.quitSafely()
        super.onDestroy()
    }
}
