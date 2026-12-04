package com.superl3.s3keyboard;

/**
 * Screen-space pinch/drag classifier. One anchored key; no output until release.
 * Threshold is relative to the key size, not to the headset's physical geometry.
 */
final class XrPinchGesture {
    private static final float DOMINANCE = 1.18f;
    private static final float RETURN_RATIO = 0.65f;
    private final float threshold;
    private GestureAction selected = GestureAction.TAP;
    private boolean moved;

    XrPinchGesture(float threshold) {
        this.threshold = Math.max(1f, threshold);
    }

    static float thresholdPx(float keyShortSidePx, float density) {
        return Math.max(12f * density, Math.min(28f * density, keyShortSidePx * 0.24f));
    }

    /** null denotes an ambiguous diagonal, deliberately not a tap. */
    GestureAction update(float dx, float dy) {
        if (!Float.isFinite(dx) || !Float.isFinite(dy)) {
            moved = true;
            selected = null;
            return null;
        }
        float ax = Math.abs(dx);
        float ay = Math.abs(dy);
        float distance = Math.max(ax, ay);
        if (distance < threshold * RETURN_RATIO) {
            selected = GestureAction.TAP;
        } else if (distance >= threshold) {
            moved = true;
            if (ax >= ay * DOMINANCE) {
                selected = dx < 0 ? GestureAction.LEFT : GestureAction.RIGHT;
            } else if (ay >= ax * DOMINANCE) {
                selected = dy < 0 ? GestureAction.UP : GestureAction.DOWN;
            } else {
                selected = null;
            }
        }
        return selected;
    }

    GestureAction release(float dx, float dy, long heldMs, boolean supportsLongPress) {
        GestureAction action = update(dx, dy);
        if (action == GestureAction.TAP && !moved && supportsLongPress && heldMs >= 650L) {
            return GestureAction.LONG_PRESS;
        }
        return action;
    }
}
