/*
 * Copyright (c) 2024-2026 LostRat (Ron Ledbury) <ron.ledbury@gmail.com>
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
package com.pdxzone.test_osmdroid_lostrat.gpxreplay;

/**
 * One timed GPS fix from a GPX {@code <trkpt>}.
 * <p>
 * Immutable and free of Android or osmdroid types so the replay core can be unit-tested on a plain JVM.
 */
public final class TrackPoint {

    public final double latitude;
    public final double longitude;
    /** Elevation in metres, or 0 when the GPX point had no {@code <ele>}. */
    public final double elevationM;
    /** UTC epoch milliseconds from the GPX {@code <time>} element. */
    public final long timeMs;

    public TrackPoint(double latitude, double longitude, double elevationM, long timeMs) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.elevationM = elevationM;
        this.timeMs = timeMs;
    }

    /**
     * Linear interpolation between two fixes at {@code timeMs}. Times outside {@code [a, b]} clamp to the
     * nearer end. Linear lat/lon is accurate enough for the few metres between consecutive GPS fixes.
     */
    public static TrackPoint interpolate(TrackPoint a, TrackPoint b, long timeMs) {
        if (b.timeMs <= a.timeMs || timeMs <= a.timeMs) {
            return a;
        }
        if (timeMs >= b.timeMs) {
            return b;
        }
        double f = (double) (timeMs - a.timeMs) / (double) (b.timeMs - a.timeMs);
        return new TrackPoint(
                a.latitude + (b.latitude - a.latitude) * f,
                a.longitude + (b.longitude - a.longitude) * f,
                a.elevationM + (b.elevationM - a.elevationM) * f,
                timeMs);
    }

    @Override
    public String toString() {
        return "TrackPoint{" + latitude + ", " + longitude + ", ele=" + elevationM + ", t=" + timeMs + '}';
    }
}
