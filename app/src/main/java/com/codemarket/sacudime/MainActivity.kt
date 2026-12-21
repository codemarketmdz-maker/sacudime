package com.codemarket.sacudime

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.ComponentName
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("sacudime", MODE_PRIVATE) }
    private lateinit var status: TextView
    private lateinit var actionSpinners: List<Spinner>
    private lateinit var appSpinner: Spinner
    private lateinit var sensitivity: SeekBar
    private lateinit var sensitivityLabel: TextView
    private lateinit var startButton: Button
    private lateinit var movementMonitor: TextView
    private lateinit var movementDots: List<TextView>
    private var installedApps: List<InstalledApp> = emptyList()
    data class InstalledApp(val label: String, val packageName: String)

    private val navy = Color.rgb(5, 22, 62)
    private val blue = Color.rgb(0, 105, 235)
    private val yellow = Color.rgb(255, 205, 0)
    private val pale = Color.rgb(235, 243, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestPermissionsIfNeeded()
        buildScreen()
    }
    private val progressReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (intent?.action != ShakeService.ACTION_PROGRESS || !::movementMonitor.isInitialized) return
            val count = intent.getIntExtra(ShakeService.EXTRA_COUNT, 0)
            val message = intent.getStringExtra(ShakeService.EXTRA_MESSAGE) ?: "Esperando movimientos"
            movementMonitor.text = message
            movementDots.forEachIndexed { index, dot ->
                dot.alpha = if (index < count) 1f else 0.35f
                dot.animate().scaleX(if (index < count) 1.12f else 1f).scaleY(if (index < count) 1.12f else 1f).setDuration(150).start()
            }
        }
    }
    override fun onStart() {
        super.onStart(); ShakeService.appIsVisible = true
        val filter = IntentFilter(ShakeService.ACTION_PROGRESS)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(progressReceiver, filter, Context.RECEIVER_NOT_EXPORTED) else @Suppress("DEPRECATION") registerReceiver(progressReceiver, filter)
    }
    override fun onStop() {
        ShakeService.appIsVisible = false
        try { unregisterReceiver(progressReceiver) } catch (_: Exception) {}
        super.onStop()
    }
    override fun onResume() { super.onResume(); if (::status.isInitialized) updateStatus() }

    private fun requestPermissionsIfNeeded() {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) permissions.add(Manifest.permission.CAMERA)
        if (permissions.isNotEmpty()) ActivityCompat.requestPermissions(this, permissions.toTypedArray(), 41)
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int = 22, stroke: Int? = null): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat(); if (stroke != null) setStroke(dp(1), stroke)
    }
    private fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun animateIn(view: View, delay: Long = 0) {
        view.alpha = 0f; view.translationY = dp(14).toFloat()
        view.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(420)
            .setInterpolator(AccelerateDecelerateInterpolator()).start()
    }
    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(28))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(navy, Color.rgb(0, 83, 190)))
        }
        val scroll = ScrollView(this).apply { clipToPadding = false; addView(root) }

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.logo_sacudime); scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true; contentDescription = "Logo Sacudime"
        }
        root.addView(logo, LinearLayout.LayoutParams(-1, dp(205)))
        animateIn(logo)
        root.addView(text("MOVÉ TU CELULAR. ACTIVÁ TU MUNDO.", 13f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(2), 0, dp(14)) })

        val statusCard = card(Color.WHITE)
        status = text("●  VIGILANCIA DETENIDA", 16f, navy, true)
        statusCard.addView(status)
        statusCard.addView(text("Sacudime reconoce tus movimientos y ejecuta la acción que configuraste.", 13f, Color.DKGRAY).apply { setPadding(0, dp(6), 0, 0) })
        root.addView(statusCard); animateIn(statusCard, 80)

        startButton = Button(this).apply {
            text = "▶  ACTIVAR VIGILANCIA"; textSize = 16f; setTypeface(typeface, Typeface.BOLD)
            setTextColor(navy); background = rounded(yellow, 18)
            elevation = dp(5).toFloat()
            setOnClickListener {
                saveSettings()
                ContextCompat.startForegroundService(this@MainActivity, Intent(this@MainActivity, ShakeService::class.java))
                updateStatus(true)
                animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).withEndAction { animate().scaleX(1f).scaleY(1f).setDuration(120).start() }.start()
            }
        }
        root.addView(startButton, LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(12) })
        val stop = Button(this).apply {
            text = "Ⅱ  DETENER VIGILANCIA"; setTextColor(Color.WHITE); textSize = 14f
            background = rounded(Color.rgb(20, 55, 112), 18)
            setOnClickListener { stopService(Intent(this@MainActivity, ShakeService::class.java)); updateStatus(false) }
        }
        root.addView(stop, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })

        val config = card(Color.WHITE)
        config.addView(text("PERSONALIZÁ TUS SACUDIDAS", 18f, navy, true))
        config.addView(text("Elegí qué debe hacer el teléfono según cuántas veces lo movés.", 13f, Color.DKGRAY).apply { setPadding(0, dp(5), 0, dp(8)) })
        val actionLabels = listOf("Linterna · encender / apagar", "Cámara · abrir cámara", "Aplicación elegida", "No hacer nada")
        val actionValues = listOf("torch", "camera", "app", "none")
        val spinners = mutableListOf<Spinner>()
        for (i in 2..4) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val count = TextView(this).apply {
                text = "$i"; textSize = 18f; setTypeface(typeface, Typeface.BOLD); setTextColor(navy)
                gravity = Gravity.CENTER; background = rounded(yellow, 50)
            }
            row.addView(count, LinearLayout.LayoutParams(dp(38), dp(38)))
            row.addView(text("  sacudidas", 14f, navy, true), LinearLayout.LayoutParams(dp(100), -2))
            val spinner = Spinner(this)
            spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, actionLabels)
            val saved = prefs.getString("action_$i", if (i == 2) "torch" else if (i == 3) "camera" else "app")
            spinner.setSelection(actionValues.indexOf(saved).coerceAtLeast(0))
            row.addView(spinner, LinearLayout.LayoutParams(0, dp(48), 1f))
            config.addView(row); config.addView(divider())
            spinners.add(spinner)
        }
        actionSpinners = spinners

        config.addView(text("APLICACIÓN QUE QUERÉS ABRIR", 13f, navy, true).apply { setPadding(0, dp(10), 0, dp(3)) })
        installedApps = loadLaunchableApps()
        appSpinner = Spinner(this)
        val appNames = if (installedApps.isEmpty()) listOf("No se encontraron aplicaciones") else installedApps.map { it.label }
        appSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, appNames)
        val savedPkg = prefs.getString("app_package", "")
        val selected = installedApps.indexOfFirst { it.packageName == savedPkg }
        if (selected >= 0) appSpinner.setSelection(selected)
        config.addView(appSpinner, LinearLayout.LayoutParams(-1, dp(48)))

        config.addView(text("MONITOR EN VIVO", 14f, navy, true).apply { setPadding(0, dp(14), 0, dp(5)) })
        val monitorCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(12), dp(14), dp(12), dp(14))
            background = rounded(navy, 18)
        }
        movementMonitor = text("Esperando movimientos · se requieren 2, 3 o 4", 13f, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        monitorCard.addView(movementMonitor)
        val dotsRow = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0) }
        movementDots = (1..4).map { n ->
            TextView(this).apply {
                text = n.toString(); textSize = 18f; gravity = Gravity.CENTER; setTextColor(navy)
                background = rounded(yellow, 50); alpha = 0.35f
                dotsRow.addView(this, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(5); marginEnd = dp(5) })
            }
        }
        monitorCard.addView(dotsRow)
        config.addView(monitorCard)

        config.addView(text("SENSIBILIDAD DEL MOVIMIENTO", 14f, navy, true).apply { setPadding(0, dp(14), 0, 0) })
        sensitivityLabel = text("Suave · reconoce movimientos moderados", 12f, blue, true)
        config.addView(sensitivityLabel)
        sensitivity = SeekBar(this).apply {
            max = 100; progress = prefs.getInt("sensitivity", 55)
            progressTintList = android.content.res.ColorStateList.valueOf(blue)
            thumbTintList = android.content.res.ColorStateList.valueOf(yellow)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    sensitivityLabel.text = when {
                        value < 34 -> "Fuerte · necesita un movimiento marcado"
                        value < 68 -> "Normal · movimiento natural de muñeca"
                        else -> "Suave · reconoce movimientos moderados"
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        config.addView(sensitivity)
        config.addView(text("Probá distintos niveles hasta encontrar el que mejor responde a tu forma de mover el celular.", 12f, Color.DKGRAY))
        val save = Button(this).apply {
            text = "✓  GUARDAR CONFIGURACIÓN"; setTextColor(Color.WHITE); textSize = 14f
            background = rounded(blue, 16)
            setOnClickListener { saveSettings(); Toast.makeText(this@MainActivity, "Configuración guardada", Toast.LENGTH_SHORT).show(); pulse(this) }
        }
        config.addView(save, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(12) })
        root.addView(config); animateIn(config, 150)

        // Nueva tarjeta de ajustes del sistema, usando el mismo estilo de tarjetas y botones existente.
        val systemCard = card(Color.WHITE)
        systemCard.addView(text("PERMISOS DEL TELÉFONO", 17f, navy, true))
        systemCard.addView(text("Para que Sacudime pueda seguir vigilando con la pantalla apagada, revisá estas dos opciones del sistema.", 13f, Color.DKGRAY).apply { setPadding(0, dp(5), 0, dp(10)) })
        val batteryButton = Button(this).apply {
            text = "QUITAR RESTRICCIONES DE BATERÍA"; setTextColor(Color.WHITE); textSize = 13f
            background = rounded(blue, 16)
            setOnClickListener { openBatterySettings() }
        }
        systemCard.addView(batteryButton, LinearLayout.LayoutParams(-1, dp(50)))
        val autoButton = Button(this).apply {
            text = "CONFIGURAR INICIO AUTOMÁTICO"; setTextColor(Color.WHITE); textSize = 13f
            background = rounded(Color.rgb(20, 55, 112), 16)
            setOnClickListener { openAutoStartSettings() }
        }
        systemCard.addView(autoButton, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(8) })
        root.addView(systemCard); animateIn(systemCard, 190)

        val how = card(pale)
        how.addView(text("¿CÓMO SE USA?", 17f, navy, true))
        how.addView(step("1", "Elegí una acción para 2, 3 o 4 sacudidas. Una sola no activa nada."))
        how.addView(step("2", "Hacé cada movimiento separado; el monitor ilumina los números detectados."))
        how.addView(step("3", "Ajustá la sensibilidad: suave, normal o fuerte; guardá y activá."))
        how.addView(step("4", "Las otras aplicaciones solo se abren con pantalla encendida y teléfono desbloqueado."))
        root.addView(how); animateIn(how, 220)

        val footer = card(Color.WHITE).apply { gravity = Gravity.CENTER }
        footer.addView(text("DESARROLLADO POR", 11f, Color.DKGRAY, true))
        footer.addView(text("CodeMarket", 21f, navy, true).apply { setPadding(0, dp(3), 0, 0) })
        footer.addView(text("WhatsApp 2615117220", 15f, blue, true).apply {
            setPadding(0, dp(8), 0, 0)
            setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/5492615117220"))) }
        })
        footer.addView(text("Soporte y consultas · Tocá para escribir", 11f, Color.DKGRAY))
        root.addView(footer); animateIn(footer, 290)
        setContentView(scroll)
    }

    private fun openBatterySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            if (pm.isIgnoringBatteryOptimizations(packageName)) {
                Toast.makeText(this, "Sacudime ya está excluida del ahorro de batería", Toast.LENGTH_LONG).show()
                return
            }
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }

    private fun openAutoStartSettings() {
        Toast.makeText(this, "En Xiaomi, habilitá Sacudime en Inicio automático.", Toast.LENGTH_LONG).show()
        try {
            startActivity(Intent().setComponent(ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"
            )))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                Toast.makeText(this, "Abrí Seguridad > Permisos > Inicio automático y activá Sacudime.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun pulse(view: View) {
        view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(130).start()
        }.start()
    }
    private fun card(color: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(16))
        background = rounded(color, 22); elevation = dp(4).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
    }
    private fun divider() = View(this).apply { setBackgroundColor(Color.rgb(225, 232, 243)); layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(3); bottomMargin = dp(3) } }
    private fun step(number: String, description: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(4))
        addView(TextView(this@MainActivity).apply { text = number; textSize = 14f; setTextColor(navy); setTypeface(typeface, Typeface.BOLD); gravity = Gravity.CENTER; background = rounded(yellow, 50) }, LinearLayout.LayoutParams(dp(30), dp(30)))
        addView(text("  $description", 13f, navy), LinearLayout.LayoutParams(0, -2, 1f))
    }
    private fun loadLaunchableApps(): List<InstalledApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0).map {
            InstalledApp(it.loadLabel(packageManager).toString(), it.activityInfo.packageName)
        }.filter { it.packageName != packageName }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
    private fun saveSettings() {
        val vals = listOf("torch", "camera", "app", "none")
        val editor = prefs.edit()
        actionSpinners.forEachIndexed { index, spinner -> editor.putString("action_${index + 2}", vals[spinner.selectedItemPosition]) }
        val chosen = installedApps.getOrNull(appSpinner.selectedItemPosition)
        editor.putString("app_package", chosen?.packageName ?: "")
        editor.putInt("sensitivity", sensitivity.progress)
        editor.apply()
    }
    private fun updateStatus(force: Boolean? = null) {
        val active = force ?: ShakeService.isRunning
        status.text = if (active) "●  VIGILANCIA ACTIVADA" else "●  VIGILANCIA DETENIDA"
        status.setTextColor(if (active) Color.rgb(0, 130, 65) else Color.rgb(160, 65, 0))
        if (::startButton.isInitialized) startButton.text = if (active) "✓  VIGILANCIA ACTIVADA" else "▶  ACTIVAR VIGILANCIA"
    }
}
