// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationDao {
    @Insert
    suspend fun insertLocationPoint(point: LocationPoint)

    @Insert
    suspend fun insertLocationPoints(points: List<LocationPoint>)

    @Transaction
    suspend fun insertOfflineSession(points: List<LocationPoint>): Long {
        val newSessionId = (getLatestSessionId() ?: 0L) + 1L
        val sessionPoints = points.map { it.copy(id = 0, sessionId = newSessionId) }
        insertLocationPoints(sessionPoints)
        return newSessionId
    }

    @Query("SELECT * FROM location_points WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getLocationPointsForSession(sessionId: Long): Flow<List<LocationPoint>>

    @Query("SELECT * FROM location_points WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    suspend fun getLocationPointsForSessionSync(sessionId: Long): List<LocationPoint>

    @Query("SELECT * FROM location_points WHERE sessionId = :sessionId ORDER BY timestamp ASC LIMIT :limit OFFSET :offset")
    suspend fun getLocationPointsBatch(sessionId: Long, limit: Int, offset: Int): List<LocationPoint>

    @Query("SELECT MAX(sessionId) FROM location_points")
    suspend fun getLatestSessionId(): Long?

    @Query("DELETE FROM location_points")
    suspend fun clearAll()

    @Query("SELECT sessionId, MIN(timestamp) as startTime, (MAX(timestamp) - MIN(timestamp)) as durationMs FROM location_points GROUP BY sessionId ORDER BY sessionId DESC")
    fun getAllSessions(): Flow<List<SessionSummary>>

    @Query("DELETE FROM location_points WHERE sessionId = :sessionId")
    suspend fun deleteSession(sessionId: Long)
}

data class SessionSummary(
    val sessionId: Long,
    val startTime: Long,
    val durationMs: Long
)

