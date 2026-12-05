package com.superl3.s3keyboard;

import android.os.Build;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.SurroundingText;

/** Main-thread, bounded editor access for explicit correction; never retains a connection. */
final class NextCorrectionEditor {
    private static final int HALF = 192;
    private NextCorrectionEditor() {}

    static NextEditorSession.Snapshot capture(NextEditorSession session, InputConnection connection) {
        if (session == null || !session.isOpen() || !session.policy.correction || connection == null)
            return null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SurroundingText window = connection.getSurroundingText(HALF, HALF, 0);
                if (window == null || window.getText() == null) return null;
                int offset = window.getOffset();
                if (offset < 0) return null;
                return session.snapshot(window.getText().toString(), offset,
                        offset + window.getSelectionStart(), offset + window.getSelectionEnd());
            }
            ExtractedTextRequest request = new ExtractedTextRequest();
            request.hintMaxChars = NextEditorSession.MAX_CONTEXT_UTF16;
            ExtractedText extracted = connection.getExtractedText(request, 0);
            if (extracted == null || extracted.text == null || extracted.partialStartOffset >= 0
                    || extracted.partialEndOffset >= 0) return null;
            return session.snapshot(extracted.text.toString(), extracted.startOffset,
                    extracted.startOffset + extracted.selectionStart, extracted.startOffset + extracted.selectionEnd);
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    static KoreanCorrectionContract.Request word(NextEditorSession.Snapshot input) {
        if (input == null || !input.token.isCurrent()) return null;
        int start = Math.min(input.selectionStart, input.selectionEnd) - input.offset;
        int end = Math.max(input.selectionStart, input.selectionEnd) - input.offset;
        if (start == end) {
            while (start > 0 && wordChar(input.text.charAt(start - 1))) start--;
            while (end < input.text.length() && wordChar(input.text.charAt(end))) end++;
        }
        if (start == end || end - start > 64) return null;
        // Never treat a clipped token or a selected subword as a complete word.
        if ((start == 0 && input.offset != 0)
                || (start > 0 && wordChar(input.text.charAt(start - 1)))
                || (end < input.text.length() && wordChar(input.text.charAt(end)))
                || (end == input.text.length() && end - (Math.max(input.selectionStart, input.selectionEnd) - input.offset) >= HALF)) return null;
        for (int i = start; i < end; i++) if (!wordChar(input.text.charAt(i))) return null;
        if (!KoreanTypoModel.korean(input.text.substring(start, end))) return null;
        return new KoreanCorrectionContract.Request(input, input.offset + start, input.offset + end);
    }

    private static boolean wordChar(char ch) {
        return Character.isLetter(ch) || Character.getType(ch) == Character.NON_SPACING_MARK;
    }

    static boolean sameWindow(NextEditorSession.Snapshot expected, NextEditorSession.Snapshot live) {
        return expected != null && live != null && expected.offset == live.offset
                && expected.selectionStart == live.selectionStart && expected.selectionEnd == live.selectionEnd
                && expected.text.equals(live.text);
    }

    static boolean canPick(NextEditorSession session, KoreanCorrectionContract.Result result,
                           KoreanCorrectionContract.Candidate pick, NextEditorSession.Snapshot live) {
        return live != null && result.canApplyExplicitPick(session, pick, live.text,
                live.offset, live.selectionStart, live.selectionEnd);
    }

    /** No retry after an editor rejects or throws; a partially accepted operation is not called a success. */
    static boolean replace(InputConnection connection, int start, int end, String value) {
        if (connection == null || start < 0 || end < start || value == null) return false;
        boolean batch = false;
        try {
            batch = connection.beginBatchEdit();
            return connection.setSelection(start, end) && connection.commitText(value, 1);
        } catch (RuntimeException rejected) {
            return false;
        } finally {
            if (batch) try { connection.endBatchEdit(); } catch (RuntimeException ignored) { }
        }
    }

    static boolean verifyReplacement(KoreanCorrectionContract.Request request, String replacement,
                                     NextEditorSession.Snapshot live) {
        if (live == null || request == null || replacement == null) return false;
        int cursor = request.start + replacement.length();
        if (live.selectionStart != cursor || live.selectionEnd != cursor
                || !live.contains(request.start, cursor)
                || !replacement.equals(live.range(request.start, cursor))) return false;
        // Compare all overlapping context as well as the replacement. A new window may shift.
        NextEditorSession.Snapshot before = request.input;
        String predicted = before.text.substring(0, request.start - before.offset) + replacement
                + before.text.substring(request.end - before.offset);
        int from = Math.max(before.offset, live.offset);
        int to = Math.min(before.offset + predicted.length(), live.offset + live.text.length());
        return from <= request.start && to >= cursor && predicted.regionMatches(from - before.offset,
                live.text, from - live.offset, to - from);
    }

    static final class Undo {
        final NextEditorSession owner;
        final KoreanCorrectionContract.Request request;
        final String replacement;
        final NextEditorSession.Snapshot verified;
        Undo(NextEditorSession owner, KoreanCorrectionContract.Request request, String replacement,
             NextEditorSession.Snapshot verified) {
            this.owner = owner; this.request = request; this.replacement = replacement; this.verified = verified;
        }
        boolean restore(NextEditorSession session, InputConnection connection) {
            if (session != owner || !session.isOpen() || !sameWindow(verified, capture(session, connection)))
                return false;
            if (!replace(connection, request.start, request.start + replacement.length(), request.original()))
                return false;
            try {
                return connection.setSelection(request.input.selectionStart, request.input.selectionEnd)
                        && sameWindow(request.input, capture(session, connection));
            } catch (RuntimeException rejected) {
                return false;
            }
        }
    }
}
