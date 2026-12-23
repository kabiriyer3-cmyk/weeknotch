package com.weeknotch.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;

/** A bounded native transition for explicit page changes. The outgoing page is
 * removed from Android's child / input / accessibility tree immediately. The
 * framework's draw-only ViewGroupOverlay retains it only for the short dissolve
 * (no screenshot, persistent overlay, input target or pending navigation). */
final class PageMotion {
    static final PathInterpolator SOFT_OUT=new PathInterpolator(.22f,.71f,.24f,1f);
    private static final long LENGTH=202L;
    private final MainActivity host;
    private final ViewGroup container;
    private View retired,heading,viewport;
    private ValueAnimator clock;
    private float sign,dx,dy;

    PageMotion(MainActivity host,ViewGroup container){this.host=host;this.container=container;}

    /** Prepare before swapping views. A rapid third tap discards the oldest
     * page immediately, retaining at most one transient drawing subtree. */
    boolean remove(View current,boolean requested){
        haltClock();finishRetired();heading=null;viewport=null;
        if(current==null||current.getParent()!=container)return false;
        boolean draw=requested&&MainActivity.animations()&&container.isAttachedToWindow()&&current.isLaidOut()&&current.getWidth()>0;
        if(draw){
            // Its dark paper masks the new page at t=0 instead of superimposing text.
            current.setBackgroundColor(MainActivity.BG);
            current.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            // The overlay reparents the already-laid-out view. Unlike a second
            // FrameLayout child it never enters hit-testing or focus order.
            container.getOverlay().add(current);retired=current;
        }else container.removeView(current);
        return draw;
    }
    void enter(View title,View scroll,int direction){
        heading=title;viewport=scroll;sign=(container.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL?-1:1)*(direction<0?-1:1);
        dx=host.dp(8);dy=host.dp(5);
        if(retired==null||!MainActivity.animations()){finish();return;}
        ValueAnimator next=ValueAnimator.ofFloat(0f,1f);clock=next;
        next.setDuration(LENGTH);next.setInterpolator(new LinearInterpolator());
        next.addUpdateListener(a->{if(clock!=a)return;apply((Float)a.getAnimatedValue());});
        next.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){if(clock==a)finish();}});
        apply(0);next.start();
    }
    private void apply(float f){
        if(heading==null||viewport==null)return;
        float title=SOFT_OUT.getInterpolation(Math.min(1f,f*1.22f));
        float page=SOFT_OUT.getInterpolation(f);
        heading.setAlpha(.46f+.54f*title);heading.setTranslationX(sign*dx*(1f-title));
        // Transform the finite viewport, not a possibly hundreds-of-rows-tall list.
        viewport.setAlpha(.38f+.62f*page);viewport.setTranslationX(sign*dx*.72f*(1f-page));viewport.setTranslationY(dy*(1f-page));
        if(retired!=null){
            float leaving=Math.min(1f,f*1.52f),remain=1f-leaving;
            retired.setAlpha(remain*remain);retired.setTranslationX(-sign*dx*.31f*leaving);
            if(leaving>=1f)finishRetired();
        }
        // Only transitioning content invalidates the sampled optical underlay.
        host.updateGlass();
    }
    private void haltClock(){if(clock!=null){ValueAnimator a=clock;clock=null;a.removeAllUpdateListeners();a.removeAllListeners();if(a.isStarted())a.cancel();}}
    private void finishRetired(){if(retired!=null){View v=retired;retired=null;container.getOverlay().remove(v);}}
    void finish(){haltClock();finishRetired();if(heading!=null){heading.setAlpha(1f);heading.setTranslationX(0f);}if(viewport!=null){viewport.setAlpha(1f);viewport.setTranslationX(0f);viewport.setTranslationY(0f);}heading=null;viewport=null;host.updateGlass();}
}
