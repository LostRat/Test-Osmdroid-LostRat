# Teleport Detection Feature

## Quick Start

The `route_dev` package now automatically detects "teleport jumps" - large gaps (>1000m) between consecutive points in the route polyline that indicate segment ordering issues.

```java
// Convert GPX to route spec
GpxToRouteSpecConverter converter = new GpxToRouteSpecConverter();
RouteSpecResult result = converter.convert(harness, config);

// Check for teleports (automatically detected)
if (result.hasTeleports()) {
    System.out.println("Warning: Route has ordering issues!");
    for (RoutePolylineBuilder.TeleportJump jump : result.teleports) {
        System.out.println(jump);
    }
}
```

## What Problem Does This Solve?

The route_dev pipeline can produce routes with segments out of order, like `1→2→3→8→4→5→6→7→9` instead of `1→2→3→4→5→6→7→8→9`. This creates "teleport jumps" where the route suddenly jumps from one location to a distant location.

Teleport detection identifies these issues automatically so you can:
- Warn users about route quality problems
- Debug segment ordering algorithms
- Trigger automatic reordering (future enhancement)
- Log problematic routes for analysis

## Documentation

- **[route_dev_package_summary.md](route_dev_package_summary.md)** - Complete package overview
- **[route_dev_teleport_detection_example.md](route_dev_teleport_detection_example.md)** - Usage examples
- **[teleport_detection_diagram.md](teleport_detection_diagram.md)** - Visual guide with diagrams
- **[TELEPORT_DETECTION_CHANGES.md](TELEPORT_DETECTION_CHANGES.md)** - Technical changes summary

## Key Features

✅ **Automatic Detection** - Built into `GpxToRouteSpecConverter.convert()`  
✅ **Zero Breaking Changes** - Existing code works without modification  
✅ **Configurable Threshold** - Default 1000m, adjustable for different use cases  
✅ **Detailed Information** - Exact location, distance, and segment boundary for each jump  
✅ **Efficient** - O(n) time complexity with minimal overhead  
✅ **Well-Tested** - Comprehensive unit tests included  

## API Overview

### TeleportJump
```java
public static final class TeleportJump {
    public final int fromIndex;          // Where the jump starts
    public final int toIndex;            // Where the jump lands
    public final double distanceMeters;  // How far the jump is
    public final int segmentIndex;       // Which segment boundary
}
```

### RouteSpecResult
```java
public final class RouteSpecResult {
    public final List<TeleportJump> teleports;  // Detected jumps
    public boolean hasTeleports();              // Convenience check
}
```

### RoutePolylineBuilder
```java
// Detect in existing polyline
List<TeleportJump> detectTeleports(List<GeoPoint> polyline)
List<TeleportJump> detectTeleports(List<GeoPoint> polyline, double threshold)

// Build with detection
PolylineWithTeleports buildPolylineWithTeleportDetection(List<WaySegment> segments)
PolylineWithTeleports buildPolylineWithTeleportDetection(List<WaySegment> segments, double threshold)
```

## Example Output

```
TeleportJump{fromIndex=42, toIndex=43, distance=2347.5m, segmentIndex=3}
TeleportJump{fromIndex=89, toIndex=90, distance=1823.2m, segmentIndex=7}
```

This tells you:
- There are 2 teleport jumps in the route
- First jump: 2.3km between points 42 and 43 (at segment boundary 3)
- Second jump: 1.8km between points 89 and 90 (at segment boundary 7)

## When to Use Different Thresholds

| Use Case | Threshold | Rationale |
|----------|-----------|-----------|
| Urban walking | 1000m (default) | 5-10x typical intersection spacing |
| Trail hiking | 1000m (default) | 2-5x typical intersection spacing |
| Rural roads | 2000m | Long straight segments |
| Dense urban | 500m | Very short segments |

## Integration Examples

### Log Warning
```java
if (result.hasTeleports()) {
    Log.w(TAG, "Route quality issue: " + result.teleports.size() + " teleports");
}
```

### Show User Dialog
```java
if (result.hasTeleports()) {
    showWarningDialog(
        "Route may have gaps or ordering issues. " +
        "Navigation accuracy may be reduced."
    );
}
```

### Mark on Map
```java
for (TeleportJump jump : result.teleports) {
    GeoPoint location = result.polyline.get(jump.fromIndex);
    addWarningMarker(location, "Gap: " + (int)jump.distanceMeters + "m");
}
```

### Reject Poor Quality Routes
```java
if (result.teleports.size() >= 3) {
    throw new RouteQualityException(
        "Route has too many discontinuities: " + result.teleports.size()
    );
}
```

## Testing

Run the test suite:
```bash
./gradlew :app:testDebugUnitTest
```

Tests are located in:
```
app/src/test/java/com/pdxzone/test_osmdroid_lostrat/route_dev/RoutePolylineBuilderTest.java
```

## Performance

- **Time Complexity**: O(n) where n = number of points
- **Space Complexity**: O(t) where t = number of teleports (typically 0-5)
- **Overhead**: Minimal - uses efficient Haversine distance calculation
- **Impact**: Negligible on overall conversion time

## Future Enhancements

Based on this foundation, potential improvements include:

1. **Automatic Reordering** - Use teleport info to fix segment order
2. **Confidence Scoring** - Rate route quality (0-100%)
3. **Graph-Based Routing** - Build connectivity graph and find optimal path
4. **Visual Debugging** - Highlight problematic segments on map
5. **Statistical Analysis** - Track patterns across multiple routes

## Files Modified

- `RoutePolylineBuilder.java` - Added detection methods
- `RouteSpecResult.java` - Added teleports field
- `GpxToRouteSpecConverter.java` - Integrated detection

## Files Created

- `RoutePolylineBuilderTest.java` - Unit tests
- `route_dev_package_summary.md` - Package documentation
- `route_dev_teleport_detection_example.md` - Usage guide
- `teleport_detection_diagram.md` - Visual guide
- `TELEPORT_DETECTION_CHANGES.md` - Technical changes
- `README_TELEPORT_DETECTION.md` - This file

## Questions?

See the detailed documentation files listed above, or review the inline Javadoc comments in the source code.
