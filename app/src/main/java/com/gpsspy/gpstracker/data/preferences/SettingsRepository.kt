// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    companion object {
        const val DATASTORE_NAME = "settings"
        val TRACKING_FREQUENCY_MS = longPreferencesKey("tracking_frequency_ms")
        const val DEFAULT_FREQUENCY_MS = 10000L // 10 seconds

        val HOME_LATITUDE = doublePreferencesKey("home_latitude")
        val HOME_LONGITUDE = doublePreferencesKey("home_longitude")
        val WORK_LATITUDE = doublePreferencesKey("work_latitude")
        val WORK_LONGITUDE = doublePreferencesKey("work_longitude")
        val ANALYSIS_RADIUS = floatPreferencesKey("analysis_radius")
        const val DEFAULT_ANALYSIS_RADIUS = 100f
        val ACTIVE_SESSION_ID = longPreferencesKey("active_session_id")
    }

    private val safeData: Flow<Preferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    val trackingFrequencyFlow: Flow<Long> = safeData
        .map { preferences ->
            preferences[TRACKING_FREQUENCY_MS] ?: DEFAULT_FREQUENCY_MS
        }

    val homeLocationFlow: Flow<Pair<Double?, Double?>> = safeData
        .map { preferences ->
            Pair(preferences[HOME_LATITUDE], preferences[HOME_LONGITUDE])
        }

    val workLocationFlow: Flow<Pair<Double?, Double?>> = safeData
        .map { preferences ->
            Pair(preferences[WORK_LATITUDE], preferences[WORK_LONGITUDE])
        }

    val analysisRadiusFlow: Flow<Float> = safeData
        .map { preferences ->
            preferences[ANALYSIS_RADIUS] ?: DEFAULT_ANALYSIS_RADIUS
        }

    val activeSessionIdFlow: Flow<Long?> = safeData
        .map { preferences ->
            preferences[ACTIVE_SESSION_ID]
        }

    suspend fun updateTrackingFrequency(frequencyMs: Long) {
        dataStore.edit { preferences ->
            preferences[TRACKING_FREQUENCY_MS] = frequencyMs
        }
    }

    suspend fun updateHomeLocation(latitude: Double, longitude: Double) {
        dataStore.edit { preferences ->
            preferences[HOME_LATITUDE] = latitude
            preferences[HOME_LONGITUDE] = longitude
        }
    }

    suspend fun updateWorkLocation(latitude: Double, longitude: Double) {
        dataStore.edit { preferences ->
            preferences[WORK_LATITUDE] = latitude
            preferences[WORK_LONGITUDE] = longitude
        }
    }

    suspend fun updateAnalysisRadius(radius: Float) {
        dataStore.edit { preferences ->
            preferences[ANALYSIS_RADIUS] = radius
        }
    }

    suspend fun setActiveSessionId(sessionId: Long?) {
        dataStore.edit { preferences ->
            if (sessionId == null) {
                preferences.remove(ACTIVE_SESSION_ID)
            } else {
                preferences[ACTIVE_SESSION_ID] = sessionId
            }
        }
    }
}

