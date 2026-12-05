package com.superl3.s3keyboard;

import android.os.Build;
import android.view.KeyEvent;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.SurroundingText;

import java.text.BreakIterator;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Synchronous command adapter. M owns the live session, connection and composing state. */
final class NextEditCommandExecutor {
    enum Extra { DOCUMENT_START, DOCUMENT_END, SELECT_UP, SELECT_DOWN }
    interface Authority {
        NextEditorSession session();
        InputConnection connection();
        /** Finish/reconcile existing composition and transactions using the service's editor authority. */
        boolean prepare(InputConnection expected);
        /** M routes allowlisted Android menu IDs through the shared IME connection dispatcher. */
        boolean contextMenu(InputConnection expected, int actionId);
    }

    private static final int LIMIT = NextEditorSession.MAX_CONTEXT_UTF16;
    private static final Pattern GRAPHEME = Pattern.compile("\\X");

    private NextEditCommandExecutor() {}

    static boolean dispatch(NextPanelSession panels, NextPanelSession.Ticket ticket,
                            Authority authority, NextPanelSession.Command command, String emoji,
                            NextEmojiCatalog catalog) {
        if (panels == null || authority == null || command == null) return false;
        NextEditorSession session = authority.session();
        if (command == NextPanelSession.Command.INSERT_EMOJI
                && (catalog == null || !catalog.contains(emoji))) return false;
        return panels.execute(ticket, session, command, emoji, (cmd, value) ->
                withConnection(panels, ticket, authority, session,
                        (connection, current) -> execute(authority, connection, cmd, value, current)));
    }

    static boolean dispatchExtra(NextPanelSession panels, NextPanelSession.Ticket ticket,
                                 Authority authority, Extra extra) {
        if (panels == null || ticket == null || ticket.panel != NextPanelSession.Panel.EDIT
                || authority == null || extra == null) return false;
        NextEditorSession session = authority.session();
        return withConnection(panels, ticket, authority, session, (connection, current) -> {
            if (!current.getAsBoolean()) return false;
            switch (extra) {
                case DOCUMENT_START: return key(connection, KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.META_CTRL_ON);
                case DOCUMENT_END: return key(connection, KeyEvent.KEYCODE_MOVE_END, KeyEvent.META_CTRL_ON);
                case SELECT_UP: return key(connection, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.META_SHIFT_ON);
                case SELECT_DOWN: return key(connection, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.META_SHIFT_ON);
                default: return false;
            }
        });
    }

    /** Only M's explicit, current Text Tools selection may call this route. */
    static boolean dispatchClipboardText(NextPanelSession panels, NextPanelSession.Ticket ticket,
                                         Authority authority, String storedText) {
        if (panels == null || ticket == null || ticket.panel != NextPanelSession.Panel.EDIT
                || authority == null || storedText == null || storedText.isEmpty()
                || storedText.length() > ClipboardStore.MAX_ENTRY_LENGTH) return false;
        NextEditorSession session = authority.session();
        return withConnection(panels, ticket, authority, session, (connection, current) ->
                current.getAsBoolean() && connection.commitText(storedText, 1));
    }

    static boolean dispatchClipboardImage(NextPanelSession panels, NextPanelSession.Ticket ticket,
            Authority authority, android.content.Context context,
            java.util.function.Supplier<android.view.inputmethod.EditorInfo> info) {
        if (panels == null || ticket == null || ticket.panel != NextPanelSession.Panel.EDIT
                || authority == null || context == null || info == null) return false;
        NextEditorSession session = authority.session();
        return withConnection(panels, ticket, authority, session, (connection, current) ->
                NextImageClipboard.insert(context, info.get(), connection, current));
    }

    private interface Operation {
        boolean run(InputConnection connection, BooleanSupplier current);
    }

    private static boolean withConnection(NextPanelSession panels, NextPanelSession.Ticket ticket,
                                          Authority authority, NextEditorSession session, Operation operation) {
        if (!panels.isActive(ticket, session) || authority.session() != session) return false;
        try {
            InputConnection connection = authority.connection();
            if (connection == null) return false;
            BooleanSupplier current = () -> authority.session() == session
                    && panels.isActive(ticket, session) && authority.connection() == connection;
            if (!current.getAsBoolean() || !authority.prepare(connection) || !current.getAsBoolean()) return false;
            NextEditorSession.Token revision = session.token();
            return operation.run(connection, () -> current.getAsBoolean() && revision.isCurrent());
        } catch (RuntimeException rejected) {
            // Editor implementations can throw; never log editor data or try a second mutation.
            return false;
        }
    }

