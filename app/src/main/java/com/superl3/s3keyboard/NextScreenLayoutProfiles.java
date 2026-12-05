package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import android.content.Context;
import android.content.SharedPreferences;

/** Independent, opt-in screen profiles. Missing entries inherit the live legacy settings. */
final class NextScreenLayoutProfiles {
    enum Mode { FULL, LEFT, RIGHT, BALANCED, SPLIT }
    static final int MAX_PROFILES = 24;
    static final String STORAGE_FILE = "next_screen_layout";
    static final String STORAGE_KEY = "next_screen_layout_profiles_v1";
    static final NextScreenLayoutProfiles EMPTY = new NextScreenLayoutProfiles(Collections.emptyMap());

    static final class Spec {
        final Mode mode;
        final int heightDp, leftDp, rightDp, keyGapDp, rowGapDp, functionPercent;
        final int topDp, bottomDp, bottomRowGapDp, numberGapDp, specialGapDp;
        final int dingulSpecialPercent, widthPercent, splitGapDp;
        final boolean numberRow, cursorPad;
        final List<String> bottomOrder;

        Spec(Mode mode, int heightDp, int leftDp, int rightDp, int keyGapDp, int rowGapDp,
             int functionPercent, int topDp, int bottomDp, int bottomRowGapDp, int numberGapDp,
             int specialGapDp, int dingulSpecialPercent, int widthPercent, int splitGapDp,
             boolean numberRow, boolean cursorPad, List<String> bottomOrder) {
            this.mode = Objects.requireNonNull(mode);
            this.heightDp = check(heightDp, 150, 430);
            this.leftDp = check(leftDp, 0, 64);
            this.rightDp = check(rightDp, 0, 64);
            this.keyGapDp = check(keyGapDp, 0, 18);
            this.rowGapDp = check(rowGapDp, 0, 20);
            this.functionPercent = check(functionPercent, 50, 150);
            this.topDp = check(topDp, 0, 24);
            this.bottomDp = check(bottomDp, 0, 24);
            this.bottomRowGapDp = check(bottomRowGapDp, 0, 24);
            this.numberGapDp = check(numberGapDp, 0, 24);
            this.specialGapDp = check(specialGapDp, 0, 24);
            this.dingulSpecialPercent = check(dingulSpecialPercent, 10, 30);
            this.widthPercent = check(widthPercent, 60, 100);
            this.splitGapDp = check(splitGapDp, 24, 240);
            this.numberRow = numberRow;
            this.cursorPad = cursorPad;
            List<String> copy = new ArrayList<>();
            for (String id : Objects.requireNonNull(bottomOrder)) {
                if (id == null || id.length() > 128 || !id.matches("[a-z0-9_/-]+")
                        || !id.contains("/key/cmd-") || copy.contains(id) || copy.size() >= 12)
                    throw new IllegalArgumentException("Invalid bottom key order");
                copy.add(id);
            }
            this.bottomOrder = Collections.unmodifiableList(copy);
        }

        /** Snapshot only when a user opts into editing this profile; no global migration writes. */
        static Spec fromLegacy(KeyboardSettings s) {
            return new Spec(Mode.FULL, s.keyboardHeightDp, s.activeLeftPaddingDp(),
                    s.activeRightPaddingDp(), s.keyGapDp, 0, 100, s.keyboardTopPaddingDp,
                    s.keyboardBottomPaddingDp, s.bottomRowTopPaddingDp, s.numberRowBottomGapDp,
                    s.hangulMainSpecialGapDp, s.hangulSpecialColumnPercent, 80, 96,
                    s.keyboardMode == KeyboardMode.ENGLISH ? s.showEnglishNumberRow : s.showHangulNumberRow,
                    false, Collections.emptyList());
        }

        KeyboardSettings apply(KeyboardSettings s) {
            // Preserve the other language, theme, action mappings and forced-number-row policy.
            KeyboardSettings result = s.withActiveHeight(heightDp)
                    .withLayoutSpacing(specialGapDp, topDp, bottomDp, bottomRowGapDp)
                    .withNumberRowBottomGap(numberGapDp)
                    .withHangulSpecialColumnPercent(dingulSpecialPercent);
            if (s.keyboardMode == KeyboardMode.ENGLISH) {
                return result.withEnglishSidePadding(leftDp, rightDp).withEnglishKeyGap(keyGapDp)
                        .withEnglishNumberRow(numberRow);
            }
            return result.withHangulSidePadding(leftDp, rightDp).withHangulKeyGap(keyGapDp)
                    .withHangulNumberRow(numberRow);
        }

