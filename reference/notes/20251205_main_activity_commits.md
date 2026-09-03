# Suggested Git Commit Messages

## Commit 1: UI/UX Enhancements and Theming

**Subject:** `Refactor UI/UX and introduce edge-to-edge display`

**Message:**
```
Refactor UI/UX and introduce edge-to-edge display

- Update `activity_main.xml` to include new Floating Action Buttons for GPX and GeoPackage layers.
- Apply translucent status and navigation bars across light and dark themes for an edge-to-edge display experience.
- Replace `Toast` messages with `Snackbar` for improved user feedback consistency.
- Add `CopyrightOverlay` to the map view.
- Implement edge-to-edge display listener in `MainActivity`.
```

## Commit 2: Integrate GPX Track Display with Elevation Styling

**Subject:** `Implement GPX track display with dynamic elevation coloring`

**Message:**
```
Implement GPX track display with dynamic elevation coloring

- Integrate GPX parsing and display capabilities into `MainActivity`.
- Add functionality to draw GPX tracks on the map, segmenting them by elevation.
- Introduce dynamic color styling for GPX track segments based on elevation changes (e.g., green-to-blue, blue-to-red).
- Allow toggling GPX track visibility and cycling through color styles via a Floating Action Button.
```

## Commit 3: Integrate GeoPackage Vector Features and Map State Persistence

**Subject:** `Integrate GeoPackage vector features and map state persistence`

**Message:**
```
Integrate GeoPackage vector features and map state persistence

- Add functionality to load and display GeoPackage vector features (polylines) on the map.
- Implement a background `AsyncTask` (`LoadGeopackageFeaturesTask`) for asynchronous GeoPackage feature loading.
- Provide options to toggle visibility and "flash" GeoPackage layers via a Floating Action Button.
- Introduce map state persistence using `SharedPreferences` to save and restore map center, zoom, and current map source.
- Add a new `GEOPACKAGE_TEST` map source option.
```
