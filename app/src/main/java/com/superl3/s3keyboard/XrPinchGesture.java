package com.superl3.s3keyboard;

/** Anchored pinch; only a strict, mapped cardinal crossing commits immediately. */
final class XrPinchGesture {
    static final int MIN_DISTANCE_PERCENT = 60;
    static final int MAX_DISTANCE_PERCENT = 180;
    static final int DEFAULT_DISTANCE_PERCENT = 100;
    private static final float DOMINANCE = 1.18f;
    private static final float PREVIEW_RATIO = 0.36f;
    private static final float RETURN_RATIO = 0.30f;
    private final float threshold;
    private final boolean adaptive;
    private final boolean deadZone;
    private final boolean sticky;
    private float effectiveThreshold;
    private float lastX, lastY, noise;
    private float visualGain = 1f;
    private GestureAction selected = GestureAction.TAP;
    private boolean crossedThreshold;
    private boolean invalid;
    private boolean finished;
    private float progress;

    XrPinchGesture(float threshold) {
        this(threshold, false, false, false);
    }

    XrPinchGesture(float threshold, boolean adaptive, boolean deadZone, boolean sticky) {
        this.threshold = Math.max(1f, threshold);
        this.effectiveThreshold = this.threshold;
        this.adaptive = adaptive;
        this.deadZone = deadZone;
        this.sticky = sticky;
    }

    static float thresholdPx(float keyShortSidePx, float density) {
        return thresholdPx(keyShortSidePx, density, DEFAULT_DISTANCE_PERCENT);
    }

    static float thresholdPx(float keyShortSidePx, float density, int percent) {
        float base = Math.max(16f * density, Math.min(36f * density, keyShortSidePx * 0.32f));
        int safe = Math.max(MIN_DISTANCE_PERCENT, Math.min(MAX_DISTANCE_PERCENT, percent));
        return Math.max(12f * density, base * safe / 100f);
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
    float effectiveThreshold() { return effectiveThreshold; }
    float visualGain() { return visualGain; }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private void adapt(float dx, float dy, float major, float minor) {
        if (!adaptive) return;
        // Excess path length estimates reversals/lateral wandering, not speed.
        // Normalize by key-relative distance rather than event count or density.
        double step = Math.hypot((double) dx - lastX, (double) dy - lastY);
        double outward = Math.max(0d, Math.hypot(dx, dy) - Math.hypot(lastX, lastY));
        double excess = Math.max(0d, step - outward);
        noise = clamp01((float) (noise + (excess - 0.25d * outward) / threshold));
        lastX = dx;
        lastY = dy;
        float confidence = major >= threshold * PREVIEW_RATIO ? 1f - minor / major : 0f;
        float scale = 1f + 0.20f * noise - 0.12f * confidence * (1f - noise);
        effectiveThreshold = threshold * Math.max(0.88f, Math.min(1.20f, scale));
    }

    private static float along(GestureAction direction, float x, float y) {
        if (direction == GestureAction.RIGHT) return x;
        if (direction == GestureAction.LEFT) return -x;
        if (direction == GestureAction.DOWN) return y;
        if (direction == GestureAction.UP) return -y;
        return 0f;
    }

    private static float across(GestureAction direction, float x, float y) {
        return direction == GestureAction.LEFT || direction == GestureAction.RIGHT
                ? Math.abs(y) : Math.abs(x);
    }

    private boolean keepPreview(float dx, float dy, int mappedMask, GestureAction raw) {
        if (!isDirectional(selected) || !supports(mappedMask, selected)) return false;
        float forward = along(selected, dx, dy);
        if (forward < effectiveThreshold * RETURN_RATIO) return false;
        if (raw == selected) return deadZone || sticky;
        // Only an ambiguous direction may retain a previous preview; never an
        // opposite or clearly different axis, and never use this to commit.
        return sticky && raw == null && across(selected, dx, dy) <= forward * DOMINANCE;
    }

    /** Returns a commit once, never a preview action. Null means no output. */
    GestureAction move(float dx, float dy, int mappedMask) {
        if (finished || invalid) return null;
        if (!Float.isFinite(dx) || !Float.isFinite(dy)) {
            invalid = true;
            selected = null;
            progress = 0f;
            visualGain = 0f;
            return null;
        }
        float ax = Math.abs(dx), ay = Math.abs(dy);
        float distance = Math.max(ax, ay);
        adapt(dx, dy, distance, Math.min(ax, ay));
        crossedThreshold |= distance >= effectiveThreshold;
        progress = Math.min(1f, distance / effectiveThreshold);
        // Spatial soft knee only. No time filter, queue, or delayed commit.
        float ramp = clamp01((progress - RETURN_RATIO) / (0.52f - RETURN_RATIO));
        visualGain = deadZone ? ramp * ramp * (3f - 2f * ramp) : 1f;
        if (distance < effectiveThreshold * RETURN_RATIO) {
            selected = crossedThreshold ? null : GestureAction.TAP;
            return null;
        }

        GestureAction direction = null;
        if (ax >= ay * DOMINANCE) direction = dx < 0 ? GestureAction.LEFT : GestureAction.RIGHT;
        else if (ay >= ax * DOMINANCE) direction = dy < 0 ? GestureAction.UP : GestureAction.DOWN;

        if (distance >= effectiveThreshold) {
            // Preview hysteresis must never turn a diagonal into a commit.
            selected = supports(mappedMask, direction) ? direction : null;
            if (selected != null) {
                finished = true;
                return selected;
            }
            return null;
        }
        if (distance >= effectiveThreshold * PREVIEW_RATIO) {
            if (supports(mappedMask, direction)) selected = direction;
            else if (!keepPreview(dx, dy, mappedMask, direction)) selected = null;
        } else if (!keepPreview(dx, dy, mappedMask, direction) && selected != direction) {
            selected = crossedThreshold ? null : GestureAction.TAP;
        }
        return null;
    }

    GestureAction release(float dx, float dy, long heldMs, boolean longPressEnabled, int mappedMask) {
        if (finished) return null;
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
