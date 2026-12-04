package com.superl3.s3keyboard;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

final class KeyboardPreferences {
    static final String KEYBOARD_MODE_LAST = "keyboard_mode_last";
    static final String HANGUL_LAYOUT_PROFILE = "hangul_layout_profile";
    static final String ENGLISH_LAYOUT_PROFILE = "english_layout_profile";
    static final String DINGUL_DOT_ENTER_KEY_ENABLED = "dingul_dot_enter_key_enabled";
    static final String HANDEDNESS_MODE = "handedness_mode";
    static final String LEFT_MARGIN_DP = "left_margin_dp";
    static final String RIGHT_MARGIN_DP = "right_margin_dp";
    static final String HANGUL_LEFT_PADDING_DP = "hangul_left_padding_dp";
    static final String HANGUL_RIGHT_PADDING_DP = "hangul_right_padding_dp";
    static final String ENGLISH_LEFT_PADDING_DP = "english_left_padding_dp";
    static final String ENGLISH_RIGHT_PADDING_DP = "english_right_padding_dp";
    static final String HANGUL_MAIN_SPECIAL_GAP_DP = "hangul_main_special_gap_dp";
    static final String KEYBOARD_TOP_PADDING_DP = "keyboard_top_padding_dp";
    static final String KEYBOARD_BOTTOM_PADDING_DP = "keyboard_bottom_padding_dp";
    static final String BOTTOM_ROW_TOP_PADDING_DP = "bottom_row_top_padding_dp";
    static final String NUMBER_ROW_BOTTOM_GAP_DP = "number_row_bottom_gap_dp";
    static final String KEYBOARD_HEIGHT_DP = "keyboard_height_dp";
    static final String HANGUL_KEYBOARD_HEIGHT_DP = "hangul_keyboard_height_dp";
    static final String ENGLISH_KEYBOARD_HEIGHT_DP = "english_keyboard_height_dp";
    static final String SHOW_NUMBER_ROW = "show_number_row";
    static final String SHOW_HANGUL_NUMBER_ROW = "show_hangul_number_row";
    static final String SHOW_ENGLISH_NUMBER_ROW = "show_english_number_row";
    static final String ADDITIONAL_NUMBER_ROW_COLOR_MODE = "additional_number_row_color_mode";
    static final String ACCENT_PLACEMENT_MODE = "accent_placement_mode";
    static final String ACCENT_PLACEMENT_TARGETS = "accent_placement_targets";
    static final String HAPTIC_FEEDBACK_ENABLED = "haptic_feedback_enabled";
    static final String HIT_SLOP_DP = "hit_slop_dp";
    static final String GESTURE_THRESHOLD_DP = "gesture_threshold_dp";
    static final String TOUCH_Y_OFFSET_DP = "touch_y_offset_dp";
    static final String REPEAT_START_DELAY_MS = "repeat_start_delay_ms";
    static final String REPEAT_INTERVAL_MS = "repeat_interval_ms";
    static final String SINGLE_TAP_COMMIT_MODE_ENABLED = "single_tap_commit_mode_enabled";
    static final String TRANSPARENT_OVERLAY_INPUT_ENABLED = "transparent_overlay_input_enabled";
    static final String TRANSPARENT_OVERLAY_STYLE = "transparent_overlay_style";
    static final String WATCH_RADIAL_INPUT_ENABLED = "watch_radial_input_enabled";
    static final String SINGLE_TAP_START_HOLD_MS = "single_tap_start_hold_ms";
    static final String SINGLE_TAP_COMMIT_HOLD_MS = "single_tap_commit_hold_ms";
    static final String ENGLISH_DOUBLE_SPACE_PERIOD_ENABLED = "english_double_space_period_enabled";
    static final String ENGLISH_SUGGESTIONS_ENABLED = "english_suggestions_enabled";
    static final String ENGLISH_AUTO_CORRECTION_ENABLED = "english_auto_correction_enabled";
    static final String KEY_IDLE_COLOR = "key_idle_color";
    static final String KEY_PRESSED_COLOR = "key_pressed_color";
    static final String KEYBOARD_BACKGROUND_COLOR = "keyboard_background_color";
    static final String ACCENT_COLOR = "accent_color";
    static final String SECONDARY_COLOR = "secondary_color";
    static final String FUNCTION_KEY_COLOR = "function_key_color";
    static final String ACCENT_KEY_COLOR = "accent_key_color";
    static final String BORDER_COLOR = "border_color";
    static final String KEY_BORDER_WIDTH_DP = "key_border_width_dp";
    static final String KEY_ROUNDNESS_DP = "key_roundness_dp";
    static final String KEY_GAP_DP = "key_gap_dp";
    static final String HANGUL_KEY_GAP_DP = "hangul_key_gap_dp";
    static final String ENGLISH_KEY_GAP_DP = "english_key_gap_dp";
    static final String KEY_DEPTH_ENABLED = "key_depth_enabled";
    static final String KEY_DEPTH_DP = "key_depth_dp";
    static final String CUSTOM_DEPTH_COLOR_ENABLED = "custom_depth_color_enabled";
    static final String DEPTH_COLOR = "depth_color";
    static final String FONT_FAMILY = "font_family";
    static final String PRIMARY_TEXT_SIZE_PERCENT = "primary_text_size_percent";
    static final String SECONDARY_TEXT_SIZE_PERCENT = "secondary_text_size_percent";
    static final String PRIMARY_TEXT_BOLD = "primary_text_bold";
    static final String PRIMARY_TEXT_ITALIC = "primary_text_italic";
    static final String SECONDARY_TEXT_BOLD = "secondary_text_bold";
    static final String SECONDARY_TEXT_ITALIC = "secondary_text_italic";
    static final String FOLLOW_THEME_TYPOGRAPHY = "follow_theme_typography";
    static final String SHOW_HANGUL_SLIDE_HINTS = "show_hangul_slide_hints";
    static final String SHOW_ENGLISH_SLIDE_HINTS = "show_english_slide_hints";
    static final String SHOW_HANGUL_CONSONANT_SLIDE_HINTS = "show_hangul_consonant_slide_hints";
    static final String SHOW_HANGUL_VOWEL_SLIDE_HINTS = "show_hangul_vowel_slide_hints";
    static final String SHOW_SPACEBAR_SLIDE_HINTS = "show_spacebar_slide_hints";
    static final String SHOW_BEGINNER_TOOLTIP_PREVIEW = "show_beginner_tooltip_preview";
    static final String SHOW_CONSONANT_PREVIEW = "show_consonant_preview";
    static final String SHOW_VOWEL_PREVIEW = "show_vowel_preview";
    static final String HAPTIC_TICK_DURATION_MS = "haptic_tick_duration_ms";
    static final String HAPTIC_TICK_GAP_MS = "haptic_tick_gap_ms";
    static final String HANGUL_SPECIAL_COLUMN_PERCENT = "hangul_special_column_percent";
    static final String HANGUL_MAIN_KEY_UNITS = "hangul_main_key_units";
    static final String KEY_COLOR_OVERRIDES = "key_color_overrides";
    static final String LEGEND_STYLE_PRESET = "legend_style_preset";
    static final String POINT_KEYCAP_STYLE_ENABLED = "point_keycap_style_enabled";
    static final String MODIFIER_ICON_THEME_PACK_ID = "modifier_icon_theme_pack_id";
    static final String MODIFIER_ICON_OVERRIDE_PACK_ID = "modifier_icon_override_pack_id";
    static final String KEY_DISPLAY_THEME_PACK_ID = "key_display_theme_pack_id";
    static final String KEY_DISPLAY_OVERRIDE_PACK_ID = "key_display_override_pack_id";
    static final String KEY_DISPLAY_OVERRIDES = "key_display_overrides";
    static final String VISUAL_EFFECTS = "visual_effects";
    static final String REMOTE_MODE_ENABLED = "remote_mode_enabled";
    static final String REMOTE_KEY_PRESET = "remote_key_preset";
    static final String REMOTE_IME_SHORTCUT = "remote_ime_shortcut";
    static final String REMOTE_AUTO_MODE_ENABLED = "remote_auto_mode_enabled";
    static final String REMOTE_AUTO_MODE_PACKAGES = "remote_auto_mode_packages";
    static final String APP_PROFILE_ASCII_PACKAGES = "app_profile_ascii_packages";
    static final String APP_PROFILE_NUMBER_ROW_PACKAGES = "app_profile_number_row_packages";
    static final String APP_PROFILE_NO_COMPOSING_PACKAGES = "app_profile_no_composing_packages";
    static final String APP_PROFILE_NO_TEXT_CONVENIENCES_PACKAGES =
            "app_profile_no_text_conveniences_packages";
    static final String APP_PROFILE_OVERRIDES_JSON = "app_profile_overrides_json";
    static final String SELECTED_THEME_ID = "selected_theme_id";
    static final String RESERVED_TAP_TEXT = "reserved_tap_text";
    static final String RESERVED_LEFT_TEXT = "reserved_left_text";
    static final String RESERVED_RIGHT_TEXT = "reserved_right_text";
    static final String RESERVED_UP_TEXT = "reserved_up_text";
    static final String DIFFERENTIATED_HAPTIC_ENABLED = "differentiated_haptic_enabled";
    static final String TOUCH_BIAS_AUTO_CORRECTION_ENABLED = "touch_bias_auto_correction_enabled";
    static final String PALM_REJECTION_ENABLED = "palm_rejection_enabled";
    static final String MOTION_EFFECT_LEVEL = "motion_effect_level";
    static final String CLIPBOARD_HISTORY_ENABLED = "clipboard_history_enabled";
    static final String DINGUL_VOWEL_GESTURE_PROFILE = "dingul_vowel_gesture_profile";
    static final String INPUT_LEARNING_EPOCH = "input_learning_epoch";
    static final String DEBUG_SHOW_RESOLVER_SCORES = "debug_show_resolver_scores";
    static final String INPUT_ASSISTANCE_MODE = "input_assistance_mode";
    static final String SHOW_CURRENT_APP_PROFILE = "show_current_app_profile";
    static final String SPACEBAR_CURSOR_DEAD_ZONE_DP = "spacebar_cursor_dead_zone_dp";
    static final String ERGONOMIC_MAIN_KEY_CENTERING_ENABLED = "ergonomic_main_key_centering_enabled";
    static final String ERGONOMIC_COMPACT_FUNCTION_RAIL_ENABLED = "ergonomic_compact_function_rail_enabled";
    static final String ERGONOMIC_HITBOX_ENABLED = "ergonomic_hitbox_enabled";
    static final String ERGONOMIC_POSITION_ADJUST_ENABLED = "ergonomic_position_adjust_enabled";
    static final String ERGONOMIC_LEFT_ASSIST_RAIL_ENABLED = "ergonomic_left_assist_rail_enabled";
    static final String ERGONOMIC_UNIFORM_GRID_GAP_ENABLED = "ergonomic_uniform_grid_gap_enabled";
    static final String ERGONOMIC_VISUAL_CONSISTENCY_LEVEL = "ergonomic_visual_consistency_level";
    static final String DEBUG_KEY_BOUNDS_OVERLAY_ENABLED = "debug_key_bounds_overlay_enabled";
    static final String AI_TEXT_ACTIONS_ENABLED = "ai_text_actions_enabled";
    static final String AI_TEXT_ACTION_PROVIDER_ID = "ai_text_action_provider_id";
    static final String AI_TEXT_ACTION_TIMEOUT_MS = "ai_text_action_timeout_ms";
    static final String AI_TEXT_ACTION_TRANSLATE_TARGET = "ai_text_action_translate_target";

