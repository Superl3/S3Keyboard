package com.superl3.s3keyboard;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Supplier;

/** Temporary MATCH_PARENT panel; the IME host mounts it without changing keyboard geometry. */
final class NextEditPanelController {
    interface Host {
        boolean command(NextPanelSession.Command command);
        boolean extra(NextEditCommandExecutor.Extra extra);
        void openClipboard();
        void dismiss();
    }

    private final NextPanelSession panels;
    private final NextPanelSession.Ticket ticket;
    private final Supplier<NextEditorSession> session;
    private final Host host;
    private final KeyboardSettings settings;
    private LinearLayout root;
    private TextView status;
    private RepeatController repeat;
    private boolean selecting;
    private View heldButton;
    private boolean heldRepeated;

    NextEditPanelController(NextPanelSession panels, NextPanelSession.Ticket ticket,
                            Supplier<NextEditorSession> session, Host host, KeyboardSettings settings) {
        this.panels = panels; this.ticket = ticket; this.session = session;
        this.host = host; this.settings = settings;
    }

    private boolean active() {
        return host != null && session != null && panels != null && ticket != null
                && ticket.panel == NextPanelSession.Panel.EDIT && panels.isActive(ticket, session.get());
    }

    View create(Context context) {
        if (!active()) return null;
        root = NextPanelUi.root(context);
        repeat = new RepeatController(root, value -> {
            heldRepeated = true;
            NextPanelSession.Command command = NextPanelSession.Command.fromWireId(value);
            if (!active() || command == null || !run(command)) stopRepeat();
        });
        LinearLayout header = NextPanelUi.row(root);
        NextPanelUi.compactButton(header, R.string.next_edit_text_tools, () -> { if (active()) { stopRepeat(); host.openClipboard(); } });
        NextPanelUi.compactButton(header, R.string.next_edit_undo, () -> run(NextPanelSession.Command.UNDO));
        NextPanelUi.compactButton(header, R.string.next_edit_redo, () -> run(NextPanelSession.Command.REDO));
        NextPanelUi.compactButton(header, R.string.next_edit_close, this::dismiss);
        LinearLayout content = NextPanelUi.scroll(root, true);
        LinearLayout row = NextPanelUi.row(content);
        NextPanelUi.button(row, R.string.next_edit_doc_start, () -> extra(NextEditCommandExecutor.Extra.DOCUMENT_START));
        command(row, R.string.next_edit_line_start, NextPanelSession.Command.LINE_START, false);
        command(row, "↑", NextPanelSession.Command.MOVE_UP, true);
        command(row, R.string.next_edit_line_end, NextPanelSession.Command.LINE_END, false);
        NextPanelUi.button(row, R.string.next_edit_doc_end, () -> extra(NextEditCommandExecutor.Extra.DOCUMENT_END));
        row = NextPanelUi.row(content);
        command(row, R.string.next_edit_word_left, NextPanelSession.Command.WORD_LEFT, true);
        command(row, "←", NextPanelSession.Command.MOVE_LEFT, true);
        TextView[] toggle = new TextView[1];
        toggle[0] = NextPanelUi.button(row, R.string.next_edit_select, () -> {
            if (active()) { stopRepeat(); selecting = !selecting; NextPanelUi.selected(toggle[0], selecting); }
        });
        command(row, "→", NextPanelSession.Command.MOVE_RIGHT, true);
        command(row, R.string.next_edit_word_right, NextPanelSession.Command.WORD_RIGHT, true);
        row = NextPanelUi.row(content);
        command(row, R.string.next_edit_select_all, NextPanelSession.Command.SELECT_ALL, false);
        command(row, R.string.next_edit_copy, NextPanelSession.Command.COPY, false);
        command(row, "↓", NextPanelSession.Command.MOVE_DOWN, true);
        command(row, R.string.next_edit_cut, NextPanelSession.Command.CUT, false);
        command(row, R.string.next_edit_paste, NextPanelSession.Command.PASTE, false);
        NextPanelUi.stretchRows(content);
        status = NextPanelUi.status(root);
        status.setVisibility(View.GONE);
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) { stopRepeat(); selecting = false; }
        });
        return root;
    }

    private void command(LinearLayout row, int label, NextPanelSession.Command command, boolean repeating) {
        command(row, row.getContext().getString(label), command, repeating);
    }

    private void command(LinearLayout row, String label, NextPanelSession.Command command, boolean repeating) {
        TextView button = NextPanelUi.button(row, label, () -> run(command));
        if (!repeating) return;
        button.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        if (!active()) return true;
                        stopRepeat();
                        heldButton = v;
                        heldRepeated = false;
                        v.setPressed(true);
                        repeat.start(v, command.wireId(),
                                settings == null ? KeyboardSettings.DEFAULT_REPEAT_START_DELAY_MS : settings.repeatStartDelayMs,
                                settings == null ? KeyboardSettings.DEFAULT_REPEAT_INTERVAL_MS : settings.repeatIntervalMs, false);
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (heldButton != v) return true;
                        boolean click = !heldRepeated && active();
                        stopRepeat();
                        if (click) v.performClick();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (e.getX() < 0 || e.getX() >= v.getWidth() || e.getY() < 0 || e.getY() >= v.getHeight()) {
                            if (heldButton == v) stopRepeat();
                        }
                        return true;
                    case MotionEvent.ACTION_POINTER_DOWN:
                    case MotionEvent.ACTION_CANCEL:
                        if (heldButton == v) stopRepeat();
                        return true;
                    default: return true;
                }
            }
        });
    }

    private boolean run(NextPanelSession.Command command) {
        if (!active()) return false;
        if (selecting && command == NextPanelSession.Command.MOVE_LEFT) command = NextPanelSession.Command.SELECT_LEFT;
        if (selecting && command == NextPanelSession.Command.MOVE_RIGHT) command = NextPanelSession.Command.SELECT_RIGHT;
        if (selecting && (command == NextPanelSession.Command.MOVE_UP || command == NextPanelSession.Command.MOVE_DOWN)) {
            boolean accepted = host.extra(command == NextPanelSession.Command.MOVE_UP
                    ? NextEditCommandExecutor.Extra.SELECT_UP : NextEditCommandExecutor.Extra.SELECT_DOWN);
            report(accepted);
            return accepted;
        }
        boolean accepted = host.command(command);
        report(accepted);
        return accepted;
    }

    private void extra(NextEditCommandExecutor.Extra command) { if (active()) report(host.extra(command)); }
    private void report(boolean accepted) {
        if (status != null) {
            status.setText(accepted ? "" : root.getContext().getString(R.string.next_edit_unsupported));
            status.setVisibility(accepted ? View.GONE : View.VISIBLE);
        }
    }
    private void stopRepeat() {
        if (repeat != null) repeat.stop();
        if (heldButton != null) heldButton.setPressed(false);
        heldButton = null;
        heldRepeated = false;
    }
    void dismiss() { stopRepeat(); selecting = false; if (active()) host.dismiss(); }
}
