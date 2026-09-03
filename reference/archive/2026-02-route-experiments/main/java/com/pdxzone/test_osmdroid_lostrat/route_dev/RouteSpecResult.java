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

import org.osmdroid.util.GeoPoint;

import java.util.Collections;
import java.util.List;

/**
 * Result of converting GPX track + routes to a route spec.
 * TrailBind RouteDefinition can be added later via an adapter.
 */
public final class RouteSpecResult {

    /** TrailBind route definition; null if adapter not used. */
    public final Object route;

    /** Full route polyline for display or mock replay. */
    public final List<GeoPoint> polyline;

    /** Ordered way segments (building blocks of the route). */
    public final List<WaySegment> segments;

    /** Refined track points (snapped to route with pace); null unless preservePace was true. */
    public final List<SnappedTrackPoint> refinedTrack;
    
    /** Detected teleport jumps in the polyline; empty if none found. */
    public final List<RoutePolylineBuilder.TeleportJump> teleports;

    /**
     * Segmented polyline: each inner list is a continuous chain of points.
     * Gaps between segments represent discontinuities (no phantom straight lines).
     * Empty if the pipeline doesn't produce segmented output.
     */
    public final List<List<GeoPoint>> polylineSegments;

    public RouteSpecResult(Object route, List<GeoPoint> polyline, List<WaySegment> segments,
                           List<SnappedTrackPoint> refinedTrack) {
        this(route, polyline, segments, refinedTrack, Collections.emptyList());
    }
    
    public RouteSpecResult(Object route, List<GeoPoint> polyline, List<WaySegment> segments,
                           List<SnappedTrackPoint> refinedTrack, 
                           List<RoutePolylineBuilder.TeleportJump> teleports) {
        this(route, polyline, segments, refinedTrack, teleports, Collections.emptyList());
    }

    public RouteSpecResult(Object route, List<GeoPoint> polyline, List<WaySegment> segments,
                           List<SnappedTrackPoint> refinedTrack,
                           List<RoutePolylineBuilder.TeleportJump> teleports,
                           List<List<GeoPoint>> polylineSegments) {
        this.route = route;
        this.polyline = polyline == null ? Collections.emptyList() : polyline;
        this.segments = segments == null ? Collections.emptyList() : segments;
        this.refinedTrack = refinedTrack;
        this.teleports = teleports == null ? Collections.emptyList() : teleports;
        this.polylineSegments = polylineSegments == null ? Collections.emptyList() : polylineSegments;
    }
    
    /**
     * Returns true if the route has detected teleport jumps (segment ordering issues).
     */
    public boolean hasTeleports() {
        return !teleports.isEmpty();
    }

    /**
     * A track point snapped to the route polyline, with optional timestamp for pace preservation.
     */
    public static final class SnappedTrackPoint {
        public final double lat;
        public final double lon;
        public final double ele;
        /** Timestamp (ms since epoch); 0 if not set. */
        public final long timestampMs;

        public SnappedTrackPoint(double lat, double lon, double ele, long timestampMs) {
            this.lat = lat;
            this.lon = lon;
            this.ele = ele;
            this.timestampMs = timestampMs;
        }
    }
}
