package com.superl3.s3keyboard;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import java.util.Objects;

/** Main-thread editor ownership. Never retains an InputConnection or persists text. */
final class NextEditorSession {
    static final int MAX_CONTEXT_UTF16 = 512;

    static final class Policy {
        final boolean correction, learning, panels, customKeys;

        private Policy(boolean correction, boolean learning, boolean panels, boolean customKeys) {
            this.correction = correction;
            this.learning = learning;
            this.panels = panels;
            this.customKeys = customKeys;
        }

        static Policy from(EditorInputPolicy effective, EditorInfo info, boolean remote, boolean learningOptIn) {
            return info == null ? new Policy(false, false, false, false)
                    : from(effective, info.inputType, info.imeOptions, remote, learningOptIn);
        }

        static Policy from(EditorInputPolicy effective, int inputType, int imeOptions,
                           boolean remote, boolean learningOptIn) {
            EditorInputPolicy actual = EditorInputPolicy.fromEditorInfo(inputType, imeOptions);
            // Profile overrides may restrict a real editor, but never relax its privacy boundary.
            boolean safe = effective != null && !remote && actual.allowsTextActions(false)
                    && effective.allowsTextActions(false)
                    && (inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT;
            boolean noSuggestions = (inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0;
            boolean noLearning = (imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0;
            return new Policy(safe && !noSuggestions,
                    safe && !noSuggestions && !noLearning && learningOptIn, safe, safe);
        }
    }

    static final class Token {
        private final NextEditorSession owner;
        final long revision;
        private Token(NextEditorSession owner, long revision) {
            this.owner = owner;
            this.revision = revision;
        }
        boolean isCurrent() { return !owner.closed && owner.revision == revision; }
        boolean sameSession(NextEditorSession session) { return owner == session && !owner.closed; }
    }

    static final class Snapshot {
        final Token token;
        final String text;
        final int offset, selectionStart, selectionEnd;

        private Snapshot(Token token, String text, int offset, int start, int end) {
            this.token = token;
            this.text = text;
            this.offset = offset;
            this.selectionStart = start;
            this.selectionEnd = end;
        }

        boolean contains(int start, int end) {
            return start >= offset && end >= start && (long) end <= (long) offset + text.length()
                    && boundary(start - offset) && boundary(end - offset);
        }

        private boolean boundary(int index) {
            return index == 0 || index == text.length()
                    || !(Character.isHighSurrogate(text.charAt(index - 1))
                    && Character.isLowSurrogate(text.charAt(index)));
        }

        String range(int start, int end) {
            if (!contains(start, end)) throw new IllegalArgumentException("Invalid editor range");
            return text.substring(start - offset, end - offset);
        }
    }

    final Policy policy;
    private volatile long revision;
    private volatile boolean closed;

    NextEditorSession(Policy policy) { this.policy = Objects.requireNonNull(policy); }
    Token token() { return new Token(this, revision); }
    boolean isOpen() { return !closed; }
    void invalidate() { if (!closed) revision++; }
    void close() { closed = true; }

    /** Caller checks policy before reading a bounded live UTF-16 window. */
    Snapshot snapshot(String text, int offset, int start, int end) {
        if (closed || !policy.correction || text == null || offset < 0
                || text.length() > MAX_CONTEXT_UTF16 || (long) offset + text.length() > Integer.MAX_VALUE)
            return null;
        Snapshot snapshot = new Snapshot(token(), text, offset, start, end);
        return snapshot.contains(Math.min(start, end), Math.max(start, end)) ? snapshot : null;
    }

    /** Re-read the same window and selection from the live editor before applying. */
    boolean accepts(Snapshot snapshot, String liveText, int offset, int start, int end) {
        return snapshot != null && policy.correction && snapshot.token.sameSession(this)
                && snapshot.token.isCurrent() && snapshot.offset == offset
                && snapshot.selectionStart == start && snapshot.selectionEnd == end
                && snapshot.text.equals(liveText);
    }
}
