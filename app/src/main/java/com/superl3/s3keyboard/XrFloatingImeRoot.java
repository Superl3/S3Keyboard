package com.superl3.s3keyboard;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Optional movable panel within the existing IME window, with no overlay permission. */
final class XrFloatingImeRoot extends FrameLayout {
    private LinearLayout panel;
    private HangulKeyboardView keyboard;
    private LinearLayout grip;
    private boolean floating;
    private int widthPercent;
    private int heightDp;
    private int xFraction;
    private int yFraction;
    private int dragPointer = -1;
    private float startRawX;
    private float startRawY;
    private int startLeft;
    private int startTop;
    private int startWidth;
    private int startHeight;
    private int startWidthPercent;
    private int startHeightDp;
    private int startXFraction;
    private int startYFraction;

    XrFloatingImeRoot(Context context) {
        super(context);
    }

    void bindPanel(LinearLayout content, HangulKeyboardView input) {
        panel = content;
        keyboard = input;
        // The keyboard and watch originally share layout params; isolate ours.
        keyboard.setLayoutParams(new FrameLayout.LayoutParams(keyboard.getLayoutParams()));
        grip = new LinearLayout(getContext());
        grip.setOrientation(LinearLayout.HORIZONTAL);
        grip.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable gripBg = new GradientDrawable();
        gripBg.setColor(0xff172937);
        gripBg.setCornerRadius(dp(9));
        grip.setBackground(gripBg);
        TextView move = handle(getContext().getString(R.string.xr_panel_move), false);
        TextView resize = handle(getContext().getString(R.string.xr_panel_resize), true);
        grip.addView(move, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        grip.addView(resize, new LinearLayout.LayoutParams(dp(60), LayoutParams.MATCH_PARENT));
        panel.addView(grip, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,
                dp(XrPanelGeometry.GRIP_HEIGHT_DP)));
        grip.setVisibility(GONE);
    }

    @SuppressLint("ClickableViewAccessibility")
    private TextView handle(String description, boolean resize) {
        TextView view = new TextView(getContext());
        view.setText(resize ? "\u2198" : "\u22ef");
        view.setGravity(Gravity.CENTER);
        view.setTextSize(18);
        view.setTextColor(Color.WHITE);
        view.setContentDescription(description);
        view.setClickable(true);
        view.setOnTouchListener((v, event) -> handleDrag(v, event, resize));
        return view;
    }

    void setFloatingEnabled(boolean enabled) {
        if (panel == null || floating == enabled) return;
        floating = enabled;
        dragPointer = -1;
        if (enabled) reloadGeometry();
        grip.setVisibility(enabled ? VISIBLE : GONE);
        requestLayout();
        requestApplyInsets();
    }

    boolean isFloatingEnabled() {
        return floating;
    }

    void reloadGeometry() {
        if (!floating || dragPointer != -1) return;
        widthPercent = KeyboardPreferences.loadXrPanelWidthPercent(getContext());
        heightDp = KeyboardPreferences.loadXrPanelHeightDp(getContext());
        xFraction = KeyboardPreferences.loadXrPanelX(getContext());
        yFraction = KeyboardPreferences.loadXrPanelY(getContext());
        requestLayout();
        requestApplyInsets();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (panel == null || keyboard == null) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        ViewGroup.LayoutParams panelParams = panel.getLayoutParams();
        ViewGroup.LayoutParams keyParams = keyboard.getLayoutParams();
        if (!floating) {
            panelParams.width = LayoutParams.MATCH_PARENT;
            keyParams.height = LayoutParams.WRAP_CONTENT;
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            width = getResources().getDisplayMetrics().widthPixels;
        }
        int height = getResources().getDisplayMetrics().heightPixels;
        int heightLimit = MeasureSpec.getSize(heightMeasureSpec);
        if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
            height = heightLimit;
        } else if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.AT_MOST) {
            height = Math.min(height, heightLimit);
        }
        panelParams.width = XrPanelGeometry.widthPx(widthPercent, width, density());
        keyParams.height = XrPanelGeometry.heightPx(heightDp, height,
                dp(XrPanelGeometry.GRIP_HEIGHT_DP), density());
        super.onMeasure(MeasureSpec.makeMeasureSpec(Math.max(0, width), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, height), MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (!floating || panel == null) return;
        int w = panel.getMeasuredWidth();
        int h = panel.getMeasuredHeight();
        int left = XrPanelGeometry.offset(xFraction, getWidth(), w);
        int top = XrPanelGeometry.offset(yFraction, getHeight(), h);
        panel.layout(left, top, left + w, top + h);
    }

    private boolean handleDrag(View handle, MotionEvent event, boolean resize) {
        if (!floating || panel == null) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (dragPointer != -1) return true;
                keyboard.cancelActiveGestureSession();
                dragPointer = event.getPointerId(0);
                startRawX = event.getRawX();
                startRawY = event.getRawY();
                startLeft = panel.getLeft();
                startTop = panel.getTop();
                startWidth = panel.getWidth();
                startHeight = keyboard.getHeight();
                startWidthPercent = widthPercent;
                startHeightDp = heightDp;
                startXFraction = xFraction;
                startYFraction = yFraction;
                handle.getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragPointer != -1 && event.getPointerId(0) == dragPointer) {
                    updateDrag(event, resize);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragPointer != -1 && event.getPointerId(0) == dragPointer) {
                    updateDrag(event, resize);
                    KeyboardPreferences.saveXrPanelGeometry(getContext(), widthPercent, heightDp,
                            xFraction, yFraction);
                    dragPointer = -1;
                    handle.getParent().requestDisallowInterceptTouchEvent(false);
                    handle.performClick();
                }
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragPointer != -1) {
                    widthPercent = startWidthPercent;
                    heightDp = startHeightDp;
                    xFraction = startXFraction;
                    yFraction = startYFraction;
                    dragPointer = -1;
                    handle.getParent().requestDisallowInterceptTouchEvent(false);
                    requestLayout();
                    requestApplyInsets();
                }
                return true;
            default:
                return true;
        }
    }

    private void updateDrag(MotionEvent event, boolean resize) {
        float rawDx = event.getRawX() - startRawX;
        float rawDy = event.getRawY() - startRawY;
        if (!Float.isFinite(rawDx) || !Float.isFinite(rawDy)) return;
        int dx = Math.round(rawDx);
        int dy = Math.round(rawDy);
        if (resize) {
            widthPercent = XrPanelGeometry.percentForWidth(startWidth + dx, getWidth());
            heightDp = XrPanelGeometry.dpForHeight(startHeight + dy, density());
            int w = XrPanelGeometry.widthPx(widthPercent, getWidth(), density());
            int gripHeight = dp(XrPanelGeometry.GRIP_HEIGHT_DP);
            int h = XrPanelGeometry.heightPx(heightDp, getHeight(), gripHeight, density()) + gripHeight;
            xFraction = XrPanelGeometry.fraction(startLeft, getWidth(), w, xFraction);
            yFraction = XrPanelGeometry.fraction(startTop, getHeight(), h, yFraction);
        } else {
            xFraction = XrPanelGeometry.fraction(startLeft + dx, getWidth(), panel.getWidth(), xFraction);
            yFraction = XrPanelGeometry.fraction(startTop + dy, getHeight(), panel.getHeight(), yFraction);
        }
        requestLayout();
        requestApplyInsets();
    }

    private float density() {
        return getResources().getDisplayMetrics().density;
    }

    private int dp(float value) {
        return Math.round(value * density());
    }
}
