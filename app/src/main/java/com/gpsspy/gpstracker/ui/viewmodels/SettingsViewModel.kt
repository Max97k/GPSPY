// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.ui.viewmodels

import android.content.Context
import android.location.Address
import android.location.Geocoder
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gpsspy.gpstracker.data.preferences.SettingsRepository
import com.gpsspy.gpstracker.update.AppUpdateRepository
import com.gpsspy.gpstracker.update.AppUpdateStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class SettingsUiState(
    val isGeocodingHome: Boolean = false,
    val isGeocodingWork: Boolean = false
)

sealed interface SettingsEvent {
    data object HomeLocationUpdated : SettingsEvent
    data object WorkLocationUpdated : SettingsEvent
    data object GeocoderUnavailable : SettingsEvent
    data object AddressNotFound : SettingsEvent
    data object CoordinatesNotFound : SettingsEvent
    data class GeocodeError(val message: String?) : SettingsEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val appUpdateRepository: AppUpdateRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val appUpdateStatus: StateFlow<AppUpdateStatus> = appUpdateRepository.updateStatus

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events: Flow<SettingsEvent> = _events.receiveAsFlow()

    val homeLocation: StateFlow<Pair<Double?, Double?>> = settingsRepository.homeLocationFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = Pair(null, null)
    )

    val workLocation: StateFlow<Pair<Double?, Double?>> = settingsRepository.workLocationFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = Pair(null, null)
    )

    val analysisRadius: StateFlow<Float> = settingsRepository.analysisRadiusFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsRepository.DEFAULT_ANALYSIS_RADIUS
    )

    fun updateAnalysisRadius(radius: Float) {
        viewModelScope.launch {
            settingsRepository.updateAnalysisRadius(radius)
        }
    }

    fun checkForUpdates(userInitiated: Boolean = true) {
        viewModelScope.launch {
            appUpdateRepository.checkForUpdate(userInitiated = userInitiated)
        }
    }

    fun startFlexibleUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean {
        return appUpdateRepository.startFlexibleUpdate(launcher)
    }

    fun completeUpdate() {
        viewModelScope.launch {
            appUpdateRepository.completeUpdate()
        }
    }

    fun geocodeAddress(addressStr: String, isHome: Boolean) {
        if (addressStr.isBlank()) return
        if (!Geocoder.isPresent()) {
            viewModelScope.launch {
                _events.send(SettingsEvent.GeocoderUnavailable)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { state ->
                if (isHome) state.copy(isGeocodingHome = true) else state.copy(isGeocodingWork = true)
            }
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val addresses = suspendCancellableCoroutine<List<Address>> { continuation ->
                    geocoder.getFromLocationName(addressStr, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (continuation.isActive) {
                                continuation.resume(addresses)
                            }
                        }

                        override fun onError(errorMessage: String?) {
                            if (continuation.isActive) {
                                continuation.resumeWithException(
                                    IOException(errorMessage ?: "Geocoding failed")
                                )
                            }
                        }
                    })
                }
                handleGeocodeResult(addresses, isHome)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(SettingsEvent.GeocodeError(e.localizedMessage))
            } finally {
                _uiState.update { state ->
                    if (isHome) state.copy(isGeocodingHome = false) else state.copy(isGeocodingWork = false)
                }
            }
        }
    }

    private suspend fun handleGeocodeResult(addresses: List<Address>?, isHome: Boolean) {
        if (!addresses.isNullOrEmpty()) {
            val location = addresses[0]
            if (location.hasLatitude() && location.hasLongitude()) {
                val lat = location.latitude
                val lng = location.longitude
                if (isHome) {
                    settingsRepository.updateHomeLocation(lat, lng)
                    _events.send(SettingsEvent.HomeLocationUpdated)
                } else {
                    settingsRepository.updateWorkLocation(lat, lng)
                    _events.send(SettingsEvent.WorkLocationUpdated)
                }
            } else {
                _events.send(SettingsEvent.CoordinatesNotFound)
            }
        } else {
            _events.send(SettingsEvent.AddressNotFound)
        }
    }
}
