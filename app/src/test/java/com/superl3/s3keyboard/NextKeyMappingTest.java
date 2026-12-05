package com.superl3.s3keyboard;

import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public final class NextKeyMappingTest {
    static NextKeyMapping.Catalog catalog(KeyboardSettings s, KeyboardSurface surface, KeyboardLayoutProfiles p) {
        return new NextKeyMapping.Catalog(NextKeyMapping.scope(s, surface, p), KeyboardLayoutFactory.build(s, surface, p));
    }

    @Test public void existingFactoryKeysAreIdentifiableForEverySurfaceAndProfile() {
        for (KeyboardMode mode : KeyboardMode.values()) {
            for (KeyboardLayoutProfile profile : KeyboardLayoutProfile.values()) {
                for (KeyboardSurface surface : KeyboardSurface.values()) {
                    KeyboardSettings settings = KeyboardSettings.defaults().withKeyboardMode(mode);
                    KeyboardLayoutProfiles profiles = new KeyboardLayoutProfiles(profile, profile);
                    NextKeyMapping.Catalog catalog = catalog(settings, surface, profiles);
                    assertFalse(catalog.keys().isEmpty());
                    for (GestureKey key : catalog.keys().values())
                        for (GestureAction action : GestureAction.values())
                            assertEquals(key.valueFor(action), catalog.resolve(key, false, action,
                                    NextKeyMapping.Overrides.EMPTY, NextEditorSessionTest.normal()));
                }
            }
        }
        KeyboardSettings remote = KeyboardSettings.defaults().withRemoteOptions(
                true, RemoteKeyPreset.PC_KEYBOARD, RemoteImeShortcut.ALT_SHIFT);
        assertFalse(catalog(remote, KeyboardSurface.NORMAL, KeyboardLayoutProfiles.defaults()).keys().isEmpty());
    }

    @Test public void idsSurviveNumberRowAndHandednessAndDistinguishExplicitDisable() {
        KeyboardSettings s = KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.ENGLISH).withNumberRow(false);
        KeyboardLayoutProfiles profiles = KeyboardLayoutProfiles.defaults();
        NextKeyMapping.Catalog a = catalog(s, KeyboardSurface.NORMAL, profiles);
        NextKeyMapping.Catalog b = catalog(s.withNumberRow(true).withHandednessPreset(HandednessMode.LEFT),
                KeyboardSurface.NORMAL, profiles);
        assertTrue(b.keys().keySet().containsAll(a.keys().keySet()));
        GestureKey key = a.keys().values().iterator().next();
        String id = a.idOf(key, false);
        NextKeyMapping.Overrides overrides = new NextKeyMapping.Overrides(1,
                Collections.singletonMap(id, Collections.singletonMap(GestureAction.UP, NextKeyMapping.Binding.DISABLED)));
        assertEquals(KeyboardCommands.CMD_NOOP, a.resolve(key, false, GestureAction.UP, overrides, NextEditorSessionTest.normal()));
        assertEquals(key.valueFor(GestureAction.UP), a.resolve(key, false, GestureAction.UP, overrides,
                NextEditorSessionTest.session(android.text.InputType.TYPE_CLASS_TEXT, 0, true, true)));
        assertTrue(new NextKeyMapping.Overrides(0, Collections.emptyMap()).entries.isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new NextKeyMapping.Overrides(2, Collections.emptyMap()));
        assertThrows(IllegalArgumentException.class, () -> NextKeyMapping.Binding.value("__unknown__"));
        assertThrows(IllegalArgumentException.class, () -> NextKeyMapping.Binding.value(KeyboardCommands.CMD_REMOTE_ESC));
        assertNotNull(NextKeyMapping.Binding.value(NextPanelSession.Command.OPEN_EMOJI.wireId()));
    }
}
