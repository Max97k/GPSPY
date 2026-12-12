// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.service

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityRecognitionClient
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionEvent
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.DetectedActivity
import com.gpsspy.gpstracker.data.database.routine.RoutineAnalysisDao
import com.gpsspy.gpstracker.data.database.routine.RoutineState
import com.gpsspy.gpstracker.data.preferences.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoutineAnalysisManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val routineAnalysisDao: RoutineAnalysisDao,
    private val settingsRepository: SettingsRepository,
    private val trackingStateRepository: TrackingStateRepository
) {
    private val activityRecognitionClient: ActivityRecognitionClient = ActivityRecognition.getClient(context)

    // Updated from ActivityUpdateReceiver (-1 = unknown, otherwise DetectedActivity.* constants)
    private val _currentPhysicalActivity = MutableStateFlow(-1)
    val currentPhysicalActivity: StateFlow<Int> = _currentPhysicalActivity.asStateFlow()

    private val stateMutex = Mutex()
    private val stateMachine = RoutineStateMachine()
    private var isStateRestored = false
    private var stillTimerJob: Job? = null
    private val managerScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Volatile
    private var homeLocation: Pair<Double?, Double?> = Pair(null, null)

    @Volatile
    private var workLocation: Pair<Double?, Double?> = Pair(null, null)

    @Volatile
    private var analysisRadius: Float = SettingsRepository.DEFAULT_ANALYSIS_RADIUS

    private val pendingIntent: PendingIntent by lazy {
        val intent = Intent(context, ActivityUpdateReceiver::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        PendingIntent.getBroadcast(context, 0, intent, flags)
    }

    init {
        managerScope.launch {
            settingsRepository.homeLocationFlow.collect { homeLocation = it }
        }
        managerScope.launch {
            settingsRepository.workLocationFlow.collect { workLocation = it }
        }
        managerScope.launch {
            settingsRepository.analysisRadiusFlow.collect { analysisRadius = it }
        }
        managerScope.launch {
            stateMutex.withLock {
                ensureStateRestored()
            }
        }
    }

    fun startListening() {
        if (context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            Log.w("RoutineAnalysisManager", "Cannot start activity transitions: ACTIVITY_RECOGNITION not granted")
            return
        }

        val transitions = buildList {
            for (activityType in TRACKED_ACTIVITIES) {
                add(
                    ActivityTransition.Builder()
                        .setActivityType(activityType)
                        .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                        .build()
                )
                add(
                    ActivityTransition.Builder()
                        .setActivityType(activityType)
                        .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_EXIT)
                        .build()
                )
            }
        }
        val request = ActivityTransitionRequest(transitions)

        try {
            activityRecognitionClient.requestActivityTransitionUpdates(request, pendingIntent)
                .addOnSuccessListener {
                    Log.d("RoutineAnalysisManager", "Successfully requested activity transition updates")
                }
                .addOnFailureListener { e ->
                    Log.e("RoutineAnalysisManager", "Failed to request activity transition updates", e)
                }
        } catch (e: SecurityException) {
            Log.e("RoutineAnalysisManager", "SecurityException requesting activity transition updates", e)
        }
    }

    fun stopListening() {
        managerScope.launch {
            stateMutex.withLock {
                stillTimerJob?.cancel()
                stillTimerJob = null
            }
        }

        if (context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            Log.w("RoutineAnalysisManager", "Skipping transition removal: ACTIVITY_RECOGNITION not granted")
            return
        }

        try {
            activityRecognitionClient.removeActivityTransitionUpdates(pendingIntent)
                .addOnSuccessListener {
                    Log.d("RoutineAnalysisManager", "Successfully removed activity transition updates")
                }
                .addOnFailureListener { e ->
                    Log.e("RoutineAnalysisManager", "Failed to remove activity transition updates", e)
                }
        } catch (e: SecurityException) {
            Log.e("RoutineAnalysisManager", "SecurityException removing activity transition updates", e)
        }
    }

    suspend fun handleActivityTransitions(events: List<ActivityTransitionEvent>) {
        stateMutex.withLock {
            ensureStateRestored()

            for (event in events) {
                val now = System.currentTimeMillis()
                val activityType = event.activityType
                val isMoving = activityType in MOVING_ACTIVITIES

                if (event.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) {
                    _currentPhysicalActivity.value = activityType
                    Log.d("RoutineAnalysisManager", "Transition ENTER for activity: $activityType")

                    if (activityType == DetectedActivity.STILL) {
                        val transition = stateMachine.onStillEntered(
                            nowMs = now,
                            location = currentGeoPoint(),
                            home = homeGeoPoint(),
                            work = workGeoPoint(),
                            radiusMeters = analysisRadius
                        )
                        if (transition != null) {
                            commitTransition(transition)
                        } else if (stillTimerJob?.isActive != true) {
                            stillTimerJob = managerScope.launch {
                                delay(RoutineStateMachine.DEFAULT_STILL_DEBOUNCE_MS)
                                stateMutex.withLock {
                                    ensureStateRestored()
                                    val delayedTransition = stateMachine.evaluatePendingStill(
                                        nowMs = System.currentTimeMillis(),
                                        location = currentGeoPoint(),
                                        home = homeGeoPoint(),
                                        work = workGeoPoint(),
                                        radiusMeters = analysisRadius
                                    )
                                    if (delayedTransition != null) {
                                        commitTransition(delayedTransition)
                                    }
                                }
                            }
                        }
                    } else if (isMoving) {
                        stillTimerJob?.cancel()
                        stillTimerJob = null
                        val transition = stateMachine.onMovingEntered(now)
                        if (transition != null) {
                            commitTransition(transition)
                        }
                    }
                } else if (event.transitionType == ActivityTransition.ACTIVITY_TRANSITION_EXIT) {
                    Log.d("RoutineAnalysisManager", "Transition EXIT for activity: $activityType")
                    if (activityType == DetectedActivity.STILL) {
                        stillTimerJob?.cancel()
                        stillTimerJob = null
                        stateMachine.onStillExited()
                    }
                }
            }
        }
    }

    private suspend fun ensureStateRestored() {
        if (!isStateRestored) {
            val lastState = routineAnalysisDao.getCurrentState()
            stateMachine.restoreState(lastState?.state)
            isStateRestored = true
        }
    }

    private suspend fun commitTransition(transition: RoutineTransition) {
        Log.d(
            "RoutineAnalysisManager",
            "State transition committed: ${transition.newState} at ${transition.startTime}"
        )
        routineAnalysisDao.transitionToState(transition.newState, transition.startTime)
    }

    private fun currentGeoPoint(): GeoPoint? {
        val loc = trackingStateRepository.currentLocation.value ?: return null
        return GeoPoint(loc.latitude, loc.longitude)
    }

    private fun homeGeoPoint(): GeoPoint? {
        val (lat, lng) = homeLocation
        return if (lat != null && lng != null) GeoPoint(lat, lng) else null
    }

    private fun workGeoPoint(): GeoPoint? {
        val (lat, lng) = workLocation
        return if (lat != null && lng != null) GeoPoint(lat, lng) else null
    }

    companion object {
        private val MOVING_ACTIVITIES = setOf(
            DetectedActivity.IN_VEHICLE,
            DetectedActivity.ON_BICYCLE,
            DetectedActivity.WALKING,
            DetectedActivity.RUNNING
        )

        private val TRACKED_ACTIVITIES = listOf(
            DetectedActivity.STILL,
            DetectedActivity.WALKING,
            DetectedActivity.RUNNING,
            DetectedActivity.ON_BICYCLE,
            DetectedActivity.IN_VEHICLE
        )
    }
}
