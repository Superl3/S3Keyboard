package com.superl3.s3keyboard;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

public class NextViewportResolverTest {
    private static final KeyboardLayoutProfiles DEFAULT = KeyboardLayoutProfiles.defaults();
    private static final KeyboardSurface NORMAL = KeyboardSurface.NORMAL;
    private static final float EPS = 0.02f;

    private static NextScreenLayoutProfiles.Spec spec(KeyboardSettings s,
            NextScreenLayoutProfiles.Mode mode, boolean number, boolean pad, List<String> order,
            boolean extreme) {
        NextScreenLayoutProfiles.Spec old = NextScreenLayoutProfiles.Spec.fromLegacy(s);
        return new NextScreenLayoutProfiles.Spec(mode, extreme ? 150 : old.heightDp,
                extreme ? 64 : 6, extreme ? 64 : 10, extreme ? 18 : 5,
                extreme ? 20 : 3, extreme ? 50 : 100,
                extreme ? 24 : 6, extreme ? 24 : 4, extreme ? 24 : 3,
                extreme ? 24 : 8, extreme ? 24 : 8, extreme ? 30 : old.dingulSpecialPercent,
                80, extreme ? 240 : 96, number, pad, order);
    }

    private static NextViewportResolver.Plan plan(NextViewport.Viewport v, KeyboardSettings s,
            KeyboardLayoutProfiles profiles, KeyboardErgonomicsOptions ergo,
            NextScreenLayoutProfiles.Spec spec, NextViewportResolver.Insets insets) {
        NextScreenLayoutProfiles store = NextScreenLayoutProfiles.EMPTY.with(
                v.profile(NextKeyMapping.scope(s, NORMAL, profiles)), spec);
        return NextViewportResolver.layout(v, s, NORMAL, profiles, ergo, store, insets);
    }

