# route_dev: Intersection Refinement Design

## Problem

GPS polling every 15 seconds means fixes can be **10–20 m away** from the actual intersection when transitioning from one OSM way to another. Our current logic:

- Uses `positionAlongWay` and `positionToVertexIndex` to derive segment boundaries from snapped track points.
- The last fix on way A and the first fix on way B may both be 10–20 m from the shared intersection node.
- As a result, segments often **exclude** the terminus/intersection node on both sides, leaving gaps or misaligned joins.

## Goal

Adjust segment boundaries so that **transition points** (where we switch from way A to way B) explicitly include the shared intersection node on both segments. That ensures:

1. Segment on way A ends at the intersection vertex (terminus).
2. Segment on way B starts at the same intersection vertex (terminus).
3. The polyline connects cleanly at the intersection.

## Assumptions

- GPS fix at a transition is typically 10–20 m from the true intersection.
- Intersection nodes are already identified by `IntersectionFinder` (exact lat/lon/ele match across ways).
- `IntersectionNode` lists all `(wayId, vertexIndex)` that share that node.

## Method: Extend Segments to Include Intersection Nodes at Transitions

### 1. Identify Transitions

A **transition** occurs between consecutive `WalkedWay` runs when `run[i].osmId != run[i+1].osmId`. The transition happens between:

- Last track point of run `i` (on way A)
- First track point of run `i+1` (on way B)

The shared intersection is the node that appears in both way A and way B (from `IntersectionFinder`).

### 2. Find Shared Intersection at Each Transition

For transition between run A (way `wA`) and run B (way `wB`):

- Iterate `IntersectionNode` set.
- For each node, check if its `wayVertices` contains both `(wA, vA)` and `(wB, vB)`.
- That node is the shared intersection; `vA` is the vertex index on way A, `vB` on way B.

### 3. Extend Segment Boundaries

**Config:** `extendToIntersectionMeters` (e.g. 25 m) — max distance from the current segment boundary to an intersection node for extension to apply.

**For each segment** (in traversal order):

- **End boundary:** If this segment is followed by a segment on a different way (transition), and there is a shared intersection node with vertex index `v` on this segment’s way:
  - Compute distance from the segment’s current last vertex to that intersection’s coordinates.
  - If distance ≤ `extendToIntersectionMeters`, extend the segment to include vertex `v` (i.e. set `endVertexIndex = v` if it extends the range in the traversal direction).

- **Start boundary:** If this segment follows a segment on a different way (transition), and there is a shared intersection node with vertex index `v` on this segment’s way:
  - Compute distance from the segment’s current first vertex to that intersection’s coordinates.
  - If distance ≤ `extendToIntersectionMeters`, extend the segment to include vertex `v` (i.e. set `startVertexIndex = v`).

### 4. Implementation Location

**Option A:** New class `SegmentBoundaryExtender` (or similar) that:

- Input: `List<WaySegment>`, `List<WalkedWay>`, `Set<IntersectionNode>`, `Map<Long, OsmWayRoute>`.
- Output: `List<WaySegment>` with extended boundaries.
- Called from `SegmentExtractor` or `GpxToRouteSpecConverter` after `extractSegments`.

**Option B:** Extend `SegmentExtractor` so it:

- Accepts a transition threshold (e.g. 25 m).
- For each `WalkedWay` run, before splitting, checks if the run’s start/end is near a transition.
- If so, expands `runStart`/`runEnd` to include the intersection vertex when it’s within the threshold.

### 5. Distance Check

When deciding whether to extend, compare:

- Segment’s current last vertex (for end extension) or first vertex (for start extension)
- Intersection node’s coordinates (from `IntersectionNode.getLat()`, `.getLon()`)

Use `GeoMath.distanceMeters()` (Haversine). If within `extendToIntersectionMeters`, extend.

### 6. Edge Cases

- **Same way, different runs:** If run A and run B are on the same way (e.g. out-and-back), there is no transition; no extension.
- **Multiple intersections:** If two ways share more than one node (rare), pick the one closest to the transition track points.
- **Intersection not in IntersectionFinder:** If the shared node is not found (e.g. coordinate mismatch), skip extension.

### 7. Config

Add to `RouteDevConfig`:

```java
/** Max distance (m) from segment boundary to intersection node for extension. Default 25. */
public double extendToIntersectionMeters = 25.0;
```

## Summary

1. Detect transitions: consecutive `WalkedWay` on different ways.
2. For each transition, find the shared `IntersectionNode` between the two ways.
3. Extend the outgoing segment’s end and the incoming segment’s start to include that intersection vertex when it’s within `extendToIntersectionMeters`.
4. Segments then meet exactly at the intersection, fixing gaps caused by 10–20 m GPS error at 15 s polling.
