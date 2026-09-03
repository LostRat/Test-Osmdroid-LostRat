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
import com.pdxzone.test_osmdroid_lostrat.replay.core.GeoMath;
import com.pdxzone.test_osmdroid_lostrat.replay.core.LatLon;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Extends segment endpoints to include nearby intersection nodes.
 * Handles GPS fix offsets (10-20m) from actual intersection locations.
 */
public final class IntersectionExtender {

    /** Distance threshold for extending segments to nearby intersections (meters).
     *  Kept tight to avoid false extensions on out-and-back routes. */
    private static final double EXTENSION_THRESHOLD_METERS = 50.0;
    
    /** Max length of a "Link Way" to consider for full gap filling (meters). */
    private static final double MAX_LINK_WAY_LENGTH = 500.0;
    
    /** Min ratio of (covered_dist / total_dist) to justify filling a large gap. */
    private static final double MIN_EVIDENCE_RATIO = 0.30;

    /**
     * Extends segments to include nearby intersection nodes within threshold distance.
     *
     * @param segments      ordered list of segments from SegmentExtractor
     * @param intersections set of intersection nodes
     * @param routesByWayId route geometry by way id
     * @return list of extended segments
     */
    public List<WaySegment> extendToIntersections(
            List<WaySegment> segments,
            Set<IntersectionNode> intersections,
            Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId) {

        if (segments == null || segments.isEmpty()) {
            return new ArrayList<>();
        }
        if (intersections == null || intersections.isEmpty()) {
            return new ArrayList<>(segments);
        }

        // Phase 1: Topological extension (snap to bracketing intersections)
        List<WaySegment> result = new ArrayList<>();
        for (WaySegment seg : segments) {
            result.add(extendSegmentTopologically(seg, intersections, routesByWayId));
        }

        return result;
    }

    /**
     * Extends a single segment to include bracketing intersection nodes.
     * If the segment is "between" two intersections on the way, it snaps to them,
     * effectively filling the gap caused by GPS drift or missing start/end points.
     */
    private WaySegment extendSegmentTopologically(
            WaySegment segment,
            Set<IntersectionNode> intersections,
            Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId) {

        GpxTestHarness.OsmWayRoute route = routesByWayId.get(segment.wayId);
        if (route == null || route.points == null || route.points.size() < 2) {
            return segment;
        }

        List<GeoPoint> wayPoints = route.points;

        // 1. Collect all valid intersection indices for this way
        TreeSet<Integer> intersectionIndices = new TreeSet<>();
        for (IntersectionNode node : intersections) {
            for (IntersectionNode.WayVertex wv : node.getWayVertices()) {
                if (wv.wayId == segment.wayId) {
                    intersectionIndices.add(wv.vertexIndex);
                }
            }
        }

        if (intersectionIndices.isEmpty()) {
            return segment;
        }

        int currentStart = segment.startVertexIndex;
        int currentEnd = segment.endVertexIndex;
        boolean backward = currentStart > currentEnd;

        int newStart = currentStart;
        int newEnd = currentEnd;

        // Identify bracketing intersections
        if (backward) {
            Integer ceiling = intersectionIndices.ceiling(currentStart); // Upstream (start)
            if (ceiling != null) newStart = ceiling;
            Integer floor = intersectionIndices.floor(currentEnd);     // Downstream (end)
            if (floor != null) newEnd = floor;
        } else {
            Integer floor = intersectionIndices.floor(currentStart);   // Upstream (start)
            if (floor != null) newStart = floor;
            Integer ceiling = intersectionIndices.ceiling(currentEnd); // Downstream (end)
            if (ceiling != null) newEnd = ceiling;
        }

        // Validate Extension Logic
        // We only apply the topological snap if evidence supports it
        if (newStart != currentStart || newEnd != currentEnd) {
            if (shouldExtend(wayPoints, currentStart, currentEnd, newStart, newEnd)) {
                List<double[]> newVertices = extractVertices(wayPoints, newStart, newEnd);
                return new WaySegment(segment.wayId, newStart, newEnd, newVertices);
            } else {
                // Fallback: Check if we are simply close enough (Proximity Check)
                // This covers the case where we rejected the *Full* link fill, but might still
                // want to snap a small 10m gap to the junction.
                int proximityStart = currentStart;
                int proximityEnd = currentEnd;
                
                // Check start gap
                double startGap = pathDistance(wayPoints, newStart, currentStart);
                if (startGap <= EXTENSION_THRESHOLD_METERS) {
                    proximityStart = newStart;
                }
                
                // Check end gap
                double endGap = pathDistance(wayPoints, currentEnd, newEnd);
                if (endGap <= EXTENSION_THRESHOLD_METERS) {
                    proximityEnd = newEnd;
                }
                
                if (proximityStart != currentStart || proximityEnd != currentEnd) {
                     List<double[]> newVertices = extractVertices(wayPoints, proximityStart, proximityEnd);
                     return new WaySegment(segment.wayId, proximityStart, proximityEnd, newVertices);
                }
            }
        }

        return segment;
    }

    /**
     * Decides whether to allow a topological extension based on evidence heuristics.
     */
    private boolean shouldExtend(List<GeoPoint> points, int currS, int currE, int newS, int newE) {
        double currentLen = pathDistance(points, currS, currE);
        double totalLen = pathDistance(points, newS, newE);
        
        // Safety: zero division
        if (totalLen < 1.0) return true; 

        double startGap = pathDistance(points, newS, currS);
        double endGap = pathDistance(points, currE, newE);

        // Rule 1: Small gaps are always okay
        if (startGap <= EXTENSION_THRESHOLD_METERS && endGap <= EXTENSION_THRESHOLD_METERS) {
            return true;
        }

        // Rule 2: Evidence Check for large gaps
        // If the way is short enough AND we covered a significant portion
        if (totalLen <= MAX_LINK_WAY_LENGTH) {
            double ratio = currentLen / totalLen;
            return ratio >= MIN_EVIDENCE_RATIO;
        }
        
        return false;
    }

    private double pathDistance(List<GeoPoint> points, int i1, int i2) {
        int start = Math.min(i1, i2);
        int end = Math.max(i1, i2);
        
        double dist = 0.0;
        for (int i = start; i < end; i++) {
             LatLon p1 = new LatLon(points.get(i).getLatitude(), points.get(i).getLongitude());
             LatLon p2 = new LatLon(points.get(i+1).getLatitude(), points.get(i+1).getLongitude());
             dist += GeoMath.distanceMeters(p1, p2);
        }
        return dist;
    }

    /**
     * Extracts vertices from way points between start and end indices (inclusive).
     * Handles backward traversal (start > end).
     */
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