    private static final String PREF_NAME = "keyboard_preferences";
    private static final String DEFAULT_RESERVED_TAP_TEXT = "ㅋㅋㅋ";
    private static final int LEGACY_DEFAULT_HANGUL_HEIGHT_DP = 390;
    private static final int LEGACY_DEFAULT_ENGLISH_HEIGHT_DP = 186;
    private static final int LEGACY_DEFAULT_KEYBOARD_BOTTOM_PADDING_DP = 4;
    private static final int LEGACY_DEFAULT_BOTTOM_ROW_TOP_PADDING_DP = 6;
    private static final int LEGACY_DEFAULT_PRIMARY_TEXT_SIZE_PERCENT = 92;
    private static final int LEGACY_DEFAULT_SECONDARY_TEXT_SIZE_PERCENT = 90;
    private static final int LEGACY_DEFAULT_GESTURE_THRESHOLD_DP = 28;
    private static final int LEGACY_DEFAULT_TOUCH_Y_OFFSET_DP = -4;
    static final int DEFAULT_HAPTIC_TICK_DURATION_MS = 14;
    static final int MIN_HAPTIC_TICK_DURATION_MS = 4;
    static final int MAX_HAPTIC_TICK_DURATION_MS = 40;
    static final int DEFAULT_HAPTIC_TICK_GAP_MS = 18;
    static final int MIN_HAPTIC_TICK_GAP_MS = 4;
    static final int MAX_HAPTIC_TICK_GAP_MS = 60;
    static final MotionEffectLevel DEFAULT_MOTION_EFFECT_LEVEL = MotionEffectLevel.NORMAL;
    static final String DEFAULT_REMOTE_AUTO_MODE_PACKAGES = RemoteAppCatalog.defaultAutoPackageList();
    static final int DEFAULT_SPACEBAR_CURSOR_DEAD_ZONE_DP = 26;
    static final int MIN_SPACEBAR_CURSOR_DEAD_ZONE_DP = 12;
    static final int MAX_SPACEBAR_CURSOR_DEAD_ZONE_DP = 48;
    static final int DEFAULT_SINGLE_TAP_START_HOLD_MS = 300;
    static final int DEFAULT_SINGLE_TAP_COMMIT_HOLD_MS = 140;
    static final boolean DEFAULT_TRANSPARENT_OVERLAY_INPUT_ENABLED = false;
    static final boolean DEFAULT_WATCH_RADIAL_INPUT_ENABLED = false;
    static final int MIN_SINGLE_TAP_HOLD_MS = 100;
    static final int MAX_SINGLE_TAP_HOLD_MS = 700;

    private KeyboardPreferences() {
    }

