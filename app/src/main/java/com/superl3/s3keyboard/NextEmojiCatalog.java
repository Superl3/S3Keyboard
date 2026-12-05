package com.superl3.s3keyboard;

import android.content.Context;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Immutable, exact-sequence allowlist. Load on a worker, only when a panel is requested. */
final class NextEmojiCatalog {
    static final String ASSET = "newswipe-emoji/catalog.tsv";
    static final String VERSION = "# emoji=16.0; cldr=46; schema=1";
    static final int MAX_ROWS = 5000;
    static final int MAX_RESULTS = 56;
    enum Category { SMILEYS, PEOPLE, NATURE, FOOD, TRAVEL, ACTIVITIES, OBJECTS, SYMBOLS, FLAGS }
    static final class Entry {
        final Category category;
        final String glyph, keywords, label;
        Entry(Category category, String glyph, String en, String ko) {
            this.category = category;
            this.glyph = glyph;
            this.label = en.split("\\|", 2)[0].trim();
            this.keywords = normalize(en + " " + ko);
        }
    }

    private final Map<String, Entry> entries;
    private NextEmojiCatalog(Map<String, Entry> entries) {
        this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
    }

    static NextEmojiCatalog load(Context context) throws IOException {
        try (InputStream stream = context.getAssets().open(ASSET)) { return read(stream); }
    }

    static NextEmojiCatalog read(InputStream stream) throws IOException {
        Map<String, Entry> map = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            if (!VERSION.equals(reader.readLine())) throw new IOException("Unsupported emoji catalog");
            String line;
            while ((line = reader.readLine()) != null) {
                String[] fields = line.split("\\t", -1);
                if (fields.length != 4 || line.length() > 8192 || map.size() >= MAX_ROWS
                        || !validSequence(fields[1]) || map.containsKey(fields[1])) {
                    throw new IOException("Invalid emoji catalog row");
                }
                try {
                    Category category = Category.valueOf(fields[0].toUpperCase(Locale.ROOT));
                    map.put(fields[1], new Entry(category, fields[1], fields[2], fields[3]));
                } catch (IllegalArgumentException ex) {
                    throw new IOException("Invalid emoji category", ex);
                }
            }
        }
        if (map.isEmpty()) throw new IOException("Empty emoji catalog");
        return new NextEmojiCatalog(map);
    }

    boolean contains(String glyph) { return glyph != null && entries.containsKey(glyph); }
    Entry get(String glyph) { return entries.get(glyph); }
    int size() { return entries.size(); }

    List<Entry> search(String query, Category category, int page) {
        if (page < 0 || page >= MAX_ROWS) return Collections.emptyList();
        String normalized = normalize(query);
        String[] words = normalized.isEmpty() ? new String[0] : normalized.split("\\s+");
        List<Entry> result = new ArrayList<>();
        int skip = page * MAX_RESULTS;
        for (Entry entry : entries.values()) {
            if (category != null && category != entry.category) continue;
            boolean match = entry.glyph.equals(query);
            if (!match) {
                match = true;
                for (String word : words) if (!entry.keywords.contains(word)) { match = false; break; }
            }
            if (match && skip-- <= 0) {
                result.add(entry);
                if (result.size() >= MAX_RESULTS) break;
            }
        }
        return Collections.unmodifiableList(result);
    }

    /** Explicit lexical suggestion, never an automatic host-editor read or stored history. */
    List<Entry> contextSuggestions(String context) {
        if (context == null || context.isEmpty() || context.length() > NextEditorSession.MAX_CONTEXT_UTF16)
            return Collections.emptyList();
        java.util.LinkedHashSet<String> tokens = new java.util.LinkedHashSet<>();
        for (String token : normalize(context).split("[^\\p{L}\\p{M}\\p{N}]+")) {
            if (token.length() >= 2 && token.length() <= 32) tokens.add(token);
            if (tokens.size() >= 16) break;
        }
        if (tokens.isEmpty()) return Collections.emptyList();
        Map<Entry, Integer> scores = new LinkedHashMap<>();
        for (Entry entry : entries.values()) {
            int score = 0;
            for (String token : tokens) if (entry.keywords.contains(token)) score += Math.min(8, token.length());
            if (score > 0) scores.put(entry, score);
        }
        List<Entry> result = new ArrayList<>(scores.keySet());
        result.sort((a, b) -> Integer.compare(scores.get(b), scores.get(a)));
        return Collections.unmodifiableList(new ArrayList<>(result.subList(0, Math.min(24, result.size()))));
    }

    private static String normalize(String text) {
        if (text == null) return "";
        // User queries are bounded by the panel; catalog annotations retain their complete words.
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).trim();
    }

    private static boolean validSequence(String glyph) {
        if (glyph.isEmpty() || glyph.length() > 64 || KeyboardCommands.isCommand(glyph)) return false;
        for (int i = 0; i < glyph.length(); i++) {
            char c = glyph.charAt(i);
            if (Character.isISOControl(c) || Character.isWhitespace(c) || c == '\ufffd') return false;
            if (Character.isHighSurrogate(c)) {
                if (++i >= glyph.length() || !Character.isLowSurrogate(glyph.charAt(i))) return false;
            } else if (Character.isLowSurrogate(c)) return false;
        }
        return true;
    }
}
