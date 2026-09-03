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

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Unit tests for {@link RouteGraph} and {@link RouteGraph.RouteInput}.
 */
public class RouteGraphTest {

    private static final double DEFAULT_TOLERANCE = 10.0; // meters

    // --- Helper methods ---

    private static RouteGraph.RouteInput makeRoute(long osmId, String name, LatLon... points) {
        return new RouteGraph.RouteInput(osmId, name, Arrays.asList(points), null);
    }

    // --- Empty input tests ---

    @Test
    public void testEmptyInput_producesEmptyGraph() {
        RouteGraph graph = new RouteGraph(Collections.emptyList(), DEFAULT_TOLERANCE);

        assertEquals(0, graph.getNodeCount());
        assertEquals(0, graph.getEdgeCount());
        assertTrue(graph.getNodes().isEmpty());
        assertTrue(graph.getEdges().isEmpty());
    }

    @Test
    public void testNullInput_producesEmptyGraph() {
        RouteGraph graph = new RouteGraph(null, DEFAULT_TOLERANCE);

        assertEquals(0, graph.getNodeCount());
        assertEquals(0, graph.getEdgeCount());
    }

    // --- Single route tests ---

    @Test
    public void testSingleRoute_produces2NodesAnd1Edge() {
        LatLon start = new LatLon(45.5231, -122.6765);
        LatLon end = new LatLon(45.5300, -122.6800);

        RouteGraph.RouteInput route = makeRoute(100L, "Trail A", start, end);
        RouteGraph graph = new RouteGraph(Collections.singletonList(route), DEFAULT_TOLERANCE);

        assertEquals(2, graph.getNodeCount());
        assertEquals(1, graph.getEdgeCount());

        GraphEdge edge = graph.getEdges().get(0);
        assertEquals(100L, edge.osmId);
        assertEquals("Trail A", edge.name);
    }

    @Test
    public void testSingleRoute_nodePositionsMatchEndpoints() {
        LatLon start = new LatLon(45.5231, -122.6765);
        LatLon end = new LatLon(45.5300, -122.6800);

        RouteGraph.RouteInput route = makeRoute(100L, "Trail", start, end);
        RouteGraph graph = new RouteGraph(Collections.singletonList(route), DEFAULT_TOLERANCE);

        GraphEdge edge = graph.getEdges().get(0);
        assertEquals(start, edge.from.position);
        assertEquals(end, edge.to.position);
    }

    @Test
    public void testSingleRoute_nodeIdsAreSequential() {
        LatLon start = new LatLon(45.5231, -122.6765);
        LatLon end = new LatLon(45.5300, -122.6800);

        RouteGraph.RouteInput route = makeRoute(100L, "Trail", start, end);
        RouteGraph graph = new RouteGraph(Collections.singletonList(route), DEFAULT_TOLERANCE);

        assertEquals(0, graph.getNodes().get(0).id);
        assertEquals(1, graph.getNodes().get(1).id);
    }

    // --- Merge-by-distance tests ---

    @Test
    public void testTwoRoutes_sharedEndpointWithinTolerance_produces3Nodes() {
        // Route A: Portland area start → shared point
        // Route B: shared point (slightly offset, within 10m) → different end
        LatLon routeAStart = new LatLon(45.5231, -122.6765);
        LatLon sharedPoint = new LatLon(45.5300, -122.6800);
        // Offset by ~5 meters (well within 10m tolerance)
        LatLon sharedPointOffset = new LatLon(45.53004, -122.68000);
        LatLon routeBEnd = new LatLon(45.5400, -122.6900);

        RouteGraph.RouteInput routeA = makeRoute(100L, "Trail A", routeAStart, sharedPoint);
        RouteGraph.RouteInput routeB = makeRoute(200L, "Trail B", sharedPointOffset, routeBEnd);

        RouteGraph graph = new RouteGraph(Arrays.asList(routeA, routeB), DEFAULT_TOLERANCE);

        // Should merge the shared endpoint: 3 nodes instead of 4
        assertEquals(3, graph.getNodeCount());
        assertEquals(2, graph.getEdgeCount());
    }

    @Test
    public void testTwoRoutes_endpointsBeyondTolerance_produces4Nodes() {
        // Two routes with endpoints far apart (no merging)
        LatLon a1 = new LatLon(45.5000, -122.6000);
        LatLon a2 = new LatLon(45.5100, -122.6100);
        LatLon b1 = new LatLon(45.6000, -122.7000);
        LatLon b2 = new LatLon(45.6100, -122.7100);

        RouteGraph.RouteInput routeA = makeRoute(100L, "Trail A", a1, a2);
        RouteGraph.RouteInput routeB = makeRoute(200L, "Trail B", b1, b2);

        RouteGraph graph = new RouteGraph(Arrays.asList(routeA, routeB), DEFAULT_TOLERANCE);

        assertEquals(4, graph.getNodeCount());
        assertEquals(2, graph.getEdgeCount());
    }

