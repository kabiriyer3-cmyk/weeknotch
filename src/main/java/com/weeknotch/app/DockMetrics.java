package com.weeknotch.app;

/** All values are dp in the window after system insets. The optical margin
 * is not part of the visible bar, hit targets or gap to the independent Add. */
final class DockMetrics {
    private DockMetrics() {}
    static final int ICON = 26, GUTTER_Y = 12, MARGIN_Y = 14;
    static final int FACE_BOTTOM = MARGIN_Y + 1;
    static int height(int w) { return w < 300 ? 60 : w < 340 ? 64 : 68; }
    static int gap(int w) { return w < 300 ? 8 : 12; }
    static final int MIN_TAB = 48;
    static final float INSET = .077f, HELD_HEIGHT = 1.12f;
    static final float REST_SCALE = (1f - 2f * INSET) / HELD_HEIGHT;

    // The old span is a sizing reference only. Narrowing the physical rail
    // must not make the pressed capsule smaller, even on the end tabs.
    static int pressBasis(int w) {
        int edge = w < 300 ? 4 : w < 320 ? 6 : w < 360 ? 8 :
                Math.min(18, 10 + Math.max(0, w - 400) / 8);
        return Math.max(1, Math.min(360, w - height(w) - gap(w) - 2 * edge));
    }
    // Inputs may both be px (actual measurement) or both dp (layout plan).
    static float inset(int rail, int h) { return Math.min(rail * .08f, h * INSET); }
    static float heldWidth(int basis, int h) {
        float pad = inset(basis, h);
        float free = Math.max(1f, basis - 2f * pad);
        float slot = Math.min(free, Math.max(h - 2f * pad, free * .25f));
        return 1.23f * slot;
    }
    static int width(int w) {
        int basis = pressBasis(w), h = height(w);
        float idle = heldWidth(basis, h) * REST_SCALE;
        int compact = Math.round(4f * idle + 2f * inset(basis, h));
        // End centres are at least half a rail height from either side.
        // Keep the three intervals between centres large enough for touch.
        return Math.min(basis, Math.max(h + 3 * MIN_TAB, compact));
    }
    static int side(int w) { return Math.max(0, (w - width(w) - gap(w) - height(w)) / 2); }
    static int contentBottom(int h) { return h + FACE_BOTTOM + 9; }
}
