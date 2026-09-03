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

import java.util.Collections;
import java.util.List;

/**
 * An edge in the route graph representing an OSM way connecting two
 * {@link GraphNode}s.
 * <p>
 * Pure Java — no Android-specific imports. Each edge carries the OSM way's
 * identifier, name, full geometry (all intermediate points including endpoints),
 * and the total length in meters computed from the geometry.
 */
public class GraphEdge {

    /** OSM way ID from the GPX route. */
    public final long osmId;

    /** Route name from the GPX route. */
    public final String name;

    /** Start node. */
    public final GraphNode from;

    /** End node. */
    public final GraphNode to;

    /** Full polyline geometry including all intermediate points (unmodifiable). */
    public final List<LatLon> geometry;

    /** Total length in meters, computed by summing Haversine distances along geometry. */
    public final double lengthMeters;

    /** OSM highway classification (e.g., "path", "footway", "service"). Nullable. */
    public final String highwayType;

    /**
     * Creates a new graph edge.
     *
     * @param osmId        OSM way ID
     * @param name         route name
     * @param from         start node
     * @param to           end node
     * @param geometry     full polyline geometry (stored as unmodifiable copy)
     * @param lengthMeters total length in meters
     * @param highwayType  OSM highway classification (nullable)
     */
    public GraphEdge(long osmId, String name, GraphNode from, GraphNode to,
                     List<LatLon> geometry, double lengthMeters, String highwayType) {
        this.osmId = osmId;
        this.name = name;
        this.from = from;
        this.to = to;
        this.geometry = Collections.unmodifiableList(geometry);
        this.lengthMeters = lengthMeters;
        this.highwayType = highwayType;
    }

    /**
     * Returns the node at the other end of this edge.
     *
     * @param node one of the two endpoint nodes of this edge
     * @return the node at the opposite end
     * @throws IllegalArgumentException if the given node is neither {@code from} nor {@code to}
     */
    public GraphNode otherNode(GraphNode node) {
        if (node == from) {
            return to;
        } else if (node == to) {
            return from;
        } else {
            throw new IllegalArgumentException(
                    "Node " + node + " is not an endpoint of this edge (osmId=" + osmId + ")");
        }
    }

    @Override
    public String toString() {
        return "GraphEdge{osmId=" + osmId + ", name='" + name + "'"
                + ", from=" + from.id + ", to=" + to.id
                + ", lengthMeters=" + lengthMeters
                + ", highwayType=" + highwayType + "}";
    }
}
