package com.superl3.s3keyboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Dedicated screen-profile editor. Saves only explicit screen overrides, not legacy settings. */
final class NextScreenLayoutEditor {
    // Representative usable windows, not device model profiles. Runtime receives measured dimensions.
    private static final int[][] WINDOWS_DP = {
            {360,800}, {560,360}, {700,900}, {800,540}, {900,1200}, {1100,720}
    };
    private static final int[] WINDOW_LABELS = {
            R.string.next_layout_compact_portrait, R.string.next_layout_compact_landscape,
            R.string.next_layout_medium_portrait, R.string.next_layout_medium_landscape,
            R.string.next_layout_expanded_portrait, R.string.next_layout_expanded_landscape
    };
    private static final int[] MODE_LABELS = {
            R.string.next_layout_full, R.string.next_layout_left, R.string.next_layout_right,
            R.string.next_layout_balanced, R.string.next_layout_split
    };

    static void show(Activity activity, KeyboardSettings settings, KeyboardLayoutProfiles profiles) {
        if (settings.remoteModeEnabled) {
            Toast.makeText(activity, R.string.next_layout_remote_disabled, Toast.LENGTH_LONG).show();
            return;
        }
        final NextScreenLayoutProfiles store;
        try {
            store = NextScreenLayoutProfiles.load(activity);
        } catch (RuntimeException error) {
            // Fail closed on unknown storage. Never replace newer or corrupt bytes with empty.
            Toast.makeText(activity, R.string.next_layout_storage_error, Toast.LENGTH_LONG).show();
            return;
        }
        String[] labels = new String[WINDOW_LABELS.length];
        for (int i = 0; i < labels.length; i++) labels[i] = activity.getString(WINDOW_LABELS[i]);
        new AlertDialog.Builder(activity).setTitle(R.string.next_layout_choose_window)
                .setItems(labels, (dialog, which) ->
                        new NextScreenLayoutEditor(activity, settings, profiles, store, which).open())
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private final Activity activity;
    private final KeyboardSettings legacy;
    private final KeyboardLayoutProfiles layouts;
    private final NextScreenLayoutProfiles store;
    private final KeyboardErgonomicsOptions ergonomics;
    private final NextViewport.Profile profile;
    private final int widthDp, heightDp;
    private final float density;
    private final int windowIndex;
    private final NextScreenLayoutProfiles.Spec original;
    private final List<String> order = new ArrayList<>();
    private final List<String> unavailableIds = new ArrayList<>();
    private final List<GestureKey> bottomKeys = new ArrayList<>();
    private final NextKeyMapping.Catalog catalog;
    private final int[] values;
    private NextScreenLayoutProfiles.Mode mode;
    private boolean numberRow, cursorPad, orderEdited;
    private GeometryPreview preview;
    private TextView status;
    private LinearLayout orderPanel;

    private NextScreenLayoutEditor(Activity activity, KeyboardSettings legacy,
            KeyboardLayoutProfiles layouts, NextScreenLayoutProfiles store, int windowIndex) {
        this.activity = activity;
        this.legacy = legacy;
        this.layouts = layouts;
        this.store = store;
        this.windowIndex = windowIndex;
        ergonomics = KeyboardPreferences.loadErgonomicsOptions(activity);
        density = activity.getResources().getDisplayMetrics().density;
        widthDp = WINDOWS_DP[windowIndex][0];
        heightDp = WINDOWS_DP[windowIndex][1];
        String scope = NextKeyMapping.scope(legacy, KeyboardSurface.NORMAL, layouts);
        profile = viewport(legacy.measuredHeightDp()).profile(scope);
        original = store.get(profile);
        NextScreenLayoutProfiles.Spec s = original == null
                ? NextScreenLayoutProfiles.Spec.fromLegacy(legacy) : original;
        mode = s.mode; numberRow = s.numberRow; cursorPad = s.cursorPad;
        values = new int[]{s.heightDp, s.leftDp, s.rightDp, s.keyGapDp, s.rowGapDp,
                s.functionPercent, s.topDp, s.bottomDp, s.bottomRowGapDp, s.numberGapDp,
                s.specialGapDp, s.dingulSpecialPercent, s.widthPercent, s.splitGapDp};

        List<KeyboardRow> rows = KeyboardLayoutFactory.build(s.apply(legacy), KeyboardSurface.NORMAL, layouts);
        catalog = new NextKeyMapping.Catalog(scope, rows);
        bottomKeys.addAll(rows.get(rows.size() - 1).keys);
        for (String id : s.bottomOrder) {
            if (bottomKeys.contains(catalog.keys().get(id))) order.add(id);
            else unavailableIds.add(id);
        }
        for (GestureKey key : bottomKeys) {
            String id = catalog.idOf(key, false);
            if (!order.contains(id)) order.add(id);
        }
    }

    private NextViewport.Viewport viewport(int keyboardDp) {
        return NextViewportResolver.viewport(1, Math.max(1, Math.round(widthDp * density)),
                Math.max(1, Math.round(heightDp * density)), Math.max(1, Math.round(widthDp * density)),
                Math.max(1, Math.round(Math.min(heightDp, keyboardDp) * density)), density);
    }

    private NextScreenLayoutProfiles.Spec draft() {
        List<String> saved = new ArrayList<>();
        if (orderEdited) {
            saved.addAll(order);
            saved.addAll(unavailableIds);
        } else if (original != null) {
            saved.addAll(original.bottomOrder);
        }
        return new NextScreenLayoutProfiles.Spec(mode, values[0], values[1], values[2], values[3], values[4],
                values[5], values[6], values[7], values[8], values[9], values[10], values[11], values[12],
                values[13], numberRow, cursorPad, saved);
    }

    private void open() {
        SettingsUiPalette palette = SettingsUiPalette.from(activity);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(12), dp(16), dp(12));
        content.setBackgroundColor(palette.surface);
        String language = activity.getString(legacy.keyboardMode.labelResId());
        String layout = activity.getString(layouts.activeFor(legacy.keyboardMode).labelResId());
        addText(content, language + " / " + layout, false);
        addText(content, activity.getString(WINDOW_LABELS[windowIndex]) + " (" + widthDp + " x "
                + heightDp + " dp)", true);
        addText(content, activity.getString(R.string.next_layout_preview_help), true);
        preview = new GeometryPreview(activity);
        content.addView(preview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(180)));
        status = addText(content, "", true);

