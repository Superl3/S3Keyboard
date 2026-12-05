package com.superl3.s3keyboard;

import java.util.ArrayDeque;

/**
 * View-side bridge to the frozen N0 trace. No text, key identity or coordinates are retained.
 * Main-thread confined. The service attaches a trace at each editor/session boundary.
 */
final class NextGestureEvidence {
    static final int MAX_PENDING_DRAWS = 128;

    static final class Gesture {
        final long generation;
        final int pointerId;
        Ticket initial;
        Gesture(long generation, int pointerId, Ticket initial) {
            this.generation = generation;
            this.pointerId = pointerId;
            this.initial = initial;
        }
    }

    static final class Ticket {
        final long generation;
        final long sequence;
        final int pointerId;
        boolean redrawRequested;
        Ticket(long generation, long sequence, int pointerId) {
            this.generation = generation;
            this.sequence = sequence;
            this.pointerId = pointerId;
        }
    }

    private final NextInputTrace.Clock clock;
    private final ArrayDeque<Ticket> pendingDraws = new ArrayDeque<>();
    private NextInputTrace trace;
    private long generation;
    private long droppedDraws;
    private Ticket armed;
    private Ticket dispatching;

    NextGestureEvidence(NextInputTrace.Clock clock) { this.clock = clock; }

    void attach(NextInputTrace next) {
        generation++;
        trace = next;
        pendingDraws.clear();
        armed = null;
        dispatching = null;
        droppedDraws = 0;
    }

    boolean enabled() { return trace != null && trace.enabled(); }
    long droppedDraws() { return droppedDraws; }
    Ticket currentDispatch() { return valid(dispatching) ? dispatching : null; }

    Gesture begin(int pointerId, long eventNanos) {
        if (!enabled()) return null;
        Ticket ticket = newTicket(pointerId, eventNanos);
        return ticket == null ? null : new Gesture(generation, pointerId, ticket);
    }

    // The first emission belongs to DOWN. A repeat/continuation after that starts a new
    // sequence at its observed resolution time; it is not another hardware DOWN sample.
    Ticket resolve(Gesture gesture) {
        if (gesture == null || gesture.generation != generation || !enabled()) return null;
        Ticket ticket = gesture.initial;
        gesture.initial = null;
        if (ticket == null) ticket = newTicket(gesture.pointerId, clock.uptimeNanos());
        return record(ticket, NextInputTrace.Stage.RESOLVED) ? ticket : null;
    }

    void cancel(Gesture gesture) {
        if (gesture == null) return;
        cancel(gesture.initial);
        gesture.initial = null;
    }

    void cancel(Ticket ticket) { record(ticket, NextInputTrace.Stage.CANCELLED); }

    void arm(Ticket ticket) { armed = ticket; }

    Ticket takeArmed() {
        Ticket ticket = armed;
        armed = null;
        return valid(ticket) ? ticket : null;
    }

    Ticket enterDispatch(Ticket ticket) {
        Ticket previous = dispatching;
        dispatching = record(ticket, NextInputTrace.Stage.DISPATCH_START) ? ticket : null;
        return previous;
    }

    void leaveDispatch(Ticket ticket, Ticket previous) {
        if (record(ticket, NextInputTrace.Stage.DISPATCH_END)) {
            if (pendingDraws.size() == MAX_PENDING_DRAWS) {
                pendingDraws.removeFirst();
                droppedDraws++;
            }
            pendingDraws.addLast(ticket);
        }
        dispatching = valid(previous) ? previous : null;
    }

    // These are observed View invalidation/draw callbacks, not SurfaceFlinger presentation.
    // Correlation is to the next requested draw after dispatch, not proof of causality.
    void redrawRequested() {
        if (!enabled()) return;
        for (Ticket ticket : pendingDraws) {
            if (!ticket.redrawRequested)
                ticket.redrawRequested = record(ticket, NextInputTrace.Stage.REDRAW_REQUESTED);
        }
    }

    void drawCompleted() {
        if (!enabled() || pendingDraws.isEmpty()) return;
        for (java.util.Iterator<Ticket> it = pendingDraws.iterator(); it.hasNext();) {
            Ticket ticket = it.next();
            if (ticket.redrawRequested) {
                record(ticket, NextInputTrace.Stage.DRAW_COMPLETED);
                it.remove();
            }
        }
    }

    private Ticket newTicket(int pointerId, long time) {
        long sequence = trace.begin(pointerId, time);
        return sequence == NextInputTrace.UNTRACED ? null : new Ticket(generation, sequence, pointerId);
    }

    private boolean valid(Ticket ticket) {
        return ticket != null && ticket.generation == generation && enabled();
    }

    private boolean record(Ticket ticket, NextInputTrace.Stage stage) {
        return valid(ticket) && trace.record(ticket.sequence, ticket.pointerId, stage, clock.uptimeNanos());
    }
}
