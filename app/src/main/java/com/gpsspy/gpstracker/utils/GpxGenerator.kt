// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.utils

import com.gpsspy.gpstracker.data.database.LocationPoint
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object GpxGenerator {

    private val isoFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC)

    /**
     * Generates a valid GPX 1.1 XML string from a list of LocationPoints.
     * Includes <ele> tags for 3D trajectory rendering.
     */
    fun generateGpx(points: List<LocationPoint>, sessionName: String = "Tracking Session"): String {
        val sb = StringBuilder()
        writeGpx(sb, points, sessionName)
        return sb.toString()
    }

    /**
     * Streams a valid GPX 1.1 XML directly to an Appendable (e.g. Writer or StringBuilder).
     */
    fun writeGpx(writer: Appendable, points: List<LocationPoint>, sessionName: String = "Tracking Session") {
        writeHeader(writer, sessionName, points.firstOrNull()?.timestamp)
        for (point in points) {
            appendTrackPoint(writer, point)
        }
        writeFooter(writer)
    }

    /**
     * Streams GPX 1.1 XML in batches to avoid loading large sessions into memory.
     * Returns false if the session has no points.
     */
    suspend fun writeGpxStreaming(
        writer: Appendable,
        sessionName: String = "Tracking Session",
        batchSize: Int = 1000,
        fetchBatch: suspend (limit: Int, offset: Int) -> List<LocationPoint>
    ): Boolean {
        var offset = 0
        val firstBatch = fetchBatch(batchSize, offset)
        if (firstBatch.isEmpty()) return false

        writeHeader(writer, sessionName, firstBatch.first().timestamp)
        var currentBatch = firstBatch
        while (currentBatch.isNotEmpty()) {
            for (point in currentBatch) {
                appendTrackPoint(writer, point)
            }
            if (currentBatch.size < batchSize) break
            offset += currentBatch.size
            currentBatch = fetchBatch(batchSize, offset)
        }
        writeFooter(writer)
        return true
    }

    private fun writeHeader(writer: Appendable, sessionName: String, firstTimestamp: Long?) {
        writer.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\" ?>\n")
        writer.append("<gpx xmlns=\"http://www.topografix.com/GPX/1/1\" ")
        writer.append("creator=\"GPSTrackerApp\" version=\"1.1\" ")
        writer.append("xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" ")
        writer.append("xsi:schemaLocation=\"http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd\">\n")

        writer.append("  <metadata>\n")
        writer.append("    <name>").append(escapeXml(sessionName)).append("</name>\n")
        if (firstTimestamp != null) {
            writer.append("    <time>").append(formatTime(firstTimestamp)).append("</time>\n")
        }
        writer.append("  </metadata>\n")

        writer.append("  <trk>\n")
        writer.append("    <name>").append(escapeXml(sessionName)).append("</name>\n")
        writer.append("    <trkseg>\n")
    }

    private fun appendTrackPoint(writer: Appendable, point: LocationPoint) {
        if (!point.latitude.isFinite() || !point.longitude.isFinite()) return
        val safeAltitude = if (point.altitude.isFinite()) point.altitude else 0.0
        writer.append("      <trkpt lat=\"").append(formatDecimal(point.latitude)).append("\" lon=\"").append(formatDecimal(point.longitude)).append("\">\n")
        writer.append("        <ele>").append(formatDecimal(safeAltitude)).append("</ele>\n")
        writer.append("        <time>").append(formatTime(point.timestamp)).append("</time>\n")
        writer.append("      </trkpt>\n")
    }

    private fun writeFooter(writer: Appendable) {
        writer.append("    </trkseg>\n")
        writer.append("  </trk>\n")
        writer.append("</gpx>\n")
    }

    private fun formatDecimal(value: Double): String {
        return BigDecimal.valueOf(value).toPlainString()
    }

    private fun formatTime(timeMs: Long): String {
        return isoFormatter.format(Instant.ofEpochMilli(timeMs))
    }

    private fun escapeXml(input: String): String {
        return input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
