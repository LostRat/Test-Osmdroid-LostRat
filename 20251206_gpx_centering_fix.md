# GPX Centering Fix - setCenter vs animateTo

## Problem
The GPX track centering was not working when using `mapController.animateTo(center)`, even though the same approach worked for centering on the user's current location.

## Root Cause
The `animateTo()` method appears to have issues in certain contexts or with certain coordinate sources. The working `centerMap()` method uses `mapController.setCenter()` in its fallback cases.

## Solution
Changed from:
```java
mapController.animateTo(center);
locationOverlay.disableFollowLocation();
```

To:
```java
mapController.setCenter(center);
locationOverlay.disableFollowLocation();
mapView.invalidate();
```

## Key Differences
1. **`setCenter()`** instead of `animateTo()` - immediate positioning without animation
2. **`mapView.invalidate()`** - forces map redraw to ensure the change is visible

## Result
GPX centering now works reliably. The map immediately centers on the calculated GPX track center point.

## Files Modified
- [MainActivity.java](file:///f:/ANDROIDPROJECT/TestOsmdroidLostRat/app/src/main/java/com/pdxzone/test_osmdroid_lostrat/MainActivity.java) - `toggleGpxTrack()` method at line ~220
