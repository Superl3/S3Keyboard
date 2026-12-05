package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Resolves measured window geometry outside the input hot path. No editor or view is retained. */
final class NextViewportResolver {
    // Keyboard-specific floor, not a general 48dp accessibility certification.
    static final float MIN_HIT_DP = 24f;
    private static final float MIN_SPLIT_WIDTH_DP = 520f;

    private NextViewportResolver() {}

    /** Only unconsumed insets in keyboard-local coordinates; never pass already consumed IME insets. */
    static final class Insets {
        static final Insets NONE = new Insets(0, 0, 0, 0);
        final int left, top, right, bottom;
        Insets(int left, int top, int right, int bottom) {
            if (left < 0 || top < 0 || right < 0 || bottom < 0)
                throw new IllegalArgumentException("Negative inset");
            this.left = left; this.top = top; this.right = right; this.bottom = bottom;
        }
    }

    /** Host dimensions are usable window bounds (not the physical display). */
    static NextViewport.Viewport viewport(long revision, int windowWidth, int windowHeight,
                                           int keyboardWidth, int keyboardHeight, float density) {
        return new NextViewport.Viewport(revision, windowWidth, windowHeight,
                keyboardWidth, keyboardHeight, density);
    }

    static final class Plan {
        final KeyboardSettings settings;
        final NextKeyMapping.Catalog catalog;
        final List<KeyboardRow> rows;
        final List<KeyboardLayoutCalculator.Slot> slots;
        final NextViewport.Geometry geometry;
        /** Resolved visual face, distinct from layout slot and hit ownership. */
        final List<NextViewport.Bounds> keycaps;
        final NextScreenLayoutProfiles.Mode mode;
        final NextViewport.Bounds cursorPad; // null unless explicitly enabled and split fits
        final boolean adaptive;
        final boolean splitUnavailable;
        final boolean undersizedHit;
        // IME must never opt out of Android back or home navigation.
        final List<NextViewport.Bounds> systemGestureExclusions = Collections.emptyList();

        Plan(NextViewport.Viewport viewport, KeyboardSettings settings, NextKeyMapping.Catalog catalog,
             List<KeyboardRow> rows, List<KeyboardLayoutCalculator.Slot> slots,
             NextScreenLayoutProfiles.Mode mode, NextViewport.Bounds pad,
             boolean adaptive, boolean splitUnavailable) {
            this.settings = settings;
            this.catalog = catalog;
            this.rows = Collections.unmodifiableList(new ArrayList<>(rows));
            this.slots = Collections.unmodifiableList(new ArrayList<>(slots));
            this.geometry = new NextViewport.Geometry(viewport, catalog, this.slots);
            List<NextViewport.Bounds> faces = new ArrayList<>(slots.size());
            for (KeyboardLayoutCalculator.Slot slot : slots) faces.add(keycap(slot, settings));
            this.keycaps = Collections.unmodifiableList(faces);
            this.mode = mode;
            this.cursorPad = pad;
            this.adaptive = adaptive;
            this.splitUnavailable = splitUnavailable;
            boolean small = false;
            for (KeyboardLayoutCalculator.Slot slot : slots) {
                small |= (slot.hitRight - slot.hitLeft) / viewport.density < MIN_HIT_DP - 0.01f
                        || (slot.hitBottom - slot.hitTop) / viewport.density < MIN_HIT_DP - 0.01f;
            }
            this.undersizedHit = small;
        }

        /** Half-open ownership; the cursor pad is never an ordinary key or a synthetic key ID. */
        boolean cursorPadContains(float x, float y) {
            return contains(cursorPad, x, y);
        }

        String hitIdAt(float x, float y) {
            if (cursorPadContains(x, y)) return null;
            for (NextViewport.KeyGeometry key : geometry.keys) {
                if (contains(key.layoutHitBounds, x, y)) return key.id;
            }
            return null;
        }

