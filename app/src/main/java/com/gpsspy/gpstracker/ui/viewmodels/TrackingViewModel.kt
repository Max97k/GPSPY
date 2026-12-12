// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.ui.viewmodels

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gpsspy.gpstracker.data.database.LocationDao
import com.gpsspy.gpstracker.data.preferences.SettingsRepository
import com.gpsspy.gpstracker.service.GnssSatelliteInfo
import com.gpsspy.gpstracker.service.GnssStatusManager
import com.gpsspy.gpstracker.service.TrackingStateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TrackingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val locationDao: LocationDao,
    private val gnssStatusManager: GnssStatusManager,
    private val trackingStateRepository: TrackingStateRepository
) : ViewModel() {

    val isTracking: StateFlow<Boolean> = trackingStateRepository.isTracking

    val currentLocation: StateFlow<Location?> = trackingStateRepository.currentLocation

    val satellites: StateFlow<List<GnssSatelliteInfo>> = gnssStatusManager.satellites

    val trackingFrequencyMs: StateFlow<Long> = settingsRepository.trackingFrequencyFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsRepository.DEFAULT_FREQUENCY_MS
    )

    fun updateFrequency(newFreqMs: Long) {
        viewModelScope.launch {
            settingsRepository.updateTrackingFrequency(newFreqMs)
        }
    }

    suspend fun getLatestSessionId(): Long? {
        return locationDao.getLatestSessionId()
    }

    suspend fun getPointsForSession(sessionId: Long) = locationDao.getLocationPointsForSessionSync(sessionId)

    suspend fun getPointsBatchForSession(sessionId: Long, limit: Int, offset: Int) =
        locationDao.getLocationPointsBatch(sessionId, limit, offset)
}



