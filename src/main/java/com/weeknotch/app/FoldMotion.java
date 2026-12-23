package com.weeknotch.app;

/** Choreography in design space; no Android dependency, timers or frame counters.
 * All layers sample the same instant. The logo is based on the 64-unit launcher art.
 * Background positions are in units of the viewport's short side. */
final class FoldMotion {
    static final int DURATION_MS = 1340;
    static final float SLOPE = -.47f;
    static final class Leaf {
        float sx, sy, x, y, alpha;
        void pose(float width, float height, float along, float lift, float opacity) {
            sx=width; sy=height; x=along; y=lift; alpha=opacity;
        }
    }
    static final class Plane {
        float x,y,alpha;
        void place(float x,float y,float alpha) { this.x=x; this.y=y; this.alpha=alpha; }
    }
    final Leaf[] leaves = {new Leaf(), new Leaf(), new Leaf()};
    final Plane[] planes = {new Plane(), new Plane(), new Plane()};
    float opacity, scale, glint;
    private static float fraction(float t,float a,float b) {
        return Math.max(0f, Math.min(1f,(t-a)/(b-a)));
    }
    private static float smooth(float t,float a,float b) {
        float k=fraction(t,a,b);
        return k*k*(3f-2f*k);
    }
    // Early acceleration, then a longer deceleration to zero speed with no bounce.
    private static float open(float t,float a,float b) {
        float r=1f-fraction(t,a,b);
        return 1f-r*r*r*r*(5f-4f*r);
    }
    void sample(float ms) {
        float ignite=open(ms,0,320), cap=open(ms,68,655);
        float middle=open(ms,220,765), last=open(ms,356,860);
        float sweep=smooth(ms,400,1020), exit=smooth(ms,1040,DURATION_MS);
        leaves[0].pose(.31f+.69f*ignite,.056f+.944f*cap,0,.30f*(1-cap),.70f+.30f*ignite);
        leaves[1].pose(.77f+.23f*middle,.07f+.93f*middle,27*(1-middle),11*(1-middle),smooth(ms,171,404));
        leaves[2].pose(.75f+.25f*last,.05f+.95f*last,-18*(1-last),30*(1-last),smooth(ms,305,531));
        // Each reflection is physically tied to its matching hinge, then all three
        // catch the same glancing light as the assembled mark.
        planes[0].place(-.56f+.47f*cap+.27f*sweep,.02f-.18f*cap-.075f*exit,.95f*ignite*(1-.62f*sweep));
        planes[1].place(.58f-.62f*middle+.17f*sweep,.29f-.138f*middle+.08f*exit,.82f*open(ms,124,620)*(1-.56f*sweep));
        planes[2].place(-.65f+.45f*last+.31f*sweep,.43f-.154f*last+.14f*exit,.42f*open(ms,305,702)*(1-.70f*sweep));
        glint=-58f+122f*sweep;
        opacity=1f-exit;
        scale=1f-.065f*exit;
    }
}
