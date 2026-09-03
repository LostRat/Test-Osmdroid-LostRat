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
 */
package com.pdxzone.test_osmdroid_lostrat.route_dev;

import android.location.Location;

import com.pdxzone.test_osmdroid_lostrat.replay.GpxTestHarness;
import com.pdxzone.test_osmdroid_lostrat.replay.core.GeoMath;
import com.pdxzone.test_osmdroid_lostrat.replay.core.LatLon;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Identifies OSM ways that were likely walked by snapping track points to route
 * geometries and requiring a minimum traversed length (e.g. 50–100 m).
 */
public final class WayTraversalIdentifier {

    /**
     * Result of snapping a single track point to a way: way id and position along way in meters.
     */
    private static final class Snap {
        final long osmId;
        final double positionAlongWayMeters;

        Snap(long osmId, double positionAlongWayMeters) {
            this.osmId = osmId;
            this.positionAlongWayMeters = positionAlongWayMeters;
        }
    }

    /** Converts position along polyline (meters from start) to vertex index (segment start). */
    private static int positionToVertexIndex(double positionMeters, List<LatLon> polyline) {
        if (polyline == null || polyline.isEmpty()) return 0;
        if (positionMeters <= 0) return 0;
        double cumulative = 0;
        for (int i = 0; i < polyline.size() - 1; i++) {
            double segLen = GeoMath.distanceMeters(polyline.get(i), polyline.get(i + 1));
            if (positionMeters <= cumulative + segLen) return i;
            cumulative += segLen;
        }
        return polyline.size() - 1;
    }

    /**
     * Identifies which routes (OSM ways) were traversed for at least the given minimum length.
     *
     * @param trackPoints   ordered list of track points (e.g. from GpxTestHarness)
     * @param routes        list of OSM way routes (rte from GPX)
     * @param snapMeters    max distance in meters to consider a track point "on" a way
     * @param minTraversalMeters minimum total traversed length in meters to include a way
     * @return list of walked ways, ordered by first track point index
     */
    public List<WalkedWay> identifyWalkedWays(
            List<Location> trackPoints,
            List<GpxTestHarness.OsmWayRoute> routes,
            double snapMeters,
            double minTraversalMeters) {

        if (trackPoints == null || trackPoints.isEmpty() || routes == null || routes.isEmpty()) {
            return new ArrayList<>();
        }

        // Build route lookup by osmId and convert to LatLon polylines
        Map<Long, List<LatLon>> wayPoints = new HashMap<>();
        for (GpxTestHarness.OsmWayRoute r : routes) {
            if (r.points == null || r.points.size() < 2) continue;
            List<LatLon> pts = new ArrayList<>();
            for (GeoPoint gp : r.points) {
                pts.add(new LatLon(gp.getLatitude(), gp.getLongitude()));
            }
            wayPoints.put(r.osmId, pts);
        }

        // For each track point, find best snap among all ways
        List<Snap> snaps = new ArrayList<>(trackPoints.size());
        for (Location loc : trackPoints) {
            Snap best = snapToBestWay(loc.getLatitude(), loc.getLongitude(), wayPoints, snapMeters);
            snaps.add(best);
        }

        // Build contiguous runs; one WalkedWay per run
        List<WalkedWay> result = new ArrayList<>();
        int i = 0;
        while (i < snaps.size()) {
            Snap s = snaps.get(i);
            if (s == null) {
                i++;
                continue;
            }
            int runStart = i;
            double posStart = s.positionAlongWayMeters;
            double posEnd = posStart;
            while (i < snaps.size() && snaps.get(i) != null && snaps.get(i).osmId == s.osmId) {
                posEnd = snaps.get(i).positionAlongWayMeters;
                i++;
            }
            int runEnd = i - 1;
            double runLength = Math.abs(posEnd - posStart);
            if (runLength < minTraversalMeters) continue;

            List<LatLon> polyline = wayPoints.get(s.osmId);
            // Preserve actual traversal direction: if posEnd < posStart, we went backwards
            int startVi = polyline != null ? positionToVertexIndex(posStart, polyline) : -1;
            int endVi = polyline != null ? positionToVertexIndex(posEnd, polyline) : -1;

            result.add(new WalkedWay(s.osmId, runLength, runStart, runEnd, startVi, endVi));
        }

        result.sort((a, b) -> Integer.compare(a.firstTrkptIndex, b.firstTrkptIndex));
        return result;
    }

    /**
     * Snap a point to the best way (closest within snapMeters). Returns null if none within range.
     */
    private Snap snapToBestWay(double lat, double lon, Map<Long, List<LatLon>> wayPoints, double snapMeters) {
        LatLon p = new LatLon(lat, lon);
        Long bestWay = null;
        double bestDist = snapMeters + 1;
        double bestPosition = 0;

        for (Map.Entry<Long, List<LatLon>> e : wayPoints.entrySet()) {
            double[] distAndPos = distanceAndPositionAlongWay(p, e.getValue());
            if (distAndPos[0] < bestDist) {
                bestDist = distAndPos[0];
                bestWay = e.getKey();
                bestPosition = distAndPos[1];
            }
        }

        if (bestWay == null) return null;
        return new Snap(bestWay, bestPosition);
    }

    /**
     * Returns [ distance in meters to polyline, position along way in meters from start ].
     * Position is the projected distance along the polyline to the closest point.
     */
    private double[] distanceAndPositionAlongWay(LatLon p, List<LatLon> polyline) {
        if (polyline == null || polyline.size() < 2) {
            return new double[]{Double.MAX_VALUE, 0};
        }
        double bestDist = Double.MAX_VALUE;
        double bestPosition = 0;
        double cumulative = 0;
        for (int i = 0; i < polyline.size() - 1; i++) {
            LatLon a = polyline.get(i);
            LatLon b = polyline.get(i + 1);
            double d = GeoMath.pointToSegmentDistance(p, a, b);
            double segLen = GeoMath.distanceMeters(a, b);
            if (d < bestDist) {
                bestDist = d;
                // Project p onto segment a-b to get fractional position
                double t = projectOntoSegment(p, a, b);
                bestPosition = cumulative + t * segLen;
            }
            cumulative += segLen;
        }
        return new double[]{bestDist, bestPosition};
    }

    /**
     * Returns the projection parameter t in [0,1] of point p onto segment a-b.
     * t=0 means closest to a, t=1 means closest to b.
     */
    private static double projectOntoSegment(LatLon p, LatLon a, LatLon b) {
        // Use a local Cartesian approximation
        double cosLat = Math.cos(Math.toRadians(a.lat));
        double ax = 0.0;
        double ay = 0.0;
        double bx = (b.lon - a.lon) * cosLat;
        double by = (b.lat - a.lat);
        double px = (p.lon - a.lon) * cosLat;
        double py = (p.lat - a.lat);
        double dx = bx - ax;
        double dy = by - ay;
        double lenSq = dx * dx + dy * dy;
        if (lenSq == 0) return 0.0;
        double t = ((px - ax) * dx + (py - ay) * dy) / lenSq;
        return Math.max(0.0, Math.min(1.0, t));
    }

}
