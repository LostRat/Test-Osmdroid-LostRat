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
import java.util.Set;

/**
 * Facade: converts a GPX (track + routes) into a route spec polyline and optional refined track.
 * Uses simple segment chaining (no continuity check); route line may have teleport jumps.
 */
public final class GpxToRouteSpecConverter {

    /**
     * Runs the full pipeline and returns the route spec result.
     *
     * @param harness parsed GPX (track points and rte routes)
     * @param config  snap distance, min traversal length, preservePace
     * @return polyline, segments, and optionally refined track
     */
    public RouteSpecResult convert(GpxTestHarness harness, RouteDevConfig config) {
        if (harness == null || config == null) {
            return new RouteSpecResult(null, new ArrayList<>(), new ArrayList<>(), null);
        }

        List<Location> trackPoints = harness.getTrackPoints();
        List<GpxTestHarness.OsmWayRoute> routes = harness.getRoutes();

        if (trackPoints == null) trackPoints = new ArrayList<>();
        if (routes == null) routes = new ArrayList<>();

        Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId = new HashMap<>();
        for (GpxTestHarness.OsmWayRoute r : routes) {
            routesByWayId.put(r.osmId, r);
        }

        WayTraversalIdentifier identifier = new WayTraversalIdentifier();
        List<WalkedWay> walkedWays = identifier.identifyWalkedWays(
                trackPoints, routes, config.snapMeters, config.minTraversalMeters);

        IntersectionFinder finder = new IntersectionFinder();
        Set<IntersectionNode> intersections = finder.findIntersections(walkedWays, routesByWayId);

        SegmentExtractor extractor = new SegmentExtractor();
        List<WaySegment> segments = extractor.extractSegments(walkedWays, intersections, routesByWayId);

        // Step 3.5: Extend segments to include nearby intersection nodes
        IntersectionExtender intersectionExtender = new IntersectionExtender();
        segments = intersectionExtender.extendToIntersections(segments, intersections, routesByWayId);

        // Step 3.75: Insert short connector ways between segments
        ShortConnectorInserter connectorInserter = new ShortConnectorInserter();
        segments = connectorInserter.insertConnectors(segments, intersections, routesByWayId);

        RoutePolylineBuilder polylineBuilder = new RoutePolylineBuilder();
        RoutePolylineBuilder.PolylineWithTeleports polylineResult = 
                polylineBuilder.buildPolylineWithTeleportDetection(segments);
        
        List<GeoPoint> polyline = polylineResult.polyline;
        List<RoutePolylineBuilder.TeleportJump> teleports = polylineResult.teleports;

        List<RouteSpecResult.SnappedTrackPoint> refinedTrack = null;
        if (config.preservePace && !trackPoints.isEmpty() && !polyline.isEmpty()) {
            refinedTrack = buildRefinedTrack(trackPoints, polyline);
        }

        return new RouteSpecResult(null, polyline, segments, refinedTrack, teleports);
    }

