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

import org.junit.Test;
import org.osmdroid.util.GeoPoint;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class GPXBoundingBoxUtilTest {
    @Test
    public void testComputeBoundingBox() {
        GeoPoint p1 = new GeoPoint(10.0, -20.0);
        GeoPoint p2 = new GeoPoint(15.0, -10.0);
        GeoPoint p3 = new GeoPoint(12.5, -15.0);
        BoundingBox box = GPXBoundingBoxUtil.computeBoundingBox(Arrays.asList(p1, p2, p3));
        assertNotNull(box);
        assertEquals(15.0, box.north, 0.00001);
        assertEquals(10.0, box.south, 0.00001);
        assertEquals(-10.0, box.east, 0.00001);
        assertEquals(-20.0, box.west, 0.00001);
    }

    @Test
    public void testComputeBoundingBox_SinglePoint() {
        GeoPoint p1 = new GeoPoint(10.0, -20.0);
        BoundingBox box = GPXBoundingBoxUtil.computeBoundingBox(Collections.singletonList(p1));
        assertNotNull(box);
        assertEquals(10.0, box.north, 0.00001);
        assertEquals(10.0, box.south, 0.00001);
        assertEquals(-20.0, box.east, 0.00001);
        assertEquals(-20.0, box.west, 0.00001);
    }

    @Test
    public void testComputeBoundingBox_NullOrEmpty() {
        assertNull(GPXBoundingBoxUtil.computeBoundingBox(null));
        assertNull(GPXBoundingBoxUtil.computeBoundingBox(Collections.emptyList()));
    }
}
