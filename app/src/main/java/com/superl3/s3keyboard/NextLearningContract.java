package com.superl3.s3keyboard;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** F owns persistence; A consumes only immutable bounded read snapshots. */
final class NextLearningContract {
    static final int MAX_WORDS = 128;
    static final int MAX_WORD_UTF16 = 64;
    enum Kind { COMMITTED, EXPLICIT_PICK, REJECTED }
    enum Mutation { APPLIED, STALE_EPOCH, DISABLED, FAILED }

    static final class Permit {
        private final NextEditorSession session;
        final long epoch;
        private Permit(NextEditorSession session, long epoch) { this.session = session; this.epoch = epoch; }

        static Permit issue(NextEditorSession session, long epoch) {
            return session != null && session.isOpen() && session.policy.learning && epoch > 0
                    ? new Permit(session, epoch) : null;
        }

        boolean allows(long currentEpoch) {
            return session.isOpen() && session.policy.learning && epoch == currentEpoch;
        }
    }

    static final class Event {
        final Permit permit;
        final Kind kind;
        final String word, previousWord;

        private Event(Permit permit, Kind kind, String word, String previousWord) {
            this.permit = permit; this.kind = kind; this.word = word; this.previousWord = previousWord;
        }

        static Event create(Permit permit, long currentEpoch, Kind kind, String word, String previousWord) {
            if (permit == null || !permit.allows(currentEpoch) || kind == null || !validWord(word)) return null;
            return new Event(permit, kind, word, validWord(previousWord) ? previousWord : "");
        }
    }

    static final class Snapshot {
        static final Snapshot EMPTY = new Snapshot(Collections.emptyMap(), Collections.emptySet());
        final Map<String, Double> scores;
        final Set<String> blocked;

        Snapshot(Map<String, Double> scores, Set<String> blocked) {
            if (scores == null || blocked == null || scores.size() > MAX_WORDS || blocked.size() > MAX_WORDS)
                throw new IllegalArgumentException("Invalid learning snapshot size");
            Map<String, Double> copied = new LinkedHashMap<>();
            Set<String> excluded = new LinkedHashSet<>();
            for (String word : blocked) {
                if (!validWord(word)) throw new IllegalArgumentException("Invalid blocked word");
                excluded.add(word);
            }
            for (Map.Entry<String, Double> entry : scores.entrySet()) {
                Double value = entry.getValue();
                if (!validWord(entry.getKey()) || value == null || Double.isNaN(value)
                        || Double.isInfinite(value) || value < 0)
                    throw new IllegalArgumentException("Invalid word score");
                if (!excluded.contains(entry.getKey())) copied.put(entry.getKey(), value);
            }
            this.scores = Collections.unmodifiableMap(copied);
            this.blocked = Collections.unmodifiableSet(excluded);
        }
    }

    interface Completion { void complete(Mutation outcome); }

    interface Provider {
        /** In-memory snapshot only; no file or database I/O on the input thread. */
        Snapshot snapshot(Permit permit);
        /** Nonblocking enqueue: check permit at acceptance and epoch again at write. */
        boolean enqueue(Event event);
        /** Serialize with queued writes; completion means durable, not merely queued. */
        void delete(String word, long expectedEpoch, Completion completion);
        void clear(long expectedEpoch, Completion completion);
    }

    static final Provider NONE = new Provider() {
        @Override public Snapshot snapshot(Permit permit) { return Snapshot.EMPTY; }
        @Override public boolean enqueue(Event event) { return false; }
        @Override public void delete(String word, long epoch, Completion completion) {
            completion.complete(Mutation.DISABLED);
        }
        @Override public void clear(long epoch, Completion completion) {
            completion.complete(Mutation.DISABLED);
        }
    };

    private static boolean validWord(String word) {
        if (word == null || word.isEmpty() || word.length() > MAX_WORD_UTF16) return false;
        for (int i = 0; i < word.length();) {
            int cp = word.codePointAt(i);
            int type = Character.getType(cp);
            if (!Character.isLetter(cp) && type != Character.NON_SPACING_MARK
                    && type != Character.COMBINING_SPACING_MARK) return false;
            i += Character.charCount(cp);
        }
        return Character.isLetter(word.codePointAt(0));
    }
}
