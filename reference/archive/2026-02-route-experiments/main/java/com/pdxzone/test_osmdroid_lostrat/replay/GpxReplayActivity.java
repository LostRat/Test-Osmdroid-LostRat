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
 *
 * This file includes contributions from AI coding assistants.
 */
package com.pdxzone.test_osmdroid_lostrat.replay;

import android.content.Intent;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.AdapterView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.pdxzone.test_osmdroid_lostrat.R;

import java.io.InputStream;

/**
 * Developer debugging Activity for replaying GPX track data.
 *
 * <p>Provides UI controls (SeekBars for start/end minute, Play/Stop buttons,
 * speed multiplier selector) to replay recorded GPS fixes from a GPX file.
 * The replay engine feeds interpolated locations through {@link MockGpsState}
 * so that existing GPS listeners consume mock data.
 *
 * <p>This Activity loads the GPX file from assets on creation, displays track
 * statistics, and validates user input (disabling Play when startMinute >= endMinute).
 */
public class GpxReplayActivity extends AppCompatActivity {

    private static final String TAG = "GpxReplayActivity";
    private static final String GPX_FILE_PATH = "tracks/tracks_YESTERDAY_20260207_194319_PlusOSM_V2.gpx";

    /** Speed multiplier values corresponding to the spinner entries. */
    private static final float[] SPEED_VALUES = {0.5f, 1.0f, 2.0f, 5.0f, 10.0f};

    private GpxTestHarness harness;
    private Handler handler;
    private boolean playing;
    private int startMinute;
    private int endMinute;

    /** Runnable posted every 1000ms during playback to update mock GPS location. */
    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            long currentGpxTimeMs = MockGpsState.getCurrentGpxTimeMs();
            long endTimeMs = harness.getMinTimeMs() + endMinute * 60000L;

            // Auto-stop when we reach or exceed the end minute
            if (currentGpxTimeMs >= endTimeMs) {
                stopPlayback();
                return;
            }

            // Get interpolated location and write to MockGpsState
            Location loc = harness.getLocationAtTime(currentGpxTimeMs);
            MockGpsState.currentLocation = loc;

            // Update current minute label
            long minuteOffset = (currentGpxTimeMs - harness.getMinTimeMs()) / 60000;
            tvCurrentMinute.setText("Current: " + minuteOffset + " min");

