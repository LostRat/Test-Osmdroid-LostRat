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
 * A node in the route graph representing a geographic point where route
 * endpoints meet or intersect.
 * <p>
 * Pure Java — no Android-specific imports. Each node has a unique sequential ID,
 * a geographic position, and a list of adjacent edges.
 */
public class GraphNode {

    /** Auto-assigned sequential ID. */
    public final long id;

    /** Geographic position of this node. */
    public final LatLon position;

    /** Adjacent edges (mutable during graph construction). */
    private final List<GraphEdge> edges;

    /**
     * Creates a new graph node.
     *
     * @param id       unique sequential identifier
     * @param position geographic position
     */
    public GraphNode(long id, LatLon position) {
        this.id = id;
        this.position = position;
        this.edges = new ArrayList<>();
    }

    /**
     * Returns an unmodifiable view of the edges adjacent to this node.
     *
     * @return unmodifiable list of adjacent edges
     */
    public List<GraphEdge> getEdges() {
        return Collections.unmodifiableList(edges);
    }

    /**
     * Adds an edge to this node's adjacency list.
     *
     * @param edge the edge to add
     */
    public void addEdge(GraphEdge edge) {
        edges.add(edge);
    }

    @Override
    public String toString() {
        return "GraphNode{id=" + id + ", position=" + position + ", edges=" + edges.size() + "}";
    }
}
