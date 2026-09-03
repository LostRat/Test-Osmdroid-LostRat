# Route Dev Package Summary

## Overview

The `route_dev` package is a GPX-to-route-spec conversion pipeline that transforms GPS track data and OSM (OpenStreetMap) route geometries into structured route specifications. It analyzes a recorded GPS track against known OSM way geometries to identify which ways were traversed, finds intersections between ways, and produces an ordered sequence of route segments.

## Architecture

The package follows a **pipeline architecture** with five main processing steps:

```
GPX Track + OSM Routes → Step 1: Identify Walked Ways → Step 2: Find Intersections 
→ Step 3: Extract Segments → Step 3.5: Extend to Intersections → Step 4: Build Polyline → Route Spec Result
```

## Core Components

### 1. **GpxToRouteSpecConverter** (Facade)
- **Purpose**: Main entry point that orchestrates the entire conversion pipeline
- **Input**: `GpxTestHarness` (parsed GPX with track points and routes), `RouteDevConfig` (configuration)
- **Output**: `RouteSpecResult` (polyline, segments, optional refined track)
- **Key Features**:
  - Coordinates all pipeline steps
  - Optionally produces a "refined track" that snaps original track points to the route polyline while preserving timestamps (pace preservation)

### 2. **WayTraversalIdentifier** (Step 1)
- **Purpose**: Identifies which OSM ways were actually walked based on GPS track proximity
- **Algorithm**:
  1. Snaps each track point to the nearest OSM way (within `snapMeters` threshold)
  2. Groups consecutive track points on the same way into "runs"
  3. Filters runs by minimum traversed length (`minTraversalMeters`)
  4. Records start/end vertex indices for each run
- **Output**: List of `WalkedWay` objects ordered by track point index

### 3. **IntersectionFinder** (Step 2)
- **Purpose**: Finds nodes where two or more walked ways meet
- **Algorithm**:
  - Uses exact lat/lon/ele matching (formatted to ~1cm precision for lat/lon, 0.1m for elevation)
  - Builds a map of node keys to way vertices
  - Identifies nodes shared by at least two distinct ways
- **Output**: Set of `IntersectionNode` objects with references to all ways that share each node

### 4. **SegmentExtractor** (Step 3)
- **Purpose**: Splits walked ways at intersection points to create route segments
- **Algorithm**:
  1. For each walked way, identifies intersection vertices within its traversed range
  2. Splits the way at these intersection points
  3. Creates `WaySegment` objects for each sub-section
  4. Maintains traversal order from the original track
- **Output**: Ordered list of `WaySegment` objects

### 4.5. **IntersectionExtender** (Step 3.5)
- **Purpose**: Extends segment endpoints to include nearby intersection nodes
- **Problem Solved**: GPS fixes are typically 10-20m away from actual intersection nodes due to:
  - 15-second polling frequency at walking speed (~22m between fixes)
  - GPS accuracy limitations (~10m typical)
  - Track points don't land exactly on intersection nodes
- **Algorithm**:
  1. For each segment, checks if endpoints are within 30m of an intersection node
  2. Extends segment to include the nearest intersection if within threshold
  3. Handles both forward and backward traversals correctly
  4. Preserves traversal direction when extending
- **Output**: List of extended `WaySegment` objects with intersection nodes included
- **Threshold**: 30 meters (covers GPS offset + polling frequency margin)

### 5. **RoutePolylineBuilder** (Step 4)
- **Purpose**: Chains segments into a single continuous polyline with optional teleport detection and auto-flip
- **Algorithm**:
  - Concatenates segment vertices in order
  - Removes duplicate points at segment boundaries
  - **No continuity checking** - segments are chained as-is (basic mode)
  - **NEW: Teleport detection** - identifies jumps > 1000m between consecutive points
  - **NEW: Auto-flip** - automatically reverses segments to maintain continuity