        /** A geometry revision must be cancelled or kept pinned by B/M; never retarget in flight. */
        boolean compatibleWith(Plan other) {
            if (other == null || geometry.viewport.revision != other.geometry.viewport.revision
                    || !geometry.viewport.sameDimensions(other.geometry.viewport)
                    || !geometry.profile.id().equals(other.geometry.profile.id())
                    || mode != other.mode || adaptive != other.adaptive
                    || !sameBounds(cursorPad, other.cursorPad)
                    || geometry.keys.size() != other.geometry.keys.size()) return false;
            for (int i = 0; i < geometry.keys.size(); i++) {
                NextViewport.KeyGeometry a = geometry.keys.get(i), b = other.geometry.keys.get(i);
                if (!a.id.equals(b.id) || !sameBounds(a.layoutBounds, b.layoutBounds)
                        || !sameBounds(a.layoutHitBounds, b.layoutHitBounds)
                        || !sameBounds(keycaps.get(i), other.keycaps.get(i))
                        || a.originX != b.originX || a.originY != b.originY) return false;
                KeyboardLayoutCalculator.Slot as = slots.get(i), bs = other.slots.get(i);
                if (as.bottomSpaceDirection != bs.bottomSpaceDirection
                        || as.edgeRailDirection != bs.edgeRailDirection
                        || as.primaryBottomControl != bs.primaryBottomControl
                        || as.compactSpecialColumn != bs.compactSpecialColumn
                        || as.dingulMainKey != bs.dingulMainKey
                        || as.key.icon != bs.key.icon || !java.util.Objects.equals(as.key.label, bs.key.label)
                        || !java.util.Objects.equals(as.key.tap, bs.key.tap)
                        || !java.util.Objects.equals(as.key.upSlide, bs.key.upSlide)
                        || !java.util.Objects.equals(as.key.downSlide, bs.key.downSlide)
                        || !java.util.Objects.equals(as.key.leftSlide, bs.key.leftSlide)
                        || !java.util.Objects.equals(as.key.rightSlide, bs.key.rightSlide)
                        || !java.util.Objects.equals(as.key.longPress, bs.key.longPress)) return false;
            }
            return true;
        }
    }

    static KeyboardSettings effectiveSettings(NextViewport.Viewport viewport, KeyboardSettings settings,
            KeyboardSurface surface, KeyboardLayoutProfiles profiles, NextScreenLayoutProfiles store) {
        NextScreenLayoutProfiles.Spec spec = selectedSpec(viewport, settings, surface, profiles, store);
        return spec == null ? settings : spec.apply(settings);
    }

    private static NextScreenLayoutProfiles.Spec selectedSpec(NextViewport.Viewport viewport,
            KeyboardSettings settings, KeyboardSurface surface, KeyboardLayoutProfiles profiles,
            NextScreenLayoutProfiles store) {
        if (store == null || settings.remoteModeEnabled || surface != KeyboardSurface.NORMAL) return null;
        return store.get(viewport.profile(NextKeyMapping.scope(settings, surface, profiles)));
    }

    static Plan layout(NextViewport.Viewport viewport, KeyboardSettings settings,
                       KeyboardSurface surface, KeyboardLayoutProfiles profiles,
                       KeyboardErgonomicsOptions ergonomics, NextScreenLayoutProfiles store,
                       Insets insets) {
        return layout(viewport, settings, surface, profiles, ergonomics, store, insets, null, null);
    }

