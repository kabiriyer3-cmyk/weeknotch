package com.weeknotch.app;

import android.app.*;import android.content.*;import android.graphics.*;import android.os.*;import android.view.*;import android.widget.*;
import java.util.*;import static org.junit.Assert.*;import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.annotation.*;import org.robolectric.*;

/** Phone-size actual-window check of seven lessons, the grey surfaces and live editor actions. */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35}) @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NeutralPlannerVisualTest {
  SubjectShelfVisualTest stage;SubjectPlannerFlowTest g;float d;boolean ru;int background;
  @After public void close(){if(stage!=null)stage.close();}
  static Rect pos(View v){return InAppChromeVisualTest.bounds(v);}
  InAppChromeVisualTest.Surface neutral(Bitmap b,Rect r,String label){return InAppChromeVisualTest.surface(b,r,d,Collections.emptyList(),Collections.emptyList(),label);}
  InAppChromeVisualTest.Surface tone(Bitmap b,View v,String label){return neutral(b,InAppChromeVisualTest.middle(v,d),label);}
  static int V(int c){return Color.green(c);}
  static int delta(int c){return Math.max(Color.red(c),Math.max(Color.green(c),Color.blue(c)))-Math.min(Color.red(c),Math.min(Color.green(c),Color.blue(c)));}
  void action(Bitmap b,View v,String name){
   assertTrue(name+" real accessible action",v.isClickable()&&v.isEnabled()&&v.isShown()&&v.getContentDescription()!=null);
   InAppChromeVisualTest.Surface s=tone(b,v,name);assertTrue(name+" neutral modest contrast against page, not a pale slab: "+s.dom,s.dom>=background+6&&s.dom<=66);assertTrue(name+" white visible label + glyph: "+s.white,s.white>=8);
  }
  Bitmap snap(String name)throws Exception{SubjectPlannerFlowTest.idle(140);return stage.photo(name);}
  static List<Rect> solidSubjectBars(View root,float d,Bitmap img){List<Rect> identifiers=new ArrayList<>();SubjectPlannerFlowTest.find(root,v->{
      if(!(v instanceof ViewGroup)&&v.getClass()==View.class&&v.isShown()&&v.getWidth()<=4*d+1&&v.getHeight()>=15*d&&v.getHeight()<=38*d){Rect r=pos(v);r.inset(-1,-1);identifiers.add(r);}return false;});return identifiers;}
  void screen(int w,int h,boolean russian)throws Exception{
    ru=russian;stage=new SubjectShelfVisualTest();stage.prepare(w,h,ru,true);g=stage.g;d=stage.d;g.go(3);stage.rest();Bitmap ordinary=snap("neutral-reference-settings");background=V(ordinary.getPixel(Math.round(2*d),ordinary.getHeight()/2));assertTrue("read native page background, not a swatch",background>=8&&background<=20);
    String before=ScheduleStore.exportJson(g.rows());g.go(1);stage.rest();View open=g.tag("week-plan");SubjectPlannerFlowTest.ensureVisible(open);Bitmap week=snap("neutral-week-entry");action(week,open,"Week page entrance");
    g.tap(open);g.tap(g.tag("planner-day-1"));Bitmap agenda=snap("neutral-planner-seven");View pr=g.tag("planner-root"),footer=g.tag("planner-add");View scroll=g.tag("planner-scroll");
    Rect full=pos(pr);InAppChromeVisualTest.Surface normal=InAppChromeVisualTest.surface(agenda,full,d,solidSubjectBars(pr,d,agenda),Collections.emptyList(),"whole seven-lesson planner except 3dp subject identifiers");
    assertEquals("actual general planner background matches actual Settings page",background,normal.dom,2);
    int bodyTop=pos(scroll).top,bodyBottom=Math.min(pos(scroll).bottom,pos(footer).top);int previousBottom=bodyTop-1;int safe=0;
    for(int i=0;i<7;i++){View v=g.tag("planner-lesson-l1-"+i);int[] p=SubjectPlannerFlowTest.loc(v);Rect vr=pos(v);Rect visible=new Rect();
       assertTrue("each ordinary lesson fits completely at initial position, no scroll or overlap for "+i+" at "+vr+" in "+bodyTop+"…"+bodyBottom,v.getGlobalVisibleRect(visible)&&visible.height()>=v.getHeight()-1&&vr.top>=bodyTop-1&&vr.bottom<=bodyBottom+1&&vr.top>=previousBottom);
       assertTrue("proper distinct finger-sized lesson rows, incl button not label",vr.height()>=47.6*d&&v.isClickable());previousBottom=vr.bottom;safe++;
       View parent=(View)v.getParent();String content=SubjectPlannerFlowTest.content(parent);String name=(ru?SubjectShelfVisualTest.RU:SubjectShelfVisualTest.EN)[i];assertTrue(name+" readable actual label",content.contains(name));TextView txt=(TextView)SubjectPlannerFlowTest.find(v,k->name.equals(SubjectPlannerFlowTest.label(k)));assertNotNull(txt);assertTrue("name visible/not clipped on phone",txt.getLayout()!=null&&txt.getLayout().getEllipsisCount(0)==0);
    }
    System.out.println("API "+Build.VERSION.SDK_INT+" "+stage.w+"px: "+safe+" genuine visible complete lessons. Last bottom="+previousBottom+" footer="+pos(footer).top);action(agenda,footer,"Add lesson in agenda");InAppChromeVisualTest.actualGlyphs(stage,agenda,new View[]{footer},new String[]{"dock-add"},"Planner day footer");
    InAppChromeVisualTest.Surface yes=tone(agenda,g.tag("planner-day-1"),"Monday selected"),no=tone(agenda,g.tag("planner-day-2"),"Tuesday inactive");assertTrue("selected monochrome chip has both selection and stronger fill with visible white text",g.tag("planner-day-1").isSelected()&&!g.tag("planner-day-2").isSelected()&&yes.dom>no.dom+3&&yes.white>5);
    g.tap(footer);View picked=g.tag("planner-subject-q2");g.tap(picked);Bitmap adding=snap("neutral-planner-add");View active=g.tag("planner-subject-q2");assertTrue(active.isSelected());View av=SubjectShelfVisualTest.avatar(active);assertNotNull(av);
    InAppChromeVisualTest.surface(adding,pos(active),d,Collections.singletonList(pos(av)),Collections.emptyList(),"subject selection excluding its actual avatar");
    action(adding,g.tag("planner-save"),"Add in subject picker");InAppChromeVisualTest.actualGlyphs(stage,adding,new View[]{pr,g.tag("planner-save")},new String[]{"dock-book","dock-add"},"Planner chooser");
    g.onlyDay(1);g.exact(480);assertFalse("actual overlap disables Add",g.tag("planner-save").isEnabled());assertTrue("explains overlap",g.tag("planner-status").isShown());assertEquals(before,ScheduleStore.exportJson(g.rows()));
    g.exact(900);assertTrue(g.tag("planner-save").isEnabled());g.tap(g.tag("planner-save"));ScheduleEngine.Lesson made=g.row(1,900);assertEquals("q2",made.subjectId);String added=ScheduleStore.exportJson(g.rows());
    if(g.decor().findViewWithTag("planner-lesson-"+made.id)==null){ListView day=(ListView)g.tag("planner-scroll");day.setSelection(day.getCount()-1);SubjectPlannerFlowTest.idle(100);}
    g.tap(g.tag("planner-lesson-"+made.id));Bitmap editing=snap("neutral-planner-edit");action(editing,g.tag("planner-save"),"Save in lesson editor");tone(editing,g.tag("planner-room"),"lesson room field");g.tap(g.tag("planner-delete"));assertTrue(g.top() instanceof AlertDialog);g.negative();assertEquals("real cancel does not change occurrences",added,ScheduleStore.exportJson(g.rows()));g.tap(g.tag("planner-delete"));g.positive();assertEquals("successful delete removes precisely the added placement, retains other lessons and subjects",before,ScheduleStore.exportJson(g.rows()));assertEquals(9,SubjectStore.load(g.a).size());
    g.tap(g.tag("planner-day-5"));Bitmap empty=snap("neutral-planner-empty");InAppChromeVisualTest.actualGlyphs(stage,empty,new View[]{g.tag("planner-root")},new String[]{"dock-week"},"Empty planner day");g.tap(g.tag("planner-done"));assertNull(g.top());assertEquals(1,g.a.tab);
  }
  @Test @Config(qualifiers="en-w390dp-h844dp-port-mdpi") public void weekAndPlanner390()throws Exception{screen(390,844,false);}
  @Test @Config(qualifiers="ru-w432dp-h920dp-port-400dpi") public void weekAndPlanner1080()throws Exception{screen(432,920,true);}
}