    private static boolean execute(Authority authority, InputConnection connection, NextPanelSession.Command command,
                                   String emoji, BooleanSupplier current) {
        if (!current.getAsBoolean()) return false;
        switch (command) {
            case COPY: return authority.contextMenu(connection, android.R.id.copy);
            case CUT: return authority.contextMenu(connection, android.R.id.cut);
            case PASTE: return authority.contextMenu(connection, android.R.id.paste);
            case SELECT_ALL: return authority.contextMenu(connection, android.R.id.selectAll);
            case UNDO: return ImeConnectionDispatcher.performUndo(connection);
            case REDO: return authority.contextMenu(connection, android.R.id.redo);
            case INSERT_EMOJI: return connection.commitText(emoji, 1);
            case MOVE_UP: return key(connection, KeyEvent.KEYCODE_DPAD_UP, 0);
            case MOVE_DOWN: return key(connection, KeyEvent.KEYCODE_DPAD_DOWN, 0);
            case MOVE_LEFT: case MOVE_RIGHT: case WORD_LEFT: case WORD_RIGHT:
            case LINE_START: case LINE_END: case SELECT_LEFT: case SELECT_RIGHT:
                Window window = readWindow(connection, current);
                int[] selection = move(window, command);
                return selection != null && current.getAsBoolean()
                        && connection.setSelection(selection[0], selection[1]);
            default: return false;
        }
    }

    private static boolean key(InputConnection connection, int code, int meta) {
        int count = RemoteKeyEventSequence.eventCount(code, meta);
        return count > 0 && ImeConnectionDispatcher.sendSoftKey(connection, code, meta) == count;
    }