    static Plan layout(NextViewport.Viewport viewport, KeyboardSettings settings,
                       KeyboardSurface surface, KeyboardLayoutProfiles profiles,
                       KeyboardErgonomicsOptions ergonomics, NextScreenLayoutProfiles store,
                       Insets insets, NextCustomKeyStore.Document custom, NextEditorSession session) {
        if (viewport == null || settings == null || profiles == null || surface == null || insets == null)
            throw new IllegalArgumentException("Missing geometry input");
        // Watch/Radial has a separate non-row renderer. M must never route it here.
        String scope = NextKeyMapping.scope(settings, surface, profiles);
        NextScreenLayoutProfiles.Spec spec = selectedSpec(viewport, settings, surface, profiles, store);
        if (spec == null) {
            List<KeyboardRow> rows = KeyboardLayoutFactory.build(settings, surface, profiles);
            NextKeyMapping.Catalog catalog = new NextKeyMapping.Catalog(scope, rows);
            rows = NextRuntimeKeys.rows(rows, catalog, custom, session);
            return new Plan(viewport, settings, catalog, rows,
                    KeyboardLayoutCalculator.layout(rows, settings, ergonomics,
                            viewport.keyboardWidthPx, viewport.keyboardHeightPx, viewport.density),
                    NextScreenLayoutProfiles.Mode.FULL, null, false, false);
        }
        KeyboardSettings effective = spec.apply(settings);
        List<KeyboardRow> rows = KeyboardLayoutFactory.build(effective, surface, profiles);
        NextKeyMapping.Catalog catalog = new NextKeyMapping.Catalog(scope, rows);
        rows = NextRuntimeKeys.rows(rows, catalog, custom, session);
        boolean customOrder = NextRuntimeKeys.ownsBottomOrder(catalog, custom, session);
        float d = viewport.density;
        float safeW = viewport.keyboardWidthPx - (float) insets.left - insets.right;
        float safeH = viewport.keyboardHeightPx - (float) insets.top - insets.bottom;
        if (safeW < 1 || safeH < rows.size() || Float.isInfinite(safeW) || Float.isInfinite(safeH))
            throw new IllegalArgumentException("No usable keyboard window");

        boolean qwerty = profiles.activeIsQwerty(effective.keyboardMode);
        NextScreenLayoutProfiles.Mode mode = spec.mode;
        boolean splitUnavailable = mode == NextScreenLayoutProfiles.Mode.SPLIT
                && (!qwerty || (safeW - (spec.leftDp + spec.rightDp) * d) / d < MIN_SPLIT_WIDTH_DP);
        if (splitUnavailable) mode = NextScreenLayoutProfiles.Mode.FULL;
        float width = safeW;
        if (mode == NextScreenLayoutProfiles.Mode.LEFT || mode == NextScreenLayoutProfiles.Mode.RIGHT
                || mode == NextScreenLayoutProfiles.Mode.BALANCED) {
            float maxWidth = (mode == NextScreenLayoutProfiles.Mode.BALANCED ? 600f : 420f) * d;
            width = Math.min(safeW, Math.max(Math.min(safeW, 280f * d),
                    Math.min(maxWidth, safeW * spec.widthPercent / 100f)));
        }
        float x = insets.left + (mode == NextScreenLayoutProfiles.Mode.RIGHT ? safeW - width
                : mode == NextScreenLayoutProfiles.Mode.BALANCED ? (safeW - width) / 2f : 0f);
        float height = Math.min(safeH, effective.measuredHeightDp() * d);
        if (height < rows.size()) throw new IllegalArgumentException("Insufficient row height");
        float y = viewport.keyboardHeightPx - insets.bottom - height;

        // Preserve the original Dingul rail/gesture flags. The opt-in path adjusts row bands,
        // not key meaning. Existing non-adaptive calculator is untouched.
        List<KeyboardLayoutCalculator.Slot> base = KeyboardLayoutCalculator.layout(
                rows, effective, ergonomics, width, height, d);
        Map<GestureKey, KeyboardLayoutCalculator.Slot> byKey = new IdentityHashMap<>();
        List<KeyboardLayoutCalculator.Slot> assists = new ArrayList<>();
        for (KeyboardLayoutCalculator.Slot s : base) {
            if (s.edgeRailDirection < 0) assists.add(s);
            else byKey.put(s.key, s);
        }

        float left = Math.min(spec.leftDp * d, width * 0.2f);
        float right = Math.min(spec.rightDp * d, width * 0.2f);
        // Guarantee space for the row before allocating margins. Extreme user padding is reduced,
        // never silently drops a key; undersizedHit reports when the window itself is too small.
        float maxMargins = Math.max(0f, width - Math.min(width, (qwerty ? 260f : 140f) * d));
        if (left + right > maxMargins && left + right > 0f) {
            float scale = maxMargins / (left + right);
            left *= scale; right *= scale;
        }
        float boardLeft = x + left, boardRight = x + width - right;
        float gap = mode == NextScreenLayoutProfiles.Mode.SPLIT
                ? Math.min(spec.splitGapDp * d, Math.min((boardRight - boardLeft) * 0.35f,
                    Math.max(0f, boardRight - boardLeft - 2f * 5f * MIN_HIT_DP * d))) : 0f;
        float mid = (boardLeft + boardRight) / 2f;

        boolean number = effective.showNumberRow;
        int count = rows.size();
        float topPad = spec.topDp * d, bottomPad = spec.bottomDp * d;
        float rowGap = spec.rowGapDp * d, numberGap = number ? spec.numberGapDp * d : 0;
        float bottomGap = spec.bottomRowGapDp * d;
        float gaps = topPad + bottomPad + rowGap * (count - 1) + numberGap + bottomGap;
        float maxGaps = Math.max(0f, height - Math.min(height, count * MIN_HIT_DP * d));
        float scale = gaps > maxGaps && gaps > 0 ? maxGaps / gaps : 1f;
        topPad *= scale; bottomPad *= scale; rowGap *= scale;
        numberGap *= scale; bottomGap *= scale;
        float rowsHeight = height - topPad - bottomPad - rowGap * (count - 1) - numberGap - bottomGap;
        float controlHeight = Math.min(KeyboardSettings.DEFAULT_BOTTOM_CONTROL_ROW_HEIGHT_DP * d,
                rowsHeight / count);
        int charCount = count - 1 - (number ? 1 : 0);
        float charHeight = (rowsHeight - controlHeight * (number ? 2 : 1)) / charCount;
        float rowY = y + topPad;
        List<KeyboardLayoutCalculator.Slot> slots = new ArrayList<>();
        int assistIndex = 0;
        for (int i = 0; i < count; i++) {
            KeyboardRow row = rows.get(i);
            boolean bottom = i == count - 1;
            boolean num = number && i == 0;
            float rowHeight = bottom || num ? controlHeight : charHeight;
            if (bottom) rowY += bottomGap;
            List<GestureKey> keys = bottom && !customOrder ? orderedBottom(row.keys, spec.bottomOrder, catalog) : row.keys;
            if (qwerty || bottom || num) {
                if (mode == NextScreenLayoutProfiles.Mode.SPLIT) {
                    int cut = bottom ? bottomCut(keys, spec.functionPercent) : (keys.size() + 1) / 2;
                    place(keys, 0, cut, boardLeft, mid - gap / 2f, rowY, rowHeight,
                            effective, spec, byKey, bottom, true, row.baseUnits, d, slots);
                    place(keys, cut, keys.size(), mid + gap / 2f, boardRight, rowY, rowHeight,
                            effective, spec, byKey, bottom, true, row.baseUnits, d, slots);
                } else {
                    place(keys, 0, keys.size(), boardLeft, boardRight, rowY, rowHeight,
                            effective, spec, byKey, bottom, false, row.baseUnits, d, slots);
                }
            } else {
                // Keep the legacy Dingul main/function/assist relationships and origins.
                // Clamp each row to its actual band, then scale into the reserved board width.
                List<KeyboardLayoutCalculator.Slot> legacy = new ArrayList<>();
                if (assistIndex < assists.size()) legacy.add(assists.get(assistIndex++));
                for (GestureKey key : keys) legacy.add(byKey.get(key));
                float sourceLeft = Float.MAX_VALUE, sourceRight = -Float.MAX_VALUE;
                float sourceTop = Float.MAX_VALUE, sourceBottom = -Float.MAX_VALUE;
                for (KeyboardLayoutCalculator.Slot s : legacy) {
                    sourceLeft = Math.min(sourceLeft, Math.min(s.left, s.hitLeft));
                    sourceRight = Math.max(sourceRight, Math.max(s.right, s.hitRight));
                    sourceTop = Math.min(sourceTop, Math.min(s.top, s.hitTop));
                    sourceBottom = Math.max(sourceBottom, Math.max(s.bottom, s.hitBottom));
                }
                // Preserve the original visual proportions but partition overlapping hit ownership.
                for (int j = 0; j < legacy.size(); j++) {
                    KeyboardLayoutCalculator.Slot s = legacy.get(j);
                    float lo = j == 0 ? sourceLeft : boundary(legacy.get(j - 1), s);
                    float hi = j + 1 == legacy.size() ? sourceRight : boundary(s, legacy.get(j + 1));
                    float hitL = Math.max(lo, Math.min(s.hitLeft, s.left));
                    float hitR = Math.min(hi, Math.max(s.hitRight, s.right));
                    float visL = Math.max(hitL, s.left);
                    float visR = Math.min(hitR, s.right);
                    float hitT = Math.min(s.top, s.hitTop);
                    float hitB = Math.max(s.bottom, s.hitBottom);
                    slots.add(new KeyboardLayoutCalculator.Slot(s.key,
                            map(visL, sourceLeft, sourceRight, boardLeft, boardRight),
                            map(s.top, sourceTop, sourceBottom, rowY, rowY + rowHeight),
                            map(visR, sourceLeft, sourceRight, boardLeft, boardRight),
                            map(s.bottom, sourceTop, sourceBottom, rowY, rowY + rowHeight),
                            map(hitL, sourceLeft, sourceRight, boardLeft, boardRight),
                            map(hitT, sourceTop, sourceBottom, rowY, rowY + rowHeight),
                            map(hitR, sourceLeft, sourceRight, boardLeft, boardRight),
                            map(hitB, sourceTop, sourceBottom, rowY, rowY + rowHeight),
                            map(Math.max(hitL, Math.min(hitR, s.gestureOriginX)), sourceLeft, sourceRight, boardLeft, boardRight),
                            map(s.gestureOriginY, sourceTop, sourceBottom, rowY, rowY + rowHeight),
                            s.primaryBottomControl, s.compactSpecialColumn, s.dingulMainKey,
                            s.edgeRailDirection, s.bottomSpaceDirection));
                }
            }
            rowY += rowHeight;
            if (num) rowY += numberGap;
            if (!bottom) rowY += rowGap;
        }
        NextViewport.Bounds pad = mode == NextScreenLayoutProfiles.Mode.SPLIT && spec.cursorPad && gap >= MIN_HIT_DP * d
                ? new NextViewport.Bounds(mid - gap / 2f, y + topPad, mid + gap / 2f, y + height - bottomPad)
                : null;
        return new Plan(viewport, effective, catalog, rows, slots, mode, pad, true, splitUnavailable);
    }

