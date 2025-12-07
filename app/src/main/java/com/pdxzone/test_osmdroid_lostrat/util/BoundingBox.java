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

