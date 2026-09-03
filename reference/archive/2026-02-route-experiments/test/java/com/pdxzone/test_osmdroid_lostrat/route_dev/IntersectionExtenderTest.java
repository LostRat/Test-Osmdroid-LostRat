package com.pdxzone.test_osmdroid_lostrat.route_dev;

import com.pdxzone.test_osmdroid_lostrat.replay.GpxTestHarness.OsmWayRoute;
import com.pdxzone.test_osmdroid_lostrat.replay.core.GeoMath;
import com.pdxzone.test_osmdroid_lostrat.replay.core.LatLon;

import org.junit.Test;
import org.osmdroid.util.GeoPoint;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.Assert.*;

public class IntersectionExtenderTest {

    // 1 deg lat approx 111km. 0.00001 deg approx 1.1m.
    // We need 100m way. 0.001 deg = 111m.

    @Test
    public void testExtendShortWayStrongEvidence() {
        // Way: 0..100m. Intersections at 0m and 100m.
        // User captured 30m..70m (40m coverage).
        // Ratio = 40/100 = 0.4 > 0.3. Should extend.
        
        long wayId = 100L;
        List<GeoPoint> points = createWayPoints(11, 10.0); // 0, 10, 20...100m
        OsmWayRoute route = new OsmWayRoute(wayId, "way", points, null, "path");
        Map<Long, OsmWayRoute> routes = new HashMap<>();
        routes.put(wayId, route);
        
        Set<IntersectionNode> nodes = new HashSet<>();
        nodes.add(createIntersection(wayId, 0));  // 0m
        nodes.add(createIntersection(wayId, 10)); // 100m
        
        // Segment 3->7 (30m to 70m)
        List<double[]> verts = extract(points, 3, 7);
        WaySegment seg = new WaySegment(wayId, 3, 7, verts, false);
        
        IntersectionExtender extender = new IntersectionExtender();
        List<WaySegment> input = Collections.singletonList(seg);
        List<WaySegment> result = extender.extendToIntersections(input, nodes, routes);
        
        assertEquals(1, result.size());
        assertEquals(0, result.get(0).startVertexIndex); // Extended to start
        assertEquals(10, result.get(0).endVertexIndex);  // Extended to end
    }

    @Test
    public void testRejectShortWayWeakEvidence() {
        // Way: 0..100m. Intersections at 0m and 100m.
        // User captured 0m..10m (10m coverage). Passing by a T.
        // Ratio = 10/100 = 0.1 < 0.3. 
        // Gaps: Start=0m (OK), End=90m (>50m).
        // Should extend start (proximity) but NOT end (weak evidence).
        
        long wayId = 100L;
        List<GeoPoint> points = createWayPoints(11, 10.0); // 0, 10, 20...100m
        OsmWayRoute route = new OsmWayRoute(wayId, "way", points, null, "path");
        Map<Long, OsmWayRoute> routes = new HashMap<>();
        routes.put(wayId, route);
        
        Set<IntersectionNode> nodes = new HashSet<>();
        nodes.add(createIntersection(wayId, 0));
        nodes.add(createIntersection(wayId, 10));
        
        // Segment 0->1 (0m to 10m)
        List<double[]> verts = extract(points, 0, 1);
        WaySegment seg = new WaySegment(wayId, 0, 1, verts, false);
        
        IntersectionExtender extender = new IntersectionExtender();
        List<WaySegment> input = Collections.singletonList(seg);
        List<WaySegment> result = extender.extendToIntersections(input, nodes, routes);
        
        assertEquals(1, result.size());
        assertEquals(0, result.get(0).startVertexIndex); // Already at 0
        assertEquals(1, result.get(0).endVertexIndex);   // Should NOT extend to 10
    }
    
    @Test
    public void testRejectLongWay() {
        // Way: 0..1000m. Intersections at 0m and 1000m.
        // User captured 400m..600m (200m coverage).
        // Ratio = 200/1000 = 0.2 < 0.3.
        // Length = 1000m > 500m.
        // Should NOT extend.
        
        long wayId = 200L;
        List<GeoPoint> points = createWayPoints(11, 100.0); // 0, 100, ... 1000m
        OsmWayRoute route = new OsmWayRoute(wayId, "way", points, null, "path");
        Map<Long, OsmWayRoute> routes = new HashMap<>();
        routes.put(wayId, route);
        
        Set<IntersectionNode> nodes = new HashSet<>();
        nodes.add(createIntersection(wayId, 0));
        nodes.add(createIntersection(wayId, 10));
        
        // Segment 4->6 (400m to 600m)
        List<double[]> verts = extract(points, 4, 6);
        WaySegment seg = new WaySegment(wayId, 4, 6, verts, false);
        
        IntersectionExtender extender = new IntersectionExtender();
        List<WaySegment> input = Collections.singletonList(seg);
        List<WaySegment> result = extender.extendToIntersections(input, nodes, routes);
        
        assertEquals(1, result.size());
        assertEquals(4, result.get(0).startVertexIndex); // No change
        assertEquals(6, result.get(0).endVertexIndex);   // No change
    }

    // Helpers
    private List<GeoPoint> createWayPoints(int count, double spacingMeters) {
        // 1 degree lat is ~111,111 meters
        double spacingDeg = spacingMeters / 111111.0;
        List<GeoPoint> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(new GeoPoint(45.0 + i*spacingDeg, -122.0));
        }
        return list;
    }
    
    private IntersectionNode createIntersection(long wayId, int index) {
        List<IntersectionNode.WayVertex> wvList = new ArrayList<>();
        wvList.add(new IntersectionNode.WayVertex(wayId, index));
        return new IntersectionNode(0, 0, 0, wvList);
    }
    
    private List<double[]> extract(List<GeoPoint> pts, int start, int end) {
        List<double[]> out = new ArrayList<>();
        int lo = Math.min(start, end);
        int hi = Math.max(start, end);
        for (int i=lo; i<=hi; i++) {
            out.add(new double[]{pts.get(i).getLatitude(), pts.get(i).getLongitude()});
        }
        if (start > end) Collections.reverse(out);
        return out;
    }
}
