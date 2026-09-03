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

/**
 * The replay timeline: maps wall-clock time onto track time at a chosen speed.
 * <p>
 * Pure Java and single-threaded by design. It never schedules anything itself; something else (on Android,
 * {@link ReplayPlayer}) calls {@link #tick()} periodically while playing. All state changes are reported
 * to one {@link Listener}, which is the integration point for anything that wants to consume the replayed
 * position: a map overlay, a mock location provider, a log.
 * <p>
 * Timing model: while playing, {@code trackTime = anchorTrackMs + (now - anchorWallMs) * speed}. Pausing,
 * seeking and speed changes all re-anchor at the current track time, so none of them cause a jump.
 */
public final class ReplayEngine {

    public enum State {
        /** Not advancing. Covers "never started", "paused" and "finished"; see {@link #isAtEnd()}. */
        PAUSED,
        PLAYING
    }

    /** Wall-clock source. Injected so tests can drive the timeline deterministically. */
    public interface Clock {
        long nowMs();
    }

    public interface Listener {
        /** Current position. Fired on every tick and after play/pause/stop/seek. */
        void onPosition(TrackPoint position, long trackTimeMs);

        void onStateChanged(State state);

        /** The track time reached the last fix. State is already {@link State#PAUSED}. */
        void onFinished();
    }

    public static final Clock SYSTEM_CLOCK = new Clock() {
        @Override
        public long nowMs() {
            return System.currentTimeMillis();
        }
    };

    private final ReplayTrack track;
    private final Clock clock;
    private Listener listener;
    private State state = State.PAUSED;
    private float speed = 1.0f;
    /** Track time at the anchor. While paused this is simply the current track time. */
    private long anchorTrackMs;
    /** Wall time when the anchor was set. Only meaningful while playing. */
    private long anchorWallMs;

    public ReplayEngine(ReplayTrack track) {
        this(track, SYSTEM_CLOCK);
    }

    public ReplayEngine(ReplayTrack track, Clock clock) {
        if (track == null || clock == null) {
            throw new IllegalArgumentException("track and clock are required");
        }
        this.track = track;
        this.clock = clock;
        this.anchorTrackMs = track.getStartTimeMs();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public ReplayTrack getTrack() {
        return track;
    }

    public State getState() {
        return state;
    }

    public boolean isPlaying() {
        return state == State.PLAYING;
    }

    public float getSpeed() {
        return speed;
    }

    /** Current track time in epoch milliseconds, clamped to the track. */
    public long getTrackTimeMs() {
        if (state != State.PLAYING) {
            return anchorTrackMs;
        }
        long elapsedWall = clock.nowMs() - anchorWallMs;
        return track.clampTime(anchorTrackMs + (long) (elapsedWall * speed));
    }

    /** Milliseconds since the first fix. */
    public long getElapsedMs() {
        return getTrackTimeMs() - track.getStartTimeMs();
    }

    /** 0.0 at the first fix, 1.0 at the last. A single-point track reports 1.0. */
    public double getProgress() {
        long duration = track.getDurationMs();
        return duration <= 0 ? 1.0 : (double) getElapsedMs() / (double) duration;
    }

    public boolean isAtEnd() {
        return getTrackTimeMs() >= track.getEndTimeMs();
    }

    public TrackPoint getPosition() {
        return track.positionAt(getTrackTimeMs());
    }

    /** Starts advancing. Playing again after the end restarts from the first fix. */
    public void play() {
        if (state == State.PLAYING) {
            return;
        }
        if (anchorTrackMs >= track.getEndTimeMs()) {
            anchorTrackMs = track.getStartTimeMs();
        }
        anchorWallMs = clock.nowMs();
        setState(State.PLAYING);
        notifyPosition(anchorTrackMs);
    }

    /** Freezes at the current track time. */
    public void pause() {
        if (state != State.PLAYING) {
            return;
        }
        anchorTrackMs = getTrackTimeMs();
        setState(State.PAUSED);
        notifyPosition(anchorTrackMs);
    }

    /** Pauses and rewinds to the first fix. */
    public void stop() {
        anchorTrackMs = track.getStartTimeMs();
        anchorWallMs = clock.nowMs();
        if (state == State.PLAYING) {
            setState(State.PAUSED);
        }
        notifyPosition(anchorTrackMs);
    }

    /** Jumps to an absolute track time (clamped). Playback state is unchanged. */
    public void seekTo(long trackTimeMs) {
        anchorTrackMs = track.clampTime(trackTimeMs);
        anchorWallMs = clock.nowMs();
        notifyPosition(anchorTrackMs);
    }

    /** Jumps to a fraction of the track, 0.0 = first fix, 1.0 = last fix. */
    public void seekToProgress(double fraction) {
        double f = Math.max(0.0, Math.min(1.0, fraction));
        seekTo(track.getStartTimeMs() + (long) (f * track.getDurationMs()));
    }

    /**
     * Changes the speed multiplier (1.0 = real time). Takes effect from the current position without
     * a jump, whether playing or paused.
     *
     * @throws IllegalArgumentException if {@code multiplier} is not positive
     */
    public void setSpeed(float multiplier) {
        if (!(multiplier > 0f)) {
            throw new IllegalArgumentException("speed must be > 0, was " + multiplier);
        }
        if (state == State.PLAYING) {
            anchorTrackMs = getTrackTimeMs();
            anchorWallMs = clock.nowMs();
        }
        speed = multiplier;
    }

    /**
     * Publishes the current position. Call at whatever rate the display needs (5 to 10 Hz is plenty).
     * When the end of the track is reached the engine pauses there and fires {@link Listener#onFinished()}.
     *
     * @return {@code true} if still playing and further ticks are wanted
     */
    public boolean tick() {
        if (state != State.PLAYING) {
            return false;
        }
        long t = getTrackTimeMs();
        if (t >= track.getEndTimeMs()) {
            anchorTrackMs = track.getEndTimeMs();
            setState(State.PAUSED);
            notifyPosition(anchorTrackMs);
            if (listener != null) {
                listener.onFinished();
            }
            return false;
        }
        notifyPosition(t);
        return true;
    }

    private void setState(State newState) {
        if (state == newState) {
            return;
        }
        state = newState;
        if (listener != null) {
            listener.onStateChanged(newState);
        }
    }

    private void notifyPosition(long trackTimeMs) {
        if (listener != null) {
            listener.onPosition(track.positionAt(trackTimeMs), trackTimeMs);
        }
    }
}
