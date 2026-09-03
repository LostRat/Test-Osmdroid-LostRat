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

import org.junit.Before;
import org.junit.Test;
import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * Integration test for OSM way 149981061 (Elderberry Trail).
 * Verifies that the full pipeline extends the segment to include ALL 48 vertices
 * when the way is traversed between two intersection termini.
 *
 * Terminus A (vertex 0):  (45.487270, -122.511421) — shared with ways 112931323, 338072481
 * Terminus B (vertex 47): (45.490829, -122.509003) — shared with way 338072482
 */
public class ElderberryTrailIntegrationTest {

    private static final double EPSILON = 1e-6;
    private static final long WAY_ID = 149981061L;
    private static final long NEIGHBOR_A_ID = 112931323L;  // Cedar Grove Trail (shares terminus A)
    private static final long NEIGHBOR_B_ID = 338072482L;  // Elderberry Stairs (shares terminus B)

    /** All 48 vertices of way 149981061 (Elderberry Trail) from the GPX rte data. */
    private static final double[][] ELDERBERRY_POINTS = {
        /* v0  */ {45.487270, -122.511421, 168},
        /* v1  */ {45.487099, -122.511871, 166},
        /* v2  */ {45.486950, -122.512131, 166},
        /* v3  */ {45.486858, -122.512291, 167},
        /* v4  */ {45.486820, -122.512398, 169},
        /* v5  */ {45.486610, -122.513092, 175},
        /* v6  */ {45.486439, -122.513817, 171},
        /* v7  */ {45.486401, -122.514030, 169},
        /* v8  */ {45.486382, -122.514259, 168},
        /* v9  */ {45.486382, -122.514427, 166},
        /* v10 */ {45.486408, -122.514740, 163},
        /* v11 */ {45.486408, -122.514977, 161},
        /* v12 */ {45.486462, -122.515259, 161},
        /* v13 */ {45.486519, -122.515808, 162},
        /* v14 */ {45.486511, -122.516037, 162},
        /* v15 */ {45.486519, -122.516151, 161},
        /* v16 */ {45.486549, -122.516228, 161},
        /* v17 */ {45.486641, -122.516350, 163},
        /* v18 */ {45.486691, -122.516373, 164},
        /* v19 */ {45.486740, -122.516388, 165},
        /* v20 */ {45.487350, -122.516518, 167},
        /* v21 */ {45.487591, -122.516632, 164},
        /* v22 */ {45.487709, -122.516647, 164},
        /* v23 */ {45.488041, -122.516640, 162},
        /* v24 */ {45.488201, -122.516663, 158},
        /* v25 */ {45.488319, -122.516647, 155},
        /* v26 */ {45.488400, -122.516586, 156},
        /* v27 */ {45.488621, -122.516296, 160},
        /* v28 */ {45.488670, -122.516243, 161},
        /* v29 */ {45.488869, -122.516121, 164},
        /* v30 */ {45.488972, -122.516022, 165},
        /* v31 */ {45.489029, -122.515907, 166},
        /* v32 */ {45.489079, -122.515717, 168},
        /* v33 */ {45.489101, -122.515251, 175},
        /* v34 */ {45.489151, -122.514969, 177},
        /* v35 */ {45.489189, -122.514816, 178},
        /* v36 */ {45.489220, -122.514587, 178},
        /* v37 */ {45.489262, -122.514214, 178},
        /* v38 */ {45.489349, -122.513817, 178},
        /* v39 */ {45.489330, -122.512604, 178},
        /* v40 */ {45.489361, -122.512451, 178},
        /* v41 */ {45.489529, -122.512123, 174},
        /* v42 */ {45.489571, -122.511993, 172},
        /* v43 */ {45.489731, -122.511360, 170},
        /* v44 */ {45.489811, -122.511124, 171},
        /* v45 */ {45.489899, -122.510696, 170},
        /* v46 */ {45.489910, -122.510422, 169},
        /* v47 */ {45.489868, -122.510162, 167},
        /* v48 */ {45.489868, -122.509918, 164},
        /* v49 */ {45.489922, -122.509781, 162},
        /* v50 */ {45.490028, -122.509651, 160},
        /* v51 */ {45.490440, -122.509338, 156},
        /* v52 */ {45.490601, -122.509087, 155},
        /* v53 */ {45.490669, -122.509041, 156},
        /* v54 */ {45.490829, -122.509003, 156},
    };

