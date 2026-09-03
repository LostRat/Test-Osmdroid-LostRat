# TestOsmdroidLostRat

An Android test application for the [LostRat/osmdroid-lostrat](https://github.com/LostRat/osmdroid-lostrat) fork of [osmdroid](https://github.com/osmdroid/osmdroid).

## Purpose

This application serves as a **testbed for exploring and validating osmdroid functionality**, including:

- **Online & Offline Map Rendering** - Mapnik, USGS Topo, MapsForge (.map), and MBTiles formats
- **GPX Track Display** - Parse and render GPX tracks with elevation-based color gradients
- **GeoPackage Support** - Load and display vector features from GeoPackage files
- **User Location** - Real-time location overlay
- **Map Controls** - Zooming, centering, and map source toggling

## About the Fork

This project tests the [osmdroid-lostrat](https://github.com/LostRat/osmdroid-lostrat) fork, which includes experimental changes and fixes to the osmdroid library. The fork is based on [osmdroid/osmdroid](https://github.com/osmdroid/osmdroid).

## Building

This is a standard Android project built with Gradle.

```bash
# Build the project
./gradlew build

# Install on connected device/emulator
./gradlew installDebug

# Run tests
./gradlew test
```

## Dependencies

| Library | Purpose |
|---------|---------|
| [osmdroid-lostrat](https://github.com/LostRat/osmdroid-lostrat) | Core mapping library (fork) |
| [mapsforge](https://github.com/mapsforge/mapsforge) | Offline .map file rendering |
| [geopackage-android](https://github.com/ngageoint/geopackage-android) | GeoPackage feature display |

## Project Structure

```
app/src/main/java/com/pdxzone/test_osmdroid_lostrat/
├── MainActivity.java          # Main map activity
├── GPXParser.java             # GPX file parsing
├── GpxTrack.java              # GPX track data model
├── GeoPackageUtils.java       # GeoPackage utilities
├── DisplayScalingUtils.java   # Screen density scaling
├── mapsforge/
│   └── MapsForgeTileCacheHelper.java  # MapsForge disk tile cache (see docs/mapsforge-tile-cache.md)
└── util/
    ├── BoundingBox.java       # Geographic bounding box
    └── GPXBoundingBoxUtil.java # GPX bounds computation
```

See also [docs/mapsforge-tile-cache.md](docs/mapsforge-tile-cache.md) for the offline MapsForge rendered-tile caching scheme.

Reference code and notes that are **not** compiled or maintained live under [reference/](reference/); see its README before reusing anything from it.

## License

This project is licensed under the Apache License 2.0 - see the [LICENSE](LICENSE) file for details.

## Author

**LostRat** (Ron Ledbury) - [GitHub](https://github.com/LostRat) - <ron.ledbury@gmail.com>

See [CONTRIBUTORS.md](CONTRIBUTORS.md) for additional attribution information.
