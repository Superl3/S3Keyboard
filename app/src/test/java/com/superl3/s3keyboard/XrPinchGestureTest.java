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
        assertEquals(32f, XrPinchGesture.thresholdPx(100f, 1f), 0.001f);
        assertEquals(32f, XrPinchGesture.thresholdPx(40f, 2f), 0.001f);
        assertEquals(72f, XrPinchGesture.thresholdPx(1000f, 2f), 0.001f);
        assertEquals(19.2f, XrPinchGesture.thresholdPx(100f, 1f, 60), 0.001f);
        assertEquals(48f, XrPinchGesture.thresholdPx(100f, 1f, 150), 0.001f);
        assertEquals(12f, XrPinchGesture.thresholdPx(10f, 1f, 0), 0.001f);
    }

    @Test public void largerDefaultDistancePreservesCenterAndPreview() {
        XrPinchGesture g = new XrPinchGesture(XrPinchGesture.thresholdPx(100f, 1f), true, true, true);
        assertNull(g.move(8, 1, ALL));
        assertEquals(GestureAction.TAP, g.selection());
        assertEquals(GestureAction.TAP, g.release(8, 1, 100, false, ALL));
        XrPinchGesture direction = new XrPinchGesture(32, true, true, true);
        assertNull(direction.move(12, 0, ALL));
        assertEquals(GestureAction.RIGHT, direction.selection());
        assertNull(direction.move(23, 0, ALL));
        assertEquals(GestureAction.RIGHT, direction.move(29, 0, ALL));
        assertNull(direction.release(0, 0, 100, false, ALL));
    }

    @Test public void adaptiveClearAxisCommitsEarlyWithoutSpeedPenalty() {
        XrPinchGesture g = new XrPinchGesture(20, true, true, true);
        assertNull(g.move(8, 0, ALL));
        assertEquals(17.6f, g.effectiveThreshold(), 0.001f);
        assertEquals(GestureAction.RIGHT, g.move(18, 0, ALL));
        assertNull(g.release(0, 0, 100, false, ALL));
        assertEquals(GestureAction.RIGHT,
                new XrPinchGesture(20, true, true, true).move(18, 0, ALL));
    }

    @Test public void adaptiveBacktrackingRaisesThresholdAndRecovers() {
        XrPinchGesture g = new XrPinchGesture(20, true, true, true);
        for (int i = 0; i < 5; i++) {
            assertNull(g.move(5, 0, ALL));
            assertNull(g.move(-5, 0, ALL));
        }
        assertNull(g.move(20, 0, ALL));
        assertTrue(g.effectiveThreshold() > 20f);
        assertTrue(g.effectiveThreshold() <= 24.001f);
        assertEquals(GestureAction.RIGHT, g.move(25, 0, ALL));
        assertNull(g.release(0, 0, 100, false, ALL));
    }

    @Test public void stationarySamplesDoNotChangeAdaptiveDistance() {
        XrPinchGesture g = new XrPinchGesture(20, true, true, true);
        assertNull(g.move(12, 1, ALL));
        float threshold = g.effectiveThreshold();
        for (int i = 0; i < 30; i++) assertNull(g.move(12, 1, ALL));
        assertEquals(threshold, g.effectiveThreshold(), 0.001f);
    }

    @Test public void deadZoneHasSpatialRampAndKeepsCenterTap() {
        XrPinchGesture g = new XrPinchGesture(20, false, true, false);
        assertNull(g.move(4, 1, ALL));
        assertEquals(0f, g.visualGain(), 0.001f);
        assertEquals(GestureAction.TAP, g.selection());
        assertNull(g.move(8, 0, ALL));
        assertEquals(GestureAction.RIGHT, g.selection());
        assertTrue(g.visualGain() > 0f && g.visualGain() < 1f);
        assertNull(g.move(7, 0, ALL));
        assertEquals(GestureAction.RIGHT, g.selection());
        assertNull(g.move(4, 0, ALL));
        assertEquals(GestureAction.TAP, g.selection());
        assertEquals(GestureAction.TAP, g.release(4, 0, 100, false, ALL));
    }

    @Test public void stickyPreviewNeverCommitsAmbiguousCrossing() {
        XrPinchGesture g = new XrPinchGesture(20, false, true, true);
        assertNull(g.move(12, 1, ALL));
        assertNull(g.move(12, 12, ALL));
        assertEquals(GestureAction.RIGHT, g.selection());
        assertNull(g.move(22, 22, ALL));
        assertNull(g.selection());
        assertNull(g.release(0, 0, 100, false, ALL));
    }

    @Test public void stickyPreviewAllowsClearDirectionChange() {
        XrPinchGesture g = new XrPinchGesture(20, false, true, true);
        assertNull(g.move(12, 1, ALL));
        assertNull(g.move(1, -13, ALL));
        assertEquals(GestureAction.UP, g.selection());
        assertEquals(GestureAction.UP, g.move(1, -21, ALL));
    }

    @Test public void stickyDoesNotOverrideUnmappedOrOppositeDirection() {
        int mask = XrPinchGesture.bit(GestureAction.TAP) | XrPinchGesture.bit(GestureAction.RIGHT);
        XrPinchGesture g = new XrPinchGesture(20, false, true, true);
        assertNull(g.move(12, 1, mask));
        assertNull(g.move(-13, 0, mask));
        assertNull(g.selection());
        assertNull(g.move(-23, 0, mask));
        assertNull(g.release(0, 0, 100, false, mask));
    }

    @Test public void disabledOptionsPreserveFixedThreshold() {
        XrPinchGesture g = new XrPinchGesture(20, false, false, false);
        assertNull(g.move(19, 0, ALL));
        assertEquals(20f, g.effectiveThreshold(), 0.001f);
        assertEquals(1f, g.visualGain(), 0.001f);
        assertEquals(GestureAction.RIGHT, g.move(20, 0, ALL));
    }
}
