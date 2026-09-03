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
package com.pdxzone.test_osmdroid_lostrat.replay;

import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;

import com.google.android.material.snackbar.Snackbar;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polyline;

import java.util.List;

/**
 * A polyline that carries OSM metadata and supports three-state selection for route building.
 * <p>
 * Selection states:
 * <ul>
 *   <li>DEFAULT - Normal green line (walkable) or red (non-walkable)</li>
 *   <li>SELECTED - Yellow line, candidate for route inclusion (tap or long-press to select)</li>
 *   <li>IN_ROUTE - Green line with black border, confirmed part of route</li>
 * </ul>
 */
public class TappablePolyline extends Polyline {

    // Color constants
    private static final int COLOR_DEFAULT_WALKABLE = 0xFF4CAF50;  // Green
    private static final int COLOR_DEFAULT_NON_WALKABLE = Color.RED;
    private static final int COLOR_SELECTED = 0xFFFFC107;           // Amber/Yellow
    private static final int COLOR_IN_ROUTE = 0xFF4CAF50;           // Green (same as default)
    private static final int COLOR_BORDER = Color.BLACK;
    
    // Width constants
    private static final float WIDTH_DEFAULT = 12.0f;
    private static final float WIDTH_BORDER = 24.0f;  // Thicker for border effect

    private final MapView mapView;
    private final long osmId;
    private final String name;
    private final String highwayType;
    private final boolean walkable;
    private String properties;
    
    private SelectionState selectionState = SelectionState.DEFAULT;
    private Polyline borderPolyline;  // For IN_ROUTE black border effect

    /** Handler for selection (tap/long-press on walkable line). Set in constructor by RouteOverlayManager. */
    private final PolylineSelectionHandler selectionHandler;

    /**
     * Called by the manager when this polyline is tapped or long-pressed (walkable only).
     */
    public interface PolylineSelectionHandler {
        void onPolylineSelected(TappablePolyline polyline);
    }

    public TappablePolyline(MapView mapView, PolylineSelectionHandler selectionHandler,
                            long osmId, String name, String highwayType) {
        super(mapView);
        this.mapView = mapView;
        this.selectionHandler = selectionHandler;
        this.osmId = osmId;
        this.name = name != null ? name : "";
        this.highwayType = highwayType != null ? highwayType : "";
        this.walkable = isWalkableType(this.highwayType);
        this.properties = "";
        setInfoWindow(null);
    }

    /**
     * Returns true if the highway type is walkable (can be selected for route building).
     */
    private boolean isWalkableType(String type) {
        if (type == null) return false;
        String lower = type.toLowerCase();
        return lower.equals("path") || lower.equals("footway") || 
               lower.equals("track") || lower.equals("steps") ||
               lower.equals("cycleway") || lower.equals("bridleway") || 
               lower.equals("pedestrian");
    }

    public long getOsmId() {
        return osmId;
    }

    public String getName() {
        return name;
    }

    public String getHighwayType() {
        return highwayType;
    }
    
    public boolean isWalkable() {
        return walkable;
    }

    public String getProperties() {
        return properties;
    }

    public void setProperties(String properties) {
        this.properties = properties != null ? properties : "";
    }
    
    /**
     * Gets the current selection state of this polyline.
     */
    public SelectionState getSelectionState() {
        return selectionState;
    }
    
    /**
     * Sets the selection state and updates visual appearance.
     * @param state The new selection state
     */
    public void setSelectionState(SelectionState state) {
        if (this.selectionState == state) return;
        this.selectionState = state;
        updateVisuals();
    }
    
    /**
     * Updates the visual appearance based on current selection state.
     */
    public void updateVisuals() {
        switch (selectionState) {
            case DEFAULT:
                setDefaultAppearance();
                removeBorderPolyline();
                break;
            case SELECTED:
                setSelectedAppearance();
                removeBorderPolyline();
                break;
            case IN_ROUTE:
                setInRouteAppearance();
                addBorderPolyline();
                break;
        }
        mapView.invalidate();
    }
    
    private void setDefaultAppearance() {
        int color = walkable ? COLOR_DEFAULT_WALKABLE : COLOR_DEFAULT_NON_WALKABLE;
        getOutlinePaint().setColor(color);
        getOutlinePaint().setStrokeWidth(WIDTH_DEFAULT);
    }
    
    private void setSelectedAppearance() {
        getOutlinePaint().setColor(COLOR_SELECTED);
        getOutlinePaint().setStrokeWidth(WIDTH_DEFAULT);
    }
    
