# Route Selection Feature Plan

## Overview

Add three-state visual selection for walkable OSM highway lines (path, footway, track, etc.) to enable interactive route building.

## Visual States

| State | Visual Appearance | Trigger |
|-------|-------------------|---------|
| DEFAULT | Single green line (current) | Initial state, or deselected |
| SELECTED | Yellow line | Long-press on line |
| IN_ROUTE | Green line with black border (dual polylines) | User confirms inclusion |

## Architecture

```mermaid
classDiagram
    class TappablePolyline {
        -SelectionState state
        -Polyline borderPolyline
        +setSelectionState(state)
        +updateVisuals()
        +onLongPress()
    }
    
    class RouteSelectionManager {
        -TappablePolyline selectedLine
        -Set~TappablePolyline~ routeLines
        +selectLine(polyline)
        +deselectAll()
        +includeSelected()
        +excludeSelected()
        +getRouteLines()
    }
    
    class GpxMapActivity {
        -RouteSelectionManager selectionManager
        +onLineLongPressed(polyline)
        +onIncludeClicked()
        +onExcludeClicked()
        +onDeselectClicked()
    }
    
    GpxMapActivity --> RouteSelectionManager
    RouteSelectionManager --> TappablePolyline
```

## Component Details

### 1. SelectionState Enum

```java
public enum SelectionState {
    DEFAULT,      // Normal green line
    SELECTED,     // Yellow candidate line
    IN_ROUTE      // Green with black border
}
```

### 2. TappablePolyline Enhancements

- Add `SelectionState state` field
- Add `Polyline borderPolyline` for IN_ROUTE border rendering
- Add `setSelectionState(SelectionState)` method
- Add `updateVisuals()` to change color/visibility based on state
- Implement `onLongPress()` callback interface

**Visual Rendering:**
- DEFAULT: Green line (0xFF4CAF50), no border
- SELECTED: Yellow line (0xFFFFEB3B or 0xFFFFC107), no border  
- IN_ROUTE: Black border polyline (thicker) + green line polyline (thinner on top)

### 3. RouteSelectionManager

New class to manage selection state:

```java
public class RouteSelectionManager {
    private TappablePolyline selectedLine = null;
    private final Set<TappablePolyline> routeLines = new HashSet<>();
    private final MapView mapView;
    
    // Selection management
    void selectLine(TappablePolyline polyline);
    void deselectAll();
    TappablePolyline getSelectedLine();
    
    // Route management  
    void includeSelected();
    void excludeSelected();
    Set<TappablePolyline> getRouteLines();
    boolean isInRoute(TappablePolyline polyline);
}
```

### 4. UI Controls

Add FAB buttons to `activity_gpx_map.xml`:

| FAB | Icon | Action |
|-----|------|--------|
| Include | checkmark | Add selected line to route |
| Exclude | X or minus | Remove selected line from route |
| Deselect | back arrow | Clear selection |

**Visibility Logic:**
- Include FAB: Visible only when a line is SELECTED (yellow)
- Exclude FAB: Visible only when a line is IN_ROUTE
- Deselect FAB: Visible when any line is selected

### 5. Long-Press Detection

Options for implementing long-press on polylines:

**Option A: Custom gesture detector in TappablePolyline**
- Override `onTouchEvent` or use `GestureDetector`
- Track touch-down time and position
- Trigger long-press callback after ~500ms

**Option B: Use osmdroid Polyline onClickDefault + timer**
- Start timer on first click
- If second click within short window, treat as long-press

**Recommended: Option A** - More intuitive UX

## Implementation Flow

```mermaid
sequenceDiagram
    participant User
    participant TappablePolyline
    participant RouteSelectionManager
    participant GpxMapActivity
    
    User->>TappablePolyline: Long press
    TappablePolyline->>GpxMapActivity: onLineLongPressed callback
    GpxMapActivity->>RouteSelectionManager: selectLine(polyline)
    RouteSelectionManager->>TappablePolyline: setSelectionState(SELECTED)
    TappablePolyline->>TappablePolyline: updateVisuals() - yellow
    
    User->>GpxMapActivity: Tap Include FAB
    GpxMapActivity->>RouteSelectionManager: includeSelected()
    RouteSelectionManager->>TappablePolyline: setSelectionState(IN_ROUTE)
    TappablePolyline->>TappablePolyline: updateVisuals() - green with border
    RouteSelectionManager->>RouteSelectionManager: routeLines.add(polyline)
```

## File Changes

| File | Changes |
|------|---------|
| `TappablePolyline.java` | Add state enum, border polyline, visual updates, long-press |
| `RouteOverlayManager.java` | Integration with selection manager |
| `RouteSelectionManager.java` | **NEW** - Selection state management |
| `GpxMapActivity.java` | Wire up selection callbacks, FAB handlers |
| `activity_gpx_map.xml` | Add Include/Exclude/Deselect FABs |
| `colors.xml` | Add selection colors (yellow, border black) |

## Color Constants

```xml
<!-- Route selection colors -->
<color name="route_default_green">#FF4CAF50</color>
<color name="route_selected_yellow">#FFFFC107</color>
<color name="route_border_black">#FF000000</color>
```

## Edge Cases

1. **Clicking a different line while one is selected**: Deselect previous, select new
2. **Clicking IN_ROUTE line**: Should allow exclusion (change state back to SELECTED first)
3. **Non-walkable lines (red)**: Should not be selectable for route
4. **Visibility toggle**: Selection state preserved when routes hidden/shown

## Next Steps

1. Switch to Code mode to implement
2. Create SelectionState enum
3. Enhance TappablePolyline with state management
4. Create RouteSelectionManager
5. Add FAB buttons and wire up in GpxMapActivity
6. Test all three states visually