    /**
     * Runs the full pipeline with auto-flip and returns diagnostic info.
     * Use this to debug direction issues.
     *
     * @param harness parsed GPX (track points and rte routes)
     * @param config  snap distance, min traversal length, preservePace
     * @return polyline with auto-flip applied, segments, teleports, and flips
     */
    public RouteSpecResult convertWithAutoFlip(GpxTestHarness harness, RouteDevConfig config) {
        if (harness == null || config == null) {
            return new RouteSpecResult(null, new ArrayList<>(), new ArrayList<>(), null);
        }

        List<Location> trackPoints = harness.getTrackPoints();
        List<GpxTestHarness.OsmWayRoute> routes = harness.getRoutes();

        if (trackPoints == null) trackPoints = new ArrayList<>();
        if (routes == null) routes = new ArrayList<>();

        Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId = new HashMap<>();
        for (GpxTestHarness.OsmWayRoute r : routes) {
            routesByWayId.put(r.osmId, r);
        }

        WayTraversalIdentifier identifier = new WayTraversalIdentifier();
        List<WalkedWay> walkedWays = identifier.identifyWalkedWays(
                trackPoints, routes, config.snapMeters, config.minTraversalMeters);

        IntersectionFinder finder = new IntersectionFinder();
        Set<IntersectionNode> intersections = finder.findIntersections(walkedWays, routesByWayId);

        SegmentExtractor extractor = new SegmentExtractor();
        List<WaySegment> segments = extractor.extractSegments(walkedWays, intersections, routesByWayId);

        // Step 3.5: Extend segments to include nearby intersection nodes
        IntersectionExtender intersectionExtender = new IntersectionExtender();
        segments = intersectionExtender.extendToIntersections(segments, intersections, routesByWayId);

        // Step 3.75: Insert short connector ways between segments
        ShortConnectorInserter connectorInserter = new ShortConnectorInserter();
        segments = connectorInserter.insertConnectors(segments, intersections, routesByWayId);

        RoutePolylineBuilder polylineBuilder = new RoutePolylineBuilder();
        RoutePolylineBuilder.PolylineWithTeleports polylineResult =
                polylineBuilder.buildPolylineWithAutoFlip(segments);

        List<GeoPoint> polyline = polylineResult.polyline;

        List<RouteSpecResult.SnappedTrackPoint> refinedTrack = null;
        if (config.preservePace && !trackPoints.isEmpty() && !polyline.isEmpty()) {
            refinedTrack = buildRefinedTrack(trackPoints, polyline);
        }

        return new RouteSpecResult(null, polyline, segments, refinedTrack, polylineResult.teleports);
    }

