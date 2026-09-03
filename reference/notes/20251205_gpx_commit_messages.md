# Suggested Git Commit Messages

## Commit 1: Data Model

**Subject:** `Add GpxTrack data model`

**Message:**
```
Add GpxTrack data model

Introduces a simple container class `GpxTrack` to hold parsed GPX data.
This class stores a list of `GeoPoint` coordinates and their corresponding elevation values.
```

## Commit 2: Parser Implementation

**Subject:** `Implement GPXParser for reading track data`

**Message:**
```
Implement GPXParser for reading track data

Adds `GPXParser` utility class to parse GPX files using `XmlPullParser`.
- Supports parsing `trk`, `trkseg`, and `trkpt` elements.
- Extracts latitude, longitude, and elevation data.
- Returns a `GpxTrack` object containing the parsed points.
```
