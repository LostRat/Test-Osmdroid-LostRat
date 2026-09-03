# Teleport Detection Visual Guide

## Normal Route (No Teleports)

```
Segment 1: A ──→ B ──→ C
                      ↓ (continuous, ~10m)
Segment 2:            C ──→ D ──→ E
                                  ↓ (continuous, ~15m)
Segment 3:                        E ──→ F ──→ G

Polyline: A → B → C → D → E → F → G
Distance between segments: < 1000m ✓
Result: No teleports detected
```

## Route with Teleport (Segment Ordering Issue)

```
Segment 1: A ──→ B ──→ C
                      ↓ (TELEPORT! ~2000m)
Segment 2:                              H ──→ I ──→ J
                                                    ↓ (TELEPORT! ~1800m)
Segment 3:            D ──→ E ──→ F
                                  ↓ (continuous, ~15m)
Segment 4:                        F ──→ G

Polyline: A → B → C → H → I → J → D → E → F → G
                  ↑           ↑
                  |           |
            Teleport 1   Teleport 2
            (2000m)      (1800m)

Correct order should be: A → B → C → D → E → F → G → H → I → J
```

## Detection Output

```
TeleportJump{fromIndex=2, toIndex=3, distance=2000.0m, segmentIndex=1}
  └─ Between point C (index 2) and point H (index 3)
  └─ At boundary between Segment 1 and Segment 2

TeleportJump{fromIndex=5, toIndex=6, distance=1800.0m, segmentIndex=2}
  └─ Between point J (index 5) and point D (index 6)
  └─ At boundary between Segment 2 and Segment 3
```

## Real-World Example

### Scenario: Forest Park Trail

**Expected Route**: 
```
Wildwood Trail (north) → Connector Trail → Wildwood Trail (south)
```

**Actual Segments** (with ordering bug):
```
1. Wildwood Trail (north): 45.5500, -122.7500 → 45.5510, -122.7510
2. Wildwood Trail (south): 45.5300, -122.7300 → 45.5310, -122.7310  ← OUT OF ORDER!
3. Connector Trail:        45.5510, -122.7510 → 45.5300, -122.7300
```

**Detected Teleports**:
```
TeleportJump{fromIndex=10, toIndex=11, distance=2347.5m, segmentIndex=1}
  └─ Jump from north Wildwood to south Wildwood (should be connector in between)

TeleportJump{fromIndex=25, toIndex=26, distance=2347.5m, segmentIndex=2}
  └─ Jump back from south Wildwood to connector (reverse of first jump)
```

**Visual on Map**:
```
     North Wildwood
          ↓
          ↓
          ↓
          ⚡ TELEPORT! (2.3km jump)
          ↓
     South Wildwood
          ↓
          ↓
          ↓
          ⚡ TELEPORT! (2.3km jump back)
          ↓
      Connector Trail
```

**Correct Order**:
```
     North Wildwood
          ↓
          ↓
          ↓
      Connector Trail (smooth transition)
          ↓
          ↓
          ↓
     South Wildwood
```

## Code Example with Output

```java
RoutePolylineBuilder builder = new RoutePolylineBuilder();
RoutePolylineBuilder.PolylineWithTeleports result = 
    builder.buildPolylineWithTeleportDetection(segments);

if (result.hasTeleports()) {
    System.out.println("⚠️  Route Quality Issues Detected");
    System.out.println("═══════════════════════════════════");
    System.out.println("Total segments: " + segments.size());
    System.out.println("Total points: " + result.polyline.size());
    System.out.println("Teleports found: " + result.teleports.size());
    System.out.println();
    
    for (int i = 0; i < result.teleports.size(); i++) {
        RoutePolylineBuilder.TeleportJump jump = result.teleports.get(i);
        System.out.printf("Teleport #%d:%n", i + 1);
        System.out.printf("  Location: Point %d → Point %d%n", 
            jump.fromIndex, jump.toIndex);
        System.out.printf("  Distance: %.1f meters%n", jump.distanceMeters);
        System.out.printf("  Segment boundary: %d → %d%n", 
            jump.segmentIndex - 1, jump.segmentIndex);
        System.out.println();
    }
    
    System.out.println("Recommendation: Review segment ordering");
}
```

**Output**:
```
⚠️  Route Quality Issues Detected
═══════════════════════════════════
Total segments: 8
Total points: 247
Teleports found: 2

Teleport #1:
  Location: Point 42 → Point 43
  Distance: 2347.5 meters
  Segment boundary: 2 → 3

Teleport #2:
  Location: Point 89 → Point 90
  Distance: 1823.2 meters
  Segment boundary: 5 → 6

Recommendation: Review segment ordering
```

## Threshold Selection Guide

### Urban Walking (Default: 1000m)
```
Typical segment length: 50-200m
Typical intersection spacing: 100-300m
Threshold: 1000m ✓
Rationale: 5-10x typical spacing catches ordering issues
```

### Trail Hiking (Recommended: 1000m)
```
Typical segment length: 100-500m
Typical intersection spacing: 200-800m
Threshold: 1000m ✓
Rationale: 2-5x typical spacing catches ordering issues
```

### Rural Roads (Consider: 2000m)
```
Typical segment length: 500-2000m
Typical intersection spacing: 1000-3000m
Threshold: 2000m
Rationale: Long straight segments need higher threshold
```

### Dense Urban (Consider: 500m)
```
Typical segment length: 20-100m
Typical intersection spacing: 50-150m
Threshold: 500m
Rationale: Short segments need lower threshold
```

## Interpreting Results

### ✅ No Teleports
```
result.hasTeleports() == false
```
- Segments are properly ordered
- Route forms continuous path
- Safe to display and use for navigation

### ⚠️ Few Teleports (1-2)
```
result.teleports.size() <= 2
```
- Minor ordering issues
- May be acceptable for display
- Consider manual review
- Log for future algorithm improvement

### ❌ Many Teleports (3+)
```
result.teleports.size() >= 3
```
- Significant ordering problems
- Route likely unusable for navigation
- Requires manual correction or algorithm adjustment
- Do not use for mock GPS replay

## Integration with UI

### Map Display
```java
// Draw polyline with teleport markers
for (RoutePolylineBuilder.TeleportJump jump : result.teleports) {
    GeoPoint from = result.polyline.get(jump.fromIndex);
    GeoPoint to = result.polyline.get(jump.toIndex);
    
    // Draw warning icon at teleport location
    drawWarningMarker(from, "Teleport: " + (int)jump.distanceMeters + "m");
    
    // Draw dashed line to show the jump
    drawDashedLine(from, to, Color.RED);
}
```

### User Warning
```java
if (result.hasTeleports()) {
    showDialog(
        "Route Quality Warning",
        "This route has " + result.teleports.size() + 
        " discontinuities. The route may not be accurate for navigation.",
        "View Details", "Dismiss"
    );
}
```
