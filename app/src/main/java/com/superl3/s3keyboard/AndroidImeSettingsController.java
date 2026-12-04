package com.superl3.s3keyboard;

import android.app.Activity;
import android.content.Intent;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.CheckBox;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.function.BooleanSupplier;

final class AndroidImeSettingsController {
    private final Activity activity;
    private final BooleanSupplier debuggableBuild;
    private final Runnable onChanged;
    private DebugOverlaySettingsController debugOverlaySettingsController;
    private Spinner xrInputSpinner;
    private boolean syncingXr;
    private CheckBox xrFloatCheck;
    private SeekBar xrWidthSlider;
    private SeekBar xrHeightSlider;
    private TextView xrWidthLabel;
    private TextView xrHeightLabel;

    AndroidImeSettingsController(
            Activity activity,
            BooleanSupplier debuggableBuild,
            Runnable onChanged) {
        this.activity = activity;
        this.debuggableBuild = RuntimeDefaults.booleanSupplier(debuggableBuild);
        this.onChanged = RuntimeDefaults.runnable(onChanged);
    }

    void addTo(LinearLayout root) {
        SettingsRowBuilder.iconButtonRow(
                activity,
                root,
                R.string.open_input_settings,
                R.drawable.ic_keyboard_settings,
                12,
                v -> AndroidImeActions.openInputSettings(activity));

        SettingsRowBuilder.iconButtonRow(
                activity,
                root,
                R.string.show_input_picker,
                R.drawable.ic_keyboard_keyboard,
                12,
                v -> AndroidImeActions.showInputPicker(activity));

        SettingsRowBuilder.bodyLabelRow(
                activity,
                root,
                BuildInfoProvider.summary(activity),
                16);

        SettingsRowBuilder.buttonRow(
                activity,
                root,
                R.string.diagnostics_open,
                12,
                v -> activity.startActivity(new Intent(activity, DiagnosticsActivity.class)));

        syncingXr = true;
        xrInputSpinner = SettingsRowBuilder.labeledControl(
                activity, root, R.string.xr_input_title,
                SettingsRowBuilder.optionSpinner(activity, XrInputMode.values(),
                        () -> !syncingXr, mode -> {
                            KeyboardPreferences.saveXrInputMode(activity, mode);
                            onChanged.run();
                        }), 12);
        SettingsRowBuilder.bodyLabelRow(activity, root, R.string.xr_input_body, 4);
        xrFloatCheck = SettingsRowBuilder.checkBoxRow(activity, root, R.string.xr_panel_enabled,
                12, () -> !syncingXr, enabled -> {
                    KeyboardPreferences.saveXrFloatingPanelEnabled(activity, enabled);
                    sync();
                    onChanged.run();
                });
        SettingsRowBuilder.bodyLabelRow(activity, root, R.string.xr_panel_body, 4);
        xrWidthLabel = SettingsRowBuilder.valueLabel(activity);
        xrWidthSlider = SettingsRowBuilder.seekBarRow(activity, root, xrWidthLabel,
                XrPanelGeometry.MAX_WIDTH_PERCENT - XrPanelGeometry.MIN_WIDTH_PERCENT, 8,
                () -> !syncingXr, progress -> {
                    KeyboardPreferences.saveXrPanelGeometry(activity,
                            progress + XrPanelGeometry.MIN_WIDTH_PERCENT,
                            KeyboardPreferences.loadXrPanelHeightDp(activity),
                            KeyboardPreferences.loadXrPanelX(activity),
                            KeyboardPreferences.loadXrPanelY(activity));
                    updateXrLabels();
                });
        xrHeightLabel = SettingsRowBuilder.valueLabel(activity);
        xrHeightSlider = SettingsRowBuilder.seekBarRow(activity, root, xrHeightLabel,
                XrPanelGeometry.MAX_HEIGHT_DP - XrPanelGeometry.MIN_HEIGHT_DP, 8,
                () -> !syncingXr, progress -> {
                    KeyboardPreferences.saveXrPanelGeometry(activity,
                            KeyboardPreferences.loadXrPanelWidthPercent(activity),
                            progress + XrPanelGeometry.MIN_HEIGHT_DP,
                            KeyboardPreferences.loadXrPanelX(activity),
                            KeyboardPreferences.loadXrPanelY(activity));
                    updateXrLabels();
                });
        SettingsRowBuilder.buttonRow(activity, root, R.string.xr_panel_reset, 8, v -> {
            KeyboardPreferences.saveXrPanelGeometry(activity, XrPanelGeometry.DEFAULT_WIDTH_PERCENT,
                    XrPanelGeometry.DEFAULT_HEIGHT_DP, XrPanelGeometry.DEFAULT_X, XrPanelGeometry.DEFAULT_Y);
            sync();
        });
        sync();

        if (debuggableBuild.getAsBoolean()) {
            debugOverlaySettingsController =
                    new DebugOverlaySettingsController(activity, onChanged);
            debugOverlaySettingsController.addTo(root);
        }
    }

    void sync() {
        if (xrInputSpinner != null) {
            syncingXr = true;
            SettingsRowBuilder.setSelectionIfValid(xrInputSpinner,
                    KeyboardPreferences.loadXrInputMode(activity).ordinal());
            if (xrFloatCheck != null) {
                boolean enabled = KeyboardPreferences.loadXrFloatingPanelEnabled(activity);
                xrFloatCheck.setChecked(enabled);
                xrWidthSlider.setEnabled(enabled);
                xrHeightSlider.setEnabled(enabled);
                xrWidthSlider.setProgress(KeyboardPreferences.loadXrPanelWidthPercent(activity)
                        - XrPanelGeometry.MIN_WIDTH_PERCENT);
                xrHeightSlider.setProgress(KeyboardPreferences.loadXrPanelHeightDp(activity)
                        - XrPanelGeometry.MIN_HEIGHT_DP);
                updateXrLabels();
            }
            syncingXr = false;
        }
        if (debugOverlaySettingsController != null) {
            debugOverlaySettingsController.sync();
        }
    }

    private void updateXrLabels() {
        if (xrWidthLabel == null || xrHeightLabel == null) return;
        xrWidthLabel.setText(activity.getString(R.string.xr_panel_width,
                KeyboardPreferences.loadXrPanelWidthPercent(activity)));
        xrHeightLabel.setText(activity.getString(R.string.xr_panel_height,
                KeyboardPreferences.loadXrPanelHeightDp(activity)));
    }
}
