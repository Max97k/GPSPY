// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.service

import android.content.Context
import org.json.JSONObject
import java.io.File

class WearOfflineTrackStore(context: Context) {

    private val trackDir = File(context.cacheDir, "offline_tracks")
    private val pendingFile = File(trackDir, PENDING_FILE_NAME)

    fun appendPoint(
        latitude: Double,
        longitude: Double,
        altitude: Double,
        speed: Float,
        bearing: Float,
        timestamp: Long
    ) {
        if (!latitude.isFinite() || !longitude.isFinite()) return
        val safeAlt = if (altitude.isFinite()) altitude else 0.0
        val safeSpeed = if (speed.isFinite()) speed else 0f
        val safeBearing = if (bearing.isFinite()) bearing else 0f

        val line = JSONObject().apply {
            put("lat", latitude)
            put("lon", longitude)
            put("alt", safeAlt)
            put("speed", safeSpeed.toDouble())
            put("bearing", safeBearing.toDouble())
            put("ts", timestamp)
        }.toString()

        synchronized(fileLock) {
            if (!trackDir.exists()) {
                trackDir.mkdirs()
            }
            pendingFile.appendText("$line\n", Charsets.UTF_8)
        }
    }

    fun stagePendingTrackForSync(): File? {
        synchronized(fileLock) {
            if (!pendingFile.exists() || pendingFile.length() == 0L) {
                return null
            }
            if (!trackDir.exists()) {
                trackDir.mkdirs()
            }
            val stagedFile = File(trackDir, "sync_${System.currentTimeMillis()}.jsonl")
            return if (pendingFile.renameTo(stagedFile)) {
                stagedFile
            } else {
                null
            }
        }
    }

    fun listStagedTracks(): List<File> {
        synchronized(fileLock) {
            if (!trackDir.exists()) return emptyList()
            return trackDir.listFiles { file ->
                file.isFile && file.name.startsWith("sync_") && file.name.endsWith(".jsonl")
            }?.sortedBy { it.name } ?: emptyList()
        }
    }

    fun deleteTrackFile(file: File) {
        synchronized(fileLock) {
            if (file.exists()) {
                file.delete()
            }
        }
    }

    companion object {
        private const val PENDING_FILE_NAME = "pending_track.jsonl"
        private val fileLock = Any()
    }
}
