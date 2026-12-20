package com.codemarket.sacudime

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.os.Bundle
import android.widget.*
import android.graphics.Color
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("sacudime", MODE_PRIVATE) }
    private lateinit var status: TextView
    private lateinit var toggle: Button
    private lateinit var one: Spinner
    private lateinit var two: Spinner
    private lateinit var three: Spinner
    private lateinit var appPicker: Spinner
    private var appPackages: List<String> = emptyList()

    private val actions = listOf("Linterna", "Abrir cámara", "Abrir aplicación indicada", "Sin acción")
    private val values = listOf("torch", "camera", "app", "none")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNeededPermissions()
        buildScreen()
        refreshStatus()
    }

    private fun requestNeededPermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.CAMERA)
        if (needed.isNotEmpty()) ActivityCompat.requestPermissions(this, needed.toTypedArray(), 20)
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 34, 28, 28)
            setBackgroundColor(Color.rgb(7, 28, 75))
        }
        fun label(text: String, size: Float = 16f, color: Int = Color.WHITE): TextView =
            TextView(this).apply { this.text = text; textSize = size; setTextColor(color); setPadding(0, 12, 0, 8) }

        root.addView(label("SACU", 34f).apply { setTypeface(null, android.graphics.Typeface.BOLD) })
        root.addView(label("DIME", 34f, Color.YELLOW).apply { setTypeface(null, android.graphics.Typeface.BOLD) })
        root.addView(label("Tu celular hace lo que vos le pedís.", 16f))
        status = label("Vigilancia detenida", 15f, Color.rgb(255, 220, 80))
        root.addView(status)

        toggle = Button(this).apply {
            text = "ACTIVAR VIGILANCIA"
            setOnClickListener { startWatching() }
        }
        root.addView(toggle)

        root.addView(label("Elegí qué hacer con cada sacudida", 19f).apply { setTypeface(null, 1) })
        one = addSpinner(root, "1 sacudida")
        two = addSpinner(root, "2 sacudidas")
        three = addSpinner(root, "3 sacudidas")
        one.setSelection(values.indexOf(prefs.getString("action_1", "torch")).coerceAtLeast(0))
        two.setSelection(values.indexOf(prefs.getString("action_2", "camera")).coerceAtLeast(0))
        three.setSelection(values.indexOf(prefs.getString("action_3", "app")).coerceAtLeast(0))

        root.addView(label("Aplicación que querés abrir", 14f))
        appPicker = Spinner(this)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = packageManager.queryIntentActivities(launcherIntent, 0)
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        appPackages = installed.map { it.activityInfo.packageName }.distinct()
        val appLabels = installed.map { it.loadLabel(packageManager).toString() }.distinct().ifEmpty { listOf("No se encontraron aplicaciones") }
        appPicker.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, appLabels)
        val savedPackage = prefs.getString("app_package", "")
        val savedIndex = appPackages.indexOf(savedPackage)
        if (savedIndex >= 0) appPicker.setSelection(savedIndex)
        root.addView(appPicker)

        root.addView(label("Sensibilidad", 17f))
        val sensitivity = SeekBar(this).apply {
            max = 80
            progress = prefs.getInt("sensitivity", 35)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    prefs.edit().putInt("sensitivity", progress).apply()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        root.addView(sensitivity)
        root.addView(label("Más a la izquierda: menos sensible. Más a la derecha: más sensible.", 12f, Color.LTGRAY))
        val stop = Button(this).apply {
            text = "DETENER VIGILANCIA"
            setOnClickListener {
                stopService(Intent(this@MainActivity, ShakeService::class.java))
                refreshStatus()
            }
        }
        root.addView(stop)
        root.addView(label("CodeMarket · Sacudime 1.0", 12f, Color.LTGRAY))
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun addSpinner(root: LinearLayout, title: String): Spinner {
        root.addView(TextView(this).apply {
            text = title; textSize = 15f; setTextColor(Color.WHITE); setPadding(0, 8, 0, 2)
        })
        val spinner = Spinner(this)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, actions)
        root.addView(spinner)
        return spinner
    }

    private fun saveSettings() {
        prefs.edit()
            .putString("action_1", values[one.selectedItemPosition])
            .putString("action_2", values[two.selectedItemPosition])
            .putString("action_3", values[three.selectedItemPosition])
            .putString("app_package", appPackages.getOrNull(appPicker.selectedItemPosition) ?: "")
            .apply()
    }

    private fun startWatching() {
        saveSettings()
        val intent = Intent(this, ShakeService::class.java)
        ContextCompat.startForegroundService(this, intent)
        refreshStatus(true)
    }

    private fun refreshStatus(running: Boolean = false) {
        if (!::status.isInitialized) return
        val active = running || ShakeService.isRunning
        status.text = if (active) "Vigilancia activada · sacudí para probar" else "Vigilancia detenida"
        toggle.text = if (active) "VIGILANCIA ACTIVADA" else "ACTIVAR VIGILANCIA"
    }
}
