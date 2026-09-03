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

import com.pdxzone.test_osmdroid_lostrat.replay.core.GeoMath;
import com.pdxzone.test_osmdroid_lostrat.replay.core.LatLon;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a single polyline from an ordered list of way segments, avoiding
 * duplicate points at segment boundaries. Segments are chained in list order
 * with no continuity check (you may get "teleport" jumps if segment order or
 * geometry is wrong; use a separate fix to filter or reorder segments).
 */
public final class RoutePolylineBuilder {

    private static final double COORD_EPS = 1e-9;
    
    /** Threshold in meters for detecting teleport jumps between segments. */
    private static final double TELEPORT_THRESHOLD_METERS = 1000.0;
    
    /**
     * Represents a detected teleport jump in the polyline.
     */
    public static final class TeleportJump {
        /** Index in the polyline where the teleport occurs (from this point). */
        public final int fromIndex;
        /** Index in the polyline where the teleport lands (to this point). */
        public final int toIndex;
        /** Distance in meters of the jump. */
        public final double distanceMeters;
        /** Segment index where the teleport occurs (between segments). */
        public final int segmentIndex;
        
        public TeleportJump(int fromIndex, int toIndex, double distanceMeters, int segmentIndex) {
            this.fromIndex = fromIndex;
            this.toIndex = toIndex;
            this.distanceMeters = distanceMeters;
            this.segmentIndex = segmentIndex;
        }
        
        @Override
        public String toString() {
            return String.format("TeleportJump{fromIndex=%d, toIndex=%d, distance=%.1fm, segmentIndex=%d}",
                    fromIndex, toIndex, distanceMeters, segmentIndex);
        }
    }

    /**
     * Builds a continuous polyline from the given segments in order.
     * At segment boundaries, the shared vertex is included only once.
     *
     * @param segments ordered list of way segments (from SegmentExtractor)
     * @return list of GeoPoints for the full route
     */
    public List<GeoPoint> buildPolyline(List<WaySegment> segments) {
        if (segments == null || segments.isEmpty()) {
            return new ArrayList<>();
        }

        List<GeoPoint> out = new ArrayList<>();
        for (WaySegment seg : segments) {
            List<double[]> verts = seg.getVertices();
            if (verts == null || verts.isEmpty()) continue;

            int start = 0;
            if (!out.isEmpty() && verts.size() >= 1) {
                GeoPoint last = out.get(out.size() - 1);
                double[] first = verts.get(0);
                if (same(last.getLatitude(), last.getLongitude(), first[0], first[1])) {
                    start = 1;
                }
            }

            for (int i = start; i < verts.size(); i++) {
                double[] v = verts.get(i);
                out.add(new GeoPoint(v[0], v[1]));
            }
        }

        return out;
    }
    
    /**
     * Detects teleport jumps in the polyline where consecutive points are more than
     * the threshold distance apart (default 1000m).
     *
     * @param polyline the polyline to check
     * @return list of detected teleport jumps, empty if none found
     */
    public List<TeleportJump> detectTeleports(List<GeoPoint> polyline) {
        return detectTeleports(polyline, TELEPORT_THRESHOLD_METERS);
    }
    
    /**
     * Detects teleport jumps in the polyline where consecutive points are more than
     * the specified threshold distance apart.
     *
     * @param polyline the polyline to check
     * @param thresholdMeters minimum distance to consider a teleport
     * @return list of detected teleport jumps, empty if none found
     */
    public List<TeleportJump> detectTeleports(List<GeoPoint> polyline, double thresholdMeters) {
        List<TeleportJump> teleports = new ArrayList<>();
        
        if (polyline == null || polyline.size() < 2) {
            return teleports;
        }
        
        for (int i = 0; i < polyline.size() - 1; i++) {
            GeoPoint from = polyline.get(i);
            GeoPoint to = polyline.get(i + 1);
            
            LatLon fromLatLon = new LatLon(from.getLatitude(), from.getLongitude());
            LatLon toLatLon = new LatLon(to.getLatitude(), to.getLongitude());
            
            double distance = GeoMath.distanceMeters(fromLatLon, toLatLon);
            
            if (distance > thresholdMeters) {
                teleports.add(new TeleportJump(i, i + 1, distance, -1));
            }
        }
        
        return teleports;
    }
    
