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

/**
 * Represents one contiguous run of track points along an OSM way.
 * Used as output of Step 1 (WayTraversalIdentifier). Multiple runs on the same way
 * produce multiple WalkedWay instances (ordered by firstTrkptIndex).
 */
public final class WalkedWay {

    /** OSM way ID. */
    public final long osmId;

    /** Length in meters traversed along this way in this run. */
    public final double totalTraversedMeters;

    /** First track point index (inclusive) in this run. */
    public final int firstTrkptIndex;

    /** Last track point index (inclusive) in this run. */
    public final int lastTrkptIndex;

    /** Start vertex index on the way (inclusive). -1 if unknown. */
    public final int startVertexIndex;

    /** End vertex index on the way (inclusive). -1 if unknown. */
    public final int endVertexIndex;

    public WalkedWay(long osmId, double totalTraversedMeters, int firstTrkptIndex, int lastTrkptIndex,
                     int startVertexIndex, int endVertexIndex) {
        this.osmId = osmId;
        this.totalTraversedMeters = totalTraversedMeters;
        this.firstTrkptIndex = firstTrkptIndex;
        this.lastTrkptIndex = lastTrkptIndex;
        this.startVertexIndex = startVertexIndex;
        this.endVertexIndex = endVertexIndex;
    }

    @Override
    public String toString() {
        return "WalkedWay{osmId=" + osmId + ", totalTraversedMeters=" + totalTraversedMeters
                + ", firstTrkptIndex=" + firstTrkptIndex + ", lastTrkptIndex=" + lastTrkptIndex
                + ", startVertexIndex=" + startVertexIndex + ", endVertexIndex=" + endVertexIndex + "}";
    }
}
