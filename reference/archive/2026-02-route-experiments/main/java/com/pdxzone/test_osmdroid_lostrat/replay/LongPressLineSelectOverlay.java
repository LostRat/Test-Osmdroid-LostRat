///*
// * Copyright (c) 2024-2025 LostRat (Ron Ledbury) <ron.ledbury@gmail.com>
// *
// * Licensed under the Apache License, Version 2.0 (the "License");
// * you may not use this file except in compliance with the License.
// * You may obtain a copy of the License at
// *
// *     http://www.apache.org/licenses/LICENSE-2.0
// *
// * Unless required by applicable law or agreed to in writing, software
// * distributed under the License is distributed on an "AS IS" BASIS,
// * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// * See the License for the specific language governing permissions and
// * limitations under the License.
// *
// * SPDX-License-Identifier: Apache-2.0
// *
// * Reference overlay demonstrating long-press line selection on an osmdroid MapView.
// * Adapted from ProfileLineSelectOverlay in another app.
// */
//package com.pdxzone.test_osmdroid_lostrat.replay;
//
//import android.util.Log;
//import android.view.MotionEvent;
//
//import org.osmdroid.util.GeoPoint;
//import org.osmdroid.views.MapView;
//import org.osmdroid.views.overlay.Overlay;
//
///**
// * Overlay that intercepts long-press events on the map and finds the closest
// * route polyline to the pressed point.
// * <p>
// * Usage: add this overlay to the MapView's overlay list. On long-press it
// * converts screen coordinates to a GeoPoint, then delegates to
// * {@link RouteOverlayManager} to find and select the nearest walkable line.
// */
//public class LongPressLineSelectOverlay extends Overlay {
//
//    private static final String TAG = "LongPressLineSelect";
//
//    private final MapView mapView;
//    private final RouteOverlayManager routeOverlayManager;
//
//    public LongPressLineSelectOverlay(MapView mapView, RouteOverlayManager routeOverlayManager) {
//        super();
//        this.mapView = mapView;
//        this.routeOverlayManager = routeOverlayManager;
//    }
//
//    @Override
//    public boolean onLongPress(MotionEvent e, MapView mapView) {
//        // Convert screen tap to geographic coordinates
//        GeoPoint pressedPoint = (GeoPoint) mapView.getProjection()
//                .fromPixels((int) e.getX(), (int) e.getY(), null);
//        Log.d(TAG, "Long-press at: " + pressedPoint);
//
//        // TODO: Find the closest walkable TappablePolyline to pressedPoint
//        // and call routeOverlayManager.selectLine(closestLine)
//        //
//        // Example approach:
//        //   1. Iterate routeOverlayManager.getTappablePolylines()
//        //   2. For each walkable polyline, compute distance from pressedPoint to polyline geometry
//        //   3. Select the closest one within a threshold
//
//        return super.onLongPress(e, mapView);
//    }
//}
