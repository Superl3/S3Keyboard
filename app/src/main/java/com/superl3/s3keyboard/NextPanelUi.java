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

    // Compact chrome reserves a full content row even at the supported 150dp panel height.
    static TextView compactButton(LinearLayout row, int label, Runnable action) {
        return compactButton(row, row.getContext().getString(label), action);
    }

    static TextView compactButton(LinearLayout row, String label, Runnable action) {
        TextView view = button(row, label, action);
        view.setTextSize(12);
        view.setSingleLine(true);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        view.setMinHeight(dp(row.getContext(), 26));
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.getLayoutParams();
        int margin = dp(row.getContext(), 1);
        params.setMargins(margin, margin, margin, margin);
        view.setLayoutParams(params);
        return view;
    }

    static void fixedWidth(TextView view, int widthDp) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.getLayoutParams();
        params.width = dp(view.getContext(), widthDp);
        params.weight = 0;
        view.setLayoutParams(params);
    }

    // Used only for the three edit command rows; larger panels gain larger targets.
    static void stretchRows(LinearLayout content) {
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (!(child instanceof LinearLayout)) continue;
            LinearLayout row = (LinearLayout) child;
            LinearLayout.LayoutParams rowParams = (LinearLayout.LayoutParams) row.getLayoutParams();
            rowParams.weight = 1;
            row.setLayoutParams(rowParams);
            for (int j = 0; j < row.getChildCount(); j++) {
                View button = row.getChildAt(j);
                button.setMinimumHeight(dp(row.getContext(), 30));
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) button.getLayoutParams();
                params.height = -1;
                int margin = dp(row.getContext(), 1);
                params.setMargins(margin, margin, margin, margin);
                button.setLayoutParams(params);
            }
        }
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
        return scroll(root, false);
    }

    static LinearLayout scroll(LinearLayout root, boolean fillViewport) {
        ScrollView scroll = new ScrollView(root.getContext());
        scroll.setFillViewport(fillViewport);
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
