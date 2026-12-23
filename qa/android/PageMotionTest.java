package com.weeknotch.app;

import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.os.*;
import android.view.*;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.animation.Transformation;
import android.widget.*;
import java.io.*;
import java.lang.reflect.*;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.*;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowChoreographer;

/** Exercises real destination taps and dialog windows, including cancellation,
 * reduced motion, transparent hit routing and zero animation on routine data work. */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35},qualifiers="en-w390dp-h844dp-port-mdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PageMotionTest {
    private MainActivity a;private ActivityController<MainActivity> ctl;
    private float oldScale;private Method scale;private PageMotion motion;private boolean previousPause;private Duration previousDelay;
    static void idle(int ms){while(ms>0){int step=Math.min(ms,16);Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(step));ms-=step;}}
    static Object field(Object o,String name)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
    static int[] loc(View v){int[] p=new int[2];v.getLocationInWindow(p);return p;}
    @Before public void setup()throws Exception{
        scale=ValueAnimator.class.getDeclaredMethod("setDurationScale",float.class);scale.setAccessible(true);oldScale=ValueAnimator.getDurationScale();scale.invoke(null,1f);
        Context c=RuntimeEnvironment.getApplication();SubjectStore.applySample(c);ctl=Robolectric.buildActivity(MainActivity.class).setup().windowFocusChanged(true);a=ctl.get();
        View decor=a.getWindow().getDecorView();decor.measure(View.MeasureSpec.makeMeasureSpec(390,1073741824),View.MeasureSpec.makeMeasureSpec(844,1073741824));decor.layout(0,0,390,844);idle(110);motion=(PageMotion)field(a,"pageMotion");previousPause=ShadowChoreographer.isPaused();previousDelay=ShadowChoreographer.getFrameDelay();ShadowChoreographer.setPaused(true);ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
    }
    @After public void close()throws Exception{if(ctl!=null&&!a.isDestroyed())ctl.pause().stop().destroy();if(scale!=null)scale.invoke(null,oldScale);ShadowChoreographer.setPaused(previousPause);if(previousDelay!=null)ShadowChoreographer.setFrameDelay(previousDelay);}
    private void hit(View v){assertNotNull(v);int[] p=loc(v);float x=p[0]+v.getWidth()*.5f,y=p[1]+v.getHeight()*.5f;long now=SystemClock.uptimeMillis();for(int k:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){MotionEvent e=MotionEvent.obtain(now,SystemClock.uptimeMillis(),k,x,y,0);try{assertTrue("actual Android hit route",a.dispatchTouchEvent(e));}finally{e.recycle();}if(k==0)idle(9);}idle(3);}
    private static Bitmap photo(Window window){View v=window.getDecorView();Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);AtomicInteger r=new AtomicInteger(-1);PixelCopy.request(window,b,r::set,new Handler(Looper.getMainLooper()));idle(18);assertEquals(PixelCopy.SUCCESS,r.get());return b;}
    private static void store(Bitmap b,String name)throws Exception{String dir=System.getProperty("WN_QA_PNG_DIR");if(dir==null)return;File file=new File(dir,"page-motion-api"+Build.VERSION.SDK_INT+"/"+name+".png");file.getParentFile().mkdirs();try(FileOutputStream s=new FileOutputStream(file)){b.compress(Bitmap.CompressFormat.PNG,100,s);}}
    private void stable()throws Exception{idle(280);assertNull(field(motion,"clock"));assertNull(field(motion,"retired"));assertEquals(1f,a.header.getAlpha(),.001);assertEquals(1f,a.scroll.getAlpha(),.001);assertEquals(0f,a.header.getTranslationX(),.001);assertEquals(0f,a.scroll.getTranslationY(),.001);assertEquals(1,a.surface.getChildCount());assertSame(a.stack,a.surface.getChildAt(0));}
    private AlertDialog top(){List<Dialog>d=ShadowDialog.getShownDialogs();for(int i=d.size()-1;i>=0;i--)if(d.get(i).isShowing())return (AlertDialog)d.get(i);return null;}
    @Test public void actualPagesCarryOldInkBrieflyAndNeverDuplicateInputOrTickAnimation() throws Exception {
        final View previous=a.stack,nav=a.nav;View fiducial=new View(a);fiducial.setBackgroundColor(0xfff92d2d);a.header.addView(fiducial,a.f(12,12,Gravity.TOP|Gravity.START,200,12,0,0));idle(90);
        int[] mark=loc(fiducial);Bitmap before=photo(a.getWindow());int mx=mark[0]+6,my=mark[1]+6;assertTrue(Color.red(before.getPixel(mx,my))>230);
        hit(a.nav.getChildAt(1));assertEquals(1,a.tab);assertSame(previous,field(motion,"retired"));assertEquals(1,a.surface.getChildCount());assertNotSame(previous,a.surface.getChildAt(0));assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,previous.getImportantForAccessibility());
        assertTrue("destination heading and content start visible, not abruptly replaced or blacked out",a.header.getAlpha()>.2f&&a.header.getAlpha()<.91f&&a.scroll.getAlpha()>.15f&&a.scroll.getAlpha()<.9f);assertTrue(a.header.getTranslationX()>0&&a.scroll.getTranslationY()>0);
        float first=a.header.getAlpha();Bitmap during=null;StringBuilder trace=new StringBuilder();
        for(int frame=0;frame<6&&during==null;frame++){idle(16);a.surface.invalidate();Bitmap reading=photo(a.getWindow());int r=Color.red(reading.getPixel(mx,my));trace.append(r).append(' ');if(r>22&&r<233)during=reading;else reading.recycle();}
        assertNotNull("no intermediate pixel in the real outgoing mark: "+trace,during);assertTrue(a.header.getAlpha()>first);
        System.out.println("API"+Build.VERSION.SDK_INT+" fading outgoing true surface pixel R: "+trace);store(during,"tab-mid");stable();Bitmap after=photo(a.getWindow());assertTrue(Color.red(after.getPixel(mx,my))<35);assertNull(previous.getParent());assertSame(nav,a.nav);
        // Tap an actionable control on a new page without waiting for its entrance.
        hit(a.nav.getChildAt(2));idle(44);View currentAdd=a.root.findViewWithTag("subject-add");hit(currentAdd);idle(30);assertTrue("the outgoing Week stack cannot intercept the Subjects plus",a.shelf.isShowing());assertNull(a.planner);a.shelf.dismiss();
        View orphan=a.stack;hit(a.nav.getChildAt(3));idle(17);hit(a.nav.getChildAt(0));idle(17);hit(a.nav.getChildAt(1));assertEquals(1,a.tab);assertEquals(1,a.surface.getChildCount());assertNull("rapid scrubbing retained more than the most recent page",orphan.getParent());stable();
        View week=a.stack;a.refresh();a.tick.run();a.scroll.scrollTo(0,30);idle(100);assertSame(week,a.stack);assertNull("ordinary update or scroll replayed a page entrance",field(motion,"clock"));hit(a.nav.getChildAt(1));assertNull("retapping the selected tab cannot replay a transition",field(motion,"clock"));
        hit(a.nav.getChildAt(3));stable();a.openAppearance();assertNotNull(field(motion,"clock"));assertTrue(a.header.getTranslationX()>0);idle(23);a.leaveAppearance();assertTrue("back comes from the opposite direction",a.header.getTranslationX()<0);stable();
        hit(a.nav.getChildAt(0));assertNotNull(field(motion,"clock"));ctl.pause();assertNull("pause releases disappearing children and callbacks",field(motion,"retired"));assertNull(field(motion,"clock"));ctl.resume();stable();
        System.out.println("API"+Build.VERSION.SDK_INT+" real page touch/optics, 202ms direction, incomplete refresh/scrub cleanup and no timer/scroll replay");
    }
    @Test public void actualDialogEntryHasIntermediatePoseAndDismissesSynchronously() throws Exception {
        hit(a.nav.getChildAt(2));stable();hit(a.root.findViewWithTag("subject-add"));AlertDialog editor=top();assertNotNull(editor);View panel=editor.getWindow().getDecorView().findViewWithTag("wk_dialog_panel");assertNotNull(panel);
        assertTrue(panel.getAlpha()>=.44&&panel.getAlpha()<.94);assertTrue(panel.getScaleX()<1&&panel.getTranslationY()>0);assertEquals(R.style.WeekModalMotion,editor.getWindow().getAttributes().windowAnimations);idle(40);Bitmap mid=photo(editor.getWindow());store(mid,"dialog-mid");idle(220);assertEquals(1f,panel.getAlpha(),.001);assertEquals(0f,panel.getTranslationY(),.001);assertEquals(1f,panel.getScaleX(),.001);
        Animation exit=AnimationUtils.loadAnimation(a,R.anim.wn_modal_exit);exit.initialize(320,400,390,844);exit.setStartTime(1000);Transformation t=new Transformation();exit.getTransformation(1000,t);float begin=t.getAlpha();t.clear();exit.getTransformation(1064,t);float inter=t.getAlpha();float[] m=new float[9];t.getMatrix().getValues(m);assertTrue("native exit has real intermediate opacity and smaller scale",begin>.99&&inter>0&&inter<.99&&m[Matrix.MSCALE_X]<1f&&m[Matrix.MSCALE_X]>.98f);t.clear();exit.getTransformation(1130,t);assertTrue(t.getAlpha()<.01);t.getMatrix().getValues(m);assertTrue("actual XML includes the downward window drift on 12L and 15",m[Matrix.MTRANS_Y]>4.3f);assertEquals(128,exit.computeDurationHint());
        assertTrue(editor.getButton(-2).performClick());assertFalse("dismissal is logical immediately; no timer blocks the next tap",editor.isShowing());assertNull(top());assertNotNull(a.root.findViewWithTag("subject-add"));hit(a.root.findViewWithTag("subject-add"));assertTrue("can reopen without waiting for a ghost layer",a.shelf.isShowing());a.shelf.dismiss();assertNull(top());
        System.out.println("API"+Build.VERSION.SDK_INT+" actual WeekDialog entrance, native exit resources, immediate actions and window cleanup");
    }
    @Test public void reducedMotionSkipsEveryPageAndModalAnimationButNotActions() throws Exception {
        scale.invoke(null,0f);assertFalse(MainActivity.animations());hit(a.nav.getChildAt(2));assertEquals(2,a.tab);assertNull(field(motion,"clock"));assertNull(field(motion,"retired"));assertEquals(1,a.header.getAlpha(),0);assertEquals(1,a.scroll.getAlpha(),0);assertEquals(0,a.scroll.getTranslationY(),0);idle(30);hit(a.root.findViewWithTag("subject-add"));AlertDialog d=top();assertNotNull(d);View panel=d.getWindow().getDecorView().findViewWithTag("wk_dialog_panel");assertEquals(0,d.getWindow().getAttributes().windowAnimations);assertEquals(1,panel.getAlpha(),0);assertEquals(1,panel.getScaleX(),0);assertEquals(0,panel.getTranslationY(),0);assertTrue(d.getButton(-2).performClick());assertNull(top());assertEquals(2,a.tab);
    }
}
