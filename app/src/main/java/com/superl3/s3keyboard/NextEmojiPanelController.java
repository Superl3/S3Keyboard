package com.superl3.s3keyboard;

import android.content.Context;
import android.graphics.Paint;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Explicit, ticketed emoji picker; the editor is mutated only by Host.insert. */
final class NextEmojiPanelController {
    interface Host {
        boolean insert(String exactCatalogSequence);
        /** Explicit, bounded, current-editor request only; return null if unsupported or restricted. */
        String contextKeywords();
        void dismiss();
    }
    private enum Mode { SEARCH, RECENT, FAVORITES, CONTEXT }
    private static final String[] CATEGORY_LABELS = {
            "😀", "👋", "🌿", "🍎", "🚗", "⚽", "💡", "❤️", "🇰🇷"
    };
    private final NextPanelSession panels;
    private final NextPanelSession.Ticket ticket;
    private final Supplier<NextEditorSession> session;
    private final Host host;
    private final NextEmojiCatalog catalog;
    private NextEmojiHistory history;
    private LinearLayout root, list;
    private TextView status, previous, next, recentToggle, favoriteToggle, notice;
    private NextPanelSearchInput search;
    private NextEmojiCatalog.Category category;
    private Mode mode = Mode.SEARCH;
    private String query = "";
    private int page;
    private boolean favoriteMode;
    private final Paint glyphPaint = new Paint();

    NextEmojiPanelController(NextPanelSession panels, NextPanelSession.Ticket ticket,
                             Supplier<NextEditorSession> session, Host host, NextEmojiCatalog catalog) {
        this.panels = panels; this.ticket = ticket; this.session = session; this.host = host; this.catalog = catalog;
    }

    private boolean active() {
        return host != null && session != null && panels != null && ticket != null
                && ticket.panel == NextPanelSession.Panel.EMOJI && panels.isActive(ticket, session.get());
    }

