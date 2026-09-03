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
 * A {@link SplitSegment} paired with a traversal direction flag.
 * When {@code reversed} is true, the segment's points should be
 * traversed from endNode to startNode (high vertex index to low).
 */
public final class OrientedSegment {

    public final SplitSegment segment;

    /** True if the walk traversed this segment opposite to the OSM way direction. */
    public final boolean reversed;

    public OrientedSegment(SplitSegment segment, boolean reversed) {
        this.segment = segment;
        this.reversed = reversed;
    }

    /** The terminus node where the walk entered this segment. */
    public TerminusNode entryNode() {
        return reversed ? segment.endNode : segment.startNode;
    }

    /** The terminus node where the walk exited this segment. */
    public TerminusNode exitNode() {
        return reversed ? segment.startNode : segment.endNode;
    }

    @Override
    public String toString() {
        return "Oriented{" + segment + (reversed ? " REV" : " FWD") + "}";
    }
}
