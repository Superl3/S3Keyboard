package com.superl3.s3keyboard;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public final class NextInputTraceTest {
    @Test public void sequencesAreIndependentAcrossPointersAndBounded() {
        NextInputTrace trace = new NextInputTrace();
        NextEditorSession session = NextEditorSessionTest.normal();
        trace.start(session, true);
        long a = trace.begin(4, 10);
        long b = trace.begin(5, 12);
        trace.record(a, 4, NextInputTrace.Stage.RESOLVED, 15);
        trace.record(b, 5, NextInputTrace.Stage.CANCELLED, 20);
        List<NextInputTrace.Event> events = trace.snapshot();
        assertEquals(5, NextInputTrace.elapsedNanos(events.get(0), events.get(2)));
        assertEquals(-1, NextInputTrace.elapsedNanos(events.get(0), events.get(3)));
        for (int i = 0; i < 1500; i++) trace.begin(4, 21 + i);
        assertEquals(NextInputTrace.MAX_EVENTS, trace.snapshot().size());
        session.close();
        assertFalse(trace.enabled());
        assertTrue(trace.snapshot().isEmpty());
    }

    @Test public void restrictedAndOptOutCannotRecord() {
        NextInputTrace trace = new NextInputTrace();
        trace.start(NextEditorSessionTest.normal(), false);
        assertEquals(NextInputTrace.UNTRACED, trace.begin(1, 1));
        trace.start(NextEditorSessionTest.session(android.text.InputType.TYPE_NULL, 0, false, true), true);
        assertEquals(NextInputTrace.UNTRACED, trace.begin(1, 1));
        assertTrue(trace.snapshot().isEmpty());
    }

    @Test public void staleOrMismatchedPointerEvidenceIsDroppedWithoutAffectingInput() {
        NextInputTrace trace = new NextInputTrace();
        trace.start(NextEditorSessionTest.normal(), true);
        long old = trace.begin(2, 10);
        assertFalse(trace.record(old, 3, NextInputTrace.Stage.RESOLVED, 11));
        assertFalse(trace.record(old, 2, NextInputTrace.Stage.RESOLVED, 9));
        assertTrue(trace.record(old, 2, NextInputTrace.Stage.CANCELLED, 12));
        assertFalse(trace.record(old, 2, NextInputTrace.Stage.EDITOR_ACCEPTED, 13));
        trace.start(NextEditorSessionTest.normal(), true);
        assertFalse(trace.record(old, 2, NextInputTrace.Stage.RESOLVED, 20));
        assertTrue(trace.snapshot().isEmpty());
    }
}
