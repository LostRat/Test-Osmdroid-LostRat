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
 * Focused test for OSM way 1165284409 (Orchard Trail).
 * User approaches on 582141360 (Summit Lane) which ends near v14 of Orchard Trail.
 * User enters Orchard Trail at v14 and walks backward toward v0.
 * GPS fix is distant from the intersection — the segment's walked range
 * starts at ~v11, not v14. Extension must push start from v11 to v14,
 * including all intermediate curve vertices v12, v13, v14.
 */
public class OrchardTrailExtensionTest {

    private static final double EPSILON = 1e-6;
    private static final long ORCHARD_ID = 1165284409L;
    private static final long SUMMIT_ID = 582141360L;
    private static final long MTN_VIEW_ID = 130602538L;  // Mountain View Trail — bridges Summit and Orchard

    /** All 15 vertices of way 1165284409 (Orchard Trail). v0 is NE end, v14 is SW end. */
    private static final double[][] ORCHARD_POINTS = {
        /* v0  */ {45.487331, -122.503319, 188},
        /* v1  */ {45.487289, -122.503319, 188},
        /* v2  */ {45.487228, -122.503357, 189},
        /* v3  */ {45.487141, -122.503479, 190},
        /* v4  */ {45.487019, -122.503532, 190},
        /* v5  */ {45.486820, -122.503731, 191},
        /* v6  */ {45.486740, -122.503891, 190},
        /* v7  */ {45.486740, -122.504028, 191},
        /* v8  */ {45.486710, -122.504173, 191},
        /* v9  */ {45.486710, -122.504257, 190},
        /* v10 */ {45.486931, -122.504623, 192},
        /* v11 */ {45.487030, -122.504829, 190},
        /* v12 */ {45.487049, -122.504890, 190},
        /* v13 */ {45.487068, -122.505013, 188},
        /* v14 */ {45.487141, -122.505142, 188},
    };

    /** Last few vertices of way 582141360 (Summit Lane) approaching the intersection. */
    private static final double[][] SUMMIT_TAIL = {
        /* ... earlier vertices omitted ... */
        {45.487080, -122.505219, 187},
        {45.487122, -122.505203, 187},
        {45.487160, -122.505180, 187},  // last vertex, shared with Mountain View Trail v1
    };

    /** First few vertices of way 130602538 (Mountain View Trail).
     *  v0 shares exact node with Orchard v14. v1 shares exact node with Summit Lane last. */
    private static final double[][] MTN_VIEW_HEAD = {
        {45.487141, -122.505142, 188},  // v0 — shared with Orchard v14
        {45.487160, -122.505180, 187},  // v1 — shared with Summit Lane last vertex
        {45.487171, -122.505310, 187},
    };

    private Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId;

    @Before
    public void setUp() {
        routesByWayId = new HashMap<>();
        routesByWayId.put(ORCHARD_ID, buildRoute(ORCHARD_ID, "Orchard Trail", ORCHARD_POINTS, "path"));
        routesByWayId.put(SUMMIT_ID, buildRoute(SUMMIT_ID, "Summit Lane", SUMMIT_TAIL, "path"));
        routesByWayId.put(MTN_VIEW_ID, buildRoute(MTN_VIEW_ID, "Mountain View Trail", MTN_VIEW_HEAD, "footway"));
    }