    static KeyboardSettings load(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        KeyboardSettings defaults = KeyboardSettings.defaults();
        int legacyHeightDp = prefs.getInt(KEYBOARD_HEIGHT_DP, defaults.keyboardHeightDp);
        int hangulHeightDp = prefs.getInt(
                HANGUL_KEYBOARD_HEIGHT_DP,
                prefs.contains(KEYBOARD_HEIGHT_DP) ? legacyHeightDp : defaults.hangulKeyboardHeightDp);
        int englishHeightDp = prefs.getInt(
                ENGLISH_KEYBOARD_HEIGHT_DP,
                prefs.contains(KEYBOARD_HEIGHT_DP) ? legacyHeightDp : defaults.englishKeyboardHeightDp);
        hangulHeightDp = migrateLegacyDefault(
                prefs,
                HANGUL_KEYBOARD_HEIGHT_DP,
                hangulHeightDp,
                LEGACY_DEFAULT_HANGUL_HEIGHT_DP,
                defaults.hangulKeyboardHeightDp);
        englishHeightDp = migrateLegacyDefault(
                prefs,
                ENGLISH_KEYBOARD_HEIGHT_DP,
                englishHeightDp,
                LEGACY_DEFAULT_ENGLISH_HEIGHT_DP,
                defaults.englishKeyboardHeightDp);
        int legacyLeftPaddingDp = prefs.getInt(LEFT_MARGIN_DP, defaults.leftMarginDp);
        int legacyRightPaddingDp = prefs.getInt(RIGHT_MARGIN_DP, defaults.rightMarginDp);
        int hangulLeftPaddingDp = layoutPadding(
                prefs,
                HANGUL_LEFT_PADDING_DP,
                LEFT_MARGIN_DP,
                legacyLeftPaddingDp,
                defaults.hangulLeftPaddingDp);
        int hangulRightPaddingDp = layoutPadding(
                prefs,
                HANGUL_RIGHT_PADDING_DP,
                RIGHT_MARGIN_DP,
                legacyRightPaddingDp,
                defaults.hangulRightPaddingDp);
        int englishLeftPaddingDp = layoutPadding(
                prefs,
                ENGLISH_LEFT_PADDING_DP,
                LEFT_MARGIN_DP,
                legacyLeftPaddingDp,
                defaults.englishLeftPaddingDp);
        int englishRightPaddingDp = layoutPadding(
                prefs,
                ENGLISH_RIGHT_PADDING_DP,
                RIGHT_MARGIN_DP,
                legacyRightPaddingDp,
                defaults.englishRightPaddingDp);
        int hangulMainSpecialGapDp = prefs.getInt(
                HANGUL_MAIN_SPECIAL_GAP_DP,
                defaults.hangulMainSpecialGapDp);
        int keyboardTopPaddingDp = prefs.getInt(
                KEYBOARD_TOP_PADDING_DP,
                defaults.keyboardTopPaddingDp);
        int keyboardBottomPaddingDp = prefs.getInt(
                KEYBOARD_BOTTOM_PADDING_DP,
                defaults.keyboardBottomPaddingDp);
        int bottomRowTopPaddingDp = prefs.getInt(
                BOTTOM_ROW_TOP_PADDING_DP,
                defaults.bottomRowTopPaddingDp);
        int numberRowBottomGapDp = prefs.getInt(
                NUMBER_ROW_BOTTOM_GAP_DP,
                defaults.numberRowBottomGapDp);
        keyboardBottomPaddingDp = migrateLegacyDefault(
                prefs,
                KEYBOARD_BOTTOM_PADDING_DP,
                keyboardBottomPaddingDp,
                0,
                defaults.keyboardBottomPaddingDp);
        bottomRowTopPaddingDp = migrateLegacyDefault(
                prefs,
                BOTTOM_ROW_TOP_PADDING_DP,
                bottomRowTopPaddingDp,
                LEGACY_DEFAULT_BOTTOM_ROW_TOP_PADDING_DP,
                defaults.bottomRowTopPaddingDp);
        int primaryTextSizePercent = migrateLegacyDefault(
                prefs,
                PRIMARY_TEXT_SIZE_PERCENT,
                prefs.getInt(PRIMARY_TEXT_SIZE_PERCENT, defaults.primaryTextSizePercent),
                LEGACY_DEFAULT_PRIMARY_TEXT_SIZE_PERCENT,
                defaults.primaryTextSizePercent);
        int secondaryTextSizePercent = migrateLegacyDefault(
                prefs,
                SECONDARY_TEXT_SIZE_PERCENT,
                prefs.getInt(SECONDARY_TEXT_SIZE_PERCENT, defaults.secondaryTextSizePercent),
                LEGACY_DEFAULT_SECONDARY_TEXT_SIZE_PERCENT,
                defaults.secondaryTextSizePercent);
        int gestureThresholdDp = migrateLegacyDefault(
                prefs,
                GESTURE_THRESHOLD_DP,
                prefs.getInt(GESTURE_THRESHOLD_DP, defaults.gestureThresholdDp),
                LEGACY_DEFAULT_GESTURE_THRESHOLD_DP,
                defaults.gestureThresholdDp);
        int touchYOffsetDp = migrateLegacyDefault(
                prefs,
                TOUCH_Y_OFFSET_DP,
                prefs.getInt(TOUCH_Y_OFFSET_DP, defaults.touchYOffsetDp),
                LEGACY_DEFAULT_TOUCH_Y_OFFSET_DP,
                defaults.touchYOffsetDp);
        int legacyKeyGapDp = prefs.getInt(KEY_GAP_DP, defaults.keyGapDp);
        int hangulKeyGapDp = prefs.getInt(HANGUL_KEY_GAP_DP, legacyKeyGapDp);
        int englishKeyGapDp = prefs.getInt(ENGLISH_KEY_GAP_DP, legacyKeyGapDp);
        KeyboardSettings loaded = new KeyboardSettings(
                KeyboardMode.fromPreference(prefs.getString(
                        KEYBOARD_MODE_LAST,
                        defaults.keyboardMode.preferenceValue)),
                HandednessMode.fromPreference(prefs.getString(
                        HANDEDNESS_MODE,
                        defaults.handednessMode.preferenceValue)),
                legacyLeftPaddingDp,
                legacyRightPaddingDp,
                hangulHeightDp,
                englishHeightDp,
                showHangulNumberRow(prefs, defaults),
                showEnglishNumberRow(prefs, defaults),
                false,
                prefs.getBoolean(HAPTIC_FEEDBACK_ENABLED, defaults.hapticFeedbackEnabled),
                prefs.getInt(HIT_SLOP_DP, defaults.hitSlopDp),
                gestureThresholdDp,
                touchYOffsetDp,
                prefs.getInt(REPEAT_START_DELAY_MS, defaults.repeatStartDelayMs),
                prefs.getInt(REPEAT_INTERVAL_MS, defaults.repeatIntervalMs),
                prefs.getBoolean(
                        ENGLISH_DOUBLE_SPACE_PERIOD_ENABLED,
                        defaults.englishDoubleSpacePeriodEnabled),
                defaults.enterKeyLabel,
                prefs.getInt(KEY_IDLE_COLOR, defaults.keyIdleColor),
                prefs.getInt(KEY_PRESSED_COLOR, defaults.keyPressedColor),
                prefs.getInt(KEYBOARD_BACKGROUND_COLOR, defaults.keyboardBackgroundColor),
                prefs.getInt(ACCENT_COLOR, defaults.accentColor),
                prefs.getInt(SECONDARY_COLOR, defaults.secondaryColor),
                prefs.getInt(FUNCTION_KEY_COLOR, defaults.functionKeyColor),
                prefs.getInt(ACCENT_KEY_COLOR, defaults.accentKeyColor),
                prefs.getInt(BORDER_COLOR, defaults.borderColor),
                prefs.getInt(KEY_BORDER_WIDTH_DP, defaults.keyBorderWidthDp),
                prefs.getInt(KEY_ROUNDNESS_DP, defaults.keyRoundnessDp),
                legacyKeyGapDp,
                prefs.getBoolean(KEY_DEPTH_ENABLED, defaults.keyDepthEnabled),
                prefs.getInt(KEY_DEPTH_DP, defaults.keyDepthDp),
                prefs.getBoolean(CUSTOM_DEPTH_COLOR_ENABLED, defaults.customDepthColorEnabled),
                prefs.getInt(DEPTH_COLOR, defaults.depthColor),
                prefs.getString(FONT_FAMILY, defaults.fontFamily),
                prefs.getBoolean(SHOW_HANGUL_SLIDE_HINTS, defaults.showHangulSlideHints),
                prefs.getBoolean(SHOW_ENGLISH_SLIDE_HINTS, defaults.showEnglishSlideHints),
                prefs.getBoolean(SHOW_BEGINNER_TOOLTIP_PREVIEW, defaults.showBeginnerTooltipPreview),
                hangulSpecialColumnPercent(prefs, defaults));
        loaded = loaded
                .withKeyGaps(hangulKeyGapDp, englishKeyGapDp)
                .withHangulSidePadding(hangulLeftPaddingDp, hangulRightPaddingDp)
                .withEnglishSidePadding(englishLeftPaddingDp, englishRightPaddingDp)
                .withLayoutSpacing(
                        hangulMainSpecialGapDp,
                        keyboardTopPaddingDp,
                        keyboardBottomPaddingDp,
                        bottomRowTopPaddingDp)
                .withNumberRowBottomGap(numberRowBottomGapDp)
                .withTypography(
                        prefs.getString(FONT_FAMILY, defaults.fontFamily),
                        primaryTextSizePercent,
                        secondaryTextSizePercent,
                        prefs.getBoolean(PRIMARY_TEXT_BOLD, defaults.primaryTextBold),
                        prefs.getBoolean(PRIMARY_TEXT_ITALIC, defaults.primaryTextItalic),
                        prefs.getBoolean(SECONDARY_TEXT_BOLD, defaults.secondaryTextBold),
                        prefs.getBoolean(SECONDARY_TEXT_ITALIC, defaults.secondaryTextItalic))
                .withFollowThemeTypography(prefs.getBoolean(
                        FOLLOW_THEME_TYPOGRAPHY,
                        defaults.followThemeTypography))
                .withKeyColorOverrides(
                        KeyboardThemeJson.decodeKeyColorOverrides(prefs.getString(KEY_COLOR_OVERRIDES, "")))
                .withLegendStyle(LegendStylePreset.fromPreference(prefs.getString(
                        LEGEND_STYLE_PRESET,
                        defaults.legendStylePreset.preferenceValue)))
                .withPointKeycapStyle(prefs.getBoolean(
                        POINT_KEYCAP_STYLE_ENABLED,
                        defaults.pointKeycapStyleEnabled))
                .withModifierIconPacks(
                        prefs.getString(MODIFIER_ICON_THEME_PACK_ID, defaults.modifierIconThemePackId),
                        prefs.getString(MODIFIER_ICON_OVERRIDE_PACK_ID, defaults.modifierIconOverridePackId))
                .withKeyDisplayPacks(
                        prefs.getString(KEY_DISPLAY_THEME_PACK_ID, defaults.keyDisplayThemePackId),
                        prefs.getString(KEY_DISPLAY_OVERRIDE_PACK_ID, defaults.keyDisplayOverridePackId))
                .withKeyDisplayOverrides(KeyboardThemeJson.decodeKeyDisplayOverrides(jsonObject(
                        prefs.getString(KEY_DISPLAY_OVERRIDES, ""))))
                .withVisualEffects(KeyboardThemeJson.decodeVisualEffects(
                        jsonObject(prefs.getString(VISUAL_EFFECTS, "")),
                        defaults.visualEffects))
                .withAdditionalNumberRowColorMode(AdditionalNumberRowColorMode.fromPreference(prefs.getString(
                        ADDITIONAL_NUMBER_ROW_COLOR_MODE,
                        defaults.additionalNumberRowColorMode.preferenceValue)))
                .withRemoteOptions(
                        prefs.getBoolean(REMOTE_MODE_ENABLED, defaults.remoteModeEnabled),
                        RemoteKeyPreset.fromPreference(prefs.getString(
                                REMOTE_KEY_PRESET,
                                defaults.remoteKeyPreset.preferenceValue)),
                        RemoteImeShortcut.fromPreference(prefs.getString(
                                REMOTE_IME_SHORTCUT,
                                defaults.remoteImeShortcut.preferenceValue)));
        if (ThemeManagementStore.isPairEnabled(context)) {
            String pairedJson = themeJson(context, ThemeManagementStore.resolveSystemThemeId(
                    context, loadSelectedThemeId(context)));
            if (pairedJson != null) {
                KeyboardSettings pairedAppearance = KeyboardThemeJson.importTheme(defaults, pairedJson);
                loaded = loaded.withAppearanceFrom(pairedAppearance);
            }
        }
        return applyAccentPlacementPolicy(context, loaded);
    }

