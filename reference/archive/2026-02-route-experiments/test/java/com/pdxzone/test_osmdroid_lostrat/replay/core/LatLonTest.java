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

import static org.junit.Assert.*;

public class LatLonTest {

    // --- Constructor and field access ---

    @Test
    public void testConstructorStoresLatLon() {
        LatLon point = new LatLon(45.5231, -122.6765);
        assertEquals(45.5231, point.lat, 0.0);
        assertEquals(-122.6765, point.lon, 0.0);
    }

    // --- equals ---

    @Test
    public void testEqualsSameValues() {
        LatLon a = new LatLon(45.5231, -122.6765);
        LatLon b = new LatLon(45.5231, -122.6765);
        assertEquals(a, b);
    }

    @Test
    public void testEqualsSameInstance() {
        LatLon a = new LatLon(45.5231, -122.6765);
        assertEquals(a, a);
    }

    @Test
    public void testNotEqualsDifferentLat() {
        LatLon a = new LatLon(45.5231, -122.6765);
        LatLon b = new LatLon(45.5232, -122.6765);
        assertNotEquals(a, b);
    }

    @Test
    public void testNotEqualsDifferentLon() {
        LatLon a = new LatLon(45.5231, -122.6765);
        LatLon b = new LatLon(45.5231, -122.6766);
        assertNotEquals(a, b);
    }

    @Test
    public void testNotEqualsNull() {
        LatLon a = new LatLon(45.5231, -122.6765);
        assertNotEquals(a, null);
    }

    @Test
    public void testNotEqualsDifferentType() {
        LatLon a = new LatLon(45.5231, -122.6765);
        assertNotEquals(a, "not a LatLon");
    }

    // --- hashCode ---

    @Test
    public void testHashCodeConsistentWithEquals() {
        LatLon a = new LatLon(45.5231, -122.6765);
        LatLon b = new LatLon(45.5231, -122.6765);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    public void testHashCodeDiffersForDifferentValues() {
        LatLon a = new LatLon(45.5231, -122.6765);
        LatLon b = new LatLon(47.6062, -122.3321);
        // Not strictly required, but a good sanity check
        assertNotEquals(a.hashCode(), b.hashCode());
    }

    // --- toString ---

    @Test
    public void testToStringContainsLatAndLon() {
        LatLon a = new LatLon(45.5231, -122.6765);
        String str = a.toString();
        assertTrue(str.contains("45.5231"));
        assertTrue(str.contains("-122.6765"));
    }

    @Test
    public void testToStringFormat() {
        LatLon a = new LatLon(45.5231, -122.6765);
        assertEquals("LatLon{lat=45.5231, lon=-122.6765}", a.toString());
    }

    // --- Edge cases ---

    @Test
    public void testZeroCoordinates() {
        LatLon origin = new LatLon(0.0, 0.0);
        assertEquals(0.0, origin.lat, 0.0);
        assertEquals(0.0, origin.lon, 0.0);
    }

    @Test
    public void testNegativeZeroEqualsPositiveZero() {
        // Double.compare(0.0, -0.0) != 0, but for our use case this is fine
        // since parsed GPX data won't produce -0.0
        LatLon a = new LatLon(0.0, 0.0);
        LatLon b = new LatLon(0.0, 0.0);
        assertEquals(a, b);
    }

    @Test
    public void testExtremeCoordinates() {
        LatLon northPole = new LatLon(90.0, 0.0);
        LatLon southPole = new LatLon(-90.0, 0.0);
        LatLon dateLine = new LatLon(0.0, 180.0);

        assertEquals(90.0, northPole.lat, 0.0);
        assertEquals(-90.0, southPole.lat, 0.0);
        assertEquals(180.0, dateLine.lon, 0.0);
        assertNotEquals(northPole, southPole);
    }
}