    private static Window readWindow(InputConnection connection, BooleanSupplier current) {
        if (!current.getAsBoolean()) return null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SurroundingText around = connection.getSurroundingText(LIMIT / 2, LIMIT / 2, 0);
            if (around != null && around.getText() != null && around.getText().length() <= LIMIT) {
                Window window = Window.of(around.getText().toString(), around.getOffset(), around.getSelectionStart(),
                        around.getSelectionEnd(), around.getOffset() == 0, false);
                if (window != null) return confirmEnd(connection, window, current);
            }
            if (!current.getAsBoolean()) return null;
        }
        ExtractedTextRequest request = new ExtractedTextRequest();
        request.hintMaxChars = LIMIT;
        ExtractedText extracted = connection.getExtractedText(request, 0);
        if (extracted != null && extracted.text != null && extracted.partialStartOffset < 0
                && extracted.partialEndOffset < 0 && extracted.text.length() <= LIMIT) {
            Window window = Window.of(extracted.text.toString(), extracted.startOffset,
                    extracted.selectionStart, extracted.selectionEnd, extracted.startOffset == 0,
                    false);
            if (window != null) return confirmEnd(connection, window, current);
        }
        return null;
    }

    private static Window confirmEnd(InputConnection connection, Window window, BooleanSupplier current) {
        if (!current.getAsBoolean()) return null;
        CharSequence after = connection.getTextAfterCursor(LIMIT, 0);
        boolean end = after != null && after.length() < LIMIT
                && window.text.substring(Math.max(window.start, window.end)).contentEquals(after);
        return Window.of(window.text, window.offset, window.start, window.end, window.startKnown, end);
    }

    static final class Window {
        final String text;
        final int offset, start, end;
        final boolean startKnown, endKnown;
        private Window(String text, int offset, int start, int end, boolean startKnown, boolean endKnown) {
            this.text = text; this.offset = offset; this.start = start; this.end = end;
            this.startKnown = startKnown; this.endKnown = endKnown;
        }
        static Window of(String text, int offset, int start, int end, boolean startKnown, boolean endKnown) {
            if (text == null || text.length() > LIMIT || offset < 0
                    || (long) offset + text.length() > Integer.MAX_VALUE
                    || start < 0 || end < 0 || start > text.length() || end > text.length()) return null;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (Character.isHighSurrogate(c)) {
                    if (++i >= text.length() || !Character.isLowSurrogate(text.charAt(i))) return null;
                } else if (Character.isLowSurrogate(c)) return null;
            }
            return new Window(text, offset, start, end, startKnown, endKnown);
        }
    }

    /** Compute exact UTF-16 offsets only at safe boundaries; unknown window edges are not guessed. */
    static int[] move(Window w, NextPanelSession.Command cmd) {
        if (w == null || cmd == null) return null;
        boolean left = cmd == NextPanelSession.Command.MOVE_LEFT || cmd == NextPanelSession.Command.WORD_LEFT
                || cmd == NextPanelSession.Command.LINE_START || cmd == NextPanelSession.Command.SELECT_LEFT;
        boolean extend = cmd == NextPanelSession.Command.SELECT_LEFT || cmd == NextPanelSession.Command.SELECT_RIGHT;
        if (!boundary(w, w.start) || !boundary(w, w.end)) return null;
        int focus = w.end;
        int target;
        if (!extend && w.start != w.end &&
                (cmd == NextPanelSession.Command.MOVE_LEFT || cmd == NextPanelSession.Command.MOVE_RIGHT)) {
            target = left ? Math.min(w.start, w.end) : Math.max(w.start, w.end);
        } else if (cmd == NextPanelSession.Command.WORD_LEFT || cmd == NextPanelSession.Command.WORD_RIGHT) {
            target = word(w.text, focus, left);
        } else if (cmd == NextPanelSession.Command.LINE_START) {
            target = focus;
            while (target > 0 && w.text.charAt(target - 1) != '\n' && w.text.charAt(target - 1) != '\r') target--;
        } else if (cmd == NextPanelSession.Command.LINE_END) {
            target = focus;
            while (target < w.text.length() && w.text.charAt(target) != '\n' && w.text.charAt(target) != '\r') target++;
        } else if (cmd == NextPanelSession.Command.MOVE_LEFT || cmd == NextPanelSession.Command.MOVE_RIGHT || extend) {
            target = adjacent(w.text, focus, left);
        } else return null;
        if (target < 0 || !boundary(w, target)) return null;
        return new int[]{w.offset + (extend ? w.start : target), w.offset + target};
    }

    private static boolean boundary(Window w, int position) {
        if (position == 0) return w.startKnown;
        if (position == w.text.length()) return w.endKnown;
        Matcher matcher = GRAPHEME.matcher(w.text);
        if (!w.startKnown && regional(w.text.codePointAt(0))) {
            int i = 0;
            while (i < w.text.length() && regional(w.text.codePointAt(i))) i += 2;
            if (position <= i) return false;
        }
        // If the left edge is truncated, the first cluster may be a suffix of a larger one.
        while (matcher.find()) if (matcher.end() == position) {
            if (!w.startKnown && matcher.start() == 0) return false;
            return !joinsEmoji(w.text, position);
        }
        return false;
    }

    private static int adjacent(String text, int position, boolean left) {
        Matcher matcher = GRAPHEME.matcher(text);
        int previous = 0;
        while (matcher.find()) {
            int end = matcher.end();
            if (joinsEmoji(text, end)) continue;
            if (left && end >= position) return previous;
            if (!left && end > position) return end;
            previous = end;
        }
        return left ? previous : text.length();
    }

    private static boolean regional(int cp) { return cp >= 0x1f1e6 && cp <= 0x1f1ff; }

    // Older Android Unicode tables may split newer emoji ZWJ/skin/variation/tag sequences.
    private static boolean joinsEmoji(String text, int boundary) {
        if (boundary <= 0 || boundary >= text.length()) return false;
        int left = text.codePointBefore(boundary), right = text.codePointAt(boundary);
        if (left == 0x200d || right == 0x200d || right == 0xfe0f || right == 0xfe0e
                || (right >= 0x1f3fb && right <= 0x1f3ff)
                || (right >= 0xe0020 && right <= 0xe007f)) return true;
        if (regional(left) && regional(right)) {
            int count = 0, i = boundary;
            while (i > 0 && regional(text.codePointBefore(i))) { count++; i -= 2; }
            return (count & 1) != 0;
        }
        return false;
    }

    private static int word(String text, int position, boolean left) {
        BreakIterator words = BreakIterator.getWordInstance(Locale.ROOT);
        words.setText(text);
        if (left) {
            int end = position;
            for (int start = words.preceding(end); start != BreakIterator.DONE; start = words.preceding(end)) {
                if (containsWord(text, start, end)) return start;
                end = start;
            }
            return 0;
        }
        int start = position;
        for (int end = words.following(start); end != BreakIterator.DONE; end = words.following(start)) {
            if (containsWord(text, start, end)) return end;
            start = end;
        }
        return text.length();
    }

    private static boolean containsWord(String text, int start, int end) {
        for (int i = start; i < end;) {
            int cp = text.codePointAt(i);
            if (Character.isLetterOrDigit(cp)) return true;
            i += Character.charCount(cp);
        }
        return false;
    }
}
