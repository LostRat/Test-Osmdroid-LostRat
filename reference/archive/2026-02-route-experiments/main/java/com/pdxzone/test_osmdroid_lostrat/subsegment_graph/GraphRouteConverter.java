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

import android.util.Log;

import com.pdxzone.test_osmdroid_lostrat.replay.GpxTestHarness;
import com.pdxzone.test_osmdroid_lostrat.route_dev.RouteDevConfig;
import com.pdxzone.test_osmdroid_lostrat.route_dev.RouteSpecResult;
import com.pdxzone.test_osmdroid_lostrat.route_dev.WayTraversalIdentifier;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Facade for the graph-based route pipeline. Converts GPX (track + routes)
 * into a route polyline by pre-splitting ways at intersections and matching
 * walked ways to split segments. Returns a {@link RouteSpecResult}-compatible
 * result for dual display with the original pipeline.
 */
public final class GraphRouteConverter {

    /**
     * Runs the graph-based pipeline and returns a route spec result.
     * Uses {@link WayTraversalIdentifier} from route_dev for walked ways,
     * then builds a {@link SubsegmentGraph}, matches walked ways to segments,
     * and builds the polyline. No intersection extension or connector insertion.
     *
     * @param harness parsed GPX (track points and rte routes)
     * @param config  snap distance, min traversal length
     * @return result with polyline and empty segments list (graph segments are not exposed as WaySegment)
     */
    private static final String TAG = "GraphRouteConverter";

    public RouteSpecResult convert(GpxTestHarness harness, RouteDevConfig config) {
        if (harness == null || config == null) {
            return new RouteSpecResult(null, new ArrayList<>(), new ArrayList<>(), null);
        }

        List<android.location.Location> trackPoints = harness.getTrackPoints();
        List<GpxTestHarness.OsmWayRoute> routes = harness.getRoutes();
        if (trackPoints == null) trackPoints = new ArrayList<>();
        if (routes == null) routes = new ArrayList<>();

        Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId = new HashMap<>();
        for (GpxTestHarness.OsmWayRoute r : routes) {
            routesByWayId.put(r.osmId, r);
        }

        Log.i(TAG, "convert: identifying walked ways (" + trackPoints.size() + " trkpts, " + routes.size() + " routes)");
        WayTraversalIdentifier identifier = new WayTraversalIdentifier();
        List<com.pdxzone.test_osmdroid_lostrat.route_dev.WalkedWay> walkedWays = identifier.identifyWalkedWays(
                trackPoints, routes, config.snapMeters, config.minTraversalMeters);
        Log.i(TAG, "convert: walked ways=" + walkedWays.size());

        Log.i(TAG, "convert: splitting " + routesByWayId.size() + " ways");
        SubsegmentGraph graph = WaySplitter.split(routesByWayId);
        Log.i(TAG, "convert: graph built, nodes=" + graph.getAllNodes().size() + " segments=" + graph.getAllSegments().size());

        Log.i(TAG, "convert: matching walked ways to graph segments");
        WalkedWayToSubsegmentMatcher matcher = new WalkedWayToSubsegmentMatcher();
        List<OrientedSegment> segments = matcher.match(walkedWays, graph);
        Log.i(TAG, "convert: matched segments=" + segments.size());

        Log.i(TAG, "convert: building polyline");
        GraphPolylineBuilder builder = new GraphPolylineBuilder();
        List<List<GeoPoint>> polylineSegments = builder.buildSegmented(segments);
        // Flatten for backward-compatible single polyline field
        List<GeoPoint> polyline = new ArrayList<>();
        for (List<GeoPoint> seg : polylineSegments) {
            polyline.addAll(seg);
        }
        Log.i(TAG, "convert: polyline size=" + polyline.size()
                + " in " + polylineSegments.size() + " continuous segment(s)");

        return new RouteSpecResult(
                null,
                polyline,
                Collections.emptyList(),
                null,
                Collections.emptyList(),
                polylineSegments);
    }
}
