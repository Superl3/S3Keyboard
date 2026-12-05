package com.superl3.s3keyboard;
import org.junit.Test;
import static org.junit.Assert.*;
public final class NextTraceStatsTest {
    @Test public void reportsOnlyObservedResultsAndNearestRank() {
        NextInputTrace trace = new NextInputTrace();
        trace.start(NextEditorSessionTest.normal(), true);
        for (int i = 1; i <= 20; i++) {
            long s = trace.begin(i, 0);
            trace.record(s,i,NextInputTrace.Stage.RESOLVED,1);
            trace.record(s,i,NextInputTrace.Stage.DISPATCH_START,1);
            trace.record(s,i,NextInputTrace.Stage.EDITOR_ACCEPTED,i);
            trace.record(s,i,NextInputTrace.Stage.DISPATCH_END,i);
            trace.record(s,i,NextInputTrace.Stage.REDRAW_REQUESTED,20);
            trace.record(s,i,NextInputTrace.Stage.DRAW_COMPLETED,23);
        }
        long reject = trace.begin(0,0);
        trace.record(reject,0,NextInputTrace.Stage.EDITOR_REJECTED,100);
        long incomplete = trace.begin(0,0);
        trace.record(incomplete,0,NextInputTrace.Stage.DISPATCH_END,100);
        long cancel = trace.begin(0,0);
        trace.record(cancel,0,NextInputTrace.Stage.CANCELLED,100);
        NextTraceStats.Summary s = NextTraceStats.summarize(trace.snapshot(),trace.evictedEvents(),2);
        assertEquals(20,s.accepted); assertEquals(1,s.rejected); assertEquals(1,s.incomplete);
        assertEquals(1,s.cancelled); assertEquals(2,s.droppedDraws);
        assertEquals(10,s.touchAccepted.p50); assertEquals(19,s.touchAccepted.p95);
        assertEquals(20,s.touchAccepted.p99); assertEquals(3,s.requestedDraw.p99);
    }
    @Test public void evictedStartsCannotInventLatency() {
        NextInputTrace trace = new NextInputTrace();
        trace.start(NextEditorSessionTest.normal(),true);
        long a = trace.begin(0,0);
        for (int i=0;i<NextInputTrace.MAX_EVENTS-1;i++) trace.begin(1,i);
        assertTrue(trace.record(a,0,NextInputTrace.Stage.EDITOR_ACCEPTED,100));
        NextTraceStats.Summary s=NextTraceStats.summarize(trace.snapshot(),trace.evictedEvents(),0);
        assertEquals(1,s.evicted); assertEquals(0,s.accepted); assertEquals(-1,s.touchAccepted.p99);
    }
}