- **Output**: List of `GeoPoint` objects forming the complete route
- **Teleport Detection Features**:
  - `detectTeleports(polyline)` - finds all jumps > 1000m in an existing polyline
  - `detectTeleports(polyline, threshold)` - custom distance threshold
  - `buildPolylineWithTeleportDetection(segments)` - builds polyline and detects teleports in one pass
  - Returns `TeleportJump` objects with: fromIndex, toIndex, distanceMeters, segmentIndex
- **Auto-Flip Features**:
  - `buildPolylineWithAutoFlip(segments)` - automatically flips segments for continuity
  - Detects when segment endpoints are reversed
  - Records which segments were flipped and why
  - Returns `SegmentFlip` objects with: segmentIndex, wayId, reason
  - Handles "out and back" routes correctly

### 6. **RouteSpecExporter**
- **Purpose**: Exports the route spec to GPX format
- **Features**:
  - Writes one `<rte>` element per way segment with `osm_id` extension
  - Optionally includes refined track as `<trk>` element
  - Adds metadata and timestamps

## Data Models

### WalkedWay
Represents one contiguous run of track points along an OSM way:
- `osmId`: OSM way identifier
- `totalTraversedMeters`: Length traversed in this run
- `firstTrkptIndex`, `lastTrkptIndex`: Track point range
- `startVertexIndex`, `endVertexIndex`: Vertex range on the way geometry

### IntersectionNode
A geographic point shared by multiple ways:
- `lat`, `lon`, `ele`: Coordinates
- `wayVertices`: List of (wayId, vertexIndex) references

### WaySegment
A portion of an OSM way between two vertices:
- `wayId`: OSM way identifier
- `startVertexIndex`, `endVertexIndex`: Vertex range
- `vertices`: List of [lat, lon] coordinate pairs
- `reversed`: True if traversed backwards from OSM source order (NEW)
- `getFirstPoint()`: First point in traversal order (NEW)
- `getLastPoint()`: Last point in traversal order (NEW)

### RouteSpecResult
Final output containing:
- `polyline`: Full route as GeoPoints
- `segments`: Ordered way segments
- `refinedTrack`: Optional snapped track points with timestamps
- `route`: Placeholder for TrailBind RouteDefinition (future integration)

## Configuration (RouteDevConfig)

- **snapMeters** (default: 40m): Maximum distance to consider a track point "on" a route
- **minTraversalMeters** (default: 50m): Minimum traversed length to include a way
- **preservePace** (default: false): Whether to generate refined track with pace preservation

## Known Issues

### Segment Ordering Bug

**Description**: Segments can be inserted out of order in the final polyline, resulting in sequences like `1,2,3,8,4,5,6,7,9` instead of `1,2,3,4,5,6,7,8,9`.

**Root Cause**: The `RoutePolylineBuilder` performs **no continuity checking** in basic mode. It simply chains segments in the order provided by `SegmentExtractor`, which follows the track traversal order. However:

1. **Track point snapping ambiguity**: When a track point is near multiple ways, it may snap to the wrong way
2. **Intersection detection gaps**: If ways don't share exact coordinate matches, intersections may be missed
3. **Segment extraction ordering**: The algorithm assumes track traversal order directly maps to correct segment order, but GPS noise, shortcuts, or backtracking can violate this assumption

**Detection**: The new `buildPolylineWithTeleportDetection()` method can identify these ordering issues by detecting "teleport jumps" where consecutive points are more than 1000 meters apart. Each detected jump includes:
- The polyline indices where the jump occurs
- The distance of the jump in meters
- The segment boundary where the jump happens

**Impact**: 
- Route polyline may have "teleport jumps" between non-adjacent segments
- Visual display shows incorrect routing
- Mock GPS replay follows incorrect path

