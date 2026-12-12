// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.service

import com.gpsspy.gpstracker.data.database.routine.RoutineState
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class RoutineTransition(
    val newState: RoutineState,
    val startTime: Long
)

class RoutineStateMachine(
    private val stillDebounceMs: Long = DEFAULT_STILL_DEBOUNCE_MS
) {
    var currentState: RoutineState? = null
        private set

    var stillStartTime: Long? = null
        private set

    fun restoreState(state: RoutineState?) {
        currentState = state
    }

    fun onStillEntered(
        nowMs: Long,
        location: GeoPoint?,
        home: GeoPoint?,
        work: GeoPoint?,
        radiusMeters: Float
    ): RoutineTransition? {
        if (stillStartTime == null) {
            stillStartTime = nowMs
        }
        return evaluatePendingStill(nowMs, location, home, work, radiusMeters)
    }

    fun evaluatePendingStill(
        nowMs: Long,
        location: GeoPoint?,
        home: GeoPoint?,
        work: GeoPoint?,
        radiusMeters: Float
    ): RoutineTransition? {
        val startedAt = stillStartTime ?: return null
        if (nowMs - startedAt < stillDebounceMs) {
            return null
        }

        val target = classifyStillLocation(location, home, work, radiusMeters)
        if (currentState != target) {
            currentState = target
            return RoutineTransition(target, startedAt)
        }
        return null
    }

    fun onStillExited() {
        stillStartTime = null
    }

    fun onMovingEntered(nowMs: Long): RoutineTransition? {
        stillStartTime = null
        if (currentState != RoutineState.MOVING) {
            currentState = RoutineState.MOVING
            return RoutineTransition(RoutineState.MOVING, nowMs)
        }
        return null
    }

    private fun classifyStillLocation(
        location: GeoPoint?,
        home: GeoPoint?,
        work: GeoPoint?,
        radiusMeters: Float
    ): RoutineState {
        if (location == null) return RoutineState.OUTDOOR_STAY
        if (home != null && distanceMeters(location, home) <= radiusMeters) {
            return RoutineState.HOME
        }
        if (work != null && distanceMeters(location, work) <= radiusMeters) {
            return RoutineState.WORK
        }
        return RoutineState.OUTDOOR_STAY
    }

    companion object {
        const val DEFAULT_STILL_DEBOUNCE_MS = 5 * 60 * 1000L

        fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
            val earthRadiusMeters = 6_371_000.0
            val dLat = Math.toRadians(b.latitude - a.latitude)
            val dLon = Math.toRadians(b.longitude - a.longitude)
            val lat1 = Math.toRadians(a.latitude)
            val lat2 = Math.toRadians(b.latitude)

            val sinHalfLat = sin(dLat / 2.0)
            val sinHalfLon = sin(dLon / 2.0)
            val h = sinHalfLat.pow(2.0) + cos(lat1) * cos(lat2) * sinHalfLon.pow(2.0)
            val c = 2.0 * atan2(sqrt(h), sqrt(1.0 - h))
            return earthRadiusMeters * c
        }
    }
}
