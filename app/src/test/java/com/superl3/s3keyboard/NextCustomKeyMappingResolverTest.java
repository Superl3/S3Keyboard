package com.superl3.s3keyboard;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;

public final class NextCustomKeyMappingResolverTest {
    private static NextKeyMapping.Catalog catalog(KeyboardSettings settings, KeyboardLayoutProfiles profiles,
                                                   KeyboardSurface surface) {
        return new NextKeyMapping.Catalog(NextKeyMapping.scope(settings, surface, profiles),
                KeyboardLayoutFactory.build(settings, surface, profiles));
    }

    private static GestureKey key(NextKeyMapping.Catalog catalog, String tap) {
        for (GestureKey key : catalog.keys().values()) if (tap.equals(key.tap)) return key;
        throw new AssertionError("Missing key " + tap);
    }

    private static NextKeyMapping.Catalog english() {
        return catalog(KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.ENGLISH),
                KeyboardLayoutProfiles.defaults(), KeyboardSurface.NORMAL);
    }

    private static NextKeyMapping.Overrides set(NextKeyMapping.Catalog c, GestureKey k, GestureAction action,
                                                 NextKeyMapping.Binding b) {
        return NextCustomKeyMappingResolver.set(NextKeyMapping.Overrides.EMPTY, c, k, false, action, b);
    }

    private static String resolve(NextKeyMapping.Catalog c, GestureKey k, GestureAction a,
                                  NextKeyMapping.Overrides o, NextEditorSession session) {
        return NextCustomKeyMappingResolver.resolve(c, k, false, a, o, session);
    }

    @Test public void emptyOverridesPreserveActualFactoryForEveryLayoutAndSurface() {
        for (KeyboardMode mode : KeyboardMode.values())
            for (KeyboardLayoutProfile profile : KeyboardLayoutProfile.values())
                for (KeyboardSurface surface : KeyboardSurface.values()) {
                    NextKeyMapping.Catalog c = catalog(KeyboardSettings.defaults().withKeyboardMode(mode),
                            new KeyboardLayoutProfiles(profile, profile), surface);
                    for (GestureKey k : c.keys().values())
                        for (GestureAction a : GestureAction.values())
                            assertEquals(k.valueFor(a), resolve(c, k, a, NextKeyMapping.Overrides.EMPTY,
                                    NextEditorSessionTest.normal()));
                }
    }

    @Test public void overrideDisableInheritAndResetAreIndependentAndImmutable() {
        NextKeyMapping.Catalog c = english();
        GestureKey enter = key(c, KeyboardCommands.CMD_ENTER);
        NextKeyMapping.Overrides original = set(c, enter, GestureAction.UP,
                NextCustomKeyMappingResolver.Action.CLIPBOARD.binding());
        String id = c.idOf(enter, false);
        assertEquals(KeyboardCommands.CMD_CLIPBOARD_PANEL,
                resolve(c, enter, GestureAction.UP, original, NextEditorSessionTest.normal()));
        NextKeyMapping.Overrides disabled = NextCustomKeyMappingResolver.set(original, c, enter, false,
                GestureAction.DOWN, NextKeyMapping.Binding.DISABLED);
        assertEquals(KeyboardCommands.CMD_NOOP,
                resolve(c, enter, GestureAction.DOWN, disabled, NextEditorSessionTest.normal()));
        assertSame(NextKeyMapping.Binding.INHERIT, original.get(id, GestureAction.DOWN));
        NextKeyMapping.Overrides inherit = NextCustomKeyMappingResolver.set(disabled, c, enter, false,
                GestureAction.UP, NextKeyMapping.Binding.INHERIT);
        assertEquals(enter.valueFor(GestureAction.UP),
                resolve(c, enter, GestureAction.UP, inherit, NextEditorSessionTest.normal()));
        assertTrue(NextCustomKeyMappingResolver.resetKey(inherit, id).entries.isEmpty());
        assertEquals(KeyboardCommands.CMD_ENTER,
                resolve(c, enter, GestureAction.TAP, disabled, NextEditorSessionTest.normal()));
    }

    @Test public void essentialTapAndDingulCompositionCannotBeReplacedEvenByImportedOverrides() {
        NextKeyMapping.Catalog c = catalog(KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.HANGUL),
                new KeyboardLayoutProfiles(KeyboardLayoutProfile.DINGUL, KeyboardLayoutProfile.QWERTY),
                KeyboardSurface.NORMAL);
        for (GestureKey k : c.keys().values()) {
            if (!KeyboardCommands.isCommand(k.tap) ||
                    Arrays.asList(KeyboardCommands.CMD_DINGUL_CENTER_VOWEL,
                            KeyboardCommands.CMD_DINGUL_WIDE_VOWEL, KeyboardCommands.CMD_ENTER,
                            KeyboardCommands.CMD_DELETE, KeyboardCommands.CMD_SPACE,
                            KeyboardCommands.CMD_TOGGLE_LANGUAGE, KeyboardCommands.CMD_OPEN_OPTIONS).contains(k.tap)) {
                assertFalse(NextCustomKeyMappingResolver.editable(k, GestureAction.TAP, c.scope));
                assertThrows(IllegalArgumentException.class,
                        () -> set(c, k, GestureAction.TAP, NextKeyMapping.Binding.DISABLED));
                NextKeyMapping.Overrides forged = new NextKeyMapping.Overrides(1,
                        Collections.singletonMap(c.idOf(k, false),
                                Collections.singletonMap(GestureAction.TAP, NextKeyMapping.Binding.DISABLED)));
                assertEquals(k.valueFor(GestureAction.TAP),
                        resolve(c, k, GestureAction.TAP, forged, NextEditorSessionTest.normal()));
            }
        }
    }

    @Test public void englishLetterCustomizationOnlyUsesAnUnusedLongPress() {
        NextKeyMapping.Catalog c = english();
        boolean found = false;
        for (GestureKey k : c.keys().values()) if (k.tap.matches("[a-zA-Z]")) {
            for (GestureAction a : GestureAction.values()) if (a != GestureAction.LONG_PRESS)
                assertFalse(NextCustomKeyMappingResolver.editable(k, a, c.scope));
            if (k.mappedValueFor(GestureAction.LONG_PRESS) == null) {
                found = true;
                NextKeyMapping.Overrides o = set(c, k, GestureAction.LONG_PRESS, NextKeyMapping.Binding.value("test"));
                assertEquals("test", resolve(c, k, GestureAction.LONG_PRESS, o, NextEditorSessionTest.normal()));
            }
        }
        assertTrue("Factory should have at least one unused long press", found);
    }

    @Test public void restrictedAndRemoteAndClosedSessionsAlwaysUseLegacyMapping() {
        NextKeyMapping.Catalog c = english();
        GestureKey k = key(c, KeyboardCommands.CMD_ENTER);
        NextKeyMapping.Overrides o = set(c, k, GestureAction.UP, NextCustomKeyMappingResolver.Action.EMOJI.binding());
        assertEquals(NextPanelSession.Command.OPEN_EMOJI.wireId(),
                resolve(c,k,GestureAction.UP,o,NextEditorSessionTest.normal()));
        int[] types = { InputType.TYPE_NULL, InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE,
                InputType.TYPE_CLASS_DATETIME, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT };
        for (int type : types) {
            NextEditorSession s = NextEditorSessionTest.session(type, 0, false, true);
            assertEquals(k.valueFor(GestureAction.UP), resolve(c,k,GestureAction.UP,o,s));
        }
        NextEditorSession s = NextEditorSessionTest.normal(); s.close();
        assertEquals(k.valueFor(GestureAction.UP), resolve(c,k,GestureAction.UP,o,s));
        assertEquals(k.valueFor(GestureAction.UP), resolve(c,k,GestureAction.UP,o,null));
        assertEquals(k.valueFor(GestureAction.UP), resolve(c,k,GestureAction.UP,o,
                NextEditorSessionTest.session(InputType.TYPE_CLASS_TEXT,0,true,true)));
        // Effective app policy cannot be bypassed by a permissive actual EditorInfo.
        NextEditorSession restrictedProfile = new NextEditorSession(NextEditorSession.Policy.from(
                EditorInputPolicy.fromInputType(InputType.TYPE_NULL), InputType.TYPE_CLASS_TEXT, 0, false, true));
        assertEquals(k.valueFor(GestureAction.UP), resolve(c,k,GestureAction.UP,o,restrictedProfile));
    }

    @Test public void explicitCorrectionShortcutPreservesEnterAndNoSuggestionsPolicy() {
        NextKeyMapping.Catalog c = english();
        GestureKey k = key(c, KeyboardCommands.CMD_ENTER);
        NextKeyMapping.Overrides o = NextCustomKeyMappingResolver.enterPreset(NextKeyMapping.Overrides.EMPTY,
                c,k,NextCustomKeyMappingResolver.EnterPreset.CORRECTION_SHORTCUT);
        assertEquals(KeyboardCommands.CMD_ENTER, resolve(c,k,GestureAction.TAP,o,NextEditorSessionTest.normal()));
        assertEquals(KeyboardCommands.CMD_NEXT_WORD, resolve(c,k,GestureAction.UP,o,NextEditorSessionTest.normal()));
        assertEquals(KeyboardCommandRoute.NEXT_WORD, KeyboardCommandRouter.route(KeyboardCommands.CMD_NEXT_WORD));
        assertEquals(KeyboardCommands.CMD_NEXT_SENTENCE, resolve(c,k,GestureAction.RIGHT,o,NextEditorSessionTest.normal()));
        assertEquals(KeyboardCommands.CMD_NEXT_RESTORE, resolve(c,k,GestureAction.LEFT,o,NextEditorSessionTest.normal()));
        NextEditorSession restricted = NextEditorSessionTest.session(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,0,false,true);
        assertEquals(k.valueFor(GestureAction.UP), resolve(c,k,GestureAction.UP,o,restricted));
        assertTrue(NextCustomKeyMappingResolver.enterPreset(o,c,k,
                NextCustomKeyMappingResolver.EnterPreset.DEFAULT).entries.isEmpty());
    }

    @Test public void stableCommandIdentityAcrossThemeNumberRowAndHandedness() {
        KeyboardSettings s = KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.ENGLISH).withNumberRow(false);
        KeyboardLayoutProfiles p = KeyboardLayoutProfiles.defaults();
        NextKeyMapping.Catalog c = catalog(s,p,KeyboardSurface.NORMAL);
        GestureKey enter = key(c,KeyboardCommands.CMD_ENTER);
        String id = c.idOf(enter,false);
        NextKeyMapping.Overrides o = set(c,enter,GestureAction.UP,NextCustomKeyMappingResolver.Action.EDIT.binding());
        KeyboardSettings themed = KeyboardThemePreset.PRESETS[0].applyTo(s)
                .withNumberRow(true).withHandednessPreset(HandednessMode.LEFT);
        NextKeyMapping.Catalog changed = catalog(themed,p,KeyboardSurface.NORMAL);
        assertTrue(changed.keys().containsKey(id));
        assertEquals(NextPanelSession.Command.OPEN_EDIT.wireId(),
                resolve(changed,changed.keys().get(id),GestureAction.UP,o,NextEditorSessionTest.normal()));
        NextKeyMapping.Catalog other = catalog(s,p,KeyboardSurface.SEARCH_EXTENDED);
        assertFalse(other.keys().containsKey(id));
        GestureKey otherEnter = key(other,KeyboardCommands.CMD_ENTER);
        assertEquals(otherEnter.valueFor(GestureAction.UP),
                resolve(other,otherEnter,GestureAction.UP,o,NextEditorSessionTest.normal()));
    }

    @Test public void layoutRequestKeepsRequiredKeysAndUnknownIdsDoNotChangeCurrentGeometry() {
        NextKeyMapping.Catalog c = english();
        String enter = c.idOf(key(c,KeyboardCommands.CMD_ENTER),false);
        String space = c.idOf(key(c,KeyboardCommands.CMD_SPACE),false);
        String reserved = c.idOf(key(c,KeyboardCommands.CMD_RESERVED_PHRASES),false);
        List<String> original = Arrays.asList(reserved,space,enter);
        String absent = c.scope + "/key/cmd-future/0";
        NextCustomKeyMappingResolver.LayoutRequest req = new NextCustomKeyMappingResolver.LayoutRequest(
                Arrays.asList(absent,enter,reserved), Collections.singletonList(reserved));
        assertEquals(Arrays.asList(enter,space),req.visibleOrder(original));
        assertThrows(IllegalArgumentException.class, () ->
                new NextCustomKeyMappingResolver.LayoutRequest(original,Collections.singletonList(enter)));
        assertThrows(IllegalArgumentException.class, () ->
                new NextCustomKeyMappingResolver.LayoutRequest(Arrays.asList(space,space),Collections.emptyList()));
    }

    @Test public void geometryPolicyUsesTheSameRestrictionAsActionResolution() {
        NextKeyMapping.Catalog c = english();
        String enter = c.idOf(key(c,KeyboardCommands.CMD_ENTER),false);
        String reserved = c.idOf(key(c,KeyboardCommands.CMD_RESERVED_PHRASES),false);
        List<String> original = Arrays.asList(reserved,enter);
        NextCustomKeyStore.Document document = NextCustomKeyStore.Document.EMPTY.withLayout(c.scope,
                new NextCustomKeyMappingResolver.LayoutRequest(Arrays.asList(enter,reserved),Collections.singletonList(reserved)));
        assertEquals(Collections.singletonList(enter), NextCustomKeyMappingResolver.resolveBottomOrder(
                c, original, document, NextEditorSessionTest.normal()));
        assertEquals(original, NextCustomKeyMappingResolver.resolveBottomOrder(c,original,document,null));
        assertEquals(original, NextCustomKeyMappingResolver.resolveBottomOrder(c,original,document,
                NextEditorSessionTest.session(InputType.TYPE_CLASS_TEXT,0,true,true)));
        NextEditorSession closed = NextEditorSessionTest.normal(); closed.close();
        assertEquals(original, NextCustomKeyMappingResolver.resolveBottomOrder(c,original,document,closed));
    }

    @Test public void importKnownProtectedMappingsRejectedButUnavailableIdsPreserved() {
        NextKeyMapping.Catalog c = english();
        GestureKey enter = key(c,KeyboardCommands.CMD_ENTER);
        Map<String,Map<GestureAction,NextKeyMapping.Binding>> values = new LinkedHashMap<>();
        values.put(c.scope+"/key/cmd-future/2",Collections.singletonMap(GestureAction.UP,NextKeyMapping.Binding.DISABLED));
        NextCustomKeyMappingResolver.validateKnownMappings(c,new NextKeyMapping.Overrides(1,values));
        values.put(c.idOf(enter,false),Collections.singletonMap(GestureAction.TAP,NextKeyMapping.Binding.DISABLED));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyMappingResolver.validateKnownMappings(
                c,new NextKeyMapping.Overrides(1,values)));
    }

    @Test public void previewUsesSemanticSlotRatherThanThemeLabel() {
        GestureKey original = new GestureKey("a","a","1",null,null,null,null);
        GestureKey relabeled = new GestureKey("theme", "a","1",null,null,null,null);
        GestureKey other = new GestureKey("a","a","2",null,null,null,null);
        assertTrue(NextCustomKeyMappingResolver.sameSemantic(original,relabeled));
        assertFalse(NextCustomKeyMappingResolver.sameSemantic(original,other));
    }

    @Test public void allowlistedActionsOnlyAndMalformedLiteralRejected() {
        assertTrue(NextCustomKeyMappingResolver.Action.SENTENCE.available());
        assertTrue(NextCustomKeyMappingResolver.Action.RESTORE_ORIGINAL.available());
        assertEquals(KeyboardCommandRoute.NEXT_SENTENCE, KeyboardCommandRouter.route(
                NextCustomKeyMappingResolver.Action.SENTENCE.binding().value));
        assertEquals(KeyboardCommandRoute.NEXT_RESTORE, KeyboardCommandRouter.route(
                NextCustomKeyMappingResolver.Action.RESTORE_ORIGINAL.binding().value));
        assertFalse(NextCustomKeyMappingResolver.safeValue(NextKeyMapping.Binding.value("\uD800")));
        assertFalse(NextCustomKeyMappingResolver.safeValue(NextKeyMapping.Binding.value("x\u202E")));
        assertTrue(NextCustomKeyMappingResolver.safeValue(NextKeyMapping.Binding.value("x\uD83D\uDE00")));
        assertFalse(NextCustomKeyMappingResolver.safeValue(NextKeyMapping.Binding.value(
                NextPanelSession.Command.COPY.wireId())));
        assertThrows(IllegalArgumentException.class, () ->
                NextKeyMapping.Binding.value(KeyboardCommands.CMD_REMOTE_ESC));
    }
}