    private static List<GestureKey> orderedBottom(List<GestureKey> keys, List<String> order,
                                                   NextKeyMapping.Catalog catalog) {
        List<GestureKey> result = new ArrayList<>(keys.size());
        for (String id : order) {
            GestureKey key = catalog.keys().get(id);
            if (keys.contains(key)) result.add(key);
        }
        for (GestureKey key : keys) if (!result.contains(key)) result.add(key);
        return result;
    }

    private static float weight(GestureKey key, int functionPercent) {
        return key.widthUnits * (KeyboardCommands.isCommand(key.tap)
                && !KeyboardCommands.CMD_SPACE.equals(key.tap) ? functionPercent / 100f : 1f);
    }

    private static int bottomCut(List<GestureKey> keys, int functionPercent) {
        float total = 0, left = 0, best = Float.MAX_VALUE;
        int cut = 1;
        for (GestureKey k : keys) total += weight(k, functionPercent);
        for (int i = 1; i < keys.size(); i++) {
            left += weight(keys.get(i - 1), functionPercent);
            float error = Math.abs(total - 2 * left);
            if (error < best) { best = error; cut = i; }
        }
        return cut;
    }

    private static void place(List<GestureKey> keys, int start, int end, float left, float right,
                              float y, float height, KeyboardSettings settings,
                              NextScreenLayoutProfiles.Spec spec,
                              Map<GestureKey, KeyboardLayoutCalculator.Slot> base,
                              boolean bottom, boolean split, int baseUnits, float density,
                              List<KeyboardLayoutCalculator.Slot> result) {
        int n = end - start;
        if (n == 0) return;
        float width = right - left;
        float sum = 0;
        int spaceIndex = -1;
        for (int i = 0; i < keys.size(); i++) {
            if (KeyboardCommands.CMD_SPACE.equals(keys.get(i).tap)) spaceIndex = i;
            if (i >= start && i < end) sum += weight(keys.get(i), spec.functionPercent);
        }
        float desiredGap = bottom ? 0 : KeyboardShapeMetrics.visualGapPx(
                settings.keyGapDp, width / n, height);
        float min = Math.min(MIN_HIT_DP * density, width / n);
        float gap = Math.min(desiredGap, Math.max(0f, width - min * n) / Math.max(1, n - 1));
        float available = width - gap * (n - 1);
        // Keep QWERTY stagger on nonsplit rows; preserve a minimum hit width where feasible.
        if (!split && !bottom && baseUnits > sum) {
            float centered = Math.max(min * n, available * sum / baseUnits);
            left += (available - centered) / 2f;
            available = centered;
        }
        // Preserve proportional widths where feasible; only clamp undersized keys.
        float[] widths = new float[n];
        float remaining = available, remainingWeight = sum;
        boolean changed;
        do {
            changed = false;
            for (int i = start; i < end && remainingWeight > 0; i++) {
                if (widths[i - start] != 0) continue;
                float w = weight(keys.get(i), spec.functionPercent);
                if (remaining * w / remainingWeight < min) {
                    widths[i - start] = min;
                    remaining -= min;
                    remainingWeight -= w;
                    changed = true;
                }
            }
        } while (changed && remainingWeight > 0);
        for (int i = start; i < end; i++) {
            GestureKey key = keys.get(i);
            KeyboardLayoutCalculator.Slot old = base.get(key);
            float keyWidth = widths[i - start] != 0 ? widths[i - start]
                    : remaining * weight(key, spec.functionPercent) / remainingWeight;
            float r = left + keyWidth;
            int direction = bottom && spaceIndex >= 0 && i != spaceIndex ? (i < spaceIndex ? 1 : -1) : 0;
            // Fill only the internal horizontal spacing between adjacent keys, not the
            // one-hand margin, system inset or split center. Half-open ownership is unique.
            float hitLeft = i == start ? left : left - gap / 2f;
            float hitRight = i == end - 1 ? r : r + gap / 2f;
            result.add(new KeyboardLayoutCalculator.Slot(key, left, y, r, y + height,
                    hitLeft, y, hitRight, y + height, (left + r) / 2f, y + height / 2f,
                    old.primaryBottomControl, old.compactSpecialColumn, old.dingulMainKey,
                    old.edgeRailDirection, direction));
            left = r + gap;
        }
    }

