/*
 * Copyright (c) 2024-2025 LostRat (Ron Ledbury) <ron.ledbury@gmail.com>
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
