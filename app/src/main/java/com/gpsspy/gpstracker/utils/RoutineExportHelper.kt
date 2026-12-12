// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.gpsspy.gpstracker.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object RoutineExportHelper {

    suspend fun exportAndShareJson(
        context: Context,
        jsonContent: String,
        fileName: String
    ) {
        try {
            val file = withContext(Dispatchers.IO) {
                val path = File(context.cacheDir, "routine_exports")
                if (!path.exists()) path.mkdirs()

                val targetFile = File(path, fileName)
                targetFile.writeText(jsonContent, Charsets.UTF_8)
                targetFile
            }

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(intent, context.getString(R.string.chooser_export_routine))
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_export_failed, e.message.toString()),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
