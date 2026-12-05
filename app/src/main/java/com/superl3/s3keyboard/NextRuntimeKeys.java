package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** M integration: preserve factory identity; customize layout and resolved legends outside touch/draw. */
final class NextRuntimeKeys {
    private NextRuntimeKeys() {}

    static List<KeyboardRow> rows(List<KeyboardRow> original, NextKeyMapping.Catalog catalog,
                                 NextCustomKeyStore.Document document, NextEditorSession session) {
        if (original.isEmpty() || catalog == null || document == null || session == null
                || !session.isOpen() || !session.policy.customKeys
                || !document.layouts.containsKey(catalog.scope)) return original;
        KeyboardRow bottom = original.get(original.size() - 1);
        List<String> ids = new ArrayList<>();
        for (GestureKey key : bottom.keys) ids.add(catalog.idOf(key, false));
        List<String> order = NextCustomKeyMappingResolver.resolveBottomOrder(catalog, ids, document, session);
        if (ids.equals(order)) return original;
        List<GestureKey> keys = new ArrayList<>();
        for (String id : order) {
            GestureKey key = catalog.keys().get(id);
            if (key == null || !bottom.keys.contains(key)) return original;
            keys.add(key);
        }
        if (keys.isEmpty()) return original;
        int units = 0;
        for (GestureKey key : keys) units += key.widthUnits;
        List<KeyboardRow> result = new ArrayList<>(original);
        result.set(result.size() - 1, new KeyboardRow(keys, units));
        return Collections.unmodifiableList(result);
    }

    static boolean ownsBottomOrder(NextKeyMapping.Catalog catalog, NextCustomKeyStore.Document document,
                                   NextEditorSession session) {
        return catalog != null && document != null && session != null && session.isOpen()
                && session.policy.customKeys && NextCustomKeyMappingResolver.supportedScope(catalog.scope)
                && document.layouts.containsKey(catalog.scope);
    }

    static final class Resolved {
        final GestureKey effective;
        final Map<GestureAction, NextKeyMapping.Binding> bindings;
        Resolved(GestureKey effective, Map<GestureAction, NextKeyMapping.Binding> bindings) {
            this.effective = effective;
            this.bindings = bindings;
        }
        NextKeyMapping.Binding binding(GestureAction action) {
            NextKeyMapping.Binding value = bindings.get(action);
            return value == null ? NextKeyMapping.Binding.INHERIT : value;
        }
    }

    static Resolved resolve(NextKeyMapping.Catalog catalog, GestureKey key, boolean assist,
                            NextCustomKeyStore.Document document, NextEditorSession session,
                            Function<String, String> label) {
        if (catalog == null || document == null || session == null || !session.isOpen()
                || !session.policy.customKeys || document.overrides.entries.isEmpty()) return null;
        EnumMap<GestureAction, NextKeyMapping.Binding> mapped = new EnumMap<>(GestureAction.class);
        EnumMap<GestureAction, String> values = new EnumMap<>(GestureAction.class);
        for (GestureAction action : GestureAction.values()) {
            NextKeyMapping.Binding binding = NextCustomKeyMappingResolver.effectiveBinding(
                    catalog, key, assist, action, document.overrides);
            String value = key.mappedValueFor(action);
            if (binding.kind == NextKeyMapping.Kind.DISABLED) {
                value = KeyboardCommands.CMD_NOOP;
                mapped.put(action, binding);
            } else if (binding.kind == NextKeyMapping.Kind.VALUE) {
                String resolved = NextCustomKeyMappingResolver.resolve(catalog, key, assist, action,
                        document.overrides, session);
                if (binding.value.equals(resolved)) {
                    value = resolved;
                    mapped.put(action, binding);
                }
            }
            values.put(action, value);
        }
        if (mapped.isEmpty()) return null;
        String tap = values.get(GestureAction.TAP);
        String legend = key.label;
        int icon = key.icon;
        if (mapped.containsKey(GestureAction.TAP)) {
            legend = KeyboardCommands.CMD_NOOP.equals(tap) ? "\u2014" : label.apply(tap);
            if (legend == null || legend.isEmpty()) legend = "\u2014";
            icon = KeyIcon.forCommand(tap);
        }
        GestureKey effective = new GestureKey(legend, tap, values.get(GestureAction.UP),
                values.get(GestureAction.DOWN), values.get(GestureAction.LEFT),
                values.get(GestureAction.RIGHT), values.get(GestureAction.LONG_PRESS),
                key.widthUnits, icon);
        return new Resolved(effective, Collections.unmodifiableMap(mapped));
    }
}