    private void setInRouteAppearance() {
        getOutlinePaint().setColor(COLOR_IN_ROUTE);
        getOutlinePaint().setStrokeWidth(WIDTH_DEFAULT);
    }
    
    /**
     * Creates and adds a black border polyline behind this polyline for IN_ROUTE state.
     */
    private void addBorderPolyline() {
        if (borderPolyline != null) return;  // Already exists
        
        List<GeoPoint> points = getPoints();
        if (points == null || points.isEmpty()) return;
        
        borderPolyline = new Polyline(mapView);
        borderPolyline.setPoints(points);
        borderPolyline.getOutlinePaint().setColor(COLOR_BORDER);
        borderPolyline.getOutlinePaint().setStrokeWidth(WIDTH_BORDER);
        borderPolyline.setVisible(true);
        // Keep enabled so drawWithLayers renders it (isHierarchyEnabled check).
        // It won't steal taps because it has no click listener and no info window,
        // and we don't assign it to INTERACTIVE_CONTENT layer.
        borderPolyline.setInfoWindow(null);
        
        // Insert border at a lower index so it renders behind the main line
        int mainIndex = mapView.getOverlayManager().indexOf(this);
        if (mainIndex >= 0) {
            mapView.getOverlayManager().add(mainIndex, borderPolyline);
        } else {
            mapView.getOverlayManager().add(borderPolyline);
        }
        // Do NOT assign border to INTERACTIVE_CONTENT - it would steal long-press from the main line
    }
    
    /**
     * Removes the border polyline if it exists.
     */
    private void removeBorderPolyline() {
        if (borderPolyline != null) {
            mapView.getOverlayManager().remove(borderPolyline);
            borderPolyline = null;
        }
    }

    @Override
    public void setVisible(boolean visible) {
        super.setVisible(visible);
        if (borderPolyline != null) {
            borderPolyline.setVisible(visible);
        }
    }

    @Override
    public boolean onClickDefault(Polyline polyline, MapView mapView, GeoPoint eventPos) {
        showInfoSnackbar(mapView);
        return true;
    }

    @Override
    public boolean onLongPress(MotionEvent event, MapView mapView) {
        // osmdroid's onLongPress (from Overlay) fires for ALL overlays with no hit-detection.
        // onSingleTapConfirmed (in PolyOverlayWithIW) does hit-detection via getCloseTo().
        // We replicate that same proximity check here so only the pressed polyline responds.
        GeoPoint pressedPoint = (GeoPoint) mapView.getProjection()
                .fromPixels((int) event.getX(), (int) event.getY(), null);
        double tolerance = Math.max(
                getOutlinePaint().getStrokeWidth() * mDensity,
                10.0  // minimum 10px buffer, same as osmdroid's onSingleTapConfirmed
        );
        if (!isCloseTo(pressedPoint, tolerance, mapView)) {
            return false;  // Not near this polyline, let other overlays handle it
        }

        if (walkable && selectionHandler != null) {
            selectionHandler.onPolylineSelected(this);
            return true;
        }
        if (!walkable) {
            showInfoSnackbar(mapView);
            return true;
        }
        return super.onLongPress(event, mapView);
    }

    private void showInfoSnackbar(MapView view) {
        String osmDownloadDate = "";
        snackBarProps(view, properties, highwayType, name, osmId, osmDownloadDate);
    }

    /**
     * Shows a Snackbar with OSM tag/value style info (highway type, name, osm id, optional props and download date).
     */
    public static void snackBarProps(View view, String props, String highwayType, String name,
                                    long osmId, String osmDownloadDate) {
        if (props == null || props.isEmpty()) {
            props = "";
        }
        String props2 = props.replaceAll("\",\"", "\"\n\"");
        props2 = props2.replaceAll("\"", "");
        props2 = props2.replaceAll("=>", "  ->  ");

        if (name == null) {
            name = "";
        }
        if (highwayType == null) {
            highwayType = "";
        }

        if (name.isEmpty()) {
            props2 = highwayType + "\n" + props2;
        } else {
            props2 = highwayType + "  ->  " + name + "\n" + props2;
        }

        props2 = props2 + "\nOSM id    " + osmId;
        props2 = "            ( OSM:  TAG  ->  VALUE )\n" + props2;

        if (osmDownloadDate != null && !osmDownloadDate.isEmpty()) {
            props2 = props2 + "\n         OSM download date: " + osmDownloadDate;
        }

        Snackbar.make(view, props2, Snackbar.LENGTH_INDEFINITE)
                .setAction("OK", v -> {})
                .setTextMaxLines(30)
                .show();
    }
}
