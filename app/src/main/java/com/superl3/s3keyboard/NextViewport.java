package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** E: immutable layout-stage geometry from the existing calculator, not a parallel renderer. */
final class NextViewport {
    enum ScreenClass { COMPACT, MEDIUM, EXPANDED }

    static final class Profile {
        final ScreenClass screenClass;
        final boolean landscape;
        final String layoutScope;

        Profile(ScreenClass screenClass, boolean landscape, String layoutScope) {
            this.screenClass = screenClass;
            this.landscape = landscape;
            this.layoutScope = layoutScope;
        }

        String id() {
            return layoutScope + "/" + screenClass.name().toLowerCase(Locale.ROOT)
                    + "/" + (landscape ? "landscape" : "portrait");
        }
    }

    static final class Viewport {
        final long revision;
        final int hostWidthPx, hostHeightPx, keyboardWidthPx, keyboardHeightPx;
        final float density;

        Viewport(long revision, int hostWidthPx, int hostHeightPx, int keyboardWidthPx, int keyboardHeightPx, float density) {
            if (revision < 0 || hostWidthPx <= 0 || hostHeightPx <= 0 || keyboardWidthPx <= 0
                    || keyboardHeightPx <= 0 || Float.isNaN(density) || Float.isInfinite(density) || density <= 0)
                throw new IllegalArgumentException("Invalid viewport");
            this.revision = revision;
            this.hostWidthPx = hostWidthPx;
            this.hostHeightPx = hostHeightPx;
            this.keyboardWidthPx = keyboardWidthPx;
            this.keyboardHeightPx = keyboardHeightPx;
            this.density = density;
        }

        Profile profile(String scope) {
            float widthDp = hostWidthPx / density;
            return new Profile(widthDp < 600 ? ScreenClass.COMPACT : widthDp < 840
                    ? ScreenClass.MEDIUM : ScreenClass.EXPANDED, hostWidthPx > hostHeightPx, scope);
        }

        boolean sameDimensions(Viewport other) {
            return other != null && hostWidthPx == other.hostWidthPx && hostHeightPx == other.hostHeightPx
                    && keyboardWidthPx == other.keyboardWidthPx && keyboardHeightPx == other.keyboardHeightPx
                    && Float.compare(density, other.density) == 0;
        }
    }

    static final class Bounds {
        final float left, top, right, bottom;

        Bounds(float left, float top, float right, float bottom) {
            this.left = left; this.top = top; this.right = right; this.bottom = bottom;
        }
    }

    static final class KeyGeometry {
        final String id;
        final Bounds layoutBounds, layoutHitBounds;
        final float originX, originY;

        KeyGeometry(String id, KeyboardLayoutCalculator.Slot slot) {
            this.id = id;
            layoutBounds = new Bounds(slot.left, slot.top, slot.right, slot.bottom);
            layoutHitBounds = new Bounds(slot.hitLeft, slot.hitTop, slot.hitRight, slot.hitBottom);
            originX = slot.gestureOriginX;
            originY = slot.gestureOriginY;
        }
    }

    static final class Geometry {
        final Viewport viewport;
        final Profile profile;
        final List<KeyGeometry> keys;

        Geometry(Viewport viewport, NextKeyMapping.Catalog catalog, List<KeyboardLayoutCalculator.Slot> slots) {
            this.viewport = viewport;
            this.profile = viewport.profile(catalog.scope);
            List<KeyGeometry> result = new ArrayList<>(slots.size());
            for (KeyboardLayoutCalculator.Slot slot : slots)
                result.add(new KeyGeometry(catalog.idOf(slot.key, slot.edgeRailDirection < 0), slot));
            this.keys = Collections.unmodifiableList(result);
        }
    }
}