    /**
     * Builds a polyline and detects teleport jumps, associating each jump with
     * the segment boundary where it occurs.
     *
     * @param segments ordered list of way segments
     * @return result containing both the polyline and detected teleports
     */
    public PolylineWithTeleports buildPolylineWithTeleportDetection(List<WaySegment> segments) {
        return buildPolylineWithTeleportDetection(segments, TELEPORT_THRESHOLD_METERS);
    }
    
    /**
     * Builds a polyline and detects teleport jumps, associating each jump with
     * the segment boundary where it occurs.
     *
     * @param segments ordered list of way segments
     * @param thresholdMeters minimum distance to consider a teleport
     * @return result containing both the polyline and detected teleports
     */
    public PolylineWithTeleports buildPolylineWithTeleportDetection(
            List<WaySegment> segments, double thresholdMeters) {
        
        if (segments == null || segments.isEmpty()) {
            return new PolylineWithTeleports(new ArrayList<>(), new ArrayList<>());
        }

        List<GeoPoint> out = new ArrayList<>();
        List<TeleportJump> teleports = new ArrayList<>();
        int segmentIndex = 0;
        
        for (WaySegment seg : segments) {
            List<double[]> verts = seg.getVertices();
            if (verts == null || verts.isEmpty()) continue;

            int start = 0;
            if (!out.isEmpty() && verts.size() >= 1) {
                GeoPoint last = out.get(out.size() - 1);
                double[] first = verts.get(0);
                
                // Check for teleport at segment boundary
                LatLon lastLatLon = new LatLon(last.getLatitude(), last.getLongitude());
                LatLon firstLatLon = new LatLon(first[0], first[1]);
                double distance = GeoMath.distanceMeters(lastLatLon, firstLatLon);
                
                if (distance > thresholdMeters) {
                    int fromIndex = out.size() - 1;
                    int toIndex = out.size(); // Will be the next point added
                    teleports.add(new TeleportJump(fromIndex, toIndex, distance, segmentIndex));
                }
                
                if (same(last.getLatitude(), last.getLongitude(), first[0], first[1])) {
                    start = 1;
                }
            }

            for (int i = start; i < verts.size(); i++) {
                double[] v = verts.get(i);
                out.add(new GeoPoint(v[0], v[1]));
            }
            
            segmentIndex++;
        }

        return new PolylineWithTeleports(out, teleports);
    }
    
    /**
     * Builds a polyline with automatic segment flipping to maintain continuity.
     * <p>
     * For each pair of adjacent segments, checks all 4 endpoint combinations:
     * <pre>
     *   prevEnd → currFirst   (neither flipped)
     *   prevEnd → currLast    (curr flipped)
     *   prevFirst → currFirst (prev flipped)
     *   prevFirst → currLast  (both flipped)
     * </pre>
     * Picks the combination with the shortest distance, flipping whichever
     * segment(s) are needed. The first segment's orientation is set by checking
     * which end is closer to the second segment's nearest end.
     *
     * @param segments ordered list of way segments
     * @return result containing polyline, teleports, and flip information
     */
    public PolylineWithTeleports buildPolylineWithAutoFlip(List<WaySegment> segments) {
        return buildPolylineWithAutoFlip(segments, TELEPORT_THRESHOLD_METERS);
    }
    
