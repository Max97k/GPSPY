// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.update

import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import org.junit.Assert.assertEquals
import org.junit.Test

class AppUpdateRepositoryTest {

    @Test
    fun mapUpdateInfoToStatus_downloaded_returnsDownloaded() {
        val status = mapUpdateInfoToStatus(
            installStatus = InstallStatus.DOWNLOADED,
            availability = UpdateAvailability.UPDATE_AVAILABLE,
            isFlexibleAllowed = true,
            availableVersionCode = 200,
            bytesDownloaded = 100L,
            totalBytesToDownload = 100L,
            userInitiated = false
        )
        assertEquals(AppUpdateStatus.Downloaded, status)
    }

    @Test
    fun mapUpdateInfoToStatus_downloading_returnsDownloadingWithProgress() {
        val status = mapUpdateInfoToStatus(
            installStatus = InstallStatus.DOWNLOADING,
            availability = UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS,
            isFlexibleAllowed = true,
            availableVersionCode = 200,
            bytesDownloaded = 50L,
            totalBytesToDownload = 200L,
            userInitiated = true
        )
        assertEquals(AppUpdateStatus.Downloading(50L, 200L), status)
        assertEquals(25, (status as AppUpdateStatus.Downloading).progressPercent)
    }

    @Test
    fun mapUpdateInfoToStatus_available_returnsAvailable() {
        val status = mapUpdateInfoToStatus(
            installStatus = InstallStatus.UNKNOWN,
            availability = UpdateAvailability.UPDATE_AVAILABLE,
            isFlexibleAllowed = true,
            availableVersionCode = 205,
            bytesDownloaded = 0L,
            totalBytesToDownload = 0L,
            userInitiated = false
        )
        assertEquals(AppUpdateStatus.Available(availableVersionCode = 205, isFlexibleAllowed = true), status)
    }

    @Test
    fun mapUpdateInfoToStatus_noUpdate_respectsUserInitiated() {
        val manual = mapUpdateInfoToStatus(
            installStatus = InstallStatus.UNKNOWN,
            availability = UpdateAvailability.UPDATE_NOT_AVAILABLE,
            isFlexibleAllowed = false,
            availableVersionCode = 0,
            bytesDownloaded = 0L,
            totalBytesToDownload = 0L,
            userInitiated = true
        )
        val silent = mapUpdateInfoToStatus(
            installStatus = InstallStatus.UNKNOWN,
            availability = UpdateAvailability.UPDATE_NOT_AVAILABLE,
            isFlexibleAllowed = false,
            availableVersionCode = 0,
            bytesDownloaded = 0L,
            totalBytesToDownload = 0L,
            userInitiated = false
        )
        assertEquals(AppUpdateStatus.UpToDate, manual)
        assertEquals(AppUpdateStatus.Idle, silent)
    }

    @Test
    fun downloadingProgressPercent_clampsAndHandlesZeroTotal() {
        assertEquals(0, AppUpdateStatus.Downloading(50L, 0L).progressPercent)
        assertEquals(100, AppUpdateStatus.Downloading(250L, 100L).progressPercent)
    }
}
