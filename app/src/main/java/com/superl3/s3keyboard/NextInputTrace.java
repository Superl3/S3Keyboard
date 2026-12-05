package com.superl3.s3keyboard;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** B: opt-in, bounded, in-memory evidence. No text, key IDs, coordinates or editor identity. */
final class NextInputTrace {
    enum Stage {
        TOUCH, RESOLVED, DISPATCH_START, DISPATCH_END, EDITOR_ACCEPTED, EDITOR_REJECTED,
        REDRAW_REQUESTED, DRAW_COMPLETED, CANCELLED
    }

    interface Clock { long uptimeNanos(); }

    static final class Event {
        final long sequence;
        final int pointerId;
        final Stage stage;
        final long uptimeNanos;

        private Event(long sequence, int pointerId, Stage stage, long uptimeNanos) {
            this.sequence = sequence;
            this.pointerId = pointerId;
            this.stage = stage;
            this.uptimeNanos = uptimeNanos;
        }
    }

    static final int MAX_EVENTS = 1024;
    static final long UNTRACED = -1;
    private final ArrayDeque<Event> events = new ArrayDeque<>();
    private final Map<Long, Event> latest = new LinkedHashMap<>();
    private NextEditorSession session;
    private long nextSequence;
    private long evictedEvents;

    void start(NextEditorSession editor, boolean optedIn) {
        stop();
        if (optedIn && editor != null && editor.isOpen() && editor.policy.customKeys) session = editor;
    }

    void stop() { session = null; events.clear(); latest.clear(); evictedEvents = 0; }
    long evictedEvents() { return evictedEvents; }
    boolean enabled() { return session != null && session.isOpen(); }

    long begin(int pointerId, long uptimeNanos) {
        if (!enabled() || uptimeNanos < 0) return UNTRACED;
        long sequence = nextSequence++;
        Event first = new Event(sequence, pointerId, Stage.TOUCH, uptimeNanos);
        if (latest.size() == MAX_EVENTS) latest.remove(latest.keySet().iterator().next());
        latest.put(sequence, first);
        append(first);
        return sequence;
    }

    /** Caller supplies an actual observed stage; dispatch is not an editor commit or screen present. */
    boolean record(long sequence, int pointerId, Stage stage, long uptimeNanos) {
        if (!enabled() || sequence == UNTRACED || stage == null || stage == Stage.TOUCH) return false;
        Event previous = latest.get(sequence);
        if (previous == null || previous.pointerId != pointerId || previous.uptimeNanos > uptimeNanos
                || previous.stage == Stage.CANCELLED) return false;
        Event event = new Event(sequence, pointerId, stage, uptimeNanos);
        latest.put(sequence, event);
        append(event);
        return true;
    }

    private void append(Event event) {
        if (events.size() == MAX_EVENTS) { events.removeFirst(); evictedEvents++; }
        events.addLast(event);
    }

    /** Optional adapter to the actual command routing path, not a second dispatcher. */
    void dispatch(String value, KeyboardCommandDispatcher.Target target,
                  long sequence, int pointerId, Clock clock) {
        if (!enabled() || sequence == UNTRACED) {
            KeyboardCommandDispatcher.dispatch(value, target);
            return;
        }
        boolean started = clock != null && record(sequence, pointerId, Stage.DISPATCH_START, clock.uptimeNanos());
        try {
            KeyboardCommandDispatcher.dispatch(value, target);
        } finally {
            if (started) record(sequence, pointerId, Stage.DISPATCH_END, clock.uptimeNanos());
        }
    }

    List<Event> snapshot() {
        if (!enabled()) return Collections.emptyList();
        return Collections.unmodifiableList(new ArrayList<>(events));
    }

    static long elapsedNanos(Event first, Event last) {
        if (first == null || last == null || first.sequence != last.sequence
                || first.pointerId != last.pointerId || first.uptimeNanos > last.uptimeNanos) return -1;
        return last.uptimeNanos - first.uptimeNanos;
    }
}
