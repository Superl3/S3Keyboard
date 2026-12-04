package com.superl3.s3keyboard;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class XrMagneticFocusTest {
    private static final class Key implements XrMagneticFocus.Target {
        final float l, t, r, b;
        final boolean eligible;
        Key(float l, float t, float r, float b, boolean eligible) {
            this.l = l; this.t = t; this.r = r; this.b = b; this.eligible = eligible;
        }
        public float focusLeft() { return l; }
        public float focusTop() { return t; }
        public float focusRight() { return r; }
        public float focusBottom() { return b; }
        public boolean focusEligible() { return eligible; }
    }

    private final Key left = new Key(0, 0, 40, 40, true);
    private final Key right = new Key(50, 0, 90, 40, true);
    private final Key command = new Key(100, 0, 140, 40, false);
    private final List<Key> keys = Arrays.asList(left, right, command);

    @Test public void nearestGapWins() {
        assertSame(left, XrMagneticFocus.resolveGap(keys, null, 43, 20, 14, 2));
        assertSame(right, XrMagneticFocus.resolveGap(keys, null, 48, 20, 14, 2));
    }

    @Test public void hoverHysteresisOnlyWithinRadius() {
        assertSame(left, XrMagneticFocus.resolveGap(keys, left, 46, 20, 14, 2));
        assertSame(right, XrMagneticFocus.resolveGap(keys, left, 49, 20, 14, 2));
        assertSame(right, XrMagneticFocus.resolveGap(keys, left, 52, 20, 14, 2));
    }

    @Test public void narrowKeysCapRadiusAndDistantPointsDoNotSnap() {
        assertNull(XrMagneticFocus.resolveGap(keys, null, 20, 52, 32, 2));
        Key narrow = new Key(0, 0, 12, 40, true);
        assertNull(XrMagneticFocus.resolveGap(Arrays.asList(narrow), null, 16, 20, 32, 2));
    }

    @Test public void circularDistanceNotExpandedSquare() {
        assertNull(XrMagneticFocus.resolveGap(Arrays.asList(left), null, 48, 48, 14, 2));
    }

    @Test public void commandsAndInvalidPointsAreNotMagnetized() {
        assertNull(XrMagneticFocus.resolveGap(keys, command, 120, 20, 14, 2));
        assertNull(XrMagneticFocus.resolveGap(keys, null, Float.NaN, 20, 14, 2));
        assertNull(XrMagneticFocus.resolveGap(keys, null, 43, 20, 0, 2));
    }
}
