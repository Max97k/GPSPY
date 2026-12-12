// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.data.database

import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.gpsspy.gpstracker.data.database.routine.RoutineAnalysis
import com.gpsspy.gpstracker.data.database.routine.RoutineAnalysisDao
import com.gpsspy.gpstracker.data.database.routine.RoutineStateConverter

@Database(entities = [LocationPoint::class, RoutineAnalysis::class], version = 3, exportSchema = true)
@ColumnTypeConverters(RoutineStateConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun locationDao(): LocationDao
    abstract fun routineAnalysisDao(): RoutineAnalysisDao

    companion object {
        const val DATABASE_NAME = "gps_tracker_database"

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_location_points_sessionId_timestamp` ON `location_points` (`sessionId`, `timestamp`)"
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_routine_analysis_startTime` ON `routine_analysis` (`startTime`)"
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_routine_analysis_endTime` ON `routine_analysis` (`endTime`)"
                )
            }
        }
    }
}

