package com.weeknotch.app;

import android.content.*;import android.graphics.*;import android.os.*;import android.view.*;import android.view.accessibility.*;import java.util.*;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Actual raster of the native dock, not a separately constructed icon contact sheet.
 * Dual-density measurements of occupied weight, actual negative detail and touch actions. */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35}) @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NavGlyphFamilyTest {
 DockGeometryTest d;
 static final String[] KEYS={"dock-clock","dock-week","dock-book","dock-gear","dock-add"};
 static final String[] LABEL={"Today","Week","Subjects","Settings","Add to timetable"};
 @After public void cleanup(){if(d!=null)d.cleanup();}
 static int light(int p){return Math.min(Color.red(p),Math.min(Color.green(p),Color.blue(p)));}
 static class Ink {
  final int side;final boolean[] m;int count,l,t,r=-1,b=-1,peak;double mx,my;
  Ink(Bitmap im,int cx,int cy,int rad){side=rad*2+1;m=new boolean[side*side];l=t=side;
    for(int y=0;y<side;y++)for(int x=0;x<side;x++){int lum=light(im.getPixel(cx+x-rad,cy+y-rad));peak=Math.max(peak,lum);if(lum<146)continue;m[y*side+x]=true;count++;l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);mx+=x-rad;my+=y-rad;}if(count>0){mx/=count;my/=count;}}
  double iou(Ink other,int shift){double best=0;for(int dx=-shift;dx<=shift;dx++)for(int dy=-shift;dy<=shift;dy++){int both=0,either=0;
    for(int y=0;y<side;y++)for(int x=0;x<side;x++){boolean b=m[y*side+x],o=x+dx>=0&&y+dy>=0&&x+dx<side&&y+dy<side&&other.m[(y+dy)*side+x+dx];if(b||o)either++;if(b&&o)both++;}best=Math.max(best,both/(double)Math.max(1,either));}return best;}
 }
 void screen(int w,int h)throws Exception{
  d=new DockGeometryTest();d.launch(w,h);d.frames(12);MainActivity a=d.a;WIcon[] ico=(WIcon[])GlassInteractionTest.field(a.nav,"icons");WIcon plus=GlassInteractionTest.findIcon(a.add);assertNotNull(plus);
  assertEquals(KEYS[4],plus.name);float den=d.den;int radius=Math.round(13.5f*den);
  Ink[][] forms=new Ink[4][2];double[] off=new double[4],on=new double[4];
  for(int s=0;s<4;s++){if(s!=a.tab)d.choose(s);d.frames(5);Bitmap im=d.snap("native-tabs-"+s);
   for(int i=0;i<5;i++){
    WIcon iv=i<4?ico[i]:plus;View hit=i<4?a.nav.getChildAt(i):a.add.front.getChildAt(0);assertEquals(KEYS[i],iv.name);assertEquals(26f,iv.size,0f);
    if(i<4){android.widget.TextView label=(android.widget.TextView)((ViewGroup)hit).getChildAt(1);
      assertEquals(LABEL[i],label.getText().toString());
      assertTrue("the resized glyph stays above its caption",(iv.getHeight()+iv.size*den)*.5f<=label.getTop()+.5f);
      assertTrue("label fits",label.getLayout()!=null&&label.getLayout().getEllipsisCount(0)==0);
    }
    AccessibilityNodeInfo node=hit.createAccessibilityNodeInfo();assertTrue("visible target speaks independent action "+i,node.getContentDescription()!=null&&node.getContentDescription().toString().contains(LABEL[i])&&node.isClickable());
    Rect q=new Rect();node.getBoundsInScreen(q);assertTrue("touch target, not visual icon, is at least 48×48dp: "+q,q.width()>=48*den-.6f&&q.height()>=48*den-.6f);
    if(i<4)assertTrue("one selected tab, no false states",node.isCheckable()&&node.isChecked()==(i==s));else assertFalse(node.isCheckable());
    int[] offxy=DockGeometryTest.loc(iv);int cx=offxy[0]+iv.getWidth()/2,cy=offxy[1]+iv.getHeight()/2-d.roi.top;
    Ink ink=new Ink(im,cx,cy,radius);float ww=(ink.r+1-ink.l)/den,hh=(ink.b+1-ink.t)/den;double weight=ink.count/(den*den);
    assertTrue(KEYS[i]+" visible well-sized silhouette: "+ww+"×"+hh+"dp",ww>=14.0&&hh>=13.0&&ww<=24.5&&hh<=24.5);
    assertTrue(KEYS[i]+" readable neutral light, not a muddy fall-through",ink.peak>=222);
    assertTrue(KEYS[i]+" not off-centre within the slot",Math.abs(ink.mx)<1.9*den&&Math.abs(ink.my)<2.05*den);
    if(i<4){int f=i==s?1:0;if(forms[i][f]!=null)assertTrue("inactive icon does not change or light up on another tab",forms[i][f].iou(ink,0)>.92);
      forms[i][f]=ink;if(f==1){assertTrue("solid white in-the-lens face for "+KEYS[i],ink.peak>=249);on[i]=weight;}else off[i]=weight;}
    System.out.printf(Locale.ROOT,"API%d %dpx tab=%d %s %s %.1f×%.1fdp ink %.1fdp² center %.2f/%.2fdp peak %d%n",Build.VERSION.SDK_INT,d.wp,s,KEYS[i],s==i?"SELECTED":"outline",ww,hh,weight,ink.mx/den,ink.my/den,ink.peak);
   }
  }
  double omin=Double.MAX_VALUE,omax=0,nmin=Double.MAX_VALUE,nmax=0;
  for(int i=0;i<4;i++){double gain=on[i]/off[i];System.out.printf(Locale.ROOT,"API%d %dpx selected/unselected weight for %s: %.2f – actual native masks, IoU %.3f%n",Build.VERSION.SDK_INT,d.wp,KEYS[i],gain,forms[i][1].iou(forms[i][0],Math.max(1,Math.round(den*.5f))));
   assertTrue("genuine filled silhouette and readable outline, not the same art with a different tint: "+KEYS[i]+" gain="+gain,gain>1.17&&gain<4.2&&forms[i][1].iou(forms[i][0],1)<.84);
   omin=Math.min(omin,off[i]);omax=Math.max(omax,off[i]);nmin=Math.min(nmin,on[i]);nmax=Math.max(nmax,on[i]);}
  assertTrue("even outlined optical weight: "+Arrays.toString(off),omax/omin<1.78);assertTrue("even filled optical weight: "+Arrays.toString(on),nmax/nmin<1.92);
  int[] n=DockGeometryTest.loc(a.nav);float y=n[1]+a.nav.getHeight()*.5f;d.touch(0,d.xc(3),y);d.touch(2,d.xc(2),y);d.frames(19);Bitmap dragged=d.snap("native-preview-book");assertEquals("drag preview is not a premature page change",3,a.tab);
  for(int i=0;i<4;i++){int[] xy=DockGeometryTest.loc(ico[i]);Ink opt=new Ink(dragged,xy[0]+ico[i].getWidth()/2,xy[1]+ico[i].getHeight()/2-d.roi.top,radius);double yes=opt.iou(forms[i][i==2?1:0],Math.max(1,Math.round(den))),no=opt.iou(forms[i][i==2?0:1],Math.max(1,Math.round(den)));assertTrue(KEYS[i]+": preview follows the lens, expected actual mask "+yes+" other "+no,yes>.60&&yes>no+.025);}
  d.touch(3,d.xc(2),y);d.frames(31);assertEquals(3,a.tab);Bitmap cancel=d.snap("native-cancel-settings");for(int i=0;i<4;i++){int[] xy=DockGeometryTest.loc(ico[i]);Ink opt=new Ink(cancel,xy[0]+ico[i].getWidth()/2,xy[1]+ico[i].getHeight()/2-d.roi.top,radius);assertTrue("Cancel restores correct visible geometry, no double selection",opt.iou(forms[i][i==3?1:0],1)>.88);}
  d.touch(0,d.xc(3),y);d.touch(2,d.xc(1),y);d.frames(8);
  assertEquals(1,((Integer)GlassInteractionTest.field(a.nav,"filledSlot")).intValue());
  d.touch(1,d.xc(1),n[1]-40*den);
  assertEquals("rejected release restores the original highlight immediately",3,((Integer)GlassInteractionTest.field(a.nav,"filledSlot")).intValue());
  d.frames(1);
  assertEquals("rejected release drops the glass on the very next frame",Boolean.FALSE,GlassInteractionTest.field(a.nav,"drewGlass"));
  d.frames(25);assertEquals(3,a.tab);
  int[] p=DockGeometryTest.loc(a.add);float x=p[0]+a.add.getWidth()*.5f;d.touch(0,x,y);DockGeometryTest.idle(18);d.touch(1,x,y);DockGeometryTest.idle(65);assertTrue("separate Add opens an actual chooser without activating a tab",a.quickDialog.isShowing()&&a.tab==3);a.quickDialog.dismiss();
 }
 @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void liveIconsAt390dp()throws Exception{screen(390,844);}
 @Test @Config(qualifiers="en-w432dp-h920dp-port-400dpi") public void liveIconsAt1080px()throws Exception{screen(432,920);}
}
