package com.superl3.s3keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class XrPinchGestureTest {
    @Test public void tapAndJitter() {
        XrPinchGesture g = new XrPinchGesture(20);
        assertEquals(GestureAction.TAP, g.update(4, -6));
        assertEquals(GestureAction.TAP, g.release(7, 5, 100, true));
    }

    @Test public void directionsAndReleaseWithoutMove() {
        assertEquals(GestureAction.UP, new XrPinchGesture(20).release(1, -25, 100, false));
        assertEquals(GestureAction.DOWN, new XrPinchGesture(20).release(-3, 25, 100, false));
        assertEquals(GestureAction.LEFT, new XrPinchGesture(20).release(-25, 3, 100, false));
        assertEquals(GestureAction.RIGHT, new XrPinchGesture(20).release(25, 3, 100, false));
    }

    @Test public void canCorrectDirectionOrReturnToCenter() {
        XrPinchGesture g = new XrPinchGesture(20);
        assertEquals(GestureAction.RIGHT, g.update(25, 2));
        assertEquals(GestureAction.RIGHT, g.update(17, 2));
        assertEquals(GestureAction.UP, g.update(1, -26));
        assertEquals(GestureAction.TAP, g.release(2, 1, 800, true));
    }

    @Test public void diagonalAndInvalidCoordinatesDoNotBecomeTap() {
        XrPinchGesture g = new XrPinchGesture(20);
        assertNull(g.release(25, 24, 100, false));
        assertNull(g.release(Float.NaN, 0, 100, false));
    }

    @Test public void stationaryHoldOnlyWhenMapped() {
        assertEquals(GestureAction.LONG_PRESS, new XrPinchGesture(20).release(1, 2, 650, true));
        assertEquals(GestureAction.TAP, new XrPinchGesture(20).release(1, 2, 650, false));
        assertEquals(GestureAction.TAP, new XrPinchGesture(20).release(1, 2, 649, true));
    }

    @Test public void thresholdsScaleWithinBounds() {
        assertEquals(24f, XrPinchGesture.thresholdPx(100f, 1f), 0.001f);
        assertEquals(24f, XrPinchGesture.thresholdPx(40f, 2f), 0.001f);
        assertEquals(56f, XrPinchGesture.thresholdPx(1000f, 2f), 0.001f);
    }
}
