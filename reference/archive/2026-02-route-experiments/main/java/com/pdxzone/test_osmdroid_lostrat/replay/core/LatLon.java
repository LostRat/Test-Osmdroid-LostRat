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

/**
 * Immutable value class representing a geographic coordinate (latitude, longitude).
 * <p>
 * Uses only standard Java types — no Android-specific imports.
 * Equality and hash code are based on exact double comparison, which is sufficient
 * for graph node identity since values come from the same parsed source.
 */
public final class LatLon {

    public final double lat;
    public final double lon;

    public LatLon(double lat, double lon) {
        this.lat = lat;
        this.lon = lon;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof LatLon)) return false;
        LatLon other = (LatLon) obj;
        return Double.compare(this.lat, other.lat) == 0
                && Double.compare(this.lon, other.lon) == 0;
    }

    @Override
    public int hashCode() {
        long latBits = Double.doubleToLongBits(lat);
        long lonBits = Double.doubleToLongBits(lon);
        int result = (int) (latBits ^ (latBits >>> 32));
        result = 31 * result + (int) (lonBits ^ (lonBits >>> 32));
        return result;
    }

    @Override
    public String toString() {
        return "LatLon{lat=" + lat + ", lon=" + lon + "}";
    }
}