    static void saveSettings(Context context, KeyboardSettings settings) {
        prefs(context).edit()
                .putString(KEYBOARD_MODE_LAST, settings.keyboardMode.preferenceValue)
                .putString(HANDEDNESS_MODE, settings.handednessMode.preferenceValue)
                .putInt(LEFT_MARGIN_DP, settings.leftMarginDp)
                .putInt(RIGHT_MARGIN_DP, settings.rightMarginDp)
                .putInt(HANGUL_LEFT_PADDING_DP, settings.hangulLeftPaddingDp)
                .putInt(HANGUL_RIGHT_PADDING_DP, settings.hangulRightPaddingDp)
                .putInt(ENGLISH_LEFT_PADDING_DP, settings.englishLeftPaddingDp)
                .putInt(ENGLISH_RIGHT_PADDING_DP, settings.englishRightPaddingDp)
                .putInt(HANGUL_MAIN_SPECIAL_GAP_DP, settings.hangulMainSpecialGapDp)
                .putInt(KEYBOARD_TOP_PADDING_DP, settings.keyboardTopPaddingDp)
                .putInt(KEYBOARD_BOTTOM_PADDING_DP, settings.keyboardBottomPaddingDp)
                .putInt(BOTTOM_ROW_TOP_PADDING_DP, settings.bottomRowTopPaddingDp)
                .putInt(NUMBER_ROW_BOTTOM_GAP_DP, settings.numberRowBottomGapDp)
                .putInt(KEYBOARD_HEIGHT_DP, settings.keyboardHeightDp)
                .putInt(HANGUL_KEYBOARD_HEIGHT_DP, settings.hangulKeyboardHeightDp)
                .putInt(ENGLISH_KEYBOARD_HEIGHT_DP, settings.englishKeyboardHeightDp)
                .putBoolean(SHOW_NUMBER_ROW, settings.showNumberRow)
                .putBoolean(SHOW_HANGUL_NUMBER_ROW, settings.showHangulNumberRow)
                .putBoolean(SHOW_ENGLISH_NUMBER_ROW, settings.showEnglishNumberRow)
                .putString(
                        ADDITIONAL_NUMBER_ROW_COLOR_MODE,
                        settings.additionalNumberRowColorMode.preferenceValue)
                .putBoolean(HAPTIC_FEEDBACK_ENABLED, settings.hapticFeedbackEnabled)
                .putInt(HIT_SLOP_DP, settings.hitSlopDp)
                .putInt(GESTURE_THRESHOLD_DP, settings.gestureThresholdDp)
                .putInt(TOUCH_Y_OFFSET_DP, settings.touchYOffsetDp)
                .putInt(REPEAT_START_DELAY_MS, settings.repeatStartDelayMs)
                .putInt(REPEAT_INTERVAL_MS, settings.repeatIntervalMs)
                .putBoolean(
                        ENGLISH_DOUBLE_SPACE_PERIOD_ENABLED,
                        settings.englishDoubleSpacePeriodEnabled)
                .putInt(KEY_IDLE_COLOR, settings.keyIdleColor)
                .putInt(KEY_PRESSED_COLOR, settings.keyPressedColor)
                .putInt(KEYBOARD_BACKGROUND_COLOR, settings.keyboardBackgroundColor)
                .putInt(ACCENT_COLOR, settings.accentColor)
                .putInt(SECONDARY_COLOR, settings.secondaryColor)
                .putInt(FUNCTION_KEY_COLOR, settings.functionKeyColor)
                .putInt(ACCENT_KEY_COLOR, settings.accentKeyColor)
                .putInt(BORDER_COLOR, settings.borderColor)
                .putInt(KEY_BORDER_WIDTH_DP, settings.keyBorderWidthDp)
                .putInt(KEY_ROUNDNESS_DP, settings.keyRoundnessDp)
                .putInt(KEY_GAP_DP, settings.keyGapDp)
                .putInt(HANGUL_KEY_GAP_DP, settings.hangulKeyGapDp)
                .putInt(ENGLISH_KEY_GAP_DP, settings.englishKeyGapDp)
                .putBoolean(KEY_DEPTH_ENABLED, settings.keyDepthEnabled)
                .putInt(KEY_DEPTH_DP, settings.keyDepthDp)
                .putBoolean(CUSTOM_DEPTH_COLOR_ENABLED, settings.customDepthColorEnabled)
                .putInt(DEPTH_COLOR, settings.depthColor)
                .putString(FONT_FAMILY, settings.fontFamily)
                .putInt(PRIMARY_TEXT_SIZE_PERCENT, settings.primaryTextSizePercent)
                .putInt(SECONDARY_TEXT_SIZE_PERCENT, settings.secondaryTextSizePercent)
                .putBoolean(PRIMARY_TEXT_BOLD, settings.primaryTextBold)
                .putBoolean(PRIMARY_TEXT_ITALIC, settings.primaryTextItalic)
                .putBoolean(SECONDARY_TEXT_BOLD, settings.secondaryTextBold)
                .putBoolean(SECONDARY_TEXT_ITALIC, settings.secondaryTextItalic)
                .putBoolean(FOLLOW_THEME_TYPOGRAPHY, settings.followThemeTypography)
                .putBoolean(SHOW_HANGUL_SLIDE_HINTS, settings.showHangulSlideHints)
                .putBoolean(SHOW_ENGLISH_SLIDE_HINTS, settings.showEnglishSlideHints)
                .putBoolean(SHOW_BEGINNER_TOOLTIP_PREVIEW, settings.showBeginnerTooltipPreview)
                .putInt(HANGUL_SPECIAL_COLUMN_PERCENT, settings.hangulSpecialColumnPercent)
                .putString(
                        KEY_COLOR_OVERRIDES,
                        KeyboardThemeJson.encodeKeyColorOverrides(settings.keyColorOverrides))
                .putString(LEGEND_STYLE_PRESET, settings.legendStylePreset.preferenceValue)
                .putBoolean(POINT_KEYCAP_STYLE_ENABLED, settings.pointKeycapStyleEnabled)
                .putString(MODIFIER_ICON_THEME_PACK_ID, settings.modifierIconThemePackId)
                .putString(MODIFIER_ICON_OVERRIDE_PACK_ID, settings.modifierIconOverridePackId)
                .putString(KEY_DISPLAY_THEME_PACK_ID, settings.keyDisplayThemePackId)
                .putString(KEY_DISPLAY_OVERRIDE_PACK_ID, settings.keyDisplayOverridePackId)
                .putString(
                        KEY_DISPLAY_OVERRIDES,
                        KeyboardThemeJson.encodeKeyDisplayOverridesObject(settings.keyDisplayOverrides).toString())
                .putString(
                        VISUAL_EFFECTS,
                        KeyboardThemeJson.encodeVisualEffectsObject(settings.visualEffects).toString())
                .putBoolean(REMOTE_MODE_ENABLED, settings.remoteModeEnabled)
                .putString(REMOTE_KEY_PRESET, settings.remoteKeyPreset.preferenceValue)
                .putString(REMOTE_IME_SHORTCUT, settings.remoteImeShortcut.preferenceValue)
                .apply();
    }

    static void saveRemoteOptions(
            Context context,
            boolean remoteModeEnabled,
            RemoteKeyPreset remoteKeyPreset,
            RemoteImeShortcut remoteImeShortcut) {
        prefs(context).edit()
                .putBoolean(REMOTE_MODE_ENABLED, remoteModeEnabled)
                .putString(
                        REMOTE_KEY_PRESET,
                        (remoteKeyPreset == null ? KeyboardSettings.DEFAULT_REMOTE_KEY_PRESET : remoteKeyPreset)
                                .preferenceValue)
                .putString(
                        REMOTE_IME_SHORTCUT,
                        (remoteImeShortcut == null ? KeyboardSettings.DEFAULT_REMOTE_IME_SHORTCUT : remoteImeShortcut)
                                .preferenceValue)
                .apply();
    }

    static void saveNumberRowVisibility(
            Context context,
            boolean showHangulNumberRow,
            boolean showEnglishNumberRow) {
        prefs(context).edit()
                .putBoolean(SHOW_HANGUL_NUMBER_ROW, showHangulNumberRow)
                .putBoolean(SHOW_ENGLISH_NUMBER_ROW, showEnglishNumberRow)
                .apply();
    }

    static boolean loadRemoteAutoModeEnabled(Context context) {
        return prefs(context).getBoolean(REMOTE_AUTO_MODE_ENABLED, true);
    }

    static void saveRemoteAutoModeEnabled(Context context, boolean enabled) {
        saveBoolean(context, REMOTE_AUTO_MODE_ENABLED, enabled);
    }

    static String loadRemoteAutoModePackages(Context context) {
        return prefs(context).getString(REMOTE_AUTO_MODE_PACKAGES, DEFAULT_REMOTE_AUTO_MODE_PACKAGES);
    }

    static void saveRemoteAutoModePackages(Context context, String packages) {
        saveString(context, REMOTE_AUTO_MODE_PACKAGES, packages);
    }

    static boolean shouldAutoEnableRemoteMode(Context context, String packageName) {
        return loadRemoteAutoModeEnabled(context)
                && packageListContains(loadRemoteAutoModePackages(context), packageName);
    }

    static AppInputProfileOverrides loadAppInputProfileOverrides(Context context) {
        SharedPreferences preferences = prefs(context);
        return AppInputProfileOverrides.decode(
                preferences.getString(APP_PROFILE_OVERRIDES_JSON, ""),
                preferences.getString(APP_PROFILE_ASCII_PACKAGES, ""),
                preferences.getString(APP_PROFILE_NUMBER_ROW_PACKAGES, ""),
                preferences.getString(APP_PROFILE_NO_COMPOSING_PACKAGES, ""),
                preferences.getString(APP_PROFILE_NO_TEXT_CONVENIENCES_PACKAGES, ""));
    }

    static void saveAppInputProfileOverride(
            Context context,
            String packageName,
            AppInputProfileOverride override) {
        AppInputProfileOverrides current = loadAppInputProfileOverrides(context);
        AppInputProfileOverrides next = current.withOverride(packageName, override);
        saveString(context, APP_PROFILE_OVERRIDES_JSON, next.encode());
    }

    static void resetAppInputProfileOverride(Context context, String packageName) {
        String normalized = AppPackageCatalog.normalizePackageName(packageName);
        AppInputProfileOverrides current = loadAppInputProfileOverrides(context);
        saveString(context, APP_PROFILE_OVERRIDES_JSON, current.withoutOverride(normalized).encode());
        saveAppProfileAsciiPackages(context, removePackageToken(current.asciiPackages, normalized));
        saveAppProfileNumberRowPackages(context, removePackageToken(current.numberRowPackages, normalized));
        saveAppProfileNoComposingPackages(context, removePackageToken(current.noComposingPackages, normalized));
        saveAppProfileNoTextConveniencesPackages(
                context, removePackageToken(current.noTextConveniencesPackages, normalized));
    }

