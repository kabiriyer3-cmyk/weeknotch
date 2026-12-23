package com.weeknotch.app;

import android.app.*; import android.content.*; import android.graphics.*; import android.os.*; import android.view.*; import android.widget.*;
import java.io.*; import java.util.*; import org.junit.*; import static org.junit.Assert.*; import org.junit.runner.RunWith;
import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.shadows.ShadowToast;

/** PixelCopy on real app-owned dialogs (not a platform permission or SAF window). */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35}) @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class InAppChromeVisualTest {
  SubjectShelfVisualTest stage; SubjectPlannerFlowTest g; MainActivity a; float d;
  void launch(int w,int h,boolean ru){stage=new SubjectShelfVisualTest();stage.prepare(w,h,ru,false);g=stage.g;a=g.a;d=stage.d;}
  @After public void end(){if(stage!=null)stage.close();}
  void physical(View v){
    // No synthetic performItemClick, focus override or delayed callback: exercise the
    // real row consuming the Activity/Dialog window's physical tap.
    if(v.getParent() instanceof ListView){ListView list=(ListView)v.getParent();int[] xy=loc(v),ly=loc(list);int at=list.pointToPosition(xy[0]+v.getWidth()/2-ly[0],xy[1]+v.getHeight()/2-ly[1]);System.out.println("choice tap via Window: row "+v.getTag()+" actual pos="+Arrays.toString(xy)+", native list index="+at+", windowFocus="+v.hasWindowFocus());assertTrue("native hit target has valid list index",at>=0);}
    g.tap(v);SubjectPlannerFlowTest.idle(250);
  }
  static int[] loc(View v){return SubjectPlannerFlowTest.loc(v);}
  static float frac(int c){return Color.alpha(c)/255f;}
  static int delta(int a,int b){int m=Math.abs(Color.alpha(a)-Color.alpha(b));m=Math.max(m,Math.abs(Math.round(Color.red(a)*frac(a))-Math.round(Color.red(b)*frac(b))));m=Math.max(m,Math.abs(Math.round(Color.green(a)*frac(a))-Math.round(Color.green(b)*frac(b))));return Math.max(m,Math.abs(Math.round(Color.blue(a)*frac(a))-Math.round(Color.blue(b)*frac(b))));}
  static class Card { View panel;Bitmap im;int face;Card(View p,Bitmap i,int f){panel=p;im=i;face=f;} }
  // Compare real raster colors, not Drawables. Swatch centers are the only subject
  // colors allowed in these windows. Red is permitted only inside a destructive
  // action/header or an inline error, not in generic informational chrome.
  static class Surface {int dom,dark,white,chromatic,forbidden,samples,maxChroma;Map<Integer,Integer> colors=new HashMap<>();}
  static Rect bounds(View v){int[] p=loc(v);return new Rect(p[0],p[1],p[0]+v.getWidth(),p[1]+v.getHeight());}
  static boolean inside(Rect box,int x,int y){return box!=null&&box.contains(x,y);}
  static Surface surface(Bitmap im,Rect r,float den,List<Rect> colors,List<Rect> reds,String name){
   Rect area=new Rect(r);assertTrue(name+" has an on-screen raster",area.intersect(0,0,im.getWidth(),im.getHeight())&&!area.isEmpty());int skip=Math.max(1,(int)den),w=area.width(),h=area.height();int[] data=new int[w*h];im.getPixels(data,0,w,area.left,area.top,w,h);
   Surface out=new Surface();int[] gray=new int[256];for(int yy=2;yy<h-2;yy+=skip)for(int xx=2;xx<w-2;xx+=skip){
    int x=area.left+xx,y=area.top+yy;boolean exempt=false;for(Rect f:colors)if(inside(f,x,y)){exempt=true;break;}if(exempt)continue;
    int c=data[w*yy+xx];if(Color.alpha(c)<246)continue;int R=Color.red(c),G=Color.green(c),B=Color.blue(c),max=Math.max(R,Math.max(G,B)),min=Math.min(R,Math.min(G,B)),ch=max-min;
    out.samples++;out.maxChroma=Math.max(out.maxChroma,ch);if(ch<=3){gray[(R+G+B)/3]++;if(min>=215)out.white++;if(max<65)out.dark++;continue;}
    out.chromatic++;boolean red=R>G+4 && R>B+4 && Math.abs(G-B)<Math.max(28,(R-Math.min(G,B))*.55);
    if(red){for(Rect f:reds)if(inside(f,x,y)){exempt=true;break;}}if(!exempt){out.forbidden++;int rgb=c&0xffffff;out.colors.put(rgb,out.colors.getOrDefault(rgb,0)+1);}
   }for(int i=1;i<255;i++)if(gray[i]>gray[out.dom])out.dom=i;
   int peak=0,pixel=0;for(Map.Entry<Integer,Integer> e:out.colors.entrySet())if(e.getValue()>peak){peak=e.getValue();pixel=e.getKey();}
   System.out.printf(Locale.ROOT,"API%d %s: %d samples, dominant #%02x ×3, neutral light %d; colour outside swatch/error exceptions %d (%d largest #%06x)%n",Build.VERSION.SDK_INT,name,out.samples,out.dom,out.white,out.forbidden,peak,pixel);
   assertTrue(name+" has measurable rendered pixels",out.samples>18);assertTrue(name+" has unwanted blue/chromatic UI outside semantic colors: "+out.forbidden+"/"+out.samples+" mode #"+Integer.toHexString(pixel),out.forbidden<=Math.max(2,.0002*out.samples));return out;
  }
  static List<Rect> only(Rect... r){return Arrays.asList(r);}
  static List<Rect> exemptions(View tree,String prefix,float radius,float den){
    List<Rect> allowed=new ArrayList<>();SubjectPlannerFlowTest.find(tree,v->{Object tag=v.getTag();if(tag!=null&&tag.toString().startsWith(prefix)&&v.isShown()){Rect b=bounds(v);int x=b.centerX(),y=b.centerY(),q=(int)Math.ceil(radius*den);allowed.add(new Rect(x-q,y-q,x+q+1,y+q+1));}return false;});return allowed;
  }
  static Rect middle(View v,float d){Rect r=bounds(v);int pad=Math.max(1,Math.round(3*d));r.inset(pad,pad);return r;}
  void neutralCard(Bitmap im,View panel,String file){List<Rect> colors=exemptions(panel,"subject-color-",14,d);List<Rect> red=new ArrayList<>();boolean destructive=file.contains("delete-confirm");
    if(destructive){View title=panel.findViewWithTag("wk_dialog_title");red.add(bounds((View)title.getParent()));}
    for(String key:new String[]{destructive?"wk_dialog_positive":"wk_dialog_neutral","subject-error"}){View v=panel.findViewWithTag(key);if(v!=null&&v.isShown())red.add(bounds(v));}
    Surface s=surface(im,bounds(panel),d,colors,red,file);assertTrue(file+": UI is neutral dark not an opaque grey slab",s.dom>=10&&s.dom<=50);
    View pos=panel.findViewWithTag("wk_dialog_positive");if(pos!=null&&!destructive){Surface act=surface(im,middle(pos,d),d,Collections.emptyList(),Collections.emptyList(),file+" positive button");assertTrue("visible neutral, dark action with WHITE label—not a pale fill "+act.dom,act.dom<=64&&act.white>=2);}
  }
  static void actualGlyphs(SubjectShelfVisualTest stage,Bitmap full,View[] holders,String[] names,String phase)throws Exception{
    if(holders.length==0)return;WIcon[] arts=new WIcon[holders.length];for(int i=0;i<arts.length;i++){arts[i]=GlassInteractionTest.named(holders[i],names[i]);assertNotNull(phase+": expected current original vector "+names[i],arts[i]);assertTrue(arts[i].isShown());arts[i].setAlpha(0f);}
    SubjectPlannerFlowTest.idle(25);Bitmap bare=stage.photo(null);for(WIcon a:arts)a.setAlpha(1f);SubjectPlannerFlowTest.idle(25);
    for(int i=0;i<arts.length;i++){Rect r=bounds(arts[i]);int count=0,peak=0;for(int y=Math.max(0,r.top);y<Math.min(full.getHeight(),r.bottom);y++)for(int x=Math.max(0,r.left);x<Math.min(full.getWidth(),r.right);x++){
       int dv=delta(full.getPixel(x,y),bare.getPixel(x,y));if(dv>42)count++;peak=Math.max(peak,dv);}
       assertTrue(phase+": actual window carries a visible "+names[i]+", not generic invisible metadata (n="+count+", peak="+peak+")",count>=9*stage.d*stage.d&&peak>=80);}
  }
  void dialogArt(String file,View panel,Bitmap full)throws Exception{
    View title=panel.findViewWithTag("wk_dialog_title"),heading=(View)title.getParent();
    
    if(file.equals("custom-add-form")||file.equals("custom-edit-form"))actualGlyphs(stage,full,new View[]{heading},new String[]{"dock-book"},file);
  }
  Card card(String file,String expected)throws Exception{
    assertTrue("Actual alert-based window",g.top() instanceof AlertDialog);assertEquals("WeekDialog",g.top().getClass().getSimpleName());View panel=g.tag("wk_dialog_panel");View t=g.tag("wk_dialog_title");assertTrue(t instanceof TextView);assertEquals(expected,((TextView)t).getText().toString());
    SubjectPlannerFlowTest.idle(300);Bitmap on=stage.photo(file);int[] p=loc(panel);int x=p[0],y=p[1],w=panel.getWidth(),h=panel.getHeight();assertTrue("dialog card fits its native window",x>=0&&y>=0&&x+w<=on.getWidth()+1&&y+h<=on.getHeight()+1&&w>=228*d&&h>=88*d);
    // Real and reference readbacks are of the very same dialog Window. Android's
    // separate dialog buffer is either transparent or window-backed near its corners.
    panel.setAlpha(0f);SubjectPlannerFlowTest.idle(25);Bitmap bare=stage.photo(null);panel.setAlpha(1f);SubjectPlannerFlowTest.idle(30);
    int[] hist=new int[256];for(int yy=y+(int)(h*.10);yy<y+h*.90;yy+=Math.max(1,(int)d))for(int xx=x+(int)(w*.05);xx<x+w*.95;xx+=Math.max(1,(int)d)){
      int c=on.getPixel(xx,yy),r=Color.red(c),gg=Color.green(c),b=Color.blue(c);if(Color.alpha(c)>240&&Math.max(r,Math.max(gg,b))-Math.min(r,Math.min(gg,b))<17)hist[(r+gg+b)/3]++;}
    int l=0;for(int u=1;u<255;u++)if(hist[u]>hist[l])l=u;int face=Color.rgb(l,l,l);assertTrue(file+" uses dark neutral Weeknotch face, level "+l,l>=12&&l<=53);
    int k=Math.max(1,Math.round(1.7f*d)),edges=0,centres=0;
    for(int xx:new int[]{x+k,x+w-k-1})for(int yy:new int[]{y+k,y+h-k-1})if(delta(on.getPixel(xx,yy),bare.getPixel(xx,yy))<=5)edges++;
    // The alpha plane or RGB difference at central edge points differentiates
    // a genuinely rounded card from a transparent (or old square) impostor.
    for(int[] s:new int[][]{{x+w/2,y+k},{x+w/2,y+h-k-1},{x+k,y+h/2},{x+w-k-1,y+h/2}}){if(delta(on.getPixel(s[0],s[1]),bare.getPixel(s[0],s[1]))>9)centres++;}
    System.out.printf(Locale.ROOT,"API%d %s card %dx%ddp, face luminance %d, real empty corner count %d/4, full axial sides %d/4%n",Build.VERSION.SDK_INT,file,Math.round(w/d),Math.round(h/d),l,edges,centres);
    assertTrue("Actual transparent rounded corners for "+file,edges==4&&centres>=3);assertTrue("caption high contrast",SubjectShelfVisualTest.contrast(face,((TextView)t).getCurrentTextColor())>5);
    assertTrue("root panel never substitutes for the title's visible text",t.getVisibility()==View.VISIBLE&&((TextView)t).getLayout()!=null);neutralCard(on,panel,file);dialogArt(file,panel,on);return new Card(panel,on,face);
  }
  void clickability(View c,String tag){assertNotNull(c);boolean nativeChoice=(c.getParent() instanceof ListView)&&((ListView)c.getParent()).getOnItemClickListener()!=null;assertTrue(tag+" is an actionable, enabled real button/list item",(c.isClickable()||c.createAccessibilityNodeInfo().isClickable()||nativeChoice)&&c.isEnabled());assertTrue(tag+" finger-sized: "+c.getWidth()+"×"+c.getHeight(),c.getHeight()>=44*d-.51&&c.getWidth()>=44*d-.51);}
  void button(Card c,String t,int which,boolean red){View v=g.tag(t);assertSame("legacy Android button result matches actual custom visible action",((AlertDialog)g.top()).getButton(which),v);clickability(v,t);if(red){int[] p=loc(v);int cnt=0;for(int y=p[1];y<p[1]+v.getHeight();y++)for(int x=p[0];x<p[0]+v.getWidth();x++){int col=c.im.getPixel(x,y);if(Color.red(col)>135&&Color.red(col)-Color.green(col)>36&&Color.red(col)-Color.blue(col)>32)cnt++;}assertTrue("destructive action visibly red in actual native pixels: "+cnt,cnt>=3*d*d);}}
  void quick(){physical(a.add.front.getChildAt(0));assertNotNull(a.quickDialog);}
  void common(int w,int h,boolean ru)throws Exception{
    launch(w,h,ru);quick();ContextSelectorVisualTest.Seen simple=ContextSelectorVisualTest.inspect(stage,a.add.front.getChildAt(0),a.getWindow(),"quick-empty",2,-1,true);View first=g.tag("wk_dialog_item_0");clickability(first,"choice");actualGlyphs(stage,simple.raw,new View[]{first,g.tag("wk_dialog_item_1")},new String[]{"dock-book","dock-week"},"Quick Add no subjects");physical(first);Card edit=card("custom-add-form",ru?"Добавить предмет":"Add subject");button(edit,"wk_dialog_positive",DialogInterface.BUTTON_POSITIVE,false);g.positive();View error=g.tag("subject-error");EditText missing=(EditText)g.tag("subject-title");assertTrue("validation stays in the app form, no stock error tooltip",error.isShown()&&missing.getError()==null&&missing.createAccessibilityNodeInfo().isContentInvalid());assertTrue("editing form still showing, no accidental save",g.top()!=null&&SubjectStore.load(a).isEmpty());stage.photo("custom-inline-validation");g.edit("subject-title",ru?"Физика":"Physics");g.edit("subject-room","D35");g.positive();assertEquals(1,SubjectStore.load(a).size());
    assertNull("successful editor dismisses",g.top());View banner=g.tag("wk_banner");assertTrue("real in-app nonblocking feedback is visible, not OS Toast",banner.isShown()&&!banner.isFocusable());assertTrue("visible saved feedback",SubjectPlannerFlowTest.content(banner).contains(ru?"Предмет добавлен":"Subject added")||SubjectPlannerFlowTest.description(banner).contains(ru?"Предмет добавлен":"Subject added"));assertNull("no duplicate Android system Toast",ShadowToast.getTextOfLatestToast());SubjectPlannerFlowTest.idle(240);Bitmap posted=stage.photo("custom-feedback-banner");Surface notice=surface(posted,middle(banner,d),d,Collections.emptyList(),Collections.emptyList(),"saved feedback banner");assertTrue("non-blocking feedback uses ordinary neutral dark surface",notice.dom<=66);int[] bp=loc(banner),nav=loc(a.nav);assertTrue("banner sits above controls, not on the new glass dock",bp[1]+banner.getHeight()<=nav[1]-2*d&&bp[0]>=0&&bp[0]+banner.getWidth()<=posted.getWidth());assertEquals("screen-reader status announcements, not focus theft",View.ACCESSIBILITY_LIVE_REGION_POLITE,banner.getAccessibilityLiveRegion());
    // While feedback is showing, the user can still work. The reminder/notification channel isn't used for this message.
    String id=SubjectStore.load(a).get(0).id;physical(g.tag("subject-edit-"+id));Card form=card("custom-edit-form",ru?"Изменить предмет":"Edit subject");button(form,"wk_dialog_neutral",DialogInterface.BUTTON_NEUTRAL,true);physical(g.tag("wk_dialog_neutral"));Card remove=card("custom-delete-confirm",ru?"Удалить предмет?":"Delete subject?");button(remove,"wk_dialog_positive",DialogInterface.BUTTON_POSITIVE,true);assertNotNull(g.tag("wk_dialog_message"));g.negative();assertEquals("cancel does not remove a subject",1,SubjectStore.load(a).size());g.negative();
    SubjectPlannerFlowTest.idle(12000);View old=a.getWindow().getDecorView().findViewWithTag("wk_banner");assertTrue("feedback eventually clears",old==null||!old.isShown()||old.getAlpha()<.02);
    g.go(3);View anchor=g.tag("language-setting");physical(anchor);ContextSelectorVisualTest.inspect(stage,anchor,a.getWindow(),"context-language",2,ru?1:0,false);ContextSelectorVisualTest.outside(g);assertEquals(ru?"ru":"en",ScheduleStore.language(a));
    int count=SubjectStore.load(a).size();g.throughPicker(SubjectPlannerFlowTest.oldFile(),ru?"Импорт расписания":"Import schedule");Card imp=card("custom-import-confirm",ru?"Импортировать расписание?":"Import timetable?");button(imp,"wk_dialog_positive",DialogInterface.BUTTON_POSITIVE,false);g.negative();assertEquals(count,SubjectStore.load(a).size());assertEquals(0,g.rows().size());
    g.throughPicker("{not-json",ru?"Импорт расписания":"Import schedule");card("custom-invalid-file",ru?"Ошибка импорта":"Import failed");g.positive();assertEquals(count,SubjectStore.load(a).size());
  }
  @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void compactEnglishDarkSurfacesAndSafeActions()throws Exception{common(390,844,false);}
  @Test @Config(qualifiers="ru-w432dp-h920dp-port-400dpi") public void russian1080DarkSurfacesAndSafeActions()throws Exception{common(432,920,true);}
}
