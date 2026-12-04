package com.superl3.s3keyboard;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class XrFloatingKeyGeometryTest {
    @Test public void followsRelativeMovementWithoutChangingAnchor() {
        assertEquals(140f, XrFloatingKeyGeometry.center(120, 20, 80, 400, 1), 0.001f);
        assertEquals(110f, XrFloatingKeyGeometry.center(120, -10, 80, 400, 1), 0.001f);
    }

    @Test public void clampsAtBothEdges() {
        assertEquals(46f, XrFloatingKeyGeometry.center(120, -1000, 80, 400, 1), 0.001f);
        assertEquals(354f, XrFloatingKeyGeometry.center(120, 1000, 80, 400, 1), 0.001f);
    }

    @Test public void enlargesNormalKeysButCapsWideControls() {
        assertEquals(122f, XrFloatingKeyGeometry.size(100, 400, 1, 148), 0.001f);
        assertEquals(148f, XrFloatingKeyGeometry.size(350, 400, 1, 148), 0.001f);
        assertEquals(64f, XrFloatingKeyGeometry.size(20, 400, 1, 148), 0.001f);
    }

    @Test public void handlesSmallWindowAndInvalidMovement() {
        assertEquals(38f, XrFloatingKeyGeometry.size(80, 50, 1, 148), 0.001f);
        assertEquals(25f, XrFloatingKeyGeometry.center(120, 100, 38, 50, 1), 0.001f);
        assertEquals(120f, XrFloatingKeyGeometry.center(120, Float.NaN, 80, 400, 1), 0.001f);
    }
}
