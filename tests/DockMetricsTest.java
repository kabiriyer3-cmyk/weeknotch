package com.weeknotch.app;

/** No device required. Verify compact phones, split windows and the tablet width cap. */
public final class DockMetricsTest {
    private static void check(boolean ok, int w) {
        if (!ok) throw new AssertionError("Invalid dock at " + w + "dp");
    }
    public static void main(String[] args) {
        for (int w = 280; w <= 1600; w++) {
            int h = DockMetrics.height(w), rail = DockMetrics.width(w), side = DockMetrics.side(w);
            int gap = w - 2 * side - rail - h;
            check(h == 52 && rail <= 360 && side >= 8, w);
            check(gap >= DockMetrics.gap(w) && gap <= DockMetrics.gap(w) + 1, w);
            double inset = DockMetrics.inset(rail, h);
            double idleW = DockMetrics.slotWidth(rail, h), idleH = h - 2 * inset;
            double heldW = DockMetrics.heldWidth(rail, h), heldH = h * DockMetrics.HELD_HEIGHT;
            check(Math.abs(inset - .077 * h) < .001, w);
            check(idleW >= DockMetrics.MIN_TAB && h >= DockMetrics.MIN_TAB, w);
            check(Math.abs(4 * idleW + 2 * inset - rail) < .001, w);
            check(idleW > idleH && idleW / idleH <= 2.01, w);
            check(Math.abs(heldH - 58.24) < .001 && heldW > idleW, w);
            check(Math.abs((heldW - idleW) - (heldH - idleH)) < .001, w);
            for (int i = 0; i < 4; i++) {
                double x = inset + (i + .5) * idleW;
                check(x - idleW * .5 >= inset - .001 && x + idleW * .5 <= rail - inset + .001, w);
                check(x - heldW * .5 >= 2.5 - side && x + heldW * .5 <= rail + gap - 2.5, w);
                if (i == 0) check(Math.abs(x - heldW * .5 + (heldH - h) * .5) < .001, w);
            }
            double iconCenter = (h - DockMetrics.ICON_BOTTOM) * .5;
            int labelTop = h - DockMetrics.LABEL_BOTTOM - DockMetrics.LABEL_HEIGHT;
            check(iconCenter - DockMetrics.ICON * .5 > inset, w);
            check(iconCenter + DockMetrics.ICON * .5 < labelTop && DockMetrics.LABEL_BOTTOM > inset, w);
            check(DockMetrics.contentBottom(h) >= h + DockMetrics.FACE_BOTTOM + 5, w);
            check(heldH * .5 * (1 + .79 * .18) - h * .5 < DockMetrics.GUTTER_Y - .6, w);
        }
        check(DockMetrics.width(390) == 302 && DockMetrics.side(390) == 12, 390);
        check(DockMetrics.width(432) == 344 && DockMetrics.side(432) == 12, 432);
        check(DockMetrics.width(600) == 360, 600);
        System.out.println("Slim dock, four equal slots and concentric lens lift OK");
    }
}
