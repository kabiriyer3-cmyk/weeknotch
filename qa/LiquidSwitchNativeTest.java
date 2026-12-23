package com.weeknotch.app;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import java.time.Duration;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

/** Real Activity / Android 15 Canvas + MotionEvent regression. Host-only Robolectric,
 * not shipped in the APK. Both ON and OFF must be SOLID at rest, not just
 * easy to distinguish on a single dark color. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=35,qualifiers="en-w390dp-h844dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LiquidSwitchNativeTest {
    private static void idle(int ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));}
    private static int ex(int n){return View.MeasureSpec.makeMeasureSpec(n,View.MeasureSpec.EXACTLY);}
    private static void layout(MainActivity a) {
        View decor=a.getWindow().getDecorView();decor.measure(ex(390),ex(844));decor.layout(0,0,390,844);idle(64);
    }
    private static Bitmap draw(View v) {
        Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));return b;
    }
    private static RectF rect(Object sw,String name) throws Exception{
        Field f=LiquidSwitch.class.getDeclaredField(name);f.setAccessible(true);return new RectF((RectF)f.get(sw));
    }
    private static void touch(View v,int action,long start,float x,float y) {
        MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,x,y,0);
        try{assertTrue("gesture was rejected",v.dispatchTouchEvent(e));}finally{e.recycle();}
    }
    private static void white(Bitmap b,RectF thumb){
        int n=0;
        for(int y=(int)(thumb.centerY()-thumb.height()*.21f);y<=thumb.centerY()+thumb.height()*.21f;y++)
            for(int x=(int)(thumb.centerX()-thumb.width()*.26f);x<=thumb.centerX()+thumb.width()*.26f;x++) {
                assertEquals("track leaks through idle / released thumb at "+x+","+y,Color.WHITE,b.getPixel(x,y));n++;
            }
        assertTrue("test actually covers the visible interior",n>90);
    }
    private static int rgbBlue(Bitmap b,RectF r) {
        int n=0,sum=0;
        for(int y=(int)r.centerY()-3;y<r.centerY()+4;y++)for(int x=(int)r.centerX()-5;x<r.centerX()+6;x++){
            int q=b.getPixel(x,y);sum+=Color.blue(q)-Color.red(q);n++;
        }
        return sum/n;
    }
    private static boolean blueRail(Bitmap b){int count=0;for(int y=0;y<b.getHeight();y++)for(int x=0;x<b.getWidth();x++){
        int q=b.getPixel(x,y);if(Color.alpha(q)>245&&Color.blue(q)-Color.red(q)>80)count++;
    }return count>100;}
    private static Bitmap windowSwitch(MainActivity a,View v) {
        View decor=a.getWindow().getDecorView();
        Bitmap b=Bitmap.createBitmap(decor.getWidth(),decor.getHeight(),Bitmap.Config.ARGB_8888);AtomicInteger result=new AtomicInteger(-1);
        PixelCopy.request(a.getWindow(),b,result::set,new Handler(Looper.getMainLooper()));idle(66);
        assertEquals(PixelCopy.SUCCESS,result.get());int[] xy=new int[2];v.getLocationInWindow(xy);
        return Bitmap.createBitmap(b,xy[0],xy[1],v.getWidth(),v.getHeight());
    }
    @Test public void actualSettingsSwitch_materialAndGesture() throws Exception {
        ActivityController<MainActivity> ctl=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=ctl.get();a.go(3);layout(a);
        LiquidSwitch sw=a.formatSwitch;assertNotNull(sw);assertTrue(sw.getWidth()>=48&&sw.getHeight()>=48);
        // Use the real setting row. Explicitly initialize both persisted and visual state.
        ScheduleStore.set24Hour(a,false);sw.sync(false,false);
        Bitmap idleOff=draw(sw);RectF off=rect(sw,"thumb");white(idleOff,off);
        assertTrue("normally horizontal oval ("+off+")",off.width()/off.height()>1.33f);
        float y=off.centerY();long s=SystemClock.uptimeMillis();
        touch(sw,MotionEvent.ACTION_DOWN,s,off.centerX(),y);idle(45);
        white(draw(sw),rect(sw,"thumb")); // no glass flash on a short ordinary tap
        touch(sw,MotionEvent.ACTION_UP,s,off.centerX(),y);Bitmap justUp=draw(sw);
        assertTrue(sw.isChecked()&&ScheduleStore.is24Hour(a));
        white(justUp,rect(sw,"thumb"));assertTrue("enabled track remains blue",blueRail(justUp));
        sw.sync(true,false);Bitmap idleOn=draw(sw);RectF on=rect(sw,"thumb");white(idleOn,on);white(windowSwitch(a,sw),on);
        long press=SystemClock.uptimeMillis();touch(sw,MotionEvent.ACTION_DOWN,press,on.centerX(),y);idle(265);
        Bitmap held=draw(sw);RectF ctlRect=rect(sw,"thumb");
        int blue=rgbBlue(held,ctlRect);assertTrue("held lens transmits blue rail, not white: "+blue,blue>65);
        int hwBlue=rgbBlue(windowSwitch(a,sw),ctlRect);assertTrue("HWUI held glass transmits source: "+hwBlue,hwBlue>60);
        touch(sw,MotionEvent.ACTION_CANCEL,press,on.centerX(),y);
        white(draw(sw),rect(sw,"thumb"));assertTrue(sw.isChecked()&&ScheduleStore.is24Hour(a));
        // Axis-driven pre-slop motion, visible extension under fast drag, and no
        // change to persisted value before release.
        sw.sync(true,false);draw(sw);on=rect(sw,"thumb");s=SystemClock.uptimeMillis();
        touch(sw,MotionEvent.ACTION_DOWN,s,on.centerX(),y);idle(12);
        touch(sw,MotionEvent.ACTION_MOVE,s,on.centerX()-5.5f,y);draw(sw);
        RectF early=rect(sw,"thumb");assertTrue("pixel-space, not thresholded toggle",early.centerX()<on.centerX()-2f);
        idle(25);touch(sw,MotionEvent.ACTION_MOVE,s,off.centerX(),y);draw(sw);RectF mid=rect(sw,"thumb");
        assertTrue("extends with directional velocity",mid.width()/mid.height()>on.width()/on.height()+.09f);
        assertTrue(sw.isChecked()&&ScheduleStore.is24Hour(a));
        touch(sw,MotionEvent.ACTION_UP,s,off.centerX(),y);white(draw(sw),rect(sw,"thumb"));
        assertFalse(sw.isChecked());assertFalse(ScheduleStore.is24Hour(a));
        assertTrue(sw.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,null));white(draw(sw),rect(sw,"thumb"));assertTrue(sw.isChecked());
        System.out.printf("Native OFF/ON/tap/release/cancel/accessibility: entire inner knob #ffffffff. Idle %.2f:1, drag %.2f:1, touch-held blue transmission native=%d HWUI=%d (B-R).%n",
                off.width()/off.height(),mid.width()/mid.height(),blue,hwBlue);
        ctl.pause().stop().destroy();
    }
    @Test public void rejectedChangeNeverKeepsGlass(){
        ActivityController<MainActivity> ctl=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=ctl.get();
        LiquidSwitch sw=new LiquidSwitch(a,"Denied",false,value->false);a.root.addView(sw,new FrameLayout.LayoutParams(68,48));layout(a);
        try {
            draw(sw);RectF t=rect(sw,"thumb");long start=SystemClock.uptimeMillis();float x=t.centerX(),y=t.centerY();
            touch(sw,MotionEvent.ACTION_DOWN,start,x,y);idle(260);draw(sw);
            touch(sw,MotionEvent.ACTION_UP,start,x,y);white(draw(sw),rect(sw,"thumb"));assertFalse(sw.isChecked());
        }catch(Exception e){throw new AssertionError(e);}
        ctl.pause().stop().destroy();
    }
}
