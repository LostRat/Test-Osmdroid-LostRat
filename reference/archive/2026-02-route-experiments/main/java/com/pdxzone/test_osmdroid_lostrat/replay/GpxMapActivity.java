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

import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.pdxzone.test_osmdroid_lostrat.R;
import com.pdxzone.test_osmdroid_lostrat.replay.core.LatLon;
import com.pdxzone.test_osmdroid_lostrat.replay.core.RouteGraph;
import com.pdxzone.test_osmdroid_lostrat.route_dev.GpxToRouteSpecConverter;
import com.pdxzone.test_osmdroid_lostrat.route_dev.RouteDevConfig;
import com.pdxzone.test_osmdroid_lostrat.route_dev.RouteSpecResult;
import com.pdxzone.test_osmdroid_lostrat.subsegment_graph.GraphRouteConverter;

import org.osmdroid.config.Configuration;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.gestures.OneFingerZoomOverlay;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;

/**
 * Activity that displays GPS track points and OSM way route geometries on an osmdroid MapView.
 * <p>
 * Loads a GPX file via {@link GpxTestHarness} (using the same asset path as
 * {@link GpxReplayActivity}), draws the track and routes using overlay managers,
 * builds a {@link RouteGraph} from the parsed routes, and auto-centers the map
 * on the track bounding box.
 * <p>
 * Provides FAB toggle buttons for independently controlling track and route visibility.
 * <p>
 * When {@link MockGpsState} is active (replay playing from {@link GpxReplayActivity}),
 * this activity acts as a location listener: it polls the current mock location and
 * shows a marker on the map at that position.
 * <p>
 * Route Selection Feature:
 * <ul>
 *   <li>Tap a walkable (green) line to select it (turns yellow) and show OSM info</li>
 *   <li>Use Include FAB to add selected line to route (green with black border)</li>
 *   <li>Use Exclude FAB to remove an IN_ROUTE line from the route</li>
 *   <li>Use Deselect FAB to clear the current selection</li>
 * </ul>
 * <p>
 * Keeps the screen awake for 1 minute after any interaction (map touch, FAB tap).
 */
public class GpxMapActivity extends AppCompatActivity {

    private static final String TAG = "GpxMapActivity";
    private static final String GPX_FILE_PATH = "tracks/tracks_YESTERDAY_20260207_194319_PlusOSM_V2.gpx";
    private static final long MOCK_LOCATION_POLL_MS = 500L;
    private static final long KEEP_AWAKE_MS = 60_000L;

    private MapView mapView;
    private GpxTestHarness harness;
    private TrackOverlayManager trackManager;
    private RouteOverlayManager routeManager;
    private RouteGraph routeGraph;

