// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.data.database

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "location_points",
    indices = [
        Index(
            name = "index_location_points_sessionId_timestamp",
            value = ["sessionId", "timestamp"]
        )
    ]
)
data class LocationPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long, // Group points by tracking session
    val latitude: Double,
    val longitude: Double,
    val altitude: Double, // WGS 84 elevation in meters
    val speed: Float,     // m/s
    val bearing: Float,   // degrees
    val timestamp: Long   // ms since epoch
)