    View create(Context context) {
        if (!active() || catalog == null) return null;
        history = new NextEmojiHistory(context, catalog);
        root = NextPanelUi.root(context);
        LinearLayout header = NextPanelUi.row(root);
        NextPanelUi.compactButton(header, R.string.next_edit_recent, () -> switchMode(Mode.RECENT));
        NextPanelUi.compactButton(header, "★", () -> switchMode(Mode.FAVORITES)).setContentDescription(context.getString(R.string.next_edit_favorites));
        favoriteToggle = NextPanelUi.compactButton(header, R.string.next_edit_favorite_edit, () -> {
            if (active()) { favoriteMode = !favoriteMode; NextPanelUi.selected(favoriteToggle, favoriteMode); }
        });
        NextPanelUi.compactButton(header, R.string.next_edit_suggest, this::contextSuggestions);
        recentToggle = NextPanelUi.compactButton(header, R.string.next_edit_history_off, () -> {
            if (active()) { history.setRecentEnabled(session.get(), !history.recentEnabled(session.get())); render(); }
        });
        NextPanelUi.compactButton(header, R.string.next_edit_close, this::dismiss);

        search = new NextPanelSearchInput(root, context.getString(R.string.next_edit_emoji_search), value -> {
            if (!active()) return;
            query = value; category = null; mode = Mode.SEARCH; page = 0;
            if (search == null || !search.expanded()) render();
        });

        LinearLayout navigation = NextPanelUi.row(root);
        previous = NextPanelUi.compactButton(navigation, "‹", () -> {
            if (active() && page > 0) { page--; render(); scrollToStart(); }
        });
        NextPanelUi.fixedWidth(previous, 27);
        status = NextPanelUi.compactButton(navigation, "", () -> {});
        NextPanelUi.fixedWidth(status, 48);
        status.setClickable(false); status.setFocusable(false);
        next = NextPanelUi.compactButton(navigation, "›", () -> {
            if (active()) { page++; render(); scrollToStart(); }
        });
        NextPanelUi.fixedWidth(next, 27);
        HorizontalScrollView horizontal = new HorizontalScrollView(context);
        horizontal.setHorizontalScrollBarEnabled(false);
        LinearLayout categories = new LinearLayout(context);
        categories.setOrientation(LinearLayout.HORIZONTAL);
        horizontal.addView(categories, new HorizontalScrollView.LayoutParams(-2, -2));
        navigation.addView(horizontal, new LinearLayout.LayoutParams(0, -2, 1));
        TextView all = NextPanelUi.compactButton(categories, R.string.next_edit_all, () -> chooseCategory(null));
        NextPanelUi.fixedWidth(all, 42);
        NextEmojiCatalog.Category[] values = NextEmojiCatalog.Category.values();
        for (int i = 0; i < values.length; i++) {
            NextEmojiCatalog.Category selected = values[i];
            TextView button = NextPanelUi.compactButton(categories, CATEGORY_LABELS[i], () -> chooseCategory(selected));
            button.setTextSize(17);
            NextPanelUi.fixedWidth(button, 38);
            button.setContentDescription(selected.name());
        }

        list = NextPanelUi.scroll(root);
        search.setVisibilityListener(expanded -> {
            int visibility = expanded ? View.GONE : View.VISIBLE;
            header.setVisibility(visibility);
            navigation.setVisibility(visibility);
            ((View) list.getParent()).setVisibility(visibility);
            if (!expanded) { render(); scrollToStart(); }
        });
        render();
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                query = ""; contextResult = new ArrayList<>(); search.release(); list.removeAllViews();
            }
        });
        return root;
    }

    private void chooseCategory(NextEmojiCatalog.Category selected) {
        if (!active()) return;
        mode = Mode.SEARCH; category = selected; query = ""; page = 0;
        search.clear(); category = selected; render(); scrollToStart();
    }

    private void switchMode(Mode selected) {
        if (!active()) return;
        search.release();
        search.setExpanded(false);
        contextResult = new ArrayList<>();
        mode = selected; query = ""; page = 0; category = null; render(); scrollToStart();
    }

    private void contextSuggestions() {
        if (!active() || !session.get().policy.correction) return;
        NextEditorSession before = session.get();
        NextEditorSession.Token token = before.token();
        String requested = host.contextKeywords();
        if (!active() || session.get() != before || !token.isCurrent()
                || requested == null || requested.isEmpty() || requested.length() > NextEditorSession.MAX_CONTEXT_UTF16) {
            showNotice(R.string.next_edit_no_context); return;
        }
        // Do not retain or render the actual editor context: keep only an allowlisted result list.
        List<NextEmojiCatalog.Entry> result = catalog.contextSuggestions(requested);
        search.release();
        search.setExpanded(false);
        mode = Mode.CONTEXT; page = 0; query = "";
        contextResult = result;
        render(); scrollToStart();
    }

    private List<NextEmojiCatalog.Entry> contextResult = new ArrayList<>();

    private void render() {
        if (!active() || list == null) return;
        list.removeAllViews();
        notice = NextPanelUi.status(list);
        notice.setVisibility(View.GONE);
        NextEditorSession current = session.get();
        List<NextEmojiCatalog.Entry> entries = new ArrayList<>();
        if (mode == Mode.RECENT || mode == Mode.FAVORITES) {
            List<String> sequences = mode == Mode.RECENT ? history.recent(current) : history.favorites(current);
            for (String glyph : sequences) {
                NextEmojiCatalog.Entry entry = catalog.get(glyph);
                if (entry != null) entries.add(entry);
            }
        } else if (mode == Mode.CONTEXT) entries = contextResult;
        else entries = catalog.search(query, category, page);
        boolean hasNext = mode == Mode.SEARCH && entries.size() == NextEmojiCatalog.MAX_RESULTS;
        List<String> favorites = history.favorites(current);
        LinearLayout row = null;
        int count = 0;
        for (NextEmojiCatalog.Entry entry : entries) {
            if (!glyphPaint.hasGlyph(entry.glyph)) continue;
            if (count++ % 7 == 0) row = NextPanelUi.row(list);
            TextView glyph = NextPanelUi.button(row, entry.glyph, () -> select(entry));
            glyph.setTextSize(23);
            glyph.setContentDescription(entry.label);
            NextPanelUi.selected(glyph, favorites.contains(entry.glyph));
            glyph.setOnLongClickListener(v -> {
                if (!active()) return false;
                history.toggleFavorite(session.get(), entry.glyph); render(); return true;
            });
        }
        if (row != null) {
            int remaining = (7 - count % 7) % 7;
            for (int i = 0; i < remaining; i++) row.addView(new View(root.getContext()), new LinearLayout.LayoutParams(0, 1, 1));
        }
        previous.setEnabled(mode == Mode.SEARCH && page > 0);
        next.setEnabled(hasNext);
        status.setText(mode == Mode.SEARCH ? Integer.toString(page + 1)
                : root.getContext().getString(mode == Mode.CONTEXT ? R.string.next_edit_mode_context
                : mode == Mode.RECENT ? R.string.next_edit_mode_recent : R.string.next_edit_mode_favorites));
        if (count == 0) showNotice(R.string.next_edit_no_results);
        recentToggle.setEnabled(current.policy.learning);
        recentToggle.setText(history.recentEnabled(current) ? R.string.next_edit_history_on : R.string.next_edit_history_off);
    }

    private void select(NextEmojiCatalog.Entry entry) {
        if (!active() || !catalog.contains(entry.glyph)) return;
        NextEditorSession before = session.get();
        if (favoriteMode) { history.toggleFavorite(before, entry.glyph); render(); return; }
        if (!host.insert(entry.glyph)) { showNotice(R.string.next_edit_not_accepted); return; }
        if (active() && session.get() == before) history.accepted(before, entry.glyph);
    }

    private void scrollToStart() {
        if (list != null && list.getParent() instanceof android.widget.ScrollView)
            ((android.widget.ScrollView) list.getParent()).scrollTo(0, 0);
    }

    private void showNotice(int message) {
        if (notice == null) return;
        notice.setText(message);
        notice.setVisibility(View.VISIBLE);
        scrollToStart();
    }

    void dismiss() {
        query = ""; contextResult = new ArrayList<>();
        if (active()) host.dismiss();
    }
}
