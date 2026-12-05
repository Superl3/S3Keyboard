package com.superl3.s3keyboard;

import android.os.Build;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.SurroundingText;

/** Main-thread, bounded editor access for explicit correction; never retains a connection. */
final class NextCorrectionEditor {
    private static final int HALF = 160;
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
        String original = input.text.substring(start, end);
        if (!KoreanTypoModel.korean(original) && !NextSentenceCorrection.englishWord(original)) return null;
        return new KoreanCorrectionContract.Request(input, input.offset + start, input.offset + end);
    }

    private static boolean wordChar(char ch) {
        return Character.isLetterOrDigit(ch) || ch == '_' || ch == '\'' || ch == '\u2019'
                || Character.getType(ch) == Character.NON_SPACING_MARK
                || Character.getType(ch) == Character.COMBINING_SPACING_MARK;
    }

    static KoreanCorrectionContract.Request sentence(NextEditorSession.Snapshot input) {
        if (input == null || !input.token.isCurrent()) return null;
        int start = Math.min(input.selectionStart, input.selectionEnd) - input.offset;
        int end = Math.max(input.selectionStart, input.selectionEnd) - input.offset;
        if (start == end) {
            // At a sentence boundary, prefer the sentence just entered.
            int cursor = end;
            while (cursor > 0 && Character.isWhitespace(input.text.charAt(cursor - 1))
                    && !sentenceBoundary(input.text, cursor - 1)) cursor--;
            if (cursor > 0 && sentenceBoundary(input.text, cursor - 1)) {
                end = cursor;
                start = cursor - 1;
            } else {
                start = cursor;
                while (end < input.text.length() && !sentenceBoundary(input.text, end)) end++;
                if (end < input.text.length()) end++;
            }
            while (start > 0 && !sentenceBoundary(input.text, start - 1)) start--;
            while (start < end && Character.isWhitespace(input.text.charAt(start))) start++;
        }
        if (start == end || end - start > NextSentenceCorrection.MAX_SENTENCE
                || (start == 0 && input.offset != 0)
                || (start > 0 && wordChar(input.text.charAt(start - 1)) && wordChar(input.text.charAt(start)))
                || (end < input.text.length() && wordChar(input.text.charAt(end - 1)) && wordChar(input.text.charAt(end)))
                || (end == input.text.length() && end - (Math.max(input.selectionStart, input.selectionEnd) - input.offset) >= HALF)
                || !input.contains(input.offset + start, input.offset + end)) return null;
        return new KoreanCorrectionContract.Request(input, input.offset + start, input.offset + end);
    }

    private static boolean sentenceBoundary(String text, int index) {
        char ch = text.charAt(index);
        if (ch == '.' && index > 0 && index + 1 < text.length()
                && wordChar(text.charAt(index - 1)) && wordChar(text.charAt(index + 1))) return false;
        return ch == '\n' || ch == '\r' || ch == '.' || ch == '!' || ch == '?'
                || ch == '\u3002' || ch == '\uff01' || ch == '\uff1f';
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

    static boolean selectedRangeMatches(KoreanCorrectionContract.Request request, NextEditorSession.Snapshot live) {
        if (request == null || live == null || live.selectionStart != request.start
                || live.selectionEnd != request.end || !live.contains(request.start, request.end)
                || !request.original().equals(live.range(request.start, request.end))) return false;
        NextEditorSession.Snapshot before = request.input;
        int from = Math.max(before.offset, live.offset);
        int to = Math.min(before.offset + before.text.length(), live.offset + live.text.length());
        return from <= request.start && to >= request.end && before.text.regionMatches(from - before.offset,
                live.text, from - live.offset, to - from);
    }

    /** Confirm selection in the actual editor before committing; never fall back to deleting text. */
    static boolean replace(NextEditorSession session, InputConnection connection,
                           KoreanCorrectionContract.Request request, String value) {
        if (connection == null || request == null || value == null || !request.input.token.isCurrent()
                || !sameWindow(request.input, capture(session, connection))) return false;
        boolean batch = false;
        try {
            batch = connection.beginBatchEdit();
            if (!connection.setSelection(request.start, request.end)) return false;
            if (!selectedRangeMatches(request, capture(session, connection))) return false;
            return request.input.token.isCurrent() && connection.commitText(value, 1);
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
            if (session != owner || !session.isOpen()) return false;
            NextEditorSession.Snapshot live = capture(session, connection);
            if (!sameWindow(verified, live)) return false;
            KoreanCorrectionContract.Request restore = new KoreanCorrectionContract.Request(
                    live, request.start, request.start + replacement.length());
            if (!replace(session, connection, restore, request.original())) return false;
            try {
                return connection.setSelection(request.input.selectionStart, request.input.selectionEnd)
                        && sameWindow(request.input, capture(session, connection));
            } catch (RuntimeException rejected) {
                return false;
            }
        }
    }
}
