// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.data.database.routine

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "routine_analysis",
    indices = [
        Index(name = "index_routine_analysis_startTime", value = ["startTime"]),
        Index(name = "index_routine_analysis_endTime", value = ["endTime"])
    ]
)
data class RoutineAnalysis(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTime: Long,
    val endTime: Long?,
    val state: RoutineState
)
