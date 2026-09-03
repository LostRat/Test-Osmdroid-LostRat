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

### Getting the osmdroid-lostrat library

The app depends on the fork's three modules (`osmdroid-android`, `osmdroid-mapsforge`,
`osmdroid-geopackage`). `settings.gradle.kts` already lists both places they can come from,
`mavenLocal()` and JitPack, so switching is a matter of which lines are active in
`app/build.gradle.kts`.

**Option A: JitPack (no local build).** Use a fork tag. JitPack builds it from GitHub on first request.

```kotlin
implementation("com.github.LostRat.osmdroid-lostrat:osmdroid-android:v7.0.1-lostrat")
implementation("com.github.LostRat.osmdroid-lostrat:osmdroid-mapsforge:v7.0.1-lostrat")
implementation("com.github.LostRat.osmdroid-lostrat:osmdroid-geopackage:v7.0.1-lostrat")
```

JitPack serves tags, commit hashes and `master-SNAPSHOT` only. See the
[fork README](https://github.com/LostRat/osmdroid-lostrat#using-the-fork-in-your-app) for the details.

**Option B: Maven Local (unreleased fork changes).** This is what the checked-in `app/build.gradle.kts`
uses while a fork release is being prepared. Build the fork once and it publishes into the Maven
repository on your own machine:

```bash
cd /path/to/osmdroid-lostrat
./gradlew clean build publishToMavenLocal
```

```kotlin
// group is the plain com.github.lostrat, version is pom.version from the fork's gradle.properties
implementation("com.github.lostrat:osmdroid-android:7.0.2-lostrat-SNAPSHOT")
implementation("com.github.lostrat:osmdroid-mapsforge:7.0.2-lostrat-SNAPSHOT")
implementation("com.github.lostrat:osmdroid-geopackage:7.0.2-lostrat-SNAPSHOT")
```

Maven Local is just a folder: `~/.m2/repository` (on Windows `C:\Users\<you>\.m2\repository`).
After publishing you should find
`com/github/lostrat/osmdroid-android/7.0.2-lostrat-SNAPSHOT/osmdroid-android-7.0.2-lostrat-SNAPSHOT.aar`
in there. If Gradle reports "Could not find com.github.lostrat:...", that file is missing or the
version string differs from the fork's `pom.version`. Note the two group ids are different on
purpose: JitPack prefixes the GitHub owner and repo, Maven Local uses the fork's own `pom.groupId`.
Gradle's own explanation of `mavenLocal()` is in
[Declaring repositories](https://docs.gradle.org/current/userguide/declaring_repositories_basics.html).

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
├── gpxreplay/                 # GPX track replay on the map (see docs/gpx-replay.md)
│   ├── TrackPoint.java        # One timed fix
│   ├── ReplayTrack.java       # Sorted track, interpolated positionAt(t)
│   ├── GpxTrackReader.java    # <trkpt> parser
│   ├── ReplayEngine.java      # Timeline: play/pause/seek/speed, pure Java
│   ├── ReplayPlayer.java      # Main-thread ticker for the engine
│   ├── TrackReplayOverlays.java  # Polylines + marker on the MapView
│   └── TrackReplayActivity.java  # Reference screen with toolbar and transport controls
├── mapsforge/
│   └── MapsForgeTileCacheHelper.java  # MapsForge disk tile cache (see docs/mapsforge-tile-cache.md)
└── util/
    ├── BoundingBox.java       # Geographic bounding box
    └── GPXBoundingBoxUtil.java # GPX bounds computation
```

See also [docs/mapsforge-tile-cache.md](docs/mapsforge-tile-cache.md) for the offline MapsForge rendered-tile caching scheme.

See [docs/gpx-replay.md](docs/gpx-replay.md) for the GPX replay module, written to be copied into other osmdroid-lostrat apps.

Reference code and notes that are **not** compiled or maintained live under [reference/](reference/); see its README before reusing anything from it.

## License

This project is licensed under the Apache License 2.0 - see the [LICENSE](LICENSE) file for details.

## Author

**LostRat** (Ron Ledbury) - [GitHub](https://github.com/LostRat) - <ron.ledbury@gmail.com>

See [CONTRIBUTORS.md](CONTRIBUTORS.md) for additional attribution information.
