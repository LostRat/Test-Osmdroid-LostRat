package com.pdxzone.test_osmdroid_lostrat.util;

import org.osmdroid.util.GeoPoint;
import java.util.List;

/** Utility for computing a BoundingBox from a list of GeoPoints. */
public final class GPXBoundingBoxUtil {
    private GPXBoundingBoxUtil() { /* no instances */ }

    /**
     * Computes the minimal axis-aligned geographic bounding box that contains all points.
     * Returns null if the list is null or empty.
     */
    public static BoundingBox computeBoundingBox(List<GeoPoint> points) {
        if (points == null || points.isEmpty()) {
            return null;
        }
        double north = -90.0;
        double south = 90.0;
        double east = -180.0;
        double west = 180.0;

        boolean first = true;

        for (GeoPoint p : points) {
            double lat = p.getLatitude();
            double lon = p.getLongitude();

            if (first) {
                north = lat;
                south = lat;
                east = lon;
                west = lon;
                first = false;
            } else {
                if (lat > north) north = lat;
                if (lat < south) south = lat;
                if (lon > east) east = lon;
                if (lon < west) west = lon;
            }
        }
        return new BoundingBox(north, south, east, west);
    }
}
