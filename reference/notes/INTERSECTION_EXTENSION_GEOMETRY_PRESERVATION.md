# Intersection Extension: Geometry Preservation

## How It Works

The `IntersectionExtender` **already preserves all OSM way geometry** when extending segments to intersections. It doesn't just add a single intersection point - it extends the segment's vertex range to include all intermediate vertices.

## Example

### Scenario
```
OSM Way A has 15 vertices (0-14):
  v0 ─ v1 ─ v2 ─ v3 ─ v4 ─ v5 ─ v6 ─ v7 ─ v8 ─ v9 ─ v10 ─ v11 ─ v12 ─ v13 ─ v14
                                                                              ↑
                                                                        intersection

GPS track points snap to positions around v8-v10
Segment created: vi 8→10 (3 vertices: v8, v9, v10)
Intersection at v14 is 18m from v10 (within 30m threshold)
```

### Extension Process

1. **Find nearest intersection**: v14 is 18m from segment endpoint v10
2. **Extend vertex range**: `newEnd = 14` (was 10)
3. **Re-extract vertices**: `extractVertices(wayPoints, 8, 14)`
4. **Result**: Segment now includes vertices [v8, v9, v10, v11, v12, v13, v14]

### Geometry Preserved

The extended segment now includes **all 7 vertices** (not just 3), preserving:
- ✅ Curves between v10 and v14
- ✅ Switchbacks between v10 and v14  
- ✅ All intermediate geometry
- ✅ Full OSM way detail

## Code Implementation

```java
// From IntersectionExtender.extendSegment()

// Original segment: vi 8→10
int newStart = 8;
int newEnd = 10;

// Find intersection at v14 (18m from v10)
IntersectionNode.WayVertex nearestToEnd = findNearestIntersection(...);
if (nearestToEnd != null) {
    int intersectionVi = nearestToEnd.vertexIndex;  // 14
    if (intersectionVi > hi) {  // 14 > 10
        newEnd = intersectionVi;  // newEnd = 14
    }
}

// Re-extract ALL vertices between 8 and 14
List<double[]> newVertices = extractVertices(wayPoints, 8, 14);
// Returns: [v8, v9, v10, v11, v12, v13, v14] - 7 vertices!

return new WaySegment(wayId, 8, 14, newVertices);
```

## extractVertices() Implementation

```java
private static List<double[]> extractVertices(List<GeoPoint> points, int startIndex, int endIndex) {
    List<double[]> out = new ArrayList<>();
    int lo = Math.min(startIndex, endIndex);  // 8
    int hi = Math.max(startIndex, endIndex);  // 14
    
    // Loop through ALL vertices from 8 to 14 inclusive
    for (int i = lo; i <= hi && i < points.size(); i++) {
        GeoPoint gp = points.get(i);
        out.add(new double[]{gp.getLatitude(), gp.getLongitude()});
    }
    
    // Result: [v8, v9, v10, v11, v12, v13, v14]
    return out;
}
```

## Visual Comparison

### Before Extension (GPS-snapped only)
```
Segment vertices: v8 ─ v9 ─ v10
                              
Missing geometry:              v11 ─ v12 ─ v13 ─ v14 (intersection)
                                    ↓      ↓      ↓
                              (curves/switchbacks lost)
```

### After Extension (includes all OSM vertices)
```
Segment vertices: v8 ─ v9 ─ v10 ─ v11 ─ v12 ─ v13 ─ v14 (intersection)
                                    ↑      ↑      ↑
                              (curves/switchbacks preserved!)
```

## Real-World Example

### Forest Park Trail with Switchback

```
OSM way vertices:
v0: (45.5000, -122.6000)
v1: (45.5001, -122.6001)  ← GPS snaps here (segment start)
v2: (45.5002, -122.6002)  ← curve point
v3: (45.5003, -122.6001)  ← switchback turn
v4: (45.5004, -122.6002)  ← curve point
v5: (45.5005, -122.6003)  ← GPS snaps here (segment end)
v6: (45.5006, -122.6004)  ← curve point
v7: (45.5007, -122.6005)  ← curve point
v8: (45.5008, -122.6006)  ← intersection (25m from v5)

Without extension:
  Segment: v1→v5 (5 vertices)
  Missing: v6, v7, v8 (3 vertices with curves)
  Gap: 25m to intersection

With extension:
  Segment: v1→v8 (8 vertices)
  Includes: ALL vertices including curves at v6, v7
  Gap: 0m (reaches intersection)
```

## Benefits

1. **Full geometry preservation**: All OSM way detail is retained
2. **Accurate rendering**: Curves and switchbacks display correctly
3. **Better navigation**: Route follows actual path geometry
4. **No interpolation needed**: Uses actual OSM vertices, not approximations

## Verification

You can verify this behavior by:

1. **Checking segment vertex count**: Extended segments have more vertices
2. **Inspecting vertex indices**: `startVertexIndex` and `endVertexIndex` change
3. **Examining vertices array**: Contains all intermediate points
4. **Visual inspection**: Rendered route shows curves/switchbacks

## Test Case

See `IntersectionExtenderTest.testExtendSegmentToNearbyIntersection()`:

```java
// Way with 3 vertices: v0, v1, v2
// Segment: v0→v1 (2 vertices)
// Intersection at v2
// After extension: v0→v2 (3 vertices)

assertEquals(3, result.getVertices().size());  // Includes v0, v1, v2
```

If there were 10 vertices between v1 and v2, the result would have 12 vertices (v0 through v11).

## Conclusion

The `IntersectionExtender` **already implements the desired behavior**:
- ✅ Extends segment vertex indices (not just adds a point)
- ✅ Includes all intermediate OSM way vertices
- ✅ Preserves curves, switchbacks, and geometry detail
- ✅ Modifies the route_spec definition (vertex range)
- ✅ No additional implementation needed

The feature works exactly as you described in your request!
