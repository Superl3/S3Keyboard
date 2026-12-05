package com.superl3.s3keyboard;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Dedicated local data: only exact catalog sequences, never surrounding text or queries. */
final class NextEmojiHistory {
    static final int MAX_RECENT = 32, MAX_FAVORITES = 64;
    static final String PREF_NAME = "newswipe_emoji_v1";
    private static final String RECENT = "recent", FAVORITES = "favorites", ENABLED = "recent_enabled";
    private final SharedPreferences preferences;
    private final NextEmojiCatalog catalog;

    NextEmojiHistory(Context context, NextEmojiCatalog catalog) {
        preferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        this.catalog = catalog;
    }

    boolean recentEnabled(NextEditorSession session) {
        return session != null && session.isOpen() && session.policy.panels && session.policy.learning
                && preferences.getBoolean(ENABLED, false);
    }

    void setRecentEnabled(NextEditorSession session, boolean enabled) {
        if (!allowed(session) || (enabled && !session.policy.learning)) return;
        SharedPreferences.Editor edit = preferences.edit().putBoolean(ENABLED, enabled);
        if (!enabled) edit.remove(RECENT);
        edit.apply();
    }

    List<String> recent(NextEditorSession session) {
        return recentEnabled(session) ? decode(preferences.getString(RECENT, ""), catalog, MAX_RECENT)
                : Collections.emptyList();
    }

    List<String> favorites(NextEditorSession session) {
        return allowed(session) ? decode(preferences.getString(FAVORITES, ""), catalog, MAX_FAVORITES)
                : Collections.emptyList();
    }

    void accepted(NextEditorSession session, String glyph) {
        if (!recentEnabled(session) || !catalog.contains(glyph)) return;
        preferences.edit().putString(RECENT, encode(push(recent(session), glyph, MAX_RECENT))).apply();
    }

    void toggleFavorite(NextEditorSession session, String glyph) {
        if (!allowed(session) || !catalog.contains(glyph)) return;
        List<String> list = new ArrayList<>(favorites(session));
        if (!list.remove(glyph)) list = push(list, glyph, MAX_FAVORITES);
        preferences.edit().putString(FAVORITES, encode(list)).apply();
    }

    void clear(NextEditorSession session) {
        if (allowed(session)) preferences.edit().clear().apply();
    }

    /** M calls on global personalization opt-out/reset; deletion does not read any records. */
    static void clearRecent(Context context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
                .remove(RECENT).remove(ENABLED).apply();
    }

    static void clearAll(Context context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().clear().apply();
    }

    private static boolean allowed(NextEditorSession session) {
        return session != null && session.isOpen() && session.policy.panels;
    }

    static List<String> decode(String raw, NextEmojiCatalog catalog, int max) {
        List<String> list = new ArrayList<>();
        if (raw == null || raw.length() > (MAX_FAVORITES + MAX_RECENT) * 65 || max <= 0) return list;
        for (String glyph : raw.split("\\n", -1)) {
            if (catalog.contains(glyph) && !list.contains(glyph)) list.add(glyph);
            if (list.size() >= max) break;
        }
        return list;
    }

    static String encode(List<String> list) { return String.join("\n", list); }

    static List<String> push(List<String> list, String glyph, int max) {
        List<String> next = new ArrayList<>(list);
        next.remove(glyph);
        next.add(0, glyph);
        while (next.size() > max) next.remove(next.size() - 1);
        return next;
    }
}
