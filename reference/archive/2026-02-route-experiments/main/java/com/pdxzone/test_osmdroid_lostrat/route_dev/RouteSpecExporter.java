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
package com.pdxzone.test_osmdroid_lostrat.route_dev;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Writes a GPX file containing the route (rte) from segments and optionally
 * the refined track (trk) when pace was preserved.
 */
public final class RouteSpecExporter {

    private static final String PDX_OSM_NS = "http://www.pdxwalk.com/gpx/extensions/v1";
    private static final String GPX_NS = "http://www.topografix.com/GPX/1/1";

    /**
     * Writes GPX to the given file. Includes refined track if present in result,
     * and one rte per way segment with osm_id extension.
     *
     * @param result    from GpxToRouteSpecConverter.convert()
     * @param outputFile file to write
     * @throws IOException if write fails
     */
    public void export(RouteSpecResult result, File outputFile) throws IOException {
        if (result == null || outputFile == null) {
            throw new IllegalArgumentException("result and outputFile must be non-null");
        }

        StringBuilder sb = new StringBuilder();

        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<gpx version=\"1.1\" creator=\"RouteSpecExporter\" ");
        sb.append("xmlns=\"").append(GPX_NS).append("\" ");
        sb.append("xmlns:pdx_osm=\"").append(PDX_OSM_NS).append("\">\n");

        sb.append("  <metadata>\n");
        sb.append("    <name>").append(escapeXml(outputFile.getName())).append("</name>\n");
        sb.append("    <time>").append(isoTime(System.currentTimeMillis())).append("</time>\n");
        sb.append("  </metadata>\n");

        if (result.refinedTrack != null && !result.refinedTrack.isEmpty()) {
            appendTrack(sb, result.refinedTrack);
        }

        for (WaySegment seg : result.segments) {
            appendRoute(sb, seg);
        }

        sb.append("</gpx>\n");

        try (FileWriter w = new FileWriter(outputFile)) {
            w.write(sb.toString());
        }
    }

    private void appendTrack(StringBuilder sb, List<RouteSpecResult.SnappedTrackPoint> refinedTrack) {
        sb.append("  <trk>\n");
        sb.append("    <name>Refined track (snapped to route)</name>\n");
        sb.append("    <trkseg>\n");
        for (RouteSpecResult.SnappedTrackPoint pt : refinedTrack) {
            sb.append("      <trkpt lat=\"").append(formatCoord(pt.lat));
            sb.append("\" lon=\"").append(formatCoord(pt.lon)).append("\">\n");
            if (pt.ele != 0) {
                sb.append("        <ele>").append(String.format(Locale.US, "%.1f", pt.ele)).append("</ele>\n");
            }
            if (pt.timestampMs != 0) {
                sb.append("        <time>").append(isoTime(pt.timestampMs)).append("</time>\n");
            }
            sb.append("      </trkpt>\n");
        }
        sb.append("    </trkseg>\n");
        sb.append("  </trk>\n");
    }

    private void appendRoute(StringBuilder sb, WaySegment seg) {
        List<double[]> verts = seg.getVertices();
        if (verts == null || verts.isEmpty()) return;

        sb.append("  <rte>\n");
        sb.append("    <name>Way ").append(seg.wayId).append("</name>\n");
        sb.append("    <extensions>\n");
        sb.append("      <pdx_osm:osm_id>").append(seg.wayId).append("</pdx_osm:osm_id>\n");
        if (seg.isReversed()) {
            sb.append("      <pdx_osm:reversed>true</pdx_osm:reversed>\n");
            sb.append("      <pdx_osm:comment>Segment traversed backwards from OSM source order</pdx_osm:comment>\n");
        }
        sb.append("    </extensions>\n");
        for (double[] v : verts) {
            if (v == null || v.length < 2) continue;
            sb.append("    <rtept lat=\"").append(formatCoord(v[0]));
            sb.append("\" lon=\"").append(formatCoord(v[1])).append("\">\n");
            sb.append("      <ele>0</ele>\n");
            sb.append("    </rtept>\n");
        }
        sb.append("  </rte>\n");
    }

    private static String formatCoord(double c) {
        return String.format(Locale.US, "%.6f", c);
    }

    private static String isoTime(long ms) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date(ms));
    }

    private static String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
