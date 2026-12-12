package com.example.fieldtest

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class TestMonitorService : Service() {

    companion object {
        const val ACTION_START = "com.example.fieldtest.START_LOCATION_TEST"
        const val ACTION_STOP = "com.example.fieldtest.STOP_LOCATION_TEST"
        private const val CHANNEL_ID = "field_test_location"
        private const val NOTIFICATION_ID = 101

        // Set this to your hPanel ingest.php HTTPS URL, e.g. "https://yourdomain.com/fieldtest/ingest.php"
        private const val LOCATION_URL = "https://induspackers.com/fieldtest/ingest.php"

        // Must match API_TOKEN in your hPanel config.php
        private const val API_TOKEN = "ft_tok_e3defaf7448b1e4fa14f621115371376"
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var tracking = false

    @SuppressLint("HardwareIds")
    private fun getDeviceId(): String {
        val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
        return if (!androidId.isNullOrBlank()) androidId else Build.MODEL
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            val payload = JSONObject().apply {
                put("device_id", getDeviceId())
                put("device_model", Build.MODEL)
                put("latitude", location.latitude)
                put("longitude", location.longitude)
                put("accuracy_m", location.accuracy)
                put("timestamp_ms", location.time)
            }
            uploadIfConfigured(payload.toString())
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopTracking()
            ACTION_START, null -> startTracking()
        }
        return START_NOT_STICKY
    }

    private fun startTracking() {
        if (tracking) return
        val hasFine = ActivityCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ActivityCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            stopSelf()
            return
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 30_000L)
            .setMinUpdateIntervalMillis(15_000L)
            .build()

        try {
            fusedClient.requestLocationUpdates(request, locationCallback, mainLooper)
            tracking = true
        } catch (_: SecurityException) {
            stopTracking()
        }
    }

    private fun stopTracking() {
        if (tracking) fusedClient.removeLocationUpdates(locationCallback)
        tracking = false
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
        else @Suppress("DEPRECATION") stopForeground(true)
        stopSelf()
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, TestMonitorService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this, 2, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this, 1, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Field Test location sharing is ON")
            .setContentText("Location test is active. Tap Stop to end sharing.")
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopPending)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Location test",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun uploadIfConfigured(json: String) {
        if (LOCATION_URL.isBlank()) return
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(LOCATION_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("X-API-Token", API_TOKEN)
                }
                connection.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                connection.responseCode
            } catch (_: Exception) {
                // Network errors do not stop the visible, user-controlled location test.
            } finally {
                connection?.disconnect()
            }
        }
    }

    override fun onDestroy() {
        if (tracking) fusedClient.removeLocationUpdates(locationCallback)
        tracking = false
        executor.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
