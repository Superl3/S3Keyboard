package com.superl3.s3keyboard;

/** Opt-in provenance for one newly typed word. Never captures clipboard, existing words or logs. */
final class NextTypedWordTracker {
    private static final int LIMIT = 32;
    private NextEditorSession owner;
    private NextEditorSession.Snapshot origin;
    private final StringBuilder committed = new StringBuilder();
    private String composing = "";

    boolean active(NextEditorSession session) {
        return origin != null && owner == session && session.isOpen() && session.policy.learning;
    }

    boolean begin(NextEditorSession session, NextEditorSession.Snapshot snapshot) {
        reset();
        if (session == null || !session.policy.learning || snapshot == null || !snapshot.token.sameSession(session)
                || !snapshot.token.isCurrent() || snapshot.selectionStart != snapshot.selectionEnd) return false;
        int pos = snapshot.selectionStart - snapshot.offset;
        if (pos == 0 && snapshot.offset != 0) return false;
        if (pos > 0 && !Character.isWhitespace(snapshot.text.charAt(pos-1))) return false;
        if (pos < snapshot.text.length() && !Character.isWhitespace(snapshot.text.charAt(pos))) return false;
        owner = session;
        origin = snapshot;
        return true;
    }

    void append(String fragment, boolean accepted) {
        if (origin == null) return;
        if (!accepted || fragment == null || !letters(fragment)
                || committed.length() + fragment.length() > LIMIT) { reset(); return; }
        committed.append(fragment);
        composing = "";
    }

    void composing(String value, boolean accepted) {
        if (origin == null) return;
        if (!accepted || value == null || !letters(value)
                || committed.length() + value.length() > LIMIT) { reset(); return; }
        composing = value;
    }

    private static boolean letters(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'
                    || c >= 0xac00 && c <= 0xd7a3 || c >= 0x3131 && c <= 0x318e)) return false;
        }
        return true;
    }

    String verifiedWord(NextEditorSession session, NextEditorSession.Snapshot live, boolean spaceInserted) {
        if (!active(session) || live == null || !live.token.sameSession(session)) return null;
        String word = committed.toString() + composing;
        if (word.length() < 2 || !NextUserDictionary.validWord(word)
                || !(NextSentenceCorrection.englishWord(word)
                || (KoreanTypoModel.korean(word) && !KoreanTypoModel.broken(word)))) return null;
        int start = origin.selectionStart;
        String insertion = word + (spaceInserted ? " " : "");
        int cursor = start + insertion.length();
        if (live.selectionStart != cursor || live.selectionEnd != cursor
                || !live.contains(start, cursor) || !insertion.equals(live.range(start, cursor))) return null;
        int at = start - origin.offset;
        String expected = origin.text.substring(0, at) + insertion + origin.text.substring(at);
        int from = Math.max(origin.offset, live.offset);
        int to = Math.min(origin.offset + expected.length(), live.offset + live.text.length());
        return from <= start && to >= cursor && expected.regionMatches(from - origin.offset,
                live.text, from - live.offset, to - from) ? word : null;
    }

    void selection(int start, int end) {
        if (origin == null) return;
        // Internal acknowledgements can be delayed. Reject ranges outside this word.
        if (start != end || start < origin.selectionStart
                || start > origin.selectionStart + committed.length() + composing.length() + 1) reset();
    }

    void reset() {
        owner = null;
        origin = null;
        committed.setLength(0);
        composing = "";
    }
}
