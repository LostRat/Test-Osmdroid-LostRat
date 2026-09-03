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

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Unit tests for {@link GraphNode} and {@link GraphEdge}.
 */
public class GraphNodeEdgeTest {

    // --- GraphNode tests ---

    @Test
    public void testGraphNode_constructorSetsFields() {
        LatLon pos = new LatLon(45.5231, -122.6765);
        GraphNode node = new GraphNode(1, pos);

        assertEquals(1, node.id);
        assertSame(pos, node.position);
    }

    @Test
    public void testGraphNode_initialEdgesListIsEmpty() {
        GraphNode node = new GraphNode(0, new LatLon(45.0, -122.0));
        assertTrue(node.getEdges().isEmpty());
    }

    @Test
    public void testGraphNode_addEdgeAppearsInGetEdges() {
        GraphNode from = new GraphNode(0, new LatLon(45.0, -122.0));
        GraphNode to = new GraphNode(1, new LatLon(45.1, -122.1));
        List<LatLon> geometry = Arrays.asList(from.position, to.position);
        GraphEdge edge = new GraphEdge(100L, "Trail", from, to, geometry, 1000.0, null);

        from.addEdge(edge);

        assertEquals(1, from.getEdges().size());
        assertSame(edge, from.getEdges().get(0));
    }

    @Test(expected = UnsupportedOperationException.class)
    public void testGraphNode_getEdgesReturnsUnmodifiableList() {
        GraphNode node = new GraphNode(0, new LatLon(45.0, -122.0));
        node.getEdges().add(null); // should throw
    }

    @Test
    public void testGraphNode_multipleEdges() {
        GraphNode center = new GraphNode(0, new LatLon(45.0, -122.0));
        GraphNode n1 = new GraphNode(1, new LatLon(45.1, -122.0));
        GraphNode n2 = new GraphNode(2, new LatLon(45.0, -122.1));

        List<LatLon> geom1 = Arrays.asList(center.position, n1.position);
        List<LatLon> geom2 = Arrays.asList(center.position, n2.position);

        GraphEdge edge1 = new GraphEdge(100L, "Trail A", center, n1, geom1, 500.0, null);
        GraphEdge edge2 = new GraphEdge(200L, "Trail B", center, n2, geom2, 700.0, null);

        center.addEdge(edge1);
        center.addEdge(edge2);

        assertEquals(2, center.getEdges().size());
    }

    @Test
    public void testGraphNode_toStringContainsId() {
        GraphNode node = new GraphNode(42, new LatLon(45.0, -122.0));
        String str = node.toString();
        assertTrue(str.contains("42"));
    }

    // --- GraphEdge tests ---

    @Test
    public void testGraphEdge_constructorSetsFields() {
        GraphNode from = new GraphNode(0, new LatLon(45.0, -122.0));
        GraphNode to = new GraphNode(1, new LatLon(45.1, -122.1));
        List<LatLon> geometry = Arrays.asList(from.position, new LatLon(45.05, -122.05), to.position);

        GraphEdge edge = new GraphEdge(999L, "Forest Path", from, to, geometry, 1234.5, null);

        assertEquals(999L, edge.osmId);
        assertEquals("Forest Path", edge.name);
        assertSame(from, edge.from);
        assertSame(to, edge.to);
        assertEquals(3, edge.geometry.size());
        assertEquals(1234.5, edge.lengthMeters, 0.0);
    }

    @Test(expected = UnsupportedOperationException.class)
    public void testGraphEdge_geometryIsUnmodifiable() {
        GraphNode from = new GraphNode(0, new LatLon(45.0, -122.0));
        GraphNode to = new GraphNode(1, new LatLon(45.1, -122.1));
        List<LatLon> geometry = Arrays.asList(from.position, to.position);

        GraphEdge edge = new GraphEdge(100L, "Trail", from, to, geometry, 500.0, null);
        edge.geometry.add(new LatLon(0, 0)); // should throw
    }

    @Test
    public void testGraphEdge_otherNodeReturnsTo_whenGivenFrom() {
        GraphNode from = new GraphNode(0, new LatLon(45.0, -122.0));
        GraphNode to = new GraphNode(1, new LatLon(45.1, -122.1));
        List<LatLon> geometry = Arrays.asList(from.position, to.position);

        GraphEdge edge = new GraphEdge(100L, "Trail", from, to, geometry, 500.0, null);

        assertSame(to, edge.otherNode(from));
    }

    @Test
    public void testGraphEdge_otherNodeReturnsFrom_whenGivenTo() {
        GraphNode from = new GraphNode(0, new LatLon(45.0, -122.0));
        GraphNode to = new GraphNode(1, new LatLon(45.1, -122.1));
        List<LatLon> geometry = Arrays.asList(from.position, to.position);

        GraphEdge edge = new GraphEdge(100L, "Trail", from, to, geometry, 500.0, null);

        assertSame(from, edge.otherNode(to));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testGraphEdge_otherNodeThrows_whenGivenUnrelatedNode() {
        GraphNode from = new GraphNode(0, new LatLon(45.0, -122.0));
        GraphNode to = new GraphNode(1, new LatLon(45.1, -122.1));
        GraphNode unrelated = new GraphNode(2, new LatLon(46.0, -123.0));
        List<LatLon> geometry = Arrays.asList(from.position, to.position);

        GraphEdge edge = new GraphEdge(100L, "Trail", from, to, geometry, 500.0, null);
        edge.otherNode(unrelated); // should throw
    }

    @Test
    public void testGraphEdge_otherNodeWithSelfLoop() {
        // Edge where from == to (degenerate single-point route)
        GraphNode node = new GraphNode(0, new LatLon(45.0, -122.0));
        List<LatLon> geometry = Arrays.asList(node.position);

        GraphEdge edge = new GraphEdge(100L, "Loop", node, node, geometry, 0.0, null);

        // otherNode(node) should return node itself since from == to
        assertSame(node, edge.otherNode(node));
    }

    @Test
    public void testGraphEdge_toStringContainsOsmId() {
        GraphNode from = new GraphNode(0, new LatLon(45.0, -122.0));
        GraphNode to = new GraphNode(1, new LatLon(45.1, -122.1));
        List<LatLon> geometry = Arrays.asList(from.position, to.position);

        GraphEdge edge = new GraphEdge(12345L, "Trail", from, to, geometry, 500.0, null);
        String str = edge.toString();
        assertTrue(str.contains("12345"));
    }
}
