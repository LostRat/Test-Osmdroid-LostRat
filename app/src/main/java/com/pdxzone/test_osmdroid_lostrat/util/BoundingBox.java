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

/** Simple immutable bounding box representation independent of osmdroid's BoundingBox. */
public final class BoundingBox {
    public final double north;
    public final double south;
    public final double east;
    public final double west;

    public BoundingBox(double north, double south, double east, double west) {
        this.north = north;
        this.south = south;
        this.east = east;
        this.west = west;
    }

    /** Returns the center latitude of the bounding box. */
    public double getCenterLatitude() {
        return (north + south) / 2.0;
    }

    /** Returns the center longitude of the bounding box. */
    public double getCenterLongitude() {
        return (east + west) / 2.0;
    }
}

