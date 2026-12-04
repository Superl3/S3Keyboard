package com.superl3.s3keyboard;

/** Pure, display-only geometry. Never used for hit testing or gesture classification. */
final class XrFloatingKeyGeometry {
    private XrFloatingKeyGeometry() {}

    static final float BACKGROUND_SCALE = 0.96f;
    static final int BACKGROUND_ALPHA = 128;
    static final float KEY_SCALE = 1.22f;
    static final float MARGIN_DP = 6f;

    // Keep the foreground motion on the classified axis, never the raw diagonal.
    static float axisX(GestureAction action, float dx) {
        if (!Float.isFinite(dx)) return 0f;
        if (action == GestureAction.LEFT) return Math.min(0f, dx);
        if (action == GestureAction.RIGHT) return Math.max(0f, dx);
        return 0f;
    }

    static float axisY(GestureAction action, float dy) {
        if (!Float.isFinite(dy)) return 0f;
        if (action == GestureAction.UP) return Math.min(0f, dy);
        if (action == GestureAction.DOWN) return Math.max(0f, dy);
        return 0f;
    }

    static float size(float original, float available, float density, float maxDp) {
        float margin = MARGIN_DP * density;
        float desired = Math.max(64f * density, Math.min(original * KEY_SCALE, maxDp * density));
        return Math.max(0f, Math.min(desired, available - 2f * margin));
    }

    static float center(float anchor, float delta, float size, float available, float density) {
        if (!Float.isFinite(delta)) delta = 0f;
        float edge = size / 2f + MARGIN_DP * density;
        if (2f * edge >= available) return available / 2f;
        return Math.max(edge, Math.min(available - edge, anchor + delta));
    }
}
