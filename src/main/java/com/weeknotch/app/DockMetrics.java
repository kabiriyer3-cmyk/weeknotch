package com.weeknotch.app;

/** Window layout is in dp. The shape helpers also work on measured pixels. */
final class DockMetrics {
    private DockMetrics() {}
    static final int ICON = 24, ICON_BOTTOM = 16, LABEL_HEIGHT = 14, LABEL_BOTTOM = 7;
    static final int GUTTER_Y = 12, MARGIN_Y = 14, FACE_BOTTOM = MARGIN_Y + 1;
    static final int MIN_TAB = 48;
    private static final int HEIGHT = 52, MAX_RAIL = 360;
    static final float INSET = .077f, HELD_HEIGHT = 1.12f;

    static int height(int w) { return HEIGHT; }
    static int gap(int w) { return w < 300 ? 8 : 12; }
    static int width(int w) {
        // Reserve Add and its gap first. On a wide screen stop at four 88dp
        // slots plus the two end insets, rather than stretching across a tablet.
        int edge = w < 320 ? 8 : 12;
        return Math.max(1, Math.min(MAX_RAIL, w - height(w) - gap(w) - 2 * edge));
    }
    static int side(int w) { return Math.max(0, (w - width(w) - gap(w) - height(w)) / 2); }
    static int contentBottom(int h) { return h + FACE_BOTTOM + 9; }

    static float inset(int rail, int h) { return Math.min(rail * .08f, h * INSET); }
    static float slotWidth(int rail, int h) {
        return Math.max(1f, (rail - 2f * inset(rail, h)) * .25f);
    }
    static float heldWidth(int rail, int h) {
        // Move the contour out by the same distance on both axes. This keeps
        // the straight section of the pill stable until motion stretches it.
        float growth = h * (HELD_HEIGHT - 1f) + 2f * inset(rail, h);
        return Math.min(Math.max(1, rail), slotWidth(rail, h) + growth);
    }
}
