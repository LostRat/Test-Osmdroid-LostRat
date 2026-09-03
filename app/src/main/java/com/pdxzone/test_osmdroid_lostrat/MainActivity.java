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
package com.pdxzone.test_osmdroid_lostrat;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import com.google.android.material.snackbar.Snackbar;

import androidx.annotation.NonNull;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import com.pdxzone.test_osmdroid_lostrat.mapsforge.MapsForgeTileCacheHelper;
import com.pdxzone.test_osmdroid_lostrat.gpxreplay.TrackReplayActivity;

import org.mapsforge.map.android.rendertheme.AssetsRenderTheme;
import org.mapsforge.map.rendertheme.XmlRenderTheme;
import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.MapTileProviderArray;
import org.osmdroid.tileprovider.MapTileProviderBasic;
import org.osmdroid.tileprovider.modules.IArchiveFile;
import org.osmdroid.tileprovider.modules.MBTilesFileArchive;
import org.osmdroid.tileprovider.modules.MapTileFileArchiveProvider;
import org.osmdroid.tileprovider.modules.MapTileModuleProviderBase;
import org.osmdroid.tileprovider.tilesource.ITileSource;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.gestures.OneFingerZoomOverlay;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.mapsforge.MapsForgeTileSource;
import org.osmdroid.mapsforge.MapsForgeTileProvider;
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver;


