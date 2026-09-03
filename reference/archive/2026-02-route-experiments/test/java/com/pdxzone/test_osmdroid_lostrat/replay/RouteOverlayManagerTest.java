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

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polyline;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * Unit tests for {@link RouteOverlayManager} color-coded route polylines.
 * Validates Requirements 5.1 and 5.2: walkable highway types get green polylines,
 * non-walkable or null highway types get red polylines.
 */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = {35})
public class RouteOverlayManagerTest {

    private static final int GREEN_WALKABLE = 0xFF4CAF50;
    private static final int RED_NON_WALKABLE = Color.RED; // 0xFFFF0000

    private MapView mapView;
    private RouteOverlayManager manager;

    @Before
    public void setUp() {
        mapView = new MapView(RuntimeEnvironment.getApplication());
        manager = new RouteOverlayManager(mapView);
    }

    private GpxTestHarness.OsmWayRoute makeRoute(long osmId, String highwayType) {
        List<GeoPoint> points = new ArrayList<>();
        points.add(new GeoPoint(45.0, -122.0));
        points.add(new GeoPoint(45.1, -122.1));
        List<Double> elevations = new ArrayList<>();
        elevations.add(100.0);
        elevations.add(110.0);
        return new GpxTestHarness.OsmWayRoute(osmId, "Test Route", points, elevations, highwayType);
    }

    // --- Requirement 5.1: Walkable highway type gets green polyline ---

    @Test
    public void testWalkableRoutePathGetsGreenColor() {
        List<GpxTestHarness.OsmWayRoute> routes = Collections.singletonList(makeRoute(1, "path"));
        manager.drawRoutes(routes);

        Polyline polyline = (Polyline) mapView.getOverlays().get(0);
        assertEquals(GREEN_WALKABLE, polyline.getOutlinePaint().getColor());
    }

    // --- Requirement 5.2: Non-walkable highway type gets red polyline ---

    @Test
    public void testNonWalkableRouteServiceGetsRedColor() {
        List<GpxTestHarness.OsmWayRoute> routes = Collections.singletonList(makeRoute(2, "service"));
        manager.drawRoutes(routes);

        Polyline polyline = (Polyline) mapView.getOverlays().get(0);
        assertEquals(RED_NON_WALKABLE, polyline.getOutlinePaint().getColor());
    }

    // --- Requirement 5.2: Null highway type gets red polyline ---

    @Test
    public void testNullHighwayTypeGetsRedColor() {
        List<GpxTestHarness.OsmWayRoute> routes = Collections.singletonList(makeRoute(3, null));
        manager.drawRoutes(routes);

        Polyline polyline = (Polyline) mapView.getOverlays().get(0);
        assertEquals(RED_NON_WALKABLE, polyline.getOutlinePaint().getColor());
    }
}
