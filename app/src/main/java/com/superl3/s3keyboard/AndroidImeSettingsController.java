package com.superl3.s3keyboard;

import android.app.Activity;
import android.content.Intent;
import android.widget.LinearLayout;
import android.widget.Spinner;

import java.util.function.BooleanSupplier;

final class AndroidImeSettingsController {
    private final Activity activity;
    private final BooleanSupplier debuggableBuild;
    private final Runnable onChanged;
    private DebugOverlaySettingsController debugOverlaySettingsController;
    private Spinner xrInputSpinner;
    private boolean syncingXr;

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
            syncingXr = false;
        }
        if (debugOverlaySettingsController != null) {
            debugOverlaySettingsController.sync();
        }
    }
}
