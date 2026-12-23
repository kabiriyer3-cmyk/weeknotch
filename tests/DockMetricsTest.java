package com.weeknotch.app;

/** No device required. Check every breakpoint, including a small split window. */
public final class DockMetricsTest {
    private static void check(boolean ok, int w) {
        if (!ok) throw new AssertionError("Invalid dock at " + w + "dp");
    }
    public static void main(String[] args) {
        for (int w=280; w<=1600; w++) {
            int h=DockMetrics.height(w), rail=DockMetrics.width(w), side=DockMetrics.side(w);
            int gap=w-2*side-rail-h;
            check(h==(w<300 ? 60 : w<340 ? 64 : 68),w);
            check(side>=4 && gap>=DockMetrics.gap(w) && gap<=DockMetrics.gap(w)+1,w);
            int edge=w<300 ? 4 : w<320 ? 6 : w<360 ? 8 : Math.min(18,10+Math.max(0,w-400)/8);
            int oldRail=Math.min(360,w-h-(w<300 ? 8 : 12)-2*edge);
            check(rail<oldRail || (w==280 && rail==oldRail),w);
            double inset=.077*h, oldSlot=Math.max(h-2*inset,(oldRail-2*inset)/4);
            double heldW=DockMetrics.heldWidth(DockMetrics.pressBasis(w),h);
            double heldH=h*DockMetrics.HELD_HEIGHT, idleW=heldW*DockMetrics.REST_SCALE;
            double idleH=h-2*DockMetrics.inset(rail,h);
            check(Math.abs(heldW-oldSlot*1.23)<.001 && Math.abs(heldH-h*1.12)<.001,w);
            check(idleW<oldSlot && Math.abs(idleW/idleH-heldW/heldH)<.0001,w);
            double first=inset+Math.max(idleW,idleH)*.5, pitch=(rail-2*first)/3;
            check(pitch>=48-.0001,w);
            for(int i=0;i<4;i++) {
                double x=first+pitch*i;
                check(x-idleW*.5>=inset-.001 && x+idleW*.5<=rail-inset+.001,w);
                check(x-heldW*.5>=2.5-side && x+heldW*.5<=rail+gap-2.5,w);
            }
            check((h-18+DockMetrics.ICON)*.5 < h-25,w);
            check(DockMetrics.contentBottom(h)>=h+DockMetrics.FACE_BOTTOM+5,w);
            check(heldH*.5*(1+.79*.18)-h*.5 < DockMetrics.GUTTER_Y-.6,w);
        }
        check(DockMetrics.width(390)==270 && DockMetrics.side(390)==20,390);
        check(DockMetrics.width(432)==302 && DockMetrics.side(432)==25,432);
        System.out.println("Compact dock, equal proportions and preserved held size OK");
    }
}
