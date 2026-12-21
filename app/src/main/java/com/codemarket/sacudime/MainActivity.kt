package com.codemarket.sacudime

import android.Manifest
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("sacudime", MODE_PRIVATE) }
    private lateinit var status: TextView
    private lateinit var monitor: TextView
    private lateinit var sensitivity: SeekBar
    private lateinit var sensitivityText: TextView
    private lateinit var actions: List<Spinner>
    private lateinit var appSpinner: Spinner
    private var apps: List<Pair<String, String>> = emptyList()
    private val navy = 0xff05163e.toInt()
    private val blue = 0xff0069eb.toInt()
    private val yellow = 0xffffcd00.toInt()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ShakeService.ACTION_PROGRESS) {
                monitor.text = intent.getStringExtra(ShakeService.EXTRA_MESSAGE) ?: "Esperando movimientos"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermission()
        buildUi()
    }

    override fun onStart() {
        super.onStart()
        val f = IntentFilter(ShakeService.ACTION_PROGRESS)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(receiver, f)
    }

    override fun onStop() {
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
        }
    }

    private fun buildUi() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 28)
            setBackgroundColor(navy)
        }
        scroll.addView(root)
        root.addView(TextView(this).apply {
            text = "Sacu"; textSize = 38f; setTextColor(-1); gravity = Gravity.CENTER
            setPadding(0, 16, 0, 0)
        })
        root.addView(TextView(this).apply {
            text = "dime"; textSize = 38f; setTextColor(yellow); gravity = Gravity.CENTER
            setPadding(0, 0, 0, 8)
        })
        root.addView(TextView(this).apply {
            text = "MOVÉ TU CELULAR. ACTIVÁ TU MUNDO."
            textSize = 13f; setTextColor(-1); gravity = Gravity.CENTER
            setPadding(0, 0, 0, 18)
        })

        status = label("● VIGILANCIA DETENIDA", 17f, navy, true)
        panel(root).addView(status)
        val start = button("▶ ACTIVAR VIGILANCIA", yellow, navy) {
            save()
            ContextCompat.startForegroundService(this, Intent(this, ShakeService::class.java))
            refreshStatus(true)
        }
        root.addView(start)
        root.addView(button("Ⅱ DETENER VIGILANCIA", 0xff193970.toInt(), -1) {
            stopService(Intent(this, ShakeService::class.java)); refreshStatus(false)
        })

        val config = panel(root)
        config.addView(label("PERSONALIZÁ TUS SACUDIDAS", 19f, navy, true))
        config.addView(label("Una sola sacudida no activa ninguna acción. Configurá secuencias de 2, 3 o 4.", 13f, 0xff333333.toInt()))
        val actionNames = listOf("Linterna", "Cámara", "Aplicación elegida", "No hacer nada")
        val actionKeys = listOf("torch", "camera", "app", "none")
        val sp = mutableListOf<Spinner>()
        for (n in 2..4) {
            config.addView(label("$n sacudidas", 15f, navy, true))
            val s = Spinner(this)
            s.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, actionNames)
            val saved = prefs.getString("action_$n", listOf("torch", "camera", "app")[n-2])
            s.setSelection(actionKeys.indexOf(saved).coerceAtLeast(0))
            config.addView(s)
            sp.add(s)
        }
        actions = sp

        config.addView(label("APLICACIÓN QUE QUERÉS ABRIR", 14f, navy, true))
        apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            .filter { it.second != packageName }.distinctBy { it.second }.sortedBy { it.first.lowercase() }
        appSpinner = Spinner(this)
        appSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            if (apps.isEmpty()) listOf("No se encontraron aplicaciones") else apps.map { it.first })
        val old = prefs.getString("app_package", "")
        val idx = apps.indexOfFirst { it.second == old }
        if (idx >= 0) appSpinner.setSelection(idx)
        config.addView(appSpinner)

        config.addView(label("MONITOR EN VIVO", 15f, navy, true))
        monitor = label("Esperando movimientos · se requieren 2, 3 o 4", 14f, -1, true)
        monitor.setBackgroundColor(navy)
        monitor.gravity = Gravity.CENTER
        monitor.setPadding(12, 18, 12, 18)
        config.addView(monitor)

        config.addView(label("SENSIBILIDAD", 15f, navy, true))
        sensitivityText = label("", 13f, blue, true)
        config.addView(sensitivityText)
        sensitivity = SeekBar(this).apply {
            max = 100; progress = prefs.getInt("sensitivity", 55)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, value: Int, fromUser: Boolean) { updateSensitivityLabel(value) }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        config.addView(sensitivity)
        updateSensitivityLabel(sensitivity.progress)
        config.addView(button("✓ GUARDAR CONFIGURACIÓN", blue, -1) {
            save(); Toast.makeText(this, "Configuración guardada", Toast.LENGTH_SHORT).show()
        })

        val settings = panel(root)
        settings.addView(label("PERMISOS PARA MANTENER SACUDIME ACTIVA", 17f, navy, true))
        settings.addView(label("Estos accesos ayudan a que Xiaomi no cierre el servicio en segundo plano. Debés confirmar los cambios en Android.", 13f, 0xff333333.toInt()))
        settings.addView(button("🔋 QUITAR RESTRICCIONES DE BATERÍA", blue, -1) { requestBatteryExemption() })
        settings.addView(button("⚙ CONFIGURAR INICIO AUTOMÁTICO", blue, -1) { openAutoStartSettings() })
        settings.addView(label("Estado de batería: ${batteryState()}", 12f, navy))
        settings.addView(label("En Xiaomi: Seguridad → Permisos → Inicio automático. Activá Sacudime si aparece en la lista.", 12f, navy))

        val help = panel(root)
        help.addView(label("¿CÓMO SE USA?", 17f, navy, true))
        help.addView(label("1. Elegí una acción para 2, 3 o 4 sacudidas.\n2. Activá la vigilancia.\n3. Probá los movimientos y mirá el monitor.\n4. Ajustá la sensibilidad si detecta de más o de menos.\n\nLa cámara y otras aplicaciones pueden estar limitadas por Android cuando el teléfono está bloqueado. Sacudime no puede saltar el PIN, patrón o huella.", 13f, navy))
        help.addView(label("CodeMarket · WhatsApp 2615117220", 14f, blue, true).apply {
            setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/5492615117220"))) }
        })
        setContentView(scroll)
    }

    private fun panel(parent: LinearLayout): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            setBackgroundColor(0xfff4f7ff.toInt())
        }
        val lp = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12; bottomMargin = 4 }
        parent.addView(box, lp)
        return box
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 6, 0, 6)
        }

    private fun button(value: String, bg: Int, fg: Int, action: () -> Unit) =
        Button(this).apply {
            text = value; textSize = 14f; setTextColor(fg); setBackgroundColor(bg)
            setOnClickListener { action() }
        }

    private fun updateSensitivityLabel(v: Int) {
        sensitivityText.text = when {
            v < 34 -> "Fuerte · necesita un movimiento marcado"
            v < 68 -> "Normal · movimiento natural"
            else -> "Suave · reconoce movimientos moderados"
        }
    }

    private fun save() {
        val keys = listOf("torch", "camera", "app", "none")
        val e = prefs.edit()
        actions.forEachIndexed { i, s -> e.putString("action_${i+2}", keys[s.selectedItemPosition]) }
        e.putString("app_package", apps.getOrNull(appSpinner.selectedItemPosition)?.second ?: "")
        e.putInt("sensitivity", sensitivity.progress)
        e.apply()
    }

    private fun refreshStatus(force: Boolean? = null) {
        val active = force ?: ShakeService.isRunning
        status.text = if (active) "● VIGILANCIA ACTIVADA" else "● VIGILANCIA DETENIDA"
        status.setTextColor(if (active) 0xff008040.toInt() else 0xffa04000.toInt())
    }

    private fun batteryState(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return "No requiere excepción"
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        return if (pm.isIgnoringBatteryOptimizations(packageName)) "Sin restricciones de optimización" else "Optimización activa"
    }

    private fun requestBatteryExemption() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            Toast.makeText(this, "Esta opción no está disponible en esta versión de Android", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(Uri.parse("package:$packageName"))
            startActivity(i)
        } catch (_: Exception) {
            try { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            catch (_: Exception) { openAppSettings() }
        }
    }

    private fun openAutoStartSettings() {
        // Xiaomi/MIUI: el nombre de la actividad puede variar según la versión.
        val candidates = listOf(
            Intent().setComponent(ComponentName("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity")),
            Intent().setComponent(ComponentName("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"))
        )
        for (i in candidates) {
            try { startActivity(i); return } catch (_: Exception) {}
        }
        openAppSettings()
        Toast.makeText(this, "Si no aparece Inicio automático: abrí Seguridad → Permisos → Inicio automático.", Toast.LENGTH_LONG).show()
    }

    private fun openAppSettings() {
        try { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
        catch (_: Exception) {}
    }
}
