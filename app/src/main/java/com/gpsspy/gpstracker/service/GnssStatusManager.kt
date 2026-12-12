// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.LocationManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GnssSatelliteInfo(
    val svid: Int,
    val constellationType: Int,
    val usedInFix: Boolean
)

class GnssStatusManager(
    private val context: Context
) {
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _satellites = MutableStateFlow<List<GnssSatelliteInfo>>(emptyList())
    val satellites: StateFlow<List<GnssSatelliteInfo>> = _satellites.asStateFlow()

    private var gnssCallback: GnssStatus.Callback? = null

    fun startListening() {
        if (gnssCallback != null) return
        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val callback = object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatus) {
                _satellites.value = List(status.satelliteCount) { i ->
                    GnssSatelliteInfo(
                        svid = status.getSvid(i),
                        constellationType = status.getConstellationType(i),
                        usedInFix = status.usedInFix(i)
                    )
                }
            }
        }

        try {
            locationManager.registerGnssStatusCallback(context.mainExecutor, callback)
            gnssCallback = callback
        } catch (e: SecurityException) {
            Log.e("GnssStatusManager", "Permission denied for GNSS", e)
        }
    }

    fun stopListening() {
        gnssCallback?.let {
            try {
                locationManager.unregisterGnssStatusCallback(it)
            } catch (e: IllegalArgumentException) {
                Log.w("GnssStatusManager", "GNSS callback already unregistered", e)
            }
            gnssCallback = null
        }
        _satellites.value = emptyList()
    }
}
