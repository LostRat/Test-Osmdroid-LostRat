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
 *
 * This file includes contributions from AI coding assistants.
 */
package com.pdxzone.test_osmdroid_lostrat.replay;

import android.graphics.Color;
import android.location.Location;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.DefaultOverlayManager;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages the GPS track polyline overlay on an osmdroid MapView.
 * <p>
 * Creates a blue polyline from a list of {@link Location} objects and provides
 * methods to toggle visibility and clear the overlay.
 */
public class TrackOverlayManager {

    private static final float TRACK_WIDTH = 6.0f;
    private static final int TRACK_COLOR = Color.BLUE;

    /** Built-route polyline (from route_dev pipeline): orange, slightly thicker. */
    private static final float BUILT_ROUTE_WIDTH = 8.0f;
    private static final int BUILT_ROUTE_COLOR = 0xFFFF9800; // Material orange

    /** Graph-based route polyline (from subsegment_graph pipeline): purple, fat. */
    private static final float GRAPH_ROUTE_WIDTH = 12.0f;
    private static final int GRAPH_ROUTE_COLOR = 0xFF9C27B0; // Material purple

    private final MapView mapView;
    private Polyline trackPolyline;
    private Polyline builtRoutePolyline;
    private List<Polyline> builtRouteGraphPolylines = new ArrayList<>();

    /**
     * Creates a new TrackOverlayManager for the given MapView.
     *
     * @param mapView the osmdroid MapView to manage overlays on
     */
    public TrackOverlayManager(MapView mapView) {
        this.mapView = mapView;
    }

    /**
     * Creates and adds the track polyline from a list of Location objects.
     * <p>
     * Converts each {@link Location} to a {@link GeoPoint}, creates a blue polyline
     * with 6px width, and adds it to the map overlays. If trackPoints is null or empty,
     * this method does nothing (no-op).
     *
     * @param trackPoints the list of GPS track points to draw
     */
    public void drawTrack(List<Location> trackPoints) {
        if (trackPoints == null || trackPoints.isEmpty()) {
            return;
        }

        // Convert Locations to GeoPoints
        List<GeoPoint> geoPoints = new ArrayList<>(trackPoints.size());
        for (Location loc : trackPoints) {
            geoPoints.add(new GeoPoint(loc.getLatitude(), loc.getLongitude()));
        }

        // Create and style the polyline
        trackPolyline = new Polyline();
        trackPolyline.setPoints(geoPoints);
        trackPolyline.getOutlinePaint().setColor(TRACK_COLOR);
        trackPolyline.getOutlinePaint().setStrokeWidth(TRACK_WIDTH);

        // Add to map and refresh
        mapView.getOverlays().add(trackPolyline);
        mapView.invalidate();
    }

    /**
     * Draws the built-route polyline (from GpxToRouteSpecConverter). Orange line, above track.
     * Call this after building the route. If a built route already exists, it is replaced.
     *
     * @param points polyline from {@link com.pdxzone.test_osmdroid_lostrat.route_dev.RouteSpecResult#polyline}
     */
    public void drawBuiltRoute(List<GeoPoint> points) {
        clearBuiltRoute();
        if (points == null || points.isEmpty()) {
            return;
        }
        builtRoutePolyline = new Polyline();
        builtRoutePolyline.setPoints(new ArrayList<>(points));
        builtRoutePolyline.getOutlinePaint().setColor(BUILT_ROUTE_COLOR);
        builtRoutePolyline.getOutlinePaint().setStrokeWidth(BUILT_ROUTE_WIDTH);
        mapView.getOverlayManager().add(builtRoutePolyline);
        assignToInteractiveLayer(builtRoutePolyline);
        mapView.invalidate();
    }

    /**
     * Removes the built-route polyline from the map.
     */
    public void clearBuiltRoute() {
        if (builtRoutePolyline != null) {
            mapView.getOverlayManager().remove(builtRoutePolyline);
            builtRoutePolyline = null;
            mapView.invalidate();
        }
    }

    /**
     * Draws the graph-based route as multiple polyline segments (from GraphRouteConverter).
     * Purple line. Each segment is a continuous chain; gaps between segments are not drawn.
     * Call after building the route. If a graph route already exists, it is replaced.
     *
     * @param segments list of continuous polyline segments
     */
    public void drawBuiltRouteGraph(List<List<GeoPoint>> segments) {
        clearBuiltRouteGraph();
        if (segments == null || segments.isEmpty()) {
            return;
        }
        for (List<GeoPoint> seg : segments) {
            if (seg == null || seg.isEmpty()) continue;
            Polyline polyline = new Polyline();
            polyline.setPoints(new ArrayList<>(seg));
            polyline.getOutlinePaint().setColor(GRAPH_ROUTE_COLOR);
            polyline.getOutlinePaint().setStrokeWidth(GRAPH_ROUTE_WIDTH);
            mapView.getOverlayManager().add(polyline);
            assignToInteractiveLayer(polyline);
            builtRouteGraphPolylines.add(polyline);
        }
        mapView.invalidate();
    }

    /**
     * Removes the graph-based built-route polylines from the map.
     */
    public void clearBuiltRouteGraph() {
        for (Polyline p : builtRouteGraphPolylines) {
            mapView.getOverlayManager().remove(p);
        }
        builtRouteGraphPolylines.clear();
        mapView.invalidate();
    }

    /**
     * Toggles the built-route polyline visibility. No-op if no built route.
     *
     * @return true if built route is now visible, false if hidden or not present
     */
    public boolean toggleBuiltRouteVisibility() {
        if (builtRoutePolyline == null) return false;
        boolean newVisibility = !builtRoutePolyline.isVisible();
        builtRoutePolyline.setVisible(newVisibility);
        mapView.invalidate();
        return newVisibility;
    }

    /**
     * Toggles the track polyline visibility.
     * <p>
     * If the polyline is currently visible, it will be hidden; if hidden, it will be shown.
     * The map display is refreshed immediately after toggling.
     *
     * @return the new visibility state ({@code true} if now visible, {@code false} if now hidden)
     */
    public boolean toggleVisibility() {
        if (trackPolyline == null) {
            return false;
        }

        boolean newVisibility = !trackPolyline.isVisible();
        trackPolyline.setVisible(newVisibility);
        mapView.invalidate();
        return newVisibility;
    }

    /**
     * Removes the track polyline from the map.
     * <p>
     * After calling this method, the polyline reference is set to null.
     * The map display is refreshed immediately.
     */
    /**
     * Assign polyline to INTERACTIVE_CONTENT layer so it is drawn.
     * Required for osmdroid-lostrat's DefaultOverlayManager layering system.
     */
    private void assignToInteractiveLayer(Polyline polyline) {
        if (mapView.getOverlayManager() instanceof DefaultOverlayManager) {
            DefaultOverlayManager manager = (DefaultOverlayManager) mapView.getOverlayManager();
            manager.assignOverlayToLayer(polyline, DefaultOverlayManager.OverlayLayer.INTERACTIVE_CONTENT);
        }
    }

    /**
     * Removes both track and built-route polylines (including graph route).
     */
    public void clear() {
        if (trackPolyline != null) {
            mapView.getOverlays().remove(trackPolyline);
            trackPolyline = null;
        }
        clearBuiltRoute();
        clearBuiltRouteGraph();
        mapView.invalidate();
    }
}
