package com.codemarket.sacudime

import android.app.*
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.os.*
import androidx.core.app.NotificationCompat
import kotlin.math.sqrt

class ShakeService : Service(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var lastShake = 0L
    private var shakeCount = 0
    private var firstShakeAt = 0L
    private var lastActionAt = 0L
    private var wakeLock: PowerManager.WakeLock? = null

    private val prefs by lazy { getSharedPreferences("sacudime", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private val resetCount = Runnable { shakeCount = 0 }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createChannel()
        startForeground(NOTIFICATION_ID, notification())
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        accelerometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        // Mantiene CPU disponible mientras el usuario deja activa la vigilancia.
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Sacudime:ShakeDetection")
        wakeLock?.acquire(8 * 60 * 60 * 1000L)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
        val magnitude = sqrt(x*x + y*y + z*z)
        val threshold = 12.0f + (80 - prefs.getInt("sensitivity", 35)) * 0.10f
        val now = SystemClock.elapsedRealtime()
        if (magnitude > threshold && now - lastShake > 650) {
            lastShake = now
            if (shakeCount == 0) firstShakeAt = now
            shakeCount++
            handler.removeCallbacks(resetCount)
            handler.postDelayed(resetCount, 1100)
            if (shakeCount >= 3) {
                executeAction(prefs.getString("action_3", "none") ?: "none")
                shakeCount = 0
            } else if (shakeCount == 2 && now - firstShakeAt < 900) {
                // Wait briefly for a possible third shake.
                handler.removeCallbacks(resetCount)
                handler.postDelayed({
                    if (shakeCount == 2) executeAction(prefs.getString("action_2", "none") ?: "none")
                    shakeCount = 0
                }, 500)
            } else if (shakeCount == 1) {
                handler.postDelayed({
                    if (shakeCount == 1) executeAction(prefs.getString("action_1", "none") ?: "none")
                    if (shakeCount == 1) shakeCount = 0
                }, 650)
            }
        }
    }

    private fun executeAction(action: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastActionAt < 900) return
        lastActionAt = now
        when (action) {
            "torch" -> toggleTorch()
            "camera" -> notifyToOpen(Intent("android.media.action.IMAGE_CAPTURE"), "Tocá para abrir la cámara")
            "app" -> {
                val pkg = prefs.getString("app_package", "") ?: ""
                val launch = if (pkg.isNotBlank()) packageManager.getLaunchIntentForPackage(pkg) else null
                if (launch != null) notifyToOpen(launch, "Tocá para abrir la aplicación elegida")
                else showMessage("No se encontró la app. Revisá el nombre de paquete.")
            }
        }
    }

    private fun toggleTorch() {
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { cameraManager.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            if (cameraId == null) { showMessage("Este celular no tiene flash disponible"); return }
            val current = prefs.getBoolean("torch_on", false)
            cameraManager.setTorchMode(cameraId, !current)
            prefs.edit().putBoolean("torch_on", !current).apply()
        } catch (_: Exception) {
            showMessage("No se pudo controlar la linterna")
        }
    }

    private fun notifyToOpen(intent: Intent, message: String) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(this, 42, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Sacudime")
            .setContentText(message)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(2, n)
    }

    private fun showMessage(message: String) {
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Sacudime")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(3, n)
    }

    private fun notification(): Notification {
        val stop = PendingIntent.getService(
            this, 1, Intent(this, ShakeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_rotate)
            .setContentTitle("Sacudime está vigilando")
            .setContentText("Sacudí el celular para ejecutar tus acciones")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Detener", stop)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Vigilancia Sacudime", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onDestroy() {
        sensorManager.unregisterListener(this)
        handler.removeCallbacksAndMessages(null)
        wakeLock?.let { if (it.isHeld) it.release() }
        isRunning = false
        super.onDestroy()
    }
    override fun onBind(intent: Intent?) = null

    companion object {
        const val CHANNEL_ID = "sacudime_watch"
        const val NOTIFICATION_ID = 1
        const val ACTION_STOP = "com.codemarket.sacudime.STOP"
        @Volatile var isRunning = false
    }
}
