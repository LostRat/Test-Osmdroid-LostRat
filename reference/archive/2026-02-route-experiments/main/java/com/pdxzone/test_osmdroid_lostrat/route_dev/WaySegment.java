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

import java.util.Collections;
import java.util.List;

/**
 * A segment of an OSM way between two vertex indices (inclusive).
 * Vertices are [lat, lon] arrays for compatibility with route_spec.
 */
public final class WaySegment {

    public final long wayId;
    public final int startVertexIndex;
    public final int endVertexIndex;
    /** Vertices from startVertexIndex to endVertexIndex inclusive; each double[] is [lat, lon]. */
    private final List<double[]> vertices;
    /** True if this segment is reversed from OSM source order (startIndex > endIndex originally). */
    private final boolean reversed;

    public WaySegment(long wayId, int startVertexIndex, int endVertexIndex, List<double[]> vertices) {
        this(wayId, startVertexIndex, endVertexIndex, vertices, startVertexIndex > endVertexIndex);
    }
    
    public WaySegment(long wayId, int startVertexIndex, int endVertexIndex, List<double[]> vertices, boolean reversed) {
        this.wayId = wayId;
        this.startVertexIndex = startVertexIndex;
        this.endVertexIndex = endVertexIndex;
        this.vertices = vertices == null ? Collections.emptyList() : vertices;
        this.reversed = reversed;
    }

    public List<double[]> getVertices() {
        return vertices;
    }
    
    /**
     * Returns true if this segment is reversed from the OSM source order.
     * This happens when the way was traversed backwards (e.g., "out and back" routes).
     */
    public boolean isReversed() {
        return reversed;
    }
    
    /**
     * Returns the first point of this segment in traversal order.
     */
    public double[] getFirstPoint() {
        return vertices.isEmpty() ? null : vertices.get(0);
    }
    
    /**
     * Returns the last point of this segment in traversal order.
     */
    public double[] getLastPoint() {
        return vertices.isEmpty() ? null : vertices.get(vertices.size() - 1);
    }
}