    // --- Edge length tests ---

    @Test
    public void testEdgeLength_computedFromGeometry() {
        // Two points with known distance
        LatLon start = new LatLon(45.5231, -122.6765);
        LatLon mid = new LatLon(45.5250, -122.6780);
        LatLon end = new LatLon(45.5270, -122.6795);

        RouteGraph.RouteInput route = makeRoute(100L, "Trail", start, mid, end);
        RouteGraph graph = new RouteGraph(Collections.singletonList(route), DEFAULT_TOLERANCE);

        GraphEdge edge = graph.getEdges().get(0);

        // Length should be sum of Haversine distances along geometry
        double expectedLength = GeoMath.distanceMeters(start, mid)
                + GeoMath.distanceMeters(mid, end);
        assertEquals(expectedLength, edge.lengthMeters, 0.001);
    }

    @Test
    public void testEdgeLength_singleSegment() {
        LatLon start = new LatLon(45.5231, -122.6765);
        LatLon end = new LatLon(45.5300, -122.6800);

        RouteGraph.RouteInput route = makeRoute(100L, "Trail", start, end);
        RouteGraph graph = new RouteGraph(Collections.singletonList(route), DEFAULT_TOLERANCE);

        GraphEdge edge = graph.getEdges().get(0);
        double expectedLength = GeoMath.distanceMeters(start, end);
        assertEquals(expectedLength, edge.lengthMeters, 0.001);
    }

    // --- Geometry preservation tests ---

    @Test
    public void testEdgeGeometry_preservesAllPoints() {
        LatLon p1 = new LatLon(45.5231, -122.6765);
        LatLon p2 = new LatLon(45.5250, -122.6780);
        LatLon p3 = new LatLon(45.5270, -122.6795);
        LatLon p4 = new LatLon(45.5300, -122.6800);

        RouteGraph.RouteInput route = makeRoute(100L, "Trail", p1, p2, p3, p4);
        RouteGraph graph = new RouteGraph(Collections.singletonList(route), DEFAULT_TOLERANCE);

        GraphEdge edge = graph.getEdges().get(0);
        assertEquals(4, edge.geometry.size());
        assertEquals(p1, edge.geometry.get(0));
        assertEquals(p2, edge.geometry.get(1));
        assertEquals(p3, edge.geometry.get(2));
        assertEquals(p4, edge.geometry.get(3));
    }

    // --- Adjacency tests ---

    @Test
    public void testGetAdjacentEdges_returnsCorrectEdges() {
        LatLon a = new LatLon(45.5000, -122.6000);
        LatLon b = new LatLon(45.5100, -122.6100);
        LatLon c = new LatLon(45.5200, -122.6200);

        // Two routes sharing node at 'b' (exact same point, within tolerance)
        RouteGraph.RouteInput route1 = makeRoute(100L, "Trail A", a, b);
        RouteGraph.RouteInput route2 = makeRoute(200L, "Trail B", b, c);

        RouteGraph graph = new RouteGraph(Arrays.asList(route1, route2), DEFAULT_TOLERANCE);

        // Find the shared node (at position b)
        GraphNode sharedNode = null;
        for (GraphNode node : graph.getNodes()) {
            if (node.position.equals(b)) {
                sharedNode = node;
                break;
            }
        }
        assertNotNull("Should find shared node at position b", sharedNode);

        List<GraphEdge> adjacent = graph.getAdjacentEdges(sharedNode);
        assertEquals(2, adjacent.size());
    }

    @Test
    public void testGetAdjacentEdges_endpointNodeHasOneEdge() {
        LatLon start = new LatLon(45.5000, -122.6000);
        LatLon end = new LatLon(45.5100, -122.6100);

        RouteGraph.RouteInput route = makeRoute(100L, "Trail", start, end);
        RouteGraph graph = new RouteGraph(Collections.singletonList(route), DEFAULT_TOLERANCE);

        GraphNode startNode = graph.getNodes().get(0);
        List<GraphEdge> adjacent = graph.getAdjacentEdges(startNode);
        assertEquals(1, adjacent.size());
    }

    // --- Unmodifiable list tests ---

    @Test(expected = UnsupportedOperationException.class)
    public void testGetNodes_returnsUnmodifiableList() {
        RouteGraph graph = new RouteGraph(Collections.emptyList(), DEFAULT_TOLERANCE);
        graph.getNodes().add(null); // should throw
    }

    @Test(expected = UnsupportedOperationException.class)
    public void testGetEdges_returnsUnmodifiableList() {
        RouteGraph graph = new RouteGraph(Collections.emptyList(), DEFAULT_TOLERANCE);
        graph.getEdges().add(null); // should throw
    }
}
