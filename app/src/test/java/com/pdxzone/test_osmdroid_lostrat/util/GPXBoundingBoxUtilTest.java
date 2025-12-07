package com.pdxzone.test_osmdroid_lostrat.util;

import org.junit.Test;
import org.osmdroid.util.GeoPoint;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class GPXBoundingBoxUtilTest {
    @Test
    public void testComputeBoundingBox() {
        GeoPoint p1 = new GeoPoint(10.0, -20.0);
        GeoPoint p2 = new GeoPoint(15.0, -10.0);
        GeoPoint p3 = new GeoPoint(12.5, -15.0);
        BoundingBox box = GPXBoundingBoxUtil.computeBoundingBox(Arrays.asList(p1, p2, p3));
        assertNotNull(box);
        assertEquals(15.0, box.north, 0.00001);
        assertEquals(10.0, box.south, 0.00001);
        assertEquals(-10.0, box.east, 0.00001);
        assertEquals(-20.0, box.west, 0.00001);
    }

    @Test
    public void testComputeBoundingBox_SinglePoint() {
        GeoPoint p1 = new GeoPoint(10.0, -20.0);
        BoundingBox box = GPXBoundingBoxUtil.computeBoundingBox(Collections.singletonList(p1));
        assertNotNull(box);
        assertEquals(10.0, box.north, 0.00001);
        assertEquals(10.0, box.south, 0.00001);
        assertEquals(-20.0, box.east, 0.00001);
        assertEquals(-20.0, box.west, 0.00001);
    }

    @Test
    public void testComputeBoundingBox_NullOrEmpty() {
        assertNull(GPXBoundingBoxUtil.computeBoundingBox(null));
        assertNull(GPXBoundingBoxUtil.computeBoundingBox(Collections.emptyList()));
    }
}
