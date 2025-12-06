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