    /**
     * Produces a human-readable diagnostic string showing the direction analysis
     * for each walked way and segment. Useful for debugging direction issues.
     *
     * @param harness parsed GPX
     * @param config  pipeline config
     * @return multi-line diagnostic string
     */
    public String diagnoseDirections(GpxTestHarness harness, RouteDevConfig config) {
        if (harness == null || config == null) return "null input";

        List<Location> trackPoints = harness.getTrackPoints();
        List<GpxTestHarness.OsmWayRoute> routes = harness.getRoutes();
        if (trackPoints == null || routes == null) return "no data";

        Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId = new HashMap<>();
        for (GpxTestHarness.OsmWayRoute r : routes) routesByWayId.put(r.osmId, r);

        WayTraversalIdentifier identifier = new WayTraversalIdentifier();
        List<WalkedWay> walkedWays = identifier.identifyWalkedWays(
                trackPoints, routes, config.snapMeters, config.minTraversalMeters);

        IntersectionFinder finder = new IntersectionFinder();
        Set<IntersectionNode> intersections = finder.findIntersections(walkedWays, routesByWayId);

        SegmentExtractor extractor = new SegmentExtractor();
        List<WaySegment> segments = extractor.extractSegments(walkedWays, intersections, routesByWayId);

        // Step 3.5: Extend segments to include nearby intersection nodes
        IntersectionExtender intersectionExtender = new IntersectionExtender();
        segments = intersectionExtender.extendToIntersections(segments, intersections, routesByWayId);

        // Step 3.75: Insert short connector ways between segments
        ShortConnectorInserter connectorInserter = new ShortConnectorInserter();
        segments = connectorInserter.insertConnectors(segments, intersections, routesByWayId);

        StringBuilder sb = new StringBuilder();
        sb.append("=== Direction Diagnosis ===\n");
        sb.append("Track points: ").append(trackPoints.size()).append("\n");
        sb.append("Routes: ").append(routes.size()).append("\n");
        sb.append("Walked ways: ").append(walkedWays.size()).append("\n");
        sb.append("Segments: ").append(segments.size()).append("\n\n");

        sb.append("--- Walked Ways ---\n");
        for (int i = 0; i < walkedWays.size(); i++) {
            WalkedWay w = walkedWays.get(i);
            String dir = w.startVertexIndex <= w.endVertexIndex ? "FORWARD" : "BACKWARD";
            sb.append(String.format("  [%d] way=%d  vi=%d→%d (%s)  trkpt=%d→%d  %.0fm\n",
                    i, w.osmId, w.startVertexIndex, w.endVertexIndex, dir,
                    w.firstTrkptIndex, w.lastTrkptIndex, w.totalTraversedMeters));

            // Show first/last track point for this run
            if (w.firstTrkptIndex >= 0 && w.firstTrkptIndex < trackPoints.size()) {
                Location first = trackPoints.get(w.firstTrkptIndex);
                Location last = trackPoints.get(Math.min(w.lastTrkptIndex, trackPoints.size() - 1));
                sb.append(String.format("       first trkpt: (%.6f, %.6f)\n", first.getLatitude(), first.getLongitude()));
                sb.append(String.format("       last  trkpt: (%.6f, %.6f)\n", last.getLatitude(), last.getLongitude()));
            }
        }

        sb.append("\n--- Segments ---\n");
        for (int i = 0; i < segments.size(); i++) {
            WaySegment seg = segments.get(i);
            List<double[]> v = seg.getVertices();
            String dir = seg.isReversed() ? "REVERSED" : "FORWARD";
            double[] first = v.isEmpty() ? null : v.get(0);
            double[] last = v.isEmpty() ? null : v.get(v.size() - 1);
            sb.append(String.format("  [%d] way=%d  vi=%d→%d (%s)  %d pts\n",
                    i, seg.wayId, seg.startVertexIndex, seg.endVertexIndex, dir, v.size()));
            if (first != null && last != null) {
                sb.append(String.format("       first: (%.6f, %.6f)\n", first[0], first[1]));
                sb.append(String.format("       last:  (%.6f, %.6f)\n", last[0], last[1]));
            }
        }

        // 4-way stitch analysis
        sb.append("\n--- Stitch Analysis (4-way endpoint check) ---\n");
        for (int i = 0; i < segments.size() - 1; i++) {
            WaySegment a = segments.get(i);
            WaySegment b = segments.get(i + 1);
            List<double[]> av = a.getVertices();
            List<double[]> bv = b.getVertices();
            if (av.isEmpty() || bv.isEmpty()) continue;

            double[] aFirst = av.get(0);
            double[] aLast = av.get(av.size() - 1);
            double[] bFirst = bv.get(0);
            double[] bLast = bv.get(bv.size() - 1);

            double d_endStart = GeoMath.distanceMeters(
                    new LatLon(aLast[0], aLast[1]), new LatLon(bFirst[0], bFirst[1]));
            double d_endEnd = GeoMath.distanceMeters(
                    new LatLon(aLast[0], aLast[1]), new LatLon(bLast[0], bLast[1]));
            double d_startStart = GeoMath.distanceMeters(
                    new LatLon(aFirst[0], aFirst[1]), new LatLon(bFirst[0], bFirst[1]));
            double d_startEnd = GeoMath.distanceMeters(
                    new LatLon(aFirst[0], aFirst[1]), new LatLon(bLast[0], bLast[1]));

            String best;
            double bestDist = d_endStart;
            best = "A.end→B.start (neither flip)";
            if (d_endEnd < bestDist) { bestDist = d_endEnd; best = "A.end→B.end (flip B)"; }
            if (d_startStart < bestDist) { bestDist = d_startStart; best = "A.start→B.start (flip A)"; }
            if (d_startEnd < bestDist) { bestDist = d_startEnd; best = "A.start→B.end (flip both)"; }

            sb.append(String.format("  Seg[%d]→Seg[%d]:\n", i, i + 1));
            sb.append(String.format("    A.end→B.start:   %8.1fm\n", d_endStart));
            sb.append(String.format("    A.end→B.end:     %8.1fm\n", d_endEnd));
            sb.append(String.format("    A.start→B.start: %8.1fm\n", d_startStart));
            sb.append(String.format("    A.start→B.end:   %8.1fm\n", d_startEnd));
            sb.append(String.format("    BEST: %s (%.1fm)\n", best, bestDist));
        }

        return sb.toString();
    }

