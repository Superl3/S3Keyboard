package com.superl3.s3keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class XrPinchGestureTest {
    private static final int ALL = XrPinchGesture.bit(GestureAction.TAP)
            | XrPinchGesture.bit(GestureAction.UP) | XrPinchGesture.bit(GestureAction.DOWN)
            | XrPinchGesture.bit(GestureAction.LEFT) | XrPinchGesture.bit(GestureAction.RIGHT)
            | XrPinchGesture.bit(GestureAction.LONG_PRESS);

    @Test public void tapWaitsForReleaseAndJitterDoesNotCommit() {
        XrPinchGesture g = new XrPinchGesture(20);
        assertNull(g.move(4, -3, ALL));
        assertEquals(GestureAction.TAP, g.selection());
        assertEquals(GestureAction.TAP, g.release(4, 3, 100, false, ALL));
        assertNull(g.release(0, 0, 100, false, ALL));
    }

    @Test public void directionalThresholdCommitsBeforeReleaseExactlyOnce() {
        for (GestureAction action : new GestureAction[] {
                GestureAction.UP, GestureAction.DOWN, GestureAction.LEFT, GestureAction.RIGHT}) {
            int dx = action == GestureAction.LEFT ? -20 : action == GestureAction.RIGHT ? 20 : 0;
            int dy = action == GestureAction.UP ? -20 : action == GestureAction.DOWN ? 20 : 0;
            XrPinchGesture g = new XrPinchGesture(20);
            assertNull(g.move(dx * 0.95f, dy * 0.95f, ALL));
            assertEquals(action, g.selection());
            assertEquals(action, g.move(dx, dy, ALL));
            assertNull(g.move(-dx * 2, -dy * 2, ALL));
            assertNull(g.release(0, 0, 100, false, ALL));
        }
    }

    @Test public void previewCanChangeDirectionBeforeCrossing() {
        XrPinchGesture g = new XrPinchGesture(20);
        assertNull(g.move(10, 1, ALL));
        assertEquals(GestureAction.RIGHT, g.selection());
        assertEquals(0.5f, g.progress(), 0.001f);
        assertNull(g.move(1, -11, ALL));
        assertEquals(GestureAction.UP, g.selection());
        assertNull(g.move(0, 0, ALL));
        assertEquals(GestureAction.TAP, g.selection());
        assertEquals(GestureAction.DOWN, g.move(1, 21, ALL));
    }

    @Test public void releaseOnlyDisplacementStillCommitsDirection() {
        assertEquals(GestureAction.UP, new XrPinchGesture(20).release(1, -25, 100, false, ALL));
        assertEquals(GestureAction.RIGHT, new XrPinchGesture(20).release(25, 3, 100, false, ALL));
    }

    @Test public void diagonalThresholdDoesNotAccidentallyBecomeCenter() {
        XrPinchGesture g = new XrPinchGesture(20);
        assertNull(g.move(25, 24, ALL));
        assertNull(g.selection());
        assertNull(g.move(0, 0, ALL));
        assertNull(g.selection());
        assertNull(g.release(0, 0, 100, false, ALL));
    }

    @Test public void ambiguousDirectionCanRecoverBeforeCommit() {
        XrPinchGesture g = new XrPinchGesture(20);
        assertNull(g.move(25, 24, ALL));
        assertEquals(GestureAction.RIGHT, g.move(27, 2, ALL));
        assertNull(g.release(0, 0, 100, false, ALL));
    }

    @Test public void unmappedSlideDoesNotCommitOrFallBackToTap() {
        int mask = XrPinchGesture.bit(GestureAction.TAP) | XrPinchGesture.bit(GestureAction.UP);
        XrPinchGesture g = new XrPinchGesture(20);
        assertNull(g.move(26, 1, mask));
        assertNull(g.selection());
        assertNull(g.release(0, 0, 100, false, mask));
        XrPinchGesture recovered = new XrPinchGesture(20);
        assertNull(recovered.move(26, 0, mask));
        assertEquals(GestureAction.UP, recovered.move(0, -26, mask));
    }

    @Test public void invalidCoordinatesCancelEntirePinch() {
        XrPinchGesture g = new XrPinchGesture(20);
        assertNull(g.move(Float.NaN, 0, ALL));
        assertNull(g.move(30, 0, ALL));
        assertNull(g.release(0, 0, 100, false, ALL));
    }

    @Test public void centerReleaseIsDefaultEvenAfterLongHold() {
        assertEquals(GestureAction.TAP, new XrPinchGesture(20).release(1, 2, 900, false, ALL));
        assertEquals(GestureAction.LONG_PRESS, new XrPinchGesture(20).release(1, 2, 650, true, ALL));
        assertEquals(GestureAction.TAP, new XrPinchGesture(20).release(1, 2, 649, true, ALL));
        assertEquals(GestureAction.TAP, new XrPinchGesture(20).release(10, 1, 900, true, ALL));
    }

    @Test public void distanceScalesWithKeySizeAndPreference() {
        assertEquals(24f, XrPinchGesture.thresholdPx(100f, 1f), 0.001f);
        assertEquals(24f, XrPinchGesture.thresholdPx(40f, 2f), 0.001f);
        assertEquals(56f, XrPinchGesture.thresholdPx(1000f, 2f), 0.001f);
        assertEquals(14.4f, XrPinchGesture.thresholdPx(100f, 1f, 60), 0.001f);
        assertEquals(36f, XrPinchGesture.thresholdPx(100f, 1f, 150), 0.001f);
        assertEquals(8f, XrPinchGesture.thresholdPx(10f, 1f, 0), 0.001f);
    }
}