    private static float boundary(KeyboardLayoutCalculator.Slot left, KeyboardLayoutCalculator.Slot right) {
        return (left.left + left.right + right.left + right.right) / 4f;
    }

    // Same visual inset policy as the existing KeySlot. For adaptive wiring B/M can use
    // these faces directly, but must keep the authoritative nonoverlapping layout hit bounds.
    private static NextViewport.Bounds keycap(KeyboardLayoutCalculator.Slot slot, KeyboardSettings settings) {
        float width = slot.right - slot.left, height = slot.bottom - slot.top;
        float gap = KeyboardShapeMetrics.visualGapPx(settings.keyGapDp, width, height);
        float insetY = Math.min(gap / 2f, height * 0.18f);
        float insetX = Math.min(gap, width * 0.32f);
        return new NextViewport.Bounds(slot.left + (slot.bottomSpaceDirection < 0 ? insetX : 0),
                slot.top + insetY, slot.right - (slot.bottomSpaceDirection > 0 ? insetX : 0),
                slot.bottom - insetY);
    }

    private static boolean contains(NextViewport.Bounds b, float x, float y) {
        return b != null && x >= b.left && x < b.right && y >= b.top && y < b.bottom;
    }

    private static float map(float value, float a, float b, float c, float d) {
        return c + (d - c) * Math.max(0f, Math.min(1f, (value - a) / Math.max(0.0001f, b - a)));
    }

    private static boolean sameBounds(NextViewport.Bounds a, NextViewport.Bounds b) {
        return a == b || (a != null && b != null && a.left == b.left && a.top == b.top
                && a.right == b.right && a.bottom == b.bottom);
    }
}
