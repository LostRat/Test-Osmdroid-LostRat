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
package com.pdxzone.test_osmdroid_lostrat.subsegment_graph;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Graph of pre-split OSM way segments. Nodes are {@link TerminusNode}s,
 * edges are {@link SplitSegment}s. Supports lookup by way ID and by
 * segment endpoints for matching walked ways to segments.
 */
public final class SubsegmentGraph {

    private static final String NODE_KEY_FORMAT = "%.7f,%.7f";

    private final Map<Integer, TerminusNode> nodesById;
    private final List<SplitSegment> segments;
    private final Map<Integer, List<SplitSegment>> adjacency;
    private final Map<String, TerminusNode> keyToNode;
    private final Map<Long, List<SplitSegment>> segmentsByWayId;

    public SubsegmentGraph(Map<Integer, TerminusNode> nodesById,
                          List<SplitSegment> segments,
                          Map<Integer, List<SplitSegment>> adjacency) {
        this(nodesById, segments, adjacency, null);
    }

    public SubsegmentGraph(Map<Integer, TerminusNode> nodesById,
                          List<SplitSegment> segments,
                          Map<Integer, List<SplitSegment>> adjacency,
                          Map<String, TerminusNode> keyToNode) {
        this.nodesById = nodesById != null ? new HashMap<>(nodesById) : new HashMap<>();
        this.segments = segments != null ? new ArrayList<>(segments) : new ArrayList<>();
        this.adjacency = adjacency != null ? new HashMap<>(adjacency) : new HashMap<>();
        this.keyToNode = keyToNode != null ? new HashMap<>(keyToNode) : new HashMap<>();

        Map<Long, List<SplitSegment>> byWay = new HashMap<>();
        for (SplitSegment seg : this.segments) {
            byWay.computeIfAbsent(seg.originalOsmId, k -> new ArrayList<>()).add(seg);
        }
        this.segmentsByWayId = byWay;
    }

    public TerminusNode getNode(int nodeId) {
        return nodesById.get(nodeId);
    }

    public List<SplitSegment> getAllSegments() {
        return new ArrayList<>(segments);
    }

    public List<TerminusNode> getAllNodes() {
        return new ArrayList<>(nodesById.values());
    }

    public List<SplitSegment> getConnectedSegments(int nodeId) {
        List<SplitSegment> list = adjacency.get(nodeId);
        return list != null ? new ArrayList<>(list) : new ArrayList<>();
    }

    /** All segments that belong to the given original OSM way ID. */
    public List<SplitSegment> getSegmentsByWayId(long wayId) {
        List<SplitSegment> list = segmentsByWayId.get(wayId);
        return list != null ? new ArrayList<>(list) : new ArrayList<>();
    }

    /**
     * Finds a segment on the given way that connects the two terminus nodes
     * (in either order). Returns null if none.
     */
    public SplitSegment findSegment(long wayId, TerminusNode nodeA, TerminusNode nodeB) {
        if (nodeA == null || nodeB == null) return null;
        for (SplitSegment seg : segments) {
            if (seg.originalOsmId != wayId) continue;
            if ((seg.startNode.id == nodeA.id && seg.endNode.id == nodeB.id)
                    || (seg.startNode.id == nodeB.id && seg.endNode.id == nodeA.id)) {
                return seg;
            }
        }
        return null;
    }

    /**
     * Finds the terminus node at the given location (rounded to 7 decimal places).
     * Used by the matcher to map vertex indices to graph nodes.
     */
    public TerminusNode findNodeAtLocation(double lat, double lon) {
        String key = String.format(Locale.US, NODE_KEY_FORMAT, lat, lon);
        return keyToNode.get(key);
    }
}