    /**
     * Maps each track point to the nearest point on the route polyline, preserving timestamp.
     */
    private List<RouteSpecResult.SnappedTrackPoint> buildRefinedTrack(
            List<Location> trackPoints, List<GeoPoint> polyline) {

        List<LatLon> line = new ArrayList<>();
        for (GeoPoint gp : polyline) {
            line.add(new LatLon(gp.getLatitude(), gp.getLongitude()));
        }

        List<RouteSpecResult.SnappedTrackPoint> out = new ArrayList<>(trackPoints.size());
        for (Location loc : trackPoints) {
            LatLon p = new LatLon(loc.getLatitude(), loc.getLongitude());
            double bestDist = Double.MAX_VALUE;
            double bestLat = loc.getLatitude();
            double bestLon = loc.getLongitude();

            for (int i = 0; i < line.size() - 1; i++) {
                LatLon a = line.get(i);
                LatLon b = line.get(i + 1);
                double d = GeoMath.pointToSegmentDistance(p, a, b);
                if (d < bestDist) {
                    bestDist = d;
                    double[] closest = closestPointOnSegment(p, a, b);
                    bestLat = closest[0];
                    bestLon = closest[1];
                }
            }
            if (line.size() == 1) {
                bestLat = line.get(0).lat;
                bestLon = line.get(0).lon;
            }

            long ts = loc.getTime() != 0 ? loc.getTime() : 0L;
            double ele = loc.hasAltitude() ? loc.getAltitude() : 0.0;
            out.add(new RouteSpecResult.SnappedTrackPoint(bestLat, bestLon, ele, ts));
        }

        return out;
    }

    /** Returns [lat, lon] of closest point on segment a-b to p. */
    private double[] closestPointOnSegment(LatLon p, LatLon a, LatLon b) {
        if (a.equals(b)) {
            return new double[]{a.lat, a.lon};
        }
        double ax = a.lat;
        double ay = a.lon;
        double bx = b.lat;
        double by = b.lon;
        double px = p.lat;
        double py = p.lon;
        double dx = bx - ax;
        double dy = by - ay;
        double lenSq = dx * dx + dy * dy;
        if (lenSq == 0) return new double[]{ax, ay};
        double t = ((px - ax) * dx + (py - ay) * dy) / lenSq;
        t = Math.max(0, Math.min(1, t));
        return new double[]{ax + t * dx, ay + t * dy};
    }