    static void clearAllAppInputProfileOverrides(Context context) {
        prefs(context).edit()
                .remove(APP_PROFILE_OVERRIDES_JSON)
                .remove(APP_PROFILE_ASCII_PACKAGES)
                .remove(APP_PROFILE_NUMBER_ROW_PACKAGES)
                .remove(APP_PROFILE_NO_COMPOSING_PACKAGES)
                .remove(APP_PROFILE_NO_TEXT_CONVENIENCES_PACKAGES)
                .apply();
    }

    static String loadAppProfileAsciiPackages(Context context) {
        return prefs(context).getString(APP_PROFILE_ASCII_PACKAGES, "");
    }

    static void saveAppProfileAsciiPackages(Context context, String packages) {
        saveString(context, APP_PROFILE_ASCII_PACKAGES, packages);
    }

    static String loadAppProfileNumberRowPackages(Context context) {
        return prefs(context).getString(APP_PROFILE_NUMBER_ROW_PACKAGES, "");
    }

    static void saveAppProfileNumberRowPackages(Context context, String packages) {
        saveString(context, APP_PROFILE_NUMBER_ROW_PACKAGES, packages);
    }

    static String loadAppProfileNoComposingPackages(Context context) {
        return prefs(context).getString(APP_PROFILE_NO_COMPOSING_PACKAGES, "");
    }

    static void saveAppProfileNoComposingPackages(Context context, String packages) {
        saveString(context, APP_PROFILE_NO_COMPOSING_PACKAGES, packages);
    }

    static String loadAppProfileNoTextConveniencesPackages(Context context) {
        return prefs(context).getString(APP_PROFILE_NO_TEXT_CONVENIENCES_PACKAGES, "");
    }

    static void saveAppProfileNoTextConveniencesPackages(Context context, String packages) {
        saveString(context, APP_PROFILE_NO_TEXT_CONVENIENCES_PACKAGES, packages);
    }

    private static String removePackageToken(String packageList, String packageName) {
        String normalized = AppPackageCatalog.normalizePackageName(packageName);
        StringBuilder kept = new StringBuilder();
        String[] tokens = RuntimeDefaults.stringOrDefault(packageList, "").split("[,\s]+");
        for (String token : tokens) {
            String candidate = AppPackageCatalog.normalizePackageName(token);
            if (candidate.isEmpty() || candidate.equals(normalized)) continue;
            if (kept.length() > 0) kept.append(", ");
            kept.append(candidate);
        }
        return kept.toString();
    }

    static boolean packageListContains(String packageList, String packageName) {
        if (packageList == null || packageName == null) {
            return false;
        }
        String normalizedPackage = packageName.trim();
        if (normalizedPackage.isEmpty()) {
            return false;
        }
        String[] tokens = packageList.split("[,\\s]+");
        for (String token : tokens) {
            if (normalizedPackage.equals(token.trim())) {
                return true;
            }
        }
        return false;
    }

    static KeyboardErgonomicsOptions loadErgonomicsOptions(Context context) {
        SharedPreferences prefs = prefs(context);
        KeyboardErgonomicsOptions defaults = KeyboardErgonomicsOptions.DEFAULT;
        boolean mainKeyCenteringEnabled = prefs.getBoolean(
                ERGONOMIC_MAIN_KEY_CENTERING_ENABLED,
                defaults.mainKeyCenteringEnabled);
        return new KeyboardErgonomicsOptions(
                mainKeyCenteringEnabled,
                prefs.getBoolean(
                        ERGONOMIC_COMPACT_FUNCTION_RAIL_ENABLED,
                        defaults.compactFunctionRailEnabled),
                prefs.getBoolean(
                        ERGONOMIC_HITBOX_ENABLED,
                        defaults.ergonomicHitboxEnabled),
                prefs.getBoolean(
                        ERGONOMIC_POSITION_ADJUST_ENABLED,
                        defaults.ergonomicPositionAdjustEnabled),
                prefs.getBoolean(
                        ERGONOMIC_LEFT_ASSIST_RAIL_ENABLED,
                        defaults.leftAssistRailEnabled),
                prefs.getBoolean(
                        ERGONOMIC_UNIFORM_GRID_GAP_ENABLED,
                        mainKeyCenteringEnabled),
                VisualConsistencyLevel.fromPreference(prefs.getString(
                        ERGONOMIC_VISUAL_CONSISTENCY_LEVEL,
                        defaults.visualConsistencyLevel.preferenceValue)));
    }

    static void saveErgonomicsOptions(Context context, KeyboardErgonomicsOptions options) {
        KeyboardErgonomicsOptions safeOptions = options == null
                ? KeyboardErgonomicsOptions.DEFAULT
                : options;
        prefs(context).edit()
                .putBoolean(
                        ERGONOMIC_MAIN_KEY_CENTERING_ENABLED,
                        safeOptions.mainKeyCenteringEnabled)
                .putBoolean(
                        ERGONOMIC_COMPACT_FUNCTION_RAIL_ENABLED,
                        safeOptions.compactFunctionRailEnabled)
                .putBoolean(ERGONOMIC_HITBOX_ENABLED, safeOptions.ergonomicHitboxEnabled)
                .putBoolean(
                        ERGONOMIC_POSITION_ADJUST_ENABLED,
                        safeOptions.ergonomicPositionAdjustEnabled)
                .putBoolean(
                        ERGONOMIC_LEFT_ASSIST_RAIL_ENABLED,
                        safeOptions.leftAssistRailEnabled)
                .putBoolean(
                        ERGONOMIC_UNIFORM_GRID_GAP_ENABLED,
                        safeOptions.uniformGridGapEnabled)
                .putString(
                        ERGONOMIC_VISUAL_CONSISTENCY_LEVEL,
                        safeOptions.visualConsistencyLevel.preferenceValue)
                .apply();
    }

    static boolean loadDebugKeyBoundsOverlayEnabled(Context context) {
        return prefs(context).getBoolean(DEBUG_KEY_BOUNDS_OVERLAY_ENABLED, false);
    }

    static void saveDebugKeyBoundsOverlayEnabled(Context context, boolean enabled) {
        saveBoolean(context, DEBUG_KEY_BOUNDS_OVERLAY_ENABLED, enabled);
    }

    static AiTextActionSettings loadAiTextActionSettings(Context context) {
        SharedPreferences preferences = prefs(context);
        AiTextActionSettings defaults = AiTextActionSettings.DEFAULT;
        return new AiTextActionSettings(
                preferences.getBoolean(AI_TEXT_ACTIONS_ENABLED, defaults.enabled),
                preferences.getString(AI_TEXT_ACTION_PROVIDER_ID, defaults.providerId),
                preferences.getInt(AI_TEXT_ACTION_TIMEOUT_MS, defaults.timeoutMs),
                preferences.getString(
                        AI_TEXT_ACTION_TRANSLATE_TARGET,
                        defaults.translateTargetLanguage));
    }

    static void saveAiTextActionSettings(Context context, AiTextActionSettings settings) {
        AiTextActionSettings safe = settings == null ? AiTextActionSettings.DEFAULT : settings;
        prefs(context).edit()
                .putBoolean(AI_TEXT_ACTIONS_ENABLED, safe.enabled)
                .putString(AI_TEXT_ACTION_PROVIDER_ID, safe.providerId)
                .putInt(AI_TEXT_ACTION_TIMEOUT_MS, safe.timeoutMs)
                .putString(AI_TEXT_ACTION_TRANSLATE_TARGET, safe.translateTargetLanguage)
                .apply();
    }

    static MotionEffectLevel loadMotionEffectLevel(Context context) {
        return MotionEffectLevel.fromPreference(prefs(context).getString(
                MOTION_EFFECT_LEVEL,
                DEFAULT_MOTION_EFFECT_LEVEL.preferenceValue));
    }

    static void saveMotionEffectLevel(Context context, MotionEffectLevel level) {
        saveString(
                context,
                MOTION_EFFECT_LEVEL,
                (level == null ? DEFAULT_MOTION_EFFECT_LEVEL : level).preferenceValue);
    }

    static AccentPlacementMode loadAccentPlacementMode(Context context) {
        return AccentPlacementMode.fromPreference(prefs(context).getString(
                ACCENT_PLACEMENT_MODE,
                AccentPlacementMode.DEFAULT.preferenceValue));
    }

    static void saveAccentPlacementMode(Context context, AccentPlacementMode mode) {
        saveString(
                context,
                ACCENT_PLACEMENT_MODE,
                (mode == null ? AccentPlacementMode.DEFAULT : mode).preferenceValue);
    }

    static AccentPlacementPolicy loadAccentPlacementPolicy(Context context) {
        SharedPreferences prefs = prefs(context);
        if (prefs.contains(ACCENT_PLACEMENT_TARGETS)) {
            return AccentPlacementPolicy.fromPreference(prefs.getString(
                    ACCENT_PLACEMENT_TARGETS,
                    AccentPlacementPolicy.THEME_DEFAULT_VALUE));
        }
        return AccentPlacementPolicy.fromLegacyMode(loadAccentPlacementMode(context));
    }

