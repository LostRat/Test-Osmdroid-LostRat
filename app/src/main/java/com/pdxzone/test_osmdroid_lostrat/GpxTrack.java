package com.pdxzone.test_osmdroid_lostrat;

import org.osmdroid.util.GeoPoint;

import java.util.List;

public class GpxTrack {
    public final List<GeoPoint> points;
    public final List<Double> elevations;

    public GpxTrack(List<GeoPoint> points, List<Double> elevations) {
        this.points = points;
        this.elevations = elevations;
    }
}
