# Suggested Git Commit Messages

## Commit 1: Interactive GeoPackage Polyline

**Subject:** `Add GeoPackagePolyline for interactive feature display`

**Message:**
```
Add GeoPackagePolyline for interactive feature display

Introduces `GeoPackagePolyline`, a custom `osmdroid.Polyline` that extends its functionality.
- Stores GeoPackage `FeatureRow` attributes.
- Displays feature attributes in a `Snackbar` when the polyline is clicked on the map.
- Assigns an ID to the polyline based on the GeoPackage feature ID.
```

## Commit 2: GeoPackage Feature Loading Utility

**Subject:** `Implement GeoPackageUtils for loading vector features`

**Message:**
```
Implement GeoPackageUtils for loading vector features

Adds `GeoPackageUtils` class to facilitate loading vector features from GeoPackage files.
- Provides `loadFeatures` method to parse GeoPackage (`.gpkg`) files.
- Converts `LineString` and `MultiLineString` geometries into `GeoPackagePolyline` overlays.
- Includes logic for dynamic polyline coloring based on feature attributes.
- Incorporates diagnostic SQLite inspection to verify GeoPackage file access.
- Addresses GeoPackage opening robustness by using `importGeoPackage`.
```
