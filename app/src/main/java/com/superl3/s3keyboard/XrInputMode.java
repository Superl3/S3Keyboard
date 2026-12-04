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
        return profiles(stored, enabled, policy, false, false);
    }

    static KeyboardLayoutProfiles profiles(KeyboardLayoutProfiles stored, boolean enabled,
            EditorInputPolicy policy, boolean hangulQwerty, boolean englishQwerty) {
        if (!enabled) return stored;
        // XR layout preferences are independent of mobile and cannot override ASCII requirements.
        return new KeyboardLayoutProfiles(
                hangulQwerty ? KeyboardLayoutProfile.QWERTY : KeyboardLayoutProfile.DINGUL,
                policy.preferAsciiLayout || englishQwerty
                        ? KeyboardLayoutProfile.QWERTY : KeyboardLayoutProfile.DINGUL,
                stored.dingulDotEnterKeyEnabled);
    }
}
