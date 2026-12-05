package com.superl3.s3keyboard;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public final class NextViewportTest {
    @Test public void geometryComesFromRealCalculatorIncludingAssistRail() {
        KeyboardSettings settings = KeyboardSettings.defaults().withNumberRow(true);
        KeyboardLayoutProfiles profiles = KeyboardLayoutProfiles.defaults();
        List<KeyboardRow> rows = KeyboardLayoutFactory.build(settings, KeyboardSurface.NORMAL, profiles);
        NextKeyMapping.Catalog catalog = new NextKeyMapping.Catalog(
                NextKeyMapping.scope(settings, KeyboardSurface.NORMAL, profiles), rows);
        KeyboardErgonomicsOptions ergo = new KeyboardErgonomicsOptions(true, true, true, true, true, true,
                VisualConsistencyLevel.NONE);
        NextViewport.Viewport viewport = new NextViewport.Viewport(1, 1080, 2340, 1080, 750, 3);
        List<KeyboardLayoutCalculator.Slot> slots = KeyboardLayoutCalculator.layout(rows, settings, ergo,
                viewport.keyboardWidthPx, viewport.keyboardHeightPx, viewport.density);
        NextViewport.Geometry geometry = new NextViewport.Geometry(viewport, catalog, slots);
        assertEquals(slots.size(), geometry.keys.size());
        Set<String> ids = new HashSet<>();
        boolean assist = false;
        for (int i = 0; i < slots.size(); i++) {
            NextViewport.KeyGeometry key = geometry.keys.get(i);
            KeyboardLayoutCalculator.Slot slot = slots.get(i);
            assertTrue(ids.add(key.id));
            assertEquals(slot.left, key.layoutBounds.left, 0);
            assertEquals(slot.hitRight, key.layoutHitBounds.right, 0);
            assertEquals(slot.gestureOriginX, key.originX, 0);
            assist |= key.id.contains("/assist/");
        }
        assertTrue(assist);
        assertEquals(NextViewport.ScreenClass.COMPACT, geometry.profile.screenClass);
        NextViewport.Viewport landscape = new NextViewport.Viewport(2, 1600, 900, 1600, 440, 2);
        assertEquals(NextViewport.ScreenClass.MEDIUM, landscape.profile(catalog.scope).screenClass);
        assertTrue(landscape.profile(catalog.scope).landscape);
        assertFalse(viewport.sameDimensions(landscape));
        assertThrows(UnsupportedOperationException.class, () -> geometry.keys.clear());
    }
}