    /**
     * Builds a polyline with automatic segment flipping to maintain continuity.
     * See {@link #buildPolylineWithAutoFlip(List)} for algorithm details.
     *
     * @param segments ordered list of way segments
     * @param thresholdMeters minimum distance to consider a teleport
     * @return result containing polyline, teleports, and flip information
     */
    public PolylineWithTeleports buildPolylineWithAutoFlip(
            List<WaySegment> segments, double thresholdMeters) {
        
        if (segments == null || segments.isEmpty()) {
            return new PolylineWithTeleports(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        }

        // Determine flip state for each segment
        boolean[] flipped = resolveDirections(segments);
        
        // Build polyline using resolved directions
        List<GeoPoint> out = new ArrayList<>();
        List<TeleportJump> teleports = new ArrayList<>();
        List<SegmentFlip> flipRecords = new ArrayList<>();
        
        for (int si = 0; si < segments.size(); si++) {
            WaySegment seg = segments.get(si);
            List<double[]> verts = seg.getVertices();
            if (verts == null || verts.isEmpty()) continue;
            
            boolean flip = flipped[si];
            if (flip) {
                flipRecords.add(new SegmentFlip(si, seg.wayId,
                        "Flipped to match adjacent segment endpoints"));
            }
            
            // Check for teleport at boundary
            if (!out.isEmpty()) {
                GeoPoint last = out.get(out.size() - 1);
                double[] connectPt = flip ? verts.get(verts.size() - 1) : verts.get(0);
                double dist = dist(last.getLatitude(), last.getLongitude(), connectPt[0], connectPt[1]);
                if (dist > thresholdMeters) {
                    teleports.add(new TeleportJump(out.size() - 1, out.size(), dist, si));
                }
            }
            
            // Append vertices, skipping duplicate at boundary
            appendVertices(out, verts, flip);
        }

        return new PolylineWithTeleports(out, teleports, flipRecords);
    }
    
    /**
     * For each segment, decides whether it should be flipped so that adjacent
     * segments connect end-to-start with the shortest possible gap.
     * <p>
     * Algorithm:
     * <ol>
     *   <li>For the first segment, defer its orientation until we see the second.</li>
     *   <li>For each consecutive pair, evaluate all 4 endpoint combos and pick the shortest.</li>
     *   <li>Lock in the orientation of the earlier segment once decided.</li>
     * </ol>
     */
    private boolean[] resolveDirections(List<WaySegment> segments) {
        int n = segments.size();
        boolean[] flipped = new boolean[n];
        
        if (n <= 1) return flipped;
        
        // Decide first two segments together using 4-way check
        WaySegment seg0 = segments.get(0);
        WaySegment seg1 = segments.get(1);
        double[] s0First = first(seg0);
        double[] s0Last  = last(seg0);
        double[] s1First = first(seg1);
        double[] s1Last  = last(seg1);
        
        if (s0First == null || s0Last == null || s1First == null || s1Last == null) {
            return flipped;
        }
        
        // 4 combos: (prev flipped?, curr flipped?) → distance from prev-end to curr-start
        double d_ff = dist(s0Last[0],  s0Last[1],  s1First[0], s1First[1]); // neither
        double d_ft = dist(s0Last[0],  s0Last[1],  s1Last[0],  s1Last[1]);  // curr flipped
        double d_tf = dist(s0First[0], s0First[1], s1First[0], s1First[1]); // prev flipped
        double d_tt = dist(s0First[0], s0First[1], s1Last[0],  s1Last[1]);  // both flipped
        
        double best = d_ff;
        boolean flip0 = false, flip1 = false;
        
        if (d_ft < best) { best = d_ft; flip0 = false; flip1 = true; }
        if (d_tf < best) { best = d_tf; flip0 = true;  flip1 = false; }
        if (d_tt < best) { best = d_tt; flip0 = true;  flip1 = true; }
        
        flipped[0] = flip0;
        flipped[1] = flip1;
        
        // For remaining segments, the previous segment's orientation is locked.
        // Check 2 combos: current normal vs current flipped.
        for (int i = 2; i < n; i++) {
            WaySegment prev = segments.get(i - 1);
            WaySegment curr = segments.get(i);
            
            // Previous segment's effective end point
            double[] prevEnd = flipped[i - 1] ? first(prev) : last(prev);
            double[] currFirst = first(curr);
            double[] currLast  = last(curr);
            
            if (prevEnd == null || currFirst == null || currLast == null) continue;
            
            double dNormal  = dist(prevEnd[0], prevEnd[1], currFirst[0], currFirst[1]);
            double dFlipped = dist(prevEnd[0], prevEnd[1], currLast[0],  currLast[1]);
            
            flipped[i] = dFlipped < dNormal;
        }
        
        return flipped;
    }
    
    /**
     * Appends vertices from a segment to the output polyline, optionally reversed.
     * Skips the first point if it duplicates the last point already in the polyline.
     */
    private static void appendVertices(List<GeoPoint> out, List<double[]> verts, boolean flip) {
        if (flip) {
            int startIdx = verts.size() - 1;
            // Skip duplicate at boundary
            if (!out.isEmpty()) {
                GeoPoint last = out.get(out.size() - 1);
                double[] pt = verts.get(startIdx);
                if (same(last.getLatitude(), last.getLongitude(), pt[0], pt[1])) {
                    startIdx--;
                }
            }
            for (int i = startIdx; i >= 0; i--) {
                double[] v = verts.get(i);
                out.add(new GeoPoint(v[0], v[1]));
            }
        } else {
            int startIdx = 0;
            // Skip duplicate at boundary
            if (!out.isEmpty()) {
                GeoPoint last = out.get(out.size() - 1);
                double[] pt = verts.get(0);
                if (same(last.getLatitude(), last.getLongitude(), pt[0], pt[1])) {
                    startIdx = 1;
                }
            }
            for (int i = startIdx; i < verts.size(); i++) {
                double[] v = verts.get(i);
                out.add(new GeoPoint(v[0], v[1]));
            }
        }
    }
    
    /** First vertex of a segment (index 0). */
    private static double[] first(WaySegment seg) {
        List<double[]> v = seg.getVertices();
        return (v == null || v.isEmpty()) ? null : v.get(0);
    }
    
    /** Last vertex of a segment. */
    private static double[] last(WaySegment seg) {
        List<double[]> v = seg.getVertices();
        return (v == null || v.isEmpty()) ? null : v.get(v.size() - 1);
    }
    
    /** Haversine distance between two lat/lon points. */
    private static double dist(double lat1, double lon1, double lat2, double lon2) {
        return GeoMath.distanceMeters(new LatLon(lat1, lon1), new LatLon(lat2, lon2));
    }
    
    /**
     * Result of building a polyline with teleport detection.
     */
    public static final class PolylineWithTeleports {
        public final List<GeoPoint> polyline;
        public final List<TeleportJump> teleports;
        public final List<SegmentFlip> flips;
        
        public PolylineWithTeleports(List<GeoPoint> polyline, List<TeleportJump> teleports) {
            this(polyline, teleports, new ArrayList<>());
        }
        
        public PolylineWithTeleports(List<GeoPoint> polyline, List<TeleportJump> teleports, List<SegmentFlip> flips) {
            this.polyline = polyline;
            this.teleports = teleports;
            this.flips = flips;
        }
        
        public boolean hasTeleports() {
            return !teleports.isEmpty();
        }
        
        public boolean hasFlips() {
            return !flips.isEmpty();
        }
    }
    
    /**
     * Represents a segment that was flipped (reversed) to maintain continuity.
     */
    public static final class SegmentFlip {
        /** Index of the segment in the segment list. */
        public final int segmentIndex;
        /** OSM way ID. */
        public final long wayId;
        /** Reason for the flip. */
        public final String reason;
        
        public SegmentFlip(int segmentIndex, long wayId, String reason) {
            this.segmentIndex = segmentIndex;
            this.wayId = wayId;
            this.reason = reason;
        }
        
        @Override
        public String toString() {
            return String.format("SegmentFlip{segmentIndex=%d, wayId=%d, reason=%s}",
                    segmentIndex, wayId, reason);
        }
    }

    private static boolean same(double lat1, double lon1, double lat2, double lon2) {
        return Math.abs(lat1 - lat2) < COORD_EPS && Math.abs(lon1 - lon2) < COORD_EPS;
    }
}
