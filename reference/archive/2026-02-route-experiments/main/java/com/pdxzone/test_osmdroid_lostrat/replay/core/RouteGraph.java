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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * In-memory route graph built from GPX route data.
 * <p>
 * Nodes represent geographic points where route endpoints meet or intersect.
 * Edges represent OSM ways connecting two nodes, carrying the way's full geometry
 * and computed length.
 * <p>
 * The graph is built eagerly in the constructor. Route endpoints within a
 * configurable distance tolerance are merged into a single shared node.
 * <p>
 * Pure Java — no Android-specific imports.
 */
public class RouteGraph {

    private final List<GraphNode> nodes;
    private final List<GraphEdge> edges;
    private final double mergeToleranceMeters;

    /**
     * Build a route graph from a list of route inputs.
     * <p>
     * Construction algorithm:
     * <ol>
     *   <li>For each RouteInput, extract the first and last point as candidate node positions</li>
     *   <li>For each candidate position, search existing nodes for one within mergeToleranceMeters</li>
     *   <li>If found, reuse that node. If not, create a new GraphNode</li>
     *   <li>Create a GraphEdge connecting the two nodes, storing the full geometry and computing length</li>
     *   <li>Register the edge with both nodes via addEdge()</li>
     * </ol>
     *
     * @param routes               list of route inputs to build the graph from
     * @param mergeToleranceMeters maximum distance in meters for merging endpoints into a single node
     */
    public RouteGraph(List<RouteInput> routes, double mergeToleranceMeters) {
        this.mergeToleranceMeters = mergeToleranceMeters;
        this.nodes = new ArrayList<>();
        this.edges = new ArrayList<>();

        if (routes == null || routes.isEmpty()) {
            return;
        }

        long nextNodeId = 0;

        for (RouteInput route : routes) {
            if (route.points == null || route.points.isEmpty()) {
                continue;
            }

            LatLon firstPoint = route.points.get(0);
            LatLon lastPoint = route.points.get(route.points.size() - 1);

            // Find or create node for the first point
            GraphNode fromNode = findNodeWithinTolerance(firstPoint);
            if (fromNode == null) {
                fromNode = new GraphNode(nextNodeId++, firstPoint);
                nodes.add(fromNode);
            }

            // Find or create node for the last point
            GraphNode toNode = findNodeWithinTolerance(lastPoint);
            if (toNode == null) {
                toNode = new GraphNode(nextNodeId++, lastPoint);
                nodes.add(toNode);
            }

            // Compute edge length by summing Haversine distances along geometry
            double length = computeGeometryLength(route.points);

            // Create edge with full geometry
            GraphEdge edge = new GraphEdge(
                    route.osmId,
                    route.name,
                    fromNode,
                    toNode,
                    new ArrayList<>(route.points),
                    length,
                    route.highwayType
            );

            // Register edge with both nodes
            fromNode.addEdge(edge);
            if (fromNode != toNode) {
                toNode.addEdge(edge);
            }

            edges.add(edge);
        }
    }

    /**
     * Returns an unmodifiable view of all nodes in the graph.
     *
     * @return unmodifiable list of graph nodes
     */
    public List<GraphNode> getNodes() {
        return Collections.unmodifiableList(nodes);
    }

    /**
     * Returns an unmodifiable view of all edges in the graph.
     *
     * @return unmodifiable list of graph edges
     */
    public List<GraphEdge> getEdges() {
        return Collections.unmodifiableList(edges);
    }

    /**
     * Returns the number of nodes in the graph.
     *
     * @return node count
     */
    public int getNodeCount() {
        return nodes.size();
    }

    /**
     * Returns the number of edges in the graph.
     *
     * @return edge count
     */
    public int getEdgeCount() {
        return edges.size();
    }

    /**
     * Find all edges connected to a given node.
     * <p>
     * Delegates to {@link GraphNode#getEdges()}.
     *
     * @param node the node to query
     * @return list of edges adjacent to the node
     */
    public List<GraphEdge> getAdjacentEdges(GraphNode node) {
        return node.getEdges();
    }

    /**
     * Search existing nodes for one within the merge tolerance of the given position.
     *
     * @param position candidate position to search for
     * @return an existing node within tolerance, or null if none found
     */
    private GraphNode findNodeWithinTolerance(LatLon position) {
        for (GraphNode node : nodes) {
            if (GeoMath.distanceMeters(node.position, position) <= mergeToleranceMeters) {
                return node;
            }
        }
        return null;
    }

    /**
     * Compute the total length of a geometry by summing Haversine distances
     * between consecutive points.
     *
     * @param points the geometry points
     * @return total length in meters
     */
    private static double computeGeometryLength(List<LatLon> points) {
        double total = 0.0;
        for (int i = 1; i < points.size(); i++) {
            total += GeoMath.distanceMeters(points.get(i - 1), points.get(i));
        }
        return total;
    }

    /**
     * Simple data carrier to decouple from OsmWayRoute (which uses osmdroid GeoPoint).
     * <p>
     * The Android layer converts OsmWayRoute → RouteInput before building the graph.
     */
    public static class RouteInput {

        /** OSM way ID from the GPX route. */
        public final long osmId;

        /** Route name from the GPX route. */
        public final String name;

        /** All points in the route geometry (including endpoints). */
        public final List<LatLon> points;

        /** OSM highway classification (e.g., "path", "footway", "service"). Nullable. */
        public final String highwayType;

        /**
         * Creates a new route input.
         *
         * @param osmId       OSM way ID
         * @param name        route name
         * @param points      all points in the route geometry
         * @param highwayType OSM highway classification (nullable)
         */
        public RouteInput(long osmId, String name, List<LatLon> points, String highwayType) {
            this.osmId = osmId;
            this.name = name;
            this.points = points;
            this.highwayType = highwayType;
        }
    }

}
