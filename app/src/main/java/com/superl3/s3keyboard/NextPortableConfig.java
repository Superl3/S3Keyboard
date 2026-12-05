package com.superl3.s3keyboard;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONException;
import org.json.JSONObject;

/** Portable mappings and screen profiles only; deliberately excludes learning, clipboard history and consent. */
final class NextPortableConfig {
    static final String KEYS = "keyMappings";
    static final String SCREENS = "screenProfiles";
    final String mappings;
    final String screens;

    private NextPortableConfig(String mappings, String screens) {
        this.mappings = NextCustomKeyStore.encode(NextCustomKeyStore.decode(mappings));
        this.screens = NextScreenLayoutProfiles.decode(screens).encode();
    }

    static NextPortableConfig empty() { return new NextPortableConfig(null, null); }

    static NextPortableConfig read(Context context) {
        synchronized (NextCustomKeyStore.SAVE_LOCK) {
            synchronized (NextScreenLayoutProfiles.class) {
                return new NextPortableConfig(keys(context).getString(NextCustomKeyStore.KEY, null),
                        profiles(context).getString(NextScreenLayoutProfiles.STORAGE_KEY, null));
            }
        }
    }

    static NextPortableConfig decode(JSONObject object) {
        if (object == null || object.length() != 2 || !(object.opt(KEYS) instanceof String)
                || !(object.opt(SCREENS) instanceof String))
            throw new IllegalArgumentException("Invalid portable NewSwipe configuration");
        return new NextPortableConfig((String)object.opt(KEYS), (String)object.opt(SCREENS));
    }

    JSONObject encode() throws JSONException {
        return new JSONObject().put(KEYS, mappings).put(SCREENS, screens);
    }

    void apply(Context context) {
        synchronized (NextCustomKeyStore.SAVE_LOCK) {
            synchronized (NextScreenLayoutProfiles.class) {
                SharedPreferences keys = keys(context), profiles = profiles(context);
                String oldKeys = keys.getString(NextCustomKeyStore.KEY, null);
                String oldScreens = profiles.getString(NextScreenLayoutProfiles.STORAGE_KEY, null);
                // Never destroy data from an unsupported future schema.
                new NextPortableConfig(oldKeys, oldScreens);
                try {
                    if (!write(keys, NextCustomKeyStore.KEY, mappings)
                            || !write(profiles, NextScreenLayoutProfiles.STORAGE_KEY, screens))
                        throw new IllegalStateException("NewSwipe configuration commit failed");
                } catch (RuntimeException failed) {
                    boolean restoredKeys = write(keys, NextCustomKeyStore.KEY, oldKeys);
                    boolean restoredScreens = write(profiles, NextScreenLayoutProfiles.STORAGE_KEY, oldScreens);
                    if (!restoredKeys || !restoredScreens)
                        throw new IllegalStateException("NewSwipe rollback failed", failed);
                    throw failed;
                }
            }
        }
    }

    private static boolean write(SharedPreferences prefs, String key, String value) {
        SharedPreferences.Editor editor = prefs.edit();
        return (value == null ? editor.remove(key) : editor.putString(key,value)).commit();
    }

    private static SharedPreferences keys(Context context) {
        return context.getApplicationContext().getSharedPreferences(NextCustomKeyStore.PREFS, Context.MODE_PRIVATE);
    }
    private static SharedPreferences profiles(Context context) {
        return context.getApplicationContext().getSharedPreferences(NextScreenLayoutProfiles.STORAGE_FILE, Context.MODE_PRIVATE);
    }
}
