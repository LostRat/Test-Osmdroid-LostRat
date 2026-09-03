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

import net.jqwik.api.*;

import static org.junit.Assert.*;

/**
 * Property-based tests for HighwayTypes utility class.
 *
 * Uses jqwik 1.9.2 for property-based testing. This is a pure Java class
 * with no Android dependencies, so jqwik runs directly with JUnit 5.
 */
class HighwayTypesPropertyTest {

    // Feature: gpx-highway-type-extensions, Property 4: isWalkable consistency with WALKABLE set
    // **Validates: Requirements 4.2, 4.3**

    @Property(tries = 100)
    void isWalkableConsistentWithWalkableSet(@ForAll("highwayTypeStrings") String s) {
        assertEquals("isWalkable inconsistent with WALKABLE.contains for: " + s,
                HighwayTypes.WALKABLE.contains(s), HighwayTypes.isWalkable(s));
    }

    @Property(tries = 1)
    void isWalkableReturnsFalseForNull() {
        assertFalse("isWalkable should return false for null", HighwayTypes.isWalkable(null));
    }

    @Provide
    Arbitrary<String> highwayTypeStrings() {
        // Mix of walkable types, non-walkable types, and arbitrary strings
        Arbitrary<String> walkable = Arbitraries.of(
            "path", "footway", "track", "steps", "cycleway", "bridleway", "pedestrian"
        );
        Arbitrary<String> nonWalkable = Arbitraries.of(
            "service", "residential", "motorway", "primary", "secondary", ""
        );
        Arbitrary<String> random = Arbitraries.strings().ofMinLength(0).ofMaxLength(30);
        return Arbitraries.oneOf(walkable, nonWalkable, random);
    }
}
