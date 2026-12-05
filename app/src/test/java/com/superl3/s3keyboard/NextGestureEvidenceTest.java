package com.superl3.s3keyboard;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public final class NextGestureEvidenceTest {
    private long now = 100;
    private final NextInputTrace trace = new NextInputTrace();
    private final NextGestureEvidence evidence = new NextGestureEvidence(() -> ++now);

    @Test public void disabledDoesNotReadClockOrAllocateTraceSequence() {
        NextGestureEvidence bridge = new NextGestureEvidence(() -> { throw new AssertionError("disabled clock"); });
        bridge.attach(trace);
        assertNull(bridge.begin(2, 1));
        assertNull(bridge.resolve(null));
        assertNull(bridge.takeArmed());
        bridge.redrawRequested();
        bridge.drawCompleted();
        assertTrue(trace.snapshot().isEmpty());
    }

    @Test public void overlappedReleaseRetainsIdentityAndReportsOnlyObservedStages() {
        trace.start(NextEditorSessionTest.normal(), true);
        evidence.attach(trace);
        NextGestureEvidence.Gesture first = evidence.begin(1, 10);
        NextGestureEvidence.Gesture second = evidence.begin(2, 11);
        NextGestureEvidence.Ticket b = evidence.resolve(second);
        NextGestureEvidence.Ticket a = evidence.resolve(first);
        dispatch(a);
        dispatch(b);
        evidence.redrawRequested();
        evidence.drawCompleted();
        List<NextInputTrace.Event> events = trace.snapshot();
        assertEquals(12, events.size());
        assertEquals(a.sequence, events.get(4).sequence);
        assertEquals(b.sequence, events.get(6).sequence);
        assertEquals(NextInputTrace.Stage.DRAW_COMPLETED, events.get(11).stage);
        assertEquals(b.sequence, events.get(11).sequence);
        assertNull(evidence.currentDispatch());
        for (NextInputTrace.Event event : events) {
            assertNotEquals(NextInputTrace.Stage.EDITOR_ACCEPTED, event.stage);
        }
    }

    @Test public void cancellationAndSessionReplacementCannotResurrectOldEvidence() {
        trace.start(NextEditorSessionTest.normal(), true);
        evidence.attach(trace);
        NextGestureEvidence.Gesture pending = evidence.begin(5, 10);
        NextGestureEvidence.Ticket queued = evidence.resolve(pending);
        evidence.cancel(queued);
        evidence.attach(trace);
        assertNull(evidence.resolve(pending));
        evidence.arm(queued);
        assertNull(evidence.takeArmed());
        assertEquals(NextInputTrace.Stage.CANCELLED, trace.snapshot().get(2).stage);
    }

    @Test public void repeatsGetUniqueSequencesAndDrawBacklogIsBounded() {
        trace.start(NextEditorSessionTest.normal(), true);
        evidence.attach(trace);
        NextGestureEvidence.Gesture gesture = evidence.begin(7, 1);
        long prior = -1;
        for (int i = 0; i < NextGestureEvidence.MAX_PENDING_DRAWS + 5; i++) {
            NextGestureEvidence.Ticket ticket = evidence.resolve(gesture);
            assertTrue(ticket.sequence > prior);
            prior = ticket.sequence;
            dispatch(ticket);
        }
        assertEquals(5, evidence.droppedDraws());
        evidence.drawCompleted(); // no request yet
        assertEquals(NextInputTrace.Stage.DISPATCH_END,
                trace.snapshot().get(trace.snapshot().size() - 1).stage);
        evidence.redrawRequested();
        evidence.drawCompleted();
        assertEquals(NextInputTrace.Stage.DRAW_COMPLETED,
                trace.snapshot().get(trace.snapshot().size() - 1).stage);
    }

    private void dispatch(NextGestureEvidence.Ticket ticket) {
        evidence.arm(ticket);
        assertSame(ticket, evidence.takeArmed());
        NextGestureEvidence.Ticket prior = evidence.enterDispatch(ticket);
        assertSame(ticket, evidence.currentDispatch());
        evidence.leaveDispatch(ticket, prior);
    }
}
