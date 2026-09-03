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

import org.osmdroid.util.GeoPoint;

import java.util.Collections;
import java.util.List;

/**
 * A contiguous piece of a single OSM way, bounded at both ends by a
 * {@link TerminusNode}. Produced by splitting every included OSM way
 * at every intersection.
 * <p>
 * After splitting, no segment contains an interior intersection —
 * intersections exist only at {@code startNode} and {@code endNode}.
 * This is a graph edge for polyline building (and suitable for Dijkstra).
 * <p>
 * Footways are typically bidirectional.
 */
public final class SplitSegment {

    /** Original OSM way this segment was cut from. */
    public final long originalOsmId;

    /** Human-readable name (may be null). */
    public final String wayName;

    /** OSM highway tag value, e.g. "footway", "path" (may be null). */
    public final String highwayType;

    /** Terminus at the start of the point list. */
    public final TerminusNode startNode;

    /** Terminus at the end of the point list. */
    public final TerminusNode endNode;

    /**
     * Ordered geometry from startNode to endNode (inclusive).
     * Always has size >= 2. Unmodifiable.
     */
    public final List<GeoPoint> points;

    /**
     * Elevation values parallel to {@code points}.
     * Same size as {@code points}, or null if elevation data is unavailable.
     */
    public final List<Double> elevations;

    /** Haversine length in meters, pre-computed for routing weight. */
    public final double lengthMeters;

    /** 0-based index of this segment within its parent OSM way. */
    public final int segmentIndex;

    /** Total number of segments produced from the parent OSM way. */
    public final int segmentCount;

    /** Start vertex index in the parent OSM way's point list (inclusive). */
    public final int startVertexIndex;

    /** End vertex index in the parent OSM way's point list (inclusive). */
    public final int endVertexIndex;

    public SplitSegment(long originalOsmId,
                        String wayName,
                        String highwayType,
                        TerminusNode startNode,
                        TerminusNode endNode,
                        List<GeoPoint> points,
                        List<Double> elevations,
                        double lengthMeters,
                        int segmentIndex,
                        int segmentCount,
                        int startVertexIndex,
                        int endVertexIndex) {
        this.originalOsmId = originalOsmId;
        this.wayName = wayName;
        this.highwayType = highwayType;
        this.startNode = startNode;
        this.endNode = endNode;
        this.points = points != null ? Collections.unmodifiableList(points) : Collections.emptyList();
        this.elevations = elevations != null
                ? Collections.unmodifiableList(elevations) : null;
        this.lengthMeters = lengthMeters;

        if (startVertexIndex > endVertexIndex) {
            throw new IllegalArgumentException(
                    "startVertexIndex (" + startVertexIndex + ") > endVertexIndex (" + endVertexIndex + ")");
        }
        if (segmentIndex < 0 || segmentIndex >= segmentCount) {
            throw new IllegalArgumentException(
                    "segmentIndex (" + segmentIndex + ") out of range [0, " + segmentCount + ")");
        }
        this.segmentIndex = segmentIndex;
        this.segmentCount = segmentCount;
        this.startVertexIndex = startVertexIndex;
        this.endVertexIndex = endVertexIndex;
    }

    /**
     * Returns the terminus at the other end from the given node.
     * Useful during traversal and polyline building.
     */
    public TerminusNode opposite(TerminusNode from) {
        if (from.id == startNode.id) return endNode;
        if (from.id == endNode.id) return startNode;
        throw new IllegalArgumentException(
                "Node " + from.id + " is not a terminus of this segment");
    }

    @Override
    public String toString() {
        return "SplitSegment{osmId=" + originalOsmId
                + ", seg=" + segmentIndex + "/" + segmentCount
                + ", vtx=[" + startVertexIndex + "," + endVertexIndex + "]"
                + ", " + startNode.id + " -> " + endNode.id
                + ", pts=" + points.size()
                + ", len=" + String.format("%.1f", lengthMeters) + "m}";
    }
}
