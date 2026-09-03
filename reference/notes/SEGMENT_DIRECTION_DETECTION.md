# Segment Direction Detection and Auto-Flip

## Overview

The route_dev package now detects and handles segment direction issues, including automatic flipping of segments to maintain polyline continuity. This is especially important for "out and back" routes where the same OSM way is traversed twice in opposite directions.

## Problem Statement

### Issue 1: Reversed Segments
OSM ways have a defined direction (first vertex → last vertex). When a route traverses a way backwards, the segment vertices need to be reversed to match the actual travel direction.

### Issue 2: Out and Back Routes
When a route goes out on a trail and returns on the same trail, the same OSM way appears twice:
- First traversal: vertices 0 → 10 (forward)
- Second traversal: vertices 10 → 0 (backward)

### Issue 3: Segment Continuity
When building a polyline from multiple segments, they must connect end-to-end. If a segment is oriented incorrectly, it creates a discontinuity or teleport.

## Solution

### 1. Reversed Flag in WaySegment

Each `WaySegment` now tracks whether it's reversed from OSM source order:

```java
public final class WaySegment {
    public boolean isReversed();  // True if startIndex > endIndex
    public double[] getFirstPoint();  // First point in traversal order
    public double[] getLastPoint();   // Last point in traversal order
}
```

The `reversed` flag is automatically set based on the vertex indices:
- `startVertexIndex < endVertexIndex` → `reversed = false` (forward)
- `startVertexIndex > endVertexIndex` → `reversed = true` (backward)

### 2. Auto-Flip During Polyline Building

The `buildPolylineWithAutoFlip()` method automatically flips segments when needed:

```java
RoutePolylineBuilder builder = new RoutePolylineBuilder();
PolylineWithTeleports result = builder.buildPolylineWithAutoFlip(segments);

if (result.hasFlips()) {
    System.out.println("Flipped " + result.flips.size() + " segments");
    for (SegmentFlip flip : result.flips) {
        System.out.println(flip);
    }
}
```

**Algorithm**:
1. For each segment, check if it connects to the previous segment
2. Calculate distance from last polyline point to:
   - First point of segment
   - Last point of segment
3. If last point is closer, flip the segment
4. Record the flip for debugging/export

### 3. GPX Export with Reversed Notation

When exporting to GPX, reversed segments are marked with extensions:

```xml
<rte>
  <name>Way 123456</name>
  <extensions>
    <pdx_osm:osm_id>123456</pdx_osm:osm_id>
    <pdx_osm:reversed>true</pdx_osm:reversed>
    <pdx_osm:comment>Segment traversed backwards from OSM source order</pdx_osm:comment>
  </extensions>
  <rtept lat="45.5000" lon="-122.6000">
    <ele>0</ele>
  </rtept>
  <!-- more points -->
</rte>
```

## Usage Examples

### Example 1: Detect Reversed Segments

```java
for (WaySegment segment : result.segments) {
    if (segment.isReversed()) {
        System.out.println("Way " + segment.wayId + " traversed backwards");
        System.out.println("  OSM order: vertex " + segment.endVertexIndex + 
                         " → " + segment.startVertexIndex);
    }
}
```

### Example 2: Build with Auto-Flip

```java
RoutePolylineBuilder builder = new RoutePolylineBuilder();
PolylineWithTeleports result = builder.buildPolylineWithAutoFlip(segments);

System.out.println("Polyline points: " + result.polyline.size());
System.out.println("Teleports: " + result.teleports.size());
System.out.println("Flips: " + result.flips.size());

for (SegmentFlip flip : result.flips) {
    System.out.printf("Segment %d (way %d): %s%n", 
        flip.segmentIndex, flip.wayId, flip.reason);
}
```

### Example 3: Out and Back Route

```java
// Segment 1: Trail out (A → B → C)
WaySegment seg1 = new WaySegment(123L, 0, 2, vertices1);
System.out.println("Seg1 reversed: " + seg1.isReversed());  // false

// Segment 2: Trail back (C → B → A) - same way, opposite direction
WaySegment seg2 = new WaySegment(123L, 2, 0, vertices2);
System.out.println("Seg2 reversed: " + seg2.isReversed());  // true

// Build polyline
PolylineWithTeleports result = builder.buildPolylineWithAutoFlip(
    Arrays.asList(seg1, seg2));

// Result: A → B → C → B → A (continuous out-and-back)
```

## API Reference

### WaySegment

```java
public final class WaySegment {
    // Check if segment is reversed from OSM source order
    public boolean isReversed();
    
    // Get endpoints in traversal order
    public double[] getFirstPoint();
    public double[] getLastPoint();
}
```

### RoutePolylineBuilder

```java
// Build with automatic segment flipping
public PolylineWithTeleports buildPolylineWithAutoFlip(List<WaySegment> segments);
public PolylineWithTeleports buildPolylineWithAutoFlip(List<WaySegment> segments, double threshold);
```

### SegmentFlip

