# Intersection Gap Handling - Design Document

## Problem Statement

GPS fixes are 10-20m away from actual intersection nodes due to:
- 15-second polling frequency
- GPS accuracy limitations (~10m typical)
- Track points don't land exactly on intersection nodes

This creates small gaps between segments at way transitions:

```
Way A: ────────────●  (ends 15m before intersection)
                   
Intersection:          ◉  (actual shared node)
                   
Way B:             ●──────────  (starts 12m after intersection)
```

## Current State

✅ **Direction fixes complete** - segments match GPX track direction  
✅ **4-way endpoint matching** - segments connect properly  
✅ **IntersectionFinder** - already identifies shared nodes between ways  
✅ **SegmentExtractor** - splits ways at intersection vertices  

## Root Cause Analysis

The issue occurs in **WayTraversalIdentifier** (Step 1):

1. Track points snap to nearest position on each way
2. `posStart` and `posEnd` are computed based on GPS fix locations
3. These positions are 10-20m away from actual intersection nodes
4. `startVertexIndex` and `endVertexIndex` are derived from these positions
5. Segments don't include the intersection vertex

**Example**:
```
Way A vertices: [0, 1, 2, 3, 4, 5]  (vertex 5 is intersection)
GPS fixes snap to positions: 80m, 90m, 95m along way
Way length: 120m, intersection at 110m
Result: startVi=3, endVi=4  (stops before vertex 5)
```

## Solution Design

### Approach: Extend Segments to Nearest Intersection

After `SegmentExtractor` produces segments, extend each segment's endpoints to include nearby intersection nodes.

### Algorithm

```
For each segment:
  1. Check if segment's first vertex is near an intersection node (within threshold)
  2. If yes, extend segment to include that intersection vertex
  3. Check if segment's last vertex is near an intersection node
  4. If yes, extend segment to include that intersection vertex
  5. Preserve traversal direction when extending
```

### Implementation Strategy

**Option A: Post-process in SegmentExtractor**
- After creating segments, extend them to nearby intersections
- Modify `WaySegment` start/end indices
- Re-extract vertices with extended range

**Option B: New IntersectionExtender class**
- Separate concern: segment extraction vs. intersection extension
- Takes segments + intersections, returns extended segments
- Cleaner separation of responsibilities

**Recommendation**: Option B for better modularity

### Threshold Selection

**Distance threshold**: 30 meters (covers 10-20m GPS offset + margin)

Rationale:
- GPS accuracy: ~10m typical
- Polling frequency: 15 seconds at walking speed (~1.5 m/s) = ~22m between fixes
- 30m threshold covers both factors with margin

### Edge Cases

1. **Multiple intersections nearby**: Choose closest
2. **Segment already includes intersection**: No extension needed
3. **Backward traversal**: Extend in correct direction
4. **First/last segment**: May only extend one end
5. **Adjacent segments**: Both should extend to same intersection

## Implementation Plan

### 1. Create IntersectionExtender class

```java
public class IntersectionExtender {
    private static final double EXTENSION_THRESHOLD_METERS = 30.0;
    
    public List<WaySegment> extendToIntersections(
        List<WaySegment> segments,
        Set<IntersectionNode> intersections,
        Map<Long, GpxTestHarness.OsmWayRoute> routesByWayId
    ) {
        // For each segment, check endpoints and extend if near intersection
    }
    
    private WaySegment extendSegment(
        WaySegment segment,
        Set<IntersectionNode> intersections,
        List<GeoPoint> wayPoints
    ) {
        // Find nearest intersection to start/end
        // Extend vertex range if within threshold
        // Re-extract vertices
    }
}
```

### 2. Integrate into GpxToRouteSpecConverter

```java
// After Step 3 (SegmentExtractor)
List<WaySegment> segments = segmentExtractor.extractSegments(...);

// NEW: Step 3.5 - Extend segments to intersections
IntersectionExtender extender = new IntersectionExtender();
segments = extender.extendToIntersections(segments, intersections, routesByWayId);

// Continue with Step 4 (RoutePolylineBuilder)
```

### 3. Update WaySegment

Add helper methods:
```java
public double[] getFirstVertex() { ... }
public double[] getLastVertex() { ... }
public double distanceToPoint(double lat, double lon) { ... }
```

### 4. Testing Strategy

**Unit tests**:
- Segment with endpoint 15m from intersection → extends to intersection
- Segment with endpoint 35m from intersection → no extension
- Backward traversal → extends in correct direction
- Segment already includes intersection → no change
- Multiple nearby intersections → extends to closest

**Integration test**:
- Real GPX with 15-second polling
- Verify segments meet at intersections
- Verify no gaps in final polyline

## Expected Outcomes

✅ Segments include intersection nodes even when GPS fixes are offset  
✅ No gaps between segments at way transitions  
✅ Continuous polyline through intersections  
✅ Direction preservation maintained  
✅ Minimal impact on existing code  

## Files to Modify

**New**:
- `IntersectionExtender.java` - new class
- `IntersectionExtenderTest.java` - unit tests

**Modified**:
- `GpxToRouteSpecConverter.java` - add Step 3.5
- `WaySegment.java` - add helper methods
- `route_dev_package_summary.md` - document new step

## Alternative Approaches Considered

### Alt 1: Modify WayTraversalIdentifier to snap to intersections
- **Pros**: Fixes at source
- **Cons**: Complex logic, may break direction preservation

### Alt 2: Proximity-based intersection detection
- **Pros**: More flexible matching
- **Cons**: May create false intersections, harder to validate

### Alt 3: Graph-based path finding
- **Pros**: Optimal routing through intersections
- **Cons**: Overkill for this problem, much more complex

**Selected**: Post-processing extension (Option B) - simple, focused, preserves existing fixes

## Next Steps

1. Implement `IntersectionExtender` class
2. Add unit tests
3. Integrate into converter pipeline
4. Test with real GPX data
5. Update documentation

---

**Status**: Design complete, ready for implementation  
**Estimated effort**: 2-3 hours  
**Risk**: Low - isolated change, existing tests validate no regression
