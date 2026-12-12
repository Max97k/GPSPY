// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.location.ActivityTransitionResult
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ActivityUpdateReceiver : BroadcastReceiver() {

    @Inject
    lateinit var routineAnalysisManager: RoutineAnalysisManager

    override fun onReceive(context: Context, intent: Intent) {
        if (!ActivityTransitionResult.hasResult(intent)) return
        val result = ActivityTransitionResult.extractResult(intent) ?: return
        val events = result.transitionEvents
        if (events.isEmpty()) return

        Log.d("ActivityUpdateReceiver", "Received ${events.size} activity transition event(s)")
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                routineAnalysisManager.handleActivityTransitions(events)
            } catch (e: Exception) {
                Log.e("ActivityUpdateReceiver", "Failed to process activity transitions", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
