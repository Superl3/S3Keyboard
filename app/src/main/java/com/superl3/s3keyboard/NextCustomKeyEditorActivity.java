package com.superl3.s3keyboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** C-owned draft editor. M registers the Activity and refreshes the service after RESULT_OK. */
public final class NextCustomKeyEditorActivity extends Activity {
    private static final int IMPORT = 710, EXPORT = 711;
    private static final KeyboardSurface[] SURFACES = { KeyboardSurface.NORMAL,
            KeyboardSurface.SEARCH_EXTENDED, KeyboardSurface.MULTILINE_EXTENDED };
    private NextCustomKeyStore store;
    private String originalRaw;
    private NextCustomKeyStore.Document draft;
    private KeyboardSettings base;
    private KeyboardLayoutProfiles profiles;
    private KeyboardMode mode;
    private KeyboardSurface surface = KeyboardSurface.NORMAL;
    private KeyboardLayoutProfile profile;
    private NextKeyMapping.Catalog catalog;
    private List<KeyboardRow> factoryRows;
    private final Map<String, GestureKey> keys = new LinkedHashMap<>();
    private final Map<String, RectF> bounds = new LinkedHashMap<>();
    private List<String> ids = Collections.emptyList();
    private String selected;
    private GestureAction gesture = GestureAction.TAP;
    private HangulKeyboardView preview;
    private final NextEditorSession previewSession = new NextEditorSession(NextEditorSession.Policy.from(
            EditorInputPolicy.DEFAULT, android.text.InputType.TYPE_CLASS_TEXT, 0, false, false));
    private PreviewOverlay overlay;
    private Spinner keyPicker;
    private LinearLayout inspector, layoutPanel;
    private TextView status;
    private boolean syncing, readable = true;
    private String exporting;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (getActionBar() != null) getActionBar().hide();
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        store = new NextCustomKeyStore(this);
        base = KeyboardPreferences.load(this);
        base = base.withRemoteOptions(false, base.remoteKeyPreset, base.remoteImeShortcut)
                .withRuntimeNumberRowForced(false);
        profiles = KeyboardPreferences.loadLayoutProfiles(this);
        mode = base.keyboardMode;
        profile = profiles.activeFor(mode);
        try {
            originalRaw = store.raw();
            draft = NextCustomKeyStore.decode(originalRaw);
            if (state != null && state.containsKey("draft") && Objects.equals(originalRaw, state.getString("original"))) {
                draft = NextCustomKeyStore.decode(state.getString("draft"));
                mode = KeyboardMode.valueOf(state.getString("mode", mode.name()));
                profile = KeyboardLayoutProfile.valueOf(state.getString("profile", profile.name()));
                surface = KeyboardSurface.valueOf(state.getString("surface", surface.name()));
                selected = state.getString("selected");
                gesture = GestureAction.valueOf(state.getString("gesture", gesture.name()));
            }
        } catch (IllegalArgumentException ex) {
            readable = false;
            draft = NextCustomKeyStore.Document.EMPTY;
        }
        build();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (readable) {
            state.putString("original", originalRaw);
            state.putString("draft", NextCustomKeyStore.encode(draft));
            state.putString("mode", mode.name());
            state.putString("profile", profile.name());
            state.putString("surface", surface.name());
            state.putString("selected", selected);
            state.putString("gesture", gesture.name());
        }
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private String s(int res) { return getString(res); }
    private LinearLayout column() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }
    private LinearLayout row() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.HORIZONTAL);
        return v;
    }
    private TextView text(String value, boolean secondary) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(secondary ? 13 : 16);
        t.setPadding(0, dp(5), 0, dp(5));
        SettingsViewStyler.label(t, this, secondary);
        return t;
    }
    private Button button(String value, boolean selectedState, Runnable click) {
        Button b = new Button(this);
        b.setText(value);
        SettingsViewStyler.button(b, this, selectedState);
        b.setPadding(dp(6), dp(4), dp(6), dp(4));
        b.setMinimumWidth(0);
        b.setOnClickListener(v -> click.run());
        return b;
    }
    private void addButton(LinearLayout row, Button b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(dp(2), dp(3), dp(2), dp(3));
        row.addView(b, lp);
    }
    private Spinner spinner(String[] labels, int initial, java.util.function.IntConsumer changed) {
        Spinner sp = new Spinner(this);
        sp.setAdapter(new SettingsArrayAdapter<>(this, labels));
        SettingsViewStyler.spinner(sp, this);
        sp.setSelection(Math.max(0, initial));
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!syncing) changed.accept(position);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        return sp;
    }

    private void build() {
        SettingsUiPalette ui = SettingsUiPalette.from(this);
        LinearLayout root = column();
        root.setBackgroundColor(ui.background);
        root.setPadding(dp(12), dp(8), dp(12), dp(8));
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(dp(12) + insets.getSystemWindowInsetLeft(),
                    dp(8) + insets.getSystemWindowInsetTop(),
                    dp(12) + insets.getSystemWindowInsetRight(),
                    dp(8) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        TextView heading = text(s(R.string.newswipe_key_title), false);
        heading.setTextSize(22);
        root.addView(heading);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout content = column();
        scroll.addView(content);
        status = text("", true);
        content.addView(status);
        if (!readable) {
            status.setText(R.string.newswipe_key_unreadable);
            root.addView(button(s(android.R.string.cancel), false, this::finish));
            setContentView(root);
            return;
        }
        content.addView(text(s(R.string.newswipe_key_preview_help), true));
        LinearLayout selectors = row();
        Spinner modes = spinner(new String[]{s(R.string.keyboard_mode_hangul), s(R.string.keyboard_mode_english)},
                mode.ordinal(), i -> {
                    KeyboardMode next = KeyboardMode.values()[i];
                    if (next != mode) { mode = next; profile = profiles.activeFor(mode); rebuild(); }
                });
        selectors.addView(modes, new LinearLayout.LayoutParams(0, -2, 1));
        Spinner layouts = spinner(new String[]{"Dingul", "QWERTY"}, profile.ordinal(), i -> {
            KeyboardLayoutProfile next = KeyboardLayoutProfile.values()[i];
            if (next != profile) { profile = next; rebuild(); }
        });
        modes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                KeyboardMode next = KeyboardMode.values()[position];
                if (next == mode) return;
                mode = next;
                profile = profiles.activeFor(mode);
                layouts.setSelection(profile.ordinal());
                rebuild();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        selectors.addView(layouts, new LinearLayout.LayoutParams(0, -2, 1));
        content.addView(selectors);
        content.addView(spinner(getResources().getStringArray(R.array.newswipe_key_surfaces),
                java.util.Arrays.asList(SURFACES).indexOf(surface), i -> {
                    if (surface != SURFACES[i]) { surface = SURFACES[i]; rebuild(); }
                }));
        FrameLayout frame = new FrameLayout(this);
        preview = new HangulKeyboardView(this, true);
        preview.setPreviewErgonomicsEnabled(true);
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        preview.setFocusable(false);
        frame.addView(preview, new FrameLayout.LayoutParams(-1, -2));
        overlay = new PreviewOverlay();
        frame.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        preview.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> refreshPreview());
        content.addView(frame, new LinearLayout.LayoutParams(-1, -2));
        content.addView(text(s(R.string.newswipe_key_accessible_picker), true));
        keyPicker = new Spinner(this);
        SettingsViewStyler.spinner(keyPicker, this);
        content.addView(keyPicker);
        keyPicker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                if (!syncing && position >= 0 && position < ids.size()
                        && !Objects.equals(selected, ids.get(position))) select(ids.get(position));
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        inspector = column();
        content.addView(inspector);
        layoutPanel = column();
        content.addView(layoutPanel);

        LinearLayout file = row();
        addButton(file, button(s(R.string.newswipe_key_import), false, () -> openDocument(false)));
        addButton(file, button(s(R.string.newswipe_key_export), false, () -> openDocument(true)));
        content.addView(file);
        content.addView(button(s(R.string.newswipe_key_reset_all), false,
                () -> confirm(R.string.newswipe_key_reset_all, () -> {
                    draft = NextCustomKeyStore.Document.EMPTY; updateDraftPreview(); refreshControls();
                })));
        LinearLayout actions = row();
        addButton(actions, button(s(android.R.string.cancel), false, this::finish));
        addButton(actions, button(s(R.string.newswipe_key_apply), true, this::apply));
        root.addView(actions);
        setContentView(root);
        rebuild();
    }

    private void rebuild() {
        KeyboardLayoutProfiles effective = (mode == KeyboardMode.HANGUL
                ? profiles.withHangulLayout(profile) : profiles.withEnglishLayout(profile))
                .effectiveForOneFingerInput(KeyboardPreferences.loadSingleTapCommitModeEnabled(this));
        KeyboardSettings settings = base.withKeyboardMode(mode);
        factoryRows = KeyboardLayoutFactory.build(settings, surface, effective);
        catalog = new NextKeyMapping.Catalog(NextKeyMapping.scope(settings, surface, effective), factoryRows);
        keys.clear();
        keys.putAll(catalog.keys());
        bounds.clear();
        preview.setSettings(settings);
        preview.setLayoutProfiles(effective);
        preview.setKeyboardSurface(surface);
        updateDraftPreview();
        refreshControls();
    }

    private void updateDraftPreview() {
        if (preview == null || catalog == null) return;
        preview.setNextKeyMapping(draft, previewSession);
        preview.post(this::refreshPreview);
    }

    /** The preview owns different factory instances. Match only the verified resolved sequence,
     * never labels, theme overrides, coordinates, or a guessed duplicate occurrence. */
    private void refreshPreview() {
        if (catalog == null) return;
        List<GestureKey> originals = new ArrayList<>();
        List<String> originalIds = new ArrayList<>();
        for (KeyboardRow row : NextRuntimeKeys.rows(factoryRows, catalog, draft, previewSession)) {
            for (GestureKey key : row.keys) {
                originals.add(key); originalIds.add(catalog.idOf(key, false));
            }
        }
        Map<String, RectF> matched = new LinkedHashMap<>();
        Map<String, GestureKey> matchedKeys = new LinkedHashMap<>(catalog.keys());
        int index = 0;
        for (HangulKeyboardView.KeySlot slot : preview.accessibilityKeySlots()) {
            String id;
            if (slot.edgeRailDirection < 0) {
                try { id = catalog.idOf(slot.key, true); }
                catch (IllegalArgumentException ex) { invalidatePreview(); return; }
                matchedKeys.put(id, slot.key);
            } else {
                if (index >= originals.size() || !NextCustomKeyMappingResolver.sameSemantic(originals.get(index), slot.key)) {
                    invalidatePreview(); return;
                }
                id = originalIds.get(index++);
            }
            if (matched.put(id, new RectF(slot.visualBounds())) != null) {
                invalidatePreview(); return;
            }
        }
        if (index != originals.size()) { invalidatePreview(); return; }
        boolean keysChanged = !keys.keySet().equals(matchedKeys.keySet());
        keys.clear(); keys.putAll(matchedKeys);
        bounds.clear(); bounds.putAll(matched);
        if (keysChanged) refreshControls();
        status.setText(getString(R.string.newswipe_key_draft_count, draft.overrides.entries.size()));
        overlay.invalidate();
    }

    private void invalidatePreview() {
        bounds.clear();
        overlay.invalidate();
        // Picker still uses the original factory catalog. No potentially wrong visual hit.
        status.setText(R.string.newswipe_key_preview_mismatch);
    }

    private String name(GestureKey key) {
        NextCustomKeyMappingResolver.Action action = NextCustomKeyMappingResolver.Action.forWire(key.tap);
        if (action != null) return actionLabel(action);
        return key.label == null || key.label.isEmpty() ? key.tap : key.label;
    }
    private String actionLabel(NextCustomKeyMappingResolver.Action action) {
        String[] labels = getResources().getStringArray(R.array.newswipe_key_actions);
        return labels.length == NextCustomKeyMappingResolver.Action.values().length
                ? labels[action.ordinal()] : action.label;
    }
    private String describe(String wire) {
        if (wire == null || wire.isEmpty() || KeyboardCommands.CMD_NOOP.equals(wire))
            return s(R.string.newswipe_key_none);
        NextCustomKeyMappingResolver.Action action = NextCustomKeyMappingResolver.Action.forWire(wire);
        return action == null ? wire : actionLabel(action);
    }
    private boolean modified(String id) {
        Map<GestureAction, NextKeyMapping.Binding> map = draft.overrides.entries.get(id);
        if (map == null) return false;
        for (NextKeyMapping.Binding b : map.values()) if (b.kind != NextKeyMapping.Kind.INHERIT) return true;
        return false;
    }
    private void select(String id) {
        selected = id;
        refreshControls();
    }
    private void refreshControls() {
        if (catalog == null) return;
        ids = new ArrayList<>(keys.keySet());
        if (!keys.containsKey(selected)) {
            selected = null;
            for (String id : ids) if (KeyboardCommands.CMD_ENTER.equals(keys.get(id).tap)) { selected=id; break; }
            if (selected == null && !ids.isEmpty()) selected=ids.get(0);
        }
        List<String> labels = new ArrayList<>();
        for (String id : ids) labels.add(name(keys.get(id)) + "  " + id.substring(id.lastIndexOf('/')+1)
                + (modified(id) ? " *" : ""));
        syncing = true;
        keyPicker.setAdapter(new SettingsArrayAdapter<>(this, labels.toArray(new String[0])));
        if (selected != null) keyPicker.setSelection(ids.indexOf(selected));
        syncing = false;
        status.setText(bounds.isEmpty() ? getString(R.string.newswipe_key_preview_mismatch)
                : getString(R.string.newswipe_key_draft_count, draft.overrides.entries.size()));
        refreshInspector();
        refreshLayoutPanel();
        overlay.invalidate();
    }
    private void refreshInspector() {
        inspector.removeAllViews();
        GestureKey key = keys.get(selected);
        if (key == null) return;
        inspector.addView(text(name(key) + (modified(selected) ? " *" : ""), false));
        String[] directions = getResources().getStringArray(R.array.newswipe_key_directions);
        for (int i = 0; i < GestureAction.values().length; i += 2) {
            LinearLayout row = row();
            for (int j = i; j < i+2; j++) {
                GestureAction action = GestureAction.values()[j];
                NextKeyMapping.Binding b = NextCustomKeyMappingResolver.effectiveBinding(catalog, key,
                        selected.contains("/assist/"), action, draft.overrides);
                String summary = b.kind == NextKeyMapping.Kind.DISABLED ? s(R.string.newswipe_key_none)
                        : describe(b.kind == NextKeyMapping.Kind.VALUE ? b.value : key.valueFor(action));
                Button item = button(directions[j] + "\n" + summary
                        + (b.kind == NextKeyMapping.Kind.INHERIT ? "" : " *"), action == gesture, () -> {
                    gesture = action;
                    refreshInspector();
                });
                addButton(row, item);
            }
            inspector.addView(row);
        }
        boolean editable = NextCustomKeyMappingResolver.editable(key, gesture, catalog.scope);
        if (editable) {
            inspector.addView(button(s(R.string.newswipe_key_assign), true, this::chooseAction));
        } else inspector.addView(text(s(R.string.newswipe_key_protected), true));
        if (KeyboardCommands.CMD_ENTER.equals(key.tap) && !selected.contains("/assist/")) {
            inspector.addView(button(s(R.string.newswipe_key_presets), false, () ->
                    new AlertDialog.Builder(this).setTitle(R.string.newswipe_key_presets)
                            .setItems(getResources().getStringArray(R.array.newswipe_key_preset_labels), (d,i) ->
                                change(() -> draft.withOverrides(NextCustomKeyMappingResolver.enterPreset(
                                        draft.overrides, catalog, key,
                                        NextCustomKeyMappingResolver.EnterPreset.values()[i])))).show()));
        }
        inspector.addView(button(s(R.string.newswipe_key_reset_key), false, () ->
                change(() -> draft.withOverrides(NextCustomKeyMappingResolver.resetKey(draft.overrides, selected)))));
    }

    private interface Change { NextCustomKeyStore.Document run(); }
    private void change(Change change) {
        try {
            NextCustomKeyStore.Document next = change.run();
            NextCustomKeyStore.encode(next); // enforce total size before modifying draft
            draft = next;
            updateDraftPreview();
            refreshControls();
        } catch (IllegalArgumentException ex) { message(R.string.newswipe_key_invalid); }
    }
    private void assign(NextKeyMapping.Binding binding) {
        GestureKey key = keys.get(selected);
        change(() -> draft.withOverrides(NextCustomKeyMappingResolver.set(draft.overrides,
                catalog, key, selected.contains("/assist/"), gesture, binding)));
    }
    private void chooseAction() {
        List<String> labels = new ArrayList<>();
        labels.add(s(R.string.newswipe_key_inherit));
        labels.add(s(R.string.newswipe_key_none));
        for (NextCustomKeyMappingResolver.Action action : NextCustomKeyMappingResolver.Action.values())
            labels.add(actionLabel(action) + (action.available() ? "" : " (" + s(R.string.newswipe_key_unavailable) + ")"));
        labels.add(s(R.string.newswipe_key_literal));
        new AlertDialog.Builder(this).setTitle(R.string.newswipe_key_assign)
                .setItems(labels.toArray(new String[0]), (d,i) -> {
                    if (i == 0) assign(NextKeyMapping.Binding.INHERIT);
                    else if (i == 1) assign(NextKeyMapping.Binding.DISABLED);
                    else if (i == labels.size()-1) literal();
                    else {
                        NextCustomKeyMappingResolver.Action action = NextCustomKeyMappingResolver.Action.values()[i-2];
                        if (action.available()) assign(action.binding());
                        else message(R.string.newswipe_key_unavailable);
                    }
                }).show();
    }
    private void literal() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setSingleLine(true);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(64)});
        SettingsViewStyler.editText(input, this);
        new AlertDialog.Builder(this).setTitle(R.string.newswipe_key_literal)
                .setView(input).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d,i) -> {
                    String value = input.getText().toString();
                    if (KeyboardCommands.isCommand(value)) { message(R.string.newswipe_key_invalid); return; }
                    try { assign(NextKeyMapping.Binding.value(value)); }
                    catch (IllegalArgumentException ex) { message(R.string.newswipe_key_invalid); }
                }).show();
    }

    private void refreshLayoutPanel() {
        layoutPanel.removeAllViews();
        layoutPanel.addView(text(s(R.string.newswipe_key_order), false));
        layoutPanel.addView(text(s(R.string.newswipe_key_order_help), true));
        List<String> bottom = new ArrayList<>();
        for (GestureKey key : factoryRows.get(factoryRows.size()-1).keys) bottom.add(catalog.idOf(key, false));
        NextCustomKeyMappingResolver.LayoutRequest request = draft.layouts.get(catalog.scope);
        List<String> order = new ArrayList<>();
        List<String> hidden = new ArrayList<>();
        if (request != null) {
            order.addAll(request.order);
            hidden.addAll(request.hidden);
        }
        for (String id : bottom) if (!order.contains(id)) order.add(id);
        List<String> visibleKnown = new ArrayList<>();
        for (String id : order) if (bottom.contains(id)) visibleKnown.add(id);
        for (String id : visibleKnown) {
            LinearLayout line = row();
            TextView label = text(name(keys.get(id)) + (hidden.contains(id) ? " (" + s(R.string.newswipe_key_hidden) + ")" : ""), false);
            line.addView(label, new LinearLayout.LayoutParams(0, -2, 2));
            for (int delta : new int[]{-1,1}) {
                Button move = button(delta < 0 ? "\u2191" : "\u2193", false, () -> {
                    int index = visibleKnown.indexOf(id), other = index + delta;
                    if (other < 0 || other >= visibleKnown.size()) return;
                    Collections.swap(order, order.indexOf(id), order.indexOf(visibleKnown.get(other)));
                    saveLayout(order, hidden);
                });
                move.setContentDescription(name(keys.get(id)) + " " + s(delta < 0 ? R.string.newswipe_key_move_up : R.string.newswipe_key_move_down));
                move.setEnabled(delta < 0 ? visibleKnown.indexOf(id)>0 : visibleKnown.indexOf(id)<visibleKnown.size()-1);
                addButton(line, move);
            }
            if (KeyboardCommands.CMD_RESERVED_PHRASES.equals(keys.get(id).tap)) {
                addButton(line, button(s(hidden.contains(id) ? R.string.newswipe_key_show : R.string.newswipe_key_hide),
                        false, () -> { if (!hidden.remove(id)) hidden.add(id); saveLayout(order, hidden); }));
            }
            layoutPanel.addView(line);
        }
        layoutPanel.addView(button(s(R.string.newswipe_key_reset_order), false,
                () -> change(() -> draft.withLayout(catalog.scope, null))));
    }
    private void saveLayout(List<String> order, List<String> hidden) {
        change(() -> draft.withLayout(catalog.scope, new NextCustomKeyMappingResolver.LayoutRequest(order, hidden)));
    }

    private void confirm(int title, Runnable action) {
        new AlertDialog.Builder(this).setTitle(title).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d,i) -> action.run()).show();
    }
    private void message(int id) { Toast.makeText(this, id, Toast.LENGTH_LONG).show(); }
    // Validate current factory identities in every supported scope, not only the visible tab.
    // Unknown IDs remain in the document so temporarily absent keys recover their mappings.
    private void validateDraft(NextCustomKeyStore.Document document) {
        for (KeyboardMode m : KeyboardMode.values()) {
            for (KeyboardLayoutProfile layout : KeyboardLayoutProfile.values()) {
                KeyboardLayoutProfiles effective = (m == KeyboardMode.HANGUL
                        ? profiles.withHangulLayout(layout) : profiles.withEnglishLayout(layout))
                        .effectiveForOneFingerInput(KeyboardPreferences.loadSingleTapCommitModeEnabled(this));
                for (KeyboardSurface current : SURFACES) {
                    for (boolean numberRow : new boolean[]{false, true}) {
                        KeyboardSettings settings = base.withKeyboardMode(m).withNumberRow(numberRow);
                        NextKeyMapping.Catalog original = new NextKeyMapping.Catalog(
                                NextKeyMapping.scope(settings, current, effective),
                                KeyboardLayoutFactory.build(settings, current, effective));
                        NextCustomKeyMappingResolver.validateKnownMappings(original, document.overrides);
                    }
                }
            }
        }
    }

    private void apply() {
        try {
            validateDraft(draft);
            if (store.save(originalRaw, draft)) { setResult(RESULT_OK); finish(); }
            else message(R.string.newswipe_key_conflict);
        } catch (IllegalArgumentException ex) { message(R.string.newswipe_key_invalid); }
    }

    private void openDocument(boolean export) {
        try {
            Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType(export ? "application/json" : "*/*");
            if (export) {
                exporting = NextCustomKeyStore.encode(draft);
                intent.putExtra(Intent.EXTRA_TITLE, "s3-key-actions.json");
            }
            startActivityForResult(intent, export ? EXPORT : IMPORT);
        } catch (RuntimeException ex) { message(R.string.newswipe_key_io_error); }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (request == IMPORT) {
                byte[] buffer = new byte[4096];
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try (InputStream stream = getContentResolver().openInputStream(uri)) {
                    if (stream == null) throw new java.io.IOException();
                    int count;
                    while ((count = stream.read(buffer)) != -1) {
                        if (bytes.size()+count > NextCustomKeyStore.MAX_JSON*4) throw new java.io.IOException();
                        bytes.write(buffer,0,count);
                    }
                }
                String raw = StandardCharsets.UTF_8.newDecoder()
                        .decode(java.nio.ByteBuffer.wrap(bytes.toByteArray())).toString();
                NextCustomKeyStore.Document imported = NextCustomKeyStore.decode(raw);
                validateDraft(imported);
                confirm(R.string.newswipe_key_import_confirm, () -> change(() -> imported));
            } else if (request == EXPORT) {
                String json = exporting == null ? NextCustomKeyStore.encode(draft) : exporting;
                try (OutputStream stream = getContentResolver().openOutputStream(uri, "wt")) {
                    if (stream == null) throw new java.io.IOException();
                    stream.write(json.getBytes(StandardCharsets.UTF_8));
                }
                exporting = null;
                message(R.string.newswipe_key_exported);
            }
        } catch (java.io.IOException | RuntimeException ex) { message(R.string.newswipe_key_io_error); }
    }

    /** Only preview selection. No IME dispatch, no InputConnection, no learning. */
    private final class PreviewOverlay extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF drawBounds = new RectF();
        private float downX, downY;
        PreviewOverlay() {
            super(NextCustomKeyEditorActivity.this);
            setClickable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            for (Map.Entry<String,RectF> e : bounds.entrySet()) {
                boolean chosen = e.getKey().equals(selected), changed = modified(e.getKey());
                if (!chosen && !changed) continue;
                RectF r = drawBounds;
                r.set(e.getValue());
                r.inset(dp(1), dp(1));
                if (r.width() <= 0 || r.height() <= 0) continue;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(chosen ? 3 : 2));
                paint.setColor(chosen ? 0xFFFFC857 : 0xFF53D6C7);
                c.drawRoundRect(r, dp(6), dp(6), paint);
                if (changed) {
                    paint.setStyle(Paint.Style.FILL);
                    c.drawCircle(r.right-dp(5), r.top+dp(5), dp(3), paint);
                }
            }
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked()==MotionEvent.ACTION_DOWN) {
                downX=event.getX(); downY=event.getY(); return true;
            }
            if (event.getActionMasked()==MotionEvent.ACTION_UP) {
                if (Math.hypot(event.getX()-downX,event.getY()-downY) < dp(20)) {
                    for (Map.Entry<String,RectF> e : bounds.entrySet())
                        if (e.getValue().contains(event.getX(), event.getY())) {
                            select(e.getKey()); performClick(); break;
                        }
                }
                return true;
            }
            return true;
        }
        @Override public boolean performClick() { super.performClick(); return true; }
    }
}
