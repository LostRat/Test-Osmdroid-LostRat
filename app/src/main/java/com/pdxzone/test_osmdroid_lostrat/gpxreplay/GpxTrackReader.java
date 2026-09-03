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

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the timed {@code <trkpt>} fixes out of a GPX 1.1 stream into a {@link ReplayTrack}.
 * <p>
 * Everything else in the file (waypoints, routes, extensions, metadata) is ignored, so the reader works
 * on plain recorder output as well as on files that bundle extra data. Points without a parseable
 * {@code <time>} or lat/lon are skipped because they cannot be placed on the replay timeline.
 * <p>
 * Uses the XmlPull API that ships with Android (and with Robolectric for unit tests). Timestamps are
 * parsed by hand so the class stays free of {@code java.time}, which needs API 26 or desugaring.
 */
public final class GpxTrackReader {

    private static final Pattern ISO_TIME = Pattern.compile(
            "^(\\d{4})-(\\d{2})-(\\d{2})T(\\d{2}):(\\d{2}):(\\d{2})(?:\\.(\\d+))?(Z|[+-]\\d{2}:?\\d{2})?$");

    private GpxTrackReader() {
    }

    /**
     * Parses the stream and closes it.
     *
     * @throws IOException            if the stream fails or contains no timed track points
     * @throws XmlPullParserException if the XML is malformed
     */
    public static ReplayTrack read(InputStream in) throws IOException, XmlPullParserException {
        List<TrackPoint> points = new ArrayList<>();
        try {
            XmlPullParserFactory factory = XmlPullParserFactory.newInstance();
            factory.setNamespaceAware(true);
            XmlPullParser parser = factory.newPullParser();
            parser.setInput(in, null);

            int event = parser.getEventType();
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && "trkpt".equals(parser.getName())) {
                    TrackPoint p = readTrkpt(parser);
                    if (p != null) {
                        points.add(p);
                    }
                }
                event = parser.next();
            }
        } finally {
            in.close();
        }
        if (points.isEmpty()) {
            throw new IOException("GPX contains no <trkpt> elements with a valid <time>");
        }
        return ReplayTrack.of(points);
    }

    /** Called at the {@code <trkpt>} START_TAG; returns with the parser on its END_TAG. */
    private static TrackPoint readTrkpt(XmlPullParser parser) throws IOException, XmlPullParserException {
        double lat = parseDouble(parser.getAttributeValue(null, "lat"), Double.NaN);
        double lon = parseDouble(parser.getAttributeValue(null, "lon"), Double.NaN);
        double ele = 0.0;
        long timeMs = -1;

        int depth = 1;
        while (depth > 0) {
            int event = parser.next();
            if (event == XmlPullParser.START_TAG) {
                String name = parser.getName();
                if (depth == 1 && "ele".equals(name)) {
                    ele = parseDouble(parser.nextText(), 0.0);   // nextText() leaves the parser on </ele>
                } else if (depth == 1 && "time".equals(name)) {
                    timeMs = parseIsoTimeMs(parser.nextText());
                } else {
                    depth++;                                      // unknown child: descend and skip it
                }
            } else if (event == XmlPullParser.END_TAG) {
                depth--;
            } else if (event == XmlPullParser.END_DOCUMENT) {
                throw new XmlPullParserException("Unexpected end of document inside <trkpt>");
            }
        }

        if (Double.isNaN(lat) || Double.isNaN(lon) || timeMs < 0) {
            return null;
        }
        return new TrackPoint(lat, lon, ele, timeMs);
    }

    private static double parseDouble(String s, double fallback) {
        if (s == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * Parses GPX/ISO-8601 timestamps such as {@code 2026-02-09T09:47:15Z}, {@code ...15.250Z} or
     * {@code ...15+00:00}. A missing zone is treated as UTC, as the GPX schema requires.
     *
     * @return epoch milliseconds, or -1 if the text does not match
     */
    static long parseIsoTimeMs(String text) {
        if (text == null) {
            return -1;
        }
        Matcher m = ISO_TIME.matcher(text.trim());
        if (!m.matches()) {
            return -1;
        }
        Calendar cal = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        cal.clear();
        cal.set(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)) - 1, Integer.parseInt(m.group(3)),
                Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5)), Integer.parseInt(m.group(6)));
        long ms = cal.getTimeInMillis();

        String fraction = m.group(7);
        if (fraction != null) {
            String millis = (fraction + "00").substring(0, 3);   // ".2" -> 200 ms, ".123456" -> 123 ms
            ms += Integer.parseInt(millis);
        }

        String zone = m.group(8);
        if (zone != null && !"Z".equals(zone)) {
            int sign = zone.charAt(0) == '-' ? -1 : 1;
            String digits = zone.substring(1).replace(":", "");
            int offsetMin = Integer.parseInt(digits.substring(0, 2)) * 60 + Integer.parseInt(digits.substring(2, 4));
            ms -= sign * offsetMin * 60_000L;                    // local = UTC + offset, so UTC = local - offset
        }
        return ms;
    }
}
