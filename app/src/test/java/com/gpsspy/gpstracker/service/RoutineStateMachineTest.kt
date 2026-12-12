// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.service

import com.gpsspy.gpstracker.data.database.routine.RoutineState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoutineStateMachineTest {

    private val home = GeoPoint(25.0330, 121.5654)
    private val work = GeoPoint(25.0478, 121.5170)
    private val outdoor = GeoPoint(25.0800, 121.6000)
    private val radius = 100f

    @Test
    fun stillUnderFiveMinutes_doesNotTransition() {
        val machine = RoutineStateMachine()
        val t0 = 1_000_000L

        assertNull(machine.onStillEntered(t0, home, home, work, radius))
        assertNull(machine.evaluatePendingStill(t0 + 4 * 60_000L + 59_999L, home, home, work, radius))
        assertNull(machine.currentState)
    }

    @Test
    fun stillAtFiveMinutesWithinHomeRadius_transitionsToHome() {
        val machine = RoutineStateMachine()
        val t0 = 1_000_000L
        val nearHome = GeoPoint(25.0333, 121.5655) // ~35m away

        assertNull(machine.onStillEntered(t0, nearHome, home, work, radius))
        val transition = machine.evaluatePendingStill(t0 + 5 * 60_000L, nearHome, home, work, radius)

        assertEquals(RoutineTransition(RoutineState.HOME, t0), transition)
        assertEquals(RoutineState.HOME, machine.currentState)
    }

    @Test
    fun stillAtFiveMinutesWithinWorkRadius_transitionsToWork() {
        val machine = RoutineStateMachine()
        val t0 = 1_000_000L
        val nearWork = GeoPoint(25.0480, 121.5172) // ~30m away

        assertNull(machine.onStillEntered(t0, nearWork, home, work, radius))
        val transition = machine.evaluatePendingStill(t0 + 5 * 60_000L, nearWork, home, work, radius)

        assertEquals(RoutineTransition(RoutineState.WORK, t0), transition)
        assertEquals(RoutineState.WORK, machine.currentState)
    }

    @Test
    fun stillAtFiveMinutesOutsideHomeAndWork_transitionsToOutdoorStay() {
        val machine = RoutineStateMachine()
        val t0 = 1_000_000L

        assertNull(machine.onStillEntered(t0, outdoor, home, work, radius))
        val transition = machine.evaluatePendingStill(t0 + 5 * 60_000L, outdoor, home, work, radius)

        assertEquals(RoutineTransition(RoutineState.OUTDOOR_STAY, t0), transition)
        assertEquals(RoutineState.OUTDOOR_STAY, machine.currentState)
    }

    @Test
    fun stillAtFiveMinutesWithNullLocation_transitionsToOutdoorStay() {
        val machine = RoutineStateMachine()
        val t0 = 1_000_000L

        assertNull(machine.onStillEntered(t0, null, home, work, radius))
        val transition = machine.evaluatePendingStill(t0 + 5 * 60_000L, null, home, work, radius)

        assertEquals(RoutineTransition(RoutineState.OUTDOOR_STAY, t0), transition)
    }

    @Test
    fun movingEntered_transitionsImmediatelyAndCancelsPendingStill() {
        val machine = RoutineStateMachine()
        val t0 = 1_000_000L

        assertNull(machine.onStillEntered(t0, home, home, work, radius))
        val moveTransition = machine.onMovingEntered(t0 + 60_000L)

        assertEquals(RoutineTransition(RoutineState.MOVING, t0 + 60_000L), moveTransition)
        assertNull(machine.stillStartTime)
        assertNull(machine.evaluatePendingStill(t0 + 10 * 60_000L, home, home, work, radius))
    }

    @Test
    fun stillExited_cancelsPendingStillDebounce() {
        val machine = RoutineStateMachine()
        val t0 = 1_000_000L

        assertNull(machine.onStillEntered(t0, home, home, work, radius))
        machine.onStillExited()

        assertNull(machine.stillStartTime)
        assertNull(machine.evaluatePendingStill(t0 + 5 * 60_000L, home, home, work, radius))
    }

    @Test
    fun duplicateState_doesNotEmitDuplicateTransition() {
        val machine = RoutineStateMachine()
        val t0 = 1_000_000L

        machine.restoreState(RoutineState.HOME)
        assertNull(machine.onStillEntered(t0, home, home, work, radius))
        assertNull(machine.evaluatePendingStill(t0 + 5 * 60_000L, home, home, work, radius))

        assertEquals(RoutineTransition(RoutineState.MOVING, t0 + 6 * 60_000L), machine.onMovingEntered(t0 + 6 * 60_000L))
        assertNull(machine.onMovingEntered(t0 + 7 * 60_000L))
    }
}
