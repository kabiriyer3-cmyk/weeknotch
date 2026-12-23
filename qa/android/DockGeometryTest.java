package com.weeknotch.app;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.time.Duration;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;

/** Pixel-based independent curve fit for the actual dock; no production radius or inset constants as inputs. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={32,35})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DockGeometryTest {
 MainActivity a;ActivityController<MainActivity> ctl;int wp,hp;float den;Rect roi;long start;CalProbe probe;
 static final int C=0xffee3c94;
 static void idle(int ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));}
 static int[] loc(View v){int[] p=new int[2];v.getLocationInWindow(p);return p;}
 void launch(int widthDp,int heightDp){
   Context c=RuntimeEnvironment.getApplication();ScheduleStore.save(c,Collections.emptyList());ctl=Robolectric.buildActivity(MainActivity.class).setup();a=ctl.get();den=a.getResources().getDisplayMetrics().density;wp=Math.round(widthDp*den);hp=Math.round(heightDp*den);
   View decor=a.getWindow().getDecorView();decor.measure(View.MeasureSpec.makeMeasureSpec(wp,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(hp,View.MeasureSpec.EXACTLY));decor.layout(0,0,wp,hp);idle(60);
   int[] n=loc(a.nav);int mid=n[1]+a.nav.getHeight()/2;roi=new Rect(0,Math.max(0,mid-Math.round(51*den)),wp,Math.min(hp,mid+Math.round(51*den)));
   System.out.printf(Locale.ROOT,"Actual Android %d: width=%dpx (%.3f density), nominal nav x=%d width=%d height=%d; crop=%s%n",Build.VERSION.SDK_INT,wp,den,n[0],a.nav.getWidth(),a.nav.getHeight(),roi);
 }
 @After public void cleanup(){if(ctl!=null)ctl.pause().stop().destroy();}
 // Plain by default, or two known colours ONLY outside the nominal rail. Testing the
 // same live underlay in the overhanging glass detects clipping, incorrect origin and CLAMP.
 final class CalProbe extends View {
   int mode; final Paint paint=new Paint();
   CalProbe(){super(a);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
   @Override protected void onDraw(Canvas c){c.drawColor(C);if(mode==0)return;
     int[] mine=loc(this),rail=loc(a.nav);int x=rail[0]-mine[0],y=rail[1]-mine[1],w=a.nav.getWidth(),h=a.nav.getHeight();
     paint.setColor(mode==1?0xff18ed41:0xffe729c8);
     c.drawRect(0,0,getWidth(),y,paint);c.drawRect(0,y+h,getWidth(),getHeight(),paint);
     c.drawRect(0,y,x,y+h,paint);c.drawRect(x+w,y,getWidth(),y+h,paint);
   }
 }
 void calibrate(){if(probe==null)probe=new CalProbe();
   if(probe.getParent()!=null)((ViewGroup)probe.getParent()).removeView(probe);
   for(int i=0;i<4;i++)a.nav.getChildAt(i).setAlpha(0f); /* unselected ordinary icons outside the lens must not contaminate the measured boundary */
   a.surface.addView(probe,new FrameLayout.LayoutParams(-1,Math.round(115*den),Gravity.BOTTOM));idle(35);a.updateGlass();idle(65);}
 void removeProbe(){for(int i=0;i<4;i++)a.nav.getChildAt(i).setAlpha(1f);if(probe!=null&&probe.getParent()!=null)((ViewGroup)probe.getParent()).removeView(probe);a.updateGlass();idle(65);}
 Bitmap snap(String file)throws Exception {Bitmap b=Bitmap.createBitmap(roi.width(),roi.height(),Bitmap.Config.ARGB_8888);java.util.concurrent.atomic.AtomicInteger status=new java.util.concurrent.atomic.AtomicInteger(-1);
   PixelCopy.request(a.getWindow(),roi,b,status::set,new Handler(Looper.getMainLooper()));idle(18);assertEquals(PixelCopy.SUCCESS,status.get());
   String target=System.getProperty("WN_QA_PNG_DIR");if(file!=null&&target!=null){File folder=new File(target,"api"+Build.VERSION.SDK_INT+"-"+wp);folder.mkdirs();try(FileOutputStream s=new FileOutputStream(new File(folder,file+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,s);}}
   return b;}
 // Native display-list recording advances the same real view clocks without making multiple full-screen GPU readbacks.
 void frames(int n)throws Exception {int w=a.nav.getWidth(),h=a.nav.getHeight();RenderNode node=new RenderNode("QA clock");node.setPosition(0,0,w,h);for(int i=0;i<n;i++){Thread.sleep(14);idle(16);RecordingCanvas draw=node.beginRecording(w,h);a.nav.draw(draw);node.endRecording();}node.discardDisplayList();idle(18);}
 void touch(int action,float wx,float wy){long t=SystemClock.uptimeMillis();if(action==MotionEvent.ACTION_DOWN)start=t;MotionEvent e=MotionEvent.obtain(start,t,action,wx,wy,0);try{boolean ok=a.dispatchTouchEvent(e);if(action==0||action==2)assertTrue(ok);}finally{e.recycle();}}
 float xc(int tab){View v=a.nav.getChildAt(tab);return loc(v)[0]+v.getWidth()*.5f;}
 void choose(int tab)throws Exception {int[] n=loc(a.nav);float x=xc(tab),y=n[1]+a.nav.getHeight()*.5f;touch(0,x,y);idle(20);touch(1,x,y);frames(31);assertEquals(tab,a.tab);}
 static float maxdist(int ca,int cb){int r=Math.abs(Color.red(ca)-Color.red(cb)),g=Math.abs(Color.green(ca)-Color.green(cb)),b=Math.abs(Color.blue(ca)-Color.blue(cb));return Math.max(r,Math.max(g,b));}
 // Bilinear sampling uses pixel centres, which makes the contour fit independent of tap-coordinate rounding.
 static float d(Bitmap im,float x,float y,int against){float u=x-.5f,v=y-.5f;int xx=(int)Math.floor(u),yy=(int)Math.floor(v);float tx=u-xx,ty=v-yy;
   if(xx<0||yy<0||xx+1>=im.getWidth()||yy+1>=im.getHeight())return 0;
   float a=maxdist(im.getPixel(xx,yy),against),b=maxdist(im.getPixel(xx+1,yy),against),c=maxdist(im.getPixel(xx,yy+1),against),e=maxdist(im.getPixel(xx+1,yy+1),against);
   return (a*(1-tx)+b*tx)*(1-ty)+(c*(1-tx)+e*tx)*ty;}
 static float diff(Bitmap a,Bitmap b,float x,float y){float u=x-.5f,v=y-.5f;int xx=(int)Math.floor(u),yy=(int)Math.floor(v);float tx=u-xx,ty=v-yy;if(xx<0||yy<0||xx+1>=a.getWidth()||yy+1>=a.getHeight())return 0;
   float aa=maxdist(a.getPixel(xx,yy),b.getPixel(xx,yy)),bb=maxdist(a.getPixel(xx+1,yy),b.getPixel(xx+1,yy)),cc=maxdist(a.getPixel(xx,yy+1),b.getPixel(xx,yy+1)),dd=maxdist(a.getPixel(xx+1,yy+1),b.getPixel(xx+1,yy+1));
   return (aa*(1-tx)+bb*tx)*(1-ty)+(cc*(1-tx)+dd*tx)*ty;}
 static float findBetween(Bitmap a,Bitmap b,float cx,float cy,float dx,float dy,float start,float stop,float cut){for(float r=start;r>=stop;r-=.1f)if(diff(a,b,cx+dx*r,cy+dy*r)>=cut)return r;return Float.NaN;}
 Bitmap shellOnly()throws Exception {View under=a.bar.getChildAt(0);int vis=under.getVisibility();under.setVisibility(View.VISIBLE);a.nav.setAlpha(0f);idle(18);try{return snap(null);}finally{a.nav.setAlpha(1f);under.setVisibility(vis);idle(18);}}
 static float find(Bitmap b,float cx,float cy,float dx,float dy,float start,float stop,int ref,float cut){for(float r=start;r>=stop;r-=.1f)if(d(b,cx+dx*r,cy+dy*r,ref)>=cut)return r;return Float.NaN;}
 static double med(double[] v){double[] c=v.clone();Arrays.sort(c);return c[c.length/2];}
 static final int[] ANG={0,-15,15,-30,30,-45,45,-60,60,-75,75,-90,90};
 static final class Fit {float tip,top,bottom,cy,R,other,plusLeft,plusRight,plusCy,plusH;double[] gaps=new double[ANG.length],radii=new double[ANG.length];}
 Fit fit(String label,int side,boolean strict)throws Exception{
   Bitmap im=snap("cal-"+label),bare=shellOnly();int[] n=loc(a.nav),ap=loc(a.add);float h=a.nav.getHeight(),w=a.nav.getWidth(),mid=n[0]+w*.5f,cy=n[1]-roi.top+h*.5f;
   int ref=bare.getPixel(1,Math.round(cy)),rail=bare.getPixel(Math.round(mid),Math.round(cy-h*.12f));
   assertTrue("native backdrop for curves must be distinct from rail",maxdist(ref,rail)>30);
   Fit f=new Fit();f.top=cy-find(bare,mid,cy,0,-1,h*.5f+4*den,h*.5f-3*den,ref,15);f.bottom=cy+find(bare,mid,cy,0,1,h*.5f+4*den,h*.5f-3*den,ref,15);f.R=(f.bottom-f.top)/2f;f.cy=(f.top+f.bottom)/2f;
   f.tip=mid+side*find(bare,mid,f.cy,side,0,w*.5f+10*den,w*.5f-4*den,ref,15);f.other=mid-side*find(bare,mid,f.cy,-side,0,w*.5f+10*den,w*.5f-4*den,ref,15);
   float cx=f.tip-side*f.R;
   float plusCx=ap[0]+a.add.getWidth()*.5f,plusCy=ap[1]-roi.top+a.add.getHeight()*.5f,pr=a.add.getHeight()*.5f;
   f.plusLeft=plusCx-find(bare,plusCx,plusCy,-1,0,pr+3*den,pr-3*den,ref,15);f.plusRight=plusCx+find(bare,plusCx,plusCy,1,0,pr+3*den,pr-3*den,ref,15);
   float pt=plusCy-find(bare,plusCx,plusCy,0,-1,pr+3*den,pr-3*den,ref,15),pb=plusCy+find(bare,plusCx,plusCy,0,1,pr+3*den,pr-3*den,ref,15);f.plusCy=(pt+pb)/2;f.plusH=pb-pt;
   for(int j=0;j<ANG.length;j++){double th=Math.toRadians(ANG[j]);float dx=(float)Math.cos(th)*side,dy=(float)Math.sin(th);
      float out=find(bare,cx,f.cy,dx,dy,f.R*1.24f+.7f*den,f.R-4*den,ref,15);
      // The rail itself comes from a shell-only PixelCopy; the difference detects the overlapping optical rim independently even when the gap is only one pixel.
      float in=findBetween(im,bare,cx,f.cy,dx,dy,out+2*den,out-8*den,6);
      f.radii[j]=out;f.gaps[j]=out-in;
   }
   StringBuilder arr=new StringBuilder();for(double g:f.gaps)arr.append(String.format(Locale.ROOT,"%.1f ",g));
   System.out.printf(Locale.ROOT,"%s API%d %dpx %s: arc clearance [axial, ±15/30/45/60/75/90] px [%s], side=%1.1f top=%1.1f bottom=%1.1f R=%1.1f, plus center Δy=%1.1f, plus gap=%1.1fpx%n",label,Build.VERSION.SDK_INT,wp,side<0?"LEFT":"RIGHT",arr,f.gaps[0],f.gaps[11],f.gaps[12],f.R,f.plusCy-f.cy,f.plusLeft-(side<0?f.other:f.tip));
   if(strict){
     for(double g:f.gaps)assertTrue(label+" missing visible optical contour (calibrated source)",Double.isFinite(g));
     double gMed=med(f.gaps);
     assertTrue(label+" unequal top/bottom clearances",Math.abs(f.gaps[11]-f.gaps[12])<1.6f+.13f*den);
     assertTrue(label+" unequal axial vs vertical inset: "+Arrays.toString(f.gaps),Math.abs(f.gaps[0]-(f.gaps[11]+f.gaps[12])*.5)<1.55f+.13f*den);
     for(int i=0;i<f.gaps.length;i++){assertTrue(label+" constant annular clearance along the curved cap: "+Arrays.toString(f.gaps),Math.abs(f.gaps[i]-gMed)<1.75f+.14f*den);}
     double diag=(f.radii[5]+f.radii[6])*.5-f.R;
     for(double rad:f.radii)assertTrue(label+" circular endcap should fit at every measured angle, not just 45 degrees: "+Arrays.toString(f.radii),Math.abs(rad-f.R)<.8*den+.55);
     double heightFraction=1-(f.gaps[11]+f.gaps[12])/(2*f.R);System.out.printf(Locale.ROOT,"  PixelCopy idle selected H/Hrail = %.4f, reference=0.847%n",heightFraction);assertTrue("visible idle capsule has the reference breathing room: "+heightFraction,heightFraction>.81&&heightFraction<.885);
     System.out.printf(Locale.ROOT,"  shoulder excess vs real semicircle at 45 deg: %.2fdp%n",diag/den);
     assertTrue(label+" fixed outer must follow the reference circular cap (not the previous heavy square shoulder): "+Arrays.toString(f.radii),Math.abs(diag)<.75f*den+.35f);
     for(int j=1;j<11;j+=2)assertEquals(label+": top/bottom of the curved shoulder mirror",f.radii[j],f.radii[j+1],1.2+.22*den);
     assertTrue(label+" reference resting breathing room is 7.7% of rail height on every side, not a 1dp wire",gMed/(2*f.R)>=.056 && gMed/(2*f.R)<=.103);
     assertTrue(label+" plus and nav must be vertically aligned + same height",Math.abs(f.plusCy-f.cy)<1.15f&&Math.abs(f.plusH-2*f.R)<1.8f);
   }
   return f;
 }
 // The comparison footage has a dark opaque plate without a bright wire around it.
 // Verify actual visual weight on the ordinary, uncalibrated Today page. A thinner layout
 // can still look heavy if it retains the previous pair of #46/#4A outline peaks.
 static int value(int c){return (Color.red(c)+Color.green(c)+Color.blue(c))/3;}
 void restWeight(Bitmap im){
   int[] n=loc(a.nav);int l=n[0],t=n[1]-roi.top,w=a.nav.getWidth(),h=a.nav.getHeight();float bottom=t+h;
   int yInside=Math.round(t+10*den);double[] rim=new double[30],lip=new double[30],rimIntegral=new double[30];
   for(int i=0;i<30;i++){
     int x=Math.round(l+w*(.36f+i*.009f));int baseline=value(im.getPixel(x,yInside));int peak=0;double energy=0;
     // Far from glyphs and corners, estimate the strongest positive outline relative
     // to the plateau both at top and bottom; ordinary page is darker than face here.
     for(int j=0;j<2;j++)for(int k=-Math.round(den);k<=Math.ceil(5*den);k++){
       int y=Math.round(j==0?t+k:bottom-1-k),dv=Math.max(0,value(im.getPixel(x,y))-baseline);peak=Math.max(peak,dv);energy+=dv;
     }
     rim[i]=peak;rimIntegral[i]=energy/(2*den);
     x=Math.round(xc(0)+(i-14.5f)*den*.09f);int face=value(im.getPixel(x,yInside));peak=0;
     for(int j=0;j<2;j++)for(int k=-Math.round(den);k<=Math.ceil(8*den);k++){
       int y=Math.round(j==0?t+k:bottom-1-k);peak=Math.max(peak,value(im.getPixel(x,y))-face);
     }
     lip[i]=peak;
   }
   double wire=med(rim),perDp=med(rimIntegral),glass=med(lip);
   double relativeH=h/(double)wp;
   System.out.printf(Locale.ROOT,"Reference weight API%d %dpx: fixed plate H %.1fdp / %.2f%% of screen width, slab outline Δ%.0f energy %.1f luma·dp, capsule outline Δ%.0f.%n",Build.VERSION.SDK_INT,wp,h/den,relativeH*100,wire,perDp,glass);
   assertEquals("room for both icon and label",68f,h/den,.55f);
   assertEquals("rail adapts to available width",wp/den<400?270f:302f,w/den,.55f);
   assertTrue("fixed rail and plus must be centred as one compact group",Math.abs(l-(wp-(loc(a.add)[0]+a.add.getWidth())))<=1.2f*den);
   float full=(loc(a.add)[0]+a.add.getWidth()-l)/(float)wp;
   assertTrue("a compact centred group with safe end margins: "+full,full>=.875f&&full<=.905f);
   float gap=(loc(a.add)[0]-(l+w))/den;assertTrue("Add remains separated from the four-tab rail",gap>=10.9&&gap<=13.1);
   assertTrue("flat plate must not recover a prominent outline at either end of the luminance profile: "+wire+" / "+perDp,wire<=4&&perDp<=4);
   assertTrue("low-contrast glass edge, not the old second chrome wire: "+glass,glass<=8);
   for(int i=0;i<4;i++){View v=a.nav.getChildAt(i);android.view.accessibility.AccessibilityNodeInfo node=v.createAccessibilityNodeInfo();Rect size=new Rect();node.getBoundsInScreen(size);
     assertTrue("four actual Android tabs retain finger-sized accessible bounds: "+size,size.width()>=48*den-1&&size.height()>=48*den-1);
     assertTrue("tab remains named and actionable",node.isCheckable()&&node.isClickable()&&node.getContentDescription()!=null&&!node.getContentDescription().toString().isEmpty());
   }
 }
 void spacing(){float[] p=new float[4];for(int i=0;i<4;i++)p[i]=xc(i);float mean=(p[3]-p[0])/3f;for(int i=1;i<4;i++)assertTrue("slot centers are equally spaced in native pixels",Math.abs(p[i]-p[i-1]-mean)<=1f);
   int[] v=loc(a.nav);assertTrue("end slots mirror around rail midline",Math.abs(p[0]+p[3]-(2*v[0]+a.nav.getWidth()))<=1.05f);}
 // Actual alpha/colour contour of the selected lens. At its midline plus/minus h*0.30,
 // a stadium's left and right chords must remain mirror images, even after direction reversal.
 float sideAt(Bitmap c,Bitmap b,float cx,float y,float half,int side){return cx+side*findBetween(c,b,cx,y,side,0,half+3.1f*den,Math.max(1,half-13*den),6);}
 float vertAt(Bitmap c,Bitmap b,float cx,float cy,float hh,int sy){return cy+sy*findBetween(c,b,cx,cy,0,sy,hh+3.1f*den,hh-7*den,6);}
 RectF held(String phase,float expectedX,boolean checkTracking,Bitmap baselineShell) throws Exception {
   Bitmap photo=snap("held-"+phase);RectF rr=GlassInteractionTest.rect(a.nav,"rect");Bitmap bare=shellOnly();int[] xy=loc(a.nav);float nx=xy[0],ny=xy[1]-roi.top;
   // The real bare rail is invariant, including both side arcs, the top/bottom and separate Add button.
   int altered=0,max=0;for(int y=0;y<bare.getHeight();y++)for(int x=0;x<bare.getWidth();x++){int df=(int)maxdist(bare.getPixel(x,y),baselineShell.getPixel(x,y));if(df>2)altered++;max=Math.max(max,df);}
   assertTrue(phase+": stationary shell/backdrop mutated in "+altered+" pixels, max="+max,altered<3);
   float cx=nx+rr.centerX(),cy=ny+rr.centerY(),hw=rr.width()/2,hh=rr.height()/2;
   float l=sideAt(photo,bare,cx,cy,hw,-1),r=sideAt(photo,bare,cx,cy,hw,1),t=vertAt(photo,bare,cx,cy,hh,-1),b=vertAt(photo,bare,cx,cy,hh,1);
   String info="API"+Build.VERSION.SDK_INT+" "+wp+"px "+phase+" drawable "+rr.toShortString()+", actual "+new RectF(l,t,r,b).toShortString();System.out.println(info);
   assertTrue(info+": visible horizontal and vertical glass contour",Float.isFinite(l+r+t+b));
   assertEquals(info+": pixel centre aligned to mathematical centre",cx,(l+r)/2,1.3f+.45*den);assertEquals(info+": vertical centre",cy,(t+b)/2,1.3f+.3*den);
   if(checkTracking)assertEquals(info+": finger pursues detent directly, no opposite visual lean",expectedX,(l+r)/2,1.4f+1.4f*den);
   assertTrue(info+": independent add control unobstructed",r<loc(a.add)[0]-den);
   float liftTop=ny-t,liftBottom=b-(ny+a.nav.getHeight());System.out.printf(Locale.ROOT,"  actual overhang %.2f/%.2f dp top/bottom; %.2f/%.2f dp beyond left/right terminals%n",liftTop/den,liftBottom/den,(nx-l)/den,(r-nx-a.nav.getWidth())/den);
   assertTrue(info+": held face must visibly protrude ABOVE AND BELOW the fixed outer nav, no parent clipping: "+liftTop+"/"+liftBottom,liftTop>=.85f*den&&liftBottom>=.85f*den &&liftTop<=.07f*a.nav.getHeight()+.5f&&liftBottom<=.07f*a.nav.getHeight()+.5f);
   if(phase.contains("left"))assertTrue(info+": left terminal projects visibly past the fixed side wall",nx-l>=2.0f*den && l>.20f*den);
   if(phase.contains("right"))assertTrue(info+": right terminal projects visibly past the fixed side wall",r-(nx+a.nav.getWidth())>=2.0f*den);
   for(float hfrac:new float[]{.22f,.46f,.64f}){float dy=hh*hfrac;float uL=sideAt(photo,bare,cx,cy-dy,hw,-1),uR=sideAt(photo,bare,cx,cy-dy,hw,1),dL=sideAt(photo,bare,cx,cy+dy,hw,-1),dR=sideAt(photo,bare,cx,cy+dy,hw,1);assertTrue(info+": four real chord tips",Float.isFinite(uL+uR+dL+dR));assertEquals(info+": mirror-symmetric upper chord",cx,(uL+uR)/2,1.6f+.48f*den);assertEquals(info+": mirror-symmetric lower chord",cx,(dL+dR)/2,1.6f+.48f*den);assertEquals(info+": no directional wedge or lopsided upper/lower curvature",uR-uL,dR-dL,2.1f+.55f*den);}
   return new RectF(l,t,r,b);
 }
 void backdropMode(int mode)throws Exception{probe.mode=mode;probe.invalidate();idle(40);a.updateGlass();idle(80);frames(3);}
 void verifyOverhangSamplesActualScene(RectF held,int side)throws Exception{
   AppearancePrefs.Config before=a.appearance;try{
     // Isolate texture registration from deliberate ray distortion. A tinted colour
     // response (~65% transmission) is neither raw page (100%) nor stale/CLAMP edge (0%).
     a.changeAppearance(new AppearancePrefs.Config(AppearancePrefs.Style.LIQUID,65,0,0),false);idle(70);
     backdropMode(1);Bitmap a1=snap("overhang-source-a-"+side);backdropMode(2);Bitmap b1=snap("overhang-source-b-"+side);
     int[] n=loc(a.nav);float left=n[0],right=n[0]+a.nav.getWidth(),top=n[1]-roi.top,bottom=top+a.nav.getHeight();
     float cx=held.centerX(),cy=held.centerY();int sampleFarX=Math.round(left+a.nav.getWidth()*.48f);
     for(int zone:new int[]{0,1,2}){RectF band=zone==0?new RectF(cx-2.8f*den,held.top+.85f*den,cx+2.8f*den,top-.30f*den):
         zone==1?new RectF(cx-2.8f*den,bottom+.30f*den,cx+2.8f*den,held.bottom-.85f*den):
         side<0?new RectF(held.left+.85f*den,cy-2.8f*den,left-.30f*den,cy+2.8f*den):
         new RectF(right+.30f*den,cy-2.8f*den,held.right-.85f*den,cy+2.8f*den);
       ArrayList<Double> samples=new ArrayList<>();
       for(int yy=(int)Math.floor(band.top);yy<(int)Math.ceil(band.bottom);yy++)for(int xx=(int)Math.floor(band.left);xx<(int)Math.ceil(band.right);xx++){
         if(!band.contains(xx+.5f,yy+.5f))continue;
         int py=zone<2?yy:(int)Math.floor(top-2*den);
         double raw=maxdist(a1.getPixel(sampleFarX,py),b1.getPixel(sampleFarX,py));
         assertTrue("unfiltered outside page response strong",raw>130);samples.add(maxdist(a1.getPixel(xx,yy),b1.getPixel(xx,yy))/raw);
       }
       assertTrue("enough independently visible registered outside pixels at "+band,samples.size()>=4);Collections.sort(samples);double response=samples.get(samples.size()/2);System.out.println("Outside scene: API"+Build.VERSION.SDK_INT+" "+wp+"px terminal "+side+" zone "+zone+" N="+samples.size()+" transmission="+response);
       assertTrue("overhanging glass samples actual exterior page with measured tint, not CLAMP, an opaque substitute or an unpainted/clipped hole: "+response,response>.40&&response<.83);
     }
   }finally{a.changeAppearance(before,false);idle(45);backdropMode(0);}
 }
 // The optical master shape can alter its radius while travelling; a geometry object is
 // not evidence of a visible animation. Isolate the actual bounded solid body in PixelCopy.
 RectF pixelBody(Bitmap im,Bitmap shell) {
   int w=im.getWidth(),h=im.getHeight();int[] aa=new int[w*h],bb=new int[w*h];im.getPixels(aa,0,w,0,0,w,h);shell.getPixels(bb,0,w,0,0,w,h);
   int ex=loc(a.add)[0]-1,minX=w,maxX=-1,minY=h,maxY=-1,n=0;
   for(int y=1;y<h-1;y++)for(int x=0;x<ex;x++){int pos=y*w+x;if(maxdist(aa[pos],bb[pos])<13)continue;minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);n++;}
   assertTrue("substantive real selected capsule visible",n>120*den*den);return new RectF(minX,minY,maxX+1,maxY+1);
 }
 void jelly(int screen,int h)throws Exception{
    launch(screen,h);a.changeAppearance(AppearancePrefs.preset(AppearancePrefs.Style.SOLID),false);idle(70);
    // A solid fixture below the genuine dock keeps the readback reference unchanged
    // even when an actual tab commit rebuilds the page. It does not intercept gestures.
    View backing=new View(a);backing.setBackgroundColor(C);a.root.addView(backing,a.root.indexOfChild(a.dock),new FrameLayout.LayoutParams(-1,Math.round(115*den),Gravity.BOTTOM));for(int i=0;i<4;i++)a.nav.getChildAt(i).setAlpha(0);idle(90);a.updateGlass();choose(1);frames(6);
    Bitmap bg=shellOnly();RectF quiet=pixelBody(snap("jelly-00-rest"),bg);int[] pos=loc(a.nav);float y=pos[1]+a.nav.getHeight()*.5f;float first=xc(1),next=xc(2);
    touch(0,first,y);frames(23);RectF full=pixelBody(snap("jelly-01-held"),bg);System.out.printf(Locale.ROOT,"API%d %dpx window pixel silhouettes idle %.2f×%.2f to held %.2f×%.2fdp; W factor %.3f, resting/held H/rail %.3f/%.3f%n",Build.VERSION.SDK_INT,wp,quiet.width()/den,quiet.height()/den,full.width()/den,full.height()/den,full.width()/quiet.width(),quiet.height()/a.nav.getHeight(),full.height()/a.nav.getHeight());assertEquals("same expanded width as before compacting",screen==390?85.95f:96.41f,full.width()/den,1.5f);
    assertEquals("same expanded height as before compacting",76.16f,full.height()/den,1.5f);
    assertEquals("slimmer normal face",screen==390?64.93f:72.82f,quiet.width()/den,1.5f);
    assertEquals("both axes expand by the same factor",full.height()/quiet.height(),full.width()/quiet.width(),.055f);
    touch(2,next,y);float peak=0;boolean lessTall=false;
    for(int f=0;f<10;f++){if(f!=0)frames(1);RectF now=pixelBody(snap(f==1||f==3?"jelly-02-fast-"+f:null),bg);peak=Math.max(peak,now.width()-full.width());if(now.height()<full.height()-.5f*den)lessTall=true;}
    System.out.printf(Locale.ROOT,"API%d %dpx jelly on held horizontal swipe: widest +%.2fdp, vertical compensation %b%n",Build.VERSION.SDK_INT,wp,peak/den,lessTall);
    assertTrue("lateral elastic overshoot is actually visible during finger switch, not just larger uniform held artwork ("+peak/den+"dp)",peak>=1.55f*den);frames(33);
    RectF settled=pixelBody(snap("jelly-03-held-settled"),bg);assertEquals("transient horizontal stretch recedes under a stationary finger",full.width(),settled.width(),1.18f*den);assertEquals(full.height(),settled.height(),1.18f*den);assertEquals(next,settled.centerX(),1.5f*den);
    touch(1,next,y);frames(30);assertEquals(2,a.tab);RectF release=pixelBody(snap(null),bg);assertEquals(quiet.width(),release.width(),1.25f*den);
    // Ordinary quick switch between central real tabs in the reverse direction, without a long hold.
    touch(0,first,y);idle(9);touch(1,first,y);float before=release.centerX(),distance=0,beyondStaticWidth=0;
    for(int f=0;f<13;f++){if(f!=0)frames(1);RectF now=pixelBody(snap(f==1||f==4?"jelly-04-quick-"+f:null),bg);float heightLine=Math.max(0,Math.min(1,(now.height()-quiet.height())/Math.max(1,full.height()-quiet.height())));float estimate=quiet.width()+heightLine*(full.width()-quiet.width());beyondStaticWidth=Math.max(beyondStaticWidth,now.width()-estimate);
      distance=Math.max(distance,before-now.centerX());}
    frames(34);RectF last=pixelBody(snap("jelly-05-rest"),bg);System.out.printf(Locale.ROOT,"API%d %dpx quick tap: traveled %.1fdp, additional lateral stretch beyond static lift envelope %.2fdp%n",Build.VERSION.SDK_INT,wp,distance/den,beyondStaticWidth/den);
    assertEquals(1,a.tab);assertEquals(first,last.centerX(),1.45f*den);assertEquals(quiet.width(),last.width(),1.35f*den);assertEquals(quiet.height(),last.height(),1.35f*den);assertTrue("real reverse movement across one full tab",distance>Math.abs(next-first)*.8f);
    assertTrue("spring effect exists on a regular quick navigation tap as well, not just artificial dragging",beyondStaticWidth>=1.55f*den);
    Bitmap after=shellOnly();for(int yy=0;yy<bg.getHeight();yy++)for(int xx=0;xx<wp;xx++)assertTrue("fixed shell and separate + remain unchanged",maxdist(bg.getPixel(xx,yy),after.getPixel(xx,yy))<=2);
 }
 void exercise(int width,int height)throws Exception {
   launch(width,height);spacing();frames(7);restWeight(snap("00-rest-today-actual"));int[] n0=loc(a.nav);float y0=n0[1]+a.nav.getHeight()*.5f;
   touch(0,xc(0),y0);frames(18);snap("00-held-today-actual");touch(3,xc(0),y0);frames(32);choose(1);snap("00-rest-week-actual");touch(0,xc(1),y0);frames(18);snap("00-held-week-actual");touch(3,xc(1),y0);frames(30);choose(0);calibrate();boolean strict=!Boolean.getBoolean("WN_QA_BASELINE_ONLY");
   Fit left=fit("01-rest",-1,strict);float y=loc(a.nav)[1]+a.nav.getHeight()*.5f;int[] n=loc(a.nav);float w=a.nav.getWidth();Bitmap bare=shellOnly();RectF quiet=GlassInteractionTest.rect(a.nav,"rect");
   touch(0,xc(0),y);frames(18);RectF at=held("stationary-left",xc(0),false,bare);assertTrue("actual resting and held silhouettes must match independently measured reference fractions. Old "+quiet+", now "+at,at.width()>=quiet.width()*1.28f&&at.width()<=quiet.width()*1.37f&&at.height()>=a.nav.getHeight()*1.085f&&at.height()<=a.nav.getHeight()*1.16f&&quiet.height()/a.nav.getHeight()>=.82f&&quiet.height()/a.nav.getHeight()<=.88f);
   // Stationary symmetry/clearance are measured *after* dynamic travel and edge-impact wobble, which DockCollisionTest measures separately in-flight.
   for(float f:new float[]{.32f,.53f,.72f,.41f}){float target=n[0]+w*f;touch(2,target,y);frames(37);held("scrub-"+f,target,true,bare);assertEquals("no premature navigation",0,a.tab);}
   touch(2,n[0]-22*den,y);frames(40);RectF lp=held("left-outward",n[0],false,bare);verifyOverhangSamplesActualScene(lp,-1);
   touch(2,n[0]+w+22*den,y);frames(40);RectF rp=held("right-outward",n[0]+w,false,bare);verifyOverhangSamplesActualScene(rp,1);assertEquals("mirror terminal centre across the whole rail",2*n[0]+w,lp.centerX()+rp.centerX(),2.3f+.4f*den);
   touch(3,n[0]+w+22*den,y);frames(35);assertEquals(0,a.tab);Fit lr=fit("cancel-settled",-1,strict);
   choose(3);removeProbe();snap("rest-settings-actual");calibrate();Fit right=fit("rest-right",1,strict);Bitmap rightBare=shellOnly();touch(0,xc(3),y);frames(16);held("stationary-right",xc(3),false,rightBare);touch(1,xc(3),y);frames(34);Fit rr=fit("released-right",1,strict);
   if(strict){assertTrue("restored, constant shells",Math.abs(lr.tip-left.tip)<=1&&Math.abs(rr.tip-right.tip)<=1);for(int i=0;i<ANG.length;i++)assertTrue("mirrored resting annuli",Math.abs(left.gaps[i]-right.gaps[i])<1.85f+.14f*den);}
 }
 @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void ordinaryAndDraggedJelly390() throws Exception {jelly(390,844);}
 @Test @Config(qualifiers="en-w432dp-h920dp-port-400dpi") public void ordinaryAndDraggedJelly1080() throws Exception {jelly(432,920);}
 @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void normalDensityMirroredContours() throws Exception {exercise(390,844);}
 @Test @Config(qualifiers="en-w432dp-h920dp-port-400dpi") public void highDensity1080PixelContours() throws Exception {exercise(432,920);}
}