            // Post self again with 1000ms delay
            handler.postDelayed(this, 1000);
        }
    };

    // UI references
    private TextView tvFilePath;
    private TextView tvStats;
    private SeekBar seekStartMinute;
    private TextView tvStartMinuteValue;
    private SeekBar seekEndMinute;
    private TextView tvEndMinuteValue;
    private Button btnPlay;
    private Button btnStop;
    private TextView tvCurrentMinute;
    private Spinner spinnerSpeed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gpx_replay);

        handler = new Handler(Looper.getMainLooper());
        playing = false;

        // Bind UI views
        tvFilePath = findViewById(R.id.tvFilePath);
        tvStats = findViewById(R.id.tvStats);
        seekStartMinute = findViewById(R.id.seekStartMinute);
        tvStartMinuteValue = findViewById(R.id.tvStartMinuteValue);
        seekEndMinute = findViewById(R.id.seekEndMinute);
        tvEndMinuteValue = findViewById(R.id.tvEndMinuteValue);
        btnPlay = findViewById(R.id.btnPlay);
        btnStop = findViewById(R.id.btnStop);
        tvCurrentMinute = findViewById(R.id.tvCurrentMinute);
        spinnerSpeed = findViewById(R.id.spinnerSpeed);

        // Display the GPX file path
        tvFilePath.setText(GPX_FILE_PATH);

        // Load and parse the GPX file
        harness = new GpxTestHarness();
        try {
            InputStream is = getAssets().open(GPX_FILE_PATH);
            harness.loadGpx(is);
        } catch (Exception e) {
            Log.e(TAG, "Failed to load GPX file: " + GPX_FILE_PATH, e);
            Toast.makeText(this, "GPX file not found: " + GPX_FILE_PATH, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // Check for empty track points
        if (harness.getTrackPointCount() == 0) {
            tvStats.setText("No track points found");
            btnPlay.setEnabled(false);
            setupSpinner();
            return;
        }

        // Display track stats
        int totalDuration = harness.getDurationMinutes();
        int pointCount = harness.getTrackPointCount();
        tvStats.setText("Duration: " + totalDuration + " min | Points: " + pointCount);

        // Initialize start/end minute values
        startMinute = 0;
        endMinute = totalDuration;

        // Configure SeekBars
        seekStartMinute.setMax(totalDuration);
        seekStartMinute.setProgress(0);
        tvStartMinuteValue.setText(String.valueOf(startMinute));

        seekEndMinute.setMax(totalDuration);
        seekEndMinute.setProgress(totalDuration);
        tvEndMinuteValue.setText(String.valueOf(endMinute));

        // SeekBar listeners
        seekStartMinute.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                startMinute = progress;
                tvStartMinuteValue.setText(String.valueOf(startMinute));
                validatePlayButton();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                // No action needed
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                // No action needed
            }
        });

        seekEndMinute.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                endMinute = progress;
                tvEndMinuteValue.setText(String.valueOf(endMinute));
                validatePlayButton();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                // No action needed
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                // No action needed
            }
        });

        // Play button — starts playback
        btnPlay.setOnClickListener(v -> startPlayback());

        // Stop button — starts disabled, stops playback when pressed
        btnStop.setEnabled(false);
        btnStop.setOnClickListener(v -> stopPlayback());

        // Setup speed multiplier spinner
        setupSpinner();

        // Initial play button validation
        validatePlayButton();

        // Wire Map button to launch GpxMapActivity
        Button btnMap = findViewById(R.id.btnMap);
        btnMap.setOnClickListener(v -> {
            startActivity(new Intent(GpxReplayActivity.this, GpxMapActivity.class));
        });
    }

    /**
     * Starts GPX replay playback. Computes the GPX start time from the selected
     * start minute, activates MockGpsState, disables UI controls that shouldn't
     * change during playback, and posts the tick Runnable.
     */
    private void startPlayback() {
        long gpxStartMs = harness.getMinTimeMs() + startMinute * 60000L;
        MockGpsState.startReplay(gpxStartMs);
        playing = true;

        // Update button states
        btnPlay.setEnabled(false);
        btnStop.setEnabled(true);

        // Disable SeekBars during playback
        seekStartMinute.setEnabled(false);
        seekEndMinute.setEnabled(false);

        // Post the first tick immediately
        handler.post(tickRunnable);
    }

    /**
     * Stops GPX replay playback. Cancels the tick Runnable, deactivates
     * MockGpsState, and re-enables UI controls.
     */
    private void stopPlayback() {
        handler.removeCallbacks(tickRunnable);
        MockGpsState.stop();
        playing = false;

        // Update button states
        btnStop.setEnabled(false);
        validatePlayButton(); // Re-enable Play if start < end

        // Re-enable SeekBars
        seekStartMinute.setEnabled(true);
        seekEndMinute.setEnabled(true);
    }

    /**
     * Configures the speed multiplier Spinner with the predefined values.
     * The Spinner entries are already set via XML {@code android:entries}, but
     * we set the default selection to 1.0x (index 1) and wire the listener
     * to call {@link #changeSpeed(float)} when the user selects a new speed.
     */
    private void setupSpinner() {
        // Default selection to 1.0x (index 1)
        spinnerSpeed.setSelection(1);

        spinnerSpeed.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, android.view.View view,
                                       int position, long id) {
                if (position >= 0 && position < SPEED_VALUES.length) {
                    changeSpeed(SPEED_VALUES[position]);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // No action needed
            }
        });
    }

    /**
     * Changes the replay speed multiplier. If not currently playing, simply
     * updates the multiplier. If playing, snapshots the current GPX time and
     * resets the wall/GPX reference times so that the position does not jump.
     *
     * <p>The continuity formula:
     * <pre>
     * currentGpxTime = replayGpxStartMs + (wallNow - replayWallStartMs) * oldMult
     * replayGpxStartMs = currentGpxTime
     * replayWallStartMs = wallNow
     * speedMultiplier = newMult
     * </pre>
     * After the change, {@code getCurrentGpxTimeMs()} returns
     * {@code newGpxStart + (0 * newMult) = currentGpxTime}, so no jump occurs.
     *
     * <p>This method is package-private to allow property-based testing (Property 9).
     *
     * @param newMultiplier the new speed multiplier value
     */
    void changeSpeed(float newMultiplier) {
        if (!playing) {
            MockGpsState.speedMultiplier = newMultiplier;
            return;
        }

        // Snapshot current GPX time before changing the multiplier
        long currentGpxTime = MockGpsState.getCurrentGpxTimeMs();

        // Reset reference points so position doesn't jump
        MockGpsState.replayGpxStartMs = currentGpxTime;
        MockGpsState.replayWallStartMs = System.currentTimeMillis();
        MockGpsState.speedMultiplier = newMultiplier;
    }

    /**
     * Validates whether the Play button should be enabled based on the
     * current start and end minute values. Play is disabled when
     * startMinute >= endMinute.
     */
    void validatePlayButton() {
        btnPlay.setEnabled(isPlayEnabled(startMinute, endMinute));
    }

    /**
     * Determines whether play should be enabled for the given start and end minutes.
     * Play is enabled only when startMinute is strictly less than endMinute.
     *
     * <p>This method is package-private to allow property-based testing (Property 8).
     *
     * @param startMin the selected start minute
     * @param endMin   the selected end minute
     * @return true if play should be enabled, false otherwise
     */
    static boolean isPlayEnabled(int startMin, int endMin) {
        return startMin < endMin;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopPlayback();
    }
}
