package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Semantic actions only. No editor, theme, geometry, or InputConnection authority. */
final class NextCustomKeyMappingResolver {
    enum Action {
        SPACE(KeyboardCommands.CMD_SPACE, "Space"),
        ENTER(KeyboardCommands.CMD_ENTER, "Enter"),
        NEWLINE(KeyboardCommands.CMD_NEWLINE, "New line"),
        BACKSPACE(KeyboardCommands.CMD_DELETE, "Backspace"),
        DELETE_WORD(KeyboardCommands.CMD_DELETE_WORD, "Delete word"),
        LANGUAGE(KeyboardCommands.CMD_TOGGLE_LANGUAGE, "Switch language"),
        SETTINGS(KeyboardCommands.CMD_SETTINGS, "Settings"),
        QUICK_SETTINGS(KeyboardCommands.CMD_QUICK_SETTINGS, "Quick settings"),
        OPTIONS(KeyboardCommands.CMD_OPEN_OPTIONS, "Keyboard options"),
        CLIPBOARD(KeyboardCommands.CMD_CLIPBOARD_PANEL, "Clipboard"),
        LEFT(KeyboardCommands.CMD_MOVE_LEFT, "Cursor left"),
        RIGHT(KeyboardCommands.CMD_MOVE_RIGHT, "Cursor right"),
        CORRECT_EXISTING(KeyboardCommands.CMD_CORRECT_TEXT, "Text correction and restore panel"),
        UNDO(KeyboardCommands.CMD_UNDO, "Undo"),
        EDIT(NextPanelSession.Command.OPEN_EDIT.wireId(), "Text editing panel"),
        EMOJI(NextPanelSession.Command.OPEN_EMOJI.wireId(), "Emoji panel"),
        CURRENT_WORD(KeyboardCommands.CMD_NEXT_WORD, "Correct current word"),
        SENTENCE(KeyboardCommands.CMD_NEXT_SENTENCE, "Correct sentence"),
        RESTORE_ORIGINAL(KeyboardCommands.CMD_NEXT_RESTORE, "Restore original"),
        UP(null, "Cursor up (use editing panel)"),
        DOWN(null, "Cursor down (use editing panel)");

        final String wire;
        final String label;
        Action(String wire, String label) { this.wire = wire; this.label = label; }
        boolean available() { return wire != null; }
        NextKeyMapping.Binding binding() {
            if (!available()) throw new IllegalArgumentException("Action unavailable");
            return NextKeyMapping.Binding.value(wire);
        }
        static Action forWire(String wire) {
            if (wire != null) for (Action action : values()) if (wire.equals(action.wire)) return action;
            return null;
        }
    }

    enum EnterPreset { DEFAULT, CORRECTION_SHORTCUT, EDITING_SHORTCUT }

    private NextCustomKeyMappingResolver() {}

    /** Renderer instances differ; only identical original semantic slots may share an ID. */
    static boolean sameSemantic(GestureKey a, GestureKey b) {
        if (a == null || b == null || a.widthUnits != b.widthUnits) return false;
        for (GestureAction gesture : GestureAction.values())
            if (!Objects.equals(a.mappedValueFor(gesture), b.mappedValueFor(gesture))) return false;
        return true;
    }

    static boolean supportedScope(String scope) {
        return scope != null && scope.matches("(hangul|english)/(dingul|qwerty)/(normal|search_extended|multiline_extended)");
    }

    static boolean editable(GestureKey key, GestureAction gesture, String scope) {
        if (key == null || gesture == null || !supportedScope(scope)) return false;
        // Protect composing jamo, punctuation actions, Shift, and any occupied character gesture.
        if (!KeyboardCommands.isCommand(key.tap)) {
            return scope.startsWith("english/qwerty/")
                    && key.tap != null && key.tap.matches("[a-zA-Z]")
                    && gesture == GestureAction.LONG_PRESS && key.mappedValueFor(gesture) == null;
        }
        if (KeyboardCommands.isRemoteCommand(key.tap)) return false;
        switch (key.tap) {
            case KeyboardCommands.CMD_SPACE:
            case KeyboardCommands.CMD_ENTER:
            case KeyboardCommands.CMD_DELETE:
            case KeyboardCommands.CMD_TOGGLE_LANGUAGE:
            case KeyboardCommands.CMD_SETTINGS:
            case KeyboardCommands.CMD_OPEN_OPTIONS:
                // Their essential tap remains accessible even after import/reset.
                return gesture != GestureAction.TAP;
            case KeyboardCommands.CMD_RESERVED_PHRASES:
            case KeyboardCommands.CMD_QUICK_SETTINGS:
            case KeyboardCommands.CMD_CLIPBOARD_PANEL:
            case KeyboardCommands.CMD_TOOLS:
            case KeyboardCommands.CMD_UNDO:
                return true;
            default:
                return false;
        }
    }

