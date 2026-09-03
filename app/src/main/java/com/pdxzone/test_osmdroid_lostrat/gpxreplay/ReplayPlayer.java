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

import android.os.Handler;
import android.os.Looper;

/**
 * Drives a {@link ReplayEngine} from the Android main thread.
 * <p>
 * This is the only replay class that knows about Android threading. It posts {@link ReplayEngine#tick()}
 * on a main-looper {@link Handler} while playing and stops posting when the engine pauses, stops or
 * finishes. Because every call happens on the main thread, listener callbacks arrive there too, so they
 * can touch views and overlays directly.
 * <p>
 * Call {@link #release()} from {@code onDestroy()} so no tick outlives the screen.
 */
public final class ReplayPlayer {

    /** 5 Hz keeps a marker moving smoothly at 10x without wasting battery. */
    public static final long DEFAULT_TICK_INTERVAL_MS = 200;

    private final ReplayEngine engine;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long tickIntervalMs;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (engine.tick()) {
                handler.postDelayed(this, tickIntervalMs);
            }
        }
    };

    public ReplayPlayer(ReplayTrack track) {
        this(new ReplayEngine(track), DEFAULT_TICK_INTERVAL_MS);
    }

    public ReplayPlayer(ReplayEngine engine, long tickIntervalMs) {
        if (tickIntervalMs <= 0) {
            throw new IllegalArgumentException("tickIntervalMs must be > 0");
        }
        this.engine = engine;
        this.tickIntervalMs = tickIntervalMs;
    }

    public ReplayEngine getEngine() {
        return engine;
    }

    public ReplayTrack getTrack() {
        return engine.getTrack();
    }

    public void setListener(ReplayEngine.Listener listener) {
        engine.setListener(listener);
    }

    public void play() {
        engine.play();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    public void pause() {
        engine.pause();
        handler.removeCallbacks(ticker);
    }

    public void stop() {
        engine.stop();
        handler.removeCallbacks(ticker);
    }

    public void togglePlayPause() {
        if (engine.isPlaying()) {
            pause();
        } else {
            play();
        }
    }

    public void seekTo(long trackTimeMs) {
        engine.seekTo(trackTimeMs);
    }

    public void seekToProgress(double fraction) {
        engine.seekToProgress(fraction);
    }

    public void setSpeed(float multiplier) {
        engine.setSpeed(multiplier);
    }

    public float getSpeed() {
        return engine.getSpeed();
    }

    public ReplayEngine.State getState() {
        return engine.getState();
    }

    public boolean isPlaying() {
        return engine.isPlaying();
    }

    public long getTrackTimeMs() {
        return engine.getTrackTimeMs();
    }

    public TrackPoint getPosition() {
        return engine.getPosition();
    }

    /** Cancels pending ticks and detaches the listener. The player must not be used afterwards. */
    public void release() {
        handler.removeCallbacks(ticker);
        engine.setListener(null);
    }
}
