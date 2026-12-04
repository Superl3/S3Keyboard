package com.superl3.s3keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class XrPointerSessionsTest {
    private static final int ALL = XrPinchGesture.bit(GestureAction.TAP)
            | XrPinchGesture.bit(GestureAction.RIGHT);

    @Test public void qwertyOverlappingFingersHaveIndependentReleaseAndDirection() {
        XrPointerSessions<XrPinchGesture> sessions = new XrPointerSessions<>();
        XrPinchGesture a = new XrPinchGesture(30);
        XrPinchGesture b = new XrPinchGesture(30);
        assertTrue(sessions.add(7, a, true));
        assertTrue(sessions.add(2, b, true));
        assertEquals(GestureAction.TAP, sessions.remove(2).release(0, 0, 80, false, ALL));
        assertSame(a, sessions.get(7));
        assertEquals(GestureAction.RIGHT, a.move(35, 0, ALL));
        assertSame(a, sessions.remove(7));
        assertNull(a.release(0, 0, 80, false, ALL));
        assertTrue(sessions.isEmpty());
    }

    @Test public void dingulDoesNotAcceptSecondOwner() {
        XrPointerSessions<String> sessions = new XrPointerSessions<>();
        assertTrue(sessions.add(1, "first", false));
        assertFalse(sessions.add(2, "second", false));
        assertEquals("first", sessions.first());
        assertNull(sessions.get(2));
    }

    @Test public void cancelDetachesAllOwnersBeforeCleanup() {
        XrPointerSessions<String> sessions = new XrPointerSessions<>();
        assertTrue(sessions.add(4, "a", true));
        assertTrue(sessions.add(5, "b", true));
        assertFalse(sessions.add(4, "duplicate", true));
        int[] count = {0};
        sessions.clear(s -> {
            assertTrue(sessions.isEmpty());
            count[0]++;
        });
        assertEquals(2, count[0]);
        assertNull(sessions.remove(4));
        assertTrue(sessions.add(4, "new", true));
    }
}
