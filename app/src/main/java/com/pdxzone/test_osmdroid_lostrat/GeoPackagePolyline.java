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
package com.pdxzone.test_osmdroid_lostrat;

import android.view.View;

import com.google.android.material.snackbar.Snackbar;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polyline;

import java.util.HashMap;
import java.util.Map;

import mil.nga.geopackage.features.user.FeatureRow;

public class GeoPackagePolyline extends Polyline {

    private final Map<String, Object> attributes;

    public GeoPackagePolyline(FeatureRow row) {
        super();
        this.attributes = new HashMap<>();
        for (String columnName : row.getColumnNames()) {
            Object value = row.getValue(columnName);
            if (value != null) {
                this.attributes.put(columnName, value);
            }
        }

        // Set an ID for the polyline, e.g., using the primary key
        this.setId(String.valueOf(row.getId()));
    }

    @Override
    public boolean onClickDefault(Polyline polyline, MapView mapView, GeoPoint eventPos) {
        StringBuilder message = new StringBuilder();
        for (Map.Entry<String, Object> entry : attributes.entrySet()) {
            message.append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
        }

        Snackbar.make(mapView, message.toString(), Snackbar.LENGTH_LONG)
                .setAction("CLOSE", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        // No action needed, the Snackbar will dismiss itself
                    }
                })
                .show();

        return true; // Consume the event
    }
}
