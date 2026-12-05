package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** B/M: bounded aggregate evidence, not display presentation or end-to-end editor confirmation. */
final class NextTraceStats {
    private NextTraceStats() {}
    static final class Distribution {
        final int n;
        final long p50, p95, p99;
        Distribution(List<Long> values) {
            Collections.sort(values);
            n = values.size();
            p50 = percentile(values, 50);
            p95 = percentile(values, 95);
            p99 = percentile(values, 99);
        }
        private static long percentile(List<Long> sorted, int percent) {
            return sorted.isEmpty() ? -1 : sorted.get((sorted.size() * percent + 99) / 100 - 1);
        }
        @Override public String toString() { return n + "/" + p50 + "/" + p95 + "/" + p99; }
    }
    static final class Summary {
        final Distribution touchAccepted, resolvedAccepted, dispatchAccepted, requestedDraw;
        final int accepted, rejected, cancelled, incomplete;
        final long evicted, droppedDraws;
        Summary(List<Long> touch, List<Long> resolved, List<Long> dispatch, List<Long> draw,
                int accepted, int rejected, int cancelled, int incomplete, long evicted, long droppedDraws) {
            touchAccepted = new Distribution(touch);
            resolvedAccepted = new Distribution(resolved);
            dispatchAccepted = new Distribution(dispatch);
            requestedDraw = new Distribution(draw);
            this.accepted = accepted; this.rejected = rejected; this.cancelled = cancelled;
            this.incomplete = incomplete; this.evicted = evicted; this.droppedDraws = droppedDraws;
        }
        @Override public String toString() {
            return "ns(n/p50/p95/p99) touch_to_editor=" + touchAccepted
                    + " resolved_to_editor=" + resolvedAccepted + " dispatch_to_editor=" + dispatchAccepted
                    + " redraw_to_onDraw=" + requestedDraw + " accepted=" + accepted + " rejected=" + rejected
                    + " cancelled=" + cancelled + " incomplete=" + incomplete + " evicted=" + evicted
                    + " droppedDraws=" + droppedDraws;
        }
    }
    static Summary summarize(List<NextInputTrace.Event> events, long evicted, long droppedDraws) {
        Map<Long, EnumMap<NextInputTrace.Stage, NextInputTrace.Event>> sequences = new LinkedHashMap<>();
        for (NextInputTrace.Event event : events) sequences
                .computeIfAbsent(event.sequence, id -> new EnumMap<>(NextInputTrace.Stage.class))
                .put(event.stage, event);
        List<Long> touch = new ArrayList<>(), resolved = new ArrayList<>(), dispatch = new ArrayList<>(), draw = new ArrayList<>();
        int accepted = 0, rejected = 0, cancelled = 0, incomplete = 0;
        for (EnumMap<NextInputTrace.Stage, NextInputTrace.Event> sequence : sequences.values()) {
            if (sequence.containsKey(NextInputTrace.Stage.CANCELLED)) { cancelled++; continue; }
            if (!sequence.containsKey(NextInputTrace.Stage.TOUCH)) { incomplete++; continue; }
            if (sequence.containsKey(NextInputTrace.Stage.EDITOR_REJECTED)) rejected++;
            else if (sequence.containsKey(NextInputTrace.Stage.EDITOR_ACCEPTED)) {
                accepted++;
                add(sequence, NextInputTrace.Stage.TOUCH, NextInputTrace.Stage.EDITOR_ACCEPTED, touch);
                add(sequence, NextInputTrace.Stage.RESOLVED, NextInputTrace.Stage.EDITOR_ACCEPTED, resolved);
                add(sequence, NextInputTrace.Stage.DISPATCH_START, NextInputTrace.Stage.EDITOR_ACCEPTED, dispatch);
            } else incomplete++;
            add(sequence, NextInputTrace.Stage.REDRAW_REQUESTED, NextInputTrace.Stage.DRAW_COMPLETED, draw);
        }
        return new Summary(touch, resolved, dispatch, draw, accepted, rejected, cancelled, incomplete, evicted, droppedDraws);
    }
    private static void add(EnumMap<NextInputTrace.Stage, NextInputTrace.Event> events,
                            NextInputTrace.Stage from, NextInputTrace.Stage to, List<Long> values) {
        long duration = NextInputTrace.elapsedNanos(events.get(from), events.get(to));
        if (duration >= 0) values.add(duration);
    }
}
