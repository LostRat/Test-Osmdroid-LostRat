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

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Utility class defining the set of walkable OSM highway types.
 * Used by trail-snapping logic to filter candidate ways to pedestrian-suitable surfaces.
 */
public final class HighwayTypes {

    /** Unmodifiable set of highway type strings representing surfaces suitable for pedestrian travel. */
    public static final Set<String> WALKABLE = Collections.unmodifiableSet(
        new HashSet<>(Arrays.asList(
            "path", "footway", "track", "steps",
            "cycleway", "bridleway", "pedestrian"
        ))
    );

    /** Returns true if the given highway type is in the walkable set. */
    public static boolean isWalkable(String highwayType) {
        return highwayType != null && WALKABLE.contains(highwayType);
    }

    private HighwayTypes() {} // prevent instantiation
}
