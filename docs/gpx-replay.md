# GPX track replay

A small, self-contained module that plays a recorded GPX track back on an osmdroid map:
a marker walks the track at a chosen speed while the walked part of the line fills in.
Play, pause, stop (rewind), scrub, speed multiplier, and a follow toggle.

It lives in `app/src/main/java/com/pdxzone/test_osmdroid_lostrat/gpxreplay/` and is written to be
copied into any app that uses osmdroid or **osmdroid-lostrat**. Nothing in it depends on the rest of
this test app except one optional method that switches to the bundled offline Portland map.

**Added 2026-09-03.** Replaces the earlier `replay/` and `route_dev/` scaffolding, which mixed replay
with route-building experiments and a static mock-GPS bridge.

## The pieces

| Class | Depends on | Role |
|---|---|---|
| `TrackPoint` | nothing | One timed fix: lat, lon, elevation, epoch ms. Has `interpolate(a, b, t)`. |
| `ReplayTrack` | nothing | Immutable, time-sorted list of fixes. `positionAt(t)` interpolates; `indexAtOrBefore(t)` is a binary search. Also start/end/duration and lat/lon bounds. |
| `GpxTrackReader` | XmlPull (Android runtime) | `read(InputStream)` pulls every `<trkpt>` with a valid `<time>` into a `ReplayTrack`. Ignores routes, waypoints, extensions. Timestamps parsed by hand so no `java.time` (min SDK 24). |
| `ReplayEngine` | nothing | The timeline. Maps wall time to track time at a speed multiplier. `play/pause/stop/seekTo/setSpeed/tick`. Reports through one `Listener`. Takes an injectable `Clock`, which is what makes it unit-testable. |
| `ReplayPlayer` | `android.os.Handler` | Drives `ReplayEngine.tick()` on the main thread every 200 ms while playing. The only class that knows about Android threading. |
| `TrackReplayOverlays` | osmdroid `Polyline`, `Marker` | Faint full-track line, bold walked line, position marker. `update(position, t)` from the listener. Optional follow mode and `zoomToTrack()`. |
| `TrackReplayActivity` | AppCompat, Material, the above | Reference wiring. Loads the asset on a background thread, owns the player and overlays, mirrors engine state into the toolbar screen's buttons and seek bar. |

Layout: `res/layout/activity_track_replay.xml`. Strings: the `replay_*` entries and
`speed_multiplier_values` in `res/values/strings.xml`.

Dependency direction is strictly top-down in that table. The first four classes are plain Java, so
`ReplayTrackTest` and `ReplayEngineTest` run on the JVM without Robolectric. `GpxTrackReaderTest`
uses Robolectric only because it needs an XmlPull implementation.

## Timing model

```text
trackTime = anchorTrackMs + (now - anchorWallMs) * speed
```

Pause, seek and speed changes all re-anchor at the current track time, so none of them jump.
Reaching the last fix pauses the engine there and fires `onFinished()`; `play()` from the end
restarts at the first fix. `stop()` is pause plus rewind.

`ReplayEngine` never schedules anything. Something must call `tick()` periodically while playing;
`ReplayPlayer` does that with a main-looper `Handler`, which is why listener callbacks can touch views
directly. Ticks stop by themselves when the engine pauses, stops or finishes.

## Using it in your own app

1. Copy the `gpxreplay` package, the layout, and the `replay_*` strings plus `speed_multiplier_values`.
2. Delete `useOfflineMapIfAvailable()` from `TrackReplayActivity` and its MapsForge imports, or replace
   it with your own tile source. The activity defaults to `TileSourceFactory.MAPNIK`.
3. Register the activity in your manifest with `android:parentActivityName` so the toolbar's Up arrow
   behaves like Back.
4. Launch it with an intent extra `TrackReplayActivity.EXTRA_GPX_ASSET` set to the asset path of your
   GPX file, or change `DEFAULT_GPX_ASSET`.

To feed the replayed position into something other than the map, implement
`ReplayEngine.Listener` (or wrap the activity's implementation) and consume `onPosition()`. That is the
hook for a mock location provider, a snap-to-trail experiment, or logging. The old `MockGpsState`
bridge is not needed: the listener already delivers each position on the main thread.

If you do not need the screen at all, the first four classes plus `ReplayPlayer` can be used headless.

## Sample data

`assets/tracks/tracks_YESTERDAY_20260207_194319_PlusOSM_V2.gpx` is a 33-minute walk in Powell Butte
Nature Park, Portland, recorded 2026-02-09, bundled with the nearby OSM ways as `<rte>` elements. The
reader ignores those ways; the replay only uses the 2007 `<trkpt>` fixes. On 2026-09-03 the file was
trimmed to remove 235 stray fixes recorded while driving through Gresham before the walk, and the 147
OSM ways that had only been bundled because of those fixes.

## Things deliberately left out

- No background playback and no foreground service. `onPause()` pauses the engine.
- No multi-segment or multi-track handling. All `<trkpt>` elements are merged into one timeline.
- No great-circle interpolation. Consecutive fixes are metres apart; linear lat/lon is fine.
- No file picker. The asset path comes from the intent.
