package com.weeknotch.app;

/** All values are dp in the window after system insets. The optical margin
 * is not part of the visible bar, hit targets or gap to the independent Add. */
final class DockMetrics {
    private DockMetrics() {}
    static final int ICON = 26, GUTTER_Y = 12, MARGIN_Y = 14;
    static final int FACE_BOTTOM = MARGIN_Y + 1;
    static int height(int w) { return w < 300 ? 60 : w < 340 ? 64 : 68; }
    static int gap(int w) { return w < 300 ? 8 : 12; }
    static int width(int w) {
        int edge = w < 300 ? 4 : w < 320 ? 6 : w < 360 ? 8 :
                Math.min(18, 10 + Math.max(0, w - 400) / 8);
        return Math.max(1, Math.min(360, w - height(w) - gap(w) - 2 * edge));
    }
    static int side(int w) { return Math.max(0, (w - width(w) - gap(w) - height(w)) / 2); }
    static int contentBottom(int h) { return h + FACE_BOTTOM + 9; }
}
