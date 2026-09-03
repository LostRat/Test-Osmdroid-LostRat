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

import java.util.Collections;
import java.util.List;

/**
 * A geographic node shared by two or more OSM ways (exact lat/lon/ele match).
 * Used as output of Step 2 (IntersectionFinder).
 */
public final class IntersectionNode {

    private final double lat;
    private final double lon;
    private final double ele;
    private final List<WayVertex> wayVertices;

    public IntersectionNode(double lat, double lon, double ele, List<WayVertex> wayVertices) {
        this.lat = lat;
        this.lon = lon;
        this.ele = ele;
        this.wayVertices = wayVertices == null ? Collections.emptyList() : wayVertices;
    }

    public double getLat() { return lat; }
    public double getLon() { return lon; }
    public double getEle() { return ele; }
    public List<WayVertex> getWayVertices() { return wayVertices; }

    /**
     * A (wayId, vertexIndex) reference to a vertex on an OSM way.
     */
    public static final class WayVertex {
        public final long wayId;
        public final int vertexIndex;

        public WayVertex(long wayId, int vertexIndex) {
            this.wayId = wayId;
            this.vertexIndex = vertexIndex;
        }
    }
}
