package com.superl3.s3keyboard;

import android.content.Context;
import android.content.pm.PackageManager;

/** Standard 2D IME input on XR. No raw hand/eye tracking or special privileges. */
enum XrInputMode implements SettingsLabelOption {
    AUTO("auto", R.string.xr_input_auto),
    ON("on", R.string.xr_input_on),
    OFF("off", R.string.xr_input_off);

    final String preferenceValue;
    private final int label;

    XrInputMode(String preferenceValue, int label) {
        this.preferenceValue = preferenceValue;
        this.label = label;
    }

    @Override public int labelResId() { return label; }

    static XrInputMode fromPreference(String value) {
        for (XrInputMode mode : values()) {
            if (mode.preferenceValue.equals(value)) return mode;
        }
        return AUTO;
    }

    static boolean enabled(Context context) {
        XrInputMode mode = KeyboardPreferences.loadXrInputMode(context);
        if (mode != AUTO) return mode == ON;
        PackageManager pm = context.getPackageManager();
        return pm.hasSystemFeature("android.software.xr.api.spatial")
                || pm.hasSystemFeature("android.software.xr.immersive");
    }

    static KeyboardLayoutProfiles profiles(KeyboardLayoutProfiles stored, boolean enabled,
            EditorInputPolicy policy) {
        if (!enabled) return stored;
        // Preserve full ASCII access for login, URL, email and raw editors.
        return new KeyboardLayoutProfiles(KeyboardLayoutProfile.DINGUL,
                policy.preferAsciiLayout ? KeyboardLayoutProfile.QWERTY : KeyboardLayoutProfile.DINGUL,
                stored.dingulDotEnterKeyEnabled);
    }
}