    static boolean safeValue(NextKeyMapping.Binding binding) {
        if (binding == null) return false;
        if (binding.kind != NextKeyMapping.Kind.VALUE) return true;
        String value = binding.value;
        if (KeyboardCommands.isCommand(value)) return Action.forWire(value) != null;
        // Explicit short literal, never captured editor text, controls or malformed Unicode.
        if (value == null || value.isEmpty() || value.length() > 64) return false;
        for (int i = 0; i < value.length();) {
            int cp = value.codePointAt(i);
            if (Character.isISOControl(cp) || Character.getType(cp) == Character.SURROGATE
                    || Character.getType(cp) == Character.FORMAT) return false;
            i += Character.charCount(cp);
        }
        return true;
    }

    static NextKeyMapping.Binding effectiveBinding(NextKeyMapping.Catalog catalog, GestureKey key,
            boolean assist, GestureAction gesture, NextKeyMapping.Overrides overrides) {
        if (catalog == null || !editable(key, gesture, catalog.scope) || overrides == null)
            return NextKeyMapping.Binding.INHERIT;
        try {
            NextKeyMapping.Binding binding = overrides.get(catalog.idOf(key, assist), gesture);
            return safeValue(binding) ? binding : NextKeyMapping.Binding.INHERIT;
        } catch (IllegalArgumentException e) {
            return NextKeyMapping.Binding.INHERIT;
        }
    }

    /** Called at resolved action, after the existing gesture/touch owner chose a key and direction. */
    static String resolve(NextKeyMapping.Catalog catalog, GestureKey key, boolean assist,
            GestureAction gesture, NextKeyMapping.Overrides overrides, NextEditorSession session) {
        if (session == null || !session.isOpen() || !session.policy.customKeys)
            return key.valueFor(gesture);
        NextKeyMapping.Binding binding = effectiveBinding(catalog, key, assist, gesture, overrides);
        if (binding.kind == NextKeyMapping.Kind.VALUE) {
            Action action = Action.forWire(binding.value);
            if ((action == Action.EDIT || action == Action.EMOJI) && !session.policy.panels)
                return key.valueFor(gesture);
            if ((action == Action.CORRECT_EXISTING || action == Action.CURRENT_WORD
                    || action == Action.SENTENCE || action == Action.RESTORE_ORIGINAL) && !session.policy.correction)
                return key.valueFor(gesture);
            return binding.value;
        }
        return binding.kind == NextKeyMapping.Kind.DISABLED ? KeyboardCommands.CMD_NOOP : key.valueFor(gesture);
    }

    static NextKeyMapping.Overrides set(NextKeyMapping.Overrides source, NextKeyMapping.Catalog catalog,
            GestureKey key, boolean assist, GestureAction gesture, NextKeyMapping.Binding binding) {
        Objects.requireNonNull(binding);
        if (!editable(key, gesture, catalog.scope) || !safeValue(binding))
            throw new IllegalArgumentException("Protected gesture or unsupported action");
        String id = catalog.idOf(key, assist);
        Map<String, Map<GestureAction, NextKeyMapping.Binding>> entries = new LinkedHashMap<>(source.entries);
        EnumMap<GestureAction, NextKeyMapping.Binding> row = new EnumMap<>(GestureAction.class);
        if (entries.containsKey(id)) row.putAll(entries.get(id));
        if (binding.kind == NextKeyMapping.Kind.INHERIT) row.remove(gesture);
        else row.put(gesture, binding);
        if (row.isEmpty()) entries.remove(id); else entries.put(id, row);
        return new NextKeyMapping.Overrides(1, entries);
    }

