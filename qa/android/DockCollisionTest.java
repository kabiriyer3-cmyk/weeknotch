package com.weeknotch.app;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import static org.junit.Assert.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

/** Framewise contour/axis from the actual window; does not read the animation's state.
 * MotionEvents have explicit intervals just like batched real pointer samples. The render
 * clock itself is unmodified. Native PixelCopy images (and timings) may be saved separately. */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35}) @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DockCollisionTest {
 DockGeometryTest q; MainActivity a; float d,y; long event,down;
 Bitmap bare;View back;RenderNode tick;String folder;
 @After public void close(){if(tick!=null)tick.discardDisplayList();if(q!=null)q.cleanup();}
 final class Sample{
   Bitmap im;double w,h,x,y,slant,degrees,tipL,tipR,ms,shoulders;
   Sample(Bitmap photo,Bitmap bg,double time){
    im=photo;ms=time;int mw=photo.getWidth(),mh=photo.getHeight(),end=DockGeometryTest.loc(a.add)[0]-1;int[] p=new int[mw*mh],b=new int[p.length];photo.getPixels(p,0,mw,0,0,mw,mh);bg.getPixels(b,0,mw,0,0,mw,mh);
    int left=mw,right=-1,top=mh,bottom=-1,n=0;double sx=0,sy=0,sxx=0,syy=0,sxy=0;
    for(int row=0;row<mh;row++)for(int col=0;col<end;col++){int pos=row*mw+col;
     if(DockGeometryTest.maxdist(p[pos],b[pos])<13)continue;
     left=Math.min(left,col);right=Math.max(right,col);top=Math.min(top,row);bottom=Math.max(bottom,row);n++;sx+=col;sy+=row;sxx+=col*col;syy+=row*row;sxy+=col*row;
    }assertTrue("visible capsule and not just traced animation state",n>400*d*d);w=(right-left+1)/d;h=(bottom-top+1)/d;x=(left+right+1)*.5/d;y=(top+bottom+1)*.5/d;tipL=left/d;tipR=(right+1)/d;
    int[] chords=new int[2];for(int j=0;j<2;j++){int centre=Math.round(left+(right-left)*(j==0?.28f:.72f));int half=Math.max(1,Math.round(d)),sum=0;for(int col=centre-half;col<=centre+half;col++)for(int row=top;row<=bottom;row++)if(DockGeometryTest.maxdist(p[row*mw+col],b[row*mw+col])>=13)sum++;chords[j]=sum;}shoulders=(chords[1]-chords[0])/((2*Math.max(1,Math.round(d))+1)*d);
    double mx=sx/n,my=sy/n;double vx=sxx/n-mx*mx,vy=syy/n-my*my,cross=sxy/n-mx*my;degrees=Math.toDegrees(.5*Math.atan2(2*cross,vx-vy));slant=2*cross/Math.max(1,vx)*w*.36;
   }
 }
 float sx(float slot){return q.xc(0)+(q.xc(3)-q.xc(0))*slot/3f;}
 void send(int action,float x,int dt){if(action==MotionEvent.ACTION_DOWN){event=SystemClock.uptimeMillis();down=event;}else event+=Math.max(1,dt);
   MotionEvent e=MotionEvent.obtain(down,event,action,x,y,0);try{boolean result=a.getWindow().getCallback().dispatchTouchEvent(e);if(action==0||action==2)assertTrue("dispatched through the actual activity window",result);}finally{e.recycle();}
 }
 void one(int interval)throws Exception{Thread.sleep(Math.max(1,interval));DockGeometryTest.idle(interval);int w=a.nav.getWidth(),h=a.nav.getHeight();if(tick==null){tick=new RenderNode("Native frame pulse");tick.setPosition(0,0,w,h);}RecordingCanvas c=tick.beginRecording(w,h);a.nav.draw(c);tick.endRecording();}
 void settle()throws Exception{q.frames(40);}
 Sample capture(long origin)throws Exception{return new Sample(q.snap(null),bare,(System.nanoTime()-origin)*1.e-6);}
 void init(int width,int height)throws Exception{q=new DockGeometryTest();q.launch(width,height);a=q.a;d=q.den;y=DockGeometryTest.loc(a.nav)[1]+a.nav.getHeight()*.5f;
   a.changeAppearance(AppearancePrefs.preset(AppearancePrefs.Style.SOLID),false);back=new View(a);back.setBackgroundColor(DockGeometryTest.C);
   a.root.addView(back,a.root.indexOfChild(a.dock),new FrameLayout.LayoutParams(-1,Math.round(115*d),Gravity.BOTTOM));for(int i=0;i<4;i++)a.nav.getChildAt(i).setAlpha(0f);a.updateGlass();q.choose(1);q.frames(5);bare=q.shellOnly();
   folder="collision-api"+Build.VERSION.SDK_INT+"-"+q.wp;
 }
 String base(){return System.getProperty("WN_QA_PNG_DIR");}
 void store(String prefix,List<Sample> samples)throws Exception{String t=base();if(t==null)return;File dst=new File(t,folder+"/"+prefix);dst.mkdirs();
   try(PrintWriter csv=new PrintWriter(new File(dst,"silhouette.csv"),"UTF-8")){csv.println("frame,elapsed_ms,width_dp,height_dp,center_x_dp,center_y_dp,principal_angle_deg,tip_left_dp,tip_right_dp,R_minus_L_shoulder_height_dp");
    for(int i=0;i<samples.size();i++){Sample s=samples.get(i);csv.printf(Locale.ROOT,"%d,%.2f,%.2f,%.2f,%.2f,%.2f,%.3f,%.2f,%.2f,%.2f%n",i,s.ms,s.w,s.h,s.x,s.y,s.degrees,s.tipL,s.tipR,s.shoulders);try(FileOutputStream file=new FileOutputStream(new File(dst,String.format(Locale.ROOT,"%03d.png",i)))){s.im.compress(Bitmap.CompressFormat.PNG,100,file);}}
   }
 }
 void fixedPlus(Bitmap im){int x0=DockGeometryTest.loc(a.add)[0],affected=0;for(int yy=0;yy<im.getHeight();yy++)for(int x=x0;x<im.getWidth();x++)if(DockGeometryTest.maxdist(im.getPixel(x,yy),bare.getPixel(x,yy))>2)affected++;assertTrue("separate Add stays pixel-identical and never overlaps the moving capsule: "+affected,affected<3);}
 void fixedShell()throws Exception{Bitmap now=q.shellOnly();int n=0;for(int yy=0;yy<now.getHeight();yy++)for(int xx=0;xx<now.getWidth();xx++)if(DockGeometryTest.maxdist(now.getPixel(xx,yy),bare.getPixel(xx,yy))>2)n++;assertTrue("bare outer rail and Add never deform: "+n,n<3);}
 Sample snapQuiet()throws Exception{settle();return capture(System.nanoTime());}
 void selected(int t)throws Exception{q.choose(t);assertEquals(t,a.tab);}
 void all(int width,int height)throws Exception{init(width,height);long ref=System.nanoTime();Sample rest=capture(ref);
   send(0,sx(1),0);Sample held=snapQuiet();double railH=a.nav.getHeight()/d;System.out.printf(Locale.ROOT,"API%d [%d] resting %.2fx%.2f, held %.2fx%.2f, rail=%.1fdp%n",Build.VERSION.SDK_INT,q.wp,rest.w,rest.h,held.w,held.h,railH);
   assertTrue("same historical resting breathing room",rest.h/railH>.81&&rest.h/railH<.89);assertTrue("steady press uniformly expands the compact shape",held.h/railH>1.085&&held.h/railH<1.17&&Math.abs(held.w/rest.w-held.h/rest.h)<.055);
   assertEquals("old full-size width at both densities",width==390?85.95:96.41,held.w,1.5);
   send(3,sx(1),15);snapQuiet();int[] starts={1,2},dirs={1,-1};
   for(int k=0;k<2;k++){
    int src=starts[k],sign=dirs[k],tip=sign>0?3:0;selected(src);send(0,sx(src),0);snapQuiet();
    // Fast, continuous pointer samples travel THROUGH the middle. They must not be mistaken for an impact.
    List<Sample> travel=new ArrayList<>();float[] f={.32f,.66f,1.01f,1.32f,1.54f,1.76f,1.88f,1.94f};long begin=System.nanoTime();
    for(float z:f){send(2,sx(src+sign*z),14);one(11);travel.add(capture(begin));}
    double pre=Double.POSITIVE_INFINITY,maxAngle=0;for(Sample s:travel){pre=Math.min(pre,s.w);maxAngle=Math.max(maxAngle,Math.abs(s.degrees));}
    store(sign>0?"approach-right":"approach-left",travel);
    // Event from inside the terminal detent to a point past it. No fake view-property animation, no altered clock.
    begin=System.nanoTime();send(2,sx(tip+sign*.16f),13);List<Sample> burst=new ArrayList<>();
    for(int n=0;n<20;n++){one(n<9?7:15);Sample s=capture(begin);burst.add(s);fixedPlus(s.im);}
    Sample peak=burst.get(0);int minAt=0;double tallest=0;for(int n=0;n<burst.size();n++){Sample s=burst.get(n);if(s.w<peak.w){peak=s;minAt=n;}tallest=Math.max(tallest,s.h);}
    // Repeated stationary input at a latched boundary must not keep re-triggering the collision.
    for(int n=0;n<12;n++){send(2,sx(tip+sign*.16f),30);one(12);}
    Sample same=snapQuiet();double later=-1;for(int n=minAt+1;n<burst.size();n++)later=Math.max(later,burst.get(n).w);
    double pct=100*(1-peak.w/same.w),grow=100*(peak.h/same.h-1);System.out.printf(Locale.ROOT,"API%d [%d] %s: before min %.2f (nominal %.2f), moving |axis| %.2f°; edge min %.2fx%.2f at %.1fms (%.1f%% squeeze, %.1f%% height), rebound %.2f, terminal stationary %.2fx%.2f. Original 1080p measured 280x150→236x174→265x156.%n",Build.VERSION.SDK_INT,q.wp,sign>0?"RIGHT":"LEFT",pre,held.w,maxAngle,peak.w,peak.h,peak.ms,pct,grow,later,same.w,same.h);
    store(sign>0?"fast-right":"fast-left",burst);
    assertTrue("nothing squashes prematurely on a fast approach, before real terminal contact: "+pre+" vs "+held.w,pre>=.96*held.w);
    assertTrue("fast terminal collisions visibly decrease actual width relative to the stationary finger; not just positive stretching: "+pct+"%",pct>=8&&pct<=32);
    assertTrue("the very same compressed frame gains real height: "+grow+"%, h="+peak.h+" vs "+same.h,grow>=6.5&&grow<=32);
    assertTrue("peak occurs after contact, not sustained or a forever shrunken static endpoint",minAt<burst.size()-4&&peak.ms>=34&&peak.ms<500);
    assertTrue("after the squeeze width rebounds visibly",later-peak.w>=held.w*.07);
    double frontDrift=sign>0?Math.abs(peak.tipR-same.tipR):Math.abs(peak.tipL-same.tipL),tailDrift=sign>0?Math.abs(peak.tipL-same.tipL):Math.abs(peak.tipR-same.tipR);
    assertTrue("contact keeps the leading patch pinned instead of shrinking about the middle; front "+frontDrift+"dp vs tail "+tailDrift+"dp",frontDrift<=1.9&&tailDrift>=same.w*.08&&frontDrift<tailDrift*.3);
    System.out.printf(Locale.ROOT,"   Actual contact front displaced %.2fdp, opposite trailing edge moved %.2fdp%n",frontDrift,tailDrift);
    assertEquals("steady width resumes under an unmoving finger",held.w,same.w,1.3);assertEquals(held.h,same.h,1.3);
    assertEquals("no app page change during scrub",src,a.tab);send(sign>0?3:1,sx(tip+sign*.16f),22);Sample letGo=snapQuiet();assertEquals("cancel restores original tab; release commits nearest real tab",sign>0?src:tip,a.tab);assertEquals(rest.w,letGo.w,1.4);assertEquals(rest.h,letGo.h,1.4);
    fixedShell();
   }
   slow(held);tilt(held);reduced(held);
 }
 void slow(Sample held)throws Exception{
   selected(2);send(0,sx(2),0);snapQuiet();for(int i=1;i<=27;i++){send(2,sx(2+i*.0375f),105);one(12);}
   long st=System.nanoTime();double min=9e9,maxH=0;for(int i=0;i<9;i++){one(10);Sample s=capture(st);min=Math.min(min,s.w);maxH=Math.max(maxH,s.h);}
   System.out.printf(Locale.ROOT,"API%d [%d] slow contact %.2f/%.2f: %.3f of held width, %.3f of held height%n",Build.VERSION.SDK_INT,q.wp,min,maxH,min/held.w,maxH/held.h);
   assertTrue("slow placement should not simulate a hard impact",min>=held.w*.96 && maxH<=held.h*1.04+0.5);send(1,sx(3.018f),90);snapQuiet();assertEquals(3,a.tab);
 }
 void tilt(Sample held)throws Exception{
   selected(1);send(0,sx(1),0);snapQuiet();long st=System.nanoTime();List<Sample> all=new ArrayList<>(),pos=new ArrayList<>(),neg=new ArrayList<>();
   for(float slot:new float[]{1.14f,1.32f,1.53f,1.75f,1.98f,2.14f,2.36f}){send(2,sx(slot),13);one(11);pos.add(capture(st));}
   // Move back without releasing. The two sides of the actual silhouette should nod in the opposite direction.
   for(float slot:new float[]{2.31f,2.13f,1.92f,1.70f,1.50f,1.27f,1.06f,.88f,.72f}){send(2,sx(slot),13);one(11);neg.add(capture(st));}
   all.addAll(pos);all.addAll(neg);store("direction-reversal",all);double p=0,n=0;for(int i=2;i<pos.size();i++)p+=pos.get(i).degrees;p/=pos.size()-2;for(int i=3;i<neg.size();i++)n+=neg.get(i).degrees;n/=neg.size()-3;
   System.out.printf(Locale.ROOT,"API%d [%d] actual principal-axis tilt on east/west steps: %+.2f° / %+.2f°, still was %+.2f°%n",Build.VERSION.SDK_INT,q.wp,p,n,held.degrees);
   assertTrue("movement has small signed rocking, not the old symmetric stretch: "+p+" / "+n,p*n<0 && Math.max(Math.abs(p),Math.abs(n))>=.55 && Math.min(Math.abs(p),Math.abs(n))>=.25 && Math.abs(p)<11&&Math.abs(n)<11);
   double posShoulder=0,negShoulder=0;for(int i=2;i<pos.size();i++)posShoulder+=pos.get(i).shoulders;posShoulder/=pos.size()-2;for(int i=3;i<neg.size();i++)negShoulder+=neg.get(i).shoulders;negShoulder/=neg.size()-3;
   System.out.printf(Locale.ROOT,"   Actual right−left shoulder heights at east/west reversal: %+.2f / %+.2fdp%n",posShoulder,negShoulder);
   assertTrue("the paired shoulder heights differ and reverse — not merely translating, stretching or rotating one symmetric bitmap",posShoulder*negShoulder<0&&Math.abs(posShoulder)>.45&&Math.abs(negShoulder)>.45);
   Sample still=snapQuiet();assertEquals("rock stops when finger rests",0,still.degrees,.55);send(3,sx(.72f),50);snapQuiet();assertEquals(1,a.tab);
 }
 void reduced(Sample held)throws Exception{
   java.lang.reflect.Method method=ValueAnimator.class.getDeclaredMethod("setDurationScale",float.class);method.setAccessible(true);float old=ValueAnimator.getDurationScale();
   try{method.invoke(null,0f);send(0,sx(1),0);one(16);Sample now=capture(System.nanoTime());send(2,sx(2.94f),12);one(10);send(2,sx(3.25f),10);double min=9e9,maxH=0,ang=0;
    for(int n=0;n<5;n++){one(10);Sample s=capture(System.nanoTime());min=Math.min(min,s.w);maxH=Math.max(maxH,s.h);ang=Math.max(ang,Math.abs(s.degrees));}
    assertEquals("system Reduce Motion suppresses contact squash",now.w,min,1.3);assertEquals(now.h,maxH,1.3);assertTrue("no angular wobble if reduced",ang<.4);send(1,sx(3.15f),20);one(12);assertEquals("switching still works with reduced motion",3,a.tab);
   }finally{method.invoke(null,old);}
 }
 @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void twoSidedWindow390()throws Exception{all(390,844);}
 @Test @Config(qualifiers="en-w432dp-h920dp-port-400dpi") public void twoSidedWindow1080()throws Exception{all(432,920);}
}
