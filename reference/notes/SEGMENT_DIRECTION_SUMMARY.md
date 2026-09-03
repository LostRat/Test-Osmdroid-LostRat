# Segment Direction Detection - Quick Summary

## What Was Added

Enhanced the route_dev package to detect and handle segment direction issues, including automatic flipping for continuity.

## Key Features

### 1. Reversed Segment Detection
- `WaySegment.isReversed()` - identifies segments traversed backwards
- Automatically set based on vertex indices (startIndex > endIndex)
- Useful for "out and back" routes

### 2. Auto-Flip for Continuity
- `buildPolylineWithAutoFlip()` - automatically flips segments when needed
- Compares distance to first vs. last point of segment
- Flips if last point is closer to previous segment
- Records all flips for debugging

### 3. GPX Export with Direction Notation
- Reversed segments marked with `<pdx_osm:reversed>true</pdx_osm:reversed>`
- Includes comment explaining the reversal
- Preserves direction information for future processing

## Quick Usage

```java
// Build with auto-flip (RECOMMENDED)
RoutePolylineBuilder builder = new RoutePolylineBuilder();
PolylineWithTeleports result = builder.buildPolylineWithAutoFlip(segments);

// Check results
if (result.hasFlips()) {
    System.out.println("Flipped " + result.flips.size() + " segments");
}

if (result.hasTeleports()) {
    System.out.println("Still has " + result.teleports.size() + " ordering issues");
}

// Check individual segments
for (WaySegment seg : segments) {
    if (seg.isReversed()) {
        System.out.println("Way " + seg.wayId + " traversed backwards");
    }
}
```

## When to Use

### Use `buildPolylineWithAutoFlip()` when:
- Route may have "out and back" sections
- Segments might be oriented incorrectly
- You want automatic continuity fixing
- **Recommended for production use**

### Use `buildPolylineWithTeleportDetection()` when:
- You only want to detect issues, not fix them
- You need diagnostic information
- You'll handle fixes manually

### Use `buildPolyline()` when:
- Segments are known to be correctly oriented
- Performance is critical
- No direction checking needed

## Files Modified

1. **WaySegment.java** - Added `reversed` flag and helper methods
2. **RoutePolylineBuilder.java** - Added auto-flip methods and SegmentFlip class
3. **RouteSpecExporter.java** - Added reversed notation to GPX export
4. **RoutePolylineBuilderTest.java** - Added tests for new functionality

## Test Results

✅ All tests passing  
✅ 4 new test cases added  
✅ Covers normal, flip, and out-and-back scenarios  

## Documentation

- **[SEGMENT_DIRECTION_DETECTION.md](SEGMENT_DIRECTION_DETECTION.md)** - Complete guide
- **[route_dev_package_summary.md](route_dev_package_summary.md)** - Updated with new features
- **[ROUTE_DEV_DOCUMENTATION_INDEX.md](ROUTE_DEV_DOCUMENTATION_INDEX.md)** - Updated index

## Benefits

✅ Handles "out and back" routes correctly  
✅ Automatically fixes direction issues  
✅ Records all changes for debugging  
✅ Exports direction information to GPX  
✅ Maintains backward compatibility  
✅ Minimal performance overhead  

## Example: Out and Back Route

```
Trail: A ──→ B ──→ C ──→ D

Going out:
Segment 1: A → B → C → D (reversed=false)

Coming back:
Segment 2: D → C → B → A (reversed=true, same wayId)

Result: A → B → C → D → C → B → A (continuous)
```

## Next Steps

1. Use `buildPolylineWithAutoFlip()` in production code
2. Check `result.hasFlips()` to see if any segments were flipped
3. Review `result.flips` for debugging information
4. Export to GPX to preserve direction information
