package com.weeknotch.app;

import android.graphics.*;
import android.os.Build;
import android.view.*;
import java.util.*;
import java.io.*;
import static org.junit.Assert.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

/** Normal Liquid (real icons, no calibration) for a shareable sequence, then a separate
 * calibrated two-colour test of actual live light through the newly compressed edge.
 * Source MP4 is never embedded, shipped, or copied into user previews. */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35}) @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DockOpticalSequenceTest {
 DockCollisionTest motion;DockGeometryTest q;MainActivity a;float d,yy; ArrayList<Bitmap> pixels=new ArrayList<>();ArrayList<Double> pts=new ArrayList<>();ArrayList<String> desc=new ArrayList<>();long begin;
 @After public void close(){if(motion!=null)motion.close();}
 void keep(String kind,int dt)throws Exception{motion.one(dt);pixels.add(q.snap(null));pts.add((System.nanoTime()-begin)*1.e-6);desc.add(kind);}
 void step(float slot,int dt,String kind)throws Exception{motion.send(MotionEvent.ACTION_MOVE,motion.sx(slot),dt);keep(kind,dt);}
 void start(int w,int h)throws Exception{q=new DockGeometryTest();motion=new DockCollisionTest();q.launch(w,h);a=q.a;d=q.den;motion.q=q;motion.a=a;motion.d=d;motion.y=DockGeometryTest.loc(a.nav)[1]+a.nav.getHeight()*.5f;yy=motion.y;}
 void record()throws Exception{
    if(System.getProperty("WN_QA_PNG_DIR")==null)return;q.choose(1);q.frames(10);begin=System.nanoTime();for(int j=0;j<6;j++)keep("idle",16);
    motion.send(0,motion.sx(1),0);for(int j=0;j<14;j++)keep("lift",12);
    for(float slot:new float[]{1.13f,1.34f,1.57f,1.83f,2.1f,2.34f,2.56f,2.76f,2.93f})step(slot,13,"outbound");
    step(3.13f,13,"right-contact");for(int j=0;j<18;j++)keep("right-hold",12);
    for(float slot:new float[]{2.85f,2.6f,2.29f,1.95f,1.55f,1.16f,.79f,.50f,.28f,.12f})step(slot,13,"reverse");
    step(-.1f,13,"left-contact");for(int j=0;j<17;j++)keep("left-hold",12);
    motion.send(1,motion.sx(-.1f),18);for(int j=0;j<22;j++)keep("release",12);q.frames(10);assertEquals("real scrub ends on Today",0,a.tab);
    File out=new File(System.getProperty("WN_QA_PNG_DIR"),"untouched-api"+Build.VERSION.SDK_INT+"-"+q.wp);out.mkdirs();
    try(PrintWriter csv=new PrintWriter(new File(out,"frames.csv"),"UTF-8")){csv.println("frame,ms,gesture");for(int i=0;i<pixels.size();i++){csv.printf(Locale.ROOT,"%d,%.3f,%s%n",i,pts.get(i),desc.get(i));try(FileOutputStream s=new FileOutputStream(new File(out,String.format(Locale.ROOT,"%03d.png",i)))){pixels.get(i).compress(Bitmap.CompressFormat.PNG,100,s);}pixels.get(i).recycle();}}pixels.clear();
 }
 static int medPix(ArrayList<Integer> xs){int[] u=new int[xs.size()],out=new int[3];for(int c=0;c<3;c++){int sh=16-c*8;for(int i=0;i<u.length;i++)u[i]=(xs.get(i)>>sh)&255;Arrays.sort(u);out[c]=u[u.length/2];}return Color.rgb(out[0],out[1],out[2]);}
 
 int[] exposedPatch(int mode)throws Exception{
    q.choose(2);q.calibrate();q.backdropMode(mode);a.changeAppearance(new AppearancePrefs.Config(AppearancePrefs.Style.LIQUID,65,0,0),false);q.backdropMode(mode);
    float tx=motion.sx(3)+4.8f*d;int[] orig=DockGeometryTest.loc(a.nav);float cy=orig[1]-q.roi.top-4.8f*d;motion.send(0,motion.sx(2),0);q.frames(25);
    // This stripe is >4dp beyond the opaque outer rail, and OUTSIDE the ordinary
    // motionless held lens (~3.1dp lift). It only becomes optically covered in impact.
    int px=Math.round(tx),py=Math.round(cy),far=Math.round(motion.sx(1));Bitmap rest=q.snap(null);int raw=rest.getPixel(far,py);assertTrue("registered native live source at the target when static",DockGeometryTest.maxdist(rest.getPixel(px,py),raw)<4);
    for(float z:new float[]{2.22f,2.49f,2.76f,2.93f}){motion.send(2,motion.sx(z),13);motion.one(10);}motion.send(2,motion.sx(3.16f),13);
    int highest=-1,observed=0;for(int i=0;i<14;i++){motion.one(9);Bitmap frame=q.snap(null);ArrayList<Integer> band=new ArrayList<>();for(int y=py;y<=py+1;y++)for(int x=px-Math.max(1,Math.round(1.65f*d));x<=px+Math.max(1,Math.round(1.65f*d));x++)band.add(frame.getPixel(x,y));int colour=medPix(band);int change=(int)DockGeometryTest.maxdist(colour,raw);if(change>highest){highest=change;observed=colour;}}
    motion.send(3,motion.sx(3.16f),24);q.frames(35);System.out.printf(Locale.ROOT,"API%d [%d] real moving overflow source A/B: %#x => %#x, coverage contrast=%d at y=%.1fdp beyond shell%n",Build.VERSION.SDK_INT,q.wp,raw,observed,highest,(orig[1]-q.roi.top-py)/d);assertTrue("squeeze covers previously bare real scene and transmits its colour rather than leaving a clipped hole",highest>=25&&highest<=145);return new int[]{raw,observed};
 }
 void study(int w,int h)throws Exception{start(w,h);record();if(Boolean.getBoolean("WN_QA_BASELINE_ONLY"))return;int[] first=exposedPatch(1),second=exposedPatch(2);float transfer=DockGeometryTest.maxdist(first[1],second[1])/DockGeometryTest.maxdist(first[0],second[0]);System.out.printf(Locale.ROOT,"API%d [%d] actual subpixel transfer at newly exposed outside stripe: %.3f%n",Build.VERSION.SDK_INT,q.wp,transfer);assertTrue("not an opaque plate, raw alpha hole, or CLAMP to inside: "+transfer,transfer>.39f&&transfer<.84f);}
 @Test @Config(sdk=35,qualifiers="en-w432dp-h920dp-port-400dpi") public void nativeDensityFilmingOnly()throws Exception{
    if(System.getProperty("WN_QA_PNG_DIR")==null)return;start(432,920);record();
 }
 @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void realMovingLiquidAndEntry390()throws Exception{study(390,844);}
}
