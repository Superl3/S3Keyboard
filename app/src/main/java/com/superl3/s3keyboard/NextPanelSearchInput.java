package com.superl3.s3keyboard;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.Consumer;
import java.util.Locale;

/** Panel-local query keyboard. Never creates an EditText or redirects the host InputConnection. */
final class NextPanelSearchInput {
    static final int MAX_QUERY = 64;
    private static final String[] EN = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    private static final String[] KO = {"ㅂㅈㄷㄱㅅㅛㅕㅑㅐㅔ", "ㅁㄴㅇㄹㅎㅗㅓㅏㅣ", "ㅋㅌㅊㅍㅠㅜㅡ"};
    private static final String[] KO_SHIFT = {"ㅃㅉㄸㄲㅆㅛㅕㅑㅒㅖ", KO[1], KO[2]};
    private final Query query = new Query();
    private final Consumer<String> changed;
    private final TextView display;
    private final LinearLayout keys;
    private final ScrollView keyScroll;
    private final String hint;
    private boolean korean = "ko".equals(Locale.getDefault().getLanguage()), shifted;
    private Consumer<Boolean> visibilityChanged = expanded -> {};

    NextPanelSearchInput(LinearLayout root, String hint, Consumer<String> changed) {
        this.changed = changed;
        this.hint = hint;
        LinearLayout bar = NextPanelUi.row(root);
        display = NextPanelUi.button(bar, hint, this::toggleKeys);
        display.setMaxLines(1);
        display.setEllipsize(android.text.TextUtils.TruncateAt.END);
        NextPanelUi.button(bar, "×", this::clear);
        keys = new LinearLayout(root.getContext());
        keys.setOrientation(LinearLayout.VERTICAL);
        keyScroll = new ScrollView(root.getContext());
        keyScroll.setFillViewport(false);
        keyScroll.addView(keys, new ScrollView.LayoutParams(-1, -2));
        root.addView(keyScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        keyScroll.setVisibility(View.GONE);
        buildKeys();
    }

    private void toggleKeys() {
        setExpanded(!expanded());
    }

    void setExpanded(boolean expanded) {
        keyScroll.setVisibility(expanded ? View.VISIBLE : View.GONE);
        visibilityChanged.accept(expanded);
    }

    boolean expanded() { return keyScroll.getVisibility() == View.VISIBLE; }
    void setVisibilityListener(Consumer<Boolean> listener) { visibilityChanged = listener; }

    private void buildKeys() {
        keys.removeAllViews();
        LinearLayout numbers = NextPanelUi.row(keys);
        for (char ch : "1234567890".toCharArray()) NextPanelUi.button(numbers, String.valueOf(ch), () -> append(ch));
        String[] rows = korean ? (shifted ? KO_SHIFT : KO) : EN;
        for (String letters : rows) {
            LinearLayout row = NextPanelUi.row(keys);
            for (int i = 0; i < letters.length(); i++) {
                char ch = !korean && shifted ? Character.toUpperCase(letters.charAt(i)) : letters.charAt(i);
                NextPanelUi.button(row, String.valueOf(ch), () -> append(ch));
            }
        }
        LinearLayout bottom = NextPanelUi.row(keys);
        NextPanelUi.button(bottom, korean ? "EN" : "한글", () -> {
            query.flush(); korean = !korean; shifted = false; buildKeys(); publish();
        });
        NextPanelUi.button(bottom, "⇧", () -> { shifted = !shifted; buildKeys(); });
        NextPanelUi.button(bottom, R.string.next_edit_space, () -> append(' '));
        NextPanelUi.button(bottom, "⌫", this::backspace);
        NextPanelUi.button(bottom, "✓", this::toggleKeys);
    }

    private void append(char ch) {
        if (!query.append(ch)) return;
        if (shifted) { shifted = false; buildKeys(); }
        publish();
    }

    private void backspace() {
        query.backspace();
        publish();
    }

    void clear() {
        query.clear(); publish();
    }

    void release() {
        query.clear();
        display.setText(hint);
        keyScroll.setVisibility(View.GONE);
    }

    private void publish() {
        String value = query.value();
        display.setText(value.isEmpty() ? hint : value);
        changed.accept(value);
    }

    /** Pure, bounded local model; no host-editor or persistence dependency. */
    static final class Query {
        private final StringBuilder committed = new StringBuilder();
        private final HangulAutomata hangul = new HangulAutomata();
        boolean append(char ch) {
            if (value().length() >= MAX_QUERY || Character.isISOControl(ch)
                    || Character.isSurrogate(ch)) return false;
            if (HangulAutomata.isInitialConsonant(ch) || HangulAutomata.isVowel(ch))
                committed.append(hangul.input(ch));
            else { flush(); committed.append(ch); }
            return true;
        }
        void flush() { committed.append(hangul.flush()); }
        void backspace() {
            if (!hangul.backspace() && committed.length() > 0)
                committed.setLength(committed.length() - Character.charCount(committed.codePointBefore(committed.length())));
        }
        String value() { return committed.toString() + hangul.getComposingText(); }
        void clear() { committed.setLength(0); hangul.reset(); }
    }
}
