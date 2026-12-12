// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.service

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.gpsspy.gpstracker.MainActivity
import com.gpsspy.gpstracker.wear.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class WearLocationService : Service() {

    companion object {
        const val ACTION_START = "ACTION_START_STANDALONE"
        const val ACTION_STOP = "ACTION_STOP_STANDALONE"
        private const val CHANNEL_ID = "WearLocationServiceChannel"
        private const val NOTIFICATION_ID = 2
    }

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var dataClient: DataClient
    private lateinit var offlineTrackStore: WearOfflineTrackStore
    private var locationCallback: LocationCallback? = null
    private var locationChannel: Channel<Location>? = null
    private var processingJob: Job? = null
    private val isRecording = AtomicBoolean(false)

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        dataClient = Wearable.getDataClient(this)
        offlineTrackStore = WearOfflineTrackStore(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                if (!isRecording.get() && startForegroundService()) {
                    startStandaloneTracking()
                }
            }
            ACTION_STOP -> {
                stopStandaloneTracking()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    private fun startForegroundService(): Boolean {
        val fineLocationGranted = checkSelfPermission(
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineLocationGranted) {
            Log.e("WearLocationService", "Cannot start foreground service: FINE_LOCATION not granted")
            stopSelf()
            return false
        }

        val activityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val touchIntent = PendingIntent.getActivity(
            this,
            0,
            activityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.wear_notif_title))
            .setContentText(getString(R.string.wear_notif_desc))
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(touchIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        val ongoingActivityStatus = Status.Builder()
            .addTemplate(getString(R.string.wear_ongoing_status))
            .build()

        val ongoingActivity = OngoingActivity.Builder(
            applicationContext,
            NOTIFICATION_ID,
            notificationBuilder
        )
            .setAnimatedIcon(android.R.drawable.ic_menu_mylocation)
            .setStaticIcon(android.R.drawable.ic_menu_mylocation)
            .setTouchIntent(touchIntent)
            .setStatus(ongoingActivityStatus)
            .build()

        ongoingActivity.apply(applicationContext)

        return try {
            startForeground(
                NOTIFICATION_ID,
                notificationBuilder.build(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
            true
        } catch (e: ForegroundServiceStartNotAllowedException) {
            Log.e("WearLocationService", "Foreground service start not allowed", e)
            stopSelf()
            false
        } catch (e: SecurityException) {
            Log.e("WearLocationService", "Security exception starting foreground service", e)
            stopSelf()
            false
        }
    }

    private fun startStandaloneTracking() {
        if (!isRecording.compareAndSet(false, true)) return

        syncTrackingStatus(true)

        val channel = Channel<Location>(Channel.UNLIMITED)
        locationChannel = channel
        processingJob?.cancel()
        processingJob = serviceScope.launch {
            for (location in channel) {
                offlineTrackStore.appendPoint(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    altitude = location.altitude,
                    speed = location.speed,
                    bearing = location.bearing,
                    timestamp = location.time
                )
                syncLocationUpdate(location.latitude, location.longitude, location.altitude)
            }
        }

        try {
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L)
                .setMinUpdateIntervalMillis(2500L)
                .build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    for (location in result.locations) {
                        locationChannel?.trySend(location)
                    }
                }
            }
            locationCallback = callback

            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                callback,
                mainLooper
            )
        } catch (e: SecurityException) {
            Log.e("WearLocationService", "Location permission missing", e)
            stopStandaloneTracking()
        }
    }

    private fun syncLocationUpdate(latitude: Double, longitude: Double, altitude: Double) {
        try {
            val dataMapRequest = PutDataMapRequest.create("/location-update").apply {
                dataMap.putDouble("latitude", latitude)
                dataMap.putDouble("longitude", longitude)
                dataMap.putDouble("altitude", altitude)
                dataMap.putLong("timestamp", System.currentTimeMillis())
            }
            val request = dataMapRequest.asPutDataRequest().setUrgent()
            dataClient.putDataItem(request).addOnFailureListener { e ->
                Log.w("WearLocationService", "Failed to sync location update", e)
            }
        } catch (e: Exception) {
            Log.w("WearLocationService", "Failed to sync location update", e)
        }
    }

    private fun syncTrackingStatus(tracking: Boolean) {
        try {
            val dataMapRequest = PutDataMapRequest.create("/tracking-status").apply {
                dataMap.putBoolean("isTracking", tracking)
                dataMap.putLong("timestamp", System.currentTimeMillis())
            }
            val request = dataMapRequest.asPutDataRequest().setUrgent()
            dataClient.putDataItem(request).addOnFailureListener { e ->
                Log.w("WearLocationService", "Failed to sync tracking status", e)
            }
        } catch (e: Exception) {
            Log.w("WearLocationService", "Failed to sync tracking status", e)
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        super.onTimeout(startId, fgsType)
        Log.w("WearLocationService", "Foreground service timed out, stopping")
        stopStandaloneTracking()
    }

    private fun stopStandaloneTracking() {
        if (!isRecording.compareAndSet(true, false)) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
            locationCallback = null
        }

        val pendingJob = processingJob
        processingJob = null
        locationChannel?.close()
        locationChannel = null

        syncTrackingStatus(false)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                pendingJob?.join()
            } catch (_: Exception) {
                // Proceed to sync whatever points were flushed before service destruction
            }
            WearOfflineTrackSyncer.syncPendingTracks(applicationContext)
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isRecording.get()) {
            stopStandaloneTracking()
        }
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val serviceChannel = NotificationChannel(
            CHANNEL_ID,
            "Wear Location Service Channel",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(serviceChannel)
    }
}