    /** Reject known protected gestures on import; missing/future IDs are preserved, not executed. */
    static void validateKnownMappings(NextKeyMapping.Catalog catalog, NextKeyMapping.Overrides overrides) {
        if (catalog == null || !supportedScope(catalog.scope)) return;
        Map<String, GestureKey> known = new LinkedHashMap<>(catalog.keys());
        for (LeftAssistRailItem item : LeftAssistRailItem.values()) {
            GestureKey key = item.toKey();
            known.put(catalog.idOf(key, true), key);
        }
        for (Map.Entry<String, GestureKey> entry : known.entrySet()) {
            Map<GestureAction, NextKeyMapping.Binding> bindings = overrides.entries.get(entry.getKey());
            if (bindings == null) continue;
            for (Map.Entry<GestureAction, NextKeyMapping.Binding> binding : bindings.entrySet()) {
                if (binding.getValue().kind != NextKeyMapping.Kind.INHERIT
                        && (!editable(entry.getValue(), binding.getKey(), catalog.scope)
                        || !safeValue(binding.getValue())))
                    throw new IllegalArgumentException("Protected or unavailable mapping");
            }
        }
    }

    static NextKeyMapping.Overrides resetKey(NextKeyMapping.Overrides source, String id) {
        Map<String, Map<GestureAction, NextKeyMapping.Binding>> entries = new LinkedHashMap<>(source.entries);
        entries.remove(id);
        return new NextKeyMapping.Overrides(1, entries);
    }

    static NextKeyMapping.Overrides enterPreset(NextKeyMapping.Overrides source, NextKeyMapping.Catalog catalog,
            GestureKey key, EnterPreset preset) {
        if (!KeyboardCommands.CMD_ENTER.equals(key.tap)) throw new IllegalArgumentException("Not Enter");
        NextKeyMapping.Overrides next = resetKey(source, catalog.idOf(key, false));
        if (preset == EnterPreset.CORRECTION_SHORTCUT) {
            next = set(next, catalog, key, false, GestureAction.UP, Action.CURRENT_WORD.binding());
            next = set(next, catalog, key, false, GestureAction.RIGHT, Action.SENTENCE.binding());
            return set(next, catalog, key, false, GestureAction.LEFT, Action.RESTORE_ORIGINAL.binding());
        }
        if (preset == EnterPreset.EDITING_SHORTCUT)
            return set(next, catalog, key, false, GestureAction.UP, Action.EDIT.binding());
        return next;
    }

    /** Geometry consumes only original bottom IDs and the same live policy as action resolution. */
    static List<String> resolveBottomOrder(NextKeyMapping.Catalog catalog,
            List<String> originalBottomIds, NextCustomKeyStore.Document document, NextEditorSession session) {
        if (catalog == null || !supportedScope(catalog.scope) || document == null
                || session == null || !session.isOpen() || !session.policy.customKeys)
            return Collections.unmodifiableList(new ArrayList<>(originalBottomIds));
        LayoutRequest request = document.layouts.get(catalog.scope);
        return request == null ? Collections.unmodifiableList(new ArrayList<>(originalBottomIds))
                : request.visibleOrder(originalBottomIds);
    }

    /** Geometry request only: E validates original bottom-row membership and decides layout. */
    static final class LayoutRequest {
        final List<String> order;
        final List<String> hidden;
        LayoutRequest(List<String> order, List<String> hidden) {
            if (order.size() > 32 || hidden.size() > 32
                    || new java.util.HashSet<>(order).size() != order.size()
                    || new java.util.HashSet<>(hidden).size() != hidden.size())
                throw new IllegalArgumentException("Duplicate or oversized layout");
            for (String id : order) if (!NextCustomKeyStore.validId(id))
                throw new IllegalArgumentException("Invalid layout ID");
            for (String id : hidden)
                if (!order.contains(id) || !id.matches(".+/key/cmd-reserved_phrases/[0-9]+"))
                    throw new IllegalArgumentException("Required key cannot be hidden");
            this.order = Collections.unmodifiableList(new ArrayList<>(order));
            this.hidden = Collections.unmodifiableList(new ArrayList<>(hidden));
        }
        /** Keep all current keys; unknown IDs remain persisted for future layouts. */
        List<String> visibleOrder(List<String> originalBottomIds) {
            List<String> result = new ArrayList<>();
            for (String id : order) if (originalBottomIds.contains(id) && !hidden.contains(id)) result.add(id);
            for (String id : originalBottomIds)
                if (!result.contains(id) && !hidden.contains(id)) result.add(id);
            return Collections.unmodifiableList(result);
        }
    }
}
