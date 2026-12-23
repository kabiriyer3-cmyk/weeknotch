package com.weeknotch.app;

import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowChoreographer;
import static org.junit.Assert.*;

/** Genuine single-silhouette option menu; the alpha plane comes from its real Android Window. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={32,35})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ConnectedQuickAddTest {
    SubjectShelfVisualTest stage; SubjectPlannerFlowTest g; float den; Rect area,anchor,nav,panel;Bitmap baseline;
    @After public void cleanup(){if(stage!=null)stage.close();}
    static Rect screen(View v){return ContextSelectorVisualTest.screen(v);}
    static Rect inside(View v){return ContextSelectorVisualTest.in(v);}
    static void idle(int ms){SubjectPlannerFlowTest.idle(ms);}
    static Bitmap raw(Window window){return ContextSelectorVisualTest.actual(window);}
    static class Mask {
        int count,largest,components,ink,clipInk;
        Rect bounds=new Rect(); boolean anchor,navPaint;
    }
    Mask measure(Bitmap image){
        int w=area.width(),h=area.height(); int[] colors=new int[w*h];
        image.getPixels(colors,0,w,area.left,area.top,w,h);
        boolean[] found=new boolean[colors.length]; int[] queue=new int[colors.length];
        Mask m=new Mask();int l=w,t=h,r=-1,b=-1;
        for(int p=0;p<colors.length;p++){
            int c=colors[p],x=p%w,y=p/w;
            if(Color.alpha(c)<205)continue;
            m.count++;l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);
            if(panel!=null&&panel.contains(x+area.left,y+area.top)){
                if(Color.red(c)>150&&Color.green(c)>150&&Color.blue(c)>150)m.ink++;
                // If a glyph is visibly cut by the evolving Path, bright ink touches
                // the body boundary; an intact fading row never emits pixels there.
                if(Color.red(c)>46&&Color.green(c)>46&&Color.blue(c)>46){
                    int q=Math.max(1,Math.round(1.0f*den));
                    if(x>=q&&x<w-q&&(Color.alpha(colors[p-q])<175||Color.alpha(colors[p+q])<175))m.clipInk++;
                }
            }
            // The navigation rail must never be repainted by the merged Add background.
            if(nav!=null&&nav.contains(x+area.left,y+area.top)&&Color.red(baseline.getPixel(x+area.left,y+area.top))>=25)m.navPaint=true;
            if(found[p])continue;
            int n=0,q=0;queue[n++]=p;found[p]=true;
            while(q<n){
              int i=queue[q++],ix=i%w,iy=i/w;
              for(int dir=0;dir<4;dir++){
                int j=dir==0?(ix>0?i-1:-1):dir==1?(ix<w-1?i+1:-1):dir==2?(iy>0?i-w:-1):(iy<h-1?i+w:-1);
                if(j>=0&&!found[j]&&Color.alpha(colors[j])>=205){found[j]=true;queue[n++]=j;}
              }
            }
            if(n>Math.max(4,den*den*3))m.components++;
            m.largest=Math.max(n,m.largest);
        }
        if(r>=0)m.bounds.set(area.left+l,area.top+t,area.left+r+1,area.top+b+1);
        m.anchor=Color.alpha(image.getPixel(anchor.centerX(),anchor.centerY()))>=205;
        return m;
    }
    void capture(String name,Bitmap overlay)throws Exception{
        String path=System.getProperty("WN_QA_PNG_DIR");if(path==null)return;
        File out=new File(path,"connected-api"+Build.VERSION.SDK_INT+"-"+stage.w);out.mkdirs();
        // The same actual pre-open Activity readback stays fixed behind a transparent menu.
        Bitmap bg=baseline.copy(Bitmap.Config.ARGB_8888,true);new Canvas(bg).drawBitmap(overlay,0,0,null);
        Bitmap crop=Bitmap.createBitmap(bg,area.left,area.top,area.width(),area.height());ContextSelectorVisualTest.put(new File(out,name+".png"),crop);if(crop!=bg)crop.recycle();
        bg.recycle();
    }
    void note(String label,Mask m){System.out.printf(Locale.ROOT,"API%d %dpx %s area %.1fdp², component %d (%.3f coverage), visual bounds %s, ink %.1fdp², nav=%b, anchor=%b%n",Build.VERSION.SDK_INT,stage.w,label,m.count/(den*den),m.components,m.count==0?0:m.largest/(double)m.count,m.bounds,m.ink/(den*den),m.navPaint,m.anchor);}
    void assertOne(String phase,Mask m){
        assertTrue(phase+": one continuous opaque connected body, not two stacked rectangles or isolated label ink",m.count>150*den*den&&m.components==1&&m.largest/(double)m.count>.995);
        assertFalse(phase+": organic stem may not cover actual four-tab nav",m.navPaint);
        assertTrue(phase+": visible label ink should not touch the clipped silhouette boundary, count="+m.clipInk,m.clipInk<=Math.max(1,Math.round(1.2f*den*den)));
        assertTrue(phase+": opaque fill covers original Add centre",m.anchor);
    }
    void position(){
        View add=g.a.add.front.getChildAt(0);anchor=screen(add);nav=screen(g.a.nav);
        area=new Rect(0,Math.max(0,anchor.top-Math.round(194*den)),stage.w,Math.min(stage.h,anchor.bottom+Math.round(9*den)));
    }
    void openTouch(){
        View add=g.a.add.front.getChildAt(0);int[] p=SubjectPlannerFlowTest.loc(add);float x=p[0]+add.getWidth()*.5f,y=p[1]+add.getHeight()*.5f;
        g.point(MotionEvent.ACTION_DOWN,x,y);idle(18);
        long now=SystemClock.uptimeMillis();g.point(MotionEvent.ACTION_UP,x,y);
        if(g.top()!=null){Dialog z=g.top();System.out.println("show time consumed "+(SystemClock.uptimeMillis()-now)+"ms; phase="+org.robolectric.util.ReflectionHelpers.getField(z,"phase")+", duration="+org.robolectric.util.ReflectionHelpers.getField(z,"duration")+", began="+org.robolectric.util.ReflectionHelpers.getField(z,"began")+", uptime="+SystemClock.uptimeMillis()+", enabled="+MainActivity.animations()+", scale="+ValueAnimator.getDurationScale());}
    }
    void dismissTouch(){
        Window window=g.window();View root=window.getDecorView();Rect r=screen(root);
        float x=anchor.centerX()-r.left,y=anchor.centerY()-r.top;
        g.point(MotionEvent.ACTION_DOWN,x,y);idle(16);g.point(MotionEvent.ACTION_UP,x,y);
    }
    void exercise(int width,int height,boolean ru,boolean rtl,boolean reduced)throws Exception{
        stage=new SubjectShelfVisualTest();stage.prepare(width,height,ru,true);g=stage.g;den=stage.d;g.go(2);stage.rest();
        if(rtl){View decor=g.a.getWindow().getDecorView();decor.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);g.a.root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);decor.requestLayout();idle(110);}
        position();Bitmap resting=raw(g.a.getWindow());baseline=resting;String old=ScheduleStore.exportJson(g.rows());int templates=SubjectStore.load(g.a).size();
        java.lang.reflect.Method setScale=ValueAnimator.class.getDeclaredMethod("setDurationScale",float.class);setScale.setAccessible(true);float durationScale=ValueAnimator.getDurationScale();boolean choreoWasPaused=ShadowChoreographer.isPaused();java.time.Duration frameDelay=ShadowChoreographer.getFrameDelay();
        try{
            setScale.invoke(null,reduced?0f:1f);assertEquals(!reduced,MainActivity.animations());ShadowChoreographer.setPaused(true);ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
            openTouch();idle(16);Dialog popup=g.top();assertNotNull("real Add input opens one modal anchored menu",popup);assertSame(g.a.quickDialog,popup);Window win=popup.getWindow();assertNotNull(g.decor().findViewWithTag("wk_quick_toggle"));
            for(int firstFrame=0;firstFrame<5&&g.tag("wk_quick_toggle").getWidth()==0;firstFrame++)idle(16);
            panel=screen(g.tag("wk_selector_panel"));Rect tg=screen(g.tag("wk_quick_toggle"));assertEquals("Add target centre stable",anchor.centerX(),tg.centerX(),1.1);assertEquals(anchor.centerY(),tg.centerY(),1.1);
            // Do not call generic tap() here: its 110 ms idle intentionally waits out much of opening.
            List<Mask> open=new ArrayList<>();
            for(int i=0;i<9;i++){
                if(i>0)idle(i==8?100:12);
                float before=org.robolectric.util.ReflectionHelpers.getField(popup,"phase");long tick=SystemClock.uptimeMillis();Bitmap frame=raw(win); float phaseAfter=org.robolectric.util.ReflectionHelpers.getField(popup,"phase");System.out.println("phase diagnostics reduced="+reduced+" "+before+" -> "+phaseAfter+" duration="+(SystemClock.uptimeMillis()-tick)); Mask mask=measure(frame);open.add(mask);note("opening-"+i,mask);
                if(!reduced)capture(String.format(Locale.ROOT,"01-open-%02d",i),frame);
                if(mask.count>150*den*den)assertOne("opening "+i,mask);frame.recycle();
            }
            idle(280);Bitmap steady=raw(win);Mask full=measure(steady);note("steady",full);assertOne("fully open",full);capture(reduced?"reduced-steady":"02-steady",steady);
            assertTrue("menu expands well above the original button",anchor.top-full.bounds.top>=82*den);
            assertTrue("solid background broadens to its content",full.bounds.width()>anchor.width()*2.5);
            assertTrue("opaque button region stays connected, not floating above it",full.bounds.bottom>=anchor.bottom-1.6*den&&full.bounds.bottom<=anchor.bottom+2*den);
            assertTrue("continuous outer side aligned to original plus, not a separately centered menu",Math.abs(full.bounds.right-anchor.right)<=12*den);
            assertTrue("wide top body extends far to the left of the original Add button",anchor.left-full.bounds.left>=anchor.width()*1.25);

            assertTrue("expanded shape remains inside physical viewport",full.bounds.left>=4*den&&full.bounds.right<=stage.w-3*den&&full.bounds.top>=0);
            assertTrue("both action labels actually visible in rendered frame",full.ink>=20*den*den);
            // The broad menu narrows organically toward the small toggle, rather than a
            // large rectangle stretching all the way to the bottom. Read horizontal
            // solid-row chords from the rendered alpha plane, not the View rectangles.
            int broad=0,base=0;for(int x=area.left;x<area.right;x++){
                if(Color.alpha(steady.getPixel(x,panel.centerY()))>=205)broad++;
                if(Color.alpha(steady.getPixel(x,anchor.centerY()))>=205)base++;
            }
            assertTrue("wide list flowing into small independently anchored stem: "+broad+"/"+base,broad>=base*2.35&&base>=anchor.width()*.86&&base<=anchor.width()*1.20);
            int gapCount=0,brightSeams=0;int seamX=anchor.centerX()-Math.round(9*den);
            for(int y=Math.min(panel.bottom,anchor.top)-Math.round(3*den);y<=Math.max(panel.bottom,anchor.top)+Math.round(3*den);y++){
                int c=steady.getPixel(seamX,y);if(Color.alpha(c)<205)gapCount++;
                if(Color.red(c)>58||Color.green(c)>58||Color.blue(c)>58)brightSeams++;
            }
            assertTrue("one opaque stem through old gap, no transparent seam: "+gapCount,gapCount<=1);
            assertTrue("transition between panel and button has no second rim or contrasting seam",brightSeams<=1);
            if(reduced){
                assertEquals("reduced motion is instantly full (no intermediate growth)",full.count,open.get(0).count,10*den*den);
            }else{
                assertTrue("initial frame visibly smaller than opened menu",open.get(0).count<full.count*.85);
                assertTrue("several actual growth frames, not a delayed jump",open.get(1).count>open.get(0).count*1.07||open.get(2).count>open.get(0).count*1.15);
                assertTrue("label fades in with opening",open.get(0).ink<full.ink*.82);
            }
            for(int i=0;i<2;i++){
                View row=g.tag("wk_dialog_item_"+i);AccessibilityNodeInfo n=row.createAccessibilityNodeInfo();
                assertTrue("actionable accessible row of at least 48dp",row.isShown()&&row.getHeight()>=47.5f*den&&n.isEnabled()&&n.isClickable()&&n.getContentDescription()!=null);
                Rect r=screen(row);assertTrue(panel.contains(r));
                int outside=0;for(int y=r.top+Math.round(5*den);y<r.bottom-5*den;y+=Math.max(1,(int)den))for(int x=r.left+Math.round(8*den);x<r.right-8*den;x+=Math.max(1,(int)den))if(Color.alpha(steady.getPixel(x,y))<205)outside++;
                assertTrue("row content must not be clipped outside the broad body",outside<5);
            }
            steady.recycle();
            dismissTouch();
            if(!reduced){
                List<Mask> close=new ArrayList<>();for(int i=0;i<7;i++){if(!popup.isShowing())break;Bitmap frame=raw(win);Mask shrink=measure(frame);close.add(shrink);note("closing-"+i,shrink);if(shrink.count>150*den*den)assertOne("closing "+i,shrink);capture(String.format(Locale.ROOT,"03-close-%02d",i),frame);frame.recycle();idle(18);}
                boolean retract=false;for(Mask m:close)if(m.count>0&&m.count<full.count*.86)retract=true;
                assertTrue("a real retraction frame, not an instant disappearance",retract);
            }
            idle(400);assertFalse("tapping toggle closes modal menu",popup.isShowing());assertNull(g.top());assertEquals("does not navigate on close",2,g.a.tab);
            Bitmap after=raw(g.a.getWindow());int diff=0;
            for(int y=nav.top;y<nav.bottom;y++)for(int x=nav.left;x<nav.right;x++)if(SubjectShelfVisualTest.distance(resting.getPixel(x,y),after.getPixel(x,y))>7)diff++;
            assertTrue("main nav returns to same appearance; no permanent shape change",diff<=Math.round(nav.width()*nav.height()*.018f));resting.recycle();after.recycle();
            // The manually driven Choreographer is only necessary for sampling animation
            // frames. Restore the normal host window lifecycle for successive modal choices.
            ShadowChoreographer.setPaused(choreoWasPaused);ShadowChoreographer.setFrameDelay(frameDelay);
            openTouch();idle(390);View current=g.tag("wk_dialog_item_0");g.tap(current);idle(290);assertNotNull("Plan week opens after close",g.tag("planner-root"));g.tap(g.tag("planner-done"));idle(90);assertNull(g.top());
            openTouch();idle(400);g.tap(g.tag("wk_dialog_item_1"));idle(290);assertTrue("add subject opens form after close",g.top() instanceof AlertDialog);g.negative();assertNull(g.top());
            openTouch();idle(410);ContextSelectorVisualTest.back(g,KeyEvent.KEYCODE_BACK);idle(280);assertNull(g.top());assertEquals(old,ScheduleStore.exportJson(g.rows()));assertEquals(templates,SubjectStore.load(g.a).size());
        } finally {ShadowChoreographer.setPaused(choreoWasPaused);ShadowChoreographer.setFrameDelay(frameDelay);setScale.invoke(null,durationScale);}
    }
    @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void native390()throws Exception{exercise(390,844,false,false,false);}
    @Test @Config(qualifiers="ru-w432dp-h920dp-port-400dpi") public void native1080()throws Exception{exercise(432,920,true,false,false);}
    @Test @Config(qualifiers="ar-ldrtl-w320dp-h600dp-port-mdpi") public void narrowRTL()throws Exception{exercise(320,600,false,true,false);}
    @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void reducedMotion()throws Exception{exercise(390,844,false,false,true);}
}
