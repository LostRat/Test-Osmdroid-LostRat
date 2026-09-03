# Short Connector Way Insertion - Design Document

## Problem Statement

Short OSM ways that connect two intersections are often missed by the initial way identification because:
- They're too short to accumulate enough GPS fixes (< `minTraversalMeters` threshold, typically 50m)
- GPS fixes are 15 seconds apart (~22m at walking speed)
- A 30-40m connector way might only have 1-2 GPS fixes, failing the minimum traversal filter

However, we **did traverse these connectors** - the GPS track goes through them. Currently they're rendered as straight lines between intersections, losing the actual path geometry.

## Current State

```
Segment A: Way 100, ends at intersection I1 (45.5005, -122.6000)
Gap: 35 meters (straight line)
Segment B: Way 200, starts at intersection I2 (45.5008, -122.6001)

Connector Way 150 exists:
- Length: 35 meters
- Vertices: 5 points with curve
- Connects I1 to I2
- NOT in walked ways list (too short)
```

## Solution: Gap-Filling Connector Insertion

### Algorithm

**Step 3.75: Insert Short Connectors** (between Step 3.5 and Step 4)

```
For each pair of consecutive segments (A, B):
  1. Check if gap exists between A.end and B.start
  2. If gap > threshold (e.g., 5m) and gap < max (e.g., 100m):
     a. Find OSM ways that connect A.end intersection to B.start intersection
     b. Filter to ways that:
        - Share node with A.end intersection
        - Share node with B.start intersection
        - Are shorter than gap distance + margin
     c. If exactly one candidate found:
        - Insert as new segment between A and B
        - Use full way geometry (all vertices)
     d. If multiple candidates:
        - Choose shortest way
        - Or skip (ambiguous)
```

### Thresholds

- **Min gap**: 5 meters (below this, segments already touch)
- **Max gap**: 100 meters (above this, probably not a simple connector)
- **Connector length**: Must be < gap distance * 1.5 (sanity check)

### Data Structures

```java
public class ConnectorCandidate {
    long wayId;
    int startVertexIndex;  // Vertex that matches first intersection
    int endVertexIndex;    // Vertex that matches second intersection
    double length;         // Total way length
    List<double[]> vertices;
}
```

## Implementation Plan

### 1. Create ShortConnectorInserter Class

```java
public class ShortConnectorInserter {
    private static final double MIN_GAP_METERS = 5.0;
    private static final double MAX_GAP_METERS = 100.0;
    private static final double LENGTH_MARGIN = 1.5;
    
    public List<WaySegment> insertConnectors(
        List<WaySegment> segments,
        Set<IntersectionNode> intersections,
        Map<Long, GpxTestHarness.OsmWayRoute> allRoutes
    );
    
    private ConnectorCandidate findConnector(
        WaySegment segA,
        WaySegment segB,
        Set<IntersectionNode> intersections,
        Map<Long, GpxTestHarness.OsmWayRoute> allRoutes
    );
}
```

### 2. Integration Point

```java
// In GpxToRouteSpecConverter.convert()

// Step 3: Extract segments
List<WaySegment> segments = extractor.extractSegments(...);

// Step 3.5: Extend to intersections
segments = intersectionExtender.extendToIntersections(...);

// Step 3.75: Insert short connectors (NEW)
ShortConnectorInserter connectorInserter = new ShortConnectorInserter();
segments = connectorInserter.insertConnectors(segments, intersections, routesByWayId);

// Step 4: Build polyline
RoutePolylineBuilder polylineBuilder = new RoutePolylineBuilder();
```

### 3. Connector Identification Logic

```java
private ConnectorCandidate findConnector(
    WaySegment segA,
    WaySegment segB,
    Set<IntersectionNode> intersections,
    Map<Long, GpxTestHarness.OsmWayRoute> allRoutes) {
    
    // Get endpoints
    double[] aEnd = segA.getLastPoint();
    double[] bStart = segB.getFirstPoint();
    
    // Calculate gap
    double gap = GeoMath.distanceMeters(
        new LatLon(aEnd[0], aEnd[1]),
        new LatLon(bStart[0], bStart[1])
    );
    
    // Check if gap is in valid range
    if (gap < MIN_GAP_METERS || gap > MAX_GAP_METERS) {
        return null;
    }
    
    // Find intersections at endpoints
    IntersectionNode aEndIntersection = findIntersectionAt(aEnd, intersections);
    IntersectionNode bStartIntersection = findIntersectionAt(bStart, intersections);
    
    if (aEndIntersection == null || bStartIntersection == null) {
        return null;
    }
    
    // Find ways that connect these intersections
    List<ConnectorCandidate> candidates = new ArrayList<>();
    
    for (Map.Entry<Long, GpxTestHarness.OsmWayRoute> entry : allRoutes.entrySet()) {
        long wayId = entry.getKey();
        GpxTestHarness.OsmWayRoute route = entry.getValue();
        
        // Skip if already in segments
        if (isWayInSegments(wayId, segments)) {
            continue;
        }
        
        // Check if way connects the two intersections
        ConnectorCandidate candidate = checkIfConnects(
            wayId, route, aEndIntersection, bStartIntersection, gap
        );
        
        if (candidate != null) {
            candidates.add(candidate);
        }
    }
    
    // Return best candidate (shortest)
    if (candidates.isEmpty()) {
        return null;
    }
    
    candidates.sort((a, b) -> Double.compare(a.length, b.length));
    return candidates.get(0);
}
```

