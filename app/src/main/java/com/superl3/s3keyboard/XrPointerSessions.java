package com.superl3.s3keyboard;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collection;
import java.util.ArrayList;
import java.util.function.Consumer;

/** Pointer-ID ownership; a consumed or cancelled pointer cannot commit on release. */
final class XrPointerSessions<T> {
    private final Map<Integer, T> active = new LinkedHashMap<>();
    boolean add(int id, T session, boolean allowMultiple) {
        if (active.containsKey(id) || (!allowMultiple && !active.isEmpty())) return false;
        active.put(id, session);
        return true;
    }
    T get(int id) { return active.get(id); }
    T remove(int id) { return active.remove(id); }
    boolean isEmpty() { return active.isEmpty(); }
    Collection<T> values() { return active.values(); }
    T first() { return active.isEmpty() ? null : active.values().iterator().next(); }
    void clear(Consumer<T> cancel) {
        // Detach ownership before cleanup, so callbacks cannot act on stale sessions.
        ArrayList<T> old = new ArrayList<>(active.values());
        active.clear();
        for (T session : old) cancel.accept(session);
    }
}
