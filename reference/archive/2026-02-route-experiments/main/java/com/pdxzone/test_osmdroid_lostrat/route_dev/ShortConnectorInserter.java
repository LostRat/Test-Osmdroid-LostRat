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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Inserts short connector ways between segments to fill gaps.
 * Handles short OSM ways that were missed by initial way identification
 * because they were too short to accumulate enough GPS fixes.
 */
public final class ShortConnectorInserter {

    /** Minimum gap distance to consider for connector insertion (meters). */
    private static final double MIN_GAP_METERS = 5.0;
    
    /** Maximum gap distance to consider for connector insertion (meters). */
    private static final double MAX_GAP_METERS = 100.0;
    
    /** Length margin factor for sanity checking connector length. */
    private static final double LENGTH_MARGIN = 1.5;
    
    /** Coordinate matching precision (same as IntersectionFinder). */
    private static final String NODE_KEY_FORMAT = "%.7f,%.7f,%.1f";

    /** Proximity threshold for matching segment endpoints to intersections (meters).
     *  After auto-flip and intersection extension, endpoints should be AT intersection
     *  coordinates, but GPS offsets may cause slight mismatches. */
    private static final double INTERSECTION_MATCH_METERS = 15.0;

    /**
     * Inserts short connector ways between segments where gaps exist.
     *
     * @param segments      ordered list of segments
     * @param intersections set of intersection nodes
     * @param allRoutes     all available OSM way routes
     * @return list of segments with connectors inserted
     */
    public List<WaySegment> insertConnectors(
            List<WaySegment> segments,
            Set<IntersectionNode> intersections,
            Map<Long, GpxTestHarness.OsmWayRoute> allRoutes) {

        if (segments == null || segments.size() < 2) {
            return segments != null ? new ArrayList<>(segments) : new ArrayList<>();
        }
        if (intersections == null || allRoutes == null) {
            return new ArrayList<>(segments);
        }

        // Build set of way IDs already in segments
        Set<Long> usedWayIds = new HashSet<>();
        for (WaySegment seg : segments) {
            usedWayIds.add(seg.wayId);
        }

        List<WaySegment> result = new ArrayList<>();
        
        for (int i = 0; i < segments.size(); i++) {
            result.add(segments.get(i));
            
            // Check for connector between this segment and next
            if (i < segments.size() - 1) {
                WaySegment segA = segments.get(i);
                WaySegment segB = segments.get(i + 1);
                
                ConnectorCandidate connector = findConnector(
                        segA, segB, intersections, allRoutes, usedWayIds);
                
                if (connector != null) {
                    // Insert connector segment
                    WaySegment connectorSeg = new WaySegment(
                            connector.wayId,
                            connector.startVertexIndex,
                            connector.endVertexIndex,
                            connector.vertices);
                    result.add(connectorSeg);
                    usedWayIds.add(connector.wayId);
                }
            }
        }
        
        return result;
    }

    /**
     * Finds a connector way between two segments.
     * Returns null if no suitable connector exists.
     */
    private ConnectorCandidate findConnector(
            WaySegment segA,
            WaySegment segB,
            Set<IntersectionNode> intersections,
            Map<Long, GpxTestHarness.OsmWayRoute> allRoutes,
            Set<Long> usedWayIds) {

        // Get endpoints
        double[] aEnd = segA.getLastPoint();
        double[] bStart = segB.getFirstPoint();
        
        if (aEnd == null || bStart == null) {
            return null;
        }

        // Calculate gap
        LatLon aEndLatLon = new LatLon(aEnd[0], aEnd[1]);
        LatLon bStartLatLon = new LatLon(bStart[0], bStart[1]);
        double gap = GeoMath.distanceMeters(aEndLatLon, bStartLatLon);

        // Check if gap is in valid range
        if (gap < MIN_GAP_METERS || gap > MAX_GAP_METERS) {
            return null;
        }

        // Find intersections at endpoints
        IntersectionNode aEndIntersection = findIntersectionAt(aEnd, intersections);
        IntersectionNode bStartIntersection = findIntersectionAt(bStart, intersections);

        if (aEndIntersection == null || bStartIntersection == null) {
            return null;
        }

        // Find ways that connect these intersections
        List<ConnectorCandidate> candidates = new ArrayList<>();

        for (Map.Entry<Long, GpxTestHarness.OsmWayRoute> entry : allRoutes.entrySet()) {
            long wayId = entry.getKey();
            GpxTestHarness.OsmWayRoute route = entry.getValue();

            // Skip if already used in segments
            if (usedWayIds.contains(wayId)) {
                continue;
            }

            // Check if way connects the two intersections
            ConnectorCandidate candidate = checkIfConnects(
                    wayId, route, aEndIntersection, bStartIntersection, gap);

            if (candidate != null) {
                candidates.add(candidate);
            }
        }

        // Return best candidate (shortest)
        if (candidates.isEmpty()) {
            return null;
        }

        candidates.sort((a, b) -> Double.compare(a.length, b.length));
        return candidates.get(0);
    }

