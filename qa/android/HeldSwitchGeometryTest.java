package com.weeknotch.app;
import android.graphics.*; import android.os.Build; import android.view.*;
import java.util.*; import org.junit.*; import static org.junit.Assert.*; import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*;
/** True HWUI/PixelCopy of the actual Settings toggles. The track is subtracted using the
 * app's own native track bitmap composited over the genuine parent, not a Photoshop-style reference. */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35},qualifiers="en-w390dp-h844dp-port-mdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HeldSwitchGeometryTest {
 GlassInteractionTest g; @Before public void setup(){g=new GlassInteractionTest();g.launch();} @After public void close(){g.close();}
 Bitmap trackOnly(LiquidSwitch sw) throws Exception {sw.setAlpha(0);GlassInteractionTest.idle(22);Bitmap bare=GlassInteractionTest.crop(g.screen(),sw).copy(Bitmap.Config.ARGB_8888,true);sw.setAlpha(1);GlassInteractionTest.idle(22);Bitmap track=(Bitmap)GlassInteractionTest.field(sw,"under");new Canvas(bare).drawBitmap(track,0,0,new Paint());return bare;}
 // Median across the central three pixel scan lines. The glass rim, unlike the already-blue
 // rail below it, is what remains at both extremes in the difference frame.
 int spanEnd(Bitmap live,Bitmap bare,int center,int axis,boolean maximum){int[] ends=new int[3];for(int i=0;i<3;i++){int by=center+i-1,len=axis==0?live.getWidth():live.getHeight(),end=maximum?-1:len;for(int u=0;u<len;u++){int x=axis==0?u:by,y=axis==0?by:u;if(GlassInteractionTest.metric(live.getPixel(x,y),bare.getPixel(x,y))>=18){end=maximum?Math.max(end,u):Math.min(end,u);}}ends[i]=end;}Arrays.sort(ends);return ends[1];}
 Rect measured(Bitmap full,LiquidSwitch sw,Bitmap bare,RectF geom){Bitmap live=GlassInteractionTest.crop(full,sw);int cx=Math.round(geom.centerX()-.5f),cy=Math.round(geom.centerY()-.5f);return new Rect(spanEnd(live,bare,cy,0,false),spanEnd(live,bare,cx,1,false),1+spanEnd(live,bare,cy,0,true),1+spanEnd(live,bare,cx,1,true));}
 void animate(LiquidSwitch sw,int count) throws Exception {android.graphics.RenderNode n=new android.graphics.RenderNode("actual switch frame");n.setPosition(0,0,sw.getWidth(),sw.getHeight());for(int i=0;i<count;i++){Thread.sleep(14);GlassInteractionTest.idle(16);android.graphics.RecordingCanvas c=n.beginRecording();sw.draw(c);n.endRecording();}n.discardDisplayList();}
 void one(LiquidSwitch sw,boolean cancel,String name) throws Exception {float d=sw.getResources().getDisplayMetrics().density;Bitmap bare=trackOnly(sw);animate(sw,6);RectF r=GlassInteractionTest.rect(sw,"thumb");Rect rest=measured(g.screen(),sw,bare,r);boolean initial=sw.isChecked();int[] xy=GlassInteractionTest.loc(sw);float x=xy[0]+r.centerX(),y=xy[1]+r.centerY();g.touch(GlassInteractionTest.DOWN,x,y);animate(sw,18);Bitmap shot=g.frame("switch-grow-"+name+"-"+Math.round(d*100));RectF h=GlassInteractionTest.rect(sw,"thumb");Rect got=measured(shot,sw,bare,h);String info="API"+Build.VERSION.SDK_INT+" "+name+" @"+d+" raster "+rest.toShortString()+" → "+got.toShortString()+"; drawable "+r.toShortString()+" → "+h.toShortString()+" in "+sw.getWidth()+"×"+sw.getHeight();System.out.println(info);
   assertTrue(info+" enlarges geometrically on both axes at rest under finger",h.width()>=r.width()*1.24f&&h.height()>=r.height()*1.24f);
   assertTrue(info+" real pixel silhouette must gain width AND height",got.width()>=rest.width()*1.20f&&got.height()>=rest.height()*1.20f);
   assertTrue(info+" lens must keep margins inside its View",h.left>=.4f*d&&h.top>=.4f*d&&sw.getWidth()-h.right>=.4f*d&&sw.getHeight()-h.bottom>=.4f*d);
   assertTrue(info+" measured rim must be wholly visible, not cut by a parent",got.left>0&&got.top>0&&got.right<sw.getWidth()&&got.bottom<sw.getHeight());
   for(float error:new float[]{got.left-h.left,got.right-h.right,got.top-h.top,got.bottom-h.bottom})assertTrue(info+" actual outline must match geometry, error="+error,Math.abs(error)<=Math.max(2.6f,1.35f*d));
   assertEquals("a hold must not change preference until UP",initial,sw.isChecked());GlassInteractionTest.whiteFace(shot,sw,"held enlarged "+name);
   g.touch(cancel?GlassInteractionTest.CANCEL:GlassInteractionTest.UP,x,y);GlassInteractionTest.idle(18);GlassInteractionTest.whiteFace(g.screen(),sw,"FIRST "+name);animate(sw,28);RectF end=GlassInteractionTest.rect(sw,"thumb");assertEquals("rest width after settle",r.width(),end.width(),.65*d);assertEquals("rest height after settle",r.height(),end.height(),.65*d);assertEquals(cancel?initial:!initial,sw.isChecked());}
 void check(int w,int h) throws Exception {View decor=g.a.getWindow().getDecorView();decor.measure(View.MeasureSpec.makeMeasureSpec(w,1073741824),View.MeasureSpec.makeMeasureSpec(h,1073741824));decor.layout(0,0,w,h);GlassInteractionTest.idle(60);g.tapTab(3);one(g.a.formatSwitch,true,"on-cancel");one(g.a.bellSwitch,true,"off-cancel");one(g.a.formatSwitch,false,"on-release");one(g.a.formatSwitch,false,"off-release");
   for(AppearancePrefs.Style style:new AppearancePrefs.Style[]{AppearancePrefs.Style.FROSTED,AppearancePrefs.Style.SOLID}){
     g.a.changeAppearance(AppearancePrefs.preset(style),false);GlassInteractionTest.idle(65);one(g.a.formatSwitch,true,style+"-on");one(g.a.bellSwitch,true,style+"-off");}
   g.a.changeAppearance(AppearancePrefs.defaults(),false);GlassInteractionTest.idle(40);}
 @Test public void actualHeldRimGrowsBothAxes390() throws Exception {check(390,844);}
 @Test @Config(qualifiers="en-w432dp-h920dp-port-400dpi") public void actualHeldRimGrowsBothAxes1080() throws Exception {check(1080,2300);}
 // Optional targeted check for a switch-only patch; the full default suite already includes this method.
 @RunWith(RobolectricTestRunner.class) @Config(sdk={32,35},qualifiers="en-w390dp-h844dp-port-mdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
 public static class PreviousDirections { @Test public void switchesOnlyExistingGestures() throws Exception {GlassInteractionTest b=new GlassInteractionTest();try{b.launch();b.actualOpaqueSwitchOpticsAndGestures();}finally{b.close();}}}
}
