// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineTrackParserTest {

    @Test
    fun parseJsonl_validLines_returnsLocationPointsInOrder() {
        val jsonl = """
            {"lat":25.033,"lon":121.5654,"alt":12.5,"speed":1.4,"bearing":90.0,"ts":1704067200000}
            {"ts":1704067205000,"bearing":180.0,"speed":2.0,"alt":13.0,"lon":121.5659,"lat":25.0335}
        """.trimIndent()

        val points = OfflineTrackParser.parseJsonl(jsonl)

        assertEquals(2, points.size)
        assertEquals(25.033, points[0].latitude, 1e-6)
        assertEquals(121.5654, points[0].longitude, 1e-6)
        assertEquals(12.5, points[0].altitude, 1e-6)
        assertEquals(1.4f, points[0].speed, 1e-4f)
        assertEquals(90.0f, points[0].bearing, 1e-4f)
        assertEquals(1704067200000L, points[0].timestamp)

        assertEquals(25.0335, points[1].latitude, 1e-6)
        assertEquals(1704067205000L, points[1].timestamp)
    }

    @Test
    fun parseJsonl_malformedAndNonFiniteLines_areSkippedSafely() {
        val jsonl = """
            
            not json
            {"lat":25.0,"lon":121.5}
            {"lat":NaN,"lon":121.5,"alt":10.0,"speed":0.0,"bearing":0.0,"ts":1704067200000}
            {"lat":25.04,"lon":121.55,"alt":NaN,"speed":0.0,"bearing":0.0,"ts":1704067210000}
        """.trimIndent()

        val points = OfflineTrackParser.parseJsonl(jsonl)

        assertEquals(1, points.size)
        assertEquals(25.04, points[0].latitude, 1e-6)
        assertEquals(121.55, points[0].longitude, 1e-6)
        assertEquals(0.0, points[0].altitude, 1e-6)
        assertEquals(1704067210000L, points[0].timestamp)
    }

    @Test
    fun parseJsonl_emptyInput_returnsEmptyList() {
        assertTrue(OfflineTrackParser.parseJsonl("").isEmpty())
        assertTrue(OfflineTrackParser.parseJsonl("   \n  ").isEmpty())
    }
}
