package com.codemarket.sacudime

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("sacudime", MODE_PRIVATE) }
    private lateinit var status: TextView
    private lateinit var actionSpinners: List<Spinner>
    private lateinit var appSpinner: Spinner
    private lateinit var sensitivity: SeekBar
    private var installedApps: List<InstalledApp> = emptyList()

    data class InstalledApp(val label: String, val packageName: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestPermissionsIfNeeded()
        buildScreen()
    }

    override fun onStart() { super.onStart(); ShakeService.appIsVisible = true }
    override fun onStop() { ShakeService.appIsVisible = false; super.onStop() }
    override fun onResume() { super.onResume(); if (::status.isInitialized) updateStatus() }

    private fun requestPermissionsIfNeeded() {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            permissions.add(Manifest.permission.CAMERA)
        if (permissions.isNotEmpty()) ActivityCompat.requestPermissions(this, permissions.toTypedArray(), 41)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int = 22): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun buildScreen() {
        val navy = Color.rgb(7, 24, 65)
        val blue = Color.rgb(0, 105, 235)
        val yellow = Color.rgb(255, 205, 0)
        val white = Color.WHITE
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(26))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 22, 60), Color.rgb(0, 75, 165))).apply { cornerRadius = 0f }
        }
        val scroll = ScrollView(this).apply { addView(root) }

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.logo_sacudime)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Logo Sacudime"
        }
        root.addView(logo, LinearLayout.LayoutParams(-1, dp(150)))
        val tagline = text("Tu celular, a tu manera", 15f, Color.rgb(225, 238, 255), true).apply { gravity = Gravity.CENTER }
        root.addView(tagline)
        root.addView(space(14))

        val statusCard = card(white)
        status = text("●  Vigilancia detenida", 16f, navy, true)
        statusCard.addView(status)
        statusCard.addView(text("Activá la vigilancia y sacudí el teléfono para ejecutar tus acciones.", 13f, Color.DKGRAY))
        root.addView(statusCard)
        root.addView(space(12))

        val start = Button(this).apply {
            text = "ACTIVAR VIGILANCIA"
            setTextColor(navy); textSize = 16f; setTypeface(typeface, Typeface.BOLD)
            background = rounded(yellow, 18)
            setOnClickListener { saveSettings(); ContextCompat.startForegroundService(this@MainActivity, Intent(this@MainActivity, ShakeService::class.java)); updateStatus(true) }
        }
        root.addView(start, LinearLayout.LayoutParams(-1, dp(54)))
        val stop = Button(this).apply {
            text = "DETENER VIGILANCIA"; setTextColor(white); textSize = 14f
            background = rounded(Color.rgb(16, 55, 112), 18)
            setOnClickListener { stopService(Intent(this@MainActivity, ShakeService::class.java)); updateStatus(false) }
        }
        root.addView(stop, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        root.addView(space(18))

        val config = card(white)
        config.addView(text("CONFIGURÁ TUS SACUDIDAS", 18f, navy, true))
        config.addView(text("Elegí una acción para cada cantidad de sacudidas.", 13f, Color.DKGRAY))
        val actionLabels = listOf("Linterna (encender / apagar)", "Abrir cámara", "Abrir aplicación elegida", "No hacer nada")
        val actionValues = listOf("torch", "camera", "app", "none")
        val spinners = mutableListOf<Spinner>()
        for (i in 1..3) {
            config.addView(text("$i ${if (i == 1) "sacudida" else "sacudidas"}", 14f, navy, true).apply { setPadding(0, dp(12), 0, dp(3)) })
            val spinner = Spinner(this)
            spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, actionLabels)
            val saved = prefs.getString("action_$i", if (i == 1) "torch" else if (i == 2) "camera" else "app")
            spinner.setSelection(actionValues.indexOf(saved).coerceAtLeast(0))
            config.addView(spinner, LinearLayout.LayoutParams(-1, dp(48)))
            spinners.add(spinner)
        }
        actionSpinners = spinners

        config.addView(text("Aplicación instalada", 14f, navy, true).apply { setPadding(0, dp(14), 0, dp(3)) })
        installedApps = loadLaunchableApps()
        appSpinner = Spinner(this)
        val appNames = if (installedApps.isEmpty()) listOf("No se encontraron aplicaciones") else installedApps.map { it.label }
        appSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, appNames)
        val savedPkg = prefs.getString("app_package", "")
        val selected = installedApps.indexOfFirst { it.packageName == savedPkg }
        if (selected >= 0) appSpinner.setSelection(selected)
        config.addView(appSpinner, LinearLayout.LayoutParams(-1, dp(48)))

        config.addView(text("Sensibilidad del movimiento", 14f, navy, true).apply { setPadding(0, dp(14), 0, 0) })
        sensitivity = SeekBar(this).apply { max = 80; progress = prefs.getInt("sensitivity", 35) }
        config.addView(sensitivity)
        config.addView(text("Ajustala si detecta movimientos sin querer o no reconoce una sacudida.", 12f, Color.DKGRAY))
        val save = Button(this).apply {
            text = "GUARDAR CONFIGURACIÓN"; setTextColor(white); background = rounded(blue, 16)
            setOnClickListener { saveSettings(); Toast.makeText(this@MainActivity, "Configuración guardada", Toast.LENGTH_SHORT).show() }
        }
        config.addView(save, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(12) })
        root.addView(config)
        root.addView(space(14))

        val footer = card(white)
        footer.gravity = Gravity.CENTER
        footer.addView(text("Desarrollado por CodeMarket", 16f, navy, true))
        footer.addView(text("WhatsApp 2615117220", 15f, blue, true).apply {
            setPadding(0, dp(8), 0, 0)
            setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/5492615117220"))) }
        })
        footer.addView(text("Soporte y consultas · Tocá para escribir", 11f, Color.DKGRAY))
        root.addView(footer)
        setContentView(scroll)
    }

    private fun card(color: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(17), dp(16), dp(17), dp(16)); background = rounded(color, 22)
    }
    private fun space(height: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(height)) }

    private fun loadLaunchableApps(): List<InstalledApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map { InstalledApp(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
            .filter { it.packageName != packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    private fun saveSettings() {
        val vals = listOf("torch", "camera", "app", "none")
        val editor = prefs.edit()
        actionSpinners.forEachIndexed { index, spinner -> editor.putString("action_${index + 1}", vals[spinner.selectedItemPosition]) }
        val chosen = installedApps.getOrNull(appSpinner.selectedItemPosition)
        editor.putString("app_package", chosen?.packageName ?: "")
        editor.putInt("sensitivity", sensitivity.progress)
        editor.apply()
    }

    private fun updateStatus(force: Boolean? = null) {
        val active = force ?: ShakeService.isRunning
        status.text = if (active) "●  Vigilancia activada" else "●  Vigilancia detenida"
        status.setTextColor(if (active) Color.rgb(0, 130, 65) else Color.rgb(160, 65, 0))
    }
}
