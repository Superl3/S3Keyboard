package com.superl3.s3keyboard;

/**
 * Single anchored XR pinch. Preview before the threshold; commit exactly once,
 * immediately on a valid directional crossing or on a stationary release.
 */
final class XrPinchGesture {
    static final int MIN_DISTANCE_PERCENT = 60;
    static final int MAX_DISTANCE_PERCENT = 150;
    static final int DEFAULT_DISTANCE_PERCENT = 100;
    private static final float DOMINANCE = 1.18f;
    private static final float PREVIEW_RATIO = 0.40f;
    private static final float RETURN_RATIO = 0.28f;
    private final float threshold;
    private GestureAction selected = GestureAction.TAP;
    private boolean crossedThreshold;
    private boolean invalid;
    private boolean finished;
    private float progress;

    XrPinchGesture(float threshold) {
        this.threshold = Math.max(1f, threshold);
    }

    static float thresholdPx(float keyShortSidePx, float density) {
        return thresholdPx(keyShortSidePx, density, DEFAULT_DISTANCE_PERCENT);
    }

    static float thresholdPx(float keyShortSidePx, float density, int percent) {
        float base = Math.max(12f * density, Math.min(28f * density, keyShortSidePx * 0.24f));
        int safe = Math.max(MIN_DISTANCE_PERCENT, Math.min(MAX_DISTANCE_PERCENT, percent));
        return Math.max(8f * density, base * safe / 100f);
    }

    static int bit(GestureAction action) {
        return action == null ? 0 : 1 << action.ordinal();
    }

    static boolean isDirectional(GestureAction action) {
        return action == GestureAction.UP || action == GestureAction.DOWN
                || action == GestureAction.LEFT || action == GestureAction.RIGHT;
    }

    static boolean supports(int mask, GestureAction action) {
        return (mask & bit(action)) != 0;
    }

    GestureAction selection() { return selected; }
    float progress() { return progress; }

    /** Returns a commit once, never a preview action. Null means no output. */
    GestureAction move(float dx, float dy, int mappedMask) {
        if (finished || invalid) return null;
        if (!Float.isFinite(dx) || !Float.isFinite(dy)) {
            invalid = true;
            selected = null;
            progress = 0f;
            return null;
        }
        float ax = Math.abs(dx);
        float ay = Math.abs(dy);
        float distance = Math.max(ax, ay);
        crossedThreshold |= distance >= threshold;
        progress = Math.min(1f, distance / threshold);
        if (distance < threshold * RETURN_RATIO) {
            selected = crossedThreshold ? null : GestureAction.TAP;
            return null;
        }
        GestureAction direction = null;
        if (ax >= ay * DOMINANCE) direction = dx < 0 ? GestureAction.LEFT : GestureAction.RIGHT;
        else if (ay >= ax * DOMINANCE) direction = dy < 0 ? GestureAction.UP : GestureAction.DOWN;
        if (distance >= threshold * PREVIEW_RATIO) {
            selected = supports(mappedMask, direction) ? direction : null;
        } else if (selected != direction) {
            selected = crossedThreshold ? null : GestureAction.TAP;
        }
        if (distance >= threshold && supports(mappedMask, direction)) {
            finished = true;
            return direction;
        }
        return null;
    }

    GestureAction release(float dx, float dy, long heldMs, boolean longPressEnabled, int mappedMask) {
        if (finished) return null;
        // Some input sources deliver final displacement only in ACTION_UP.
        GestureAction direction = move(dx, dy, mappedMask);
        if (direction != null) return direction;
        finished = true;
        if (invalid || crossedThreshold) return null;
        if (longPressEnabled && heldMs >= 650L && progress < RETURN_RATIO
                && supports(mappedMask, GestureAction.LONG_PRESS)) {
            return GestureAction.LONG_PRESS;
        }
        return supports(mappedMask, GestureAction.TAP) ? GestureAction.TAP : null;
    }
}
