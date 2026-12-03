package app.olenemer.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.WindowManager
import app.olenemer.data.MockData
import app.olenemer.data.SettingsRepository

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var repo: SettingsRepository
    private var layout: OverlayLayout? = null
    private var toggleButton: FloatingControl? = null
    private var rosterVisible = true
    private var mode = OverlayMode.LOADING
    private var foregroundStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repo = SettingsRepository(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACTION_MODE -> intent.getStringExtra(EXTRA_MODE)?.let { mode = OverlayMode.valueOf(it) }
        }
        startForegroundOnce()
        ensureOverlay()
        ensureControls()
        render()
        running = true
        return START_NOT_STICKY
    }

    private fun startForegroundOnce() {
        if (foregroundStarted) return
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Оверлей", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 0, intent(this, ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Оленемер")
            .setContentText("Оверлей активен")
            .setOngoing(true)
            .addAction(0, "Остановить", stop)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
        foregroundStarted = true
    }

    private fun ensureOverlay() {
        if (layout != null) return
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        val v = OverlayLayout(this)
        wm.addView(v, lp)
        layout = v
    }

    private fun ensureControls() {
        if (toggleButton != null) return
        val size = (58 * resources.displayMetrics.density).toInt()
        val button = FloatingControl(this, FloatingControl.Type.PEOPLE) {
            rosterVisible = !rosterVisible
            toggleButton?.setType(if (rosterVisible) FloatingControl.Type.PEOPLE else FloatingControl.Type.EYE)
            render()
        }
        val lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = android.view.Gravity.TOP or android.view.Gravity.LEFT
            x = (resources.displayMetrics.widthPixels * 0.27f).toInt()
            y = (resources.displayMetrics.heightPixels * 0.075f).toInt()
        }
        wm.addView(button, lp)
        toggleButton = button
    }

    private fun render() {
        val v = layout ?: return
        if (mode == OverlayMode.HIDDEN || !rosterVisible) {
            v.visibility = android.view.View.GONE
            return
        }
        v.visibility = android.view.View.VISIBLE
        // TODO: вместо моков — результат OCR + StatsProvider
        v.render(mode, MockData.allies, MockData.enemies, repo.load())
    }

    override fun onDestroy() {
        layout?.let { runCatching { wm.removeView(it) } }
        toggleButton?.let { runCatching { wm.removeView(it) } }
        layout = null
        toggleButton = null
        running = false
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "app.olenemer.START"
        const val ACTION_STOP = "app.olenemer.STOP"
        const val ACTION_MODE = "app.olenemer.MODE"
        const val ACTION_REFRESH = "app.olenemer.REFRESH"
        const val EXTRA_MODE = "mode"
        private const val CHANNEL = "overlay"
        private const val NOTIF_ID = 1

        @Volatile var running = false

        fun intent(ctx: Context, action: String, mode: OverlayMode? = null): Intent =
            Intent(ctx, OverlayService::class.java).setAction(action).apply {
                if (mode != null) putExtra(EXTRA_MODE, mode.name)
            }
    }
}
