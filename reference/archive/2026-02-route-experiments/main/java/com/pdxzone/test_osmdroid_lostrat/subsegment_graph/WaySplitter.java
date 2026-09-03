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
package com.pdxzone.test_osmdroid_lostrat.subsegment_graph;

import com.pdxzone.test_osmdroid_lostrat.replay.GpxTestHarness;
import com.pdxzone.test_osmdroid_lostrat.replay.core.GeoMath;
import com.pdxzone.test_osmdroid_lostrat.replay.core.LatLon;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Splits every OSM way at every intersection. Produces a {@link SubsegmentGraph}
 * of {@link TerminusNode}s and {@link SplitSegment}s with no interior intersections.
 */
public final class WaySplitter {

    /** Node key format: ~1cm lat/lon precision (no elevation to avoid missing matches). */
    private static final String NODE_KEY_FORMAT = "%.7f,%.7f";

    /**
     * Builds the subsegment graph from all given routes.
     *
     * @param routesByWayId map of OSM way ID to route geometry and metadata
     * @return graph of split segments and terminus nodes
     */
    public static SubsegmentGraph split(Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId) {
        if (routesByWayId == null || routesByWayId.isEmpty()) {
            return new SubsegmentGraph(new HashMap<>(), new ArrayList<>(), new HashMap<>());
        }

        // 1. Build location key -> list of (wayId, vertexIndex), and collect endpoint keys
        Map<String, List<WayVertex>> keyToVertices = new HashMap<>();
        Set<String> endpointKeys = new HashSet<>();
        for (Map.Entry<Long, GpxTestHarness.OsmWayRoute> entry : routesByWayId.entrySet()) {
            GpxTestHarness.OsmWayRoute route = entry.getValue();
            if (route == null || route.points == null) continue;
            long wayId = entry.getKey();
            List<GeoPoint> points = route.points;
            for (int vi = 0; vi < points.size(); vi++) {
                GeoPoint gp = points.get(vi);
                String key = nodeKey(gp.getLatitude(), gp.getLongitude());
                keyToVertices.computeIfAbsent(key, k -> new ArrayList<>()).add(new WayVertex(wayId, vi));
            }
            if (points.size() >= 2) {
                endpointKeys.add(nodeKey(points.get(0).getLatitude(), points.get(0).getLongitude()));
                endpointKeys.add(nodeKey(points.get(points.size() - 1).getLatitude(),
                                         points.get(points.size() - 1).getLongitude()));
            }
        }

        // 2. Keys that are intersections (2+ distinct ways)
        Set<String> intersectionKeys = new HashSet<>();
        for (Map.Entry<String, List<WayVertex>> e : keyToVertices.entrySet()) {
            long distinctWays = e.getValue().stream().mapToLong(v -> v.wayId).distinct().count();
            if (distinctWays >= 2) {
                intersectionKeys.add(e.getKey());
            }
        }

        // 3. Assign TerminusNode only for intersection or endpoint keys
        Map<String, TerminusNode> keyToNode = new HashMap<>();
        int nextId = 0;
        for (String key : keyToVertices.keySet()) {
            if (!intersectionKeys.contains(key) && !endpointKeys.contains(key)) continue;
            double[] latLon = parseNodeKey(key);
            boolean isIntersection = intersectionKeys.contains(key);
            keyToNode.put(key, new TerminusNode(nextId++, latLon[0], latLon[1], isIntersection));
        }

        Map<Integer, TerminusNode> nodesById = new HashMap<>();
        for (TerminusNode n : keyToNode.values()) {
            nodesById.put(n.id, n);
        }
        Map<String, TerminusNode> keyToNodeCopy = new HashMap<>(keyToNode);

        // 4. For each way, collect split indices and create segments
        List<SplitSegment> allSegments = new ArrayList<>();
        for (Map.Entry<Long, GpxTestHarness.OsmWayRoute> entry : routesByWayId.entrySet()) {
            long wayId = entry.getKey();
            GpxTestHarness.OsmWayRoute route = entry.getValue();
            if (route == null || route.points == null || route.points.size() < 2) continue;

            List<GeoPoint> points = route.points;
            List<Double> elevations = route.elevations;

            TreeSet<Integer> splitIndices = new TreeSet<>();
            splitIndices.add(0);
            splitIndices.add(points.size() - 1);
            for (int vi = 0; vi < points.size(); vi++) {
                String key = nodeKey(points.get(vi).getLatitude(), points.get(vi).getLongitude());
                if (intersectionKeys.contains(key)) {
                    splitIndices.add(vi);
                }
            }

            List<Integer> sorted = new ArrayList<>(splitIndices);
            int segmentCount = sorted.size() - 1;
            for (int i = 0; i < segmentCount; i++) {
                int startIdx = sorted.get(i);
                int endIdx = sorted.get(i + 1);
                List<GeoPoint> segmentPoints = new ArrayList<>();
                List<Double> segmentElevations = new ArrayList<>();
                for (int j = startIdx; j <= endIdx; j++) {
                    segmentPoints.add(points.get(j));
                    if (elevations != null && j < elevations.size()) {
                        segmentElevations.add(elevations.get(j));
                    }
                }
                if (segmentPoints.size() < 2) continue;

                double lengthMeters = 0;
                for (int j = 0; j < segmentPoints.size() - 1; j++) {
                    GeoPoint a = segmentPoints.get(j);
                    GeoPoint b = segmentPoints.get(j + 1);
                    lengthMeters += GeoMath.distanceMeters(
                            new LatLon(a.getLatitude(), a.getLongitude()),
                            new LatLon(b.getLatitude(), b.getLongitude()));
                }

                String startKey = nodeKey(segmentPoints.get(0).getLatitude(), segmentPoints.get(0).getLongitude());
                String endKey = nodeKey(segmentPoints.get(segmentPoints.size() - 1).getLatitude(), segmentPoints.get(segmentPoints.size() - 1).getLongitude());
                TerminusNode startNode = keyToNode.get(startKey);
                TerminusNode endNode = keyToNode.get(endKey);
                if (startNode == null || endNode == null) continue;

                SplitSegment seg = new SplitSegment(
                        wayId,
                        route.name,
                        route.highwayType,
                        startNode,
                        endNode,
                        segmentPoints,
                        segmentElevations.isEmpty() ? null : segmentElevations,
                        lengthMeters,
                        i,
                        segmentCount,
                        startIdx,
                        endIdx);
                allSegments.add(seg);
            }
        }

        // 5. Adjacency
        Map<Integer, List<SplitSegment>> adjacency = new HashMap<>();
        for (SplitSegment seg : allSegments) {
            adjacency.computeIfAbsent(seg.startNode.id, k -> new ArrayList<>()).add(seg);
            adjacency.computeIfAbsent(seg.endNode.id, k -> new ArrayList<>()).add(seg);
        }

        return new SubsegmentGraph(nodesById, allSegments, adjacency, keyToNodeCopy);
    }

    private static String nodeKey(double lat, double lon) {
        return String.format(Locale.US, NODE_KEY_FORMAT, lat, lon);
    }

    private static double[] parseNodeKey(String key) {
        String[] parts = key.split(",");
        if (parts.length < 2) return new double[]{0, 0};
        return new double[]{Double.parseDouble(parts[0]), Double.parseDouble(parts[1])};
    }

    private static final class WayVertex {
        final long wayId;
        final int vertexIndex;

        WayVertex(long wayId, int vertexIndex) {
            this.wayId = wayId;
            this.vertexIndex = vertexIndex;
        }
    }
}