    static KeyboardSettings applyAccentPlacementPolicy(Context context, KeyboardSettings settings) {
        AccentPlacementPolicy policy = loadAccentPlacementPolicy(context);
        if (policy.themeDefault) {
            return AccentPlacementPolicy.applyThemeDefaultTo(
                    settings,
                    selectedThemeAppearance(context));
        }
        if (selectedThemeLocksUserAccentPlacement(context)) {
            return settings;
        }
        return policy.applyTo(settings);
    }

    static void saveAccentPlacementPolicy(Context context, AccentPlacementPolicy policy) {
        AccentPlacementPolicy safePolicy = policy == null ? AccentPlacementPolicy.themeDefault() : policy;
        prefs(context).edit()
                .putString(ACCENT_PLACEMENT_TARGETS, safePolicy.toPreferenceValue())
                .putString(ACCENT_PLACEMENT_MODE, AccentPlacementMode.THEME_DEFAULT.preferenceValue)
                .apply();
    }

    private static KeyboardSettings selectedThemeAppearance(Context context) {
        String json = selectedThemeJson(context);
        return json == null ? null : KeyboardThemeJson.importTheme(KeyboardSettings.defaults(), json);
    }

    static boolean selectedThemeLocksUserAccentPlacement(Context context) {
        return KeyboardThemeJson.locksUserAccentPlacement(selectedThemeJson(context));
    }

    private static String selectedThemeJson(Context context) {
        return themeJson(context, ThemeManagementStore.resolveSystemThemeId(
                context, loadSelectedThemeId(context)));
    }

    private static String themeJson(Context context, String selectedThemeId) {
        if (selectedThemeId == null || selectedThemeId.isEmpty()) {
            return null;
        }
        KeyboardThemePreset preset = KeyboardThemePreset.find(selectedThemeId);
        if (preset != null) {
            return preset.json;
        }
        UserThemeStore.UserTheme[] userThemes = UserThemeStore.load(context);
        if (userThemes == null) {
            return null;
        }
        for (UserThemeStore.UserTheme theme : userThemes) {
            if (theme != null && selectedThemeId.equals(theme.id)) {
                return theme.json;
            }
        }
        UserThemeStore.UserTheme externalTheme = ExternalThemeStore.find(context, selectedThemeId);
        if (externalTheme != null) {
            return externalTheme.json;
        }
        return null;
    }

    static void saveKeyboardMode(Context context, KeyboardMode mode) {
        saveString(context, KEYBOARD_MODE_LAST, mode.preferenceValue);
    }

    static KeyboardLayoutProfiles loadLayoutProfiles(Context context) {
        SharedPreferences prefs = prefs(context);
        return new KeyboardLayoutProfiles(
                KeyboardLayoutProfile.fromPreference(
                        prefs.getString(
                                HANGUL_LAYOUT_PROFILE,
                                KeyboardLayoutProfiles.DEFAULT_HANGUL.preferenceValue),
                        KeyboardLayoutProfiles.DEFAULT_HANGUL),
                KeyboardLayoutProfile.fromPreference(
                        prefs.getString(
                                ENGLISH_LAYOUT_PROFILE,
                                KeyboardLayoutProfiles.DEFAULT_ENGLISH.preferenceValue),
                        KeyboardLayoutProfiles.DEFAULT_ENGLISH),
                prefs.getBoolean(
                        DINGUL_DOT_ENTER_KEY_ENABLED,
                        KeyboardLayoutProfiles.DEFAULT_DINGUL_DOT_ENTER_KEY_ENABLED));
    }

    static void saveHangulLayoutProfile(Context context, KeyboardLayoutProfile profile) {
        saveString(
                context,
                HANGUL_LAYOUT_PROFILE,
                (profile == null ? KeyboardLayoutProfiles.DEFAULT_HANGUL : profile).preferenceValue);
    }

    static void saveEnglishLayoutProfile(Context context, KeyboardLayoutProfile profile) {
        saveString(
                context,
                ENGLISH_LAYOUT_PROFILE,
                (profile == null ? KeyboardLayoutProfiles.DEFAULT_ENGLISH : profile).preferenceValue);
    }

    static void saveDingulDotEnterKeyEnabled(Context context, boolean enabled) {
        saveBoolean(context, DINGUL_DOT_ENTER_KEY_ENABLED, enabled);
    }

    static String loadSelectedThemeId(Context context) {
        return prefs(context).getString(SELECTED_THEME_ID, "");
    }

    static void saveSelectedThemeId(Context context, String themeId) {
        saveString(context, SELECTED_THEME_ID, themeId);
    }

    static int loadHapticTickDurationMs(Context context) {
        return clamp(
                prefs(context).getInt(HAPTIC_TICK_DURATION_MS, DEFAULT_HAPTIC_TICK_DURATION_MS),
                MIN_HAPTIC_TICK_DURATION_MS,
                MAX_HAPTIC_TICK_DURATION_MS);
    }

    static int loadHapticTickGapMs(Context context) {
        return clamp(
                prefs(context).getInt(HAPTIC_TICK_GAP_MS, DEFAULT_HAPTIC_TICK_GAP_MS),
                MIN_HAPTIC_TICK_GAP_MS,
                MAX_HAPTIC_TICK_GAP_MS);
    }

    static void saveHapticTickDurationMs(Context context, int durationMs) {
        saveClampedInt(
                context,
                HAPTIC_TICK_DURATION_MS,
                durationMs,
                MIN_HAPTIC_TICK_DURATION_MS,
                MAX_HAPTIC_TICK_DURATION_MS);
    }

    static boolean loadDifferentiatedHapticEnabled(Context context) {
        return prefs(context).getBoolean(DIFFERENTIATED_HAPTIC_ENABLED, true);
    }

    static void saveDifferentiatedHapticEnabled(Context context, boolean enabled) {
        saveBoolean(context, DIFFERENTIATED_HAPTIC_ENABLED, enabled);
    }

    static boolean loadTouchBiasAutoCorrectionEnabled(Context context) {
        return prefs(context).getBoolean(TOUCH_BIAS_AUTO_CORRECTION_ENABLED, true);
    }

    static void saveTouchBiasAutoCorrectionEnabled(Context context, boolean enabled) {
        saveBoolean(context, TOUCH_BIAS_AUTO_CORRECTION_ENABLED, enabled);
    }

    static boolean loadPalmRejectionEnabled(Context context) {
        return prefs(context).getBoolean(PALM_REJECTION_ENABLED, false);
    }

    static void savePalmRejectionEnabled(Context context, boolean enabled) {
        saveBoolean(context, PALM_REJECTION_ENABLED, enabled);
    }

    static boolean loadEnglishSuggestionsEnabled(Context context) {
        return prefs(context).getBoolean(ENGLISH_SUGGESTIONS_ENABLED, true);
    }

    static void saveEnglishSuggestionsEnabled(Context context, boolean enabled) {
        saveBoolean(context, ENGLISH_SUGGESTIONS_ENABLED, enabled);
    }

    static boolean loadEnglishAutoCorrectionEnabled(Context context) {
        return prefs(context).getBoolean(ENGLISH_AUTO_CORRECTION_ENABLED, true);
    }

    static void saveEnglishAutoCorrectionEnabled(Context context, boolean enabled) {
        saveBoolean(context, ENGLISH_AUTO_CORRECTION_ENABLED, enabled);
    }

    static boolean loadSingleTapCommitModeEnabled(Context context) {
        return prefs(context).getBoolean(SINGLE_TAP_COMMIT_MODE_ENABLED, false);
    }

    static void saveSingleTapCommitModeEnabled(Context context, boolean enabled) {
        saveBoolean(context, SINGLE_TAP_COMMIT_MODE_ENABLED, enabled);
    }

    static XrInputMode loadXrInputMode(Context context) {
        return XrInputMode.fromPreference(prefs(context).getString("xr_input_mode", "auto"));
    }

    static void saveXrInputMode(Context context, XrInputMode mode) {
        saveString(context, "xr_input_mode", mode.preferenceValue);
    }

    static int loadXrDistancePercent(Context context) {
        return clamp(prefs(context).getInt("xr_distance_percent", XrPinchGesture.DEFAULT_DISTANCE_PERCENT),
                XrPinchGesture.MIN_DISTANCE_PERCENT, XrPinchGesture.MAX_DISTANCE_PERCENT);
    }

    static void saveXrDistancePercent(Context context, int percent) {
        saveClampedInt(context, "xr_distance_percent", percent,
                XrPinchGesture.MIN_DISTANCE_PERCENT, XrPinchGesture.MAX_DISTANCE_PERCENT);
    }

    static boolean loadXrAdaptiveThreshold(Context context) {
        return prefs(context).getBoolean("xr_adaptive_threshold", true);
    }

    static void saveXrAdaptiveThreshold(Context context, boolean enabled) {
        saveBoolean(context, "xr_adaptive_threshold", enabled);
    }

    static boolean loadXrMagneticFocus(Context context) {
        return prefs(context).getBoolean("xr_magnetic_focus", true);
    }

    static void saveXrMagneticFocus(Context context, boolean enabled) {
        saveBoolean(context, "xr_magnetic_focus", enabled);
    }

    static int loadXrMagneticRadiusDp(Context context) {
        return clamp(prefs(context).getInt("xr_magnetic_radius_dp", XrMagneticFocus.DEFAULT_RADIUS_DP),
                XrMagneticFocus.MIN_RADIUS_DP, XrMagneticFocus.MAX_RADIUS_DP);
    }

