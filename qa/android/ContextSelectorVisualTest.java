package com.weeknotch.app;

import android.app.*;import android.content.*;import android.graphics.*;import android.os.*;import android.view.*;import android.view.accessibility.*;import android.widget.*;
import java.util.*;import java.io.*;import java.util.concurrent.atomic.AtomicInteger;import static org.junit.Assert.*;import org.junit.*;
import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.*;
/** Real anchor/focus/gesture cases; composites the actual transparent popup window
 * over the actual Activity readback without creating a facsimile of either. */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35}) @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ContextSelectorVisualTest {
  SubjectShelfVisualTest stage;SubjectPlannerFlowTest g;float d;boolean ru;
  @After public void close(){if(stage!=null)stage.close();}
  static Rect screen(View v){int[] p=new int[2];v.getLocationOnScreen(p);return new Rect(p[0],p[1],p[0]+v.getWidth(),p[1]+v.getHeight());}
  static Rect in(View v){return InAppChromeVisualTest.bounds(v);}
  static Bitmap actual(Window target){
    View v=target.getDecorView();Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);AtomicInteger r=new AtomicInteger(-1);
    PixelCopy.request(target,b,r::set,new Handler(Looper.getMainLooper()));SubjectPlannerFlowTest.idle(24);assertEquals(PixelCopy.SUCCESS,r.get());return b;
  }
  static void put(File f,Bitmap bm)throws Exception{f.getParentFile().mkdirs();try(FileOutputStream s=new FileOutputStream(f)){bm.compress(Bitmap.CompressFormat.PNG,100,s);}}
  static void save(SubjectShelfVisualTest sc,Bitmap raw,String file,Window parent)throws Exception{
    String path=System.getProperty("WN_QA_PNG_DIR");if(path==null)return;Window target=sc.a.getWindow();Bitmap frame=actual(target);Rect base=screen(target.getDecorView());Canvas c=new Canvas(frame);
    // If the selector has been opened inside a lesson dialog, composite both genuine native
    // windows in stack order. Respect the lesson window's own (pre-existing) dim amount.
    if(parent!=null&&parent!=target){WindowManager.LayoutParams m=parent.getAttributes();if((m.flags&WindowManager.LayoutParams.FLAG_DIM_BEHIND)!=0&&m.dimAmount>0){c.drawColor(Color.argb(Math.round(255*m.dimAmount),0,0,0));}
      Rect p=screen(parent.getDecorView());Bitmap parentPixels=actual(parent);c.drawBitmap(parentPixels,p.left-base.left,p.top-base.top,null);}
    Rect pos=screen(sc.g.window().getDecorView());c.drawBitmap(raw,pos.left-base.left,pos.top-base.top,null);
    File dir=new File(path,"selector-api"+Build.VERSION.SDK_INT+"-"+sc.w);put(new File(dir,file+".png"),frame);put(new File(dir,file+"-window.png"),raw);
  }
  static class Seen {Rect box,anchor;Bitmap raw;Seen(Rect m,Rect a,Bitmap b){box=m;anchor=a;raw=b;}}
  static Seen inspect(SubjectShelfVisualTest sc,View anchor,Window owner,String key,int rows,int chosen,boolean above)throws Exception{
    SubjectPlannerFlowTest f=sc.g;float d=sc.d;Dialog menu=f.top();assertNotNull(key+": actual selector opened",menu);assertEquals(key,"ContextSelector",menu.getClass().getSimpleName());assertFalse("simple choice should no longer create AlertDialog",menu instanceof AlertDialog);
    View panel=f.tag("wk_selector_panel"),layer=f.tag("wk_selector_layer");
    assertNull("no old/full dialog header",f.decor().findViewWithTag("wk_dialog_title"));assertNull("no giant bottom Cancel action",f.decor().findViewWithTag("wk_dialog_negative"));
    SubjectPlannerFlowTest.idle(above?380:220);Window window=menu.getWindow();WindowManager.LayoutParams lp=window.getAttributes();
    assertTrue("the selector must not dim the page or an existing form",((lp.flags&WindowManager.LayoutParams.FLAG_DIM_BEHIND)==0)||lp.dimAmount<.005f);
    Rect a=screen(anchor),b=screen(panel),s=screen(layer);assertTrue("visible real anchor "+key,a.width()>1&&a.height()>1&&anchor.isShown());
    assertTrue(key+" menu contained in activity viewport: "+b+" in "+s,b.left>=s.left&&b.top>=s.top&&b.right<=s.right&&b.bottom<=s.bottom);
    assertTrue(key+": content width not a screen-wide sheet. "+b.width()/d+"dp in "+s.width()/d,b.width()<s.width()*.88f&&b.width()<=292*d+.8f&&b.width()>=118*d);
    assertTrue(key+": small card with only its real options: "+b.height()/d+"dp",b.height()<=rows*61*d+18*d &&b.height()>=rows*47.7*d);
    int vgap=b.bottom<=a.top?a.top-b.bottom:b.top>=a.bottom?b.top-a.bottom:-1;assertTrue(key+" selector must sit directly next to invoking control, not a generic bottom origin ("+a+" vs "+b+")",vgap>=-1&&vgap<=d*(above?24:13));
    if(above)assertTrue("bottom Add opens above its actual button",b.bottom<=a.top+1);
    int overlap=Math.min(a.right,b.right)-Math.max(a.left,b.left);assertTrue("card overlaps anchor horizontally, not screen-centered",overlap>=Math.min(a.width(),b.width())*.70);
    boolean rtl=anchor.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
    int margin=Math.round(8*d),ideal=above?(a.centerX()>=s.centerX()?a.right-b.width():a.left):(rtl?a.left:a.right-b.width());int expectedLeft=Math.max(s.left+margin,Math.min(ideal,s.right-margin-b.width()));int near=Math.abs(b.left-expectedLeft);assertTrue("logical trailing edge follows actual anchor or nearest safe screen edge. "+a+" => "+b+" wanted "+expectedLeft+" (RTL "+rtl+")",near<=12*d+1);
    List<View> items=new ArrayList<>();int checks=0;for(int i=0;i<rows;i++){
      View v=f.tag("wk_dialog_item_"+i);items.add(v);Rect t=screen(v);AccessibilityNodeInfo node=v.createAccessibilityNodeInfo();assertTrue("real 48dp tap target, visible and untruncated "+key+i+": "+t,t.height()>=48*d-.75&&t.height()<=60*d+.75&&b.contains(t)&&node.isClickable()&&v.isEnabled());
      assertTrue("choice has a readable accessibility label",node.getContentDescription()!=null&&node.getContentDescription().length()>0||node.getText()!=null&&node.getText().length()>0);
      if(chosen>=0){assertTrue("single choice state announced",node.isCheckable());assertEquals("correct current check",i==chosen,node.isChecked());if(node.isChecked())checks++;}
      if(i>0)assertTrue("distinct non-overlapping targets",screen(items.get(i-1)).bottom<=t.top+1);
    }if(chosen>=0){assertEquals(1,checks);int visibleTicks=0;for(int i=0;i<rows;i++){WIcon tick=GlassInteractionTest.named(items.get(i),"check");if(tick!=null&&tick.isShown()){visibleTicks++;assertEquals(chosen,i);}}assertEquals("the single visible tick agrees with the spoken selection",1,visibleTicks);}
    Bitmap raw=actual(window);Rect inside=in(panel);InAppChromeVisualTest.Surface pal=InAppChromeVisualTest.surface(raw,inside,d,Collections.emptyList(),Collections.emptyList(),key+" popup body");assertTrue("dark neutral menu with readable white options",pal.dom<65&&pal.dom>=12&&pal.white>=4);
    // The full-size touch layer is permitted for dismiss-on-outside, but visually it must
    // be transparent. Test actual window pixels well beyond the native elevation shadow.
    Rect ignore=new Rect(inside);if(above){View toggle=f.decor().findViewWithTag("wk_quick_toggle");if(toggle!=null)ignore.union(in(toggle));}ignore.inset(-Math.round(42*d),-Math.round(42*d));int n=0,painted=0,maxA=0;
    for(int y=Math.round(36*d);y<raw.getHeight()-36*d;y+=Math.max(1,(int)(3*d)))for(int x=Math.round(4*d);x<raw.getWidth()-4*d;x+=Math.max(1,(int)(3*d))){
      if(ignore.contains(x,y))continue;n++;int al=Color.alpha(raw.getPixel(x,y));maxA=Math.max(maxA,al);if(al>4)painted++;}
    save(sc,raw,key,owner);assertTrue("outside an elevation shadow the window must not tint the page ("+painted+"/"+n+", maximum alpha "+maxA+")",n>300&&painted<=Math.max(2,n*.0008));
    System.out.printf(Locale.ROOT,"API%d %dpx %s %s anchor=%s menu=%s size=%.1fx%.1fdp items=%d adjacent=%.1fdp sideDiff=%.1fdp outside alpha peak=%d%n",Build.VERSION.SDK_INT,sc.w,key,rtl?"RTL":"LTR",a,b,b.width()/d,b.height()/d,rows,vgap/d,near/d,maxA);return new Seen(b,a,raw);
  }
  static void back(SubjectPlannerFlowTest g,int code){
    Dialog old=g.top();assertNotNull(old);long n=SystemClock.uptimeMillis();Window.Callback key=g.window().getCallback();key.dispatchKeyEvent(new KeyEvent(n,n,KeyEvent.ACTION_DOWN,code,0));key.dispatchKeyEvent(new KeyEvent(n,n+30,KeyEvent.ACTION_UP,code,0));SubjectPlannerFlowTest.idle(old.getWindow().getDecorView().findViewWithTag("wk_quick_toggle")!=null?260:145);assertFalse("real Back/Escape key dismisses only this selector: "+code,old.isShowing());
  }
  static void keystroke(SubjectPlannerFlowTest g,int code){long n=SystemClock.uptimeMillis();Window.Callback key=g.window().getCallback();key.dispatchKeyEvent(new KeyEvent(n,n,KeyEvent.ACTION_DOWN,code,0));key.dispatchKeyEvent(new KeyEvent(n,n+25,KeyEvent.ACTION_UP,code,0));SubjectPlannerFlowTest.idle(150);}
  static void outside(SubjectPlannerFlowTest f){View layer=f.tag("wk_selector_layer"),panel=f.tag("wk_selector_panel");Rect p=in(panel),l=in(layer);int bar=Math.round(45*layer.getResources().getDisplayMetrics().density);float x=l.centerX(),y=p.centerY()>l.centerY()?l.top+bar:l.bottom-bar;
    assertFalse("a true outside coordinate",p.contains((int)x,(int)y));Dialog old=f.top();f.tapAt(x,y);SubjectPlannerFlowTest.idle(220);assertFalse("physical outside tap dismissed selector",old.isShowing());}
  void matrix(int w,int h,boolean rus,boolean forceRtl)throws Exception{
    ru=rus;stage=new SubjectShelfVisualTest();stage.prepare(w,h,ru,true);g=stage.g;d=stage.d;
    if(forceRtl){View decor=g.a.getWindow().getDecorView();decor.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);g.a.root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);decor.requestLayout();SubjectPlannerFlowTest.idle(100);}
    String before=ScheduleStore.exportJson(g.rows());int templates=SubjectStore.load(g.a).size();String lang=ScheduleStore.language(g.a);g.go(2);View add=g.a.add.front.getChildAt(0);assertTrue(add.isClickable());
    g.tap(add);Seen quick=inspect(stage,add,g.a.getWindow(),"quick-add",2,-1,true);InAppChromeVisualTest.actualGlyphs(stage,quick.raw,new View[]{g.tag("wk_dialog_item_0"),g.tag("wk_dialog_item_1")},new String[]{"dock-week","dock-book"},"filled-library quick action");
    Rect otherTab=screen(g.a.nav.getChildAt(1)),overlay=screen(g.window().getDecorView());assertFalse("real Week tab is outside popup",quick.box.contains(otherTab.centerX(),otherTab.centerY()));g.tapAt(otherTab.centerX()-overlay.left,otherTab.centerY()-overlay.top);SubjectPlannerFlowTest.idle(250);assertNull(g.top());assertEquals("dismiss does not click through and change tabs",2,g.a.tab);assertEquals(before,ScheduleStore.exportJson(g.rows()));
    g.tap(add);back(g,KeyEvent.KEYCODE_BACK);assertNull(g.top());g.tap(add);SubjectPlannerFlowTest.idle(330);g.tap(g.tag("wk_dialog_item_0"));SubjectPlannerFlowTest.idle(220);assertNotNull("existing subjects: first action opens real week planner",g.tag("planner-root"));g.tap(g.tag("planner-done"));assertNull(g.top());assertEquals(2,g.a.tab);
    g.tap(add);SubjectPlannerFlowTest.idle(330);g.tap(g.tag("wk_dialog_item_1"));SubjectPlannerFlowTest.idle(220);assertTrue("editing stays an actual app-form dialog, not the small menu",g.top() instanceof AlertDialog&&g.decor().findViewWithTag("wk_dialog_panel")!=null);g.negative();assertEquals(templates,SubjectStore.load(g.a).size());
    g.go(3);View language=g.tag("language-setting");g.tap(language);int selected=ru?1:0;Seen languageCard=inspect(stage,language,g.a.getWindow(),"language",2,selected,false);assertFalse("language isn't anchored to same map location as Add",quick.box.equals(languageCard.box));
    outside(g);assertNull(g.top());assertEquals(lang,ScheduleStore.language(g.a));
    g.tap(language);back(g,KeyEvent.KEYCODE_ESCAPE);assertEquals(lang,ScheduleStore.language(g.a));g.tap(language);g.tap(g.tag("wk_dialog_item_"+selected));assertNull(g.top());assertEquals(lang,ScheduleStore.language(g.a));
    View widgets=g.tag("widgets-setting");
    if(forceRtl){ // A phone user scrolls a row clear of the floating dock before tapping it.
      Rect old=screen(widgets),dock=screen(g.a.nav);g.a.scroll.scrollBy(0,old.centerY()-(dock.top-Math.round(30*d)));SubjectPlannerFlowTest.idle(100);
      assertTrue("native scroll exposes the entire widget row above the floating dock: "+screen(widgets)+" vs "+dock,screen(widgets).bottom<=dock.top);
      System.out.println("320 RTL natural scroll for actual tap: widget before "+old+", visible "+screen(widgets)+", dock "+dock);
    }
    g.tap(widgets);Seen widgetMenu=inspect(stage,widgets,g.a.getWindow(),"home-widgets",2,-1,false);
    if(forceRtl&&stage.h-widgetMenu.anchor.bottom<widgetMenu.box.height()+12*d)assertTrue("near-bottom settings option flips above instead of clipping",widgetMenu.box.bottom<=widgetMenu.anchor.top+1);
    outside(g);assertNull(g.top());if(forceRtl){g.a.scroll.scrollTo(0,0);SubjectPlannerFlowTest.idle(100);}
    // Choosing another language, unlike tapping outside, takes immediate effect and must
    // not write any timetable/widget data. Its changed check is verified after cold reload.
    g.tap(language);View current=g.tag("wk_dialog_item_"+selected),alt=g.tag("wk_dialog_item_"+(1-selected));assertTrue("explicitly move from touch to real Android keyboard focus for this check",current.requestFocusFromTouch()&&current.hasFocus());
    int move=selected==0?KeyEvent.KEYCODE_DPAD_DOWN:KeyEvent.KEYCODE_DPAD_UP,undo=selected==0?KeyEvent.KEYCODE_DPAD_UP:KeyEvent.KEYCODE_DPAD_DOWN;keystroke(g,move);assertTrue("D-pad moves without committing",alt.hasFocus());assertTrue(g.top().isShowing());keystroke(g,undo);assertTrue("reverse arrow restores starting focus",current.hasFocus());keystroke(g,move);keystroke(g,KeyEvent.KEYCODE_ENTER);assertEquals(ru?"en":"ru",ScheduleStore.language(g.a));assertEquals(before,ScheduleStore.exportJson(g.rows()));assertEquals(templates,SubjectStore.load(g.a).size());g.coldStart();stage.a=g.a;g.go(3);language=g.tag("language-setting");g.tap(language);assertTrue("check moves to the saved language",g.tag("wk_dialog_item_"+(1-selected)).createAccessibilityNodeInfo().isChecked());back(g,KeyEvent.KEYCODE_BACK);
  }
  @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void weekdayAnchorsInsideEditingDialogNotBackground()throws Exception{
    stage=new SubjectShelfVisualTest();stage.prepare(390,844,false,true);g=stage.g;d=stage.d;g.go(1);String mon=g.a.dayName(1,false),abbr=g.a.dayName(1,true);
    View monday=SubjectPlannerFlowTest.find(g.a.body,v->v.isClickable()&&SubjectPlannerFlowTest.description(v).startsWith(mon+",")&&SubjectPlannerFlowTest.find(v,q->abbr.equals(SubjectPlannerFlowTest.label(q)))!=null);assertNotNull(monday);g.tap(monday);String before=ScheduleStore.exportJson(g.rows());g.tap(g.text("Algebra"));assertTrue("ordinary lesson form stays open",g.a.editor.isShowing()&&g.a.editor.dlg==g.top());
    Window parent=g.window();View day=(View)g.a.editor.dv.getParent();g.tap(day);inspect(stage,day,parent,"weekday-in-form",5,0,false);outside(g);assertSame("closing selector keeps parent editor alive",g.a.editor.dlg,g.top());assertEquals(1,g.a.editor.day);g.tap(day);g.tap(g.tag("wk_dialog_item_1"));assertEquals("choice updates working draft",2,g.a.editor.day);assertEquals("choice alone does not save schedule",before,ScheduleStore.exportJson(g.rows()));g.tap(g.text("Cancel"));assertNull(g.top());assertEquals(before,ScheduleStore.exportJson(g.rows()));
  }
  @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void native390()throws Exception{matrix(390,844,false,false);}
  @Test @Config(qualifiers="ru-w432dp-h920dp-port-400dpi") public void native1080()throws Exception{matrix(432,920,true,false);}
  @Test @Config(qualifiers="ar-ldrtl-w320dp-h600dp-port-mdpi") public void nativeNarrowRTL()throws Exception{matrix(320,600,false,true);}
}
