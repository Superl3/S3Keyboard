package com.superl3.s3keyboard;

/** Geometry in IME-window coordinates, independent of key gesture classification. */
final class XrPanelGeometry {
    static final int MIN_WIDTH_PERCENT = 25;
    static final int MAX_WIDTH_PERCENT = 100;
    static final int DEFAULT_WIDTH_PERCENT = 72;
    static final int MIN_HEIGHT_DP = 180;
    static final int MAX_HEIGHT_DP = 430;
    static final int DEFAULT_HEIGHT_DP = 300;
    static final int DEFAULT_X = 500;
    static final int DEFAULT_Y = 1000;
    static final int GRIP_HEIGHT_DP = 32;

    private XrPanelGeometry() {}

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    static int widthPx(int percent, int viewport, float density) {
        if (viewport <= 0) return 0;
        int min = Math.min(viewport, Math.round(220 * density));
        return clamp(Math.round(viewport * clamp(percent, MIN_WIDTH_PERCENT, MAX_WIDTH_PERCENT) / 100f),
                min, viewport);
    }

    static int heightPx(int dp, int viewport, int grip, float density) {
        int available = Math.max(0, viewport - grip);
        int min = Math.min(available, Math.round(MIN_HEIGHT_DP * density));
        return clamp(Math.round(clamp(dp, MIN_HEIGHT_DP, MAX_HEIGHT_DP) * density), min, available);
    }

    static int offset(int fraction, int viewport, int panel) {
        return Math.round(Math.max(0, viewport - panel) * clamp(fraction, 0, 1000) / 1000f);
    }

    static int fraction(int offset, int viewport, int panel, int fallback) {
        int travel = viewport - panel;
        if (travel <= 0) return clamp(fallback, 0, 1000);
        return clamp(Math.round(offset * 1000f / travel), 0, 1000);
    }

    static int percentForWidth(int px, int viewport) {
        if (viewport <= 0) return DEFAULT_WIDTH_PERCENT;
        return clamp(Math.round(px * 100f / viewport), MIN_WIDTH_PERCENT, MAX_WIDTH_PERCENT);
    }

    static int dpForHeight(int px, float density) {
        if (density <= 0f) return DEFAULT_HEIGHT_DP;
        return clamp(Math.round(px / density), MIN_HEIGHT_DP, MAX_HEIGHT_DP);
    }
}
