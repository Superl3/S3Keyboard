package com.superl3.s3keyboard;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class NextPanelUi {
    private NextPanelUi() {}

    static int dp(Context context, int value) { return SettingsRowBuilder.dp(context, value); }

    static LinearLayout root(Context context) {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(SettingsUiPalette.from(context).background);
        int pad = dp(context, 4);
        root.setPadding(pad, pad, pad, pad);
        root.setLayoutParams(new android.widget.FrameLayout.LayoutParams(-1, -1));
        return root;
    }

    static LinearLayout row(LinearLayout parent) {
        LinearLayout row = new LinearLayout(parent.getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    static TextView button(LinearLayout row, int label, Runnable action) {
        return button(row, row.getContext().getString(label), action);
    }

    static TextView button(LinearLayout row, String label, Runnable action) {
        Context c = row.getContext();
        SettingsUiPalette palette = SettingsUiPalette.from(c);
        TextView view = new TextView(c);
        view.setText(label);
        view.setTextSize(14);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(palette.controlText);
        view.setMinHeight(dp(c, 34));
        view.setPadding(dp(c, 3), dp(c, 2), dp(c, 3), dp(c, 2));
        view.setClickable(true);
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
        view.setBackground(background(c, false));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        int margin = dp(c, 2);
        params.setMargins(margin, margin, margin, margin);
        row.addView(view, params);
        return view;
    }

    static GradientDrawable background(Context c, boolean selected) {
        SettingsUiPalette palette = SettingsUiPalette.from(c);
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(selected ? palette.selectedFill : palette.controlFill);
        drawable.setCornerRadius(dp(c, 6));
        return drawable;
    }

    static TextView status(LinearLayout root) {
        TextView status = new TextView(root.getContext());
        status.setTextSize(12);
        status.setTextColor(SettingsUiPalette.from(root.getContext()).textSecondary);
        status.setGravity(Gravity.CENTER);
        status.setMaxLines(1);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));
        return status;
    }

    static LinearLayout scroll(LinearLayout root) {
        ScrollView scroll = new ScrollView(root.getContext());
        scroll.setFillViewport(false);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout list = new LinearLayout(root.getContext());
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list, new ScrollView.LayoutParams(-1, -2));
        return list;
    }

    static void selected(TextView view, boolean selected) {
        view.setSelected(selected);
        view.setBackground(background(view.getContext(), selected));
        SettingsUiPalette palette = SettingsUiPalette.from(view.getContext());
        view.setTextColor(selected ? palette.selectedText : palette.controlText);
    }
}
