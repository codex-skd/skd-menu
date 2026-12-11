package com.skd.menu;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared registry of the default buttons actually built on the title screen, plus the
 * percent/pixel helpers used by both the title layout and the button edit screen. The title
 * screen mixin fills the registry every time it initializes, so other screens (edit mode)
 * reuse the exact same layout code path instead of duplicating the rules.
 */
public final class ButtonLayout {
    private ButtonLayout() {}

    /** A built default button: position/size as rendered, plus the computed default (pre-override) position. */
    public static final class Built {
        public final String id;
        public int x;
        public int y;
        public int width;
        public int height;
        /** Position the layout code computed from menu.json/automatic layout, before the user.json override. */
        public final int defaultX;
        public final int defaultY;
        /** True when a user.json position override was applied. */
        public final boolean userPositioned;
        /** Readable name for widgets without a vanilla translation key (foreign widgets); {@code null} otherwise. */
        public final String label;

        public Built(String id, int x, int y, int width, int height, int defaultX, int defaultY, boolean userPositioned) {
            this(id, x, y, width, height, defaultX, defaultY, userPositioned, null);
        }

        public Built(String id, int x, int y, int width, int height, int defaultX, int defaultY, boolean userPositioned,
                     String label) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.defaultX = defaultX;
            this.defaultY = defaultY;
            this.userPositioned = userPositioned;
            this.label = label;
        }
    }

    private static final Map<String, Built> BUILT = new LinkedHashMap<>();

    /** Drops the registry; called at the start of every title screen init. */
    public static void clear() {
        BUILT.clear();
    }

    /** Records (or replaces) a built button. Later positions win. */
    public static void record(Built built) {
        if (built == null || built.id == null) return;
        BUILT.put(built.id, built);
    }

    /** Re-syncs a recorded button's rendered position/size after the responsive layout pass runs. */
    public static void sync(String id, int x, int y, int width, int height) {
        Built built = BUILT.get(id);
        if (built == null) return;
        built.x = x;
        built.y = y;
        built.width = width;
        built.height = height;
    }

    /** Snapshot of the buttons currently built on the title screen, in build order. */
    public static List<Built> builtButtons() {
        return new ArrayList<>(BUILT.values());
    }

    public static Built built(String id) {
        return BUILT.get(id);
    }

    /** Converts a percentage (0-100) of a screen dimension into pixels. */
    public static int percentToPixels(float percent, int total) {
        return Math.round(percent / 100f * total);
    }

    /** Inverse of {@link #percentToPixels}: converts pixels into a percentage of the screen dimension. */
    public static float pixelsToPercent(int pixels, int total) {
        if (total <= 0) return 0f;
        float percent = pixels * 100f / total;
        return Math.round(percent * 100f) / 100f;
    }

    /** Keeps a position fully on-screen given the widget size and the screen dimension. */
    public static int clampOnScreen(int pos, int size, int screenTotal) {
        return Math.max(0, Math.min(pos, Math.max(0, screenTotal - size)));
    }
}
