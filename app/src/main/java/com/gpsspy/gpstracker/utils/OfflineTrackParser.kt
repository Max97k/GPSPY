// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.utils

import com.gpsspy.gpstracker.data.database.LocationPoint

object OfflineTrackParser {

    fun parseJsonl(jsonl: String): List<LocationPoint> {
        if (jsonl.isBlank()) return emptyList()
        val points = mutableListOf<LocationPoint>()
        for (rawLine in jsonl.lineSequence()) {
            val point = parseLine(rawLine)
            if (point != null) {
                points.add(point)
            }
        }
        return points
    }

    private fun parseLine(rawLine: String): LocationPoint? {
        val line = rawLine.trim()
        if (!line.startsWith("{") || !line.endsWith("}")) return null
        val body = line.substring(1, line.length - 1).trim()
        if (body.isEmpty()) return null

        val fields = HashMap<String, String>(8)
        for (entry in body.split(",")) {
            val colonIndex = entry.indexOf(':')
            if (colonIndex <= 0) return null
            val rawKey = entry.substring(0, colonIndex).trim()
            if (!rawKey.startsWith("\"") || !rawKey.endsWith("\"") || rawKey.length < 2) {
                return null
            }
            val key = rawKey.substring(1, rawKey.length - 1)
            val value = entry.substring(colonIndex + 1).trim()
            fields[key] = value
        }

        val lat = fields["lat"]?.toDoubleOrNull() ?: return null
        val lon = fields["lon"]?.toDoubleOrNull() ?: return null
        val ts = fields["ts"]?.toLongOrNull() ?: return null
        if (!lat.isFinite() || !lon.isFinite()) return null

        val alt = fields["alt"]?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
        val speed = fields["speed"]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f
        val bearing = fields["bearing"]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f

        return LocationPoint(
            sessionId = 0L,
            latitude = lat,
            longitude = lon,
            altitude = alt,
            speed = speed,
            bearing = bearing,
            timestamp = ts
        )
    }
}