    /** A few points from Cedar Grove Trail (way 112931323) ending at terminus A. */
    private static final double[][] NEIGHBOR_A_POINTS = {
        {45.486012, -122.512268, 159},
        {45.486172, -122.512123, 161},
        {45.486488, -122.511742, 166},
        {45.486740, -122.511559, 168},
        {45.486980, -122.511490, 168},
        {45.487190, -122.511459, 168},
        {45.487270, -122.511421, 168},  // shared terminus A
    };

    /** A few points from Elderberry Stairs (way 338072482) starting at terminus B. */
    private static final double[][] NEIGHBOR_B_POINTS = {
        {45.490829, -122.509003, 156},  // shared terminus B
        {45.490952, -122.509132, 157},
        {45.490978, -122.509377, 157},
    };

    private Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId;
    private GpxTestHarness.OsmWayRoute elderberryRoute;
    private GpxTestHarness.OsmWayRoute neighborARoute;
    private GpxTestHarness.OsmWayRoute neighborBRoute;

    @Before
    public void setUp() {
        elderberryRoute = buildRoute(WAY_ID, "Elderberry Trail", ELDERBERRY_POINTS, "path");
        neighborARoute = buildRoute(NEIGHBOR_A_ID, "Cedar Grove Trail", NEIGHBOR_A_POINTS, "path");
        neighborBRoute = buildRoute(NEIGHBOR_B_ID, "Elderberry Stairs", NEIGHBOR_B_POINTS, "path");

        routesByWayId = new HashMap<>();
        routesByWayId.put(WAY_ID, elderberryRoute);
        routesByWayId.put(NEIGHBOR_A_ID, neighborARoute);
        routesByWayId.put(NEIGHBOR_B_ID, neighborBRoute);
    }