```java
public static final class SegmentFlip {
    public final int segmentIndex;  // Which segment was flipped
    public final long wayId;        // OSM way ID
    public final String reason;     // Why it was flipped
}
```

### PolylineWithTeleports

```java
public static final class PolylineWithTeleports {
    public final List<GeoPoint> polyline;
    public final List<TeleportJump> teleports;
    public final List<SegmentFlip> flips;  // NEW
    
    public boolean hasTeleports();
    public boolean hasFlips();  // NEW
}
```

## Visual Example

### Before Auto-Flip (Discontinuous)

```
Segment 1: A ──→ B ──→ C
                      ↓ (gap - segment 2 starts at D)
Segment 2: D ──→ C    (wrong orientation!)

Result: A → B → C → D → C (backtrack, not continuous)
```

### After Auto-Flip (Continuous)

```
Segment 1: A ──→ B ──→ C
                      ↓ (continuous - segment 2 flipped)
Segment 2: C ──→ D    (flipped!)

Result: A → B → C → D (continuous)
Flip recorded: Segment 1 (way 124): Last point closer (0.0m vs 150.0m)
```

### Out and Back Example

```
Trail: A ──→ B ──→ C ──→ D

Going out:
Segment 1: A → B → C → D (vertices 0→3, reversed=false)

Coming back:
Segment 2: D → C → B → A (vertices 3→0, reversed=true)

Final polyline: A → B → C → D → C → B → A
```

## When to Use Each Method

### buildPolyline()
- Basic polyline building
- No direction checking
- Fast, simple
- Use when segments are known to be correctly ordered

### buildPolylineWithTeleportDetection()
- Detects discontinuities
- No automatic fixing
- Use for quality checking and diagnostics

### buildPolylineWithAutoFlip()
- Automatically fixes direction issues
- Records what was changed
- Still detects remaining teleports
- **Recommended for production use**

## Configuration

Auto-flip uses the same threshold as teleport detection (default 1000m):

```java
// Use default 1000m threshold
PolylineWithTeleports result = builder.buildPolylineWithAutoFlip(segments);

// Use custom threshold
PolylineWithTeleports result = builder.buildPolylineWithAutoFlip(segments, 500.0);
```

## Interpreting Results

### No Flips, No Teleports
```
result.hasFlips() == false && result.hasTeleports() == false
```
✅ Perfect - segments are correctly ordered and oriented

### Flips, No Teleports
```
result.hasFlips() == true && result.hasTeleports() == false
```
✅ Good - auto-flip fixed direction issues, route is now continuous

### No Flips, Teleports
```
result.hasFlips() == false && result.hasTeleports() == true
```
⚠️ Problem - segments are out of order (not just reversed)

### Flips and Teleports
```
result.hasFlips() == true && result.hasTeleports() == true
```
⚠️ Problem - both direction and ordering issues

## GPX Export Format

### Normal Segment
```xml
<rte>
  <name>Way 123456</name>
  <extensions>
    <pdx_osm:osm_id>123456</pdx_osm:osm_id>
  </extensions>
  <!-- points in OSM source order -->
</rte>
```

### Reversed Segment
```xml
<rte>
  <name>Way 123456</name>
  <extensions>
    <pdx_osm:osm_id>123456</pdx_osm:osm_id>
    <pdx_osm:reversed>true</pdx_osm:reversed>
    <pdx_osm:comment>Segment traversed backwards from OSM source order</pdx_osm:comment>
  </extensions>
  <!-- points in reversed order (as traversed) -->
</rte>
```

## Testing

Run the test suite:
```bash
./gradlew :app:testDebugUnitTest
```

New tests include:
- `testWaySegment_reversedFlag()` - Verify reversed flag detection
- `testBuildPolylineWithAutoFlip_noFlipNeeded()` - Normal case
- `testBuildPolylineWithAutoFlip_flipNeeded()` - Flip required
- `testBuildPolylineWithAutoFlip_outAndBack()` - Out and back scenario

## Performance

- **Auto-flip overhead**: Minimal - one additional distance calculation per segment
- **Time complexity**: Still O(n) where n = number of points
- **Memory**: Small overhead for flip records (typically 0-5 flips per route)

## Future Enhancements

1. **Confidence scoring**: Rate flip decisions based on distance ratios
2. **Manual override**: Allow forcing specific segments to flip/not flip
3. **Visualization**: Highlight flipped segments on map display
4. **Statistics**: Track flip frequency across multiple routes
5. **Smart reordering**: Combine flip detection with segment reordering

## Related Features

- **Teleport Detection**: Identifies segment ordering issues
- **Segment Extraction**: Creates segments with correct vertex order
- **GPX Export**: Preserves direction information in output

## Summary

The segment direction detection and auto-flip feature:

✅ Automatically detects reversed segments  
✅ Fixes direction issues to maintain continuity  
✅ Handles "out and back" routes correctly  
✅ Records all changes for debugging  
✅ Exports direction information to GPX  
✅ Maintains backward compatibility  
✅ Fully tested with unit tests  