import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_PERMISSIONS_REQUEST_CODE = 1;
    private MapView mapView;
    private IMapController mapController;
    private MyLocationNewOverlay locationOverlay;
    private File portlandMap;
    private File forestParkMap;
    MapsForgeTileSource fromFiles;
    MapsForgeTileProvider forge;
    private List<Polyline> gpxTracks = new java.util.ArrayList<>();

    private int minZoom = 2;
    private int maxZoom = 21;

    private File geopackageDb;

    private List<Overlay> geopackageFeatureOverlays = new ArrayList<>();
    private boolean geopackageLayersVisible = true;

    private enum MapSource {
        ONLINE_MAPNIK,
        OFFLINE_PORTLAND,
        OFFLINE_FOREST_PARK,
        ONLINE_USGS_TOPO,
        GEOPACKAGE_TEST
    }

    private enum GpxColorStyle {
        GREEN_TO_BLUE,
        BLUE_TO_RED,
        RED_TO_GREEN
    }

    private MapSource currentMapSource = MapSource.OFFLINE_PORTLAND;
    private GpxColorStyle currentGpxColorStyle = GpxColorStyle.GREEN_TO_BLUE;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Initializes MapsForge graphics + osmdroid DisplayDensityManager (required before MapsForgeTileSource).
        MapsForgeTileSource.createInstance(this.getApplication());

        // Handle edge-to-edge display
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            int statusBarHeight = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            int navigationBarHeight = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            v.setPadding(0, statusBarHeight, 0, navigationBarHeight);
            return insets;
        });

        setContentView(R.layout.activity_main);

        Configuration.getInstance().setUserAgentValue(getPackageName());

        portlandMap = copyAssetToInternalStorage("maps/portland-202502.map", "portland-202502.map");
        forestParkMap = copyAssetToInternalStorage("mbtiles/ForestPark-z15-202306.mbtiles", "ForestPark-z15-202306.mbtiles");
        geopackageDb = copyAssetToInternalStorage("geopackages/test_roads.gpkg", "test_roads.gpkg");


        if (portlandMap == null || forestParkMap == null) {
            Snackbar.make(findViewById(android.R.id.content), "Error copying map file", Snackbar.LENGTH_LONG).show();
            return;
        }

        mapView = findViewById(R.id.map);
        mapController = mapView.getController();

        mapView.setTilesScaledToDpi(true);
        mapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.ALWAYS);
        mapView.getOverlays().add(new OneFingerZoomOverlay());
        mapView.setMultiTouchControls(true);
        mapView.setZoomLevel(16D);

        locationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(this), mapView);
        mapView.getOverlays().add(this.locationOverlay);

        CopyrightOverlay copyrightOverlay = new CopyrightOverlay(this);
        mapView.getOverlays().add(copyrightOverlay);
        mapView.addMapListener(new org.osmdroid.events.DelayedMapListener(new org.osmdroid.events.MapListener() {
            public boolean onZoom(final org.osmdroid.events.ZoomEvent e) {
                Log.i("MAIN", "onZoom: " + e.toString());
//                mapView.postDelayed(() -> {
//                    if (mapView.getTileProvider() != null) {
//                        mapView.getTileProvider().clearTileCache();
//                        mapView.invalidate();
//                    }
//                }, 100);
                return false;
//                return true;
            }

            public boolean onScroll(final org.osmdroid.events.ScrollEvent e) {
                Log.i("MAIN", "onScroll: " + e.toString());
//                mapView.postDelayed(() -> {
//                    if (mapView.getTileProvider() != null) {
//                        mapView.getTileProvider().clearTileCache();
//                        mapView.invalidate();
//                    }
//                }, 200);
                return false;
//                return true;
            }
        }, 300));

        requestLocationPermissions();

        FloatingActionButton fabCenterMap = findViewById(R.id.fab_center_map);
        fabCenterMap.setOnClickListener(v -> centerMap());

        FloatingActionButton fabToggleMap = findViewById(R.id.fab_toggle_map);
        fabToggleMap.setOnClickListener(v -> toggleMapSource());
        fabToggleMap.setOnLongClickListener(v -> {
            showMapSourceSelectionDialog();
            return true;
        });

        FloatingActionButton fabToggleGpx = findViewById(R.id.fab_toggle_gpx);
        fabToggleGpx.setOnClickListener(v -> toggleGpxTrack());
        fabToggleGpx.setOnLongClickListener(v -> {
            showGpxColorSelectionDialog();
            return true;
        });

        FloatingActionButton fabToggleGeopackage = findViewById(R.id.fab_toggle_geopackage);
        fabToggleGeopackage.setOnClickListener(v -> toggleGeopackageLayers());
        fabToggleGeopackage.setOnLongClickListener(v -> {
            flashGeopackageLayers(5, 200);
            return true;
        });

        FloatingActionButton fabReplay = findViewById(R.id.fab_replay);
        fabReplay.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, TrackReplayActivity.class));
        });

        drawGpxTrack();
        switchToCurrentMapSource();
        restoreMapState();
    }

    private void toggleGpxTrack() {
        if (gpxTracks.isEmpty()) {
            Snackbar.make(mapView, "No GPX track loaded", Snackbar.LENGTH_SHORT).show();
            return;
        }

        // Always draw the debug box when toggling
        drawDebugBoundingBox();

        // Check if GPX track is visible in viewport
        boolean inViewport = isGpxTrackInViewport();
        Log.d("MAIN", "toggleGpxTrack: inViewport=" + inViewport);

        if (!inViewport) {
            // Track not visible - center on it
            java.util.List<GeoPoint> allPoints = new java.util.ArrayList<>();
            for (Polyline track : gpxTracks) {
                allPoints.addAll(track.getActualPoints());
            }
            
            com.pdxzone.test_osmdroid_lostrat.util.BoundingBox box = 
                com.pdxzone.test_osmdroid_lostrat.util.GPXBoundingBoxUtil.computeBoundingBox(allPoints);
            
            if (box != null) {
                double centerLat = box.getCenterLatitude();
                double centerLon = box.getCenterLongitude();
                Log.d("MAIN", "toggleGpxTrack: centering on " + centerLat + ", " + centerLon);
                
                GeoPoint center = new GeoPoint(centerLat, centerLon);
                
                // Use setCenter (not animateTo) - this is what works!
                mapController.setCenter(center);
                locationOverlay.disableFollowLocation();
                mapView.invalidate();
                
                Snackbar.make(mapView, "Centering on GPX Track", Snackbar.LENGTH_SHORT).show();
            } else {
                Log.e("MAIN", "toggleGpxTrack: box is NULL!");
                Snackbar.make(mapView, "Error computing GPX bounds", Snackbar.LENGTH_SHORT).show();
            }
        } else {
            // Track already visible - toggle visibility instead
            boolean currentlyVisible = gpxTracks.get(0).isVisible();
            for (Polyline track : gpxTracks) {
                track.setVisible(!currentlyVisible);
            }
            mapView.invalidate();
            Snackbar.make(mapView, currentlyVisible ? "GPX Track hidden" : "GPX Track shown", Snackbar.LENGTH_SHORT).show();
        }
    }

    private void drawDebugBoundingBox() {
        java.util.List<GeoPoint> allPoints = new java.util.ArrayList<>();
        for (Polyline track : gpxTracks) {
            allPoints.addAll(track.getActualPoints());
        }

        com.pdxzone.test_osmdroid_lostrat.util.BoundingBox box = com.pdxzone.test_osmdroid_lostrat.util.GPXBoundingBoxUtil.computeBoundingBox(allPoints);

        if (box != null) {
            // Remove any existing debug box
            List<Overlay> overlaysToRemove = new ArrayList<>();
            for (Overlay o : mapView.getOverlays()) {
                if (o instanceof org.osmdroid.views.overlay.Polygon && "GPX_BBOX".equals(((org.osmdroid.views.overlay.Polygon) o).getTitle())) {
                    overlaysToRemove.add(o);
                }
            }
            mapView.getOverlays().removeAll(overlaysToRemove);

            org.osmdroid.views.overlay.Polygon rect = new org.osmdroid.views.overlay.Polygon();
            List<GeoPoint> rectPoints = new ArrayList<>();
            rectPoints.add(new GeoPoint(box.north, box.west)); // NW
            rectPoints.add(new GeoPoint(box.north, box.east)); // NE
            rectPoints.add(new GeoPoint(box.south, box.east)); // SE
            rectPoints.add(new GeoPoint(box.south, box.west)); // SW
            rect.setPoints(rectPoints);

            rect.setFillColor(0x00FF0000); // transparent fill
            rect.setStrokeColor(0xFFFF0000); // solid red
            rect.setStrokeWidth(5f);
            rect.setTitle("GPX_BBOX");

            mapView.getOverlays().add(rect);
            mapView.invalidate();
            Log.d("MAIN", "Drawn debug BBOX: N=" + box.north + " S=" + box.south + " E=" + box.east + " W=" + box.west);
        }
    }

    private boolean isGpxTrackInViewport() {
        // Check if gpxTracks is empty
        if (gpxTracks.isEmpty()) {
            return false;
        }

        // Collect all points from all track polylines
        java.util.List<GeoPoint> allPoints = new java.util.ArrayList<>();
        for (Polyline track : gpxTracks) {
            allPoints.addAll(track.getActualPoints());
        }

        if (allPoints.isEmpty()) {
            return false;
        }

        // Calculate track bounding box using new utility
        com.pdxzone.test_osmdroid_lostrat.util.BoundingBox trackBounds = com.pdxzone.test_osmdroid_lostrat.util.GPXBoundingBoxUtil.computeBoundingBox(allPoints);
        
        // Get current map viewport bounding box
        BoundingBox mapBounds = mapView.getBoundingBox();

        // Check for overlap manually since we have different BoundingBox classes
        // Map bounds
        double mapN = mapBounds.getLatNorth();
        double mapS = mapBounds.getLatSouth();
        double mapE = mapBounds.getLonEast();
        double mapW = mapBounds.getLonWest();

        // Track bounds
        double trackN = trackBounds.north;
        double trackS = trackBounds.south;
        double trackE = trackBounds.east;
        double trackW = trackBounds.west;

        // Simple AABB overlap check
        // If one rectangle is to the left of the other, or above the other, they don't overlap.
        // Assuming no dateline wrapping issues for this simple check for now (though osmdroid handles it usually)
        
        boolean overlaps = (mapW < trackE && mapE > trackW && mapS < trackN && mapN > trackS);
        
        Log.d("MAIN", "isGpxTrackInViewport: " + overlaps + " (Map: " + mapN + "," + mapS + "," + mapE + "," + mapW + 
              " Track: " + trackN + "," + trackS + "," + trackE + "," + trackW + ")");
        
        return overlaps;
    }

    private void ensureGpxVisible() {
        if (gpxTracks.isEmpty()) return;

        java.util.List<GeoPoint> allPoints = new java.util.ArrayList<>();
        for (Polyline track : gpxTracks) {
            allPoints.addAll(track.getActualPoints());
        }

        if (!allPoints.isEmpty()) {
            BoundingBox trackBounds = BoundingBox.fromGeoPoints(allPoints);
            BoundingBox mapBounds = mapView.getBoundingBox();

            if (!mapBounds.overlaps(trackBounds, 0.0)) {
                // Animate to the center of the track at a sensible zoom level
                GeoPoint center = trackBounds.getCenterWithDateLine();
                Log.d("MAIN", "Animating to GPX center: " + center + ", zoom: 14");
                mapView.getController().animateTo(center, 14.0, 500L);
                Snackbar.make(mapView, "Panning to GPX Track", Snackbar.LENGTH_SHORT).show();
            }
        }
    }

    private void centerOnGpxTrack() {
        Log.d("MAIN", "centerOnGpxTrack called");
        if (gpxTracks.isEmpty()) {
            Snackbar.make(mapView, "No GPX track loaded", Snackbar.LENGTH_SHORT).show();
            return;
        }

        // Ensure visible
        boolean changed = false;
        for (Polyline track : gpxTracks) {
            if (!track.isVisible()) {
                track.setVisible(true);
                changed = true;
            }
        }
        if (changed) {
            mapView.invalidate();
        }

        java.util.List<GeoPoint> allPoints = new java.util.ArrayList<>();
        for (Polyline track : gpxTracks) {
            allPoints.addAll(track.getActualPoints());
        }

        if (!allPoints.isEmpty()) {
            BoundingBox trackBounds = BoundingBox.fromGeoPoints(allPoints);
            GeoPoint center = trackBounds.getCenterWithDateLine();
            
            Log.d("MAIN", "centerOnGpxTrack - centering on: " + center + " (from " + allPoints.size() + " points)");
            Log.d("MAIN", "centerOnGpxTrack - current map center: " + mapView.getMapCenter());

            mapController.animateTo(center);
            locationOverlay.disableFollowLocation();
            
            String message = changed ? "GPX Track enabled and centered" : "Centering on GPX Track";
            Snackbar.make(mapView, message, Snackbar.LENGTH_SHORT).show();
        } else {
            Log.e("MAIN", "centerOnGpxTrack - no points found!");
        }
    }

    private GeoPoint getGpxTrackCentroid() {
        // Collect all points from all track polylines
        java.util.List<GeoPoint> allPoints = new java.util.ArrayList<>();
        for (Polyline track : gpxTracks) {
            allPoints.addAll(track.getActualPoints());
        }

        // Calculate bounding box from points
        BoundingBox trackBounds = BoundingBox.fromGeoPoints(allPoints);
        
        // Return center point of bounding box
        GeoPoint centroid = trackBounds.getCenterWithDateLine();
        Log.d("MAIN", "getGpxTrackCentroid: " + centroid + " (from " + allPoints.size() + " points)");
        return centroid;
    }

    private void cycleGpxColorStyle() {
        int nextColorIndex = (currentGpxColorStyle.ordinal() + 1) % GpxColorStyle.values().length;
        currentGpxColorStyle = GpxColorStyle.values()[nextColorIndex];
        Snackbar.make(mapView, "GPX Color Style: " + currentGpxColorStyle.name(), Snackbar.LENGTH_SHORT).show();
        drawGpxTrack();
    }

    private void drawGpxTrack() {
        // Clear existing track segments
        for (Polyline track : gpxTracks) {
            mapView.getOverlays().remove(track);
        }
        gpxTracks.clear();

        try {
            InputStream inputStream = getAssets().open("tracks/track_20180616_060103_play_FP_.gpx");
            GpxTrack gpxTrackData = GPXParser.parse(inputStream);

            Log.i("MAIN", "Parsed GPX: " + gpxTrackData.points.size() + " points, " + gpxTrackData.elevations.size() + " elevations");

            if (gpxTrackData.points.size() < 2) {
                Snackbar.make(mapView, "GPX file is empty or has too few points", Snackbar.LENGTH_SHORT).show();
                return;
            }

            double minEle = Double.MAX_VALUE;
            double maxEle = Double.MIN_VALUE;
            for (double ele : gpxTrackData.elevations) {
                if (ele < minEle) {
                    minEle = ele;
                }
                if (ele > maxEle) {
                    maxEle = ele;
                }
            }

            for (int i = 0; i < gpxTrackData.points.size() - 1; i++) {
                Polyline border = new Polyline();
                border.addPoint(gpxTrackData.points.get(i));
                border.addPoint(gpxTrackData.points.get(i + 1));
                border.setColor(android.graphics.Color.BLACK);
                border.setWidth(24f);
                mapView.getOverlays().add(border);
                gpxTracks.add(border);

                Polyline segment = new Polyline();
                segment.addPoint(gpxTrackData.points.get(i));
                segment.addPoint(gpxTrackData.points.get(i + 1));
                
                // Safely get elevation
                double elevation = 0;
                if (i < gpxTrackData.elevations.size()) {
                    elevation = gpxTrackData.elevations.get(i);
                }
                
                int color = getColorForElevation(elevation, minEle, maxEle);
                segment.setColor(color);
                segment.setWidth(18f);
                mapView.getOverlays().add(segment);
                gpxTracks.add(segment);
            }

            mapView.invalidate();
            ensureGpxVisible();
        } catch (Exception e) {
            e.printStackTrace();
            Log.e("MAIN", "Error drawing GPX track", e);
            Snackbar.make(mapView, "Error reading or parsing GPX file: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
        }
    }

    private int getColorForElevation(double elevation, double minEle, double maxEle) {
        float[] hsv = new float[3];
        switch (currentGpxColorStyle) {
            case GREEN_TO_BLUE:
                hsv[0] = (float) (120 * (1 - (elevation - minEle) / (maxEle - minEle))); // Hue from green to blue
                break;
            case BLUE_TO_RED:
                hsv[0] = (float) (240 * (1 - (elevation - minEle) / (maxEle - minEle))); // Hue from blue to red
                break;
            case RED_TO_GREEN:
                hsv[0] = (float) (0 + 120 * (elevation - minEle) / (maxEle - minEle)); // Hue from red to green
                break;
        }
        hsv[1] = 1;
        hsv[2] = 1;
        return android.graphics.Color.HSVToColor(hsv);
    }

//    private int getColorForElevation(double elevation, double minEle, double maxEle) {
//        float[] hsv = new float[3];
//        hsv[0] = (float) (120 * (1 - (elevation - minEle) / (maxEle - minEle))); // Hue from green to blue
//        hsv[1] = 1;
//        hsv[2] = 1;
//        return android.graphics.Color.HSVToColor(hsv);
//    }

    //Electric blue to neon green:
    //hsv[0] = (float) (210 - 90 * (elevation - minEle) / (maxEle - minEle));

    //Neon yellow to electric blue:
    // hsv[0] = (float) (60 + 150 * (elevation - minEle) / (maxEle - minEle));

    //purple
    //hsv[0] = (float) (180 + 120 * (elevation - minEle) / (maxEle - minEle));
//    private int getColorForElevation(double elevation, double minEle, double maxEle) {
//        float[] hsv = new float[3];
//        // Hue from cyan (180) to magenta (300) - neon and contrasts with red
//        hsv[0] = (float) (60 + 150 * (elevation - minEle) / (maxEle - minEle));
//        hsv[1] = 1.0f; // Full saturation for neon effect
//        hsv[2] = 1.0f; // Full brightness for neon effect
//        return android.graphics.Color.HSVToColor(hsv);
//    }

    private void switchToCurrentMapSource() {
        switch (currentMapSource) {
            case ONLINE_MAPNIK:
                switchToOnlineMapnik();
                break;
            case OFFLINE_PORTLAND:
                switchToOfflinePortlandMap();
                break;
            case OFFLINE_FOREST_PARK:
                switchToOfflineForestParkMap();
                break;
            case ONLINE_USGS_TOPO:
                switchToOnlineUsgsTopo();
                break;
            case GEOPACKAGE_TEST:
                switchToGeopackageTest();
                break;
        }
        mapView.setMinZoomLevel((double) minZoom);
        mapView.setMaxZoomLevel((double) maxZoom + 2);
    }

    private void switchToOnlineMapnik() {
        Log.d("MAIN","SWITCHING TO ONLINE MAPNIK");
        disposeMapsForgeResources();
        minZoom = 2;
        maxZoom = 14;
        mapView.setTileProvider(new MapTileProviderBasic(getApplicationContext(), TileSourceFactory.MAPNIK));
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        if (!geopackageFeatureOverlays.isEmpty()) {
            mapView.getOverlays().removeAll(geopackageFeatureOverlays);
            geopackageFeatureOverlays.clear();
        }
        Snackbar.make(mapView, "Switched to Online Map (Mapnik)", Snackbar.LENGTH_SHORT).show();
    }

    private void switchToOnlineUsgsTopo() {
     Log.d("MAIN","SWITCHING TO ONLINE USGS TOPO");
        disposeMapsForgeResources();
        minZoom = 2;
        maxZoom = 14;
        mapView.setTileProvider(new MapTileProviderBasic(getApplicationContext(), TileSourceFactory.USGS_TOPO));
        mapView.setTileSource(TileSourceFactory.USGS_TOPO);
        if (!geopackageFeatureOverlays.isEmpty()) {
            mapView.getOverlays().removeAll(geopackageFeatureOverlays);
            geopackageFeatureOverlays.clear();
        }
        Snackbar.make(mapView, "Switched to Online Map (USGS Topo)", Snackbar.LENGTH_SHORT).show();
    }

    private void switchToOfflinePortlandMap() {
        minZoom = 10;
        maxZoom = 18;

        try {
            Log.d("MAIN", "SWITCHING TO OFFLINE PORTLAND MAP (MapsForge)");

            // Release prior MapsForge map-database handles before opening a new source.
            disposeMapsForgeResources();

            // Render theme file under assets/themes/. Theme name is part of the tile cache key built by
            // MapsForgeTileCacheKeys (osmdroid-lostrat 7.0.2+); see docs/mapsforge-tile-cache.md.
            final String themeName = "default-path";
            XmlRenderTheme theme = new AssetsRenderTheme(
                    getApplicationContext().getAssets(), "themes/", "default-path.xml");

            fromFiles = MapsForgeTileCacheHelper.createTileSource(
                    this, new File[]{portlandMap}, theme, themeName);
            forge = MapsForgeTileCacheHelper.createTileProvider(this, fromFiles);

            mapView.setTileProvider(forge);
            MapsForgeTileCacheHelper.finalizeProviderSwitch(mapView);

            if (fromFiles.getBoundsOsmdroid() != null && !fromFiles.getBoundsOsmdroid().contains(mapView.getMapCenter())) {
                mapController.setCenter(fromFiles.getBoundsOsmdroid().getCenterWithDateLine());
            }

            if (!geopackageFeatureOverlays.isEmpty()) {
                mapView.getOverlays().removeAll(geopackageFeatureOverlays);
                geopackageFeatureOverlays.clear();
            }

            Snackbar.make(mapView, "Switched to Offline Map (Portland)", Snackbar.LENGTH_SHORT).show();

        } catch (Exception ex) {
            ex.printStackTrace();
            Snackbar.make(mapView, "Error creating mapsforge tile source: " + ex.getMessage(), Snackbar.LENGTH_LONG).show();
        }
    }

    /**
     * Closes MapsForge map readers and detaches the forge tile provider.
     * Call when leaving MapsForge mode or in {@link #onDestroy()}.
     */
    private void disposeMapsForgeResources() {
        MapsForgeTileCacheHelper.dispose(fromFiles, forge);
        fromFiles = null;
        forge = null;
    }

    private void switchToOfflineForestParkMap() {
        try {
            Log.d("MAIN","SWITCHING TO OFFLINE FOREST PARK MAP (MBTiles)");
            disposeMapsForgeResources();

            mapView.getTileProvider().clearTileCache();

            MBTilesMetaData metaData = new MBTilesMetaData(forestParkMap);
            minZoom = metaData.getMinZoom();
            maxZoom = metaData.getMaxZoom();

            if (mapView.getZoomLevelDouble() > maxZoom) {
                mapController.setZoom(maxZoom);
            }

            ITileSource tileSource = new XYTileSource("ForestPark", minZoom, maxZoom, 256, ".jpg", new String[]{});

            IArchiveFile[] archiveFiles = {MBTilesFileArchive.getDatabaseFileArchive(forestParkMap)};
            MapTileModuleProviderBase moduleProvider = new MapTileFileArchiveProvider(new SimpleRegisterReceiver(this), tileSource, archiveFiles);

            mapView.setTileProvider(new MapTileProviderArray(tileSource, null, new MapTileModuleProviderBase[]{moduleProvider}));
            moduleProvider.setTileSource(tileSource);

            org.osmdroid.util.BoundingBox bounds = metaData.getBounds();
            if (bounds != null && !bounds.contains(mapView.getMapCenter())) {
                mapController.setCenter(bounds.getCenter());
            }
            metaData.close();

            if (!geopackageFeatureOverlays.isEmpty()) {
                mapView.getOverlays().removeAll(geopackageFeatureOverlays);
                geopackageFeatureOverlays.clear();
            }

            Snackbar.make(mapView, "Switched to Offline Map (Forest Park)", Snackbar.LENGTH_SHORT).show();

        } catch (Exception ex) {
            ex.printStackTrace();
            Snackbar.make(mapView, "Error creating mbtiles tile source: " + ex.getMessage(), Snackbar.LENGTH_LONG).show();
        }
    }

    private void switchToGeopackageTest() {


        // 1. Set a base map first (e.g., Mapnik)
        switchToOnlineMapnik();

        Log.d("MAIN","SWITCHING TO GEOPACKAGE TEST MAP (GeoPackage Overlay)");

        // 2. Start the background task to load features
        if (geopackageDb != null && geopackageDb.exists()) {
            new LoadGeopackageFeaturesTask(this).execute(geopackageDb);
        } else {
            Snackbar.make(mapView, "GeoPackage file not found or not copied.", Snackbar.LENGTH_LONG).show();
            Log.e("MAIN", "GeoPackage file not found or not copied: " + (geopackageDb != null ? geopackageDb.getAbsolutePath() : "null"));
        }

        // 3. Center the map on the data area
        mapView.getController().setZoom(13.0);
        mapView.getController().setCenter(new GeoPoint(45.523064, -122.676483));
    }

    private void toggleMapSource() {
        int nextMapIndex = (currentMapSource.ordinal() + 1) % MapSource.values().length;
        currentMapSource = MapSource.values()[nextMapIndex];
        switchToCurrentMapSource();
        mapView.invalidate();
        saveMapState();
    }

    private void showMapSourceSelectionDialog() {
        String[] mapSourceNames = new String[MapSource.values().length];
        for (int i = 0; i < MapSource.values().length; i++) {
            mapSourceNames[i] = MapSource.values()[i].name();
        }

        new AlertDialog.Builder(this)
                .setTitle("Select Map Source")
                .setItems(mapSourceNames, (dialog, which) -> {
                    currentMapSource = MapSource.values()[which];
                    switchToCurrentMapSource();
                    mapView.invalidate();
                    saveMapState();
                })
                .show();
    }

    private void showGpxColorSelectionDialog() {
        String[] colorStyleNames = new String[]{
                "Green to Blue (Low -> High)",
                "Blue to Red (Low -> High)",
                "Red to Green (Low -> High)"
        };

        // Ensure we don't go out of bounds if enum changes
        if (colorStyleNames.length != GpxColorStyle.values().length) {
            colorStyleNames = new String[GpxColorStyle.values().length];
            for (int i = 0; i < GpxColorStyle.values().length; i++) {
                colorStyleNames[i] = GpxColorStyle.values()[i].name();
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("Select Track Color Scheme")
                .setItems(colorStyleNames, (dialog, which) -> {
                    currentGpxColorStyle = GpxColorStyle.values()[which];
                    Snackbar.make(mapView, "GPX Color Style: " + currentGpxColorStyle.name(), Snackbar.LENGTH_SHORT).show();
                    drawGpxTrack();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void requestLocationPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_PERMISSIONS_REQUEST_CODE);
        } else {
            enableLocation();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSIONS_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableLocation();
            } else {
                Snackbar.make(mapView, "Location permission denied", Snackbar.LENGTH_SHORT).show();
            }
        }
    }

    private void enableLocation() {
        locationOverlay.enableMyLocation();
    }

    private void centerMap() {
        if (locationOverlay.getMyLocation() != null) {
            mapController.animateTo(locationOverlay.getMyLocation());
            locationOverlay.enableFollowLocation();
        } else {
            Snackbar.make(mapView, "Waiting for location...", Snackbar.LENGTH_SHORT).show();
            // Fallback to default behavior if location is not available
            if (currentMapSource == MapSource.OFFLINE_PORTLAND) {
                locationOverlay.disableFollowLocation();
                GeoPoint portlandCenter = new GeoPoint(45.5231, -122.6765);
                mapController.setCenter(portlandCenter);
            } else if (currentMapSource == MapSource.OFFLINE_FOREST_PARK) {
                locationOverlay.disableFollowLocation();
                // You might want to center on a specific point in Forest Park
                GeoPoint forestParkCenter = new GeoPoint(45.55, -122.75);
                mapController.setCenter(forestParkCenter);
            } else if (currentMapSource == MapSource.GEOPACKAGE_TEST) {
                locationOverlay.disableFollowLocation();
                mapView.getController().setZoom(13.0);
                mapView.getController().setCenter(new GeoPoint(45.523064, -122.676483));
            }
        }
        saveMapState();
    }

    private File copyAssetToInternalStorage(String assetPath, String fileName) {
        try {
            AssetManager assetManager = getAssets();
            InputStream inputStream = assetManager.open(assetPath);
            File outputFile = new File(getFilesDir(), fileName);
            FileOutputStream outputStream = new FileOutputStream(outputFile);
            byte[] buffer = new byte[4096];
            int length;
            while ((length = inputStream.read(buffer)) > 0) {
                outputStream.write(buffer, 0, length);
            }
            outputStream.close();
            inputStream.close();
            return outputFile;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        mapView.onResume();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationOverlay.enableMyLocation();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        mapView.onPause();
        locationOverlay.disableMyLocation();
        saveMapState();
    }

    @Override
    protected void onDestroy() {
        disposeMapsForgeResources();
        super.onDestroy();
    }

    private void saveMapState() {
        SharedPreferences prefs = getSharedPreferences("MapState", MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putFloat("latitude", (float) mapView.getMapCenter().getLatitude());
        editor.putFloat("longitude", (float) mapView.getMapCenter().getLongitude());
        editor.putFloat("zoomLevel", (float) mapView.getZoomLevelDouble());
        editor.putString("mapSource", currentMapSource.name());
        editor.apply();
    }

    private void restoreMapState() {
        SharedPreferences prefs = getSharedPreferences("MapState", MODE_PRIVATE);
        float latitude = prefs.getFloat("latitude", 45.5231f); // Default to Portland
        float longitude = prefs.getFloat("longitude", -122.6765f);
        float zoomLevel = prefs.getFloat("zoomLevel", 10f);
        String mapSourceName = prefs.getString("mapSource", MapSource.OFFLINE_PORTLAND.name());
        currentMapSource = MapSource.valueOf(mapSourceName);
        mapController.setCenter(new GeoPoint(latitude, longitude));
        mapController.setZoom(zoomLevel);
    }

    private void toggleGeopackageLayers() {
        if (!geopackageFeatureOverlays.isEmpty()) {
            if (geopackageLayersVisible) {
                mapView.getOverlayManager().removeAll(geopackageFeatureOverlays);
            } else {
                mapView.getOverlayManager().addAll(geopackageFeatureOverlays);
            }
            geopackageLayersVisible = !geopackageLayersVisible;
            mapView.invalidate();
        }
    }

    private void flashGeopackageLayers(int flashCount, long flashDuration) {
        if (geopackageFeatureOverlays.isEmpty()) {
            return;
        }

        final Handler handler = new Handler(Looper.getMainLooper());
        final Runnable flasher = new Runnable() {
            private int count = 0;

            @Override
            public void run() {
                if (count < flashCount * 2) {
                    if (count % 2 == 0) {
                        mapView.getOverlayManager().removeAll(geopackageFeatureOverlays);
                    } else {
                        mapView.getOverlayManager().addAll(geopackageFeatureOverlays);
                    }
                    mapView.invalidate();
                    count++;
                    handler.postDelayed(this, flashDuration / 2);
                } else {
                    // Restore original state
                    if (geopackageLayersVisible) {
                        mapView.getOverlayManager().addAll(geopackageFeatureOverlays);
                    } else {
                        mapView.getOverlayManager().removeAll(geopackageFeatureOverlays);
                    }
                    mapView.invalidate();
                }
            }
        };
        handler.post(flasher);
    }


    private class LoadGeopackageFeaturesTask extends AsyncTask<File, Void, List<Overlay>> {
        private final Context mContext;

        public LoadGeopackageFeaturesTask(Context context) {
            mContext = context;
        }

        @Override
        protected List<Overlay> doInBackground(File... files) {
            return GeoPackageUtils.loadFeatures(mContext, files[0]);
        }

        @Override
        protected void onPostExecute(List<Overlay> overlays) {
            // Clear the old overlays from the map and the list
            if (!geopackageFeatureOverlays.isEmpty()) {
                mapView.getOverlays().removeAll(geopackageFeatureOverlays);
                geopackageFeatureOverlays.clear();
            }

            if (overlays != null && !overlays.isEmpty()) {
                // Add the new overlays to the list and the map
                geopackageFeatureOverlays.addAll(overlays);
                mapView.getOverlays().addAll(geopackageFeatureOverlays);
                mapView.invalidate();
                Snackbar.make(mapView, "Loaded " + geopackageFeatureOverlays.size() + " features.", Snackbar.LENGTH_SHORT).show();
            } else {
                Snackbar.make(mapView, "No features found or error occurred.", Snackbar.LENGTH_SHORT).show();
            }
        }
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}