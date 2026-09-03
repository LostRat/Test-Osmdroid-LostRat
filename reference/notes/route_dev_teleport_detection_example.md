# Teleport Detection in route_dev Package

## Overview

The `RoutePolylineBuilder` now includes teleport detection to identify segment ordering issues where consecutive points in the route polyline are more than 1000 meters apart.

## What is a Teleport?

A "teleport" is a large jump in the route polyline that indicates segments are out of order. For example, if your route should be `1→2→3→4→5→6→7→8→9`, but segments are ordered incorrectly, you might get `1→2→3→8→4→5→6→7→9`, where there's a large jump from point 3 to point 8.

## Usage

### Basic Detection on Existing Polyline

```java
RoutePolylineBuilder builder = new RoutePolylineBuilder();
List<GeoPoint> polyline = result.polyline;

// Detect teleports with default threshold (1000m)
List<RoutePolylineBuilder.TeleportJump> teleports = builder.detectTeleports(polyline);

if (!teleports.isEmpty()) {
    System.out.println("Found " + teleports.size() + " teleport jumps:");
    for (RoutePolylineBuilder.TeleportJump jump : teleports) {
        System.out.println(jump);
        // Output: TeleportJump{fromIndex=42, toIndex=43, distance=2347.5m, segmentIndex=-1}
    }
}
```

### Custom Threshold

```java
// Detect jumps larger than 500 meters
List<RoutePolylineBuilder.TeleportJump> teleports = 
    builder.detectTeleports(polyline, 500.0);
```

### Build with Detection (Recommended)

```java
RoutePolylineBuilder builder = new RoutePolylineBuilder();

// Build polyline and detect teleports in one pass
RoutePolylineBuilder.PolylineWithTeleports result = 
    builder.buildPolylineWithTeleportDetection(segments);

List<GeoPoint> polyline = result.polyline;
List<RoutePolylineBuilder.TeleportJump> teleports = result.teleports;

if (result.hasTeleports()) {
    System.out.println("Warning: Route has " + teleports.size() + " ordering issues");
    
    for (RoutePolylineBuilder.TeleportJump jump : teleports) {
        System.out.printf("Segment %d: Jump of %.1fm from index %d to %d%n",
            jump.segmentIndex, jump.distanceMeters, jump.fromIndex, jump.toIndex);
    }
}
```

### Integrated with GpxToRouteSpecConverter

The converter now automatically detects teleports:

```java
GpxToRouteSpecConverter converter = new GpxToRouteSpecConverter();
RouteSpecResult result = converter.convert(harness, config);

// Check for teleports
if (result.hasTeleports()) {
    System.out.println("Route has segment ordering issues!");
    System.out.println("Teleports detected: " + result.teleports.size());
    
    for (RoutePolylineBuilder.TeleportJump jump : result.teleports) {
        System.out.println("  " + jump);
    }
}
```

## TeleportJump Object

Each detected teleport contains:

- **fromIndex**: Index in the polyline where the jump starts
- **toIndex**: Index in the polyline where the jump lands (always fromIndex + 1)
- **distanceMeters**: Distance of the jump in meters
- **segmentIndex**: Which segment boundary caused the jump (when using `buildPolylineWithTeleportDetection`)

## Example Output

```
Warning: Route has 2 ordering issues
Segment 3: Jump of 2347.5m from index 42 to 43
Segment 7: Jump of 1823.2m from index 89 to 90
```

This indicates:
1. Between segment 2 and segment 3, there's a 2.3km jump
2. Between segment 6 and segment 7, there's a 1.8km jump

## Interpreting Results

### No Teleports
If `result.hasTeleports()` returns `false`, the segments are properly ordered and form a continuous route.

### Teleports Detected
If teleports are found, it means:
1. Segments are out of order (most common)
2. There are gaps in the route data
3. Track point snapping was incorrect
4. Intersection detection missed some connections

### Next Steps

When teleports are detected:

1. **Log for debugging**: Record which segments are problematic
2. **Visual inspection**: Display the route on a map to see the jumps
3. **Manual correction**: Reorder segments manually if needed
4. **Algorithm improvement**: Adjust snap distance, minimum traversal length, or intersection detection
5. **Post-processing**: Implement segment reordering based on connectivity

## Configuration

The default threshold is 1000 meters, which is appropriate for:
- Urban walking routes
- Trail hiking routes
- Cycling routes

You may want to adjust the threshold for:
- **Shorter threshold (500m)**: Dense urban areas with many short segments
- **Longer threshold (2000m)**: Rural areas with long straight segments

## Performance

Teleport detection adds minimal overhead:
- O(n) time complexity where n = number of points in polyline
- Uses efficient Haversine distance calculation
- Integrated detection during polyline building has no additional cost
