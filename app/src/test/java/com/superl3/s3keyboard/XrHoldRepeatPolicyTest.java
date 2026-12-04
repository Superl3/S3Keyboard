package com.superl3.s3keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class XrHoldRepeatPolicyTest {
    @Test public void repeatsOnlyDedicatedControls() {
        assertEquals(KeyboardCommands.CMD_DELETE, XrHoldRepeatPolicy.repeatValue(
                GestureKey.command("Del", KeyboardCommands.CMD_DELETE)));
        assertEquals(KeyboardCommands.CMD_SPACE, XrHoldRepeatPolicy.repeatValue(
                new GestureKey("Space", KeyboardCommands.CMD_SPACE, ".", ",", null, null, null, 10, KeyIcon.SPACE)));
        assertEquals(KeyboardCommands.CMD_SPACE, XrHoldRepeatPolicy.repeatValue(
                GestureKey.command("Space", KeyboardCommands.CMD_SPACE)));
        assertNull(XrHoldRepeatPolicy.repeatValue(new GestureKey("Dot", KeyboardCommands.CMD_SPACE,
                "a", "b", "c", "d", KeyboardCommands.CMD_ENTER, 1, KeyIcon.ENTER)));
        assertNull(XrHoldRepeatPolicy.repeatValue(GestureKey.command("Enter", KeyboardCommands.CMD_ENTER)));
    }

    @Test public void releaseBeforeFirstTickIsStillASingleTap() {
        XrHoldRepeatPolicy policy = new XrHoldRepeatPolicy(6);
        assertTrue(policy.observe(3, 2));
        assertFalse(policy.hasFired());
        assertEquals(0, policy.count());
    }

    @Test public void directionExcursionDisarmsRepeatForRestOfPinch() {
        XrHoldRepeatPolicy policy = new XrHoldRepeatPolicy(6);
        assertFalse(policy.observe(7, 0));
        assertFalse(policy.observe(0, 0));
        assertFalse(policy.tick());
        assertFalse(policy.hasFired());
    }

    @Test public void heldTicksConsumeReleaseAndStopOnMotion() {
        XrHoldRepeatPolicy policy = new XrHoldRepeatPolicy(6);
        assertTrue(policy.tick());
        assertTrue(policy.observe(4, -5));
        assertTrue(policy.tick());
        assertEquals(2, policy.count());
        assertFalse(policy.observe(0, 7));
        assertFalse(policy.tick());
        assertTrue(policy.hasFired());
        assertEquals(2, policy.count());
    }

    @Test public void invalidPositionDisarmsHold() {
        XrHoldRepeatPolicy policy = new XrHoldRepeatPolicy(6);
        assertFalse(policy.observe(Float.NaN, 0));
        assertFalse(policy.tick());
    }
}
