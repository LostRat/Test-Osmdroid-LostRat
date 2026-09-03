/*
 * Copyright (c) 2024-2026 LostRat (Ron Ledbury) <ron.ledbury@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package com.pdxzone.test_osmdroid_lostrat.mapsforge;

import android.content.Context;
import android.util.Log;

import org.mapsforge.map.rendertheme.XmlRenderTheme;
import org.osmdroid.mapsforge.MapsForgeTileCacheKeys;
import org.osmdroid.mapsforge.MapsForgeTileProvider;
import org.osmdroid.mapsforge.MapsForgeTileSource;
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.TilesOverlay;

import com.pdxzone.test_osmdroid_lostrat.DisplayScalingUtils;

import java.io.File;
import java.util.Arrays;

/**
 * Thin wrapper over osmdroid-lostrat 7.0.2+ MapsForge tile caching.
 * <p>
 * See {@code docs/mapsforge-tile-cache.md} for the full explanation.
 * <p>
 * Since osmdroid-lostrat 7.0.2 (2026-08-01) the library itself:
 * <ul>
 *   <li>ships {@link MapsForgeTileCacheKeys}, which builds a stable tile-source name from the map files,
 *       theme and the <b>render scale actually applied</b> to the tile source;</li>
 *   <li>pairs the cache reader with the cache writer inside {@link MapsForgeTileProvider}, so the default
 *       {@code SqlTileWriter} is read back through {@code MapTileSqlCacheProvider}.</li>
 * </ul>
 * The earlier app-side workaround (custom density-based names plus a forced filesystem {@code TileWriter})
 * is no longer needed.
 */
public final class MapsForgeTileCacheHelper {
    private static final String TAG = "MapsForgeTileCache";

    /** Base line scale this app renders MapsForge at before display adjustment. */
    private static final float BASE_LINE_SCALE = 0.6f;

    private MapsForgeTileCacheHelper() {
    }

    /**
     * The user scale factor this app applies to MapsForge rendering. The cache key must be built from
     * this exact value, so it is computed in one place.
     */
    public static float renderScaleFactor(Context context) {
        return DisplayScalingUtils.getLineScaleFactor(context, BASE_LINE_SCALE);
    }

    /**
     * Builds the osmdroid tile-source name used as the cache namespace.
     * <p>
     * Delegates to {@link MapsForgeTileCacheKeys}: the name changes when map data (name, size, mtime),
     * render theme, or render scale changes, so stale or mismatched tiles are never reused.
     */
    public static String buildTileSourceCacheName(File[] mapFiles, String themeName, float renderScale) {
        File[] sorted = mapFiles == null ? new File[0] : mapFiles.clone();
        Arrays.sort(sorted);
        return MapsForgeTileCacheKeys.forMapsAndTheme(sorted, themeName, renderScale);
    }

    /**
     * Creates a {@link MapsForgeTileSource} whose cache name matches the scale it renders at.
     * {@link MapsForgeTileSource#createInstance(android.app.Application)} must already have been called.
     */
    public static MapsForgeTileSource createTileSource(
            Context context,
            File[] mapFiles,
            XmlRenderTheme theme,
            String themeName) {
        float scaleFactor = renderScaleFactor(context);
        String cacheName = buildTileSourceCacheName(mapFiles, themeName, scaleFactor);
        Log.i(TAG, "Creating MapsForge tile source cacheName=" + cacheName + " scale=" + scaleFactor);

        MapsForgeTileSource tileSource = MapsForgeTileSource.createFromFiles(mapFiles, theme, cacheName);
        tileSource.setUserScaleFactor(scaleFactor);
        return tileSource;
    }

    /**
     * Creates a {@link MapsForgeTileProvider} using the library default {@code SqlTileWriter}. Since 7.0.2 the
     * provider reads back from the same SQLite cache it writes to, so rendered tiles persist across sessions.
     */
    public static MapsForgeTileProvider createTileProvider(Context context, MapsForgeTileSource tileSource) {
        return new MapsForgeTileProvider(new SimpleRegisterReceiver(context), tileSource);
    }

    /**
     * Ensures the base {@link TilesOverlay} is active and schedules redraws after an in-place provider swap.
     */
    public static void finalizeProviderSwitch(MapView mapView) {
        if (mapView == null) {
            return;
        }
        TilesOverlay tilesOverlay = mapView.getOverlayManager().getTilesOverlay();
        if (tilesOverlay != null) {
            tilesOverlay.setEnabled(true);
            tilesOverlay.onResume();
        }
        mapView.invalidate();
        mapView.postInvalidateDelayed(100);
        mapView.postInvalidateDelayed(300);
    }

    /**
     * Releases MapsForge native resources. Safe to call with null arguments.
     */
    public static void dispose(MapsForgeTileSource tileSource, MapsForgeTileProvider provider) {
        if (provider != null) {
            provider.detach();
        }
        if (tileSource != null) {
            tileSource.dispose();
        }
    }
}
