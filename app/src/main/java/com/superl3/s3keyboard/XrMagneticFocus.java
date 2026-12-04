package com.superl3.s3keyboard;

import java.util.List;

/** Gap-only focus assist. The caller must resolve direct visual hits first. */
final class XrMagneticFocus {
    static final int MIN_RADIUS_DP = 6;
    static final int MAX_RADIUS_DP = 32;
    static final int DEFAULT_RADIUS_DP = 14;

    interface Target {
        float focusLeft();
        float focusTop();
        float focusRight();
        float focusBottom();
        boolean focusEligible();
    }

    private XrMagneticFocus() {}

    private static float distanceSquared(Target t, float x, float y) {
        float dx = Math.max(0f, Math.max(t.focusLeft() - x, x - t.focusRight()));
        float dy = Math.max(0f, Math.max(t.focusTop() - y, y - t.focusBottom()));
        return dx * dx + dy * dy;
    }

    private static float centerDistanceSquared(Target t, float x, float y) {
        float dx = x - (t.focusLeft() + t.focusRight()) * 0.5f;
        float dy = y - (t.focusTop() + t.focusBottom()) * 0.5f;
        return dx * dx + dy * dy;
    }

    private static float radius(Target t, float requested) {
        return Math.min(requested, 0.25f * Math.min(t.focusRight() - t.focusLeft(),
                t.focusBottom() - t.focusTop()));
    }

    private static boolean inRadius(Target t, float d2, float requested) {
        float r = radius(t, requested);
        return r > 0f && d2 <= r * r;
    }

    static <T extends Target> T resolveGap(List<T> targets, T previous, float x, float y,
            float requestedPx, float hysteresisPx) {
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(requestedPx)
                || requestedPx <= 0f) return null;
        T best = null;
        float bestDistance = Float.POSITIVE_INFINITY, bestCenter = Float.POSITIVE_INFINITY;
        float previousDistance = Float.POSITIVE_INFINITY;
        for (T t : targets) {
            if (!t.focusEligible()) continue;
            float d = distanceSquared(t, x, y);
            if (!inRadius(t, d, requestedPx)) continue;
            float center = centerDistanceSquared(t, x, y);
            if (t == previous) previousDistance = d;
            if (d < bestDistance || (d == bestDistance && center < bestCenter)) {
                best = t;
                bestDistance = d;
                bestCenter = center;
            }
        }
        if (best != null && Float.isFinite(previousDistance)
                && Math.sqrt(previousDistance) <= Math.sqrt(bestDistance) + Math.max(0f, hysteresisPx)) {
            return previous;
        }
        return best;
    }
}
