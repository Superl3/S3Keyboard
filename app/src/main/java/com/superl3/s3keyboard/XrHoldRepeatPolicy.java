package com.superl3.s3keyboard;

/** Per-pinch repeat ownership, separate from the ordinary one-shot direction classifier. */
final class XrHoldRepeatPolicy {
    static final int START_MS = 420;
    static final int DELETE_INTERVAL_MS = 100;
    static final int SPACE_INTERVAL_MS = 140;
    private final float slop;
    private boolean armed = true;
    private int count;

    XrHoldRepeatPolicy(float slop) {
        this.slop = Math.max(1f, slop);
    }

    static String repeatValue(GestureKey key) {
        if (key == null) return null;
        if (KeyboardCommands.CMD_DELETE.equals(key.tap)) return key.tap;
        // The Dingul dot/vowel key may also tap SPACE, but its hold can be ENTER.
        // Only the dedicated spacebar (or a plain space-only control) repeats.
        if (KeyboardCommands.CMD_SPACE.equals(key.tap)
                && (key.icon == KeyIcon.SPACE || (key.upSlide == null && key.downSlide == null
                        && key.leftSlide == null && key.rightSlide == null && key.longPress == null))) {
            return key.tap;
        }
        return null;
    }

    static int intervalMs(String value) {
        return KeyboardCommands.CMD_SPACE.equals(value) ? SPACE_INTERVAL_MS : DELETE_INTERVAL_MS;
    }

    boolean observe(float dx, float dy) {
        if (!Float.isFinite(dx) || !Float.isFinite(dy)
                || Math.max(Math.abs(dx), Math.abs(dy)) > slop) armed = false;
        return armed;
    }

    boolean isArmed() { return armed; }
    boolean hasFired() { return count > 0; }
    int count() { return count; }

    boolean tick() {
        if (!armed) return false;
        if (count < Integer.MAX_VALUE) count++;
        return true;
    }
}
