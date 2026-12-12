// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.update

import androidx.compose.runtime.Immutable

/**
 * Immutable state for Google Play In-App Update checking, download progress, and installation.
 */
@Immutable
sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus
    data object Checking : AppUpdateStatus
    data class Available(
        val availableVersionCode: Int,
        val isFlexibleAllowed: Boolean = true
    ) : AppUpdateStatus

    data object UpToDate : AppUpdateStatus
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytesToDownload: Long
    ) : AppUpdateStatus {
        val progressPercent: Int
            get() = if (totalBytesToDownload > 0) {
                ((bytesDownloaded * 100) / totalBytesToDownload).toInt().coerceIn(0, 100)
            } else {
                0
            }
    }

    data object Downloaded : AppUpdateStatus
    data class Failed(val message: String? = null) : AppUpdateStatus
}
