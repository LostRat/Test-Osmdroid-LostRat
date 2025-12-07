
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
package com.pdxzone.test_osmdroid_lostrat;

import android.util.Log;
import android.util.Xml;

import org.osmdroid.util.GeoPoint;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class GPXParser {

    private static final String TAG = "GPXParser";
    private static final String ns = null;

    public static GpxTrack parse(InputStream in) throws XmlPullParserException, IOException {
        Log.i(TAG, "Starting GPX parsing");
        try {
            XmlPullParser parser = Xml.newPullParser();
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
            parser.setInput(in, null);
            parser.nextTag();
            GpxTrack track = readFeed(parser);
            Log.i(TAG, "Finished GPX parsing");
            return track;
        } finally {
            in.close();
        }
    }

    private static GpxTrack readFeed(XmlPullParser parser) throws XmlPullParserException, IOException {
        List<GeoPoint> points = new ArrayList<>();
        List<Double> elevations = new ArrayList<>();

        parser.require(XmlPullParser.START_TAG, ns, "gpx");
        while (parser.next() != XmlPullParser.END_TAG) {
            if (parser.getEventType() != XmlPullParser.START_TAG) {
                continue;
            }
            String name = parser.getName();
            if (name.equals("trk")) {
                Log.i(TAG, "Found trk tag");
                while (parser.next() != XmlPullParser.END_TAG) {
                    if (parser.getEventType() != XmlPullParser.START_TAG) {
                        continue;
                    }
                    String trkName = parser.getName();
                    if (trkName.equals("trkseg")) {
                        Log.i(TAG, "Found trkseg tag");
                        while (parser.next() != XmlPullParser.END_TAG) {
                            if (parser.getEventType() != XmlPullParser.START_TAG) {
                                continue;
                            }
                            String tagName = parser.getName();
                            if (tagName.equals("trkpt")) {
                                GeoPoint point = readTrkpt(parser, elevations);
                                points.add(point);
                            } else {
                                skip(parser);
                            }
                        }
                    } else {
                        skip(parser);
                    }
                }
            } else {
                skip(parser);
            }
        }
        return new GpxTrack(points, elevations);
    }

    private static GeoPoint readTrkpt(XmlPullParser parser, List<Double> elevations) throws XmlPullParserException, IOException {
        parser.require(XmlPullParser.START_TAG, ns, "trkpt");
        double lat = 0;
        double lon = 0;
        try {
            lat = Double.parseDouble(parser.getAttributeValue(null, "lat"));
            lon = Double.parseDouble(parser.getAttributeValue(null, "lon"));
        } catch (NumberFormatException e) {
            Log.e(TAG, "Invalid lat/lon format", e);
        }

        double alt = 0;
        boolean eleFound = false;

        while (parser.next() != XmlPullParser.END_TAG) {
            if (parser.getEventType() != XmlPullParser.START_TAG) {
                continue;
            }
            String name = parser.getName();
            if (name.equals("ele")) {
                try {
                    alt = readElevation(parser);
                    eleFound = true;
                } catch (NumberFormatException e) {
                    Log.e(TAG, "Invalid elevation format", e);
                }
            } else {
                skip(parser);
            }
        }
        
        // Always add elevation to keep lists in sync
        elevations.add(alt);
        
        return new GeoPoint(lat, lon, alt);
    }

    private static double readElevation(XmlPullParser parser) throws IOException, XmlPullParserException {
        parser.require(XmlPullParser.START_TAG, ns, "ele");
        double elevation = Double.parseDouble(readText(parser));
//        Log.i(TAG, "Found ele tag with elevation: " + elevation);
        parser.require(XmlPullParser.END_TAG, ns, "ele");
        return elevation;
    }

    private static String readText(XmlPullParser parser) throws IOException, XmlPullParserException {
        String result = "";
        if (parser.next() == XmlPullParser.TEXT) {
            result = parser.getText();
            parser.nextTag();
        }
        return result;
    }

    private static void skip(XmlPullParser parser) throws XmlPullParserException, IOException {
        if (parser.getEventType() != XmlPullParser.START_TAG) {
            throw new IllegalStateException();
        }
        int depth = 1;
        while (depth > 0) {
            switch (parser.next()) {
                case XmlPullParser.END_TAG:
                    depth--;
                    break;
                case XmlPullParser.START_TAG:
                    depth++;
                    break;
            }
        }
    }
}
