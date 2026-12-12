// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.data.database.routine

import androidx.room3.ColumnTypeConverter

class RoutineStateConverter {
    @ColumnTypeConverter
    fun fromRoutineState(state: RoutineState): String = state.name

    @ColumnTypeConverter
    fun toRoutineState(value: String): RoutineState {
        return runCatching { RoutineState.valueOf(value) }.getOrElse {
            RoutineState.OUTDOOR_STAY
        }
    }
}