    static void saveXrMagneticRadiusDp(Context context, int radius) {
        saveClampedInt(context, "xr_magnetic_radius_dp", radius,
                XrMagneticFocus.MIN_RADIUS_DP, XrMagneticFocus.MAX_RADIUS_DP);
    }

    static boolean loadXrDeadZone(Context context) {
        return prefs(context).getBoolean("xr_dead_zone_smoothing", true);
    }

    static void saveXrDeadZone(Context context, boolean enabled) {
        saveBoolean(context, "xr_dead_zone_smoothing", enabled);
    }

    static boolean loadXrStickyDirection(Context context) {
        return prefs(context).getBoolean("xr_sticky_direction", true);
    }

    static void saveXrStickyDirection(Context context, boolean enabled) {
        saveBoolean(context, "xr_sticky_direction", enabled);
    }

    static boolean loadXrHoldRepeatEnabled(Context context) {
        return prefs(context).getBoolean("xr_hold_repeat", true);
    }

    static void saveXrHoldRepeatEnabled(Context context, boolean enabled) {
        saveBoolean(context, "xr_hold_repeat", enabled);
    }

    static boolean loadXrHangulQwerty(Context context) {
        return prefs(context).getBoolean("xr_hangul_qwerty", false);
    }

    static void saveXrHangulQwerty(Context context, boolean enabled) {
        saveBoolean(context, "xr_hangul_qwerty", enabled);
    }

    static boolean loadXrEnglishQwerty(Context context) {
        return prefs(context).getBoolean("xr_english_qwerty", false);
    }

    static void saveXrEnglishQwerty(Context context, boolean enabled) {
        saveBoolean(context, "xr_english_qwerty", enabled);
    }

    static boolean loadXrHideRear(Context context) {
        return prefs(context).getBoolean("xr_hide_rear", false);
    }

    static void saveXrHideRear(Context context, boolean enabled) {
        saveBoolean(context, "xr_hide_rear", enabled);
    }

    static boolean loadXrSoundEnabled(Context context) {
        return prefs(context).getBoolean("xr_direction_sound", false);
    }

    static void saveXrSoundEnabled(Context context, boolean enabled) {
        saveBoolean(context, "xr_direction_sound", enabled);
    }

    static boolean loadXrLongPressEnabled(Context context) {
        return prefs(context).getBoolean("xr_long_press", false);
    }

    static void saveXrLongPressEnabled(Context context, boolean enabled) {
        saveBoolean(context, "xr_long_press", enabled);
    }

    static boolean loadXrFloatingPanelEnabled(Context context) {
        return prefs(context).getBoolean("xr_floating_panel", false);
    }

    static void saveXrFloatingPanelEnabled(Context context, boolean enabled) {
        saveBoolean(context, "xr_floating_panel", enabled);
    }

    static int loadXrPanelWidthPercent(Context context) {
        return XrPanelGeometry.clamp(prefs(context).getInt("xr_panel_width_percent",
                XrPanelGeometry.DEFAULT_WIDTH_PERCENT), XrPanelGeometry.MIN_WIDTH_PERCENT,
                XrPanelGeometry.MAX_WIDTH_PERCENT);
    }

    static int loadXrPanelHeightDp(Context context) {
        return XrPanelGeometry.clamp(prefs(context).getInt("xr_panel_height_dp",
                XrPanelGeometry.DEFAULT_HEIGHT_DP), XrPanelGeometry.MIN_HEIGHT_DP,
                XrPanelGeometry.MAX_HEIGHT_DP);
    }

    static int loadXrPanelX(Context context) {
        return XrPanelGeometry.clamp(prefs(context).getInt("xr_panel_x", XrPanelGeometry.DEFAULT_X), 0, 1000);
    }

    static int loadXrPanelY(Context context) {
        return XrPanelGeometry.clamp(prefs(context).getInt("xr_panel_y", XrPanelGeometry.DEFAULT_Y), 0, 1000);
    }

    static void saveXrPanelGeometry(Context context, int widthPercent, int heightDp, int x, int y) {
        prefs(context).edit()
                .putInt("xr_panel_width_percent", XrPanelGeometry.clamp(widthPercent,
                        XrPanelGeometry.MIN_WIDTH_PERCENT, XrPanelGeometry.MAX_WIDTH_PERCENT))
                .putInt("xr_panel_height_dp", XrPanelGeometry.clamp(heightDp,
                        XrPanelGeometry.MIN_HEIGHT_DP, XrPanelGeometry.MAX_HEIGHT_DP))
                .putInt("xr_panel_x", XrPanelGeometry.clamp(x, 0, 1000))
                .putInt("xr_panel_y", XrPanelGeometry.clamp(y, 0, 1000))
                .apply();
    }

    static boolean loadTransparentOverlayInputEnabled(Context context) {
        return prefs(context).getBoolean(
                TRANSPARENT_OVERLAY_INPUT_ENABLED,
                DEFAULT_TRANSPARENT_OVERLAY_INPUT_ENABLED);
    }

    static void saveTransparentOverlayInputEnabled(Context context, boolean enabled) {
        saveBoolean(context, TRANSPARENT_OVERLAY_INPUT_ENABLED, enabled);
    }

    static TransparentOverlayStyle loadTransparentOverlayStyle(Context context) {
        return TransparentOverlayStyle.fromPreference(
                prefs(context).getString(
                        TRANSPARENT_OVERLAY_STYLE,
                        TransparentOverlayStyle.TRANSLUCENT_KEYS.preferenceValue));
    }

    static void saveTransparentOverlayStyle(Context context, TransparentOverlayStyle style) {
        TransparentOverlayStyle safeStyle = style == null
                ? TransparentOverlayStyle.TRANSLUCENT_KEYS
                : style;
        saveString(context, TRANSPARENT_OVERLAY_STYLE, safeStyle.preferenceValue);
    }

    static boolean loadWatchRadialInputEnabled(Context context) {
        return prefs(context).getBoolean(
                WATCH_RADIAL_INPUT_ENABLED,
                DEFAULT_WATCH_RADIAL_INPUT_ENABLED);
    }

    static void saveWatchRadialInputEnabled(Context context, boolean enabled) {
        saveBoolean(context, WATCH_RADIAL_INPUT_ENABLED, enabled);
    }

    static int loadSingleTapStartHoldMs(Context context) {
        return clamp(
                prefs(context).getInt(SINGLE_TAP_START_HOLD_MS, DEFAULT_SINGLE_TAP_START_HOLD_MS),
                MIN_SINGLE_TAP_HOLD_MS,
                MAX_SINGLE_TAP_HOLD_MS);
    }

    static void saveSingleTapStartHoldMs(Context context, int valueMs) {
        saveClampedInt(
                context,
                SINGLE_TAP_START_HOLD_MS,
                valueMs,
                MIN_SINGLE_TAP_HOLD_MS,
                MAX_SINGLE_TAP_HOLD_MS);
    }

    static int loadSingleTapCommitHoldMs(Context context) {
        return clamp(
                prefs(context).getInt(SINGLE_TAP_COMMIT_HOLD_MS, DEFAULT_SINGLE_TAP_COMMIT_HOLD_MS),
                MIN_SINGLE_TAP_HOLD_MS,
                MAX_SINGLE_TAP_HOLD_MS);
    }

    static void saveSingleTapCommitHoldMs(Context context, int valueMs) {
        saveClampedInt(
                context,
                SINGLE_TAP_COMMIT_HOLD_MS,
                valueMs,
                MIN_SINGLE_TAP_HOLD_MS,
                MAX_SINGLE_TAP_HOLD_MS);
    }

    static boolean loadClipboardHistoryEnabled(Context context) {
        return prefs(context).getBoolean(CLIPBOARD_HISTORY_ENABLED, false);
    }

    static void saveClipboardHistoryEnabled(Context context, boolean enabled) {
        saveBoolean(context, CLIPBOARD_HISTORY_ENABLED, enabled);
    }

    static DingulVowelGestureProfile loadDingulVowelGestureProfile(Context context) {
        return DingulVowelGestureProfile.fromPreference(prefs(context).getString(
                DINGUL_VOWEL_GESTURE_PROFILE,
                DingulVowelGestureProfile.DEFAULT.preferenceValue));
    }

    static void saveDingulVowelGestureProfile(Context context, DingulVowelGestureProfile profile) {
        saveString(
                context,
                DINGUL_VOWEL_GESTURE_PROFILE,
                (profile == null ? DingulVowelGestureProfile.DEFAULT : profile).preferenceValue);
    }

    static long loadInputLearningEpoch(Context context) {
        return LearningEpoch.current(context);
    }

    static long resetInputLearningEpoch(Context context) {
        return LearningEpoch.reset(context);
    }

    static boolean loadDebugShowResolverScores(Context context) {
        return prefs(context).getBoolean(DEBUG_SHOW_RESOLVER_SCORES, false);
    }

    static void saveDebugShowResolverScores(Context context, boolean enabled) {
        saveBoolean(context, DEBUG_SHOW_RESOLVER_SCORES, enabled);
    }

    static InputAssistanceMode loadInputAssistanceMode(Context context) {
        return InputAssistanceMode.valueOfPreference(prefs(context).getString(
                INPUT_ASSISTANCE_MODE,
                InputAssistanceMode.CUSTOM.toString()));
    }

    static void saveInputAssistanceMode(Context context, InputAssistanceMode mode) {
        saveString(
                context,
                INPUT_ASSISTANCE_MODE,
                (mode == null ? InputAssistanceMode.CUSTOM : mode).toString());
    }

