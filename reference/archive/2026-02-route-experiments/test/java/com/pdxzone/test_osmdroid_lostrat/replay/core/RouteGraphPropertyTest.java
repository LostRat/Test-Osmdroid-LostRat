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

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Property-based tests for highway type propagation through RouteGraph.
 *
 * Uses jqwik 1.9.2 for property-based testing. This is a pure Java class
 * with no Android dependencies, so jqwik runs directly with JUnit 5.
 */
class RouteGraphPropertyTest {

    // Feature: gpx-highway-type-extensions, Property 3: Highway type propagation through RouteGraph
    // **Validates: Requirements 3.3**

    @Property(tries = 100)
    void highwayTypePropagatedToGraphEdges(@ForAll("routeInputLists") List<RouteGraph.RouteInput> inputs) {
        // Feature: gpx-highway-type-extensions, Property 3: Highway type propagation through RouteGraph
        // Validates: Requirements 3.3

        RouteGraph graph = new RouteGraph(inputs, 0.1);

        for (GraphEdge edge : graph.getEdges()) {
            // Find the RouteInput that produced this edge (by osmId)
            RouteGraph.RouteInput matchingInput = null;
            for (RouteGraph.RouteInput input : inputs) {
                if (input.osmId == edge.osmId) {
                    matchingInput = input;
                    break;
                }
            }
            assertNotNull("Every edge should have a matching RouteInput by osmId: " + edge.osmId,
                    matchingInput);
            assertEquals("Highway type mismatch for osmId " + edge.osmId,
                    matchingInput.highwayType, edge.highwayType);
        }
    }

    @Provide
    Arbitrary<List<RouteGraph.RouteInput>> routeInputLists() {
        // Generate lists of 1-15 RouteInputs with guaranteed unique osmIds.
        // We generate a list size first, then create that many RouteInputs
        // with sequential osmIds to avoid collisions in the osmId-based lookup.
        return Arbitraries.integers().between(1, 15).flatMap(size -> {
            List<Arbitrary<RouteGraph.RouteInput>> arbitraries = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                final long osmId = i + 1; // unique sequential osmIds
                arbitraries.add(routeInputWithOsmId(osmId));
            }
            return Combinators.combine(arbitraries).as(list -> list);
        });
    }

    private Arbitrary<RouteGraph.RouteInput> routeInputWithOsmId(long osmId) {
        // Generate route names
        Arbitrary<String> names = Arbitraries.strings()
                .alpha().ofMinLength(1).ofMaxLength(15);

        // Generate non-null highway type strings
        Arbitrary<String> highwayTypes = Arbitraries.oneOf(
                Arbitraries.of("path", "footway", "track", "steps", "cycleway",
                        "bridleway", "pedestrian", "service", "residential", "motorway"),
                Arbitraries.strings().alpha().ofMinLength(1).ofMaxLength(20)
        );

        // Generate lists of 2-5 LatLon points with valid lat/lon ranges
        Arbitrary<List<LatLon>> pointLists = latLonPointList();

        return Combinators.combine(names, pointLists, highwayTypes)
                .as((name, points, highwayType) ->
                        new RouteGraph.RouteInput(osmId, name, points, highwayType));
    }

    private Arbitrary<List<LatLon>> latLonPointList() {
        // Generate 2-5 points with valid lat/lon ranges
        // Use a constrained range; 0.1m merge tolerance means only nearly-identical
        // points would merge, so random coordinates are safe
        Arbitrary<LatLon> latLonArbitrary = Combinators.combine(
                Arbitraries.doubles().between(-85.0, 85.0),
                Arbitraries.doubles().between(-179.0, 179.0)
        ).as(LatLon::new);

        return latLonArbitrary.list().ofMinSize(2).ofMaxSize(5);
    }
}
