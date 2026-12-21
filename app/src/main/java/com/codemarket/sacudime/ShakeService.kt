package com.codemarket.sacudime

import android.app.*
import android.content.*
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.*
import android.app.KeyguardManager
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
    private var sequenceStartedAt = 0L
    private var torchOn = false
    private val settle = Runnable { finishSequence() }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createChannels()
        startForeground(NOTIFICATION_ID, ongoingNotification())
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Sacudime:ShakeDetection")
        wakeLock?.acquire(4 * 60 * 60 * 1000L)
        torchOn = prefs.getBoolean("torch_on", false)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val magnitude = sqrt(event.values[0]*event.values[0] + event.values[1]*event.values[1] + event.values[2]*event.values[2])
        val sensitivity = prefs.getInt("sensitivity", 55).coerceIn(0, 100)
        val threshold = 16.5f - sensitivity * 0.055f
        val now = SystemClock.elapsedRealtime()
        val peak = magnitude >= threshold && lastMagnitude < threshold
        if (peak && now - lastShakeAt >= 320) {
            lastShakeAt = now
            if (shakeCount == 0 || now - sequenceStartedAt > 2600) {
                shakeCount = 0; sequenceStartedAt = now
            }
            shakeCount = (shakeCount + 1).coerceAtMost(4)
            sendProgress(shakeCount, "Movimiento $shakeCount/4 detectado")
            handler.removeCallbacks(settle)
            handler.postDelayed(settle, 1150)
        }
        lastMagnitude = magnitude
    }

    private fun sendProgress(count: Int, message: String) {
        sendBroadcast(Intent(ACTION_PROGRESS).setPackage(packageName)
            .putExtra(EXTRA_COUNT, count).putExtra(EXTRA_MESSAGE, message))
    }

    private fun finishSequence() {
        val count = shakeCount
        shakeCount = 0
        sendProgress(0, if (count in 2..4) "Secuencia completa: $count movimientos" else "Secuencia ignorada: se necesitan 2, 3 o 4")
        if (count !in 2..4) return
        when (prefs.getString("action_$count", "none")) {
            "torch" -> toggleTorch()
            "camera" -> openCamera()
            "app" -> openChosenApp()
        }
    }

    private fun toggleTorch() {
        try {
            val manager = getSystemService(CAMERA_SERVICE) as CameraManager
            val id = manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: run { postInfo("Este celular no tiene flash disponible"); return }
            torchOn = !torchOn
            manager.setTorchMode(id, torchOn)
            prefs.edit().putBoolean("torch_on", torchOn).apply()
        } catch (_: Exception) { postInfo("No se pudo controlar la linterna") }
    }

    private fun openCamera() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        try {
            if (!pm.isInteractive) {
                @Suppress("DEPRECATION")
                val wl = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "Sacudime:CameraWake")
                wl.acquire(5000)
                handler.postDelayed({ if (wl.isHeld) wl.release() }, 5000)
            }
            startActivity(Intent("android.media.action.IMAGE_CAPTURE").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            postInfo("Android bloqueó la apertura directa de la cámara. Desbloqueá el teléfono y abrila desde el aviso.")
            postOpenCameraNotification()
        }
    }

    private fun openChosenApp() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val keyguard = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        if (!pm.isInteractive || keyguard.isKeyguardLocked) {
            postInfo("Desbloqueá el teléfono para abrir la aplicación elegida")
            return
        }
        val pkg = prefs.getString("app_package", "") ?: ""
        if (pkg.isBlank()) { postInfo("Elegí primero una aplicación en Sacudime"); return }
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch == null) { postInfo("La aplicación elegida ya no está instalada"); return }
        try { launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(launch) }
        catch (_: Exception) { postInfo("Android no permitió abrir la aplicación") }
    }

    private fun postOpenCameraNotification() {
        val target = Intent("android.media.action.IMAGE_CAPTURE").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(this, 51, target, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, ACTION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Sacudime: cámara lista")
            .setContentText("Tocá para abrir la cámara")
            .setContentIntent(pending).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(OPEN_NOTIFICATION_ID, n)
    }

    private fun postInfo(message: String) {
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Sacudime")
            .setContentText(message).setAutoCancel(true).build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(OPEN_NOTIFICATION_ID + 1, n)
    }

    private fun ongoingNotification(): Notification {
        val stop = PendingIntent.getService(this, 1, Intent(this, ShakeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_rotate)
            .setContentTitle("Sacudime está vigilando")
            .setContentText("Detectando movimientos")
            .setOngoing(true).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "Detener", stop).build()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Vigilancia Sacudime", NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel(ACTION_CHANNEL_ID, "Acciones Sacudime", NotificationManager.IMPORTANCE_HIGH))
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (::sensorManager.isInitialized) sensorManager.unregisterListener(this)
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
        const val ACTION_PROGRESS = "com.codemarket.sacudime.PROGRESS"
        const val EXTRA_COUNT = "count"
        const val EXTRA_MESSAGE = "message"
        @Volatile var isRunning = false
        @Volatile var appIsVisible = false
    }
}