    private static void assertGeometry(NextViewportResolver.Plan plan, NextViewportResolver.Insets insets) {
        NextViewport.Viewport v = plan.geometry.viewport;
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < plan.geometry.keys.size(); i++) {
            NextViewport.KeyGeometry k = plan.geometry.keys.get(i);
            assertTrue("Duplicate " + k.id, ids.add(k.id));
            NextViewport.Bounds a = k.layoutBounds, b = k.layoutHitBounds;
            assertBounds(a, v, insets);
            assertBounds(b, v, insets);
            NextViewport.Bounds face = plan.keycaps.get(i);
            assertBounds(face, v, insets);
            assertTrue(face.left >= a.left - EPS && face.right <= a.right + EPS
                    && face.top >= a.top - EPS && face.bottom <= a.bottom + EPS);
            assertTrue("Visual outside hit " + k.id, a.left >= b.left - EPS && a.top >= b.top - EPS
                    && a.right <= b.right + EPS && a.bottom <= b.bottom + EPS);
            assertTrue("Origin outside hit " + k.id, k.originX >= b.left - EPS && k.originX <= b.right + EPS
                    && k.originY >= b.top - EPS && k.originY <= b.bottom + EPS);
            assertEquals(k.id, plan.hitIdAt((b.left+b.right)/2, (b.top+b.bottom)/2));
            for (int j = 0; j < i; j++) {
                NextViewport.KeyGeometry prior = plan.geometry.keys.get(j);
                assertFalse("hit overlap " + prior.id + " " + k.id, overlaps(b, prior.layoutHitBounds));
                assertFalse("visual overlap " + prior.id + " " + k.id, overlaps(a, prior.layoutBounds));
                assertFalse("face overlap", overlaps(face, plan.keycaps.get(j)));
            }
            if (plan.cursorPad != null) assertFalse("Pad overlap", overlaps(b, plan.cursorPad));
        }
        assertTrue(ids.containsAll(plan.catalog.keys().keySet()));
        assertTrue(plan.systemGestureExclusions.isEmpty());
        if (plan.cursorPad != null) {
            assertBounds(plan.cursorPad, v, insets);
            float x = (plan.cursorPad.left + plan.cursorPad.right)/2;
            float y = (plan.cursorPad.top + plan.cursorPad.bottom)/2;
            assertTrue(plan.cursorPadContains(x,y));
            assertNull(plan.hitIdAt(x,y));
        }
    }

    private static boolean overlaps(NextViewport.Bounds a, NextViewport.Bounds b) {
        return Math.min(a.right,b.right)-Math.max(a.left,b.left)>EPS
                && Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top)>EPS;
    }

    private static void assertBounds(NextViewport.Bounds b, NextViewport.Viewport v, NextViewportResolver.Insets insets) {
        assertTrue("Invalid width " + b.left + " " + b.right, b.right > b.left);
        assertTrue("Invalid height " + b.top + " " + b.bottom, b.bottom > b.top);
        assertTrue("Clipped left " + b.left, b.left >= insets.left - EPS);
        assertTrue("Clipped top " + b.top, b.top >= insets.top - EPS);
        assertTrue("Clipped right " + b.right, b.right <= v.keyboardWidthPx - insets.right + EPS);
        assertTrue("Clipped bottom " + b.bottom, b.bottom <= v.keyboardHeightPx - insets.bottom + EPS);
    }

    @Test public void adaptiveGeometryMatrix() {
        int[][] windows = {{320,640},{360,800},{411,891},{568,320},{700,900},
                {820,540},{900,1200},{1200,800},{480,900}};
        float[] densities = {1f, 2f, 2.625f, 3f, 3.5f};
        int cases = 0;
        for (int[] w : windows) for (float d : densities) {
            int width = Math.round(w[0]*d), hostH = Math.round(w[1]*d);
            int height = Math.round(Math.min(w[1], 310)*d);
            NextViewport.Viewport v = NextViewportResolver.viewport(1,width,hostH,width,height,d);
            NextViewportResolver.Insets insets = new NextViewportResolver.Insets(
                    Math.round(3*d), Math.round(2*d), Math.round(5*d), Math.round(4*d));
            for (KeyboardMode lang : KeyboardMode.values()) {
                for (KeyboardLayoutProfile layout : KeyboardLayoutProfile.values()) {
                    KeyboardSettings s = KeyboardSettings.defaults().withKeyboardMode(lang);
                    KeyboardLayoutProfiles profiles = lang == KeyboardMode.HANGUL
                            ? DEFAULT.withHangulLayout(layout) : DEFAULT.withEnglishLayout(layout);
                    for (NextScreenLayoutProfiles.Mode mode : NextScreenLayoutProfiles.Mode.values()) {
                        for (boolean number : new boolean[]{false,true}) {
                            for (boolean extreme : new boolean[]{false,true}) {
                                NextViewportResolver.Plan p = plan(v,s,profiles,KeyboardErgonomicsOptions.DEFAULT,
                                        spec(s,mode,number,true,Collections.emptyList(),extreme),insets);
                                try {
                                    assertGeometry(p,insets);
                                    assertEquals(number,p.settings.showNumberRow);
                                    if (mode == NextScreenLayoutProfiles.Mode.SPLIT && layout == KeyboardLayoutProfile.DINGUL)
                                        assertTrue(p.splitUnavailable);
                                    assertEquals(p.mode == NextScreenLayoutProfiles.Mode.SPLIT, p.cursorPad != null);
                                    if (!extreme && layout == KeyboardLayoutProfile.QWERTY && w[0] >= 360) {
                                        assertFalse("Unexpected small hit",p.undersizedHit);
                                        float max = 0;
                                        for (NextViewport.KeyGeometry k : p.geometry.keys)
                                            max = Math.max(max,k.layoutHitBounds.bottom);
                                        assertEquals(v.keyboardHeightPx-insets.bottom-4*d,max,EPS);
                                    }
                                } catch (AssertionError e) {
                                    throw new AssertionError(Arrays.toString(w)+" d="+d+" "+lang+" "+layout
                                            +" "+mode+" numbers="+number+" extreme="+extreme,e);
                                }
                                cases++;
                            }
                        }
                    }
                }
            }
        }
        assertEquals(3600,cases);
    }

    @Test public void assistRailWithStrongErgonomicsRetainsIdentityAndNoOverlap() {
        KeyboardSettings s = KeyboardSettings.defaults();
        for (VisualConsistencyLevel level : VisualConsistencyLevel.values()) {
            KeyboardErgonomicsOptions ergo = new KeyboardErgonomicsOptions(true,true,true,true,true,true,level);
            NextViewport.Viewport v = new NextViewport.Viewport(1,1080,2340,1080,900,3);
            NextViewportResolver.Plan p = plan(v,s,DEFAULT,ergo,spec(s,NextScreenLayoutProfiles.Mode.LEFT,
                    true,false,Collections.emptyList(),false),NextViewportResolver.Insets.NONE);
            assertGeometry(p,NextViewportResolver.Insets.NONE);
            assertTrue(p.geometry.keys.stream().anyMatch(k -> k.id.contains("/assist/")));
        }
    }

    @Test public void noProfileUsesExactLegacySlotsAndRestrictedSurfacesBypass() {
        KeyboardSettings s = KeyboardSettings.defaults();
        NextViewport.Viewport v = new NextViewport.Viewport(1,1080,2340,1080,800,3);
        for (KeyboardSurface surface : KeyboardSurface.values()) {
            NextViewportResolver.Plan p = NextViewportResolver.layout(v,s,surface,DEFAULT,
                    KeyboardErgonomicsOptions.DEFAULT,NextScreenLayoutProfiles.EMPTY,NextViewportResolver.Insets.NONE);
            assertFalse(p.adaptive);
            List<KeyboardLayoutCalculator.Slot> legacy = KeyboardLayoutCalculator.layout(
                    p.rows,s,v.keyboardWidthPx,v.keyboardHeightPx,v.density);
            assertEquals(legacy.size(),p.slots.size());
            for (int i=0;i<legacy.size();i++) {
                assertEquals(legacy.get(i).left,p.slots.get(i).left,0);
                assertEquals(legacy.get(i).hitBottom,p.slots.get(i).hitBottom,0);
            }
        }
        NextScreenLayoutProfiles store = NextScreenLayoutProfiles.EMPTY.with(v.profile(
                NextKeyMapping.scope(s,NORMAL,DEFAULT)),spec(s,NextScreenLayoutProfiles.Mode.LEFT,true,
                true,Collections.emptyList(),false));
        for (KeyboardSurface surface : KeyboardSurface.values()) {
            if (surface == NORMAL) continue;
            assertFalse(NextViewportResolver.layout(v,s,surface,DEFAULT,KeyboardErgonomicsOptions.DEFAULT,
                    store,NextViewportResolver.Insets.NONE).adaptive);
        }
    }

    @Test public void stableIdsCustomOrderAndRevision() {
        KeyboardSettings s = KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.ENGLISH);
        NextViewport.Viewport v = new NextViewport.Viewport(4,1800,1200,1800,600,2);
        NextViewportResolver.Plan full = plan(v,s,DEFAULT,KeyboardErgonomicsOptions.DEFAULT,
                spec(s,NextScreenLayoutProfiles.Mode.FULL,false,false,Collections.emptyList(),false),
                NextViewportResolver.Insets.NONE);
        List<GestureKey> bottom = full.rows.get(full.rows.size()-1).keys;
        List<String> order = new ArrayList<>();
        for (GestureKey key : bottom) order.add(full.catalog.idOf(key,false));
        Collections.reverse(order);
        NextScreenLayoutProfiles.Spec split = spec(s,NextScreenLayoutProfiles.Mode.SPLIT,false,true,order,false);
        NextViewportResolver.Plan a = plan(v,s,DEFAULT,KeyboardErgonomicsOptions.DEFAULT,split,NextViewportResolver.Insets.NONE);
        NextViewportResolver.Plan b = plan(v,s,DEFAULT,KeyboardErgonomicsOptions.DEFAULT,split,NextViewportResolver.Insets.NONE);
        assertGeometry(a,NextViewportResolver.Insets.NONE);
        assertEquals(full.catalog.keys().keySet(),a.catalog.keys().keySet());
        List<String> actual = new ArrayList<>();
        for (int i=a.geometry.keys.size()-order.size();i<a.geometry.keys.size();i++) actual.add(a.geometry.keys.get(i).id);
        assertEquals(order,actual);
        assertTrue(a.compatibleWith(b));
        assertFalse(a.compatibleWith(full));
        assertFalse(a.compatibleWith(plan(new NextViewport.Viewport(5,1800,1200,1800,600,2),
                s,DEFAULT,KeyboardErgonomicsOptions.DEFAULT,split,NextViewportResolver.Insets.NONE)));
        assertEquals(1,a.slots.stream().filter(k -> KeyboardCommands.CMD_SPACE.equals(k.key.tap)).count());
    }

    @Test public void fontSizePreferenceDoesNotResizeHitsAndKeycaps() {
        KeyboardSettings s = KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.ENGLISH);
        NextViewport.Viewport v = new NextViewport.Viewport(1,1080,2340,1080,800,3);
        NextScreenLayoutProfiles.Spec spec = spec(s,NextScreenLayoutProfiles.Mode.FULL,false,
                false,Collections.emptyList(),false);
        NextViewportResolver.Plan a = plan(v,s,DEFAULT,KeyboardErgonomicsOptions.DEFAULT,spec,
                NextViewportResolver.Insets.NONE);
        for (int percent : new int[]{70,100,150}) {
            KeyboardSettings bigger = s.withTypography(KeyboardSettings.FONT_DEFAULT,percent,percent,
                    true,false,true,false);
            NextViewportResolver.Plan b = plan(v,bigger,DEFAULT,KeyboardErgonomicsOptions.DEFAULT,spec,
                    NextViewportResolver.Insets.NONE);
            assertTrue(a.compatibleWith(b));
            assertGeometry(b,NextViewportResolver.Insets.NONE);
        }
    }

    @Test public void remoteIgnoresScreenProfilesAndSplitTouchpad() {
        KeyboardSettings s = KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.ENGLISH);
        NextViewport.Viewport v = new NextViewport.Viewport(1,1800,1200,1800,600,2);
        NextScreenLayoutProfiles store = NextScreenLayoutProfiles.EMPTY.with(v.profile(
                NextKeyMapping.scope(s,NORMAL,DEFAULT)),spec(s,NextScreenLayoutProfiles.Mode.SPLIT,true,
                true,Collections.emptyList(),false));
        KeyboardSettings remote = s.withRemoteOptions(true,s.remoteKeyPreset,s.remoteImeShortcut);
        NextViewportResolver.Plan p = NextViewportResolver.layout(v,remote,NORMAL,DEFAULT,
                KeyboardErgonomicsOptions.DEFAULT,store,NextViewportResolver.Insets.NONE);
        assertFalse(p.adaptive);
        assertNull(p.cursorPad);
        List<KeyboardLayoutCalculator.Slot> legacy = KeyboardLayoutCalculator.layout(
                p.rows,remote,v.keyboardWidthPx,v.keyboardHeightPx,v.density);
        assertEquals(legacy.size(),p.slots.size());
        for (int i=0;i<legacy.size();i++) {
            assertEquals(legacy.get(i).left,p.slots.get(i).left,0f);
            assertEquals(legacy.get(i).key.tap,p.slots.get(i).key.tap);
        }
    }

    @Test public void hostWidthClassificationUsesWindowNotKeyboardOrDevice() {
        KeyboardSettings s = KeyboardSettings.defaults();
        String scope = NextKeyMapping.scope(s,NORMAL,DEFAULT);
        assertEquals(NextViewport.ScreenClass.COMPACT,new NextViewport.Viewport(1,1199,1800,900,500,2).profile(scope).screenClass);
        assertEquals(NextViewport.ScreenClass.MEDIUM,new NextViewport.Viewport(1,1200,1800,900,500,2).profile(scope).screenClass);
        assertEquals(NextViewport.ScreenClass.EXPANDED,new NextViewport.Viewport(1,1680,1200,900,500,2).profile(scope).screenClass);
    }
}
