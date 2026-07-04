/*
 * Copyright (c) 2024-2025 LostRat (Ron Ledbury) <ron.ledbury@gmail.com>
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
import org.osmdroid.api.IMapView;
import org.osmdroid.mapsforge.MapsForgeTileProvider;
import org.osmdroid.mapsforge.MapsForgeTileSource;
import org.osmdroid.tileprovider.modules.TileWriter;
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.TilesOverlay;

import com.pdxzone.test_osmdroid_lostrat.DisplayScalingUtils;

import java.io.File;
import java.util.Locale;

/**
 * App-side workaround for MapsForge tile persistence when using osmdroid-lostrat as a dependency.
 * <p>
 * See {@code docs/mapsforge-tile-cache.md} for the full explanation.
 * <p>
 * Strategy in brief:
 * <ul>
 *   <li>Use a stable, unique {@link MapsForgeTileSource} name per map file + render theme + screen density.</li>
 *   <li>Pass an osmdroid {@link TileWriter} to {@link MapsForgeTileProvider} so rendered tiles are written to
 *       the same filesystem cache that {@code MapTileFilesystemProvider} reads before re-rendering.</li>
 *   <li>Do not pass {@code null} for the cache writer: the library default is {@code SqlTileWriter}, which stores
 *       into {@code cache.db} while the read path only checks filesystem files.</li>
 * </ul>
 */
public final class MapsForgeTileCacheHelper {
    private static final String TAG = "MapsForgeTileCache";

    private MapsForgeTileCacheHelper() {
    }

    /**
     * Builds the osmdroid tile-source name used as the cache namespace on disk.
     * <p>
     * The name must change when map data, render theme, or effective render scale changes; otherwise stale or
     * mismatched PNG tiles could be reused.
     */
    public static String buildTileSourceCacheName(File mapFile, String themeName, float displayDensity) {
        String fileName = mapFile == null ? "unknown-map" : mapFile.getName();
        String densityToken = "density-" + Math.round(displayDensity * 100);
        return sanitizeTileSourceName("mapsforge-" + fileName + "-" + themeName + "-" + densityToken);
    }

    /**
     * Creates a {@link MapsForgeTileSource} with a filesystem-cache-friendly name and display scaling applied.
     */
    public static MapsForgeTileSource createTileSource(
            Context context,
            File[] mapFiles,
            XmlRenderTheme theme,
            String themeName) {
        float density = context.getResources().getDisplayMetrics().density;
        File primaryMap = mapFiles != null && mapFiles.length > 0 ? mapFiles[0] : null;
        String cacheName = buildTileSourceCacheName(primaryMap, themeName, density);

        Log.i(TAG, "Creating MapsForge tile source cacheName=" + cacheName);

        MapsForgeTileSource tileSource = MapsForgeTileSource.createFromFiles(mapFiles, theme, cacheName);

        // Match this app's line/path scaling; density is already part of cacheName above.
        float scaleFactor = DisplayScalingUtils.getLineScaleFactor(context, 0.6f);
        tileSource.setUserScaleFactor(scaleFactor);

        return tileSource;
    }

    /**
     * Creates a {@link MapsForgeTileProvider} that persists rendered tiles where osmdroid can read them back.
     */
    public static MapsForgeTileProvider createTileProvider(Context context, MapsForgeTileSource tileSource) {
        // TileWriter writes PNGs under Configuration.getInstance().getOsmdroidTileCache().
        // MapsForgeTileProvider's first module provider (MapTileFilesystemProvider) reads from that same tree.
        // SqlTileWriter (library default when cacheWriter is null) would write to cache.db instead — a miss on reload.
        return new MapsForgeTileProvider(
                new SimpleRegisterReceiver(context),
                tileSource,
                new TileWriter());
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

    private static String sanitizeTileSourceName(String sourceName) {
        return sourceName.toLowerCase(Locale.US).replaceAll("[^a-z0-9._-]+", "_");
    }
}
