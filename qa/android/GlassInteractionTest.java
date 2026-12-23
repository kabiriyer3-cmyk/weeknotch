package com.weeknotch.app;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.io.*;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

/** Pixel and event regression for the actual Weeknotch activity, manifests/resources and HWUI.
 * No generated art, screenshots of mock views, or preference changes used to simulate gestures.
 * WN_QA_PNG_DIR system property is optional; when set, saves unmodified PixelCopy images. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={32,35},qualifiers="en-w390dp-h844dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GlassInteractionTest {
 MainActivity a; ActivityController<MainActivity> ctl; long start;
 static final int DOWN=MotionEvent.ACTION_DOWN, MOVE=MotionEvent.ACTION_MOVE, UP=MotionEvent.ACTION_UP, CANCEL=MotionEvent.ACTION_CANCEL;
 static final int W=390,H=844;
 static void idle(int ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));}
 @Before public void launch() {
    // The scenario is intentionally private to the test APK/isolated process and begins with an empty schedule.
    Context c=RuntimeEnvironment.getApplication();ScheduleStore.save(c,Collections.emptyList());ScheduleStore.set24Hour(c,true);ScheduleStore.setBellsEnabled(c,false);
    ctl=Robolectric.buildActivity(MainActivity.class).setup();a=ctl.get();View v=a.getWindow().getDecorView();
    v.measure(View.MeasureSpec.makeMeasureSpec(W,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(H,View.MeasureSpec.EXACTLY));
    v.layout(0,0,W,H);idle(70);assertTrue(a.root.isAttachedToWindow());
 }
 @After public void close(){if(ctl!=null)ctl.pause().stop().destroy();}
 static int[] loc(View v){int[] p=new int[2];v.getLocationInWindow(p);return p;}
 static Object field(Object o,String n) throws Exception {Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static RectF rect(Object o,String n) throws Exception{return new RectF((RectF)field(o,n));}
 Bitmap screen(){View d=a.getWindow().getDecorView();Bitmap b=Bitmap.createBitmap(d.getWidth(),d.getHeight(),Bitmap.Config.ARGB_8888);
   java.util.concurrent.atomic.AtomicInteger status=new java.util.concurrent.atomic.AtomicInteger(-1);
   PixelCopy.request(a.getWindow(),b,status::set,new Handler(Looper.getMainLooper()));idle(18);assertEquals(PixelCopy.SUCCESS,status.get());return b;}
 Bitmap frame(String name) throws Exception {Bitmap b=screen();String dir=System.getProperty("WN_QA_PNG_DIR");if(dir!=null){File folder=new File(dir,"api"+Build.VERSION.SDK_INT);folder.mkdirs(); try(FileOutputStream file=new FileOutputStream(new File(folder,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,file);}}return b;}
 void advance(int frames) throws Exception {for(int i=0;i<frames;i++){Thread.sleep(14);idle(16);a.root.invalidate();screen();}}
 // Inject through the Activity's window, not directly into the control; coordinates stay fixed as the glass deforms.
 void touch(int action,float wx,float wy){long t=SystemClock.uptimeMillis();if(action==DOWN)start=t;MotionEvent event=MotionEvent.obtain(start,t,action,wx,wy,0);
    try{boolean consumed=a.dispatchTouchEvent(event);if(action==DOWN||action==MOVE)assertTrue("gesture must reach control",consumed);}finally{event.recycle();}}
 void tapTab(int tab) throws Exception{int[] pos=loc(a.nav);float x=pos[0]+a.nav.getWidth()*(tab+.5f)/4f,y=pos[1]+a.nav.getHeight()*.5f;
    touch(DOWN,x,y);idle(22);touch(UP,x,y);advance(19);assertEquals(tab,a.tab);}
 static Bitmap crop(Bitmap b,View v){int[] q=loc(v);return Bitmap.createBitmap(b,q[0],q[1],v.getWidth(),v.getHeight());}
 static int white(int c){return c==Color.WHITE?1:0;}
 static int[] whiteBlob(Bitmap crop){
    int w=crop.getWidth(),h=crop.getHeight();int[] out={0,0,0,0,0},q=new int[w*h];boolean[] used=new boolean[w*h];
    for(int k=0;k<w*h;k++){if(used[k]||white(crop.getPixel(k%w,k/w))==0)continue;int read=0,write=1,loX=w,loY=h,hiX=-1,hiY=-1;q[0]=k;used[k]=true;
      while(read<write){int val=q[read++],x=val%w,y=val/w;loX=Math.min(loX,x);hiX=Math.max(hiX,x);loY=Math.min(loY,y);hiY=Math.max(hiY,y);
        for(int s=0;s<4;s++){int nx=x+(s==0?-1:s==1?1:0),ny=y+(s==2?-1:s==3?1:0);if(nx<0||nx>=w||ny<0||ny>=h)continue;int n=ny*w+nx;if(!used[n]&&white(crop.getPixel(nx,ny))!=0){used[n]=true;q[write++]=n;}}}
      if(write>out[0])out=new int[]{write,loX,loY,hiX,hiY};
    }return out;}
 static void opaqueOval(Bitmap s,LiquidSwitch v,String where){Bitmap tile=crop(s,v);int[] box=whiteBlob(tile);int w=box[3]-box[1]+1,h=box[4]-box[2]+1;float ratio=w/(float)h;
    System.out.printf(Locale.ROOT,"%s white fill: %d connected exactly-white pixels, %dx%d (%.2f:1)%n",where,box[0],w,h,ratio);
    assertTrue(where+": thumb should contain a large uninterrupted solid white face, not a shine: "+Arrays.toString(box),box[0]>=200);
    assertTrue(where+": white face must be a horizontal oval: "+ratio,ratio>=1.14&&ratio<(where.startsWith("FIRST")?2.45:1.90));
    assertEquals(where+": center of the face must be exactly opaque #fff",Color.WHITE,tile.getPixel((box[1]+box[3])/2,(box[2]+box[4])/2));}
 // The entire interior must be exactly opaque white; a white perimeter/shine over a
 // translucent face, or painted track glyphs seen through it, must not pass.
 static void whiteFace(Bitmap screen,LiquidSwitch sw,String phase)throws Exception{
    opaqueOval(screen,sw,phase);Bitmap tile=crop(screen,sw);RectF r=rect(sw,"thumb");float rad=r.height()*.5f,spine=Math.max(0,r.width()/2-rad);
    int inside=0,bad=0;for(int y=Math.max(0,(int)r.top);y<Math.min(sw.getHeight(),(int)Math.ceil(r.bottom));y++)for(int x=Math.max(0,(int)r.left);x<Math.min(sw.getWidth(),(int)Math.ceil(r.right));x++){
       double dx=Math.max(0,Math.abs(x+.5-r.centerX())-spine);if(Math.hypot(dx,y+.5-r.centerY())<=rad-1.6f){inside++;if(tile.getPixel(x,y)!=Color.WHITE)bad++;}
    }
    assertTrue(phase+": substantive interior evaluated",inside>=170);assertEquals(phase+": every interior pixel must be flat opaque #FFFFFFFF",0,bad);
 }
 static void noTrackGlyphs(LiquidSwitch sw,Bitmap real,String phase)throws Exception {
   Bitmap track=(Bitmap)field(sw,"under");RectF r=rect(sw,"track"),thumb=rect(sw,"thumb");float d=sw.getResources().getDisplayMetrics().density,cy=r.centerY();
   int x0=(int)Math.ceil(r.left+r.height()*.26),x1=(int)Math.floor(r.right-r.height()*.26),y0=(int)Math.floor(cy-4*d),y1=(int)Math.ceil(cy+4*d),peak=0,n=0,observed=0;
   Bitmap actual=crop(real,sw);for(int y=y0+1;y<y1;y++)for(int x=x0+1;x<x1;x++){int c=track.getPixel(x,y);
      // Any authored vertical stroke, circle, or other sign produces a sharp neighbour
      // transition here. The underlying real track can retain its smooth material gradient.
      peak=Math.max(peak,Math.max(metric(c,track.getPixel(x-1,y)),metric(c,track.getPixel(x,y-1))));n++;
      if(x+.5f<thumb.left-1.1f*d||x+.5f>thumb.right+1.1f*d){
        assertTrue(phase+": exposed track reflects the same symbol-free raster",metric(c,actual.getPixel(x,y))<6);observed++;}
   }
   assertTrue("native track body sampled",n>50&&observed>6);assertTrue(phase+": no I/O symbols or other high-contrast ink on the track, maximum local transition "+peak,peak<10);
 }
 @Test public void actualOpaqueSwitchOpticsAndGestures() throws Exception {
   tapTab(3);LiquidSwitch fmt=a.formatSwitch,bell=a.bellSwitch;assertNotNull(fmt);assertNotNull(bell);assertTrue(fmt.isChecked());assertFalse(bell.isChecked());
   Bitmap rest=frame("01-switches-rest");whiteFace(rest,fmt,"24h ON rest");whiteFace(rest,bell,"Bells OFF rest");noTrackGlyphs(fmt,rest,"24h ON");noTrackGlyphs(bell,rest,"Bells OFF");
   for(int dir:new int[]{-1,1}){
     boolean init=fmt.isChecked();assertEquals(dir<0,init);int[] pos=loc(fmt);RectF before=rect(fmt,"thumb");float wx=pos[0]+before.centerX(),wy=pos[1]+before.centerY();
     touch(DOWN,wx,wy);advance(14);whiteFace(frame(dir<0?"02-switch-hold-on":"05-switch-hold-off"),fmt,"long hold");
     float xMid=wx+10*dir,xEnd=wx+31*dir;
     touch(MOVE,xMid,wy);advance(4);RectF mid=rect(fmt,"thumb");whiteFace(frame(dir<0?"03-switch-pull-left":"06-switch-pull-right"),fmt,"dragging");
     assertTrue("switch center should follow the actual direction at drag start",dir*(mid.centerX()-before.centerX())>2);
     touch(MOVE,xEnd,wy);advance(4);RectF end=rect(fmt,"thumb");assertTrue("continuing the same drag must not reverse the thumb",dir*(end.centerX()-mid.centerX())>0);
     assertEquals("state stays unchanged until UP",init,fmt.isChecked());
     if(dir<0){touch(CANCEL,xEnd,wy);idle(17);whiteFace(frame("04-switch-first-cancel-frame"),fmt,"FIRST CANCEL frame");assertEquals(init,fmt.isChecked());advance(18);
        RectF saved=rect(fmt,"thumb");wx=pos[0]+saved.centerX();touch(DOWN,wx,wy);touch(MOVE,wx+31*dir,wy);idle(30);xEnd=wx+31*dir;}
     touch(UP,xEnd,wy);idle(17);Bitmap first=frame(dir<0?"07-switch-first-release-off":"08-switch-first-release-on");whiteFace(first,fmt,"FIRST UP frame");
     assertEquals(!init,fmt.isChecked());assertEquals(!init,ScheduleStore.is24Hour(a));advance(21);whiteFace(screen(),fmt,"settled after release");
   }
   assertFalse(bell.isChecked());
   if(Build.VERSION.SDK_INT>=33){ // cold isolated store has no notification permission; permission dialog owns later user input
     int[] q=loc(bell);RectF r=rect(bell,"thumb");float wx=q[0]+r.centerX(),wy=q[1]+r.centerY();
     touch(DOWN,wx,wy);idle(25);touch(UP,wx,wy);idle(17);assertFalse(bell.isChecked());
     whiteFace(frame("09-denied-or-pending-bell-request"),bell,"permission not granted");
   }
 }
 static int metric(int c,int bg){return Math.max(Math.max(Math.abs(Color.red(c)-Color.red(bg)),Math.abs(Color.green(c)-Color.green(bg))),Math.abs(Color.blue(c)-Color.blue(bg)));}
 static int[] vertical(Bitmap b,int x,int top,int height){
   int[] lo=new int[5],hi=new int[5];int bg=b.getPixel(1,top+height/2);
   for(int i=0;i<5;i++){int xx=x+i-2;lo[i]=9999;hi[i]=-9999;for(int y=Math.max(top-12,0);y<=Math.min(top+height+13,b.getHeight()-1);y++)if(metric(b.getPixel(xx,y),bg)>13){lo[i]=Math.min(lo[i],y);hi[i]=Math.max(hi[i],y);}}
   Arrays.sort(lo);Arrays.sort(hi);assertTrue("unambiguous outer-rail edge at x="+x,hi[2]>lo[2]);return new int[]{lo[2],hi[2]};}
 static double diff(Bitmap b,Bitmap j,int x,int y,int w,int h){long sum=0;for(int yy=y;yy<y+h;yy++)for(int xx=x;xx<x+w;xx++){int c=b.getPixel(xx,yy),d=j.getPixel(xx,yy);sum+=Math.abs(Color.red(c)-Color.red(d))+Math.abs(Color.green(c)-Color.green(d))+Math.abs(Color.blue(c)-Color.blue(d));}return sum/(double)(w*h*3);}
 static final class Ends {
   final int left,right;final int[] x,t,b;
   Ends(Bitmap pic,int nominalLeft,int nominalTop,int w,int h) {
     int cy=nominalTop+h/2;int bg=pic.getPixel(1,cy);int[] lo=new int[5],hi=new int[5];
     for(int j=0;j<5;j++){int y=cy+j-2;lo[j]=9999;hi[j]=-9999;
       for(int xx=Math.max(0,nominalLeft-9);xx<Math.min(pic.getWidth(),nominalLeft+w+10);xx++){
         if(metric(pic.getPixel(xx,y),bg)>13){lo[j]=Math.min(lo[j],xx);hi[j]=Math.max(hi[j],xx);}}}
     Arrays.sort(lo);Arrays.sort(hi);left=lo[2];right=hi[2];assertTrue("rail side edges detectable",right-left>w*.75);
     int n=13; x=new int[n]; t=new int[n];b=new int[n];int radius=h/2+1;
     for(int i=0;i<n;i++){x[i]=nominalLeft+radius+Math.round(i*(w-2*radius)/(float)(n-1));int[] span=vertical(pic,x[i],nominalTop,h);t[i]=span[0];b[i]=span[1];}
   }
   void sameFlatTops(Ends base,String s) {for(int i=0;i<x.length;i++){assertTrue(s+": upper rail line moved at "+x[i]+" by "+(t[i]-base.t[i]),Math.abs(t[i]-base.t[i])<=1);assertTrue(s+": lower rail line moved at "+x[i]+" by "+(b[i]-base.b[i]),Math.abs(b[i]-base.b[i])<=1);}}
   void unchanged(Ends base,String s){sameFlatTops(base,s);assertTrue(s+": LEFT end must not anticipate, Δ="+(base.left-left),Math.abs(left-base.left)<=1);assertTrue(s+": RIGHT end must not anticipate, Δ="+(right-base.right),Math.abs(right-base.right)<=1);}
 }
 Ends edges(Bitmap b){int[] np=loc(a.nav);return new Ends(b,np[0],np[1],a.nav.getWidth(),a.nav.getHeight());}
 Bitmap onlyShell() {View under=a.bar.getChildAt(0);int vis=under.getVisibility();under.setVisibility(View.VISIBLE);a.nav.setAlpha(0f);idle(18);try{return screen();}finally{a.nav.setAlpha(1f);under.setVisibility(vis);idle(18);}}
 static int foremostInk(Bitmap full,Bitmap bare,int side,int outer,int cy) {
   int[] tips=new int[5];for(int j=0;j<5;j++){int tip=Integer.MIN_VALUE;for(int k=0;k<28;k++){int xx=outer-side*k;int yy=cy+j-2;if(metric(full.getPixel(xx,yy),bare.getPixel(xx,yy))>=7){tip=xx;break;}}tips[j]=tip;}
   Arrays.sort(tips);return tips[2];}
 void assertLiftStateNow(boolean outside,String phase)throws Exception{
    assertEquals(phase+": reduced motion still obeys the contact gate",Boolean.valueOf(outside),field(a.nav,"drewGlass"));
    RectF ff=rect(a.nav,"rect");if(outside)assertTrue(phase+": held protrusion must work without spring interpolation, even at durationScale zero: "+ff,ff.top<-2&&ff.bottom>a.nav.getHeight()+2);
    else assertTrue(phase+": keyboard/rest must not impersonate a held finger: "+ff,ff.top/a.nav.getHeight()>.062f&&ff.top/a.nav.getHeight()<.091f&&ff.bottom<=a.nav.getHeight());
 }
 @Test public void systemAnimationScaleZeroKeepsRailFixedEvenAtForwardPressure() throws Exception {
   java.lang.reflect.Method setScale=android.animation.ValueAnimator.class.getDeclaredMethod("setDurationScale",float.class);setScale.setAccessible(true);
   float original=android.animation.ValueAnimator.getDurationScale();
   try{setScale.invoke(null,0f);assertFalse(android.animation.ValueAnimator.areAnimatorsEnabled());advance(3);
     int[] pos=loc(a.nav);int w=a.nav.getWidth(),y=pos[1]+a.nav.getHeight()/2;Ends base=edges(onlyShell());
     View kbTarget=a.nav.getChildAt(2);kbTarget.setFocusableInTouchMode(true);assertTrue("can focus library tab",kbTarget.requestFocus());long when=SystemClock.uptimeMillis();
     assertTrue("DPAD center key down dispatched through activity",a.dispatchKeyEvent(new KeyEvent(when,when,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER,0)));advance(2);assertLiftStateNow(false,"keyboard down");
     assertTrue("DPAD center key up dispatched",a.dispatchKeyEvent(new KeyEvent(when,when+30,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_CENTER,0)));idle(65);assertEquals("keyboard activation changes the selected tab",2,a.tab);kbTarget.clearFocus();tapTab(0);
     touch(DOWN,pos[0]+w*.375f,y);advance(1);RectF calm=rect(a.nav,"rect");touch(MOVE,pos[0]+w*.625f,y);advance(1);RectF rapid=rect(a.nav,"rect");assertEquals("reduced motion bypasses temporary gelatin stretch",calm.width(),rapid.width(),.4);assertEquals("reduced motion bypasses the vertical dip",calm.height(),rapid.height(),.4);touch(MOVE,pos[0]+w+9,y);advance(1);assertLiftStateNow(true,"reduced motion");advance(6);edges(onlyShell()).unchanged(base,"reduce-motion end pressure");
     assertEquals(0,a.tab);touch(UP,pos[0]+w+9,y);advance(3);assertEquals(3,a.tab);assertLiftStateNow(false,"reduced motion release");
   }finally{setScale.invoke(null,original);}
 }
 @Test public void wholeOuterRailNeverMovesOnHoldScrubOrOverdrag() throws Exception {
   // Blank lower content in the genuine empty Today state gives a reliable background reference.
   advance(8);Bitmap natural=frame("10-nav-rest");Ends baseline=edges(onlyShell());int[] np=loc(a.nav),pp=loc(a.add);int w=a.nav.getWidth(),cy=np[1]+a.nav.getHeight()/2;
   for(int sign:new int[]{-1,1}){String label=sign<0?"left":"right";float end=np[0]+(sign<0?0:w),xMid=np[0]+w*.5f;
     // Press an extreme tab from rest WITHOUT outward motion. A distant tap target or a hold is never a physical collision.
     touch(DOWN,end-sign*w*.125f,cy);advance(9);edges(onlyShell()).unchanged(baseline,label+" end-tab hold");
     touch(CANCEL,end-sign*w*.125f,cy);advance(10);
     touch(DOWN,xMid,cy);advance(4);edges(onlyShell()).unchanged(baseline,label+" center hold");
     float x0=xMid;for(float gap:new float[]{w*.35f,w*.21f,w*.125f,12,4,1,0}) {
       float wx=end-sign*gap;touch(MOVE,wx,cy);idle(17);
       if(gap==4||gap==0)frame(label+"-approach-"+(int)gap);
       edges(onlyShell()).unchanged(baseline,label+" inside gesture: "+gap+"px to outer end");
       assertEquals(0,a.tab);x0=wx;
     }
     for(int excess:new int[]{3,7,10,26}){
       float wx=end+sign*excess;touch(MOVE,wx,cy);advance(5);Bitmap photo=frame(label+"-overdrag-"+excess);
       Ends now=edges(onlyShell());now.unchanged(baseline,label+" entire outer rail fixed even at physical outward overdrag "+excess);
       assertTrue(label+": independent plus should not move",diff(natural,photo,pp[0],pp[1],a.add.getWidth(),a.add.getHeight())<1.6);
       assertTrue(label+": visible gutter before plus remains positive",now.right<pp[0]-1);
     }
     // Withdraw while maintaining the same contact. Once inside, no stale pressure is allowed.
     touch(MOVE,end-sign*4,cy);advance(6);edges(onlyShell()).unchanged(baseline,label+" withdrew inside while held");
     touch(MOVE,end+sign*8,cy);advance(4);touch(sign<0?CANCEL:UP,end+sign*8,cy);advance(27);
     assertEquals(sign<0?0:3,a.tab);
     if(sign<0){frame("left-cancel-settled");edges(onlyShell()).unchanged(baseline,"cancel recovery");}
     else {frame("right-release-settings");tapTab(0);edges(onlyShell()).unchanged(baseline,"release recovery");}
   }
 }
 static final class Stamp {
    static final int d=33;final boolean[] ink=new boolean[d*d];int count,loX=d,loY=d,hiX=-1,hiY=-1,whitePeak;
    Stamp(Bitmap b,int cx,int cy,boolean alpha){
      for(int y=0;y<d;y++)for(int x=0;x<d;x++){int wx=cx+x-d/2,wy=cy+y-d/2;if(wx<0||wx>=b.getWidth()||wy<0||wy>=b.getHeight())continue;int c=b.getPixel(wx,wy),v=Math.min(Color.red(c),Math.min(Color.green(c),Color.blue(c)));
        boolean on=alpha?Color.alpha(c)>128:v>148;if(on){ink[x+d*y]=true;count++;whitePeak=Math.max(whitePeak,v);loX=Math.min(loX,x);hiX=Math.max(hiX,x);loY=Math.min(loY,y);hiY=Math.max(hiY,y);}}
      assertTrue("icon mask missing",count>25);
    }
    boolean at(int x,int y){return x>=0&&y>=0&&x<d&&y<d&&ink[y*d+x];}
    double overlap(Stamp other){double best=0;for(int dx=-2;dx<=2;dx++)for(int dy=-2;dy<=2;dy++){int union=0,inter=0;for(int y=0;y<d;y++)for(int x=0;x<d;x++){boolean aa=at(x,y),bb=other.at(x+dx,y+dy);if(aa&&bb)inter++;if(aa||bb)union++;}best=Math.max(best,inter/(double)Math.max(1,union));}return best;}
    double coverage(){return count/(double)((hiX-loX+1)*(hiY-loY+1));}
 }
 static Bitmap glyphInk(WIcon v){Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);v.draw(new Canvas(b));return b;}
 static Stamp actualIcon(Bitmap full,WIcon v){int[] p=loc(v);return new Stamp(full,p[0]+v.getWidth()/2,p[1]+v.getHeight()/2,false);}
 static WIcon findIcon(View v){if(v instanceof WIcon)return (WIcon)v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){WIcon q=findIcon(g.getChildAt(i));if(q!=null)return q;}}return null;}
 static int sampleNegative(Bitmap b,int cx,int cy,float sx,float sy,float px,boolean alpha) {
    // Look only within 1.4px of the named feature. Subpixel antialiasing can shift a one-pixel line. The idle icon is never refracted.
    double fx=cx+(sx-12f)*px/24f,fy=cy+(sy-12f)*px/24f;int v=255;
    for(int y=(int)Math.floor(fy-1.6);y<=(int)Math.ceil(fy+1.6);y++)for(int x=(int)Math.floor(fx-1.6);x<=(int)Math.ceil(fx+1.6);x++)if(Math.hypot((x+.5)-fx,(y+.5)-fy)<=1.4){
       int c=b.getPixel(x,y);v=Math.min(v,alpha?Color.alpha(c):Math.max(Color.red(c),Math.max(Color.green(c),Color.blue(c))));}
    return v;
 }
 static void genuineCutouts(int tab,WIcon ico,Bitmap photo){
    float[][] positions=tab==0?new float[][]{{12,8.5f},{12,11.8f},{15.1f,13.8f}}:tab==1?new float[][]{{12,9.12f},{8,13.3f},{12.04f,13.3f},{16.08f,13.3f},{8,17.22f}}:tab==2?new float[][]{{12,8.4f},{12,14},{6.7f,10.15f},{17.3f,10.15f}}:new float[][]{{12,12}};
    Bitmap raw=glyphInk(ico);int mx=ico.getWidth()/2,my=ico.getHeight()/2;float span=ico.size*ico.getResources().getDisplayMetrics().density;int[] xy=loc(ico);StringBuilder measured=new StringBuilder();
    for(float[] p:positions){int canonical=sampleNegative(raw,mx,my,p[0],p[1],span,true),screen=sampleNegative(photo,xy[0]+mx,xy[1]+my,p[0],p[1],span,false);
      measured.append(screen).append(' ');assertTrue(ico.name+" must contain a truly transparent internal stroke at "+p[0]+","+p[1]+" (alpha "+canonical+")",canonical<125);
      assertTrue(ico.name+" inverse detail washed out under the native lens: screen="+screen,screen<152);}
    System.out.println("API "+Build.VERSION.SDK_INT+" "+ico.name+" named interior detail brightness (0=black,255=white): "+measured);
 }
 void checkIcons(Stamp[][] forms,WIcon[] icons,int selected,Bitmap nativeFrame,String phase){
    for(int i=0;i<4;i++){Stamp reference=forms[i][selected==i?1:0],other=forms[i][selected==i?0:1],seen=actualIcon(nativeFrame,icons[i]);double correct=seen.overlap(reference),wrong=seen.overlap(other);
      assertTrue(phase+": "+icons[i].name+" should be "+(i==selected?"filled":"outlined")+" correctly in actual pixels (expected IoU "+correct+", other "+wrong+")",correct>.54&&correct>wrong+.025);}
 }
 @Test public void narrowDockKeepsOuterVerticalHitHaloAtTrueTabX() throws Exception {
    int[] n=loc(a.nav);int h=a.nav.getHeight();float d=a.nav.getResources().getDisplayMetrics().density;
    for(int i:new int[]{2,0,3,1}){
       View key=a.nav.getChildAt(i);int[] k=loc(key);float x=k[0]+key.getWidth()*.5f,y=(i%2==0?n[1]-3*d:n[1]+h+3*d);
       touch(DOWN,x,y);idle(10);touch(UP,x,y);advance(12);assertEquals("tap 3dp beyond visual rail picks the proper tab, not bar centre",i,a.tab);
    }
    float x=n[0]+a.nav.getWidth()*.63f,y=n[1]-3*d;touch(DOWN,x,y);touch(CANCEL,x,y);advance(12);assertEquals("transparently forwarded halo tap honors cancel",1,a.tab);
    int[] ap=loc(a.add);x=ap[0]+a.add.getWidth()*.5f;y=ap[1]+a.add.getHeight()+3*d;touch(DOWN,x,y);idle(12);touch(UP,x,y);idle(65);assertTrue("Add also accepts the margin and remains independent",a.quickDialog!=null&&a.quickDialog.isShowing());assertEquals(1,a.tab);
 }
 @Test public void actualSingleFilledTabPreviewAndSeparateAddAction() throws Exception {
   Stamp[][] forms=new Stamp[4][2];Bitmap[] windows=new Bitmap[4];WIcon[] icons=(WIcon[])field(a.nav,"icons");
   for(int tab=0;tab<4;tab++){if(a.tab!=tab)tapTab(tab);advance(9);windows[tab]=frame("glyph-tab-"+tab);
      for(int i=0;i<4;i++){WIcon v=icons[i];Stamp exact=new Stamp(glyphInk(v),v.getWidth()/2,v.getHeight()/2,true);int selected=i==tab?1:0;
        if(forms[i][selected]!=null)assertTrue("unselected design should stay consistent across screens",exact.overlap(forms[i][selected])>.95);
        forms[i][selected]=exact;if(selected==1)genuineCutouts(tab,v,windows[tab]);}
   }
   for(int i=0;i<4;i++){Stamp off=forms[i][0],on=forms[i][1];System.out.printf(Locale.ROOT,"API %d %s: outline %d px -> filled %d px, fill ratio %.2f, true white peak %d%n",Build.VERSION.SDK_INT,icons[i].name,off.count,on.count,on.coverage(),on.whitePeak);
     assertTrue(icons[i].name+": filled and outlined variants must remain distinct",on.count>off.count*1.14&&on.count-off.count>=14&&on.overlap(off)<.85);assertTrue(icons[i].name+": selected must have neutral white ink",on.whitePeak==255);}
   for(int j=0;j<4;j++)checkIcons(forms,icons,j,windows[j],"page "+j);
   tapTab(0);int[] p=loc(a.nav);float w=a.nav.getWidth(),y=p[1]+a.nav.getHeight()*.5f,x=p[0]+w*.125f;touch(DOWN,x,y);
   for(int next:new int[]{2,1,3}){x=p[0]+w*(next+.5f)/4;touch(MOVE,x,y);advance(8);assertEquals("drag previews a single tab without premature navigation",0,a.tab);checkIcons(forms,icons,next,frame("glyph-scrub-"+next),"drag to "+next);}
   touch(CANCEL,x,y);advance(24);assertEquals(0,a.tab);checkIcons(forms,icons,0,frame("glyph-cancel-reset"),"cancel");
   touch(DOWN,p[0]+w*.125f,y);touch(MOVE,p[0]+w*.625f,y);advance(4);touch(UP,p[0]+w*.625f,y);advance(24);assertEquals(2,a.tab);checkIcons(forms,icons,2,frame("glyph-committed"),"release");
   WIcon add=findIcon(a.add);assertNotNull("hybrid Add Lesson must have its own icon",add);Stamp addInk=new Stamp(glyphInk(add),add.getWidth()/2,add.getHeight()/2,true);
   System.out.printf(Locale.ROOT,"Standalone Add Lesson hybrid ink %d pixels, coverage %.2f%n",addInk.count,addInk.coverage());assertTrue("separate action is neither a heavy solid square nor an invisible hairline",addInk.coverage()>.20&&addInk.coverage()<.75);
   int[] plus=loc(a.add);float px=plus[0]+a.add.getWidth()/2f,py=plus[1]+a.add.getHeight()/2f;touch(DOWN,px,py);idle(25);touch(UP,px,py);idle(80);
   assertTrue("separate plus opens the live add/plan chooser",a.quickDialog!=null&&a.quickDialog.isShowing());View first=a.quickDialog.getWindow().getDecorView().findViewWithTag("wk_dialog_item_0"),second=a.quickDialog.getWindow().getDecorView().findViewWithTag("wk_dialog_item_1");assertNotNull(first);assertNotNull(second);assertTrue(SubjectPlannerFlowTest.content(first).contains("Add subject")||SubjectPlannerFlowTest.description(first).contains("Add subject"));assertTrue(SubjectPlannerFlowTest.content(second).contains("Add lesson")||SubjectPlannerFlowTest.description(second).contains("Add lesson"));assertEquals(2,a.tab);
 }
 Bitmap windowIcon(Window w,View v) {
    int[] n=loc(v);Rect q=new Rect(n[0],n[1],n[0]+v.getWidth(),n[1]+v.getHeight());assertTrue(v.isShown()&&!q.isEmpty());
    Bitmap b=Bitmap.createBitmap(q.width(),q.height(),Bitmap.Config.ARGB_8888);java.util.concurrent.atomic.AtomicInteger status=new java.util.concurrent.atomic.AtomicInteger(-1);
    PixelCopy.request(w,q,b,status::set,new Handler(Looper.getMainLooper()));idle(18);assertEquals(PixelCopy.SUCCESS,status.get());return b;
 }
 static WIcon named(View v,String id){return (WIcon)SubjectPlannerFlowTest.find(v,q->q instanceof WIcon && id.equals(((WIcon)q).name));}
 void iconOn(SubjectPlannerFlowTest flow,View control,String id,String phase){WIcon ico=named(control,id);assertNotNull(phase+": real vector glyph "+id,ico);assertEquals("decorative children should not repeat control names",View.IMPORTANT_FOR_ACCESSIBILITY_NO,ico.getImportantForAccessibility());
    SubjectPlannerFlowTest.ensureVisible(ico);Bitmap on=windowIcon(flow.window(),ico);ico.setAlpha(0f);idle(25);Bitmap off;try{off=windowIcon(flow.window(),ico);}finally{ico.setAlpha(1f);idle(25);}
    int onPixels=0,peak=0;for(int y=0;y<on.getHeight();y++)for(int x=0;x<on.getWidth();x++){int d=metric(on.getPixel(x,y),off.getPixel(x,y));if(d>32)onPixels++;peak=Math.max(peak,d);}
    assertTrue(phase+": real visible vector through Android window, not a null asset/blank, pixels="+onPixels+" peak="+peak,onPixels>=6&&peak>42);
 }
 static void noTextIcons(View root,String phase){
    assertNull(phase+": checkmarks/pluses/chevrons should not be raw UI text",
       SubjectPlannerFlowTest.find(root,v->{if(!(v instanceof android.widget.TextView)||!v.isShown())return false;String s=SubjectPlannerFlowTest.label(v).trim();return s.startsWith("+")||s.contains("✓")||s.contains("✔")||s.equals("›")||s.equals("‹")||s.equals("←")||s.equals("→");}));
 }
 @Test public void properVectorControlsAcrossActualHeaderAndPlanner() throws Exception{
    SubjectPlannerFlowTest f=new SubjectPlannerFlowTest();f.a=a;f.ctl=ctl;f.app=a.getApplicationContext();
    for(String id:new String[]{"compose","dots"})iconOn(f,a.header,id,"Today's actual header");noTextIcons(a.header,"header");
    f.go(2);iconOn(f,a.header,"plus","Subjects header");String id=f.addSubject("Math","204","45");f.go(1);f.tap(f.tag("week-plan"));
    for(int iteration=0;iteration<2;iteration++){View row=f.tag("planner-day-"+(iteration==0?1:4));f.tap(row);int count=0;for(int n=1;n<=5;n++){View day=f.tag("planner-day-"+n);if(day.isSelected()){count++;iconOn(f,day,"check","selected weekday "+n);assertTrue(SubjectPlannerFlowTest.description(day).contains("selected"));}else assertNull("no false check on unselected weekday",named(day,"check"));}assertEquals(1,count);}
    noTextIcons(f.decor(),"planner agenda");iconOn(f,f.tag("planner-add"),"dock-add","day-view add");f.tap(f.tag("planner-add"));iconOn(f,f.tag("planner-back"),"left","back");iconOn(f,f.tag("planner-add-subject"),"plus","new reusable subject");View subject=f.tag("planner-subject-"+id);if(!subject.isSelected())f.tap(subject);iconOn(f,f.tag("planner-subject-"+id),"check","selected subject");
    f.onlyDay(1);f.tap(f.tag("planner-day-4"));for(int n:new int[]{1,4})iconOn(f,f.tag("planner-day-"+n),"check","multi-day state "+n);iconOn(f,f.tag("planner-save"),"dock-add","multi-day add");noTextIcons(f.decor(),"planner editor");f.saveFrame("vector-planner-add");
    f.tap(f.tag("planner-save"));f.tap(f.tag("planner-day-1"));ScheduleEngine.Lesson made=f.rows().get(0);for(ScheduleEngine.Lesson l:f.rows())if(l.day==1)made=l;View card=f.tag("planner-lesson-"+made.id);iconOn(f,card,"right","lesson disclosure");f.tap(card);iconOn(f,f.tag("planner-save"),"check","edit lesson primary action");assertTrue("proper accessible save action",f.tag("planner-save").isClickable()&&f.tag("planner-save").getContentDescription()!=null);noTextIcons(f.decor(),"edit");f.saveFrame("vector-planner-edit");
    f.tap(f.tag("planner-back"));f.tap(f.tag("planner-done"));assertNull(f.top());
 }
 @Test public void actualLauncherDrawableInAppResources() throws Exception {
   // AndroidManifest.xml binds android:icon and android:roundIcon to @mipmap/ic_launcher.
   // Robolectric's synthesized ApplicationInfo can report icon=0 even though the built APK
   // declares that resource. Use the actual compiled entry, not Android's generic fallback.
   int appIcon=a.getResources().getIdentifier("ic_launcher","mipmap","com.weeknotch.glass");assertEquals(R.mipmap.ic_launcher,appIcon);
   android.graphics.drawable.Drawable launcher=a.getDrawable(appIcon);
   assertTrue("actual launcher should be an AdaptiveIconDrawable",launcher instanceof android.graphics.drawable.AdaptiveIconDrawable);
   for(int size:new int[]{24,48,96}){Bitmap b=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);launcher.setBounds(0,0,size,size);launcher.draw(new Canvas(b));
      int blue=0,navy=0,paper=0;int opaque=0;java.util.HashSet<Integer> colors=new java.util.HashSet<>();for(int y=0;y<size;y++)for(int x=0;x<size;x++){int c=b.getPixel(x,y);if(Color.alpha(c)>246){opaque++;colors.add(c);if(metric(c,0xff4e88fa)<=4)blue++;if(metric(c,0xff081a34)<=8)navy++;if(metric(c,0xffe6f3ff)<=8)paper++;}}assertTrue("mask covers a reasonable launcher area",opaque>size*size*.49);assertTrue("logo is not a blank tile",colors.size()>6);
      System.out.println("API "+Build.VERSION.SDK_INT+" actual adaptive resource at "+size+" px: blue "+blue+", navy "+navy+", folded paper "+paper);
      assertTrue("real new Fold palette expected (not Android's synthetic generic icon)",blue>size*size*.20 && navy>size*size*.09 && paper>size*size*.010);
      String dir=System.getProperty("WN_QA_PNG_DIR");if(dir!=null){File folder=new File(dir,"api"+Build.VERSION.SDK_INT);folder.mkdirs();try(FileOutputStream s=new FileOutputStream(new File(folder,"launcher-"+size+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,s);}}
   }
   if(Build.VERSION.SDK_INT>=33){android.graphics.drawable.Drawable mono=((android.graphics.drawable.AdaptiveIconDrawable)launcher).getMonochrome();
      assertNotNull("Android 13+ themed-icon layer is packaged",mono);Bitmap b=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);mono.setBounds(0,0,96,96);mono.draw(new Canvas(b));int on=0,off=0;
      for(int y=0;y<96;y++)for(int x=0;x<96;x++){if(Color.alpha(b.getPixel(x,y))>245)on++;if(Color.alpha(b.getPixel(x,y))<10)off++;}assertTrue("real monochrome cutout",on>250&&off>250);}
 }
}

