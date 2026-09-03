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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Splits walked ways at intersection points and produces ordered way segments.
 */
public final class SegmentExtractor {

    /**
     * Extracts segments in track traversal order. Each walked way is optionally
     * split at intersection vertices within its vertex range.
     * Correctly handles backward traversals (startVertexIndex > endVertexIndex).
     *
     * @param walkedWays    ordered list of runs (Step 1)
     * @param intersections intersection nodes (Step 2)
     * @param routesByWayId route geometry by way id
     * @return list of segments in traversal order
     */
    public List<WaySegment> extractSegments(
            List<WalkedWay> walkedWays,
            Set<IntersectionNode> intersections,
            Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId) {

        if (walkedWays == null || routesByWayId == null) {
            return new ArrayList<>();
        }

        Map<Long, Set<Integer>> wayToIntersectionIndices = buildIntersectionIndicesByWay(intersections);

        List<WaySegment> result = new ArrayList<>();
        for (WalkedWay run : walkedWays) {
            GpxTestHarness.OsmWayRoute route = routesByWayId.get(run.osmId);
            if (route == null || route.points == null || route.points.size() < 2) continue;

            int runStart = run.startVertexIndex >= 0 ? run.startVertexIndex : 0;
            int runEnd = run.endVertexIndex >= 0 ? run.endVertexIndex : route.points.size() - 1;
            boolean backward = runStart > runEnd;

            // Collect split indices between runStart and runEnd (exclusive of endpoints)
            int lo = Math.min(runStart, runEnd);
            int hi = Math.max(runStart, runEnd);

            List<Integer> splits = new ArrayList<>();
            splits.add(runStart);

            Set<Integer> interIndices = wayToIntersectionIndices.get(run.osmId);
            if (interIndices != null) {
                List<Integer> interior = new ArrayList<>();
                for (int vi : interIndices) {
                    if (vi > lo && vi < hi) {
                        interior.add(vi);
                    }
                }
                // Sort interior indices in traversal order
                if (backward) {
                    interior.sort(Collections.reverseOrder());
                } else {
                    Collections.sort(interior);
                }
                splits.addAll(interior);
            }

            splits.add(runEnd);

            // Build segments between consecutive split points in traversal order
            for (int k = 0; k < splits.size() - 1; k++) {
                int a = splits.get(k);
                int b = splits.get(k + 1);
                List<double[]> vertices = extractVertices(route.points, a, b);
                if (vertices.size() >= 2) {
                    result.add(new WaySegment(run.osmId, a, b, vertices));
                }
            }
        }

        return result;
    }

    private static Map<Long, Set<Integer>> buildIntersectionIndicesByWay(Set<IntersectionNode> intersections) {
        Map<Long, Set<Integer>> map = new HashMap<>();
        if (intersections == null) return map;
        for (IntersectionNode node : intersections) {
            for (IntersectionNode.WayVertex wv : node.getWayVertices()) {
                map.computeIfAbsent(wv.wayId, k -> new TreeSet<>()).add(wv.vertexIndex);
            }
        }
        return map;
    }

    private static List<double[]> extractVertices(List<GeoPoint> points, int startIndex, int endIndex) {
        List<double[]> out = new ArrayList<>();
        int lo = Math.min(startIndex, endIndex);
        int hi = Math.max(startIndex, endIndex);
        for (int i = lo; i <= hi && i < points.size(); i++) {
            GeoPoint gp = points.get(i);
            out.add(new double[]{gp.getLatitude(), gp.getLongitude()});
        }
        if (startIndex > endIndex) {
            Collections.reverse(out);
        }
        return out;
    }
}
