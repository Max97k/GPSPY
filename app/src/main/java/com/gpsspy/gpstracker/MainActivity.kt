// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.gpsspy.gpstracker.ui.screens.MainScreen
import com.gpsspy.gpstracker.ui.screens.PermissionScreen
import com.gpsspy.gpstracker.ui.theme.GpsTrackerTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            GpsTrackerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var showPermissionFlow by rememberSaveable { mutableStateOf(!hasForegroundLocation()) }

                    LifecycleResumeEffect(Unit) {
                        if (!hasForegroundLocation()) {
                            showPermissionFlow = true
                        } else if (showPermissionFlow && hasBackgroundLocation()) {
                            showPermissionFlow = false
                        }
                        onPauseOrDispose { }
                    }

                    if (!showPermissionFlow) {
                        MainScreen()
                    } else {
                        PermissionScreen(
                            onPermissionsGranted = {
                                showPermissionFlow = false
                            }
                        )
                    }
                }
            }
        }
    }

    private fun hasForegroundLocation(): Boolean {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasBackgroundLocation(): Boolean {
        return checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
}
