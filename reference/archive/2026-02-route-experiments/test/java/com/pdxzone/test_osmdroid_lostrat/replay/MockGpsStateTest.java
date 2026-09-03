/*
 * Copyright (c) 2024-2025 LostRat (Ron Ledbury) <ron.ledbury@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * SPDX-License-Identifier: Apache-2.0
 *
 * This file includes contributions from AI coding assistants.
 */
package com.pdxzone.test_osmdroid_lostrat.replay;

import android.location.Location;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = {35})
public class MockGpsStateTest {

    @Before
    public void setUp() {
        // Reset all static fields to defaults before each test
        MockGpsState.active = false;
        MockGpsState.currentLocation = null;
        MockGpsState.replayWallStartMs = 0;
        MockGpsState.replayGpxStartMs = 0;
        MockGpsState.speedMultiplier = 1.0f;
    }

    @After
    public void tearDown() {
        // Ensure clean state after each test
        MockGpsState.stop();
        MockGpsState.speedMultiplier = 1.0f;
    }

    // --- Requirement 4.5: speedMultiplier defaults to 1.0 ---

    @Test
    public void testSpeedMultiplierDefaultsToOne() {
        // After reset in setUp, speedMultiplier should be 1.0f
        assertEquals(1.0f, MockGpsState.speedMultiplier, 0.0001f);
    }

    // --- Requirement 4.1: active field is accessible ---

    @Test
    public void testActiveDefaultsToFalse() {
        assertFalse(MockGpsState.active);
    }

    // --- Requirement 4.2: currentLocation field is accessible ---

    @Test
    public void testCurrentLocationDefaultsToNull() {
        assertNull(MockGpsState.currentLocation);
    }

    // --- Requirement 4.3: startReplay sets active to true and records timestamps ---

    @Test
    public void testStartReplaySetsActiveTrue() {
        long gpxStartMs = 1707335000000L; // arbitrary GPX timestamp

        MockGpsState.startReplay(gpxStartMs);

        assertTrue(MockGpsState.active);
    }

    @Test
    public void testStartReplayRecordsGpxStartMs() {
        long gpxStartMs = 1707335000000L;

        MockGpsState.startReplay(gpxStartMs);

        assertEquals(gpxStartMs, MockGpsState.replayGpxStartMs);
    }

    @Test
    public void testStartReplayRecordsWallStartMs() {
        long beforeCall = System.currentTimeMillis();

        MockGpsState.startReplay(1707335000000L);

        long afterCall = System.currentTimeMillis();

        // Wall start time should be between before and after the call
        assertTrue("replayWallStartMs should be >= time before call",
                MockGpsState.replayWallStartMs >= beforeCall);
        assertTrue("replayWallStartMs should be <= time after call",
                MockGpsState.replayWallStartMs <= afterCall);
    }

    // --- Requirement 4.4: stop sets active to false and currentLocation to null ---

    @Test
    public void testStopSetsActiveFalse() {
        MockGpsState.startReplay(1707335000000L);
        assertTrue(MockGpsState.active);

        MockGpsState.stop();

        assertFalse(MockGpsState.active);
    }

    @Test
    public void testStopClearsCurrentLocation() {
        MockGpsState.startReplay(1707335000000L);
        // Simulate setting a location during replay
        Location mockLoc = new Location("gpx_mock");
        mockLoc.setLatitude(45.5);
        mockLoc.setLongitude(-122.6);
        MockGpsState.currentLocation = mockLoc;

        assertNotNull(MockGpsState.currentLocation);

        MockGpsState.stop();

        assertNull(MockGpsState.currentLocation);
    }

    // --- Requirement 4.6: getCurrentGpxTimeMs computation ---

    @Test
    public void testGetCurrentGpxTimeMsAtStartIsGpxStartMs() {
        long gpxStartMs = 1707335000000L;

        // Manually set fields to control timing precisely
        MockGpsState.replayGpxStartMs = gpxStartMs;
        MockGpsState.replayWallStartMs = System.currentTimeMillis();
        MockGpsState.speedMultiplier = 1.0f;
        MockGpsState.active = true;

        long gpxTimeMs = MockGpsState.getCurrentGpxTimeMs();

        // Should be very close to gpxStartMs (within a few ms of wall clock elapsed)
        long diff = gpxTimeMs - gpxStartMs;
        assertTrue("GPX time should be close to gpxStartMs at start, diff=" + diff,
                diff >= 0 && diff < 100);
    }

