package com.codemarket.sacudime

import android.app.*
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.*
import androidx.core.app.NotificationCompat
import kotlin.math.sqrt

class ShakeService : Service(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var wakeLock: PowerManager.WakeLock? = null
    private val prefs by lazy { getSharedPreferences("sacudime", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private var shakeCount = 0
    private var lastShakeAt = 0L
    private var lastMagnitude = 0f
    private var torchOn = false
    private val settleAction = Runnable { finishShakeSequence() }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createChannel()
        startForeground(NOTIFICATION_ID, buildOngoingNotification())
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accelerometer != null) sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Sacudime:ShakeDetection")
        wakeLock?.acquire(4 * 60 * 60 * 1000L)
        torchOn = prefs.getBoolean("torch_on", false)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACTION_OPEN_CAMERA -> { openTarget(Intent("android.media.action.IMAGE_CAPTURE"), "No se pudo abrir la cámara") }
            ACTION_OPEN_APP -> { openSelectedApp() }
        }
        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
        val magnitude = sqrt(x*x + y*y + z*z)
        val threshold = 12.5f + (80 - prefs.getInt("sensitivity", 35)) * 0.075f
        val now = SystemClock.elapsedRealtime()
        // Detect a fresh impulse, then count all impulses in one quiet-window sequence.
        if (magnitude > threshold && lastMagnitude <= threshold * 0.78f && now - lastShakeAt > 220) {
            lastShakeAt = now
            shakeCount = (shakeCount + 1).coerceAtMost(5)
            handler.removeCallbacks(settleAction)
            handler.postDelayed(settleAction, 950)
        }
        lastMagnitude = magnitude
    }

    private fun finishShakeSequence() {
        val count = shakeCount
        shakeCount = 0
        if (count <= 0) return
        val action = prefs.getString("action_$count", "none") ?: "none"
        when (action) {
            "torch" -> toggleTorch()
            "camera" -> openTarget(Intent("android.media.action.IMAGE_CAPTURE"), "No se pudo abrir la cámara")
            "app" -> openSelectedApp()
        }
    }

    private fun toggleTorch() {
        try {
            val manager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (id == null) { postInfo("Este celular no tiene flash disponible"); return }
            torchOn = !torchOn
            manager.setTorchMode(id, torchOn)
            prefs.edit().putBoolean("torch_on", torchOn).apply()
        } catch (_: Exception) { postInfo("No se pudo controlar la linterna") }
    }

    private fun openSelectedApp() {
        val pkg = prefs.getString("app_package", "") ?: ""
        if (pkg.isBlank()) { postInfo("Elegí primero una aplicación en Sacudime"); return }
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch == null) { postInfo("La aplicación elegida ya no está instalada"); return }
        openTarget(launch, "No se pudo abrir la aplicación")
    }

    private fun openTarget(target: Intent, failure: String) {
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            // Android may allow this while Sacudime is visible; otherwise fall back to a user-tapped notification.
            startActivity(target)
        } catch (_: Exception) {
            postOpenNotification(target)
        }
        // If Android silently blocks a background launch, always provide a notification fallback too.
        if (!appIsVisible) postOpenNotification(target)
    }

    private fun postOpenNotification(target: Intent) {
        val isCamera = target.action == "android.media.action.IMAGE_CAPTURE"
        val pending = PendingIntent.getActivity(this, if (isCamera) 51 else 52, target,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, ACTION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Sacudime: acción lista")
            .setContentText(if (isCamera) "Tocá para abrir la cámara" else "Tocá para abrir la aplicación elegida")
            .setContentIntent(pending).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH).build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(OPEN_NOTIFICATION_ID, notification)
    }

    private fun postInfo(message: String) {
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Sacudime")
            .setContentText(message).setAutoCancel(true).build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(OPEN_NOTIFICATION_ID + 1, n)
    }

    private fun buildOngoingNotification(): Notification {
        val stop = PendingIntent.getService(this, 1,
            Intent(this, ShakeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_rotate)
            .setContentTitle("Sacudime está vigilando")
            .setContentText("Detectando sacudidas · Tocá Detener para pausar")
            .setOngoing(true).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "Detener", stop).build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Vigilancia Sacudime", NotificationManager.IMPORTANCE_LOW))
            manager.createNotificationChannel(NotificationChannel(ACTION_CHANNEL_ID, "Acciones de Sacudime", NotificationManager.IMPORTANCE_HIGH))
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        sensorManager.unregisterListener(this)
        wakeLock?.let { if (it.isHeld) it.release() }
        isRunning = false
        super.onDestroy()
    }
    override fun onBind(intent: Intent?) = null

    companion object {
        const val CHANNEL_ID = "sacudime_watch"
        const val ACTION_CHANNEL_ID = "sacudime_actions"
        const val NOTIFICATION_ID = 1001
        const val OPEN_NOTIFICATION_ID = 1002
        const val ACTION_STOP = "com.codemarket.sacudime.STOP"
        const val ACTION_OPEN_CAMERA = "com.codemarket.sacudime.OPEN_CAMERA"
        const val ACTION_OPEN_APP = "com.codemarket.sacudime.OPEN_APP"
        @Volatile var isRunning = false
        @Volatile var appIsVisible = false
    }
}
