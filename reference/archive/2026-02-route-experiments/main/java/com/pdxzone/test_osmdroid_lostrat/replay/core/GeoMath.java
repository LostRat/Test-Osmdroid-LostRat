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
package com.pdxzone.test_osmdroid_lostrat.replay.core;

import java.util.List;

/**
 * Static geometry utility methods for geographic calculations.
 * <p>
 * Pure Java — no Android-specific imports. All distance calculations use the
 * Haversine formula with Earth radius of 6,371,000 meters.
 */
public final class GeoMath {

    /** Mean Earth radius in meters. */
    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    private GeoMath() {
        // Utility class — no instantiation
    }

    /**
     * Haversine distance in meters between two points.
     *
     * @param a first point
     * @param b second point
     * @return distance in meters (always >= 0)
     */
    public static double distanceMeters(LatLon a, LatLon b) {
        double lat1 = Math.toRadians(a.lat);
        double lat2 = Math.toRadians(b.lat);
        double dLat = Math.toRadians(b.lat - a.lat);
        double dLon = Math.toRadians(b.lon - a.lon);

        double sinHalfDLat = Math.sin(dLat / 2.0);
        double sinHalfDLon = Math.sin(dLon / 2.0);

        double h = sinHalfDLat * sinHalfDLat
                + Math.cos(lat1) * Math.cos(lat2) * sinHalfDLon * sinHalfDLon;

        return 2.0 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(h));
    }

    /**
     * Minimum distance in meters from point {@code p} to the line segment
     * defined by endpoints {@code a} and {@code b}.
     * <p>
     * Projects {@code p} onto the infinite line through {@code a}–{@code b},
     * then clamps the projection parameter to [0, 1] so the closest point
     * is always on the segment (or at an endpoint).
     *
     * @param p the query point
     * @param a segment start
     * @param b segment end
     * @return minimum distance in meters from p to segment (a, b)
     */
    public static double pointToSegmentDistance(LatLon p, LatLon a, LatLon b) {
        // Degenerate segment (a == b): just return point-to-point distance
        if (a.equals(b)) {
            return distanceMeters(p, a);
        }

        // Work in a local Cartesian approximation (meters) centred on a.
        // This is accurate enough for short segments typical in trail data.
        double cosLat = Math.cos(Math.toRadians(a.lat));

        double ax = 0.0;
        double ay = 0.0;
        double bx = Math.toRadians(b.lon - a.lon) * cosLat * EARTH_RADIUS_METERS;
        double by = Math.toRadians(b.lat - a.lat) * EARTH_RADIUS_METERS;
        double px = Math.toRadians(p.lon - a.lon) * cosLat * EARTH_RADIUS_METERS;
        double py = Math.toRadians(p.lat - a.lat) * EARTH_RADIUS_METERS;

        double dx = bx - ax;
        double dy = by - ay;
        double lenSq = dx * dx + dy * dy;

        // Parameter t of the projection of p onto line a–b, clamped to [0, 1]
        double t = ((px - ax) * dx + (py - ay) * dy) / lenSq;
        t = Math.max(0.0, Math.min(1.0, t));

        // Closest point on segment in local coords
        double closestX = ax + t * dx;
        double closestY = ay + t * dy;

        // Convert back to LatLon and use Haversine for the final distance
        double closestLat = a.lat + Math.toDegrees(closestY / EARTH_RADIUS_METERS);
        double closestLon = a.lon + Math.toDegrees(closestX / (cosLat * EARTH_RADIUS_METERS));

        return distanceMeters(p, new LatLon(closestLat, closestLon));
    }

    /**
     * Compute the bounding-box center from a list of {@link LatLon} points.
     * <p>
     * The center is the average of the minimum and maximum latitude and
     * longitude — i.e. the center of the axis-aligned bounding box, not the
     * centroid of the point set.
     *
     * @param points non-empty list of points
     * @return center of the bounding box
     * @throws IllegalArgumentException if the list is null or empty
     */
    public static LatLon computeCenter(List<LatLon> points) {
        if (points == null || points.isEmpty()) {
            throw new IllegalArgumentException("points list must not be null or empty");
        }

        double minLat = Double.MAX_VALUE;
        double maxLat = -Double.MAX_VALUE;
        double minLon = Double.MAX_VALUE;
        double maxLon = -Double.MAX_VALUE;

        for (LatLon pt : points) {
            if (pt.lat < minLat) minLat = pt.lat;
            if (pt.lat > maxLat) maxLat = pt.lat;
            if (pt.lon < minLon) minLon = pt.lon;
            if (pt.lon > maxLon) maxLon = pt.lon;
        }

        return new LatLon((minLat + maxLat) / 2.0, (minLon + maxLon) / 2.0);
    }
}
