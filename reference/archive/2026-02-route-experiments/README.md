# 2026-02 route experiments (archived)

Code written in this repo between 2026-02-08 and 2026-02-16 while working out how to snap a
hiker's GPS track onto OSM trail ways, plus the first GPX replay screen. Moved here on 2026-09-03.
**Nothing in this folder is on a Gradle source set.** It is not compiled or tested.

## What is here

| Folder | Was | Superseded by |
|---|---|---|
| `main/.../replay/` | First replay UI (`GpxReplayActivity`, `GpxMapActivity`), the static `MockGpsState` bridge, interactive route-selection overlays, and `replay/core/` (an early `RouteGraph`, `GeoMath`, `HighwayTypes`). | `app/src/main/java/.../gpxreplay/` for replay; `routelib` for the graph code. |
| `main/.../route_dev/` | Way-traversal identification, intersection extension, short-connector insertion, route spec export. | `routelib` (`snap`, `split`, `match`, `pipeline`). |
| `main/.../subsegment_graph/` | Way splitting into oriented sub-segments and a graph over them. | `routelib/graph` and `routelib/split`, which carry the same class names. |
| `test/...` | Unit, property (jqwik) and integration tests for the above. | routelib has its own tests. |
| `res/layout/` | `activity_gpx_replay.xml`, `activity_gpx_map.xml`. | `activity_track_replay.xml`. |

`GpxTestHarness` (the parser for GPX files that bundle OSM ways as `<rte>` elements) and its two
tests went with `routelib` to `reference/local/routelib/` (gitignored), as `AndroidAdapters` there
uses its `OsmWayRoute`. Its package declaration was changed to `com.pdxzone.routelib.android`.
Archived files that import it from the old `replay` package will need that import changed if
they are ever revived.

The three `route_*` colours these layouts used were removed from `res/values/colors.xml`.

## Known state when archived

- `ElderberryTrailIntegrationTest` had 3 failing tests: `IntersectionExtender` returned 49 of 55
  way vertices and dropped vertex 1 of the polyline. Never fixed; the approach was replaced.
- Everything else compiled and passed against osmdroid-lostrat 7.0.2-lostrat-SNAPSHOT.

## Notes

Design notes and session logs from the same period are under `reference/notes/` (`replay_notes/`,
`plans/`, `subsegment_graph/`, and the `route_dev_*` and `INTERSECTION_*` files).