    static boolean loadShowCurrentAppProfile(Context context) {
        return prefs(context).getBoolean(SHOW_CURRENT_APP_PROFILE, false);
    }

    static void saveShowCurrentAppProfile(Context context, boolean enabled) {
        saveBoolean(context, SHOW_CURRENT_APP_PROFILE, enabled);
    }

    static int loadSpacebarCursorDeadZoneDp(Context context) {
        return clamp(
                prefs(context).getInt(SPACEBAR_CURSOR_DEAD_ZONE_DP, DEFAULT_SPACEBAR_CURSOR_DEAD_ZONE_DP),
                MIN_SPACEBAR_CURSOR_DEAD_ZONE_DP,
                MAX_SPACEBAR_CURSOR_DEAD_ZONE_DP);
    }

    static void saveSpacebarCursorDeadZoneDp(Context context, int valueDp) {
        saveClampedInt(
                context,
                SPACEBAR_CURSOR_DEAD_ZONE_DP,
                valueDp,
                MIN_SPACEBAR_CURSOR_DEAD_ZONE_DP,
                MAX_SPACEBAR_CURSOR_DEAD_ZONE_DP);
    }

    static void saveHapticTickGapMs(Context context, int gapMs) {
        saveClampedInt(context, HAPTIC_TICK_GAP_MS, gapMs, MIN_HAPTIC_TICK_GAP_MS, MAX_HAPTIC_TICK_GAP_MS);
    }

    static boolean loadShowConsonantPreview(Context context) {
        return prefs(context).getBoolean(SHOW_CONSONANT_PREVIEW, true);
    }

    static boolean loadShowVowelPreview(Context context) {
        return prefs(context).getBoolean(SHOW_VOWEL_PREVIEW, true);
    }

    static void saveShowConsonantPreview(Context context, boolean enabled) {
        saveBoolean(context, SHOW_CONSONANT_PREVIEW, enabled);
    }

    static void saveShowVowelPreview(Context context, boolean enabled) {
        saveBoolean(context, SHOW_VOWEL_PREVIEW, enabled);
    }

    static boolean loadShowHangulConsonantSlideHints(Context context) {
        SharedPreferences prefs = prefs(context);
        if (prefs.contains(SHOW_HANGUL_CONSONANT_SLIDE_HINTS)) {
            return prefs.getBoolean(SHOW_HANGUL_CONSONANT_SLIDE_HINTS, true);
        }
        return prefs.getBoolean(SHOW_HANGUL_SLIDE_HINTS, true);
    }

    static boolean loadShowHangulVowelSlideHints(Context context) {
        SharedPreferences prefs = prefs(context);
        if (prefs.contains(SHOW_HANGUL_VOWEL_SLIDE_HINTS)) {
            return prefs.getBoolean(SHOW_HANGUL_VOWEL_SLIDE_HINTS, true);
        }
        return prefs.getBoolean(SHOW_HANGUL_SLIDE_HINTS, true);
    }

    static boolean loadShowSpacebarSlideHints(Context context) {
        return prefs(context).getBoolean(SHOW_SPACEBAR_SLIDE_HINTS, true);
    }

    static void saveShowHangulConsonantSlideHints(Context context, boolean enabled) {
        saveBoolean(context, SHOW_HANGUL_CONSONANT_SLIDE_HINTS, enabled);
    }

    static void saveShowHangulVowelSlideHints(Context context, boolean enabled) {
        saveBoolean(context, SHOW_HANGUL_VOWEL_SLIDE_HINTS, enabled);
    }

    static void saveShowSpacebarSlideHints(Context context, boolean enabled) {
        saveBoolean(context, SHOW_SPACEBAR_SLIDE_HINTS, enabled);
    }

    static void saveHandednessPreset(Context context, KeyboardSettings settings) {
        prefs(context).edit()
                .putString(HANDEDNESS_MODE, settings.handednessMode.preferenceValue)
                .putInt(LEFT_MARGIN_DP, settings.leftMarginDp)
                .putInt(RIGHT_MARGIN_DP, settings.rightMarginDp)
                .putInt(HANGUL_LEFT_PADDING_DP, settings.hangulLeftPaddingDp)
                .putInt(HANGUL_RIGHT_PADDING_DP, settings.hangulRightPaddingDp)
                .putInt(ENGLISH_LEFT_PADDING_DP, settings.englishLeftPaddingDp)
                .putInt(ENGLISH_RIGHT_PADDING_DP, settings.englishRightPaddingDp)
                .apply();
    }

    static String loadReservedPhrase(Context context, GestureAction action) {
        return prefs(context).getString(reservedPhraseKey(action), defaultReservedPhrase(action));
    }

    static void saveReservedPhrase(Context context, GestureAction action, String value) {
        saveString(context, reservedPhraseKey(action), value);
    }

    static String loadReservedPhraseForCommand(Context context, String command) {
        return loadReservedPhrase(context, reservedActionForCommand(command));
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    private static void saveBoolean(Context context, String key, boolean value) {
        prefs(context).edit().putBoolean(key, value).apply();
    }

    private static void saveString(Context context, String key, String value) {
        prefs(context).edit().putString(key, value == null ? "" : value).apply();
    }

    private static void saveClampedInt(Context context, String key, int value, int min, int max) {
        prefs(context).edit().putInt(key, clamp(value, min, max)).apply();
    }

    private static JSONObject jsonObject(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return new JSONObject(json);
        } catch (JSONException exception) {
            return null;
        }
    }

    private static GestureAction reservedActionForCommand(String command) {
        if (KeyboardCommands.CMD_RESERVED_LEFT.equals(command)) {
            return GestureAction.LEFT;
        }
        if (KeyboardCommands.CMD_RESERVED_RIGHT.equals(command)) {
            return GestureAction.RIGHT;
        }
        if (KeyboardCommands.CMD_RESERVED_UP.equals(command)) {
            return GestureAction.UP;
        }
        return GestureAction.TAP;
    }

    private static String reservedPhraseKey(GestureAction action) {
        if (action == GestureAction.LEFT) {
            return RESERVED_LEFT_TEXT;
        }
        if (action == GestureAction.RIGHT) {
            return RESERVED_RIGHT_TEXT;
        }
        if (action == GestureAction.UP) {
            return RESERVED_UP_TEXT;
        }
        return RESERVED_TAP_TEXT;
    }

    private static String defaultReservedPhrase(GestureAction action) {
        return action == GestureAction.TAP ? DEFAULT_RESERVED_TAP_TEXT : "";
    }

    private static int migrateLegacyDefault(
            SharedPreferences prefs,
            String key,
            int value,
            int legacyDefault,
            int newDefault) {
        boolean explicitLegacyValue = prefs.contains(key) && value == legacyDefault;
        boolean explicitLegacyMarigoldTextValue = PRIMARY_TEXT_SIZE_PERCENT.equals(key)
                && prefs.contains(key)
                && value == 94;
        boolean legacySingleHeightValue = !prefs.contains(key)
                && prefs.contains(KEYBOARD_HEIGHT_DP)
                && isHeightKey(key)
                && value == LEGACY_DEFAULT_ENGLISH_HEIGHT_DP;
        return explicitLegacyValue || explicitLegacyMarigoldTextValue || legacySingleHeightValue
                ? newDefault
                : value;
    }

    private static int layoutPadding(
            SharedPreferences prefs,
            String key,
            String legacyKey,
            int legacyValue,
            int defaultValue) {
        if (prefs.contains(key)) {
            return prefs.getInt(key, defaultValue);
        }
        if (prefs.contains(legacyKey)) {
            return legacyValue;
        }
        return defaultValue;
    }

    private static boolean isHeightKey(String key) {
        return HANGUL_KEYBOARD_HEIGHT_DP.equals(key) || ENGLISH_KEYBOARD_HEIGHT_DP.equals(key);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int hangulSpecialColumnPercent(SharedPreferences prefs, KeyboardSettings defaults) {
        if (prefs.contains(HANGUL_SPECIAL_COLUMN_PERCENT)) {
            return prefs.getInt(HANGUL_SPECIAL_COLUMN_PERCENT, defaults.hangulSpecialColumnPercent);
        }
        if (prefs.contains(HANGUL_MAIN_KEY_UNITS)) {
            return KeyboardSettings.specialPercentForMainRegionRatio(prefs.getInt(
                    HANGUL_MAIN_KEY_UNITS,
                    5));
        }
        return defaults.hangulSpecialColumnPercent;
    }

    private static boolean showHangulNumberRow(SharedPreferences prefs, KeyboardSettings defaults) {
        if (prefs.contains(SHOW_HANGUL_NUMBER_ROW)) {
            return prefs.getBoolean(SHOW_HANGUL_NUMBER_ROW, defaults.showHangulNumberRow);
        }
        if (prefs.contains(SHOW_NUMBER_ROW)) {
            return prefs.getBoolean(SHOW_NUMBER_ROW, defaults.showHangulNumberRow);
        }
        return defaults.showHangulNumberRow;
    }

    private static boolean showEnglishNumberRow(SharedPreferences prefs, KeyboardSettings defaults) {
        if (prefs.contains(SHOW_ENGLISH_NUMBER_ROW)) {
            return prefs.getBoolean(SHOW_ENGLISH_NUMBER_ROW, defaults.showEnglishNumberRow);
        }
        if (prefs.contains(SHOW_NUMBER_ROW)) {
            return prefs.getBoolean(SHOW_NUMBER_ROW, defaults.showEnglishNumberRow);
        }
        return defaults.showEnglishNumberRow;
    }
}
