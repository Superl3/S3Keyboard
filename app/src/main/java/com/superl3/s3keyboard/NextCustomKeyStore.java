package com.superl3.s3keyboard;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Bounded, versioned, theme-independent storage. Reads never modify unknown/corrupt data. */
final class NextCustomKeyStore {
    static final int MAX_JSON = 65536, MAX_KEYS = 512;
    private static final String PREFS = "newswipe_custom_keys", KEY = "document";
    private static final String SCOPE = "[a-z0-9_-]{1,48}/[a-z0-9_-]{1,48}/[a-z0-9_-]{1,48}";
    private static final Object SAVE_LOCK = new Object();
    private final SharedPreferences prefs;

    NextCustomKeyStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static final class Document {
        static final Document EMPTY = new Document(NextKeyMapping.Overrides.EMPTY, Collections.emptyMap());
        final NextKeyMapping.Overrides overrides;
        final Map<String, NextCustomKeyMappingResolver.LayoutRequest> layouts;

        Document(NextKeyMapping.Overrides overrides, Map<String, NextCustomKeyMappingResolver.LayoutRequest> layouts) {
            if (overrides == null || layouts == null || overrides.entries.size() > MAX_KEYS || layouts.size() > 32)
                throw new IllegalArgumentException("Mapping too large");
            for (Map.Entry<String, Map<GestureAction, NextKeyMapping.Binding>> entry : overrides.entries.entrySet()) {
                if (!validId(entry.getKey())) throw new IllegalArgumentException("Invalid key ID");
                for (NextKeyMapping.Binding b : entry.getValue().values())
                    if (!NextCustomKeyMappingResolver.safeValue(b)) throw new IllegalArgumentException("Invalid action");
            }
            for (Map.Entry<String, NextCustomKeyMappingResolver.LayoutRequest> entry : layouts.entrySet()) {
                String scope = entry.getKey();
                if (!validScope(scope) || entry.getValue() == null) throw new IllegalArgumentException("Invalid scope");
                for (String id : entry.getValue().order) if (!id.startsWith(scope + "/key/"))
                    throw new IllegalArgumentException("Layout scope mismatch");
            }
            this.overrides = overrides;
            this.layouts = Collections.unmodifiableMap(new LinkedHashMap<>(layouts));
        }
        Document withOverrides(NextKeyMapping.Overrides value) { return new Document(value, layouts); }
        Document withLayout(String scope, NextCustomKeyMappingResolver.LayoutRequest request) {
            Map<String, NextCustomKeyMappingResolver.LayoutRequest> next = new LinkedHashMap<>(layouts);
            if (request == null) next.remove(scope); else next.put(scope, request);
            return new Document(overrides, next);
        }
    }

    static boolean validScope(String scope) { return scope != null && scope.matches(SCOPE); }
    static boolean validId(String id) {
        return id != null && id.length() <= 240
                && id.matches(SCOPE + "/(?:key/(?:cmd-[a-z0-9_]+|text(?:-[0-9a-f]{1,6})+)/[0-9]{1,4}|assist/[a-z0-9_]+)");
    }

    String raw() {
        try { return prefs.getString(KEY, null); }
        catch (ClassCastException ex) { throw new IllegalArgumentException("Invalid stored mapping type", ex); }
    }
    Document load() { return decode(raw()); }

    /** Compare exact previously read document; don't overwrite concurrent changes or future schemas. */
    boolean save(String expectedRaw, Document next) {
        synchronized (SAVE_LOCK) {
            String current = raw();
            if (!java.util.Objects.equals(expectedRaw, current)) return false;
            decode(current);
            return prefs.edit().putString(KEY, encode(next)).commit();
        }
    }