**Solutions**:
1. **Auto-flip (NEW)**: Use `buildPolylineWithAutoFlip()` to automatically fix segment direction issues
2. **Post-processing segment reordering**: After extraction, analyze segment connectivity and reorder based on shared endpoints
3. **Graph-based routing**: Build a graph from segments and find the optimal path through all segments
4. **Improved intersection detection**: Use proximity-based matching instead of exact coordinate matching
5. **Track point filtering**: Remove outliers and smooth the track before way identification
6. **Teleport-based validation**: Use the detection to identify and flag problematic routes for manual review

### Segment Direction Issues

**Description**: Segments may be oriented incorrectly, especially in "out and back" routes where the same OSM way is traversed twice in opposite directions.

**Detection**: The `WaySegment.isReversed()` method identifies segments traversed backwards from OSM source order.

**Solution**: Use `buildPolylineWithAutoFlip()` to automatically flip segments when needed to maintain continuity. The method:
- Detects when a segment's last point is closer to the previous segment than its first point
- Automatically reverses the segment
- Records the flip for debugging and export
- Handles "out and back" routes correctly

**Export**: Reversed segments are marked in GPX output with `<pdx_osm:reversed>true</pdx_osm:reversed>` extension.

## Usage Example

```java
// Parse GPX
GpxTestHarness harness = new GpxTestHarness(gpxFile);

// Configure pipeline
RouteDevConfig config = new RouteDevConfig()
    .setSnapMeters(40.0)
    .setMinTraversalMeters(50.0)
    .setPreservePace(true);

// Convert
GpxToRouteSpecConverter converter = new GpxToRouteSpecConverter();
RouteSpecResult result = converter.convert(harness, config);

// Check for teleport jumps (segment ordering issues)
RoutePolylineBuilder builder = new RoutePolylineBuilder();
List<RoutePolylineBuilder.TeleportJump> teleports = 
    builder.detectTeleports(result.polyline);

if (!teleports.isEmpty()) {
    System.out.println("Warning: Found " + teleports.size() + " teleport jumps:");
    for (RoutePolylineBuilder.TeleportJump jump : teleports) {
        System.out.println("  " + jump);
    }
}

// Or build with detection in one pass
RoutePolylineBuilder.PolylineWithTeleports polylineResult = 
    builder.buildPolylineWithTeleportDetection(result.segments);

if (polylineResult.hasTeleports()) {
    System.out.println("Route has ordering issues!");
}

// Or build with automatic segment flipping (RECOMMENDED)
RoutePolylineBuilder.PolylineWithTeleports autoFlipResult = 
    builder.buildPolylineWithAutoFlip(result.segments);

if (autoFlipResult.hasFlips()) {
    System.out.println("Auto-flipped " + autoFlipResult.flips.size() + " segments:");
    for (RoutePolylineBuilder.SegmentFlip flip : autoFlipResult.flips) {
        System.out.println("  " + flip);
    }
}

if (autoFlipResult.hasTeleports()) {
    System.out.println("Still has " + autoFlipResult.teleports.size() + " teleports after auto-flip");
}

// Check for reversed segments
for (WaySegment segment : result.segments) {
    if (segment.isReversed()) {
        System.out.println("Way " + segment.wayId + " traversed backwards");
    }
}

// Export (reversed segments are marked in GPX)
RouteSpecExporter exporter = new RouteSpecExporter();
exporter.export(result, new File("output.gpx"));
```

## Dependencies

- **osmdroid**: For `GeoPoint` representation
- **Android Location API**: For `Location` objects
- **replay.core package**: For `GeoMath` utilities (`distanceMeters`, `pointToSegmentDistance`)
- **GpxTestHarness**: For GPX parsing and route data structures

## Future Enhancements

1. **Segment continuity validation**: Add checks to detect and fix ordering issues
2. **TrailBind integration**: Populate the `route` field in `RouteSpecResult`
3. **Highway type extensions**: Incorporate OSM highway type metadata into segments
4. **Multi-pass refinement**: Iteratively improve segment ordering and intersection detection
5. **Diagnostic output**: Add logging/debugging info about snapping decisions and segment ordering
