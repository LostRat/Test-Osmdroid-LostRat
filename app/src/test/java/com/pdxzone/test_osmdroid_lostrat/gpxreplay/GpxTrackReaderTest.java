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

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;

/**
 * Robolectric supplies the XmlPull implementation that the Android runtime normally provides.
 * The timestamp parser is exercised directly as well, since it is plain Java.
 */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = {35})
public class GpxTrackReaderTest {

    /** 2026-02-09T09:47:15Z */
    private static final long T_BASE = 1_770_630_435_000L;

    private static InputStream gpx(String body) {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<gpx xmlns=\"http://www.topografix.com/GPX/1/1\" xmlns:x=\"http://example.com/ext\" version=\"1.1\">"
                + body + "</gpx>";
        return new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void readsTimedTrackPointsInTimeOrder() throws Exception {
        ReplayTrack track = GpxTrackReader.read(gpx(
                "<trk><name>walk</name><trkseg>"
                        + "<trkpt lat=\"45.2\" lon=\"-122.2\"><ele>120</ele><time>2026-02-09T09:47:25Z</time></trkpt>"
                        + "<trkpt lat=\"45.1\" lon=\"-122.1\"><ele>110</ele><time>2026-02-09T09:47:15Z</time></trkpt>"
                        + "</trkseg></trk>"));

        assertEquals(2, track.size());
        assertEquals(45.1, track.get(0).latitude, 0);
        assertEquals(-122.1, track.get(0).longitude, 0);
        assertEquals(110, track.get(0).elevationM, 0);
        assertEquals(T_BASE, track.get(0).timeMs);
        assertEquals(T_BASE + 10_000, track.get(1).timeMs);
    }

    @Test
    public void ignoresRoutesWaypointsAndExtensions() throws Exception {
        ReplayTrack track = GpxTrackReader.read(gpx(
                "<metadata><extensions><x:date>20250226</x:date></extensions></metadata>"
                        + "<wpt lat=\"1\" lon=\"1\"><time>2026-02-09T09:47:15Z</time></wpt>"
                        + "<trk><trkseg>"
                        + "<trkpt lat=\"45.1\" lon=\"-122.1\">"
                        + "<time>2026-02-09T09:47:15Z</time>"
                        + "<extensions><x:hr>120</x:hr><x:nested><x:deep>1</x:deep></x:nested></extensions>"
                        + "</trkpt>"
                        + "</trkseg></trk>"
                        + "<rte><name>Elderberry Trail</name>"
                        + "<rtept lat=\"45.3\" lon=\"-122.3\"><ele>100</ele></rtept>"
                        + "</rte>"));

        assertEquals(1, track.size());
        assertEquals(45.1, track.get(0).latitude, 0);
        assertEquals(0.0, track.get(0).elevationM, 0);
    }

    @Test
    public void skipsPointsWithoutTimeOrWithBadCoordinates() throws Exception {
        ReplayTrack track = GpxTrackReader.read(gpx(
                "<trk><trkseg>"
                        + "<trkpt lat=\"45.1\" lon=\"-122.1\"><ele>1</ele></trkpt>"
                        + "<trkpt lat=\"abc\" lon=\"-122.1\"><time>2026-02-09T09:47:15Z</time></trkpt>"
                        + "<trkpt lat=\"45.1\" lon=\"-122.1\"><time>not a time</time></trkpt>"
                        + "<trkpt lat=\"45.2\" lon=\"-122.2\"><time>2026-02-09T09:47:16Z</time></trkpt>"
                        + "</trkseg></trk>"));

        assertEquals(1, track.size());
        assertEquals(45.2, track.get(0).latitude, 0);
    }

    @Test(expected = IOException.class)
    public void failsWhenNoTimedPoints() throws Exception {
        GpxTrackReader.read(gpx("<trk><trkseg><trkpt lat=\"1\" lon=\"2\"/></trkseg></trk>"));
    }

    @Test
    public void parsesIsoTimestampVariants() {
        assertEquals(T_BASE, GpxTrackReader.parseIsoTimeMs("2026-02-09T09:47:15Z"));
        assertEquals(T_BASE + 250, GpxTrackReader.parseIsoTimeMs("2026-02-09T09:47:15.25Z"));
        assertEquals(T_BASE + 123, GpxTrackReader.parseIsoTimeMs("2026-02-09T09:47:15.123456Z"));
        assertEquals(T_BASE, GpxTrackReader.parseIsoTimeMs("2026-02-09T09:47:15"));            // no zone = UTC
        assertEquals(T_BASE, GpxTrackReader.parseIsoTimeMs("2026-02-09T10:47:15+01:00"));      // one hour east
        assertEquals(T_BASE, GpxTrackReader.parseIsoTimeMs("2026-02-09T01:47:15-0800"));       // Pacific
        assertEquals(T_BASE, GpxTrackReader.parseIsoTimeMs("  2026-02-09T09:47:15Z\n"));
        assertEquals(-1, GpxTrackReader.parseIsoTimeMs("2026-02-09 09:47:15"));
        assertEquals(-1, GpxTrackReader.parseIsoTimeMs(""));
        assertEquals(-1, GpxTrackReader.parseIsoTimeMs(null));
    }
}
