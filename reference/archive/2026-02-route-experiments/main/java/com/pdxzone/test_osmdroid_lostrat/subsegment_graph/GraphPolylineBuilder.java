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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Builds polyline segments from an ordered list of {@link OrientedSegment}s,
 * skipping duplicate points at segment boundaries and breaking into separate
 * segments when there is a discontinuity (no shared boundary point).
 */
public final class GraphPolylineBuilder {

    private static final double COORD_EPS = 1e-9;

    /**
     * Builds continuous polyline segments from the given oriented segments.
     * When consecutive segments share a boundary point, they are joined into
     * the same polyline segment. When there is a gap (no shared boundary),
     * a new polyline segment is started — preventing phantom straight lines.
     *
     * @param orientedSegments ordered list from WalkedWayToSubsegmentMatcher
     * @return list of polyline segments; each segment is a continuous chain
     */
    public List<List<GeoPoint>> buildSegmented(List<OrientedSegment> orientedSegments) {
        List<List<GeoPoint>> result = new ArrayList<>();
        if (orientedSegments == null || orientedSegments.isEmpty()) {
            return result;
        }

        List<GeoPoint> current = new ArrayList<>();
        for (OrientedSegment os : orientedSegments) {
            List<GeoPoint> pts = os.segment.points;
            if (pts == null || pts.isEmpty()) continue;

            List<GeoPoint> oriented = os.reversed ? reversed(pts) : pts;

            if (current.isEmpty()) {
                // First segment or start of a new polyline segment
                current.addAll(oriented);
            } else {
                GeoPoint last = current.get(current.size() - 1);
                GeoPoint first = oriented.get(0);
                if (same(last.getLatitude(), last.getLongitude(),
                         first.getLatitude(), first.getLongitude())) {
                    // Continuous — append, skipping the duplicate boundary vertex
                    for (int i = 1; i < oriented.size(); i++) {
                        current.add(oriented.get(i));
                    }
                } else {
                    // Discontinuity — finish current segment, start a new one
                    result.add(current);
                    current = new ArrayList<>(oriented);
                }
            }
        }
        if (!current.isEmpty()) {
            result.add(current);
        }
        return result;
    }

    /**
     * Convenience method: flattens all segments into a single polyline.
     * Kept for backward compatibility. Gaps between disconnected segments
     * are preserved as-is (no phantom straight lines are inserted, but
     * callers that draw a single polyline will still see jumps).
     *
     * @deprecated Prefer {@link #buildSegmented(List)} to avoid stray lines.
     */
    public List<GeoPoint> build(List<OrientedSegment> orientedSegments) {
        List<GeoPoint> out = new ArrayList<>();
        for (List<GeoPoint> seg : buildSegmented(orientedSegments)) {
            out.addAll(seg);
        }
        return out;
    }

    private static List<GeoPoint> reversed(List<GeoPoint> pts) {
        List<GeoPoint> rev = new ArrayList<>(pts);
        Collections.reverse(rev);
        return rev;
    }

    private static boolean same(double lat1, double lon1, double lat2, double lon2) {
        return Math.abs(lat1 - lat2) < COORD_EPS && Math.abs(lon1 - lon2) < COORD_EPS;
    }
}
