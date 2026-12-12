// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class WearDashboardUiState(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val altitude: Double = 0.0,
    val isTracking: Boolean = false
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val dataClient = Wearable.getDataClient(application)
    private val messageClient = Wearable.getMessageClient(application)
    private val nodeClient = Wearable.getNodeClient(application)

    private val _uiState = MutableStateFlow(WearDashboardUiState())
    val uiState: StateFlow<WearDashboardUiState> = _uiState.asStateFlow()

    private val dataListener = DataClient.OnDataChangedListener { dataEvents ->
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED) {
                applyDataItem(event.dataItem)
            }
        }
    }

    init {
        dataClient.addListener(dataListener)
        loadInitialDataItems()
    }

    private fun loadInitialDataItems() {
        viewModelScope.launch {
            try {
                val buffer = dataClient.dataItems.await()
                try {
                    for (item in buffer) {
                        applyDataItem(item)
                    }
                } finally {
                    buffer.release()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("DashboardViewModel", "Failed to load initial Wear DataItems", e)
            }
        }
    }

    private fun applyDataItem(item: DataItem) {
        val path = item.uri.path ?: return
        val dataMap = DataMapItem.fromDataItem(item).dataMap
        when (path) {
            PATH_LOCATION_UPDATE -> {
                val lat = dataMap.getDouble("latitude")
                val lon = dataMap.getDouble("longitude")
                val alt = dataMap.getDouble("altitude")
                _uiState.update { state ->
                    state.copy(latitude = lat, longitude = lon, altitude = alt)
                }
            }
            PATH_TRACKING_STATUS -> {
                val tracking = dataMap.getBoolean("isTracking")
                _uiState.update { state ->
                    state.copy(isTracking = tracking)
                }
            }
        }
    }

    fun toggleTracking() {
        val path = if (_uiState.value.isTracking) PATH_STOP_TRACKING else PATH_START_TRACKING
        viewModelScope.launch {
            try {
                val nodes = nodeClient.connectedNodes.await()
                for (node in nodes) {
                    messageClient.sendMessage(node.id, path, ByteArray(0)).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("DashboardViewModel", "Failed to send $path message to phone", e)
            }
        }
    }

    override fun onCleared() {
        dataClient.removeListener(dataListener)
    }

    companion object {
        private const val PATH_LOCATION_UPDATE = "/location-update"
        private const val PATH_TRACKING_STATUS = "/tracking-status"
        private const val PATH_START_TRACKING = "/start-tracking"
        private const val PATH_STOP_TRACKING = "/stop-tracking"
    }
}
