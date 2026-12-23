package com.weeknotch.app;

/** No device required. Exercise every breakpoint, including split screen. */
public final class DockMetricsTest {
    private static void check(boolean ok, int w) {
        if (!ok) throw new AssertionError("Invalid dock at " + w + "dp");
    }
    public static void main(String[] args) {
        for (int w=280; w<=1600; w++) {
            int h=DockMetrics.height(w), rail=DockMetrics.width(w), side=DockMetrics.side(w);
            int gap=w-2*side-rail-h;
            check(h==(w<300 ? 60 : w<340 ? 64 : 68),w);
            check(side>=4 && rail<=360 && gap>=DockMetrics.gap(w) && gap<=DockMetrics.gap(w)+1,w);
            double inset=.077*h, free=rail-2*inset;
            double pitch=(free-Math.max(h-2*inset,free/4))/3;
            check(pitch>=48-1e-6,w);
            check((h-18+DockMetrics.ICON)*.5 < h-25,w);
            check(DockMetrics.contentBottom(h)>=h+DockMetrics.FACE_BOTTOM+5,w);
            check(h*.56*(1+.79*.18)-h*.5 < DockMetrics.GUTTER_Y-.6,w);
        }
        check(DockMetrics.width(390)==290 && DockMetrics.side(390)==10,390);
        System.out.println("Dock metrics OK");
    }
}