    static Document decode(String raw) {
        if (raw == null) return Document.EMPTY;
        if (raw.length() > MAX_JSON) throw new IllegalArgumentException("Mapping document too large");
        new StrictShape(raw).check();
        try {
            org.json.JSONTokener tokener = new org.json.JSONTokener(raw);
            Object value = tokener.nextValue();
            if (!(value instanceof JSONObject) || tokener.nextClean() != 0)
                throw new IllegalArgumentException("Invalid mapping document");
            JSONObject root = (JSONObject) value;
            Object schema = root.get("schema");
            if (!(schema instanceof Integer)) throw new IllegalArgumentException("Invalid schema");
            int version = (Integer) schema;
            if (version == 0) {
                if (root.length() == 1) return Document.EMPTY;
                if (root.length() == 2 && root.has("bindings") && root.getJSONArray("bindings").length() == 0)
                    return Document.EMPTY;
                throw new IllegalArgumentException("Nonempty legacy mapping");
            }
            if (version != 1) throw new IllegalArgumentException("Unsupported mapping schema");
            fields(root, "schema", "bindings", "layouts");
            JSONArray rows = root.getJSONArray("bindings");
            if (rows.length() > MAX_KEYS) throw new IllegalArgumentException("Too many keys");
            Map<String, Map<GestureAction, NextKeyMapping.Binding>> entries = new LinkedHashMap<>();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                fields(row, "id", "gestures");
                String id = strictString(row, "id");
                if (!validId(id) || entries.containsKey(id)) throw new IllegalArgumentException("Duplicate/invalid key");
                JSONArray gestures = row.getJSONArray("gestures");
                if (gestures.length() > GestureAction.values().length) throw new IllegalArgumentException("Too many gestures");
                EnumMap<GestureAction, NextKeyMapping.Binding> map = new EnumMap<>(GestureAction.class);
                for (int j = 0; j < gestures.length(); j++) {
                    JSONObject item = gestures.getJSONObject(j);
                    String type = strictString(item, "kind");
                    GestureAction gesture = GestureAction.valueOf(strictString(item, "gesture"));
                    if (map.containsKey(gesture)) throw new IllegalArgumentException("Duplicate gesture");
                    NextKeyMapping.Binding binding;
                    switch (type) {
                        case "INHERIT":
                            fields(item, "gesture", "kind"); binding = NextKeyMapping.Binding.INHERIT; break;
                        case "DISABLED":
                            fields(item, "gesture", "kind"); binding = NextKeyMapping.Binding.DISABLED; break;
                        case "VALUE":
                            fields(item, "gesture", "kind", "value");
                            binding = NextKeyMapping.Binding.value(strictString(item, "value")); break;
                        default: throw new IllegalArgumentException("Unknown binding kind");
                    }
                    map.put(gesture, binding);
                }
                entries.put(id, map);
            }
            JSONArray layouts = root.getJSONArray("layouts");
            if (layouts.length() > 32) throw new IllegalArgumentException("Too many layouts");
            Map<String, NextCustomKeyMappingResolver.LayoutRequest> requests = new LinkedHashMap<>();
            for (int i = 0; i < layouts.length(); i++) {
                JSONObject item = layouts.getJSONObject(i);
                fields(item, "scope", "order", "hidden");
                String scope = strictString(item, "scope");
                if (requests.containsKey(scope)) throw new IllegalArgumentException("Duplicate layout");
                requests.put(scope, new NextCustomKeyMappingResolver.LayoutRequest(
                        strings(item.getJSONArray("order")), strings(item.getJSONArray("hidden"))));
            }
            return new Document(new NextKeyMapping.Overrides(1, entries), requests);
        } catch (JSONException ex) {
            throw new IllegalArgumentException("Malformed mapping document", ex);
        }
    }

    /**
     * Android JSONTokener is intentionally lenient (unquoted names, duplicate members, etc.).
     * The backup contract accepts only strict JSON objects/arrays, strings and integer schema
     * values. Bound nesting and reject duplicate decoded property names before platform parsing.
     */
    private static final class StrictShape {
        private final String raw;
        private int at;
        StrictShape(String raw) { this.raw = raw; }
        void check() {
            whitespace();
            value(0);
            whitespace();
            if (at != raw.length()) invalid();
        }
        private void whitespace() {
            while (at < raw.length()) {
                char c = raw.charAt(at);
                if (c != ' ' && c != '\t' && c != '\r' && c != '\n') break;
                at++;
            }
        }
        private boolean take(char c) {
            whitespace();
            if (at < raw.length() && raw.charAt(at) == c) { at++; return true; }
            return false;
        }
        private void expect(char c) { if (!take(c)) invalid(); }
        private void value(int depth) {
            if (depth > 12) invalid();
            whitespace();
            if (at >= raw.length()) invalid();
            char c = raw.charAt(at);
            if (c == '{') {
                at++;
                java.util.HashSet<String> fields = new java.util.HashSet<>();
                if (take('}')) return;
                do {
                    whitespace();
                    if (!fields.add(string())) invalid();
                    expect(':');
                    value(depth + 1);
                } while (take(','));
                expect('}');
            } else if (c == '[') {
                at++;
                if (take(']')) return;
                do { value(depth + 1); } while (take(','));
                expect(']');
            } else if (c == '"') {
                string();
            } else {
                // Schema numbers are integers; no booleans, floating values or null fields.
                if (c == '-') at++;
                if (at >= raw.length() || !digit(raw.charAt(at))) invalid();
                if (raw.charAt(at++) != '0') while (at < raw.length() && digit(raw.charAt(at))) at++;
            }
        }
        private static boolean digit(char c) { return c >= '0' && c <= '9'; }
        private String string() {
            if (at >= raw.length() || raw.charAt(at++) != '"') invalid();
            StringBuilder out = new StringBuilder();
            while (at < raw.length()) {
                char c = raw.charAt(at++);
                if (c == '"') return out.toString();
                if (c < 32) invalid();
                if (c != '\\') { out.append(c); continue; }
                if (at >= raw.length()) invalid();
                c = raw.charAt(at++);
                switch (c) {
                    case '"': case '\\': case '/': out.append(c); break;
                    case 'b': out.append('\b'); break;
                    case 'f': out.append('\f'); break;
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case 'u':
                        if (at + 4 > raw.length()) invalid();
                        int cp = 0;
                        for (int i = 0; i < 4; i++) {
                            char hex = raw.charAt(at++);
                            int n = hex >= '0' && hex <= '9' ? hex - '0'
                                    : hex >= 'a' && hex <= 'f' ? hex - 'a' + 10
                                    : hex >= 'A' && hex <= 'F' ? hex - 'A' + 10 : -1;
                            if (n < 0) invalid();
                            cp = (cp << 4) | n;
                        }
                        out.append((char)cp);
                        break;
                    default: invalid();
                }
            }
            invalid();
            return "";
        }
        private static void invalid() { throw new IllegalArgumentException("Malformed mapping JSON"); }
    }

    private static void fields(JSONObject object, String... expected) {
        if (object.length() != expected.length) throw new IllegalArgumentException("Unexpected schema fields");
        for (String field : expected) if (!object.has(field)) throw new IllegalArgumentException("Missing field");
    }
    private static String strictString(JSONObject object, String field) throws JSONException {
        Object value = object.get(field);
        if (!(value instanceof String)) throw new IllegalArgumentException("Expected string");
        return (String) value;
    }
    private static List<String> strings(JSONArray array) throws JSONException {
        if (array.length() > 32) throw new IllegalArgumentException("Too many layout keys");
        List<String> result = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            Object value = array.get(i);
            if (!(value instanceof String)) throw new IllegalArgumentException("Expected key ID");
            result.add((String) value);
        }
        return result;
    }

    static String encode(Document doc) {
        try {
            JSONArray rows = new JSONArray(), layouts = new JSONArray();
            for (Map.Entry<String, Map<GestureAction, NextKeyMapping.Binding>> row : doc.overrides.entries.entrySet()) {
                JSONArray gestures = new JSONArray();
                for (Map.Entry<GestureAction, NextKeyMapping.Binding> item : row.getValue().entrySet()) {
                    NextKeyMapping.Binding b = item.getValue();
                    JSONObject obj = new JSONObject().put("gesture", item.getKey().name()).put("kind", b.kind.name());
                    if (b.kind == NextKeyMapping.Kind.VALUE) obj.put("value", b.value);
                    gestures.put(obj);
                }
                rows.put(new JSONObject().put("id", row.getKey()).put("gestures", gestures));
            }
            for (Map.Entry<String, NextCustomKeyMappingResolver.LayoutRequest> entry : doc.layouts.entrySet()) {
                layouts.put(new JSONObject().put("scope", entry.getKey())
                        .put("order", new JSONArray(entry.getValue().order))
                        .put("hidden", new JSONArray(entry.getValue().hidden)));
            }
            String result = new JSONObject().put("schema", 1).put("bindings", rows).put("layouts", layouts).toString();
            if (result.length() > MAX_JSON) throw new IllegalArgumentException("Mapping document too large");
            return result;
        } catch (JSONException ex) {
            throw new IllegalArgumentException("Cannot encode mapping", ex);
        }
    }
}