    /**
     * Checks if a way connects two intersections.
     * Returns a ConnectorCandidate if it does, null otherwise.
     */
    private ConnectorCandidate checkIfConnects(
            long wayId,
            GpxTestHarness.OsmWayRoute route,
            IntersectionNode int1,
            IntersectionNode int2,
            double maxLength) {

        if (route == null || route.points == null || route.points.size() < 2) {
            return null;
        }

        // Find vertices that match intersections
        Integer vi1 = findVertexAtIntersection(route, int1);
        Integer vi2 = findVertexAtIntersection(route, int2);

        if (vi1 == null || vi2 == null) {
            return null;
        }

        // Calculate way length between these vertices
        double length = calculateLength(route.points, vi1, vi2);

        // Sanity check: length should be close to gap distance
        if (length > maxLength * LENGTH_MARGIN) {
            return null;
        }

        // Extract vertices
        List<double[]> vertices = extractVertices(route.points, vi1, vi2);

        return new ConnectorCandidate(wayId, vi1, vi2, length, vertices);
    }

    /**
     * Finds the nearest intersection node to the given point within proximity threshold.
     * Uses distance-based matching instead of exact coordinate matching, since segment
     * endpoints may not be at exact intersection coordinates after auto-flip/extension.
     */
    private IntersectionNode findIntersectionAt(double[] point, Set<IntersectionNode> intersections) {
        LatLon pointLatLon = new LatLon(point[0], point[1]);
        IntersectionNode nearest = null;
        double nearestDist = INTERSECTION_MATCH_METERS + 1;
        
        for (IntersectionNode node : intersections) {
            LatLon nodeLatLon = new LatLon(node.getLat(), node.getLon());
            double dist = GeoMath.distanceMeters(pointLatLon, nodeLatLon);
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = node;
            }
        }
        return nearest;
    }

    /**
     * Finds the vertex index in a route that matches an intersection node.
     */
    private Integer findVertexAtIntersection(GpxTestHarness.OsmWayRoute route, IntersectionNode intersection) {
        for (IntersectionNode.WayVertex wv : intersection.getWayVertices()) {
            if (wv.wayId == route.osmId) {
                return wv.vertexIndex;
            }
        }
        return null;
    }

    /**
     * Calculates the length of a way between two vertex indices.
     */
    private double calculateLength(List<GeoPoint> points, int vi1, int vi2) {
        int lo = Math.min(vi1, vi2);
        int hi = Math.max(vi1, vi2);
        
        double length = 0.0;
        for (int i = lo; i < hi && i < points.size() - 1; i++) {
            GeoPoint a = points.get(i);
            GeoPoint b = points.get(i + 1);
            length += GeoMath.distanceMeters(
                    new LatLon(a.getLatitude(), a.getLongitude()),
                    new LatLon(b.getLatitude(), b.getLongitude()));
        }
        return length;
    }

    /**
     * Extracts vertices from way points between start and end indices (inclusive).
     */
    private List<double[]> extractVertices(List<GeoPoint> points, int startIndex, int endIndex) {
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

    /**
     * Creates a node key for coordinate matching.
     */
    private static String nodeKey(double lat, double lon, double ele) {
        return String.format(Locale.US, NODE_KEY_FORMAT, lat, lon, ele);
    }

    /**
     * Represents a candidate connector way.
     */
    private static class ConnectorCandidate {
        final long wayId;
        final int startVertexIndex;
        final int endVertexIndex;
        final double length;
        final List<double[]> vertices;

        ConnectorCandidate(long wayId, int startVertexIndex, int endVertexIndex,
                          double length, List<double[]> vertices) {
            this.wayId = wayId;
            this.startVertexIndex = startVertexIndex;
            this.endVertexIndex = endVertexIndex;
            this.length = length;
            this.vertices = vertices;
        }
    }
}