    /**
     * User walks Summit Lane then enters Orchard Trail backward (v14 → v0).
     * GPS walked range on Orchard is v11 → v3 (doesn't reach v14 or v0).
     * The intersection at v14 (shared with Summit Lane's last vertex) should
     * cause extension of the Orchard segment's start from v11 to v14.
     * All intermediate vertices v12, v13 must be included (not a straight line).
     */
    @Test
    public void testBackwardExtension_allIntermediateVerticesIncluded() {
        // Walked ways: Summit Lane → Mountain View Trail (brief) → Orchard Trail backward
        List<WalkedWay> walkedWays = new ArrayList<>();
        walkedWays.add(new WalkedWay(SUMMIT_ID, 50.0, 0, 5, 0, 2));
        // Mountain View Trail walked briefly at the junction (v1 → v0)
        walkedWays.add(new WalkedWay(MTN_VIEW_ID, 10.0, 6, 7, 1, 0));
        // Orchard walked backward: GPS range covers v11 down to v3
        walkedWays.add(new WalkedWay(ORCHARD_ID, 200.0, 8, 17, 11, 3));

        // Find intersections
        IntersectionFinder finder = new IntersectionFinder();
        Set<IntersectionNode> intersections = finder.findIntersections(walkedWays, routesByWayId);

        // Debug
        System.out.println("=== Intersections found: " + intersections.size() + " ===");
        for (IntersectionNode node : intersections) {
            System.out.printf("  (%.6f, %.6f) ways: ", node.getLat(), node.getLon());
            for (IntersectionNode.WayVertex wv : node.getWayVertices()) {
                System.out.printf("%d[vi=%d] ", wv.wayId, wv.vertexIndex);
            }
            System.out.println();
        }

        // Extract segments
        SegmentExtractor extractor = new SegmentExtractor();
        List<WaySegment> segments = extractor.extractSegments(walkedWays, intersections, routesByWayId);

        System.out.println("=== Segments before extension: ===");
        for (WaySegment seg : segments) {
            System.out.printf("  way=%d vi=%d->%d pts=%d reversed=%b%n",
                    seg.wayId, seg.startVertexIndex, seg.endVertexIndex,
                    seg.getVertices().size(), seg.isReversed());
        }

        // Find the Orchard segment before extension
        WaySegment orchardBefore = null;
        for (WaySegment seg : segments) {
            if (seg.wayId == ORCHARD_ID) { orchardBefore = seg; break; }
        }
        assertNotNull("Should have an Orchard segment", orchardBefore);
        assertTrue("Orchard segment should be backward (reversed)",
                orchardBefore.startVertexIndex > orchardBefore.endVertexIndex);

        // Extend
        IntersectionExtender extender = new IntersectionExtender();
        List<WaySegment> extended = extender.extendToIntersections(segments, intersections, routesByWayId);

        System.out.println("=== Segments after extension: ===");
        for (WaySegment seg : extended) {
            System.out.printf("  way=%d vi=%d->%d pts=%d reversed=%b%n",
                    seg.wayId, seg.startVertexIndex, seg.endVertexIndex,
                    seg.getVertices().size(), seg.isReversed());
        }

        // Find the Orchard segment after extension
        WaySegment orchardAfter = null;
        for (WaySegment seg : extended) {
            if (seg.wayId == ORCHARD_ID) { orchardAfter = seg; break; }
        }
        assertNotNull("Should have an Orchard segment after extension", orchardAfter);

        // The start should have been extended from v11 to v14
        assertEquals("Orchard start should be extended to v14",
                14, orchardAfter.startVertexIndex);
        // End should remain at v3
        assertEquals("Orchard end should remain at v3",
                3, orchardAfter.endVertexIndex);
        // Should still be backward
        assertTrue("Orchard segment should still be backward",
                orchardAfter.isReversed());

        // Should have 12 vertices: v14, v13, v12, v11, v10, v9, v8, v7, v6, v5, v4, v3
        assertEquals("Should have all vertices from v14 to v3",
                12, orchardAfter.getVertices().size());

        // First vertex in traversal order should be v14 (the intersection end)
        double[] first = orchardAfter.getFirstPoint();
        assertEquals("First point should be v14 lat", ORCHARD_POINTS[14][0], first[0], EPSILON);
        assertEquals("First point should be v14 lon", ORCHARD_POINTS[14][1], first[1], EPSILON);

        // Last vertex in traversal order should be v3
        double[] last = orchardAfter.getLastPoint();
        assertEquals("Last point should be v3 lat", ORCHARD_POINTS[3][0], last[0], EPSILON);
        assertEquals("Last point should be v3 lon", ORCHARD_POINTS[3][1], last[1], EPSILON);

        // Verify intermediate vertices v12, v13 are present (not a straight line skip)
        List<double[]> verts = orchardAfter.getVertices();
        // In backward order: v14, v13, v12, v11, ...
        assertEquals("Second vertex should be v13 lat", ORCHARD_POINTS[13][0], verts.get(1)[0], EPSILON);
        assertEquals("Third vertex should be v12 lat", ORCHARD_POINTS[12][0], verts.get(2)[0], EPSILON);
    }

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
}