    /** Marker showing current replay (mock) position when MockGpsState is active. */
    private Marker replayLocationMarker;
    private Handler mockLocationHandler;
    private Handler keepAwakeHandler;
    private final Runnable keepAwakeReleaseRunnable = () ->
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    private final Runnable mockLocationPollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!MockGpsState.active) {
                removeReplayMarker();
                mockLocationHandler.postDelayed(this, MOCK_LOCATION_POLL_MS);
                return;
            }
            Location loc = MockGpsState.currentLocation;
            if (loc != null) {
                GeoPoint point = new GeoPoint(loc.getLatitude(), loc.getLongitude());
                if (replayLocationMarker == null) {
                    replayLocationMarker = new Marker(mapView);
                    replayLocationMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                    replayLocationMarker.setTitle("Replay position");
                    mapView.getOverlays().add(replayLocationMarker);
                }
                replayLocationMarker.setPosition(point);
                mapView.invalidate();
            } else {
                removeReplayMarker();
            }
            mockLocationHandler.postDelayed(this, MOCK_LOCATION_POLL_MS);
        }
    };

    // Selection UI components
    private LinearLayout selectionFabPanel;
    private FloatingActionButton fabInclude;
    private FloatingActionButton fabExclude;
    private FloatingActionButton fabDeselect;
    private TextView routeInfoText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gpx_map);

        // Configure osmdroid (follow MainActivity patterns)
        Configuration.getInstance().setUserAgentValue(getPackageName());

        // Initialize MapView
        mapView = findViewById(R.id.mapView);
        mapView.setTilesScaledToDpi(true);
        mapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.ALWAYS);
        mapView.getOverlays().add(new OneFingerZoomOverlay());
        mapView.setMultiTouchControls(true);
        mapView.setOnTouchListener((v, event) -> {
            keepAwakeForInteraction();
            return false;
        });

        // Load GPX data
        harness = new GpxTestHarness();
        try {
            InputStream is = getAssets().open(GPX_FILE_PATH);
            harness.loadGpx(is);
        } catch (Exception e) {
            Log.e(TAG, "Failed to load GPX file: " + GPX_FILE_PATH, e);
            Toast.makeText(this, "Error loading GPX file: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // Create overlay managers and draw overlays
        trackManager = new TrackOverlayManager(mapView);
        trackManager.drawTrack(harness.getTrackPoints());

        routeManager = new RouteOverlayManager(mapView);
        routeManager.drawRoutes(harness.getRoutes());

        // Build RouteGraph from parsed routes (convert OsmWayRoute → RouteInput)
        List<RouteGraph.RouteInput> routeInputs = new ArrayList<>();
        for (GpxTestHarness.OsmWayRoute route : harness.getRoutes()) {
            List<LatLon> points = new ArrayList<>();
            for (GeoPoint gp : route.points) {
                points.add(new LatLon(gp.getLatitude(), gp.getLongitude()));
            }
            routeInputs.add(new RouteGraph.RouteInput(route.osmId, route.name, points, route.highwayType));
        }
        routeGraph = new RouteGraph(routeInputs, 10.0);
        Log.i(TAG, "RouteGraph built: " + routeGraph.getNodeCount() + " nodes, "
                + routeGraph.getEdgeCount() + " edges");

        // Wire route selection UI (FABs and listener; selection is in RouteOverlayManager)
        initSelectionUI();

        // Auto-center map on bounding box
        autoCenterMap(harness);

        // Wire FAB click listeners
        FloatingActionButton fabToggleTrack = findViewById(R.id.fabToggleTrack);
        fabToggleTrack.setOnClickListener(v -> {
            keepAwakeForInteraction();
            trackManager.toggleVisibility();
        });

        FloatingActionButton fabToggleRoutes = findViewById(R.id.fabToggleRoutes);
        fabToggleRoutes.setOnClickListener(v -> {
            keepAwakeForInteraction();
            routeManager.toggleVisibility();
        });

        FloatingActionButton fabBuildRoute = findViewById(R.id.fabBuildRoute);
        fabBuildRoute.setOnClickListener(v -> {
            keepAwakeForInteraction();
            buildAndDisplayRoute();
        });

        mockLocationHandler = new Handler(Looper.getMainLooper());
        keepAwakeHandler = new Handler(Looper.getMainLooper());
    }

    /**
     * Wires route selection UI: listener on RouteOverlayManager and FAB handlers.
     * Selection state (selected line, route lines) is held in RouteOverlayManager; tap on a walkable line selects it.
     */
    private void initSelectionUI() {
        routeManager.setSelectionListener(new RouteOverlayManager.SelectionListener() {
            @Override
            public void onSelectionChanged(TappablePolyline selectedLine) {
                updateSelectionUI();
            }

            @Override
            public void onRouteChanged(Set<TappablePolyline> routeLines) {
                updateRouteInfo();
            }
        });

        selectionFabPanel = findViewById(R.id.selectionFabPanel);
        fabInclude = findViewById(R.id.fabInclude);
        fabExclude = findViewById(R.id.fabExclude);
        fabDeselect = findViewById(R.id.fabDeselect);
        routeInfoText = findViewById(R.id.routeInfoText);

        fabInclude.setOnClickListener(v -> {
            keepAwakeForInteraction();
            routeManager.includeSelected();
            Toast.makeText(this, "Line added to route", Toast.LENGTH_SHORT).show();
        });

        fabExclude.setOnClickListener(v -> {
            keepAwakeForInteraction();
            routeManager.excludeSelected();
            Toast.makeText(this, "Line removed from route", Toast.LENGTH_SHORT).show();
        });

        fabDeselect.setOnClickListener(v -> {
            keepAwakeForInteraction();
            routeManager.deselectCurrent();
        });

        updateSelectionUI();
        updateRouteInfo();
    }

    /**
     * Updates the selection FAB panel visibility and button states based on current selection.
     */
    private void updateSelectionUI() {
        TappablePolyline selected = routeManager.getSelectedLine();
        boolean hasSelection = selected != null;
        boolean isInRoute = hasSelection && routeManager.isInRoute(selected);
        
        // Show/hide the entire selection panel
        selectionFabPanel.setVisibility(hasSelection ? View.VISIBLE : View.GONE);
        
        if (hasSelection) {
            // Show Include button only if line is NOT already in route
            fabInclude.setVisibility(isInRoute ? View.GONE : View.VISIBLE);
            
            // Show Exclude button only if line IS in route
            fabExclude.setVisibility(isInRoute ? View.VISIBLE : View.GONE);
            
            // Deselect is always visible when there's a selection
            fabDeselect.setVisibility(View.VISIBLE);
        }
    }

    /**
     * Updates the route info text showing count of lines in route.
     */
    private void updateRouteInfo() {
        int count = routeManager.getRouteLineCount();
        if (count > 0) {
            routeInfoText.setVisibility(View.VISIBLE);
            routeInfoText.setText("Route: " + count + " line" + (count != 1 ? "s" : ""));
        } else {
            routeInfoText.setVisibility(View.GONE);
        }
    }

    /**
     * Runs both route pipelines on a background thread. Draws the orange line as soon as
     * the orange converter finishes; then runs the slow graph converter and draws the green
     * line when that finishes (so the orange line appears within seconds, not after 1+ minute).
     */
    private void buildAndDisplayRoute() {
        if (harness == null) {
            Toast.makeText(this, "No GPX data loaded", Toast.LENGTH_SHORT).show();
            return;
        }
        Log.i(TAG, "buildAndDisplayRoute: starting background task");
        Toast.makeText(this, "Building route…", Toast.LENGTH_SHORT).show();

        Executors.newSingleThreadExecutor().execute(() -> {
            RouteDevConfig config = new RouteDevConfig()
                    .setSnapMeters(40.0)
                    .setMinTraversalMeters(50.0)
                    .setPreservePace(false);

            Log.i(TAG, "buildAndDisplayRoute: running orange converter");
            RouteSpecResult result = new GpxToRouteSpecConverter().convert(harness, config);
            Log.i(TAG, "buildAndDisplayRoute: orange done, polyline size=" + result.polyline.size());

            // Draw orange line immediately so user sees it while graph builds (graph can take 1+ min)
            final RouteSpecResult orangeResult = result;
            runOnUiThread(() -> {
                try {
                    if (orangeResult.polyline.isEmpty()) {
                        Toast.makeText(this, "No route built (no walked ways ≥ 50 m)", Toast.LENGTH_LONG).show();
                        return;
                    }
                    Log.i(TAG, "buildAndDisplayRoute: drawing orange polyline");
                    trackManager.drawBuiltRoute(orangeResult.polyline);
                    Toast.makeText(this, "Orange route: " + orangeResult.polyline.size() + " pts; building graph route…", Toast.LENGTH_SHORT).show();
                } catch (Throwable t) {
                    Log.e(TAG, "buildAndDisplayRoute: orange draw failed", t);
                }
            });

            RouteSpecResult graphResult = null;
            try {
                Log.i(TAG, "buildAndDisplayRoute: running graph converter (background)");
                graphResult = new GraphRouteConverter().convert(harness, config);
                Log.i(TAG, "buildAndDisplayRoute: graph done, polyline size=" + graphResult.polyline.size());
            } catch (Throwable t) {
                Log.w(TAG, "buildAndDisplayRoute: graph failed", t);
            }

            final RouteSpecResult finalGraphResult = graphResult;
            runOnUiThread(() -> {
                try {
                    if (finalGraphResult != null && !finalGraphResult.polylineSegments.isEmpty()) {
                        Log.i(TAG, "buildAndDisplayRoute: drawing purple polyline segments");
                        trackManager.drawBuiltRouteGraph(finalGraphResult.polylineSegments);
                        Toast.makeText(this, "Graph route: " + finalGraphResult.polyline.size()
                                + " pts in " + finalGraphResult.polylineSegments.size()
                                + " segment(s) (purple)", Toast.LENGTH_SHORT).show();
                    }
                    Log.i(TAG, "buildAndDisplayRoute: finished");
                } catch (Throwable t) {
                    Log.e(TAG, "buildAndDisplayRoute: green draw failed", t);
                }
            });
        });
    }

    /**
     * Keeps the screen awake for {@link #KEEP_AWAKE_MS} after any interaction.
     * Resets the timer on each call.
     */
    private void keepAwakeForInteraction() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        keepAwakeHandler.removeCallbacks(keepAwakeReleaseRunnable);
        keepAwakeHandler.postDelayed(keepAwakeReleaseRunnable, KEEP_AWAKE_MS);
    }

    /**
     * Removes the replay position marker from the map if present.
     */
    private void removeReplayMarker() {
        if (replayLocationMarker != null) {
            mapView.getOverlays().remove(replayLocationMarker);
            replayLocationMarker = null;
            mapView.invalidate();
        }
    }

    /**
     * Computes a bounding box from track points (or route points if no track)
     * and zooms the map to fit.
     *
     * @param harness the loaded GPX test harness
     */
    private void autoCenterMap(GpxTestHarness harness) {
        double minLat = Double.MAX_VALUE;
        double maxLat = -Double.MAX_VALUE;
        double minLon = Double.MAX_VALUE;
        double maxLon = -Double.MAX_VALUE;
        boolean hasPoints = false;

        // Try track points first
        List<Location> trackPoints = harness.getTrackPoints();
        if (trackPoints != null && !trackPoints.isEmpty()) {
            for (Location loc : trackPoints) {
                minLat = Math.min(minLat, loc.getLatitude());
                maxLat = Math.max(maxLat, loc.getLatitude());
                minLon = Math.min(minLon, loc.getLongitude());
                maxLon = Math.max(maxLon, loc.getLongitude());
            }
            hasPoints = true;
        }

        // Fall back to route points if no track points
        if (!hasPoints) {
            List<GpxTestHarness.OsmWayRoute> routes = harness.getRoutes();
            if (routes != null && !routes.isEmpty()) {
                for (GpxTestHarness.OsmWayRoute route : routes) {
                    for (GeoPoint gp : route.points) {
                        minLat = Math.min(minLat, gp.getLatitude());
                        maxLat = Math.max(maxLat, gp.getLatitude());
                        minLon = Math.min(minLon, gp.getLongitude());
                        maxLon = Math.max(maxLon, gp.getLongitude());
                    }
                    hasPoints = true;
                }
            }
        }

        if (hasPoints) {
            BoundingBox bbox = new BoundingBox(maxLat, maxLon, minLat, minLon);
            mapView.post(() -> mapView.zoomToBoundingBox(bbox, true, 50));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
        mockLocationHandler.post(mockLocationPollRunnable);
        keepAwakeForInteraction();
    }

    @Override
    protected void onPause() {
        super.onPause();
        mockLocationHandler.removeCallbacks(mockLocationPollRunnable);
        keepAwakeHandler.removeCallbacks(keepAwakeReleaseRunnable);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        removeReplayMarker();
        mapView.onPause();
    }
}
