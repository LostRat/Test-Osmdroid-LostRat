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

/**
 * A static class with volatile fields that acts as a bridge between the replay
 * engine and GPS listeners. When active, GPS listeners check this class to
 * determine whether to use mock data instead of real GPS.
 *
 * <p>All fields are volatile for thread-safe single-writer (replay tick) /
 * multiple-reader (GPS listeners) access. No synchronization is needed since
 * each field is independently atomic for reads/writes of primitive types and
 * references.
 *
 * <p>No instances are needed — all fields and methods are static.
 */
public class MockGpsState {

    /** Whether mock GPS mode is currently engaged. GPS listeners check this field. */
    public static volatile boolean active = false;

    /** The current mock Location object that GPS listeners consume when active. */
    public static volatile Location currentLocation = null;

    /** Wall clock time (ms since epoch) when replay was started. */
    public static volatile long replayWallStartMs = 0;

    /** GPX timestamp (ms since epoch) corresponding to the start of replay. */
    public static volatile long replayGpxStartMs = 0;

    /** Speed multiplier for replay. 1.0 = real time, 2.0 = double speed, etc. */
    public static volatile float speedMultiplier = 1.0f;

    /** Private constructor to prevent instantiation. */
    private MockGpsState() {
    }

    /**
     * Start replay mode. Records the wall clock start time, sets the GPX start
     * timestamp, and sets active to true.
     *
     * @param gpxStartMs the GPX timestamp (ms since epoch) where replay begins
     */
    public static void startReplay(long gpxStartMs) {
        replayWallStartMs = System.currentTimeMillis();
        replayGpxStartMs = gpxStartMs;
        active = true;
    }

    /**
     * Stop replay mode. Sets active to false and clears the current location.
     */
    public static void stop() {
        active = false;
        currentLocation = null;
    }

    /**
     * Compute the current GPX timestamp based on wall clock elapsed time and
     * the speed multiplier.
     *
     * <p>Formula: {@code gpxStartMs + (wallElapsed * speedMultiplier)}
     *
     * @return the current GPX timestamp in milliseconds since epoch
     */
    public static long getCurrentGpxTimeMs() {
        return replayGpxStartMs + (long) ((System.currentTimeMillis() - replayWallStartMs) * speedMultiplier);
    }
}
