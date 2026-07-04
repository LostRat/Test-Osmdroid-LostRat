# MapsForge tile caching in TestOsmdroidLostRat

This app uses **osmdroid-lostrat** (`osmdroid-mapsforge`) to render offline `.map` files. MapsForge rendering is CPU-heavy; caching rendered PNG tiles on disk makes returning to the map feel instant instead of re-drawing every tile.

This document describes the **app-level caching scheme** used here while the library still ships with its current default cache writer behavior.

## Problem

`MapsForgeTileProvider` in osmdroid-lostrat uses a provider chain:

1. **MapTileFilesystemProvider** — tries to load a cached PNG from the osmdroid tile cache directory.
2. **MapTileFileArchiveProvider** — optional archive sources.
3. **MapsForgeTileModuleProvider** — renders the tile from the `.map` file and saves it through the supplied `IFilesystemCache`.

If you pass **`null`** as the cache writer, the library creates a **`SqlTileWriter`**, which stores tiles in **`cache.db`**.

The filesystem provider **only** reads files written by **`TileWriter`** (under `Configuration.getInstance().getOsmdroidTileCache()`). It does **not** read `cache.db`.

Result with `null`:

- First visit: tiles render and are saved to SQLite.
- Activity recreated or in-memory cache cleared: filesystem lookup misses → **every visible tile is rendered again**.

## Solution (app-side, no library fork required)

Two changes in application code:

### 1. Pass `TileWriter` to `MapsForgeTileProvider`

```java
new MapsForgeTileProvider(registerReceiver, tileSource, new TileWriter());
```

Rendered PNGs then land in the same directory tree the filesystem provider reads.

### 2. Use a unique tile source name per map + theme + density

The cache path is derived from `ITileSource.name()`. Use a stable name that includes:

| Input | Why |
|-------|-----|
| Map file name | Different `.map` data must not share tiles |
| Render theme name | Different styles produce different pixels |
| Display density | Scale affects label/line rendering on high-DPI screens |

Example name:

```text
mapsforge-portland-202502.map-default-path-density-300
```

Create the source with that name:

```java
String cacheName = MapsForgeTileCacheHelper.buildTileSourceCacheName(mapFile, "default-path", density);
MapsForgeTileSource.createFromFiles(new File[]{mapFile}, theme, cacheName);
```

**Do not** reuse a generic name like `"default-path.xml"` for every map or theme.

## Code in this repo

| File | Role |
|------|------|
| `app/.../mapsforge/MapsForgeTileCacheHelper.java` | Cache key builder, `TileWriter` provider factory, overlay finalize helper |
| `app/.../MainActivity.java` | Portland offline map uses the helper in `switchToOfflinePortlandMap()` |

## Lifecycle notes

- **`MapView.setTileProvider(...)`** clears only the **in-memory** tile cache, not disk files. That is fine when switching basemap modes.
- **Do not purge** `SqlTileWriter` / disk cache on every `onResume()` if you want offline MapsForge tiles to persist across sessions.
- When the activity is **destroyed** and recreated (e.g. after opening GPX Replay), a new `MapsForgeTileProvider` is created, but cached PNGs on disk should load without re-rendering — as long as the tile source name matches.
- When navigating away and back **without** destroying `MainActivity`, the existing provider and its memory cache remain; disk cache still helps after process death.

## Verifying cache hits

1. Switch to **Offline Portland (MapsForge)** and pan/zoom until tiles fill the screen.
2. Open another activity (e.g. GPX Replay), then return — or force-stop and relaunch if testing cold start.
3. Return to the same map area. Tiles should appear quickly without a long “drawing” phase.
4. Optional: inspect the device cache directory (path from `Configuration.getInstance().getOsmdroidTileCache()`) for folders/files named after your cache key.

Enable osmdroid debug tile logging if needed:

```java
Configuration.getInstance().setDebugTileProviders(true);
```

Look for filesystem cache hit counters / absence of repeated `Mapsforge tile generation` work for the same tile indices.

## What this does *not* cover

- **Online** tile caching (Mapnik, USGS) — separate osmdroid mechanisms; see PDXWalk’s `mbtiles_builder` for app-owned MBTiles bundles.
- **Library default fix** — osmdroid-lostrat could default to `TileWriter` and ship a `MapsForgeTileCacheKeys` helper so apps do not need this workaround.
- **Theme changes at runtime** — if the user can switch render themes, each theme needs its own cache name (or an explicit cache purge).

## Related upstream sample

`OpenStreetMapViewer`’s `MapsforgeTileProviderSample` still demonstrates `MapsForgeTileProvider(..., null)` and a generic theme name. That sample prioritizes simplicity over persistent rendered-tile reuse; this test app documents the production-oriented pattern.
