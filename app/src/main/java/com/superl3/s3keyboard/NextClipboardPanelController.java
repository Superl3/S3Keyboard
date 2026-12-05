package com.superl3.s3keyboard;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** Searchable extension of the existing stores. No listener, no clipboard sampling, no image storage. */
final class NextClipboardPanelController {
    interface Host {
        boolean insert(String storedText);
        default boolean imageAvailable() { return false; }
        default boolean insertImage() { return false; }
        void editSaved(String id);
        void editReserved(GestureAction action);
        void back();
        void dismiss();
    }
    private final NextPanelSession panels;
    private final NextPanelSession.Ticket ticket;
    private final Supplier<NextEditorSession> session;
    private final Host host;
    private LinearLayout root, list;
    private TextView status, pins;
    private ClipboardStore clipboard;
    private TextToolsStore saved;
    private String query = "";
    private boolean pinnedOnly;
    private boolean confirmClear;
    private NextPanelSearchInput search;

    NextClipboardPanelController(NextPanelSession panels, NextPanelSession.Ticket ticket,
                                 Supplier<NextEditorSession> session, Host host) {
        this.panels = panels; this.ticket = ticket; this.session = session; this.host = host;
    }

    private boolean active() {
        return host != null && panels != null && session != null && ticket != null
                && ticket.panel == NextPanelSession.Panel.EDIT && panels.isActive(ticket, session.get());
    }

    View create(Context context) {
        if (!active()) return null;
        clipboard = new ClipboardStore(context);
        saved = new TextToolsStore(context);
        root = NextPanelUi.root(context);
        LinearLayout header = NextPanelUi.row(root);
        NextPanelUi.compactButton(header, R.string.next_edit_back, () -> { if (active()) host.back(); });
        pins = NextPanelUi.compactButton(header, R.string.next_edit_pinned, () -> {
            if (active()) { pinnedOnly = !pinnedOnly; NextPanelUi.selected(pins, pinnedOnly); render(); }
        });
        TextView[] clear = new TextView[1];
        clear[0] = NextPanelUi.compactButton(header, R.string.next_edit_clear_history, () -> {
            if (!active()) return;
            if (confirmClear) { clipboard.clear(); confirmClear = false; render(); }
            else confirmClear = true;
            clear[0].setText(confirmClear ? R.string.next_edit_confirm_clear : R.string.next_edit_clear_history);
        });
        NextPanelUi.compactButton(header, R.string.next_edit_close, () -> { if (active()) host.dismiss(); });
        LinearLayout imageRow = NextPanelUi.row(root);
        if (host.imageAvailable()) NextPanelUi.button(imageRow, R.string.next_edit_paste_image, () -> {
            if (!active()) return;
            if (host.insertImage()) { if (active()) host.dismiss(); }
            else if (active()) status.setText(R.string.next_edit_image_unavailable);
        });
        else imageRow.setVisibility(View.GONE);
        search = new NextPanelSearchInput(root, context.getString(R.string.next_edit_clipboard_search), value -> {
            if (active()) {
                query = value;
                if (search == null || !search.expanded()) render();
            }
        });
        list = NextPanelUi.scroll(root);
        status = NextPanelUi.status(root);
        search.setVisibilityListener(expanded -> {
            int visibility = expanded ? View.GONE : View.VISIBLE;
            header.setVisibility(visibility);
            imageRow.setVisibility(!expanded && host.imageAvailable() ? View.VISIBLE : View.GONE);
            ((View) list.getParent()).setVisibility(visibility);
            status.setVisibility(visibility);
            if (!expanded) render();
        });
        render();
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                query = ""; confirmClear = false; search.release(); list.removeAllViews();
            }
        });
        return root;
    }

    void refresh() { if (active()) render(); }

    private void render() {
        if (!active() || list == null) return;
        list.removeAllViews();
        int count = 0;
        List<TextToolsStore.Item> items = filterSaved(saved.getItems(), query, pinnedOnly);
        if (!items.isEmpty()) label(R.string.next_edit_saved);
        for (TextToolsStore.Item item : items) {
            LinearLayout row = itemRow(item.name + "\n" + item.text, item.text);
            NextPanelUi.button(row, item.pinned ? "★" : "☆", () -> {
                if (active()) { saved.setPinned(item.id, !item.pinned); render(); }
            }).setContentDescription(root.getContext().getString(item.pinned ? R.string.next_edit_unpin : R.string.next_edit_pin));
            NextPanelUi.button(row, R.string.next_edit_edit, () -> { if (active()) host.editSaved(item.id); });
            count++;
        }
        if (!pinnedOnly) {
            label(R.string.next_edit_reserved);
            GestureAction[] actions = {GestureAction.TAP, GestureAction.LEFT, GestureAction.RIGHT, GestureAction.UP};
            for (GestureAction action : actions) {
                String text = KeyboardPreferences.loadReservedPhrase(root.getContext(), action);
                if (!matches(query, action.name(), text)) continue;
                LinearLayout row = itemRow(action.name() + "\n" + text, text);
                NextPanelUi.button(row, R.string.next_edit_edit, () -> { if (active()) host.editReserved(action); });
                count++;
            }
            if (clipboard.isEnabled()) {
                label(R.string.next_edit_recent_clipboard);
                for (String text : clipboard.getEntries()) {
                    if (!matches(query, "", text)) continue;
                    LinearLayout row = itemRow(text, text);
                    NextPanelUi.button(row, "★", () -> {
                        if (active()) { saved.saveClipboardItem(text); render(); }
                    }).setContentDescription(root.getContext().getString(R.string.next_edit_save_pin));
                    NextPanelUi.button(row, R.string.next_edit_delete, () -> {
                        if (active()) { clipboard.remove(text); render(); }
                    });
                    count++;
                }
            }
        }
        status.setText(count == 0 ? root.getContext().getString(R.string.next_edit_no_matches) : Integer.toString(count));
    }

    private LinearLayout itemRow(String label, String text) {
        LinearLayout row = NextPanelUi.row(list);
        TextView value = NextPanelUi.button(row, label, () -> {
            if (!active() || text.isEmpty()) return;
            if (host.insert(text)) { if (active()) host.dismiss(); }
            else status.setText(R.string.next_edit_not_accepted);
        });
        value.setMaxLines(2);
        value.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) value.getLayoutParams();
        params.weight = 4; value.setLayoutParams(params);
        return row;
    }

    private void label(int value) {
        TextView label = NextPanelUi.status(list);
        label.setText(value);
    }

    static List<TextToolsStore.Item> filterSaved(List<TextToolsStore.Item> input, String query, boolean pinnedOnly) {
        List<TextToolsStore.Item> result = new ArrayList<>();
        for (TextToolsStore.Item item : TextToolsStore.ordered(input)) {
            if ((!pinnedOnly || item.pinned) && matches(query, item.name, item.text)) result.add(item);
        }
        return result;
    }

    static boolean matches(String query, String name, String text) {
        String needle = normalize(query);
        String haystack = normalize(name + " " + text);
        for (String token : needle.split("\\s+")) if (!haystack.contains(token)) return false;
        return true;
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).trim();
    }
}
