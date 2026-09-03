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
package com.pdxzone.test_osmdroid_lostrat.route_dev;

import org.junit.Test;
import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Tests for RoutePolylineBuilder, including teleport detection.
 */
public class RoutePolylineBuilderTest {

    @Test
    public void testBuildPolyline_emptySegments() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        List<GeoPoint> result = builder.buildPolyline(new ArrayList<>());
        assertTrue(result.isEmpty());
    }

    @Test
    public void testBuildPolyline_singleSegment() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        List<double[]> vertices = Arrays.asList(
                new double[]{45.5, -122.6},
                new double[]{45.51, -122.61},
                new double[]{45.52, -122.62}
        );
        WaySegment segment = new WaySegment(123L, 0, 2, vertices);
        
        List<GeoPoint> result = builder.buildPolyline(Arrays.asList(segment));
        
        assertEquals(3, result.size());
        assertEquals(45.5, result.get(0).getLatitude(), 0.0001);
        assertEquals(-122.6, result.get(0).getLongitude(), 0.0001);
    }

    @Test
    public void testBuildPolyline_multipleSegments_continuous() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        // Segment 1: points A -> B -> C
        List<double[]> verts1 = Arrays.asList(
                new double[]{45.5, -122.6},
                new double[]{45.501, -122.601},
                new double[]{45.502, -122.602}
        );
        WaySegment seg1 = new WaySegment(123L, 0, 2, verts1);
        
        // Segment 2: points C -> D -> E (C is shared)
        List<double[]> verts2 = Arrays.asList(
                new double[]{45.502, -122.602},  // Same as last point of seg1
                new double[]{45.503, -122.603},
                new double[]{45.504, -122.604}
        );
        WaySegment seg2 = new WaySegment(124L, 0, 2, verts2);
        
        List<GeoPoint> result = builder.buildPolyline(Arrays.asList(seg1, seg2));
        
        // Should have 5 points (not 6), because C is shared
        assertEquals(5, result.size());
    }

    @Test
    public void testDetectTeleports_noTeleports() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        // Points close together (< 1000m)
        List<GeoPoint> polyline = Arrays.asList(
                new GeoPoint(45.5, -122.6),
                new GeoPoint(45.501, -122.601),
                new GeoPoint(45.502, -122.602)
        );
        
        List<RoutePolylineBuilder.TeleportJump> teleports = builder.detectTeleports(polyline);
        assertTrue(teleports.isEmpty());
    }

    @Test
    public void testDetectTeleports_withTeleport() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        // Points with a large jump in the middle
        List<GeoPoint> polyline = Arrays.asList(
                new GeoPoint(45.5, -122.6),
                new GeoPoint(45.501, -122.601),
                new GeoPoint(45.52, -122.65),  // ~2km jump
                new GeoPoint(45.521, -122.651)
        );
        
        List<RoutePolylineBuilder.TeleportJump> teleports = builder.detectTeleports(polyline);
        
        assertEquals(1, teleports.size());
        RoutePolylineBuilder.TeleportJump jump = teleports.get(0);
        assertEquals(1, jump.fromIndex);
        assertEquals(2, jump.toIndex);
        assertTrue(jump.distanceMeters > 1000.0);
    }

    @Test
    public void testDetectTeleports_customThreshold() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        // Points with a 500m jump
        List<GeoPoint> polyline = Arrays.asList(
                new GeoPoint(45.5, -122.6),
                new GeoPoint(45.505, -122.605)  // ~500m jump
        );
        
        // Should not detect with default threshold (1000m)
        List<RoutePolylineBuilder.TeleportJump> teleports1 = builder.detectTeleports(polyline);
        assertTrue(teleports1.isEmpty());
        
        // Should detect with 400m threshold
        List<RoutePolylineBuilder.TeleportJump> teleports2 = builder.detectTeleports(polyline, 400.0);
        assertEquals(1, teleports2.size());
    }

    @Test
    public void testBuildPolylineWithTeleportDetection() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        // Segment 1: normal points
        List<double[]> verts1 = Arrays.asList(
                new double[]{45.5, -122.6},
                new double[]{45.501, -122.601}
        );
        WaySegment seg1 = new WaySegment(123L, 0, 1, verts1);
        
        // Segment 2: teleports far away (out of order)
        List<double[]> verts2 = Arrays.asList(
                new double[]{45.52, -122.65},  // ~2km jump from seg1
                new double[]{45.521, -122.651}
        );
        WaySegment seg2 = new WaySegment(124L, 0, 1, verts2);
        
        // Segment 3: back near seg1 (another teleport)
        List<double[]> verts3 = Arrays.asList(
                new double[]{45.502, -122.602},
                new double[]{45.503, -122.603}
        );
        WaySegment seg3 = new WaySegment(125L, 0, 1, verts3);
        
        RoutePolylineBuilder.PolylineWithTeleports result = 
                builder.buildPolylineWithTeleportDetection(Arrays.asList(seg1, seg2, seg3));
        
        assertEquals(6, result.polyline.size());
        assertEquals(2, result.teleports.size());
        assertTrue(result.hasTeleports());
        
        // First teleport: between seg1 and seg2
        RoutePolylineBuilder.TeleportJump jump1 = result.teleports.get(0);
        assertEquals(1, jump1.segmentIndex);
        assertTrue(jump1.distanceMeters > 1000.0);
        
        // Second teleport: between seg2 and seg3
        RoutePolylineBuilder.TeleportJump jump2 = result.teleports.get(1);
        assertEquals(2, jump2.segmentIndex);
        assertTrue(jump2.distanceMeters > 1000.0);
    }

    @Test
    public void testWaySegment_reversedFlag() {
        // Normal segment (start < end)
        List<double[]> verts1 = Arrays.asList(
                new double[]{45.5, -122.6},
                new double[]{45.501, -122.601}
        );
        WaySegment seg1 = new WaySegment(123L, 0, 1, verts1);
        assertFalse(seg1.isReversed());
        
        // Reversed segment (start > end)
        WaySegment seg2 = new WaySegment(123L, 1, 0, verts1);
        assertTrue(seg2.isReversed());
    }

    @Test
    public void testBuildPolylineWithAutoFlip_noFlipNeeded() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        // Two segments that connect normally
        List<double[]> verts1 = Arrays.asList(
                new double[]{45.5, -122.6},
                new double[]{45.501, -122.601}
        );
        WaySegment seg1 = new WaySegment(123L, 0, 1, verts1);
        
        List<double[]> verts2 = Arrays.asList(
                new double[]{45.501, -122.601},  // Connects to seg1
                new double[]{45.502, -122.602}
        );
        WaySegment seg2 = new WaySegment(124L, 0, 1, verts2);
        
        RoutePolylineBuilder.PolylineWithTeleports result = 
                builder.buildPolylineWithAutoFlip(Arrays.asList(seg1, seg2));
        
        assertEquals(3, result.polyline.size());
        assertFalse(result.hasTeleports());
        assertFalse(result.hasFlips());
    }

    @Test
    public void testBuildPolylineWithAutoFlip_flipNeeded() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        // Segment 1: A -> B
        List<double[]> verts1 = Arrays.asList(
                new double[]{45.5, -122.6},
                new double[]{45.501, -122.601}
        );
        WaySegment seg1 = new WaySegment(123L, 0, 1, verts1);
        
        // Segment 2: D -> C (but C connects to B, so should be flipped to C -> D)
        List<double[]> verts2 = Arrays.asList(
                new double[]{45.502, -122.602},  // D (far from B)
                new double[]{45.501, -122.601}   // C (same as B)
        );
        WaySegment seg2 = new WaySegment(124L, 0, 1, verts2);
        
        RoutePolylineBuilder.PolylineWithTeleports result = 
                builder.buildPolylineWithAutoFlip(Arrays.asList(seg1, seg2));
        
        // Should produce A -> B -> D (C skipped as dup of B, seg2 flipped)
        assertEquals(3, result.polyline.size());
        assertFalse(result.hasTeleports());
        assertTrue(result.hasFlips());
        
        // Verify the polyline goes A -> B -> D (not A -> B -> D -> C)
        assertEquals(45.5,   result.polyline.get(0).getLatitude(), 0.0001);
        assertEquals(45.501, result.polyline.get(1).getLatitude(), 0.0001);
        assertEquals(45.502, result.polyline.get(2).getLatitude(), 0.0001);
    }

    @Test
    public void testBuildPolylineWithAutoFlip_firstSegmentFlipped() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        // Segment 1: B -> A (backwards, should be flipped to A -> B)
        List<double[]> verts1 = Arrays.asList(
                new double[]{45.501, -122.601},  // B
                new double[]{45.5, -122.6}       // A
        );
        WaySegment seg1 = new WaySegment(123L, 1, 0, verts1);
        
        // Segment 2: B -> C (connects to B, the first point of seg1)
        List<double[]> verts2 = Arrays.asList(
                new double[]{45.501, -122.601},  // B
                new double[]{45.502, -122.602}   // C
        );
        WaySegment seg2 = new WaySegment(124L, 0, 1, verts2);
        
        RoutePolylineBuilder.PolylineWithTeleports result = 
                builder.buildPolylineWithAutoFlip(Arrays.asList(seg1, seg2));
        
        // 4-way check should find that seg1.first(B) -> seg2.first(B) = 0m is best
        // So seg1 gets flipped: A -> B, then seg2: B -> C
        // Result: A -> B -> C
        assertEquals(3, result.polyline.size());
        assertFalse(result.hasTeleports());
        
        // Verify order: A, B, C
        assertEquals(45.5,   result.polyline.get(0).getLatitude(), 0.0001);
        assertEquals(45.501, result.polyline.get(1).getLatitude(), 0.0001);
        assertEquals(45.502, result.polyline.get(2).getLatitude(), 0.0001);
    }

    @Test
    public void testBuildPolylineWithAutoFlip_fourWayCheck_threeSegments() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        // Three segments, all backwards. Auto-flip should fix all of them.
        // Correct route: A(45.5) -> B(45.501) -> C(45.502) -> D(45.503) -> E(45.504) -> F(45.505)
        
        // Segment 1: B -> A (backwards)
        List<double[]> verts1 = Arrays.asList(
                new double[]{45.501, -122.601},
                new double[]{45.5, -122.6}
        );
        WaySegment seg1 = new WaySegment(100L, 1, 0, verts1);
        
        // Segment 2: D -> C (backwards, C connects to B)
        List<double[]> verts2 = Arrays.asList(
                new double[]{45.503, -122.603},
                new double[]{45.502, -122.602}
        );
        WaySegment seg2 = new WaySegment(101L, 1, 0, verts2);
        
        // Segment 3: F -> E (backwards, E connects to D)
        List<double[]> verts3 = Arrays.asList(
                new double[]{45.505, -122.605},
                new double[]{45.504, -122.604}
        );
        WaySegment seg3 = new WaySegment(102L, 1, 0, verts3);
        
        RoutePolylineBuilder.PolylineWithTeleports result = 
                builder.buildPolylineWithAutoFlip(Arrays.asList(seg1, seg2, seg3));
        
        // All three should be flipped to produce: A -> B -> C -> D -> E -> F
        // B connects to C (shared point removed), D connects to E (shared point removed)
        assertEquals(6, result.polyline.size());
        assertFalse(result.hasTeleports());
        assertTrue("All backwards segments should trigger flips", result.hasFlips());
        assertEquals(3, result.flips.size());
        
        // Verify ascending latitude order
        for (int i = 0; i < result.polyline.size() - 1; i++) {
            assertTrue("Point " + i + " should be before point " + (i + 1),
                    result.polyline.get(i).getLatitude() < result.polyline.get(i + 1).getLatitude());
        }
    }

    @Test
    public void testBuildPolylineWithAutoFlip_outAndBack() {
        RoutePolylineBuilder builder = new RoutePolylineBuilder();
        
        // Segment 1: A -> B -> C (going out)
        List<double[]> verts1 = Arrays.asList(
                new double[]{45.5, -122.6},
                new double[]{45.501, -122.601},
                new double[]{45.502, -122.602}
        );
        WaySegment seg1 = new WaySegment(123L, 0, 2, verts1);
        
        // Segment 2: C -> B -> A (coming back - same way, reversed)
        List<double[]> verts2 = Arrays.asList(
                new double[]{45.502, -122.602},
                new double[]{45.501, -122.601},
                new double[]{45.5, -122.6}
        );
        WaySegment seg2 = new WaySegment(123L, 2, 0, verts2);  // Same wayId, reversed
        
        RoutePolylineBuilder.PolylineWithTeleports result = 
                builder.buildPolylineWithAutoFlip(Arrays.asList(seg1, seg2));
        
        // Should have 5 points: A, B, C, B, A (out and back)
        assertEquals(5, result.polyline.size());
        assertFalse(result.hasTeleports());
        assertFalse(result.hasFlips());  // No flip needed, already in correct order
        
        // Verify the second segment is marked as reversed
        assertTrue(seg2.isReversed());
    }
}
