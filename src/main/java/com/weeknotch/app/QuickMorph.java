package com.weeknotch.app;

import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;

/**
 * One continuous contour. At zero its four cubic arcs are exactly the source circle.
 * The top rises first, then a shoulder travels across the screen; the inward arc is
 * the underside of that shoulder, not a second oval pasted over a menu. Work in a
 * canonical coordinate space so a left-hand button or an inverted menu mirrors it.
 */
final class QuickMorph {
    static final int PLATE=0xff1b1b1b;private static final float K=.55228475f;
    final Path path=new Path();private final Path local=new Path();private final Matrix mirror=new Matrix();
    static float clamp(float a){return Math.max(0,Math.min(1,a));}
    static float smooth(float a){a=clamp(a);return a*a*(3-2*a);}
    private static float mix(float a,float b,float t){return a+(b-a)*t;}
    private static float out(float t){t=clamp(t);float v=1-t;return 1-v*v*v;}
    void build(Rect anchor,RectF menu,float phase,float density,float railGap){
        path.rewind();if(anchor.isEmpty()||menu.isEmpty())return;
        float cx=anchor.exactCenterX(),cy=anchor.exactCenterY(),r=Math.max(.5f,Math.min(anchor.width(),anchor.height())*.5f);
        float sx=menu.centerX()<=cx?1:-1,sy=menu.centerY()<=cy?1:-1;
        float xA=(menu.left-cx)*sx,xB=(menu.right-cx)*sx,yA=(menu.top-cy)*sy,yB=(menu.bottom-cy)*sy;
        float fL=Math.min(xA,xB),fR=Math.max(xA,xB),fT=Math.min(yA,yB),fB=Math.min(-.2f,Math.max(yA,yB));
        float p=clamp(phase),rise=out(p),wide=smooth((p-.025f)/.72f);
        float left=mix(-r,fL,wide),right=mix(r,fR,wide),top=mix(-r,fT,rise);
        // Lift the underside out of the rail's line before unfurling the menu
        // horizontally into that space. A simultaneous generic scale briefly
        // paints the neighbouring rail on narrow screens, even if it is clear
        // at both endpoints. Use the actual gap between these particular controls.
        float ext=Math.max(0,-r-left),clear=Math.max(density,railGap-density);
        float lift=Math.max(out(p/.34f),smooth(ext/(.78f*clear)));
        float bottom=mix(0,fB,lift);
        // A 1.6dp finish holds the shoulder for a beat, then settles; the anchored
        // lower edge never scales, drifts, or pushes into the neighbouring tab rail.
        top-=density*1.6f*(float)Math.sin(Math.PI*clamp((p-.58f)/.42f));
        float h=Math.max(0,bottom-top),w=Math.max(0,right-left);
        float rTop=Math.max(0,Math.min(mix(r,19*density,rise),Math.min(w*.5f,h)));
        float rLow=Math.max(0,Math.min(18*density*wide,Math.min(h-rTop,w*.45f)));
        float reach=Math.max(0,Math.min(Math.min(24*density,1.9f*clear)*wide,(-r-left-rLow)*.9f));
        float neckStart=-r-reach,neckEnd=Math.min(0,bottom+Math.min(-bottom,28*density)*wide);
        local.rewind();local.moveTo(0,r);
        local.cubicTo(K*r,r,r,K*r,r,0);
        // Outer side is nearly straight. If insets shift an edge, an S easing
        // joins it tangentially rather than producing a diagonal corner.
        float sideTop=top+rTop,mid=sideTop*.5f;
        local.cubicTo(r,mid,right,mid,right,sideTop);
        local.cubicTo(right,top+(1-K)*rTop,right-(1-K)*rTop,top,right-rTop,top);
        local.lineTo(left+rTop,top);
        local.cubicTo(left+(1-K)*rTop,top,left,top+(1-K)*rTop,left,top+rTop);
        local.lineTo(left,bottom-rLow);
        local.cubicTo(left,bottom-(1-K)*rLow,left+(1-K)*rLow,bottom,left+rLow,bottom);
        local.lineTo(neckStart,bottom);
        local.cubicTo(neckStart+K*reach,bottom,-r,neckEnd-(neckEnd-bottom)*K,-r,neckEnd);
        local.lineTo(-r,0);local.cubicTo(-r,K*r,-K*r,r,0,r);local.close();
        mirror.reset();mirror.setScale(sx,sy);mirror.postTranslate(cx,cy);local.transform(mirror,path);
    }
}