    /**
     * Diagnostic: runs the pipeline and reports what IntersectionExtender and
     * ShortConnectorInserter actually did (extensions, insertions, skips).
     */
    public String diagnoseExtensionsAndConnectors(GpxTestHarness harness, RouteDevConfig config) {
        if (harness == null || config == null) return "null input";

        List<Location> trackPoints = harness.getTrackPoints();
        List<GpxTestHarness.OsmWayRoute> routes = harness.getRoutes();
        if (trackPoints == null || routes == null) return "no data";

        Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId = new HashMap<>();
        for (GpxTestHarness.OsmWayRoute r : routes) routesByWayId.put(r.osmId, r);

        WayTraversalIdentifier identifier = new WayTraversalIdentifier();
        List<WalkedWay> walkedWays = identifier.identifyWalkedWays(
                trackPoints, routes, config.snapMeters, config.minTraversalMeters);

        IntersectionFinder finder = new IntersectionFinder();
        Set<IntersectionNode> intersections = finder.findIntersections(walkedWays, routesByWayId);

        SegmentExtractor extractor = new SegmentExtractor();
        List<WaySegment> segmentsBefore = extractor.extractSegments(walkedWays, intersections, routesByWayId);

        IntersectionExtender intersectionExtender = new IntersectionExtender();
        List<WaySegment> segmentsAfterExtend = intersectionExtender.extendToIntersections(
                segmentsBefore, intersections, routesByWayId);

        ShortConnectorInserter connectorInserter = new ShortConnectorInserter();
        List<WaySegment> segmentsAfterConnect = connectorInserter.insertConnectors(
                segmentsAfterExtend, intersections, routesByWayId);

        StringBuilder sb = new StringBuilder();
        sb.append("=== Extension & Connector Diagnosis ===\n");
        sb.append("Total routes in GPX: ").append(routes.size()).append("\n");
        sb.append("Walked ways: ").append(walkedWays.size()).append("\n");
        sb.append("Intersections found: ").append(intersections.size()).append("\n\n");

        // Show intersection details
        sb.append("--- Intersections ---\n");
        int idx = 0;
        for (IntersectionNode node : intersections) {
            sb.append(String.format("  [%d] (%.6f, %.6f, %.1f) ways: ", idx++,
                    node.getLat(), node.getLon(), node.getEle()));
            for (IntersectionNode.WayVertex wv : node.getWayVertices()) {
                sb.append(String.format("%d[vi=%d] ", wv.wayId, wv.vertexIndex));
            }
            sb.append("\n");
        }

        // Show extension results
        sb.append("\n--- Segment Extensions ---\n");
        sb.append("Segments before extension: ").append(segmentsBefore.size()).append("\n");
        for (int i = 0; i < segmentsBefore.size(); i++) {
            WaySegment before = segmentsBefore.get(i);
            WaySegment after = segmentsAfterExtend.get(i);
            boolean changed = before.startVertexIndex != after.startVertexIndex
                    || before.endVertexIndex != after.endVertexIndex;
            sb.append(String.format("  [%d] way=%d  vi=%d→%d  pts=%d", i, before.wayId,
                    before.startVertexIndex, before.endVertexIndex, before.getVertices().size()));
            if (changed) {
                sb.append(String.format("  → EXTENDED vi=%d→%d  pts=%d",
                        after.startVertexIndex, after.endVertexIndex, after.getVertices().size()));
            }
            sb.append("\n");
        }

        // Show connector results
        sb.append("\n--- Connector Insertions ---\n");
        sb.append("Segments after extension: ").append(segmentsAfterExtend.size()).append("\n");
        sb.append("Segments after connectors: ").append(segmentsAfterConnect.size()).append("\n");
        int inserted = segmentsAfterConnect.size() - segmentsAfterExtend.size();
        sb.append("Connectors inserted: ").append(inserted).append("\n");
        for (WaySegment seg : segmentsAfterConnect) {
            boolean isConnector = true;
            for (WaySegment orig : segmentsAfterExtend) {
                if (orig.wayId == seg.wayId && orig.startVertexIndex == seg.startVertexIndex) {
                    isConnector = false;
                    break;
                }
            }
            if (isConnector) {
                sb.append(String.format("  CONNECTOR: way=%d  vi=%d→%d  pts=%d\n",
                        seg.wayId, seg.startVertexIndex, seg.endVertexIndex, seg.getVertices().size()));
            }
        }

        // Show gaps between consecutive segments
        sb.append("\n--- Gaps Between Segments (after all processing) ---\n");
        for (int i = 0; i < segmentsAfterConnect.size() - 1; i++) {
            WaySegment a = segmentsAfterConnect.get(i);
            WaySegment b = segmentsAfterConnect.get(i + 1);
            double[] aEnd = a.getLastPoint();
            double[] bStart = b.getFirstPoint();
            if (aEnd != null && bStart != null) {
                double gap = GeoMath.distanceMeters(
                        new LatLon(aEnd[0], aEnd[1]), new LatLon(bStart[0], bStart[1]));
                sb.append(String.format("  Seg[%d]→Seg[%d]: gap=%.1fm  (way %d → way %d)\n",
                        i, i + 1, gap, a.wayId, b.wayId));
            }
        }

        return sb.toString();
    }
}
