// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.update

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.ktx.bytesDownloaded
import com.google.android.play.core.ktx.isFlexibleUpdateAllowed
import com.google.android.play.core.ktx.requestAppUpdateInfo
import com.google.android.play.core.ktx.requestCompleteUpdate
import com.google.android.play.core.ktx.totalBytesToDownload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface AppUpdateRepository {
    val updateStatus: StateFlow<AppUpdateStatus>

    suspend fun checkForUpdate(userInitiated: Boolean = true)

    fun startFlexibleUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean

    suspend fun completeUpdate()

    fun resetStatus()
}

internal fun mapUpdateInfoToStatus(
    installStatus: Int,
    availability: Int,
    isFlexibleAllowed: Boolean,
    availableVersionCode: Int,
    bytesDownloaded: Long,
    totalBytesToDownload: Long,
    userInitiated: Boolean
): AppUpdateStatus = when {
    installStatus == InstallStatus.DOWNLOADED -> AppUpdateStatus.Downloaded
    installStatus == InstallStatus.DOWNLOADING ||
        installStatus == InstallStatus.PENDING ||
        installStatus == InstallStatus.INSTALLING ||
        availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
        AppUpdateStatus.Downloading(
            bytesDownloaded = bytesDownloaded,
            totalBytesToDownload = totalBytesToDownload
        )
    }
    availability == UpdateAvailability.UPDATE_AVAILABLE -> {
        AppUpdateStatus.Available(
            availableVersionCode = availableVersionCode,
            isFlexibleAllowed = isFlexibleAllowed
        )
    }
    userInitiated -> AppUpdateStatus.UpToDate
    else -> AppUpdateStatus.Idle
}

@Singleton
class AppUpdateRepositoryImpl @Inject constructor(
    private val appUpdateManager: AppUpdateManager
) : AppUpdateRepository {

    private val _updateStatus = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    override val updateStatus: StateFlow<AppUpdateStatus> = _updateStatus.asStateFlow()

    private var latestUpdateInfo: AppUpdateInfo? = null

    private val installStateListener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.PENDING -> {
                _updateStatus.value = AppUpdateStatus.Downloading(
                    bytesDownloaded = 0L,
                    totalBytesToDownload = state.totalBytesToDownload()
                )
            }
            InstallStatus.DOWNLOADING -> {
                _updateStatus.value = AppUpdateStatus.Downloading(
                    bytesDownloaded = state.bytesDownloaded(),
                    totalBytesToDownload = state.totalBytesToDownload()
                )
            }
            InstallStatus.INSTALLING -> {
                if (_updateStatus.value !is AppUpdateStatus.Downloading) {
                    _updateStatus.value = AppUpdateStatus.Downloading(
                        bytesDownloaded = state.bytesDownloaded(),
                        totalBytesToDownload = state.totalBytesToDownload()
                    )
                }
            }
            InstallStatus.DOWNLOADED -> {
                _updateStatus.value = AppUpdateStatus.Downloaded
            }
            InstallStatus.FAILED -> {
                _updateStatus.value = AppUpdateStatus.Failed("Download failed")
            }
            InstallStatus.INSTALLED, InstallStatus.CANCELED -> {
                _updateStatus.value = AppUpdateStatus.Idle
            }
            else -> {}
        }
    }

    init {
        try {
            appUpdateManager.registerListener(installStateListener)
        } catch (_: Exception) {
        }
    }

    override suspend fun checkForUpdate(userInitiated: Boolean) {
        withContext(Dispatchers.IO) {
            if (userInitiated) {
                _updateStatus.value = AppUpdateStatus.Checking
            }
            try {
                val info = appUpdateManager.requestAppUpdateInfo()
                latestUpdateInfo = info
                _updateStatus.value = mapUpdateInfoToStatus(
                    installStatus = info.installStatus(),
                    availability = info.updateAvailability(),
                    isFlexibleAllowed = info.isFlexibleUpdateAllowed,
                    availableVersionCode = info.availableVersionCode(),
                    bytesDownloaded = info.bytesDownloaded,
                    totalBytesToDownload = info.totalBytesToDownload,
                    userInitiated = userInitiated
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (userInitiated) {
                    _updateStatus.value = AppUpdateStatus.Failed(e.localizedMessage)
                } else if (_updateStatus.value !is AppUpdateStatus.Downloaded &&
                    _updateStatus.value !is AppUpdateStatus.Downloading
                ) {
                    _updateStatus.value = AppUpdateStatus.Idle
                }
            }
        }
    }

    override fun startFlexibleUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean {
        val info = latestUpdateInfo ?: return false
        return try {
            val options = AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
            appUpdateManager.startUpdateFlowForResult(info, launcher, options)
        } catch (e: Exception) {
            _updateStatus.value = AppUpdateStatus.Failed(e.localizedMessage)
            false
        }
    }

    override suspend fun completeUpdate() {
        withContext(Dispatchers.IO) {
            try {
                appUpdateManager.requestCompleteUpdate()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _updateStatus.value = AppUpdateStatus.Failed(e.localizedMessage)
            }
        }
    }

    override fun resetStatus() {
        _updateStatus.value = AppUpdateStatus.Idle
    }
}
