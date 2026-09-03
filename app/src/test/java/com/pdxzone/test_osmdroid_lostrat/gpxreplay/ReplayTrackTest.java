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

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

/** Plain JVM tests: ReplayTrack has no Android dependencies. */
public class ReplayTrackTest {

    private static final long T0 = 1_700_000_000_000L;

    private static ReplayTrack threePoints() {
        // 10 s apart, moving north-east and climbing.
        return ReplayTrack.of(Arrays.asList(
                new TrackPoint(45.0, -122.0, 100, T0),
                new TrackPoint(45.001, -122.001, 110, T0 + 10_000),
                new TrackPoint(45.002, -122.002, 120, T0 + 20_000)));
    }

    @Test
    public void ofSortsByTimeAndComputesBounds() {
        ReplayTrack track = ReplayTrack.of(Arrays.asList(
                new TrackPoint(45.002, -122.002, 0, T0 + 20_000),
                new TrackPoint(45.0, -122.0, 0, T0),
                new TrackPoint(45.001, -122.001, 0, T0 + 10_000)));

        assertEquals(T0, track.getStartTimeMs());
        assertEquals(T0 + 20_000, track.getEndTimeMs());
        assertEquals(20_000, track.getDurationMs());
        assertEquals(45.0, track.getMinLatitude(), 0);
        assertEquals(45.002, track.getMaxLatitude(), 0);
        assertEquals(-122.002, track.getMinLongitude(), 0);
        assertEquals(-122.0, track.getMaxLongitude(), 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void ofRejectsEmptyList() {
        ReplayTrack.of(Collections.<TrackPoint>emptyList());
    }

    @Test
    public void indexAtOrBeforeCoversAllRegions() {
        ReplayTrack track = threePoints();
        assertEquals(0, track.indexAtOrBefore(T0 - 5_000));   // before start
        assertEquals(0, track.indexAtOrBefore(T0));           // exactly first
        assertEquals(0, track.indexAtOrBefore(T0 + 9_999));   // just before second
        assertEquals(1, track.indexAtOrBefore(T0 + 10_000));  // exactly second
        assertEquals(1, track.indexAtOrBefore(T0 + 15_000));  // between
        assertEquals(2, track.indexAtOrBefore(T0 + 20_000));  // exactly last
        assertEquals(2, track.indexAtOrBefore(T0 + 99_000));  // after end
    }

    @Test
    public void positionAtInterpolatesBetweenFixes() {
        TrackPoint p = threePoints().positionAt(T0 + 5_000);
        assertEquals(45.0005, p.latitude, 1e-9);
        assertEquals(-122.0005, p.longitude, 1e-9);
        assertEquals(105, p.elevationM, 1e-9);
        assertEquals(T0 + 5_000, p.timeMs);
    }

    @Test
    public void positionAtClampsOutsideTrack() {
        ReplayTrack track = threePoints();
        assertSame(track.get(0), track.positionAt(T0 - 60_000));
        assertSame(track.get(2), track.positionAt(T0 + 60_000));
        assertSame(track.get(2), track.positionAt(T0 + 20_000));
    }

    @Test
    public void positionAtOnExactFixReturnsThatFix() {
        ReplayTrack track = threePoints();
        TrackPoint p = track.positionAt(T0 + 10_000);
        assertEquals(track.get(1).latitude, p.latitude, 0);
        assertEquals(track.get(1).timeMs, p.timeMs);
    }

    @Test
    public void singlePointTrackHasZeroDuration() {
        ReplayTrack track = ReplayTrack.of(Collections.singletonList(new TrackPoint(1, 2, 3, T0)));
        assertEquals(0, track.getDurationMs());
        assertSame(track.get(0), track.positionAt(T0 + 1000));
        assertEquals(0, track.indexAtOrBefore(T0 + 1000));
    }

    @Test
    public void duplicateTimestampsDoNotDivideByZero() {
        List<TrackPoint> pts = Arrays.asList(
                new TrackPoint(45.0, -122.0, 0, T0),
                new TrackPoint(45.5, -122.5, 0, T0),
                new TrackPoint(46.0, -123.0, 0, T0 + 10_000));
        ReplayTrack track = ReplayTrack.of(pts);
        TrackPoint p = track.positionAt(T0);
        assertEquals(T0, p.timeMs);
        TrackPoint mid = track.positionAt(T0 + 5_000);
        assertEquals(45.75, mid.latitude, 1e-9);
    }
}
