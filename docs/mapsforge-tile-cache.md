# MapsForge tile caching in TestOsmdroidLostRat

This app uses **osmdroid-lostrat** (`osmdroid-mapsforge`) to render offline `.map` files. MapsForge rendering is CPU-heavy; caching rendered PNG tiles on disk makes returning to the map feel instant instead of re-drawing every tile.

**Updated 2026-09-03.** The app now depends on the tagged `osmdroid-lostrat v7.0.2-lostrat` release from JitPack, which fixes the caching problem inside the library. The app-side workaround that this document used to describe has been removed.

## History: the problem in 7.0.1 and earlier

`MapsForgeTileProvider` built its provider chain as:

1. **MapTileFilesystemProvider** — reads PNGs written by `TileWriter`.
2. **MapTileFileArchiveProvider** — optional archive sources.
3. **MapsForgeTileModuleProvider** — renders the tile and saves it through the supplied `IFilesystemCache`.

With a `null` cache writer the library used **`SqlTileWriter`** (writes to `cache.db`), but step 1 only read filesystem PNGs. Rendered tiles were saved and never read back, so every activity recreation re-rendered everything. The old app workaround forced a `TileWriter` and built its own density-based cache name.

## What 7.0.2 changes (fork commit `f6a533888`, 2026-08-01)

- `MapsForgeTileProvider` now picks the cache **reader** to match the **writer** via `MapTileProviderBasic.getMapTileFileStorageProviderBase()`. The default `SqlTileWriter` is read back through `MapTileSqlCacheProvider`.
- New `org.osmdroid.mapsforge.MapsForgeTileCacheKeys` builds a stable tile-source name from map files (name, size, mtime), theme name and the **render scale** actually applied. Different scales never share a namespace; densities that clamp to the same scale share one.
- New two-argument constructor `MapsForgeTileProvider(receiver, tileSource)`.

## Code in this repo

| File | Role |
|------|------|
| `app/.../mapsforge/MapsForgeTileCacheHelper.java` | Thin wrapper: computes the app's render scale once, builds the key with `MapsForgeTileCacheKeys`, creates source and provider |
| `app/.../MainActivity.java` | Portland offline map uses the helper in `switchToOfflinePortlandMap()` |

The essential sequence:

```java
MapsForgeTileSource.createInstance(getApplication());          // once, in onCreate
float scale = MapsForgeTileCacheHelper.renderScaleFactor(context);
Arrays.sort(mapFiles);                                          // key depends on order
String name = MapsForgeTileCacheKeys.forMapsAndTheme(mapFiles, themeName, scale);
MapsForgeTileSource src = MapsForgeTileSource.createFromFiles(mapFiles, theme, name);
src.setUserScaleFactor(scale);                                  // must equal the scale in the key
MapsForgeTileProvider provider = new MapsForgeTileProvider(receiver, src);
```

This app keeps its own `DisplayScalingUtils` line-scale instead of `applyDensityScaling()`, so it passes the scale explicitly with the three-argument `forMapsAndTheme` overload. Apps that call `applyDensityScaling()` can use the two-argument overload, which reads the same scale from `DisplayDensityManager`.

## Things to know

- **Cache store changed.** 7.0.1 tiles lived as PNG files under the osmdroid tile cache directory; 7.0.2 tiles live in `cache.db`. The first run after upgrading re-renders once. The old PNG folders (names starting `mapsforge-...-density-...`) can be deleted.
- **Map file updates create a new namespace.** The key hashes size and mtime, so replacing `portland.map` orphans the old tiles in `cache.db` until osmdroid's normal expiry trims them. Call `SqlTileWriter.purgeCache(oldName)` if you want to reclaim space immediately.
- **`MapView.setTileProvider(...)`** clears only the in-memory tile cache, not `cache.db`.
- **Do not purge** the SQL cache on every `onResume()` if you want offline MapsForge tiles to persist across sessions.
- **Theme changes at runtime** get a different key automatically because the theme name is part of it.

## Verifying cache hits

1. Switch to **Offline Portland (MapsForge)** and pan/zoom until tiles fill the screen.
2. Open another activity (e.g. GPX Replay), then return, or force-stop and relaunch for a cold start.
3. Return to the same area. Tiles should appear without a long rendering phase.
4. Optional: enable `Configuration.getInstance().setDebugTileProviders(true)` and watch for `MapTileSqlCacheProvider` hits instead of repeated MapsForge render work for the same tile indices.