    /**
     * Test forward traversal: walk from terminus A to terminus B.
     * The walked range may not reach the exact termini (GPS offset),
     * so the IntersectionExtender must extend to include all vertices.
     */
    @Test
    public void testForwardTraversal_allVerticesIncluded() {
        // Simulate walking from near vertex 3 to near vertex 51
        // (GPS fixes don't land exactly on termini)
        List<WalkedWay> walkedWays = new ArrayList<>();
        // Neighbor A walked first (approaching terminus A)
        walkedWays.add(new WalkedWay(NEIGHBOR_A_ID, 80.0, 0, 3, 0, 6));
        // Elderberry Trail walked in forward direction, but GPS range stops short of termini
        walkedWays.add(new WalkedWay(WAY_ID, 500.0, 4, 20, 3, 51));
        // Neighbor B walked after (departing terminus B)
        walkedWays.add(new WalkedWay(NEIGHBOR_B_ID, 30.0, 21, 23, 0, 2));

        // Run intersection finder — should find intersections at both termini
        IntersectionFinder finder = new IntersectionFinder();
        Set<IntersectionNode> intersections = finder.findIntersections(walkedWays, routesByWayId);

        // Debug: print all intersections found
        System.out.println("=== Intersections found: " + intersections.size() + " ===");
        for (IntersectionNode node : intersections) {
            System.out.printf("  (%.6f, %.6f, %.1f) ways: ", node.getLat(), node.getLon(), node.getEle());
            for (IntersectionNode.WayVertex wv : node.getWayVertices()) {
                System.out.printf("%d[vi=%d] ", wv.wayId, wv.vertexIndex);
            }
            System.out.println();
        }

        // Verify both termini are found as intersections
        boolean foundTerminusA = false;
        boolean foundTerminusB = false;
        for (IntersectionNode node : intersections) {
            if (Math.abs(node.getLat() - 45.487270) < EPSILON
                    && Math.abs(node.getLon() - (-122.511421)) < EPSILON) {
                foundTerminusA = true;
            }
            if (Math.abs(node.getLat() - 45.490829) < EPSILON
                    && Math.abs(node.getLon() - (-122.509003)) < EPSILON) {
                foundTerminusB = true;
            }
        }
        assertTrue("Terminus A should be an intersection", foundTerminusA);
        assertTrue("Terminus B should be an intersection", foundTerminusB);

        // Run segment extractor
        SegmentExtractor extractor = new SegmentExtractor();
        List<WaySegment> segments = extractor.extractSegments(walkedWays, intersections, routesByWayId);

        // Debug: print segments before extension
        System.out.println("=== Segments before extension: " + segments.size() + " ===");
        for (WaySegment seg : segments) {
            System.out.printf("  way=%d vi=%d→%d pts=%d reversed=%b%n",
                    seg.wayId, seg.startVertexIndex, seg.endVertexIndex,
                    seg.getVertices().size(), seg.isReversed());
        }

        // Find the Elderberry segment(s) before extension
        List<WaySegment> elderberrySegsBefore = new ArrayList<>();
        for (WaySegment seg : segments) {
            if (seg.wayId == WAY_ID) elderberrySegsBefore.add(seg);
        }
        assertFalse("Should have at least one Elderberry segment", elderberrySegsBefore.isEmpty());

        // Run intersection extender
        IntersectionExtender extender = new IntersectionExtender();
        List<WaySegment> extended = extender.extendToIntersections(segments, intersections, routesByWayId);

        // Debug: print segments after extension
        System.out.println("=== Segments after extension: " + extended.size() + " ===");
        for (WaySegment seg : extended) {
            System.out.printf("  way=%d vi=%d→%d pts=%d reversed=%b%n",
                    seg.wayId, seg.startVertexIndex, seg.endVertexIndex,
                    seg.getVertices().size(), seg.isReversed());
        }

        // Collect all Elderberry vertices from extended segments
        List<double[]> elderberryVertices = new ArrayList<>();
        for (WaySegment seg : extended) {
            if (seg.wayId == WAY_ID) {
                elderberryVertices.addAll(seg.getVertices());
            }
        }

        System.out.println("=== Elderberry vertices collected: " + elderberryVertices.size()
                + " (expected " + ELDERBERRY_POINTS.length + ") ===");

        // ALL vertices of the way should be present
        assertEquals("All Elderberry Trail vertices should be included",
                ELDERBERRY_POINTS.length, elderberryVertices.size());

        // Verify first vertex is terminus A
        assertEquals(ELDERBERRY_POINTS[0][0], elderberryVertices.get(0)[0], EPSILON);
        assertEquals(ELDERBERRY_POINTS[0][1], elderberryVertices.get(0)[1], EPSILON);

        // Verify last vertex is terminus B
        int last = elderberryVertices.size() - 1;
        assertEquals(ELDERBERRY_POINTS[ELDERBERRY_POINTS.length - 1][0],
                elderberryVertices.get(last)[0], EPSILON);
        assertEquals(ELDERBERRY_POINTS[ELDERBERRY_POINTS.length - 1][1],
                elderberryVertices.get(last)[1], EPSILON);

        // Verify intermediate curve vertices are present (spot check a few)
        // v6 is a curve point at (45.486439, -122.513817)
        assertVertexPresent(elderberryVertices, 45.486439, -122.513817, "v6 curve point");
        // v20 is a turn at (45.487350, -122.516518)
        assertVertexPresent(elderberryVertices, 45.487350, -122.516518, "v20 turn point");
        // v38 is a curve at (45.489349, -122.513817)
        assertVertexPresent(elderberryVertices, 45.489349, -122.513817, "v38 curve point");
    }

