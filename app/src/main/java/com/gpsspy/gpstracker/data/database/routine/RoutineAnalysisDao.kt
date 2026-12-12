// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.data.database.routine

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineAnalysisDao {

    @Insert
    suspend fun insert(analysis: RoutineAnalysis): Long

    @Update
    suspend fun update(analysis: RoutineAnalysis)

    @Query("SELECT * FROM routine_analysis ORDER BY startTime DESC")
    fun getAllAnalyses(): Flow<List<RoutineAnalysis>>

    @Query("SELECT * FROM routine_analysis WHERE endTime IS NULL ORDER BY startTime DESC LIMIT 1")
    suspend fun getCurrentState(): RoutineAnalysis?

    @Query("SELECT * FROM routine_analysis WHERE (startTime < :endOfDay) AND (endTime IS NULL OR endTime >= :startOfDay) ORDER BY startTime ASC")
    fun getAnalysesForDay(startOfDay: Long, endOfDay: Long): Flow<List<RoutineAnalysis>>

    @Transaction
    suspend fun transitionToState(newState: RoutineState, startTime: Long) {
        val latestRoutine = getCurrentState()
        if (latestRoutine != null) {
            val closedEndTime = maxOf(latestRoutine.startTime, startTime - 1)
            update(latestRoutine.copy(endTime = closedEndTime))
        }
        insert(
            RoutineAnalysis(
                startTime = startTime,
                endTime = null,
                state = newState
            )
        )
    }
}
