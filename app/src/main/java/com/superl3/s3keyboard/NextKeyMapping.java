package com.superl3.s3keyboard;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** C: identify original factory keys before customization, independent of label, theme and position. */
final class NextKeyMapping {
    static final int SCHEMA_VERSION = 1;
    enum Kind { INHERIT, DISABLED, VALUE }

    static final class Binding {
        static final Binding INHERIT = new Binding(Kind.INHERIT, null);
        static final Binding DISABLED = new Binding(Kind.DISABLED, null);
        final Kind kind;
        final String value;

        private Binding(Kind kind, String value) { this.kind = kind; this.value = value; }

        static Binding value(String value) {
            if (value == null || value.isEmpty() || value.length() > 64)
                throw new IllegalArgumentException("Invalid mapping value");
            for (int i = 0; i < value.length(); i++)
                if (Character.isISOControl(value.charAt(i))) throw new IllegalArgumentException("Control text");
            if (KeyboardCommands.isCommand(value)) {
                NextPanelSession.Command next = NextPanelSession.Command.fromWireId(value);
                if (KeyboardCommands.isRemoteCommand(value) || next == NextPanelSession.Command.INSERT_EMOJI
                        || (KeyboardCommandRouter.route(value) == KeyboardCommandRoute.NOOP && next == null))
                    throw new IllegalArgumentException("Unsupported mapping command");
            }
            return new Binding(Kind.VALUE, value);
        }
    }

    static final class Overrides {
        static final Overrides EMPTY = new Overrides(SCHEMA_VERSION, Collections.emptyMap());
        final Map<String, Map<GestureAction, Binding>> entries;

        /** Schema 0 is pre-feature empty state. Do not silently overwrite an unknown schema. */
        Overrides(int schema, Map<String, Map<GestureAction, Binding>> entries) {
            Objects.requireNonNull(entries);
            if (schema != SCHEMA_VERSION && !(schema == 0 && entries.isEmpty()))
                throw new IllegalArgumentException("Unsupported mapping schema");
            Map<String, Map<GestureAction, Binding>> copy = new LinkedHashMap<>();
            for (Map.Entry<String, Map<GestureAction, Binding>> entry : entries.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isEmpty()) throw new IllegalArgumentException("Missing key ID");
                EnumMap<GestureAction, Binding> bindings = new EnumMap<>(GestureAction.class);
                for (Map.Entry<GestureAction, Binding> binding : entry.getValue().entrySet())
                    bindings.put(Objects.requireNonNull(binding.getKey()), Objects.requireNonNull(binding.getValue()));
                copy.put(entry.getKey(), Collections.unmodifiableMap(bindings));
            }
            this.entries = Collections.unmodifiableMap(copy);
        }

        Binding get(String keyId, GestureAction gesture) {
            Map<GestureAction, Binding> byGesture = entries.get(keyId);
            if (byGesture == null || !byGesture.containsKey(gesture)) return Binding.INHERIT;
            return byGesture.get(gesture);
        }
    }

    static final class Catalog {
        final String scope;
        private final Map<GestureKey, String> ids = new IdentityHashMap<>();
        private final Map<String, GestureKey> keys = new LinkedHashMap<>();

        Catalog(String scope, List<KeyboardRow> rows) {
            if (scope == null || scope.isEmpty()) throw new IllegalArgumentException("Missing scope");
            this.scope = scope;
            Map<String, Integer> occurrences = new HashMap<>();
            for (KeyboardRow row : rows) {
                for (GestureKey key : row.keys) {
                    String base = keyBase(key);
                    Integer prior = occurrences.get(base);
                    int n = prior == null ? 0 : prior;
                    occurrences.put(base, n + 1);
                    String id = scope + "/key/" + base + "/" + n;
                    if (ids.put(key, id) != null) throw new IllegalArgumentException("Reused factory key");
                    keys.put(id, key);
                }
            }
        }

        Map<String, GestureKey> keys() { return Collections.unmodifiableMap(keys); }

        String idOf(GestureKey key, boolean leftAssist) {
            String id = ids.get(key);
            if (id != null) return id;
            if (leftAssist) {
                for (LeftAssistRailItem item : LeftAssistRailItem.values())
                    if (item.tapCommand.equals(key.tap))
                        return scope + "/assist/" + item.name().toLowerCase(Locale.ROOT);
            }
            throw new IllegalArgumentException("Key not in factory catalog");
        }

        String resolve(GestureKey key, boolean leftAssist, GestureAction gesture, Overrides overrides,
                       NextEditorSession session) {
            String id = idOf(key, leftAssist);
            Binding binding = overrides == null || session == null || !session.isOpen()
                    || !session.policy.customKeys ? Binding.INHERIT : overrides.get(id, gesture);
            if (binding.kind == Kind.DISABLED) return KeyboardCommands.CMD_NOOP;
            if (binding.kind == Kind.VALUE) return binding.value;
            return key.valueFor(gesture);
        }
    }

    static String scope(KeyboardSettings settings, KeyboardSurface surface, KeyboardLayoutProfiles profiles) {
        if (settings.remoteModeEnabled) return "remote/qwerty";
        return settings.keyboardMode.preferenceValue + "/" + profiles.activeFor(settings.keyboardMode).preferenceValue
                + "/" + surface.name().toLowerCase(Locale.ROOT);
    }

    private static String keyBase(GestureKey key) {
        String tap = key.tap == null ? "" : key.tap;
        if (tap.isEmpty()) throw new IllegalArgumentException("Factory key requires original tap identity");
        if (KeyboardCommands.isCommand(tap)) return "cmd-" + tap.substring(2, tap.length() - 2);
        StringBuilder out = new StringBuilder("text");
        for (int i = 0; i < tap.length();) {
            int cp = tap.codePointAt(i);
            out.append('-').append(Integer.toHexString(cp));
            i += Character.charCount(cp);
        }
        return out.toString();
    }
}