        String[] modes = new String[MODE_LABELS.length];
        for (int i = 0; i < modes.length; i++) modes[i] = activity.getString(MODE_LABELS[i]);
        Spinner modeSpinner = new Spinner(activity);
        modeSpinner.setAdapter(new SettingsArrayAdapter<>(activity, modes));
        SettingsViewStyler.spinner(modeSpinner, activity);
        modeSpinner.setSelection(mode.ordinal());
        content.addView(modeSpinner);
        modeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                mode = NextScreenLayoutProfiles.Mode.values()[position];
                refresh();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        addSlider(content, R.string.next_layout_height, 0, 150, 430, "dp");
        addSlider(content, R.string.next_layout_left_margin, 1, 0, 64, "dp");
        addSlider(content, R.string.next_layout_right_margin, 2, 0, 64, "dp");
        addSlider(content, R.string.next_layout_key_gap, 3, 0, 18, "dp");
        addSlider(content, R.string.next_layout_row_gap, 4, 0, 20, "dp");
        addSlider(content, R.string.next_layout_function_width, 5, 50, 150, "%");
        addSlider(content, R.string.next_layout_top_padding, 6, 0, 24, "dp");
        addSlider(content, R.string.next_layout_bottom_padding, 7, 0, 24, "dp");
        addSlider(content, R.string.next_layout_bottom_gap, 8, 0, 24, "dp");
        addSlider(content, R.string.next_layout_number_gap, 9, 0, 24, "dp");
        if (layouts.activeIsDingul(legacy.keyboardMode)) {
            addSlider(content, R.string.next_layout_special_gap, 10, 0, 24, "dp");
            addSlider(content, R.string.next_layout_dingul_width, 11, 10, 30, "%");
        }
        addSlider(content, R.string.next_layout_board_width, 12, 60, 100, "%");
        addSlider(content, R.string.next_layout_split_gap, 13, 24, 240, "dp");

