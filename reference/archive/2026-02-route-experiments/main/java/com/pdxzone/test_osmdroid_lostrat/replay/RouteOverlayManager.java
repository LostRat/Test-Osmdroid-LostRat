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

import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.DefaultOverlayManager;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Manages OSM way route polyline overlays on an osmdroid MapView.
 * <p>
 * Creates one polyline per {@link GpxTestHarness.OsmWayRoute}, color-coded by walkability:
 * green for walkable highway types, red for non-walkable or null.
 * Tracks the selected line and the set of lines included in the route; selection is
 * triggered by tap or long-press on a walkable line (polyline's onLongPress/onClickDefault).
 */
public class RouteOverlayManager implements TappablePolyline.PolylineSelectionHandler {

    private final MapView mapView;
    private final List<Polyline> routePolylines = new ArrayList<>();
    private final Map<Polyline, Long> polylineToOsmId = new HashMap<>();
    private boolean visible = true;

    /** Currently selected line (yellow), or null. */
    private TappablePolyline selectedLine = null;
    /** Lines included in the route (green with black border). */
    private final Set<TappablePolyline> routeLines = new HashSet<>();

    /**
     * Listener for selection/route changes so the UI can update FAB visibility and route info.
     */
    public interface SelectionListener {
        void onSelectionChanged(TappablePolyline selectedLine);
        void onRouteChanged(Set<TappablePolyline> routeLines);
    }
    private SelectionListener selectionListener;

    /**
     * Creates a new RouteOverlayManager for the given MapView.
     *
     * @param mapView the osmdroid MapView to manage overlays on
     */
    public RouteOverlayManager(MapView mapView) {
        this.mapView = mapView;
    }

    /**
     * Creates and adds polylines for all routes, color-coded by walkability.
     * <p>
     * Each {@link GpxTestHarness.OsmWayRoute} is rendered as a polyline with 4px width.
     * Walkable highway types (as determined by {@link HighwayTypes#isWalkable(String)})
     * are drawn in green (0xFF4CAF50); non-walkable or null highway types are drawn in red.
     * The osmId of each route is stored for later lookup via {@link #getOsmIdForPolyline(Polyline)}.
     * If routes is null or empty, this method does nothing (no-op).
     *
     * @param routes the list of OSM way routes to draw
     */
    public void drawRoutes(List<GpxTestHarness.OsmWayRoute> routes) {
        if (routes == null || routes.isEmpty()) {
            return;
        }

        for (GpxTestHarness.OsmWayRoute route : routes) {
            // Create tappable polyline; selection is automatic via onLongPress/onClickDefault (handler passed in constructor)
            TappablePolyline polyline = new TappablePolyline(mapView, this, route.osmId, route.name, route.highwayType);
            polyline.setPoints(route.points);
            polyline.setEnabled(true);

            routePolylines.add(polyline);
            polylineToOsmId.put(polyline, route.osmId);

            mapView.getOverlayManager().add(polyline);
            assignToInteractiveLayer(polyline);
            polyline.updateVisuals();
        }

        mapView.invalidate();
    }

    /**
     * Sets the listener for selection and route changes (e.g. to update FABs and route info text).
     */
    public void setSelectionListener(SelectionListener listener) {
        this.selectionListener = listener;
    }

    @Override
    public void onPolylineSelected(TappablePolyline polyline) {
        // Only walkable lines can be selected (yellow) and added to route; others still respond to tap/long-press (info)
        if (polyline.isWalkable()) {
            selectLine(polyline);
        }
    }

    /**
     * Selects a polyline (tap on a walkable line). Previous selection is cleared.
     */
    public void selectLine(TappablePolyline polyline) {
        if (polyline == null) return;
        if (selectedLine == polyline) {
            deselectCurrent();
            return;
        }
        if (selectedLine != null && selectedLine.getSelectionState() == SelectionState.SELECTED) {
            selectedLine.setSelectionState(SelectionState.DEFAULT);
        }
        selectedLine = polyline;
        if (polyline.getSelectionState() != SelectionState.IN_ROUTE) {
            polyline.setSelectionState(SelectionState.SELECTED);
        }
        mapView.invalidate();
        notifySelectionChanged();
    }

    /**
     * Clears the current selection (selected line returns to DEFAULT unless IN_ROUTE).
     */
    public void deselectCurrent() {
        if (selectedLine != null) {
            if (selectedLine.getSelectionState() == SelectionState.SELECTED) {
                selectedLine.setSelectionState(SelectionState.DEFAULT);
            }
            selectedLine = null;
            notifySelectionChanged();
        }
    }

    /**
     * Adds the currently selected line to the route (IN_ROUTE) and clears selection.
     */
    public void includeSelected() {
        if (selectedLine == null) return;
        selectedLine.setSelectionState(SelectionState.IN_ROUTE);
        routeLines.add(selectedLine);
        selectedLine = null;
        mapView.invalidate();
        notifySelectionChanged();
        notifyRouteChanged();
    }

    /**
     * Removes the currently selected line from the route and clears selection.
     */
    public void excludeSelected() {
        if (selectedLine == null) return;
        selectedLine.setSelectionState(SelectionState.DEFAULT);
        routeLines.remove(selectedLine);
        selectedLine = null;
        mapView.invalidate();
        notifySelectionChanged();
        notifyRouteChanged();
    }

    public TappablePolyline getSelectedLine() {
        return selectedLine;
    }

    public int getRouteLineCount() {
        return routeLines.size();
    }

    public Set<TappablePolyline> getRouteLines() {
        return new HashSet<>(routeLines);
    }

    public boolean isInRoute(TappablePolyline polyline) {
        return routeLines.contains(polyline);
    }

    private void notifySelectionChanged() {
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(selectedLine);
        }
    }

    private void notifyRouteChanged() {
        if (selectionListener != null) {
            selectionListener.onRouteChanged(new HashSet<>(routeLines));
        }
    }

    /**
     * Assign polyline to INTERACTIVE_CONTENT layer for tap support.
     * Required for osmdroid-lostrat's DefaultOverlayManager layering system.
     */
    private void assignToInteractiveLayer(Polyline polyline) {
        if (mapView.getOverlayManager() instanceof DefaultOverlayManager) {
            DefaultOverlayManager manager = (DefaultOverlayManager) mapView.getOverlayManager();
            manager.assignOverlayToLayer(polyline, DefaultOverlayManager.OverlayLayer.INTERACTIVE_CONTENT);
        }
    }

    /**
     * Toggles all route polylines visibility.
     * <p>
     * If the routes are currently visible, they will be hidden; if hidden, they will be shown.
     * The map display is refreshed immediately after toggling.
     *
     * @return the new visibility state ({@code true} if now visible, {@code false} if now hidden)
     */
    public boolean toggleVisibility() {
        if (routePolylines.isEmpty()) {
            return false;
        }

        visible = !visible;
        for (Polyline polyline : routePolylines) {
            polyline.setVisible(visible);
        }
        mapView.invalidate();
        return visible;
    }

    /**
     * Removes all route polylines from the map.
     * <p>
     * After calling this method, all polyline references and osmId mappings are cleared.
     * The map display is refreshed immediately.
     */
    public void clear() {
        if (!routePolylines.isEmpty()) {
            selectedLine = null;
            routeLines.clear();
            for (Polyline polyline : routePolylines) {
                mapView.getOverlayManager().remove(polyline);
            }
            routePolylines.clear();
            polylineToOsmId.clear();
            mapView.invalidate();
            notifySelectionChanged();
            notifyRouteChanged();
        }
    }

    /**
     * Gets the osmId associated with a specific polyline overlay.
     *
     * @param polyline the polyline to look up
     * @return the osmId associated with the polyline, or -1 if not found
     */
    public long getOsmIdForPolyline(Polyline polyline) {
        Long osmId = polylineToOsmId.get(polyline);
        return osmId != null ? osmId : -1;
    }
    
    /**
     * Gets all TappablePolyline instances managed by this manager.
     * <p>
     * Useful for tests or external code that needs to reference route polylines.
     *
     * @return A new list containing all TappablePolyline instances
     */
    public List<TappablePolyline> getTappablePolylines() {
        List<TappablePolyline> tappables = new ArrayList<>();
        for (Polyline polyline : routePolylines) {
            if (polyline instanceof TappablePolyline) {
                tappables.add((TappablePolyline) polyline);
            }
        }
        return tappables;
    }
}
