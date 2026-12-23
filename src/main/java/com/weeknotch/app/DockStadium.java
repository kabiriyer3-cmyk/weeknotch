package com.weeknotch.app;

import android.graphics.Path;
import android.graphics.RectF;

/** One measured circular cap profile for the flat hardware, the lifted glass, and its ink mask. */
final class DockStadium {
    static float radius(RectF r){return Math.min(r.width(),r.height())*.5f;}
    static void outline(Path p,RectF b){
        p.rewind();if(!b.isEmpty()){float r=radius(b);p.addRoundRect(b,r,r,Path.Direction.CW);}
    }
    // Vertical map of an undeformed stadium (u=(x-cx)/halfW):
    // y' = cy + (y-cy)*(1+taper*u) + tip*u. The leading and trailing shoulders vary
    // independently instead of rotating/scaling a rigid bitmap. Eight tangent-matched
    // cubic arcs approximate the deformed circles; flat parts remain exact straight lines.
    private static final float S=.70710678f,K=.26521649f;
    private static final float[] AX={0,S,1,S,0,-S,-1,-S,0}, AY={-1,-S,0,S,1,S,0,-S,-1};
    private static float yy(float x,float y,float cx,float cy,float hw,float taper,float tip){
        float u=(x-cx)/hw;return cy+(y-cy)*(1+taper*u)+tip*u;
    }
    private static float ddy(float x,float y,float dx,float dy,float cx,float cy,float hw,float taper,float tip){
        return dy*(1+taper*(x-cx)/hw)+dx*((y-cy)*taper+tip)/hw;
    }
    static void outline(Path path,RectF box,float taper,float tip){
        if(Math.abs(taper)<.00001f&&Math.abs(tip)<.0001f){outline(path,box);return;}
        path.rewind();if(box.isEmpty())return;
        float cx=box.centerX(),cy=box.centerY(),hw=box.width()*.5f,hh=box.height()*.5f,r=Math.min(hw,hh),sx=hw-r,sy=hh-r;
        for(int q=0;q<4;q++){
            float ox=cx+(q<2?sx:-sx),oy=cy+(q==0||q==3?-sy:sy);int i=q*2;
            float x=ox+r*AX[i],y=oy+r*AY[i],my=yy(x,y,cx,cy,hw,taper,tip);
            if(q==0)path.moveTo(x,my);else path.lineTo(x,my);
            for(int j=i;j<i+2;j++){
                float xn=ox+r*AX[j+1],yn=oy+r*AY[j+1],myn=yy(xn,yn,cx,cy,hw,taper,tip);
                float dx=-r*AY[j],dy=r*AX[j],nx=-r*AY[j+1],ny=r*AX[j+1];
                path.cubicTo(x+K*dx,my+K*ddy(x,y,dx,dy,cx,cy,hw,taper,tip),
                    xn-K*nx,myn-K*ddy(xn,yn,nx,ny,cx,cy,hw,taper,tip),xn,myn);
                x=xn;y=yn;my=myn;
            }
        }
        path.close();
    }
    final RectF outer=new RectF(),lens=new RectF();
    int width, height;
    private int pressBasis;
    float inset, innerW, innerH, heldW, heldH, first, step=1, taper, tip;
    void size(int w, int h, int basis) {
        if (w == width && h == height && basis == pressBasis) return;
        width = Math.max(0, w);
        height = Math.max(0, h);
        pressBasis = basis;
        outer.set(0, 0, width, height);
        inset = DockMetrics.inset(width, height);
        float available = Math.max(1f, width - 2f * inset);
        heldW = Math.min(Math.max(1, width), DockMetrics.heldWidth(basis, height));
        heldH = Math.max(1f, height * DockMetrics.HELD_HEIGHT);
        innerW = Math.min(available, heldW * DockMetrics.REST_SCALE);
        innerH = Math.max(1f, height - 2f * inset);
        // Centre each endpoint in its rounded cap on narrow screens. The
        // extra touch room belongs to the cell, not to the visible indicator.
        float endSpan = Math.min(available, Math.max(innerW, innerH));
        first = inset + endSpan * .5f;
        step = Math.max(.001f, (available - endSpan) / 3f);
        pose(0, 0);
    }
    float center(float slot){return first+slot*step;}
    float index(float x){return (x-first)/step;}
    int boundary(int i){return Math.round(first+(i-.5f)*step);}
    void pose(float slot,float lift){pose(slot,lift,0,Float.MAX_VALUE);}
    void pose(float slot,float lift,float strain,float clearance){pose(slot,lift,strain,0,0,0,clearance,Float.MAX_VALUE);}
    void pose(float slot,float lift,float strain,float impact,float rock,int wall,float clearance,float verticalClearance){
        slot=Math.max(0,Math.min(3,slot));lift=Math.max(0,Math.min(1,lift));
        // At a physical edge attenuate only the small added travel strain; the full held
        // width remains intact. No scaling, pushing or invalidating the independent plus.
        float travel=.25f+.75f*Math.min(1,Math.min(slot,3-slot)*3f);
        float elastic=Math.max(-.030f,Math.min(.115f,strain))*travel;
        // Interpolate equal-aspect stadiums, independent of the selected slot.
        // Only transient motion/impact can strain them; the rail never changes.
        float neutral = (innerW + (heldW - innerW) * lift) * .5f;
        float hw = neutral * (1 + elastic + impact);
        float hh = (innerH + (heldH - innerH) * lift) * .5f * (1 - .91f*elastic - .79f*impact);
        // Keep the leading contact patch parked while mass behind it compresses. On
        // reversal contact releases by distance, not by an arbitrary animation timer.
        float distance=wall<0?slot:3-slot,grip=wall==0?0:Math.max(0,1-distance/.23f);
        float x=center(slot)-wall*(hw-neutral)*grip-rock*elastic*neutral*.42f*(1-grip);
        float safe=Math.max(0,clearance);x=Math.max(hw-safe,Math.min(width+safe-hw,x));
        // A little side-to-side pitch plus unequal shoulder thickness. Inset the
        // deformation envelope, not the screen, if a genuinely small preview is used.
        taper=-.045f*rock;tip=-height*.031f*rock;
        float warp=Math.abs(tip)+hh*Math.abs(taper),budget=Math.max(0,verticalClearance+height*.5f-hh);
        if(warp>budget&&warp>0){float fit=budget/warp;taper*=fit;tip*=fit;}
        float y=height*.5f;lens.set(x-hw,y-hh,x+hw,y+hh);
    }
}
