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

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Plain JVM tests driving the engine with a fake clock. */
public class ReplayEngineTest {

    private static final long T0 = 1_700_000_000_000L;
    private static final long DURATION = 60_000;   // one-minute track

    /** Manually advanced wall clock. */
    private static final class FakeClock implements ReplayEngine.Clock {
        long now = 5_000_000L;

        @Override
        public long nowMs() {
            return now;
        }

        void advance(long ms) {
            now += ms;
        }
    }

    /** Records every callback so tests can assert on ordering. */
    private static final class RecordingListener implements ReplayEngine.Listener {
        final List<Long> positions = new ArrayList<>();
        final List<ReplayEngine.State> states = new ArrayList<>();
        int finished;

        @Override
        public void onPosition(TrackPoint position, long trackTimeMs) {
            positions.add(trackTimeMs);
        }

        @Override
        public void onStateChanged(ReplayEngine.State state) {
            states.add(state);
        }

        @Override
        public void onFinished() {
            finished++;
        }
    }

    private FakeClock clock;
    private ReplayEngine engine;
    private RecordingListener listener;

    @Before
    public void setUp() {
        ReplayTrack track = ReplayTrack.of(Arrays.asList(
                new TrackPoint(45.0, -122.0, 0, T0),
                new TrackPoint(45.5, -122.5, 0, T0 + DURATION / 2),
                new TrackPoint(46.0, -123.0, 0, T0 + DURATION)));
        clock = new FakeClock();
        engine = new ReplayEngine(track, clock);
        listener = new RecordingListener();
        engine.setListener(listener);
    }

    @Test
    public void startsPausedAtFirstFix() {
        assertEquals(ReplayEngine.State.PAUSED, engine.getState());
        assertEquals(T0, engine.getTrackTimeMs());
        assertEquals(0.0, engine.getProgress(), 0);
        assertFalse(engine.isAtEnd());
    }

    @Test
    public void playAdvancesWithWallClockAtRealTime() {
        engine.play();
        clock.advance(10_000);
        assertEquals(T0 + 10_000, engine.getTrackTimeMs());
        assertEquals(45.0 + 0.5 * (10.0 / 30.0), engine.getPosition().latitude, 1e-9);
    }

    @Test
    public void speedScalesElapsedTime() {
        engine.setSpeed(5f);
        engine.play();
        clock.advance(2_000);
        assertEquals(T0 + 10_000, engine.getTrackTimeMs());
    }

    @Test
    public void changingSpeedWhilePlayingDoesNotJump() {
        engine.play();
        clock.advance(5_000);                       // t = 5 s at 1x
        engine.setSpeed(2f);
        assertEquals(T0 + 5_000, engine.getTrackTimeMs());
        clock.advance(5_000);                       // + 10 s at 2x
        assertEquals(T0 + 15_000, engine.getTrackTimeMs());
    }

    @Test
    public void pauseFreezesAndResumeContinues() {
        engine.play();
        clock.advance(7_000);
        engine.pause();
        clock.advance(100_000);                     // wall time passes, track time must not
        assertEquals(T0 + 7_000, engine.getTrackTimeMs());
        engine.play();
        clock.advance(3_000);
        assertEquals(T0 + 10_000, engine.getTrackTimeMs());
    }

    @Test
    public void seekMovesTimelineAndClamps() {
        engine.seekTo(T0 + 20_000);
        assertEquals(T0 + 20_000, engine.getTrackTimeMs());
        engine.seekTo(T0 - 99_000);
        assertEquals(T0, engine.getTrackTimeMs());
        engine.seekTo(T0 + 99_000_000);
        assertEquals(T0 + DURATION, engine.getTrackTimeMs());
        engine.seekToProgress(0.25);
        assertEquals(T0 + 15_000, engine.getTrackTimeMs());
    }

    @Test
    public void seekWhilePlayingContinuesFromNewPoint() {
        engine.play();
        clock.advance(5_000);
        engine.seekTo(T0 + 30_000);
        clock.advance(1_000);
        assertEquals(T0 + 31_000, engine.getTrackTimeMs());
        assertTrue(engine.isPlaying());
    }

    @Test
    public void tickPublishesPositionsAndFinishesAtEnd() {
        engine.play();
        listener.positions.clear();

        clock.advance(30_000);
        assertTrue(engine.tick());
        assertEquals(Long.valueOf(T0 + 30_000), listener.positions.get(0));
        assertEquals(0, listener.finished);

        clock.advance(45_000);                      // past the end
        assertFalse(engine.tick());
        assertEquals(ReplayEngine.State.PAUSED, engine.getState());
        assertEquals(T0 + DURATION, engine.getTrackTimeMs());
        assertTrue(engine.isAtEnd());
        assertEquals(1, listener.finished);
        assertEquals(Long.valueOf(T0 + DURATION), listener.positions.get(listener.positions.size() - 1));

        assertFalse(engine.tick());                 // paused: no further callbacks
        assertEquals(1, listener.finished);
    }

    @Test
    public void playAfterFinishRestartsFromBeginning() {
        engine.play();
        clock.advance(DURATION + 1);
        engine.tick();
        assertTrue(engine.isAtEnd());

        engine.play();
        assertEquals(T0, engine.getTrackTimeMs());
        clock.advance(1_000);
        assertEquals(T0 + 1_000, engine.getTrackTimeMs());
    }

    @Test
    public void stopRewindsAndPauses() {
        engine.play();
        clock.advance(20_000);
        engine.stop();
        assertEquals(ReplayEngine.State.PAUSED, engine.getState());
        assertEquals(T0, engine.getTrackTimeMs());
        assertEquals(Arrays.asList(ReplayEngine.State.PLAYING, ReplayEngine.State.PAUSED), listener.states);
    }

    @Test
    public void tickWhilePausedIsNoOp() {
        assertFalse(engine.tick());
        assertTrue(listener.positions.isEmpty());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonPositiveSpeed() {
        engine.setSpeed(0f);
    }

    @Test
    public void stateChangeIsReportedOncePerTransition() {
        engine.play();
        engine.play();
        engine.pause();
        engine.pause();
        assertEquals(Arrays.asList(ReplayEngine.State.PLAYING, ReplayEngine.State.PAUSED), listener.states);
    }
}
