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
 *
 * This file includes contributions from AI coding assistants.
 */
package com.pdxzone.test_osmdroid_lostrat.gpxreplay;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;
import com.pdxzone.test_osmdroid_lostrat.R;
import com.pdxzone.test_osmdroid_lostrat.mapsforge.MapsForgeTileCacheHelper;

import org.mapsforge.map.android.rendertheme.AssetsRenderTheme;
import org.mapsforge.map.rendertheme.XmlRenderTheme;
import org.osmdroid.config.Configuration;
import org.osmdroid.mapsforge.MapsForgeTileProvider;
import org.osmdroid.mapsforge.MapsForgeTileSource;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;

import java.io.File;
import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Replays a GPX track on a map: play/pause, stop (rewind), scrub, speed multiplier and follow toggle.
 * <p>
 * This is the reference wiring for the {@code gpxreplay} package. The pieces are:
 * <ol>
 *   <li>{@link GpxTrackReader} parses the asset on a background thread into a {@link ReplayTrack}.</li>
 *   <li>{@link ReplayPlayer} owns the {@link ReplayEngine} timeline and ticks it on the main thread.</li>
 *   <li>{@link TrackReplayOverlays} draws the track, progress and marker on the {@link MapView}.</li>
 *   <li>This activity is the {@link ReplayEngine.Listener}: it pushes positions to the overlays and
 *       mirrors engine state into the buttons and seek bar.</li>
 * </ol>
 * To reuse in another app copy the package, drop the {@link #useOfflineMapIfAvailable()} method (it is
 * specific to this test app's bundled Portland MapsForge file) and launch with
 * {@link #EXTRA_GPX_ASSET} pointing at your own GPX asset.
 */
public class TrackReplayActivity extends AppCompatActivity implements ReplayEngine.Listener {

    private static final String TAG = "TrackReplayActivity";

    /** Intent extra: asset path of the GPX file to replay. Defaults to the bundled Powell Butte walk. */
    public static final String EXTRA_GPX_ASSET = "gpx_asset";
    static final String DEFAULT_GPX_ASSET = "tracks/tracks_YESTERDAY_20260207_194319_PlusOSM_V2.gpx";

    /** Must line up with {@code R.array.speed_multiplier_values}. */
    private static final float[] SPEEDS = {0.5f, 1f, 2f, 5f, 10f};
    private static final int DEFAULT_SPEED_INDEX = 1;

    /** Copied to internal storage by MainActivity; if present we render offline with MapsForge. */
    private static final String OFFLINE_MAP_FILE = "portland-202502.map";

    private final ExecutorService loader = Executors.newSingleThreadExecutor();

    private MapView mapView;
    private MaterialButton btnPlayPause;
    private MaterialButton btnStop;
    private SeekBar seekProgress;
    private TextView tvTime;
    private Spinner spinnerSpeed;
    private MaterialSwitch switchFollow;

    private ReplayPlayer player;
    private TrackReplayOverlays overlays;
    private boolean userSeeking;

    private MapsForgeTileSource offlineTileSource;
    private MapsForgeTileProvider offlineTileProvider;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_track_replay);

        // Toolbar with a back arrow. The theme is NoActionBar, so the toolbar is a plain view.
        MaterialToolbar toolbar = findViewById(R.id.replay_toolbar);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        // Edge-to-edge: keep the toolbar below the status bar and the controls above the nav bar.
        View root = findViewById(R.id.replay_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, bars.top, 0, bars.bottom);
            return insets;
        });

        btnPlayPause = findViewById(R.id.replay_play_pause);
        btnStop = findViewById(R.id.replay_stop);
        seekProgress = findViewById(R.id.replay_seek);
        tvTime = findViewById(R.id.replay_time);
        spinnerSpeed = findViewById(R.id.replay_speed);
        switchFollow = findViewById(R.id.replay_follow);

        Configuration.getInstance().setUserAgentValue(getPackageName());
        mapView = findViewById(R.id.replay_map);
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.setTilesScaledToDpi(true);
        mapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT);
        useOfflineMapIfAvailable();

        spinnerSpeed.setSelection(DEFAULT_SPEED_INDEX);
        setControlsEnabled(false);
        tvTime.setText(R.string.replay_loading);

        String asset = getIntent().getStringExtra(EXTRA_GPX_ASSET);
        loadTrackAsync(asset != null ? asset : DEFAULT_GPX_ASSET);
    }

    /** Parses the GPX off the main thread; a 500 KB file takes a noticeable fraction of a second. */
    private void loadTrackAsync(final String assetPath) {
        loader.execute(() -> {
            try {
                InputStream in = getAssets().open(assetPath);
                final ReplayTrack track = GpxTrackReader.read(in);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        onTrackLoaded(track);
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Failed to load " + assetPath, e);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        tvTime.setText(getString(R.string.replay_load_failed, e.getMessage()));
                    }
                });
            }
        });
    }

    private void onTrackLoaded(ReplayTrack track) {
        player = new ReplayPlayer(track);
        player.setSpeed(SPEEDS[spinnerSpeed.getSelectedItemPosition()]);
        player.setListener(this);

        overlays = new TrackReplayOverlays(mapView, track);
        overlays.setFollow(switchFollow.isChecked());
        overlays.attach();
        mapView.post(() -> overlays.zoomToTrack(64));

        // Seek bar works in whole seconds of elapsed track time.
        seekProgress.setMax((int) (track.getDurationMs() / 1000));
        seekProgress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    showTime(progress * 1000L);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                userSeeking = false;
                player.seekTo(player.getTrack().getStartTimeMs() + seekBar.getProgress() * 1000L);
            }
        });

        btnPlayPause.setOnClickListener(v -> player.togglePlayPause());
        btnStop.setOnClickListener(v -> player.stop());
        switchFollow.setOnCheckedChangeListener((button, checked) -> overlays.setFollow(checked));
        spinnerSpeed.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                player.setSpeed(SPEEDS[position]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        setControlsEnabled(true);
        onStateChanged(player.getState());
        onPosition(player.getPosition(), player.getTrackTimeMs());
    }

    // ---- ReplayEngine.Listener (always on the main thread, see ReplayPlayer) ----

    @Override
    public void onPosition(TrackPoint position, long trackTimeMs) {
        overlays.update(position, trackTimeMs);
        long elapsedMs = trackTimeMs - player.getTrack().getStartTimeMs();
        if (!userSeeking) {
            seekProgress.setProgress((int) (elapsedMs / 1000));
            showTime(elapsedMs);
        }
    }

    @Override
    public void onStateChanged(ReplayEngine.State state) {
        boolean playing = state == ReplayEngine.State.PLAYING;
        btnPlayPause.setText(playing ? R.string.replay_pause : R.string.replay_play);
        btnPlayPause.setIconResource(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
    }

    @Override
    public void onFinished() {
        Snackbar.make(mapView, R.string.replay_finished, Snackbar.LENGTH_SHORT).show();
    }

    // ---- helpers ----

    private void showTime(long elapsedMs) {
        tvTime.setText(formatClock(elapsedMs) + " / " + formatClock(player.getTrack().getDurationMs()));
    }

    static String formatClock(long ms) {
        long totalSeconds = ms / 1000;
        return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    private void setControlsEnabled(boolean enabled) {
        btnPlayPause.setEnabled(enabled);
        btnStop.setEnabled(enabled);
        seekProgress.setEnabled(enabled);
        spinnerSpeed.setEnabled(enabled);
        switchFollow.setEnabled(enabled);
    }

    /**
     * Test-app specific: render offline from the Portland MapsForge file if MainActivity has already
     * copied it to internal storage. Falls back silently to the online MAPNIK source set in onCreate.
     */
    private void useOfflineMapIfAvailable() {
        File mapFile = new File(getFilesDir(), OFFLINE_MAP_FILE);
        if (!mapFile.exists()) {
            Log.i(TAG, "No offline map at " + mapFile + "; using online tiles");
            return;
        }
        try {
            MapsForgeTileSource.createInstance(getApplication());
            XmlRenderTheme theme = new AssetsRenderTheme(getAssets(), "themes/", "default-path.xml");
            offlineTileSource = MapsForgeTileCacheHelper.createTileSource(
                    this, new File[]{mapFile}, theme, "default-path");
            offlineTileProvider = MapsForgeTileCacheHelper.createTileProvider(this, offlineTileSource);
            mapView.setTileProvider(offlineTileProvider);
            mapView.setMinZoomLevel(10.0);
            mapView.setMaxZoomLevel(18.0);
            MapsForgeTileCacheHelper.finalizeProviderSwitch(mapView);
        } catch (Exception e) {
            Log.w(TAG, "Offline map unavailable, using online tiles", e);
            MapsForgeTileCacheHelper.dispose(offlineTileSource, offlineTileProvider);
            offlineTileSource = null;
            offlineTileProvider = null;
        }
    }

    // ---- lifecycle ----

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        if (player != null) {
            player.pause();   // never advance the timeline while the screen is not visible
        }
        mapView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        loader.shutdownNow();
        if (player != null) {
            player.release();
        }
        if (overlays != null) {
            overlays.detach();
        }
        MapsForgeTileCacheHelper.dispose(offlineTileSource, offlineTileProvider);
        mapView.onDetach();
        super.onDestroy();
    }
}
