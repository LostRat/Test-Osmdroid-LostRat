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

/**
 * Configuration for the GPX-to-route-spec conversion pipeline.
 */
public final class RouteDevConfig {

    /** Max distance (m) to consider a track point "on" a route. Default 40. */
    public double snapMeters = 40.0;

    /** Minimum traversed length (m) along a way to include it. Default 50. */
    public double minTraversalMeters = 50.0;

    /** If true, produce refined track with pace preserved (snapped to route polyline). */
    public boolean preservePace = false;

    public RouteDevConfig() {
    }

    public RouteDevConfig setSnapMeters(double snapMeters) {
        this.snapMeters = snapMeters;
        return this;
    }

    public RouteDevConfig setMinTraversalMeters(double minTraversalMeters) {
        this.minTraversalMeters = minTraversalMeters;
        return this;
    }

    public RouteDevConfig setPreservePace(boolean preservePace) {
        this.preservePace = preservePace;
        return this;
    }
}