    /**
     * Test reversed traversal: walk from terminus B back to terminus A.
     * The segment should be reversed but still include all vertices.
     */
    @Test
    public void testReversedTraversal_allVerticesIncluded() {
        // Simulate walking from near vertex 51 back to near vertex 3
        List<WalkedWay> walkedWays = new ArrayList<>();
        // Neighbor B walked first (approaching terminus B from the other side)
        walkedWays.add(new WalkedWay(NEIGHBOR_B_ID, 30.0, 0, 2, 2, 0));
        // Elderberry Trail walked in reverse direction
        walkedWays.add(new WalkedWay(WAY_ID, 500.0, 3, 19, 51, 3));
        // Neighbor A walked after (departing terminus A)
        walkedWays.add(new WalkedWay(NEIGHBOR_A_ID, 80.0, 20, 23, 6, 0));

        IntersectionFinder finder = new IntersectionFinder();
        Set<IntersectionNode> intersections = finder.findIntersections(walkedWays, routesByWayId);

        SegmentExtractor extractor = new SegmentExtractor();
        List<WaySegment> segments = extractor.extractSegments(walkedWays, intersections, routesByWayId);

        IntersectionExtender extender = new IntersectionExtender();
        List<WaySegment> extended = extender.extendToIntersections(segments, intersections, routesByWayId);

        // Collect all Elderberry vertices from extended segments
        List<double[]> elderberryVertices = new ArrayList<>();
        for (WaySegment seg : extended) {
            if (seg.wayId == WAY_ID) {
                elderberryVertices.addAll(seg.getVertices());
            }
        }

        // ALL 55 vertices should be present (reversed order)
        assertEquals("All Elderberry Trail vertices should be included (reversed)",
                ELDERBERRY_POINTS.length, elderberryVertices.size());

        // In reversed traversal, first vertex should be terminus B
        assertEquals(ELDERBERRY_POINTS[ELDERBERRY_POINTS.length - 1][0],
                elderberryVertices.get(0)[0], EPSILON);
        assertEquals(ELDERBERRY_POINTS[ELDERBERRY_POINTS.length - 1][1],
                elderberryVertices.get(0)[1], EPSILON);

        // Last vertex should be terminus A
        int last = elderberryVertices.size() - 1;
        assertEquals(ELDERBERRY_POINTS[0][0], elderberryVertices.get(last)[0], EPSILON);
        assertEquals(ELDERBERRY_POINTS[0][1], elderberryVertices.get(last)[1], EPSILON);

        // Verify the segment is marked as reversed
        for (WaySegment seg : extended) {
            if (seg.wayId == WAY_ID) {
                assertTrue("Elderberry segment should be reversed", seg.isReversed());
                break;
            }
        }
    }

    /**
     * Test that the polyline builder includes all Elderberry vertices
     * when stitching with neighbor segments (no vertices lost at boundaries).
     */
    @Test
    public void testPolylineContainsAllElderberryVertices() {
        List<WalkedWay> walkedWays = new ArrayList<>();
        walkedWays.add(new WalkedWay(NEIGHBOR_A_ID, 80.0, 0, 3, 0, 6));
        walkedWays.add(new WalkedWay(WAY_ID, 500.0, 4, 20, 3, 51));
        walkedWays.add(new WalkedWay(NEIGHBOR_B_ID, 30.0, 21, 23, 0, 2));

        IntersectionFinder finder = new IntersectionFinder();
        Set<IntersectionNode> intersections = finder.findIntersections(walkedWays, routesByWayId);

        SegmentExtractor extractor = new SegmentExtractor();
        List<WaySegment> segments = extractor.extractSegments(walkedWays, intersections, routesByWayId);

        IntersectionExtender extender = new IntersectionExtender();
        segments = extender.extendToIntersections(segments, intersections, routesByWayId);

        // Build polyline with auto-flip
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        RoutePolylineBuilder.PolylineWithTeleports result = builder.buildPolylineWithAutoFlip(segments);
        List<GeoPoint> polyline = result.polyline;

        // Every Elderberry vertex should appear in the polyline
        for (int vi = 0; vi < ELDERBERRY_POINTS.length; vi++) {
            double lat = ELDERBERRY_POINTS[vi][0];
            double lon = ELDERBERRY_POINTS[vi][1];
            boolean found = false;
            for (GeoPoint gp : polyline) {
                if (Math.abs(gp.getLatitude() - lat) < EPSILON
                        && Math.abs(gp.getLongitude() - lon) < EPSILON) {
                    found = true;
                    break;
                }
            }
            assertTrue("Elderberry vertex " + vi + " (" + lat + ", " + lon
                    + ") should be in polyline", found);
        }
    }

    // --- helpers ---

    private static GpxTestHarness.OsmWayRoute buildRoute(
            long osmId, String name, double[][] pts, String highwayType) {
        List<GeoPoint> points = new ArrayList<>();
        List<Double> elevations = new ArrayList<>();
        for (double[] p : pts) {
            points.add(new GeoPoint(p[0], p[1]));
            elevations.add(p[2]);
        }
        return new GpxTestHarness.OsmWayRoute(osmId, name, points, elevations, highwayType);
    }

    private static void assertVertexPresent(
            List<double[]> vertices, double lat, double lon, String label) {
        for (double[] v : vertices) {
            if (Math.abs(v[0] - lat) < EPSILON && Math.abs(v[1] - lon) < EPSILON) {
                return;
            }
        }
        fail("Expected vertex " + label + " (" + lat + ", " + lon + ") not found");
    }
}
