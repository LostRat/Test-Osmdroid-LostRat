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

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * An immutable, time-sorted GPS track that can answer "where was the hiker at time t?".
 * <p>
 * Pure Java: no Android or osmdroid types. Build one with {@link #of(List)} or
 * {@link GpxTrackReader#read(java.io.InputStream)}.
 */
public final class ReplayTrack {

    private final List<TrackPoint> points;
    private final double minLatitude;
    private final double maxLatitude;
    private final double minLongitude;
    private final double maxLongitude;

    private ReplayTrack(List<TrackPoint> sortedPoints) {
        this.points = Collections.unmodifiableList(sortedPoints);
        double minLat = Double.POSITIVE_INFINITY, maxLat = Double.NEGATIVE_INFINITY;
        double minLon = Double.POSITIVE_INFINITY, maxLon = Double.NEGATIVE_INFINITY;
        for (TrackPoint p : sortedPoints) {
            minLat = Math.min(minLat, p.latitude);
            maxLat = Math.max(maxLat, p.latitude);
            minLon = Math.min(minLon, p.longitude);
            maxLon = Math.max(maxLon, p.longitude);
        }
        this.minLatitude = minLat;
        this.maxLatitude = maxLat;
        this.minLongitude = minLon;
        this.maxLongitude = maxLon;
    }

    /**
     * Creates a track from fixes in any order. The list is copied and sorted by time.
     *
     * @throws IllegalArgumentException if {@code points} is null or empty
     */
    public static ReplayTrack of(List<TrackPoint> points) {
        if (points == null || points.isEmpty()) {
            throw new IllegalArgumentException("A replay track needs at least one point");
        }
        List<TrackPoint> sorted = new ArrayList<>(points);
        Collections.sort(sorted, new Comparator<TrackPoint>() {
            @Override
            public int compare(TrackPoint a, TrackPoint b) {
                return Long.compare(a.timeMs, b.timeMs);
            }
        });
        return new ReplayTrack(sorted);
    }

    public int size() {
        return points.size();
    }

    public TrackPoint get(int index) {
        return points.get(index);
    }

    /** Time-ordered, unmodifiable view of the fixes. */
    public List<TrackPoint> getPoints() {
        return points;
    }

    public long getStartTimeMs() {
        return points.get(0).timeMs;
    }

    public long getEndTimeMs() {
        return points.get(points.size() - 1).timeMs;
    }

    public long getDurationMs() {
        return getEndTimeMs() - getStartTimeMs();
    }

    public double getMinLatitude() {
        return minLatitude;
    }

    public double getMaxLatitude() {
        return maxLatitude;
    }

    public double getMinLongitude() {
        return minLongitude;
    }

    public double getMaxLongitude() {
        return maxLongitude;
    }

    /** Clamps an absolute time into {@code [start, end]}. */
    public long clampTime(long timeMs) {
        return Math.max(getStartTimeMs(), Math.min(getEndTimeMs(), timeMs));
    }

    /**
     * Index of the last fix whose time is {@code <= timeMs}. Returns 0 for times before the first fix,
     * so the result is always a valid index. Binary search: O(log n).
     */
    public int indexAtOrBefore(long timeMs) {
        if (timeMs <= points.get(0).timeMs) {
            return 0;
        }
        int lo = 0;
        int hi = points.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (points.get(mid).timeMs <= timeMs) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    /**
     * Interpolated position at {@code timeMs}. Times outside the track clamp to the first or last fix.
     * The returned point carries the clamped time.
     */
    public TrackPoint positionAt(long timeMs) {
        long t = clampTime(timeMs);
        int i = indexAtOrBefore(t);
        if (i >= points.size() - 1) {
            return points.get(points.size() - 1);
        }
        return TrackPoint.interpolate(points.get(i), points.get(i + 1), t);
    }
}
