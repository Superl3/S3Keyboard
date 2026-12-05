package com.superl3.s3keyboard;

import android.text.InputType;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class NextRuntimeKeysTest {
    private final KeyboardSettings settings = KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.ENGLISH);
    private final KeyboardLayoutProfiles profiles = KeyboardLayoutProfiles.defaults();
    private final List<KeyboardRow> rows = KeyboardLayoutFactory.build(settings, KeyboardSurface.NORMAL, profiles);
    private final NextKeyMapping.Catalog catalog = new NextKeyMapping.Catalog(
            NextKeyMapping.scope(settings, KeyboardSurface.NORMAL, profiles), rows);
    private GestureKey key(String command) {
        return catalog.keys().values().stream().filter(k -> command.equals(k.tap)).findFirst().get();
    }
    @Test public void reorderedHiddenBottomPreservesStableOriginalIdentityAndProtectedKeys() {
        KeyboardRow bottom = rows.get(rows.size()-1);
        List<String> ids = new ArrayList<>();
        for (GestureKey k : bottom.keys) ids.add(catalog.idOf(k, false));
        String enter = catalog.idOf(key(KeyboardCommands.CMD_ENTER), false);
        String reserved = catalog.idOf(key(KeyboardCommands.CMD_RESERVED_PHRASES), false);
        ids.remove(enter); ids.add(0, enter);
        NextCustomKeyStore.Document doc = new NextCustomKeyStore.Document(NextKeyMapping.Overrides.EMPTY,
                Collections.singletonMap(catalog.scope,
                        new NextCustomKeyMappingResolver.LayoutRequest(ids, Collections.singletonList(reserved))));
        NextEditorSession normal = NextEditorSessionTest.normal();
        List<KeyboardRow> actual = NextRuntimeKeys.rows(rows, catalog, doc, normal);
        KeyboardRow actualBottom = actual.get(actual.size()-1);
        assertSame(key(KeyboardCommands.CMD_ENTER), actualBottom.keys.get(0));
        assertFalse(actualBottom.keys.contains(key(KeyboardCommands.CMD_RESERVED_PHRASES)));
        assertEquals(bottom.keys.size()-1, actualBottom.keys.size());
        assertEquals(enter, catalog.idOf(actualBottom.keys.get(0), false));
        assertEquals(KeyboardRowMetrics.contentUnits(actualBottom), actualBottom.baseUnits);
        NextEditorSession restricted = NextEditorSessionTest.session(InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD, 0, false, true);
        assertSame(rows, NextRuntimeKeys.rows(rows, catalog, doc, restricted));
        NextViewportResolver.Plan plan = NextViewportResolver.layout(
                NextViewportResolver.viewport(1,1080,2300,1080,600,2f), settings, KeyboardSurface.NORMAL,
                profiles, null, NextScreenLayoutProfiles.EMPTY, NextViewportResolver.Insets.NONE, doc, normal);
        assertSame(plan.rows.get(plan.rows.size()-1).keys.get(0), plan.catalog.keys().get(enter));
        assertTrue(plan.geometry.keys.stream().noneMatch(g -> reserved.equals(g.id)));
    }

    @Test public void displayAndGestureShareResolvedValuesWithPrivacyFallback() {
        GestureKey enter = key(KeyboardCommands.CMD_ENTER);
        NextKeyMapping.Overrides overrides = NextCustomKeyMappingResolver.enterPreset(
                NextKeyMapping.Overrides.EMPTY, catalog, enter, NextCustomKeyMappingResolver.EnterPreset.CORRECTION_SHORTCUT);
        NextCustomKeyStore.Document doc = new NextCustomKeyStore.Document(overrides, Collections.emptyMap());
        NextRuntimeKeys.Resolved mapping = NextRuntimeKeys.resolve(catalog, enter, false, doc,
                NextEditorSessionTest.normal(), v -> v);
        assertEquals(KeyboardCommands.CMD_ENTER, mapping.effective.tap);
        assertEquals(KeyboardCommands.CMD_NEXT_WORD, mapping.effective.upSlide);
        assertEquals(KeyboardCommands.CMD_NEXT_SENTENCE, mapping.effective.rightSlide);
        assertEquals(KeyboardCommands.CMD_NEXT_RESTORE, mapping.effective.leftSlide);
        assertEquals(NextKeyMapping.Kind.VALUE, mapping.binding(GestureAction.UP).kind);
        NextEditorSession restricted = NextEditorSessionTest.session(InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 0, false, true);
        assertNull(NextRuntimeKeys.resolve(catalog, enter, false, doc, restricted, v -> v));
    }
}
