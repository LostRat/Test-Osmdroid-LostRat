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

import com.pdxzone.test_osmdroid_lostrat.replay.GpxTestHarness;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Finds nodes shared by two or more walked OSM ways using exact lat/lon/ele matching.
 */
public final class IntersectionFinder {

    /** Format for node key: ~1cm lat/lon, 0.1m ele. */
    private static final String NODE_KEY_FORMAT = "%.7f,%.7f,%.1f";

    /**
     * Finds all intersection nodes among the given walked ways.
     * Also indexes ALL routes (including non-walked ways) so that short connector
     * ways that share terminus nodes with walked ways are discoverable.
     *
     * @param walkedWays list of ways identified as walked (Step 1)
     * @param routesByWayId map from OSM way id to route geometry (from GPX rte)
     * @return set of nodes that appear in two or more ways
     */
    public Set<IntersectionNode> findIntersections(
            List<WalkedWay> walkedWays,
            Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId) {

        if (walkedWays == null || routesByWayId == null) {
            return new HashSet<>();
        }

        // Build set of walked way IDs for quick lookup
        Set<Long> walkedWayIds = new HashSet<>();
        for (WalkedWay w : walkedWays) {
            walkedWayIds.add(w.osmId);
        }

        // key = node key (lat,lon,ele), value = list of (wayId, vertexIndex)
        Map<String, List<IntersectionNode.WayVertex>> keyToVertices = new HashMap<>();

        // Index ALL routes (walked and non-walked) so connector ways are discoverable
        for (Map.Entry<Long, GpxTestHarness.OsmWayRoute> entry : routesByWayId.entrySet()) {
            GpxTestHarness.OsmWayRoute route = entry.getValue();
            if (route == null || route.points == null) continue;

            List<GeoPoint> points = route.points;
            List<Double> elevations = route.elevations != null ? route.elevations : new ArrayList<>();

            for (int vi = 0; vi < points.size(); vi++) {
                GeoPoint gp = points.get(vi);
                double ele = (vi < elevations.size()) ? elevations.get(vi) : 0.0;
                String key = nodeKey(gp.getLatitude(), gp.getLongitude(), ele);
                keyToVertices
                        .computeIfAbsent(key, k -> new ArrayList<>())
                        .add(new IntersectionNode.WayVertex(route.osmId, vi));
            }
        }

        // Keep only nodes shared by at least two distinct ways,
        // where at least one of those ways is a walked way
        Set<IntersectionNode> result = new HashSet<>();
        for (Map.Entry<String, List<IntersectionNode.WayVertex>> e : keyToVertices.entrySet()) {
            List<IntersectionNode.WayVertex> list = e.getValue();
            if (list.size() < 2) continue;
            // Check that at least two distinct ways share this node
            long distinctWays = list.stream().mapToLong(v -> v.wayId).distinct().count();
            if (distinctWays < 2) continue;
            // At least one must be a walked way (avoid indexing intersections
            // between two non-walked ways that are irrelevant to our route)
            boolean hasWalkedWay = list.stream().anyMatch(v -> walkedWayIds.contains(v.wayId));
            if (!hasWalkedWay) continue;
            double[] latLonEle = parseNodeKey(e.getKey());
            result.add(new IntersectionNode(latLonEle[0], latLonEle[1], latLonEle[2], list));
        }

        return result;
    }

    private static String nodeKey(double lat, double lon, double ele) {
        return String.format(Locale.US, NODE_KEY_FORMAT, lat, lon, ele);
    }

    private static double[] parseNodeKey(String key) {
        String[] parts = key.split(",");
        if (parts.length != 3) return new double[]{0, 0, 0};
        return new double[]{
                Double.parseDouble(parts[0]),
                Double.parseDouble(parts[1]),
                Double.parseDouble(parts[2])
        };
    }
}