        CheckBox numbers = new CheckBox(activity);
        numbers.setText(R.string.next_layout_number_row);
        numbers.setChecked(numberRow);
        SettingsViewStyler.compoundButton(numbers, activity);
        numbers.setOnCheckedChangeListener((button, checked) -> { numberRow = checked; refresh(); });
        content.addView(numbers);
        CheckBox pad = new CheckBox(activity);
        pad.setText(R.string.next_layout_cursor_pad);
        pad.setChecked(cursorPad);
        pad.setEnabled(layouts.activeIsQwerty(legacy.keyboardMode));
        SettingsViewStyler.compoundButton(pad, activity);
        pad.setOnCheckedChangeListener((button, checked) -> { cursorPad = checked; refresh(); });
        content.addView(pad);
        addText(content, activity.getString(R.string.next_layout_function_order), false);
        orderPanel = new LinearLayout(activity);
        orderPanel.setOrientation(LinearLayout.VERTICAL);
        content.addView(orderPanel);
        rebuildOrder();
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(content);
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(R.string.next_layout_title)
                .setView(scroll).setPositiveButton(R.string.next_layout_save, null)
                .setNeutralButton(R.string.next_layout_inherit, null)
                .setNegativeButton(android.R.string.cancel, null).create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> save(dialog, false));
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> save(dialog, true));
        });
        refresh();
        dialog.show();
    }

    private void save(AlertDialog dialog, boolean inherit) {
        try {
            if (!inherit && preview.plan == null) {
                Toast.makeText(activity, R.string.next_layout_preview_error, Toast.LENGTH_LONG).show();
                return;
            }
            if (NextScreenLayoutProfiles.saveProfile(activity, profile, inherit ? null : draft())) {
                Toast.makeText(activity, R.string.next_layout_saved, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                return;
            }
        } catch (RuntimeException error) {
            // Newer/corrupt data is preserved. Never fall back to an empty store on save.
        }
        Toast.makeText(activity, R.string.next_layout_storage_error, Toast.LENGTH_LONG).show();
    }

    private TextView addText(LinearLayout parent, String text, boolean secondary) {
        TextView label = new TextView(activity);
        label.setText(text);
        SettingsViewStyler.label(label, activity, secondary);
        parent.addView(label);
        return label;
    }

    private void addSlider(LinearLayout parent, int label, int index, int min, int max, String units) {
        String name = activity.getString(label);
        TextView value = addText(parent, activity.getString(R.string.next_layout_value, name, values[index], units), false);
        SeekBar slider = new SeekBar(activity);
        slider.setMax(max - min);
        slider.setProgress(values[index] - min);
        slider.setContentDescription(name);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                values[index] = min + progress;
                value.setText(activity.getString(R.string.next_layout_value, name, values[index], units));
                if (fromUser) refresh();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        parent.addView(slider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
    }

    private void rebuildOrder() {
        orderPanel.removeAllViews();
        for (int i = 0; i < order.size(); i++) {
            final int index = i;
            GestureKey key = catalog.keys().get(order.get(i));
            LinearLayout row = new LinearLayout(activity);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView name = new TextView(activity);
            SettingsViewStyler.label(name, activity, false);
            name.setText(key.label);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button up = new Button(activity);
            up.setText(R.string.next_layout_move_up);
            SettingsViewStyler.button(up, activity, false);
            up.setEnabled(i > 0);
            up.setOnClickListener(v -> move(index, -1));
            row.addView(up);
            Button down = new Button(activity);
            down.setText(R.string.next_layout_move_down);
            SettingsViewStyler.button(down, activity, false);
            down.setEnabled(i + 1 < order.size());
            down.setOnClickListener(v -> move(index, 1));
            row.addView(down);
            orderPanel.addView(row);
        }
    }

    private void move(int index, int delta) {
        Collections.swap(order, index, index + delta);
        orderEdited = true;
        rebuildOrder();
        refresh();
    }

    private void refresh() {
        if (preview == null || status == null) return;
        try {
            NextScreenLayoutProfiles.Spec spec = draft();
            KeyboardSettings effective = spec.apply(legacy);
            NextViewport.Viewport v = viewport(effective.measuredHeightDp());
            NextViewportResolver.Plan plan = NextViewportResolver.layout(v, legacy, KeyboardSurface.NORMAL,
                    layouts, ergonomics, store.with(profile, spec), NextViewportResolver.Insets.NONE);
            preview.setPlan(plan);
            int message = plan.splitUnavailable ? R.string.next_layout_split_unavailable
                    : plan.undersizedHit ? R.string.next_layout_small_hit
                    : R.string.next_layout_preview_ok;
            status.setText(message);
        } catch (RuntimeException error) {
            preview.setPlan(null);
            status.setText(R.string.next_layout_preview_error);
        }
    }

    private int dp(int value) { return Math.round(value * density); }

    /** Diagnostic layout preview, not a second theme renderer or an input surface. */
    private static final class GeometryPreview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final SettingsUiPalette palette;
        private NextViewportResolver.Plan plan;

        GeometryPreview(Activity activity) {
            super(activity);
            palette = SettingsUiPalette.from(activity);
            setContentDescription(activity.getString(R.string.next_layout_preview_help));
        }

        void setPlan(NextViewportResolver.Plan plan) {
            this.plan = plan;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (plan == null || getWidth() <= 0 || getHeight() <= 0) return;
            NextViewport.Viewport v = plan.geometry.viewport;
            float scale = Math.min((float)getWidth()/v.keyboardWidthPx, (float)getHeight()/v.keyboardHeightPx);
            canvas.save();
            canvas.translate((getWidth() - v.keyboardWidthPx * scale)/2, getHeight() - v.keyboardHeightPx * scale);
            canvas.scale(scale, scale);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(palette.background);
            canvas.drawRect(0,0,v.keyboardWidthPx,v.keyboardHeightPx,paint);
            if (plan.cursorPad != null) {
                paint.setColor(palette.selectedFill);
                canvas.drawRect(rect(plan.cursorPad),paint);
            }
            for (int i=0;i<plan.slots.size();i++) {
                NextViewport.KeyGeometry geometry = plan.geometry.keys.get(i);
                NextViewport.Bounds b = plan.keycaps.get(i);
                RectF face = rect(b);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(palette.controlFill);
                float radius = KeyboardShapeMetrics.cornerRadiusPx(plan.settings.keyRoundnessDp, face.width(),face.height());
                canvas.drawRoundRect(face,radius,radius,paint);
                paint.setColor(palette.controlText);
                paint.setTextAlign(Paint.Align.CENTER);
                String label = plan.slots.get(i).key.label;
                if (label != null && !label.isEmpty()) {
                    paint.setTextSize(Math.min(face.height()*0.35f,face.width()*0.4f));
                    float textWidth = paint.measureText(label);
                    if (textWidth > face.width()*0.9f) paint.setTextSize(paint.getTextSize()*face.width()*0.9f/textWidth);
                    canvas.drawText(label,face.centerX(),face.centerY()-(paint.ascent()+paint.descent())/2f,paint);
                }
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1f/scale);
                paint.setColor(palette.specialForeground);
                canvas.drawRect(rect(geometry.layoutHitBounds),paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(geometry.originX, geometry.originY, 1.4f/scale,paint);
            }
            canvas.restore();
        }

        private static RectF rect(NextViewport.Bounds b) { return new RectF(b.left,b.top,b.right,b.bottom); }
    }
}
