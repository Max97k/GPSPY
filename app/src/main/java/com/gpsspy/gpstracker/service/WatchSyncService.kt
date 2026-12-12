// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.service

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.gpsspy.gpstracker.data.database.LocationDao
import com.gpsspy.gpstracker.utils.OfflineTrackParser
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@AndroidEntryPoint
class WatchSyncService : WearableListenerService() {

    @Inject
    lateinit var locationDao: LocationDao

    companion object {
        const val START_TRACKING_PATH = "/start-tracking"
        const val STOP_TRACKING_PATH = "/stop-tracking"
        const val OFFLINE_TRACK_PATH_PREFIX = "/offline-track/"
        const val ASSET_KEY = "track_jsonl"
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        Log.d("WatchSyncService", "Received message: ${messageEvent.path}")

        when (messageEvent.path) {
            START_TRACKING_PATH -> {
                val fineLocation = checkSelfPermission(
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                val backgroundLocation = checkSelfPermission(
                    Manifest.permission.ACCESS_BACKGROUND_LOCATION
                ) == PackageManager.PERMISSION_GRANTED

                if (!fineLocation || !backgroundLocation) {
                    Log.w("WatchSyncService", "Cannot start tracking from watch: missing location permissions")
                    return
                }

                try {
                    val startIntent = Intent(this@WatchSyncService, LocationTrackingService::class.java).apply {
                        action = LocationTrackingService.ACTION_START
                    }
                    startForegroundService(startIntent)
                } catch (e: ForegroundServiceStartNotAllowedException) {
                    Log.e("WatchSyncService", "Foreground service start not allowed", e)
                } catch (e: SecurityException) {
                    Log.e("WatchSyncService", "Security exception starting foreground service", e)
                }
            }
            STOP_TRACKING_PATH -> {
                val stopIntent = Intent(this@WatchSyncService, LocationTrackingService::class.java)
                stopService(stopIntent)
            }
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        super.onDataChanged(dataEvents)
        val offlineBatches = mutableListOf<Pair<Uri, Asset>>()
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED) {
                val uri = event.dataItem.uri
                val path = uri.path ?: continue
                if (path.startsWith(OFFLINE_TRACK_PATH_PREFIX)) {
                    val asset = DataMapItem.fromDataItem(event.dataItem).dataMap.getAsset(ASSET_KEY)
                    if (asset != null) {
                        offlineBatches.add(uri to asset)
                    }
                }
            }
        }

        if (offlineBatches.isEmpty()) return

        val dataClient = Wearable.getDataClient(this)
        runBlocking(Dispatchers.IO) {
            for ((uri, asset) in offlineBatches) {
                try {
                    val fdResponse = dataClient.getFdForAsset(asset).await()
                    val jsonl = try {
                        fdResponse.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    } finally {
                        fdResponse.release()
                    }

                    val points = OfflineTrackParser.parseJsonl(jsonl)
                    if (points.isNotEmpty()) {
                        val sessionId = locationDao.insertOfflineSession(points)
                        Log.d(
                            "WatchSyncService",
                            "Imported ${points.size} offline points from watch into Session #$sessionId"
                        )
                    }
                    dataClient.deleteDataItems(uri).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("WatchSyncService", "Failed to import offline track batch from $uri", e)
                }
            }
        }
    }
}
