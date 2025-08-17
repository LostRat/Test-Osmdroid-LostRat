package com.pdxzone.test_osmdroid_lostrat;

import android.content.Context;
import android.util.TypedValue;

public class DisplayScalingUtils {

    /**
     * Calculates a scaling factor based on screen density for consistent
     * visual appearance across different DPI screens
     *
     * @param context Android context to access display metrics
     * @param baseScaleFactor Base scaling factor (typically 0.5-1.0)
     * @param referenceDp Reference DP value for calibration (default: 16.0f)
     * @param calibrationConstant Calibration constant (default: 34.0f)
     * @return Adjusted scale factor for drawing operations
     */
    public static float getDisplayAdjustedScaleFactor(Context context,
                                                      float baseScaleFactor,
                                                      float referenceDp,
                                                      float calibrationConstant) {

        // Get density-adjusted threshold using Android's standard approach
        float densityThreshold = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                referenceDp + 0.5f,
                context.getResources().getDisplayMetrics()
        );

        // Calculate inverse density scaling
        float densityAdjustment = calibrationConstant / densityThreshold;

        return baseScaleFactor * densityAdjustment;
    }

    /**
     * Convenience method with default parameters optimized for mapping UI
     */
    public static float getMapUIScaleFactor(Context context) {
        return getDisplayAdjustedScaleFactor(context, 0.6f, 16.0f, 34.0f);
    }

    /**
     * Get scale factor specifically for text rendering
     */
    public static float getTextScaleFactor(Context context, float baseTextScale) {
        return getDisplayAdjustedScaleFactor(context, baseTextScale, 16.0f, 34.0f);
    }

    /**
     * Get scale factor for line widths (scale bars, grid lines, etc.)
     */
    public static float getLineScaleFactor(Context context, float baseLineScale) {
        return getDisplayAdjustedScaleFactor(context, baseLineScale, 16.0f, 34.0f);
    }
}