        private String encode() {
            return mode + "," + heightDp + "," + leftDp + "," + rightDp + "," + keyGapDp
                    + "," + rowGapDp + "," + functionPercent + "," + topDp + "," + bottomDp
                    + "," + bottomRowGapDp + "," + numberGapDp + "," + specialGapDp
                    + "," + dingulSpecialPercent + "," + widthPercent + "," + splitGapDp
                    + "," + (numberRow ? 1 : 0) + "," + (cursorPad ? 1 : 0)
                    + "," + joinOrder(bottomOrder);
        }

        private static String joinOrder(List<String> order) {
            StringBuilder value = new StringBuilder();
            for (String id : order) {
                if (value.length() > 0) value.append(';');
                value.append(id);
            }
            return value.toString();
        }

        private static Spec decode(String text) {
            String[] a = text.split(",", -1);
            if (a.length != 18) throw new IllegalArgumentException("Invalid screen profile");
            int[] n = new int[16];
            for (int i = 0; i < n.length; i++) n[i] = Integer.parseInt(a[i + 1]);
            List<String> order = a[17].isEmpty() ? Collections.emptyList()
                    : java.util.Arrays.asList(a[17].split(";", -1));
            return new Spec(Mode.valueOf(a[0]), n[0], n[1], n[2], n[3], n[4], n[5],
                    n[6], n[7], n[8], n[9], n[10], n[11], n[12], n[13],
                    check(n[14], 0, 1) == 1, check(n[15], 0, 1) == 1, order);
        }
    }

    /** Dedicated preference namespace. Unknown schema remains untouched, including on save. */
    static NextScreenLayoutProfiles load(Context context) {
        return decode(prefs(context).getString(STORAGE_KEY, null));
    }

    static synchronized boolean saveProfile(Context context, NextViewport.Profile profile, Spec spec) {
        SharedPreferences preferences = prefs(context);
        NextScreenLayoutProfiles current = decode(preferences.getString(STORAGE_KEY, null));
        return preferences.edit().putString(STORAGE_KEY, current.with(profile, spec).encode()).commit();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(STORAGE_FILE, Context.MODE_PRIVATE);
    }

    private final Map<String, Spec> entries;

    private NextScreenLayoutProfiles(Map<String, Spec> entries) {
        this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
    }

    Spec get(NextViewport.Profile profile) { return entries.get(profile.id()); }

    NextScreenLayoutProfiles with(NextViewport.Profile profile, Spec spec) {
        String id = profile.id();
        validateId(id);
        Map<String, Spec> next = new LinkedHashMap<>(entries);
        if (spec == null) next.remove(id);
        else next.put(id, spec);
        if (next.size() > MAX_PROFILES) throw new IllegalArgumentException("Too many profiles");
        return new NextScreenLayoutProfiles(next);
    }

    String encode() {
        StringBuilder out = new StringBuilder("1");
        for (Map.Entry<String, Spec> e : entries.entrySet())
            out.append('\n').append(e.getKey()).append('=').append(e.getValue().encode());
        return out.toString();
    }

    /** Reject unknown/corrupt schema; caller must retain original bytes, not overwrite them. */
    static NextScreenLayoutProfiles decode(String text) {
        if (text == null || text.isEmpty()) return EMPTY;
        if (text.length() > 32768) throw new IllegalArgumentException("Profile storage too large");
        String[] lines = text.split("\\n", -1);
        if (!"1".equals(lines[0]) || lines.length > MAX_PROFILES + 1)
            throw new IllegalArgumentException("Unsupported screen profile schema");
        Map<String, Spec> result = new LinkedHashMap<>();
        for (int i = 1; i < lines.length; i++) {
            int eq = lines[i].indexOf('=');
            if (eq <= 0) throw new IllegalArgumentException("Invalid profile entry");
            String id = lines[i].substring(0, eq);
            validateId(id);
            if (result.put(id, Spec.decode(lines[i].substring(eq + 1))) != null)
                throw new IllegalArgumentException("Duplicate profile");
        }
        return new NextScreenLayoutProfiles(result);
    }

    private static void validateId(String id) {
        if (!id.matches("(hangul|english)/(dingul|qwerty)/normal/(compact|medium|expanded)/(portrait|landscape)"))
            throw new IllegalArgumentException("Unsupported profile scope");
    }

    private static int check(int value, int min, int max) {
        if (value < min || value > max) throw new IllegalArgumentException("Profile value outside bounds");
        return value;
    }
}
