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

public class HighwayTypesTest {

    @Test
    public void testWalkableTypesReturnTrue() {
        String[] walkable = {"path", "footway", "track", "steps", "cycleway", "bridleway", "pedestrian"};
        for (String type : walkable) {
            assertTrue("Expected " + type + " to be walkable", HighwayTypes.isWalkable(type));
        }
    }

    @Test
    public void testNonWalkableTypesReturnFalse() {
        assertFalse(HighwayTypes.isWalkable("service"));
        assertFalse(HighwayTypes.isWalkable("residential"));
        assertFalse(HighwayTypes.isWalkable("motorway"));
    }

    @Test
    public void testNullReturnsFalse() {
        assertFalse(HighwayTypes.isWalkable(null));
    }

    @Test
    public void testEmptyStringReturnsFalse() {
        assertFalse(HighwayTypes.isWalkable(""));
    }

    @Test
    public void testWalkableSetHasExactly7Entries() {
        assertEquals(7, HighwayTypes.WALKABLE.size());
    }

    @Test(expected = UnsupportedOperationException.class)
    public void testWalkableSetIsUnmodifiable() {
        HighwayTypes.WALKABLE.add("motorway");
    }
}
