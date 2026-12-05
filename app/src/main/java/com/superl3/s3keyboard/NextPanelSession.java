package com.superl3.s3keyboard;

import java.util.Locale;

/** D owns temporary UI; the service owns the current connection and executes commands. */
final class NextPanelSession {
    enum Panel { EDIT, EMOJI }
    enum Command {
        OPEN_EDIT, OPEN_EMOJI, COPY, CUT, PASTE, SELECT_ALL, MOVE_LEFT, MOVE_RIGHT, MOVE_UP, MOVE_DOWN,
        WORD_LEFT, WORD_RIGHT, LINE_START, LINE_END, SELECT_LEFT, SELECT_RIGHT, UNDO, REDO, INSERT_EMOJI;

        String wireId() { return "__next_edit_" + name().toLowerCase(Locale.ROOT) + "__"; }

        static Command fromWireId(String id) {
            for (Command value : values()) if (value.wireId().equals(id)) return value;
            return null;
        }

        boolean opensPanel() { return this == OPEN_EDIT || this == OPEN_EMOJI; }
    }

    interface Target {
        /** True only when the current editor accepts the operation. */
        boolean execute(Command command, String emoji);
    }

    static final class Ticket {
        final Panel panel;
        private final NextEditorSession.Token editor;

        private Ticket(Panel panel, NextEditorSession.Token editor) {
            this.panel = panel;
            this.editor = editor;
        }
    }

    private Ticket active;

    Ticket open(Panel panel, NextEditorSession session) {
        close();
        if (panel == null || session == null || !session.isOpen() || !session.policy.panels) return null;
        active = new Ticket(panel, session.token());
        return active;
    }

    boolean isActive(Ticket ticket, NextEditorSession session) {
        return ticket != null && active == ticket && session != null && session.policy.panels
                && ticket.editor.sameSession(session);
    }

    boolean execute(Ticket ticket, NextEditorSession session, Command command, String emoji, Target target) {
        if (!isActive(ticket, session) || command == null || target == null || command.opensPanel()) return false;
        if (ticket.panel == Panel.EMOJI) {
            if (command != Command.INSERT_EMOJI || emoji == null || emoji.isEmpty()
                    || emoji.length() > 64 || KeyboardCommands.isCommand(emoji)) return false;
            for (int i = 0; i < emoji.length(); i++) if (Character.isISOControl(emoji.charAt(i))) return false;
        } else if (command == Command.INSERT_EMOJI || emoji != null) return false;
        return target.execute(command, emoji);
    }

    void close() { active = null; }
}