### 4. Connection Verification

```java
private ConnectorCandidate checkIfConnects(
    long wayId,
    GpxTestHarness.OsmWayRoute route,
    IntersectionNode int1,
    IntersectionNode int2,
    double maxLength) {
    
    // Find vertices that match intersections
    Integer vi1 = findVertexAtIntersection(route, int1);
    Integer vi2 = findVertexAtIntersection(route, int2);
    
    if (vi1 == null || vi2 == null) {
        return null;
    }
    
    // Calculate way length between these vertices
    double length = calculateLength(route.points, vi1, vi2);
    
    // Sanity check: length should be close to gap distance
    if (length > maxLength * LENGTH_MARGIN) {
        return null;
    }
    
    // Extract vertices
    List<double[]> vertices = extractVertices(route.points, vi1, vi2);
    
    return new ConnectorCandidate(wayId, vi1, vi2, length, vertices);
}
```

## Example Scenario

### Before Connector Insertion

```
Segment A (Way 100):
  v0 ─ v1 ─ v2 ─ v3 (ends at intersection I1)
  
Gap: 35m straight line

Segment B (Way 200):
  v0 ─ v1 ─ v2 (starts at intersection I2)
```

### After Connector Insertion

```
Segment A (Way 100):
  v0 ─ v1 ─ v2 ─ v3 (ends at intersection I1)
  
Connector (Way 150):  ← INSERTED
  v0 ─ v1 ─ v2 ─ v3 ─ v4 (connects I1 to I2)
  
Segment B (Way 200):
  v0 ─ v1 ─ v2 (starts at intersection I2)
```

## Edge Cases

1. **Multiple connectors**: Choose shortest
2. **No connector found**: Leave gap as-is (straight line)
3. **Connector already in segments**: Skip (shouldn't happen)
4. **Ambiguous direction**: Use intersection node matching to determine direction
5. **Circular ways**: Handle by checking both directions
6. **Very short gaps (<5m)**: Skip (segments already touch)
7. **Very long gaps (>100m)**: Skip (not a simple connector)

## Benefits

1. **Better geometry**: Actual path instead of straight lines
2. **More accurate**: Uses OSM data we already have
3. **Automatic**: No manual intervention needed
4. **Conservative**: Only fills obvious gaps

## Testing Strategy

### Unit Tests

1. Two segments with 35m gap, connector exists → insert connector
2. Two segments with 3m gap → no insertion (too close)
3. Two segments with 150m gap → no insertion (too far)
4. Multiple connectors available → choose shortest
5. No connector exists → no insertion
6. Connector already in segments → no insertion
7. Backward connector → correct direction

### Integration Test

Use real GPX data with known short connectors and verify they're inserted.

## Performance

- **Complexity**: O(n * m) where n = segment pairs, m = total routes
- **Typical case**: n = 10-20 segment pairs, m = 100-200 routes
- **Impact**: Minimal (< 10ms for typical route)

## Configuration

Add to `RouteDevConfig`:

```java
public class RouteDevConfig {
    // Existing fields...
    
    /** Enable short connector insertion (default: true) */
    public boolean insertShortConnectors = true;
    
    /** Minimum gap to consider for connector insertion (meters) */
    public double minConnectorGap = 5.0;
    
    /** Maximum gap to consider for connector insertion (meters) */
    public double maxConnectorGap = 100.0;
}
```

## Future Enhancements

1. **Multi-way connectors**: Handle paths through multiple short ways
2. **Confidence scoring**: Rank connectors by likelihood
3. **GPS track validation**: Verify GPS track actually goes through connector
4. **Alternative paths**: Consider multiple connector options

---

**Status**: Design complete, ready for implementation  
**Estimated effort**: 3-4 hours  
**Risk**: Low - isolated feature, easy to disable if issues arise