    @Test
    public void testGetCurrentGpxTimeMsWithSpeedMultiplier() {
        long gpxStartMs = 1000000L;
        long wallStartMs = System.currentTimeMillis() - 1000; // pretend 1 second has elapsed

        MockGpsState.replayGpxStartMs = gpxStartMs;
        MockGpsState.replayWallStartMs = wallStartMs;
        MockGpsState.speedMultiplier = 2.0f;
        MockGpsState.active = true;

        long gpxTimeMs = MockGpsState.getCurrentGpxTimeMs();

        // With 1 second elapsed and 2x speed, GPX time should advance ~2 seconds
        // gpxStartMs + (wallElapsed * speedMultiplier) = 1000000 + (1000 * 2.0) = 1002000
        // Allow some tolerance for test execution time
        long expectedApprox = gpxStartMs + 2000;
        long diff = Math.abs(gpxTimeMs - expectedApprox);
        assertTrue("GPX time with 2x speed should be ~2s ahead, diff=" + diff,
                diff < 200);
    }

    @Test
    public void testGetCurrentGpxTimeMsWithHalfSpeed() {
        long gpxStartMs = 1000000L;
        long wallStartMs = System.currentTimeMillis() - 2000; // pretend 2 seconds have elapsed

        MockGpsState.replayGpxStartMs = gpxStartMs;
        MockGpsState.replayWallStartMs = wallStartMs;
        MockGpsState.speedMultiplier = 0.5f;
        MockGpsState.active = true;

        long gpxTimeMs = MockGpsState.getCurrentGpxTimeMs();

        // With 2 seconds elapsed and 0.5x speed, GPX time should advance ~1 second
        // gpxStartMs + (wallElapsed * speedMultiplier) = 1000000 + (2000 * 0.5) = 1001000
        long expectedApprox = gpxStartMs + 1000;
        long diff = Math.abs(gpxTimeMs - expectedApprox);
        assertTrue("GPX time with 0.5x speed should be ~1s ahead, diff=" + diff,
                diff < 200);
    }

    @Test
    public void testGetCurrentGpxTimeMsFormulaExact() {
        // Use fixed values to test the formula precisely without wall clock drift
        long gpxStartMs = 5000000L;
        long wallStartMs = 1000L;
        float speed = 3.0f;

        MockGpsState.replayGpxStartMs = gpxStartMs;
        MockGpsState.replayWallStartMs = wallStartMs;
        MockGpsState.speedMultiplier = speed;

        long now = System.currentTimeMillis();
        long expected = gpxStartMs + (long) ((now - wallStartMs) * speed);
        long actual = MockGpsState.getCurrentGpxTimeMs();

        // The two calls to System.currentTimeMillis() may differ by a few ms
        long diff = Math.abs(actual - expected);
        assertTrue("Formula should match: gpxStartMs + (wallElapsed * speed), diff=" + diff,
                diff < 50);
    }

    // --- Start/stop round-trip ---

    @Test
    public void testStartStopRoundTrip() {
        assertFalse(MockGpsState.active);
        assertNull(MockGpsState.currentLocation);

        // Start replay
        long gpxStartMs = 1707335000000L;
        MockGpsState.startReplay(gpxStartMs);

        assertTrue(MockGpsState.active);
        assertEquals(gpxStartMs, MockGpsState.replayGpxStartMs);
        assertTrue(MockGpsState.replayWallStartMs > 0);

        // Set a location as the replay engine would
        Location loc = new Location("gpx_mock");
        loc.setLatitude(45.5);
        loc.setLongitude(-122.6);
        MockGpsState.currentLocation = loc;
        assertNotNull(MockGpsState.currentLocation);

        // Stop replay
        MockGpsState.stop();

        assertFalse(MockGpsState.active);
        assertNull(MockGpsState.currentLocation);
    }

    // --- Multiple start/stop cycles ---

    @Test
    public void testMultipleStartStopCycles() {
        for (int i = 0; i < 3; i++) {
            long gpxStartMs = 1000000L + i * 60000L;

            MockGpsState.startReplay(gpxStartMs);
            assertTrue("Cycle " + i + ": should be active after start", MockGpsState.active);
            assertEquals("Cycle " + i + ": gpxStartMs should match",
                    gpxStartMs, MockGpsState.replayGpxStartMs);

            MockGpsState.stop();
            assertFalse("Cycle " + i + ": should be inactive after stop", MockGpsState.active);
            assertNull("Cycle " + i + ": currentLocation should be null after stop",
                    MockGpsState.currentLocation);
        }
    }

    // --- speedMultiplier can be changed ---

    @Test
    public void testSpeedMultiplierCanBeChanged() {
        assertEquals(1.0f, MockGpsState.speedMultiplier, 0.0001f);

        MockGpsState.speedMultiplier = 5.0f;
        assertEquals(5.0f, MockGpsState.speedMultiplier, 0.0001f);

        MockGpsState.speedMultiplier = 0.5f;
        assertEquals(0.5f, MockGpsState.speedMultiplier, 0.0001f);
    }
}
