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

/**
 * A point where one or more SplitSegments terminate.
 * May be an intersection (shared by 2+ segments from different original ways)
 * or an orphan endpoint (the natural start/end of an original way).
 * <p>
 * Identity is by {@code id} — two segments meeting at the same physical
 * point hold a reference to the same TerminusNode instance (or at minimum
 * the same {@code id}).
 */
public final class TerminusNode {

    /** Unique identifier, assigned during the splitting phase. */
    public final int id;

    public final double lat;
    public final double lon;

    /**
     * True if this terminus was produced from an intersection
     * (i.e., two or more original OSM ways share this point).
     * False if it is simply the natural start or end of a way
     * that doesn't coincide with any other way.
     */
    public final boolean isIntersection;

    public TerminusNode(int id, double lat, double lon, boolean isIntersection) {
        this.id = id;
        this.lat = lat;
        this.lon = lon;
        this.isIntersection = isIntersection;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TerminusNode)) return false;
        return id == ((TerminusNode) o).id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return "TerminusNode{id=" + id
                + (isIntersection ? ", INTERSECTION" : ", ENDPOINT")
                + ", (" + lat + ", " + lon + ")}";
    }
}
