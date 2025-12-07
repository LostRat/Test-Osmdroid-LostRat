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

import android.content.Context;
import android.graphics.Color;
import android.util.Log;

import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.Polyline;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import mil.nga.geopackage.GeoPackage;
import mil.nga.geopackage.GeoPackageManager;
import mil.nga.geopackage.features.user.FeatureCursor;
import mil.nga.geopackage.features.user.FeatureDao;
import mil.nga.geopackage.features.user.FeatureRow;
import mil.nga.geopackage.geom.GeoPackageGeometryData;
import mil.nga.sf.Geometry;
import mil.nga.sf.LineString;
import mil.nga.sf.MultiLineString;
import mil.nga.sf.Point;

public class GeoPackageUtils {

    private static final String TAG = "GeoPackageUtils";

    public static List<Overlay> loadFeatures(Context context, File gpkgFile) {
        List<Overlay> overlays = new ArrayList<>();
        Log.i(TAG, "Using GeoPackage library version: " + mil.nga.geopackage.GeoPackage.class.getPackage().getImplementationVersion());
        inspectWithSimpleSqlite(gpkgFile);
        GeoPackageManager manager = mil.nga.geopackage.GeoPackageFactory.getManager(context);
        GeoPackage geoPackage = null;

        if (!gpkgFile.exists()) {
            Log.e(TAG, "GeoPackage file does not exist: " + gpkgFile.getAbsolutePath());
            return overlays;
        }

        try {
            // --- IMPORTANT --- 
            // We use importGeoPackage instead of open because manager.open() was returning null
            // even for a valid GeoPackage file. This approach is more robust as it allows the
            // GeoPackageManager to manage the database internally.
            String dbName = gpkgFile.getName();
            if (!manager.exists(dbName)) {
                manager.importGeoPackage(dbName, gpkgFile);
            }
            geoPackage = manager.open(dbName);

            if (geoPackage == null) {
                Log.e(TAG, "Failed to open GeoPackage: " + gpkgFile.getAbsolutePath());
                return overlays;
            }

            List<String> featureTables = geoPackage.getFeatureTables();

            if (featureTables.isEmpty()) {
                Log.w(TAG, "No feature tables found in GeoPackage.");
                return overlays;
            }

            for (String tableName : featureTables) {
                FeatureDao featureDao = geoPackage.getFeatureDao(tableName);
                FeatureCursor cursor = featureDao.queryForAll();

                while (cursor.moveToNext()) {
                    FeatureRow row = cursor.getRow();
                    GeoPackageGeometryData geomData = row.getGeometry();
                    if (geomData != null && !geomData.isEmpty()) {
                        Geometry geometry = geomData.getGeometry();
                        overlays.addAll(createOverlaysFromGeometry(geometry, row));
                    }
                }
                cursor.close();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error reading GeoPackage features", e);
        } finally {
            if (geoPackage != null) {
                geoPackage.close();
            }
        }

        return overlays;
    }

    private static List<Overlay> createOverlaysFromGeometry(Geometry geometry, FeatureRow row) {
        List<Overlay> overlays = new ArrayList<>();
        int color = getColorFromRow(row); // You can customize this based on feature attributes

        if (geometry instanceof LineString) {
            overlays.add(createPolylineFromLineString((LineString) geometry, color, row));
        } else if (geometry instanceof MultiLineString) {
            for (LineString lineString : ((MultiLineString) geometry).getLineStrings()) {
                overlays.add(createPolylineFromLineString(lineString, color, row));
            }
        }
        // Add support for other geometry types (Points, Polygons) here if needed
        return overlays;
    }

    private static Polyline createPolylineFromLineString(LineString lineString, int color, FeatureRow row) {
        GeoPackagePolyline polyline = new GeoPackagePolyline(row);
        polyline.setColor(color);
        polyline.setWidth(18.0f); // Customize width as needed

        for (Point point : lineString.getPoints()) {
            polyline.addPoint(new org.osmdroid.util.GeoPoint(point.getY(), point.getX()));
        }
        return polyline;
    }

    private static int getColorFromRow(FeatureRow row) {
        // Example: Color based on a 'route' column.
        // You can adapt this to your specific data.
        if (row.hasColumn("route")) {
            try {
                String routeType = (String) row.getValue("route");
                if ("hiking".equals(routeType)) {
                    return Color.GREEN;
                }
            } catch (Exception e) {
                // Ignore if the column doesn't exist or has an unexpected type
            }
        }
        return Color.GRAY; // Default color
    }

    private static void inspectWithSimpleSqlite(File gpkgFile) {
        android.database.sqlite.SQLiteDatabase database = null;
        try {
            database = android.database.sqlite.SQLiteDatabase.openDatabase(
                    gpkgFile.getAbsolutePath(),
                    null,
                    android.database.sqlite.SQLiteDatabase.OPEN_READONLY
            );

            if (database.isOpen()) {
                Log.i(TAG, "Successfully opened GeoPackage with simple SQLite: " + gpkgFile.getAbsolutePath());
                android.database.Cursor cursor = database.rawQuery(
                        "SELECT name FROM sqlite_master WHERE type='table'",
                        null
                );

                Log.i(TAG, "Tables in GeoPackage (using simple SQLite):");
                while (cursor.moveToNext()) {
                    String tableName = cursor.getString(0);
                    Log.i(TAG, " - " + tableName);
                }
                cursor.close();
            } else {
                Log.e(TAG, "Failed to open GeoPackage with simple SQLite: " + gpkgFile.getAbsolutePath());
            }
        } catch (Exception e) {
            Log.e(TAG, "Error opening GeoPackage with simple SQLite: " + e.getMessage(), e);
        } finally {
            if (database != null && database.isOpen()) {
                database.close();
            }
        }
    }
}