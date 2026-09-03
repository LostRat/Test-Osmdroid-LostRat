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

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a replayed track on an osmdroid {@link MapView}: the whole track as a faint line, the part already
 * "walked" as a bold line, and a marker at the current position.
 * <p>
 * Uses only stock osmdroid overlays ({@link Polyline}, {@link Marker}), so it works unchanged in any
 * osmdroid or osmdroid-lostrat app. With osmdroid-lostrat the marker is placed on the interactive layer
 * above the polylines automatically. Feed it from {@link ReplayEngine.Listener#onPosition}.
 */
public final class TrackReplayOverlays {

    private static final int FULL_TRACK_COLOR = 0x9033B5E5;   // translucent blue
    private static final float FULL_TRACK_WIDTH = 6f;
    private static final int PROGRESS_COLOR = 0xFFFF6F00;     // solid orange
    private static final float PROGRESS_WIDTH = 10f;

    private final MapView mapView;
    private final ReplayTrack track;
    private final List<GeoPoint> fullPoints;
    private final Polyline fullTrackLine;
    private final Polyline progressLine;
    private final Marker positionMarker;
    private boolean follow = true;
    private boolean attached;

    public TrackReplayOverlays(MapView mapView, ReplayTrack track) {
        this.mapView = mapView;
        this.track = track;

        fullPoints = new ArrayList<>(track.size());
        for (TrackPoint p : track.getPoints()) {
            fullPoints.add(new GeoPoint(p.latitude, p.longitude));
        }

        fullTrackLine = new Polyline(mapView);
        fullTrackLine.setPoints(fullPoints);
        fullTrackLine.getOutlinePaint().setColor(FULL_TRACK_COLOR);
        fullTrackLine.getOutlinePaint().setStrokeWidth(FULL_TRACK_WIDTH);
        fullTrackLine.setInfoWindow(null);   // no bubble on tap

        progressLine = new Polyline(mapView);
        progressLine.getOutlinePaint().setColor(PROGRESS_COLOR);
        progressLine.getOutlinePaint().setStrokeWidth(PROGRESS_WIDTH);
        progressLine.setInfoWindow(null);

        positionMarker = new Marker(mapView);
        positionMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        positionMarker.setPosition(fullPoints.get(0));
    }

    /** The marker, so callers can set their own icon or title before {@link #attach()}. */
    public Marker getPositionMarker() {
        return positionMarker;
    }

    /** Adds the three overlays to the map and shows the start of the track. */
    public void attach() {
        if (attached) {
            return;
        }
        List<org.osmdroid.views.overlay.Overlay> overlays = mapView.getOverlays();
        overlays.add(fullTrackLine);
        overlays.add(progressLine);
        overlays.add(positionMarker);
        attached = true;
        update(track.get(0), track.getStartTimeMs());
    }

    /** Removes the overlays. Safe to call more than once. */
    public void detach() {
        if (!attached) {
            return;
        }
        List<org.osmdroid.views.overlay.Overlay> overlays = mapView.getOverlays();
        overlays.remove(positionMarker);
        overlays.remove(progressLine);
        overlays.remove(fullTrackLine);
        attached = false;
        mapView.invalidate();
    }

    /**
     * Moves the marker and extends the walked line to {@code position}.
     * Rebuilding the walked line is O(n) list copying, which is negligible at a few thousand points.
     */
    public void update(TrackPoint position, long trackTimeMs) {
        GeoPoint here = new GeoPoint(position.latitude, position.longitude);

        int lastFixIndex = track.indexAtOrBefore(trackTimeMs);
        List<GeoPoint> walked = new ArrayList<>(lastFixIndex + 2);
        walked.addAll(fullPoints.subList(0, lastFixIndex + 1));
        walked.add(here);
        progressLine.setPoints(walked);

        positionMarker.setPosition(here);
        if (follow) {
            mapView.getController().setCenter(here);
        }
        mapView.invalidate();
    }

    /** When true the map re-centres on the marker at every update. Default true. */
    public void setFollow(boolean follow) {
        this.follow = follow;
        if (follow) {
            mapView.getController().setCenter(positionMarker.getPosition());
        }
    }

    public boolean isFollowing() {
        return follow;
    }

    /**
     * Fits the whole track on screen. The map must already be laid out (non-zero size), so call this from
     * {@code mapView.post(...)} or later.
     */
    public void zoomToTrack(int paddingPx) {
        BoundingBox box = new BoundingBox(
                track.getMaxLatitude(), track.getMaxLongitude(),
                track.getMinLatitude(), track.getMinLongitude());
        mapView.zoomToBoundingBox(box, false, paddingPx);
    }
}
