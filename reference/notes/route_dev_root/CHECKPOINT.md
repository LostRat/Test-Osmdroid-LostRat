# route_dev Checkpoint — Restore Point

**Date:** 2025-02-10  
**State:** Segment ordering OK; ready for intersection refinement.

## Backup

A 7zip archive of the `route_dev` package was created for recovery. Use it to restore these files if needed.

## Package Contents

All files in `com.pdxzone.test_osmdroid_lostrat.route_dev`:

| File | Purpose |
|------|---------|
| `GpxToRouteSpecConverter.java` | Facade: GPX → route spec pipeline |
| `RouteDevConfig.java` | Config: snapMeters, minTraversalMeters, preservePace |
| `RouteSpecResult.java` | Result: polyline, segments, optional refinedTrack |
| `RouteSpecExporter.java` | GPX export with refined track + route segments |
| `WayTraversalIdentifier.java` | Step 1: identifies walked ways from track (preserves direction) |
| `WalkedWay.java` | One run per way: osmId, first/lastTrkptIndex, start/endVertexIndex |
| `IntersectionFinder.java` | Step 2: finds nodes shared by 2+ ways (exact lat/lon/ele) |
| `IntersectionNode.java` | Intersection point + list of WayVertex(wayId, vertexIndex) |
| `SegmentExtractor.java` | Step 3: splits ways at intersections; traversal order preserved |
| `WaySegment.java` | Segment: wayId, start/endVertexIndex, vertices |
| `RoutePolylineBuilder.java` | Step 4: chains segments in order; dedupe at boundaries |

## Related Files (outside route_dev)

- `replay/TrackOverlayManager.java` — `drawBuiltRoute()`, `clearBuiltRoute()`, `toggleBuiltRouteVisibility()`
- `replay/GpxMapActivity.java` — `buildAndDisplayRoute()`, FAB `fabBuildRoute`
- `res/layout/activity_gpx_map.xml` — FAB `fabBuildRoute`

## Git Restore (optional)

To tag this state for later recovery:

```bash
git add app/src/main/java/com/pdxzone/test_osmdroid_lostrat/route_dev/
git add app/src/main/java/com/pdxzone/test_osmdroid_lostrat/replay/TrackOverlayManager.java
git add app/src/main/java/com/pdxzone/test_osmdroid_lostrat/replay/GpxMapActivity.java
git add app/src/main/res/layout/activity_gpx_map.xml
git commit -m "route_dev checkpoint: ordering OK, pre-intersection-refinement"
git tag route_dev_checkpoint_20250210
```

## Next Step

Intersection refinement: extend segments to include intersection nodes when GPS fixes are 10–20 m away due to 15 s polling. See `plans/route_dev_intersection_refinement.md`.
