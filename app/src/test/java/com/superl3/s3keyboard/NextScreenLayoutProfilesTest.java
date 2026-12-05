package com.superl3.s3keyboard;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public final class NextScreenLayoutProfilesTest {
    private static NextViewport.Profile profile(KeyboardSettings settings, KeyboardLayoutProfiles layouts,
            NextViewport.ScreenClass screen, boolean landscape) {
        return new NextViewport.Profile(screen, landscape,
                NextKeyMapping.scope(settings, KeyboardSurface.NORMAL, layouts));
    }

    @Test public void emptyStateRetainsAllLegacySettingsAndIndependentLanguages() {
        KeyboardSettings legacy = KeyboardSettings.defaults().withHangulHeight(275).withEnglishHeight(190)
                .withHangulSidePadding(12, 22).withEnglishSidePadding(4, 7)
                .withHangulKeyGap(7).withEnglishKeyGap(3)
                .withHangulNumberRow(true).withEnglishNumberRow(false)
                .withLayoutSpacing(9, 5, 6, 8).withNumberRowBottomGap(11);
        KeyboardLayoutProfiles layouts = KeyboardLayoutProfiles.defaults();
        NextViewport.Profile ko = profile(legacy, layouts, NextViewport.ScreenClass.COMPACT, false);
        assertNull(NextScreenLayoutProfiles.decode(null).get(ko));
        assertNull(NextScreenLayoutProfiles.decode("").get(ko));
        NextScreenLayoutProfiles.Spec snapshot = NextScreenLayoutProfiles.Spec.fromLegacy(legacy);
        KeyboardSettings restored = snapshot.apply(legacy);
        assertEquals(275, restored.hangulKeyboardHeightDp);
        assertEquals(190, restored.englishKeyboardHeightDp);
        assertEquals(12, restored.hangulLeftPaddingDp);
        assertEquals(22, restored.hangulRightPaddingDp);
        assertEquals(4, restored.englishLeftPaddingDp);
        assertEquals(7, restored.englishRightPaddingDp);
        assertEquals(7, restored.hangulKeyGapDp);
        assertEquals(3, restored.englishKeyGapDp);
        assertEquals(9, restored.hangulMainSpecialGapDp);
        assertEquals(5, restored.keyboardTopPaddingDp);
        assertEquals(6, restored.keyboardBottomPaddingDp);
        assertEquals(8, restored.bottomRowTopPaddingDp);
        assertEquals(11, restored.numberRowBottomGapDp);
        assertTrue(restored.showHangulNumberRow);
        assertFalse(restored.showEnglishNumberRow);
        assertEquals(legacy.keyboardBackgroundColor, restored.keyboardBackgroundColor);
        assertEquals(legacy.keyRoundnessDp, restored.keyRoundnessDp);
        KeyboardSettings en = legacy.withKeyboardMode(KeyboardMode.ENGLISH);
        NextScreenLayoutProfiles.Spec enSpec = NextScreenLayoutProfiles.Spec.fromLegacy(en);
        NextViewport.Profile enProfile = profile(en, layouts, NextViewport.ScreenClass.COMPACT, false);
        NextScreenLayoutProfiles store = NextScreenLayoutProfiles.EMPTY.with(ko,snapshot).with(enProfile,enSpec);
        assertSame(snapshot,store.get(ko));
        assertSame(enSpec,store.get(enProfile));
        assertNull(store.get(profile(legacy,layouts,NextViewport.ScreenClass.COMPACT,true)));
        assertNull(store.get(profile(legacy,layouts,NextViewport.ScreenClass.MEDIUM,false)));
        assertNull(store.get(profile(legacy,layouts.withHangulLayout(KeyboardLayoutProfile.QWERTY),
                NextViewport.ScreenClass.COMPACT,false)));
        assertNull(store.with(ko,null).get(ko));
        assertSame(enSpec,store.with(ko,null).get(enProfile));
    }

    @Test public void roundTripAllFieldsAndUnknownBottomId() {
        KeyboardSettings s = KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.ENGLISH);
        NextViewport.Profile p = profile(s,KeyboardLayoutProfiles.defaults(),NextViewport.ScreenClass.EXPANDED,true);
        NextScreenLayoutProfiles.Spec spec = new NextScreenLayoutProfiles.Spec(
                NextScreenLayoutProfiles.Mode.SPLIT, 222, 11, 12, 4, 5, 80, 2, 3, 4, 7, 9,
                20, 75, 125, true, true, Arrays.asList(
                "english/qwerty/normal/key/cmd-enter/0", "english/qwerty/normal/key/cmd-future/0"));
        String encoded = NextScreenLayoutProfiles.EMPTY.with(p,spec).encode();
        NextScreenLayoutProfiles parsed = NextScreenLayoutProfiles.decode(encoded);
        assertEquals(encoded,parsed.encode());
        assertEquals(125,parsed.get(p).splitGapDp);
        assertEquals(80,parsed.get(p).functionPercent);
        assertEquals(5,parsed.get(p).rowGapDp);
        assertTrue(parsed.get(p).cursorPad);
        assertEquals(spec.bottomOrder,parsed.get(p).bottomOrder);
        assertThrows(UnsupportedOperationException.class, () -> parsed.get(p).bottomOrder.clear());
        assertTrue(spec.apply(s.withRuntimeNumberRowForced(true)).showNumberRow);
        NextScreenLayoutProfiles.Spec noNumbers = NextScreenLayoutProfiles.Spec.fromLegacy(
                s.withEnglishNumberRow(false).withRuntimeNumberRowForced(true));
        assertFalse(noNumbers.numberRow);
        assertTrue(noNumbers.apply(s.withRuntimeNumberRowForced(true)).showNumberRow);
    }

    @Test public void rejectInvalidAndUnknownSchemaRatherThanRewriting() {
        KeyboardSettings s = KeyboardSettings.defaults();
        NextViewport.Profile p = profile(s,KeyboardLayoutProfiles.defaults(),NextViewport.ScreenClass.COMPACT,false);
        String valid = NextScreenLayoutProfiles.EMPTY.with(p,NextScreenLayoutProfiles.Spec.fromLegacy(s)).encode();
        assertThrows(IllegalArgumentException.class, () -> NextScreenLayoutProfiles.decode("2"));
        assertThrows(IllegalArgumentException.class, () -> NextScreenLayoutProfiles.decode("0"));
        assertThrows(IllegalArgumentException.class, () -> NextScreenLayoutProfiles.decode("1\ninvalid=x"));
        assertThrows(IllegalArgumentException.class, () -> NextScreenLayoutProfiles.decode(valid+"\n"+valid.substring(2)));
        assertThrows(IllegalArgumentException.class, () -> NextScreenLayoutProfiles.decode(valid.replace("FULL,", "MISSING,")));
        assertThrows(IllegalArgumentException.class, () -> new NextScreenLayoutProfiles.Spec(
                NextScreenLayoutProfiles.Mode.FULL, 149,0,0,0,0,100,0,0,0,0,0,14,80,96,
                false,false,Collections.emptyList()));
        assertThrows(IllegalArgumentException.class, () -> new NextScreenLayoutProfiles.Spec(
                NextScreenLayoutProfiles.Mode.FULL, 200,0,0,0,0,100,0,0,0,0,0,14,80,96,
                false,false,Arrays.asList("invalid-id")));
    }
}
