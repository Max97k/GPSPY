// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gpsspy.gpstracker.R
import com.gpsspy.gpstracker.ui.viewmodels.SettingsViewModel
import com.gpsspy.gpstracker.update.AppUpdateStatus

@Composable
fun MainScreen(
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val appUpdateStatus by settingsViewModel.appUpdateStatus.collectAsStateWithLifecycle()
    val updateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { }

    LaunchedEffect(settingsViewModel) {
        settingsViewModel.checkForUpdates(userInitiated = false)
    }

    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    val tabs = listOf(
        stringResource(R.string.tab_record),
        stringResource(R.string.tab_manager),
        stringResource(R.string.tab_settings),
        stringResource(R.string.tab_analysis)
    )
    val icons = listOf(
        Icons.Default.LocationOn,
        Icons.AutoMirrored.Filled.List,
        Icons.Default.Settings,
        Icons.Default.DateRange
    )

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            tabs.forEachIndexed { index, title ->
                item(
                    icon = { Icon(icons[index], contentDescription = title) },
                    label = { Text(title) },
                    selected = selectedTab == index,
                    onClick = { selectedTab = index }
                )
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AppUpdateBanner(
                    status = appUpdateStatus,
                    onStartUpdate = { settingsViewModel.startFlexibleUpdate(updateLauncher) },
                    onCompleteUpdate = { settingsViewModel.completeUpdate() }
                )

                val contentModifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                    label = "MainTabTransition",
                    modifier = contentModifier
                ) { targetTab ->
                    when (targetTab) {
                        0 -> TrackingScreen(modifier = Modifier.fillMaxSize())
                        1 -> HistoryScreen(modifier = Modifier.fillMaxSize())
                        2 -> SettingsScreen(modifier = Modifier.fillMaxSize(), viewModel = settingsViewModel)
                        3 -> RoutineAnalysisScreen(modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

@Composable
private fun AppUpdateBanner(
    status: AppUpdateStatus,
    onStartUpdate: () -> Unit,
    onCompleteUpdate: () -> Unit
) {
    val showBanner = status is AppUpdateStatus.Available ||
        status is AppUpdateStatus.Downloading ||
        status is AppUpdateStatus.Downloaded
    if (!showBanner) return

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val message = when (status) {
                is AppUpdateStatus.Available -> stringResource(R.string.update_available_banner)
                is AppUpdateStatus.Downloading -> stringResource(R.string.update_downloading, status.progressPercent)
                is AppUpdateStatus.Downloaded -> stringResource(R.string.update_downloaded)
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
            when (status) {
                is AppUpdateStatus.Available -> {
                    Button(onClick = onStartUpdate) {
                        Text(stringResource(R.string.update_now_button))
                    }
                }
                is AppUpdateStatus.Downloaded -> {
                    Button(onClick = onCompleteUpdate) {
                        Text(stringResource(R.string.update_restart_button))
                    }
                }
                else -> {}
            }
        }
    }
}
