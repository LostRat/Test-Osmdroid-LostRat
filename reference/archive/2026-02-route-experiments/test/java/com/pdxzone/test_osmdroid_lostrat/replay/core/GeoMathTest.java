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
package com.pdxzone.test_osmdroid_lostrat.replay.core;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class GeoMathTest {

    // --- distanceMeters: Haversine ---

    @Test
    public void testDistanceMeters_knownPortlandPoints() {
        // Pioneer Courthouse Square to Portland International Airport
        // Haversine distance ~10,253 meters
        LatLon pioneerSquare = new LatLon(45.5189, -122.6793);
        LatLon pdxAirport = new LatLon(45.5898, -122.5951);

        double distance = GeoMath.distanceMeters(pioneerSquare, pdxAirport);

        // Accept within 1% of ~10.25 km
        assertEquals(10_253, distance, 150);
    }

    @Test
    public void testDistanceMeters_identicalPointsReturnZero() {
        LatLon point = new LatLon(45.5231, -122.6765);
        double distance = GeoMath.distanceMeters(point, point);
        assertEquals(0.0, distance, 0.0);
    }

    @Test
    public void testDistanceMeters_symmetry() {
        LatLon a = new LatLon(45.5231, -122.6765);
        LatLon b = new LatLon(47.6062, -122.3321);

        double ab = GeoMath.distanceMeters(a, b);
        double ba = GeoMath.distanceMeters(b, a);

        assertEquals(ab, ba, 1e-9);
    }

    @Test
    public void testDistanceMeters_nonNegative() {
        LatLon a = new LatLon(45.5231, -122.6765);
        LatLon b = new LatLon(-33.8688, 151.2093);

        assertTrue(GeoMath.distanceMeters(a, b) >= 0);
    }

    @Test
    public void testDistanceMeters_antipodal() {
        // North pole to south pole: should be ~20,015 km (half circumference)
        LatLon northPole = new LatLon(90.0, 0.0);
        LatLon southPole = new LatLon(-90.0, 0.0);

        double distance = GeoMath.distanceMeters(northPole, southPole);
        assertEquals(20_015_000, distance, 100_000);
    }

    // --- pointToSegmentDistance ---

    @Test
    public void testPointToSegmentDistance_pointOnSegment() {
        // Midpoint of a segment should have ~0 distance
        LatLon a = new LatLon(45.5200, -122.6800);
        LatLon b = new LatLon(45.5200, -122.6700);
        LatLon mid = new LatLon(45.5200, -122.6750);

        double distance = GeoMath.pointToSegmentDistance(mid, a, b);
        assertEquals(0.0, distance, 1.0); // within 1 meter
    }

    @Test
    public void testPointToSegmentDistance_closestIsEndpointA() {
        // Point is "behind" endpoint a
        LatLon a = new LatLon(45.5200, -122.6800);
        LatLon b = new LatLon(45.5200, -122.6700);
        LatLon p = new LatLon(45.5200, -122.6900); // west of a

        double segDist = GeoMath.pointToSegmentDistance(p, a, b);
        double distToA = GeoMath.distanceMeters(p, a);

        // Closest point should be endpoint a
        assertEquals(distToA, segDist, 1.0);
    }

    @Test
    public void testPointToSegmentDistance_closestIsEndpointB() {
        // Point is "beyond" endpoint b
        LatLon a = new LatLon(45.5200, -122.6800);
        LatLon b = new LatLon(45.5200, -122.6700);
        LatLon p = new LatLon(45.5200, -122.6600); // east of b

        double segDist = GeoMath.pointToSegmentDistance(p, a, b);
        double distToB = GeoMath.distanceMeters(p, b);

        // Closest point should be endpoint b
        assertEquals(distToB, segDist, 1.0);
    }

    @Test
    public void testPointToSegmentDistance_degenerateSegment() {
        // When a == b, should return point-to-point distance
        LatLon a = new LatLon(45.5200, -122.6800);
        LatLon p = new LatLon(45.5300, -122.6800);

        double segDist = GeoMath.pointToSegmentDistance(p, a, a);
        double pointDist = GeoMath.distanceMeters(p, a);

        assertEquals(pointDist, segDist, 1e-9);
    }

    @Test
    public void testPointToSegmentDistance_perpendicularProjection() {
        // Point directly north of a horizontal segment
        LatLon a = new LatLon(45.5200, -122.6800);
        LatLon b = new LatLon(45.5200, -122.6700);
        LatLon p = new LatLon(45.5210, -122.6750); // north of midpoint

        double segDist = GeoMath.pointToSegmentDistance(p, a, b);
        double distToA = GeoMath.distanceMeters(p, a);
        double distToB = GeoMath.distanceMeters(p, b);

        // Perpendicular distance should be less than distance to either endpoint
        assertTrue(segDist < distToA);
        assertTrue(segDist < distToB);
    }

    @Test
    public void testPointToSegmentDistance_atMostDistanceToNearestEndpoint() {
        LatLon a = new LatLon(45.5200, -122.6800);
        LatLon b = new LatLon(45.5300, -122.6700);
        LatLon p = new LatLon(45.5250, -122.6850);

        double segDist = GeoMath.pointToSegmentDistance(p, a, b);
        double minEndpointDist = Math.min(
                GeoMath.distanceMeters(p, a),
                GeoMath.distanceMeters(p, b));

        assertTrue(segDist <= minEndpointDist + 1.0); // 1m tolerance for floating point
    }

    // --- computeCenter ---

    @Test
    public void testComputeCenter_singlePoint() {
        List<LatLon> points = Collections.singletonList(new LatLon(45.5231, -122.6765));
        LatLon center = GeoMath.computeCenter(points);

        assertEquals(45.5231, center.lat, 1e-9);
        assertEquals(-122.6765, center.lon, 1e-9);
    }

    @Test
    public void testComputeCenter_twoPoints() {
        List<LatLon> points = Arrays.asList(
                new LatLon(45.0, -123.0),
                new LatLon(46.0, -122.0));
        LatLon center = GeoMath.computeCenter(points);

        assertEquals(45.5, center.lat, 1e-9);
        assertEquals(-122.5, center.lon, 1e-9);
    }

    @Test
    public void testComputeCenter_knownBoundingBox() {
        // Four corners of a rectangle
        List<LatLon> points = Arrays.asList(
                new LatLon(45.0, -123.0),
                new LatLon(46.0, -123.0),
                new LatLon(46.0, -122.0),
                new LatLon(45.0, -122.0));
        LatLon center = GeoMath.computeCenter(points);

        assertEquals(45.5, center.lat, 1e-9);
        assertEquals(-122.5, center.lon, 1e-9);
    }

    @Test
    public void testComputeCenter_isBoundingBoxCenterNotCentroid() {
        // Three points: two at extremes, one in between but off-center
        // Bounding box center should be average of min/max, not average of all points
        List<LatLon> points = Arrays.asList(
                new LatLon(44.0, -124.0),
                new LatLon(46.0, -122.0),
                new LatLon(44.5, -123.5)); // this point doesn't affect bounding box

        LatLon center = GeoMath.computeCenter(points);

        // Bounding box center: (44+46)/2=45, (-124+-122)/2=-123
        assertEquals(45.0, center.lat, 1e-9);
        assertEquals(-123.0, center.lon, 1e-9);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testComputeCenter_emptyListThrows() {
        GeoMath.computeCenter(Collections.emptyList());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testComputeCenter_nullThrows() {
        GeoMath.computeCenter(null);
    }
}
