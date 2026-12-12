package com.example.fieldtest

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val locationGranted =
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (locationGranted) {
            startTracking()
            status.text = "Location permission granted. Tracking is active."
        } else status.text = "Location permission was not granted. Tracking is off."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 28, 28, 28)
        }

        val title = TextView(this).apply {
            text = "Field Test – Location"
            textSize = 24f
            gravity = Gravity.CENTER
        }
        val explanation = TextView(this).apply {
            text = "Location sharing starts only when you tap Start. A persistent notification stays visible while tracking. Tap Stop here or in the notification to end it."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }
        status = TextView(this).apply {
            text = "Tracking is OFF"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 24)
        }

        val start = Button(this).apply {
            text = "Start location test"
            setOnClickListener { requestPermissionsAndStart() }
        }
        val stop = Button(this).apply {
            text = "Stop location test"
            setOnClickListener { stopTracking() }
        }

        root.addView(title)
        root.addView(explanation)
        root.addView(status)
        root.addView(start)
        root.addView(stop)
        setContentView(root)
    }

    private fun requestPermissionsAndStart() {
        val required = mutableListOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= 33) {
            required.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = required.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) startTracking()
        else permissionLauncher.launch(missing.toTypedArray())
    }

    private fun startTracking() {
        val intent = Intent(this, TestMonitorService::class.java)
            .setAction(TestMonitorService.ACTION_START)
        ContextCompat.startForegroundService(this, intent)
        status.text = "Tracking requested. Check the persistent notification."
    }

    private fun stopTracking() {
        val intent = Intent(this, TestMonitorService::class.java)
            .setAction(TestMonitorService.ACTION_STOP)
        startService(intent)
        status.text = "Stop requested. Location sharing is off."
    }
}
