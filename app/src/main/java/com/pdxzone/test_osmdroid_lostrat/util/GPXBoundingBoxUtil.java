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
package com.pdxzone.test_osmdroid_lostrat.util;

import org.osmdroid.util.GeoPoint;
import java.util.List;

/** Utility for computing a BoundingBox from a list of GeoPoints. */
public final class GPXBoundingBoxUtil {
    private GPXBoundingBoxUtil() { /* no instances */ }

    /**
     * Computes the minimal axis-aligned geographic bounding box that contains all points.
     * Returns null if the list is null or empty.
     */
    public static BoundingBox computeBoundingBox(List<GeoPoint> points) {
        if (points == null || points.isEmpty()) {
            return null;
        }
        double north = -90.0;
        double south = 90.0;
        double east = -180.0;
        double west = 180.0;

        boolean first = true;

        for (GeoPoint p : points) {
            double lat = p.getLatitude();
            double lon = p.getLongitude();

            if (first) {
                north = lat;
                south = lat;
                east = lon;
                west = lon;
                first = false;
            } else {
                if (lat > north) north = lat;
                if (lat < south) south = lat;
                if (lon > east) east = lon;
                if (lon < west) west = lon;
            }
        }
        return new BoundingBox(north, south, east, west);
    }
}
