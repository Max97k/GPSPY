// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.service

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

object WearOfflineTrackSyncer {

    const val OFFLINE_TRACK_PATH_PREFIX = "/offline-track/"
    const val ASSET_KEY = "track_jsonl"

    private val syncMutex = Mutex()

    suspend fun syncPendingTracks(context: Context) {
        syncMutex.withLock {
            val appContext = context.applicationContext
            val store = WearOfflineTrackStore(appContext)
            store.stagePendingTrackForSync()
            val stagedFiles = store.listStagedTracks()
            if (stagedFiles.isEmpty()) return

            val dataClient = Wearable.getDataClient(appContext)
            for (file in stagedFiles) {
                val bytes = file.readBytes()
                if (bytes.isEmpty()) {
                    store.deleteTrackFile(file)
                    continue
                }

                val batchId = file.nameWithoutExtension
                val path = "$OFFLINE_TRACK_PATH_PREFIX$batchId"
                try {
                    val asset = Asset.createFromBytes(bytes)
                    val dataMapRequest = PutDataMapRequest.create(path).apply {
                        dataMap.putAsset(ASSET_KEY, asset)
                        dataMap.putString("batch_id", batchId)
                        dataMap.putLong("timestamp", System.currentTimeMillis())
                    }
                    val request = dataMapRequest.asPutDataRequest().setUrgent()
                    dataClient.putDataItem(request).await()
                    store.deleteTrackFile(file)
                    Log.d("WearOfflineTrackSyncer", "Synced offline track batch $batchId (${bytes.size} bytes)")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("WearOfflineTrackSyncer", "Failed to sync offline track batch $batchId", e)
                }
            }
        }
    }
}
