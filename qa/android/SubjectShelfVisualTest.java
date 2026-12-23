package com.weeknotch.app;

import android.app.*; import android.content.*; import android.graphics.*; import android.os.*; import android.view.*; import android.widget.*;
import java.io.*; import java.util.*; import org.junit.*; import static org.junit.Assert.*; import org.junit.runner.RunWith;
import org.robolectric.*; import org.robolectric.annotation.*;

/** Real Activity input and HWUI window pixels with an invented, bilingual schedule. */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35}) @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SubjectShelfVisualTest {
  SubjectPlannerFlowTest g; MainActivity a; float d; int w,h;
  static final String[] RU={"Классный час","История","Алгебра","Русский язык","Информатика","Физика","Английский язык","Физкультура","Лунная мастерская"};
  static final String[] EN={"Class meeting","History","Algebra","Russian language","Computer science","Physics","English","Physical Education","Lunar workshop"};
  static final int[] PAL={4,2,0,3,7,5,6,1,7};
  void prepare(int width,int height,boolean ru,boolean full){
    final Context ctx=RuntimeEnvironment.getApplication();d=ctx.getResources().getDisplayMetrics().density;w=Math.round(width*d);h=Math.round(height*d);ScheduleStore.setLanguage(ctx,ru?"ru":"en");
    if(full){String[] names=ru?RU:EN;for(int i=0;i<names.length;i++)SubjectStore.upsert(ctx,new SubjectStore.Subject("q"+i,names[i],i==0?"":"D"+(31+i),45,PAL[i]));
      ArrayList<ScheduleEngine.Lesson> rows=new ArrayList<>();for(int day:new int[]{1,3})for(int i=0;i<7;i++)rows.add(new ScheduleEngine.Lesson("l"+day+"-"+i,day,480+i*60,525+i*60,names[i],"D"+(31+i),"q"+i));ScheduleStore.save(ctx,rows);}
    g=new SubjectPlannerFlowTest(){@Override void launch(){ctl=Robolectric.buildActivity(MainActivity.class).setup().windowFocusChanged(true);a=ctl.get();View v=a.getWindow().getDecorView();v.measure(View.MeasureSpec.makeMeasureSpec(w,1073741824),View.MeasureSpec.makeMeasureSpec(h,1073741824));v.layout(0,0,w,h);idle(110);}};g.app=ctx;g.launch();a=g.a;g.go(2);rest();
  }
  @After public void close(){if(g!=null)g.close();}
  void rest(){try{int x=a.nav.getWidth(),y=a.nav.getHeight();RenderNode n=new RenderNode("test time");n.setPosition(0,0,x,y);for(int i=0;i<27;i++){Thread.sleep(14);SubjectPlannerFlowTest.idle(16);RecordingCanvas c=n.beginRecording();a.nav.draw(c);n.endRecording();}n.discardDisplayList();}catch(InterruptedException e){throw new AssertionError(e);}}
  Bitmap photo(String name)throws Exception{Window target=g.window();View decor=target.getDecorView();Bitmap b=Bitmap.createBitmap(decor.getWidth(),decor.getHeight(),Bitmap.Config.ARGB_8888);java.util.concurrent.atomic.AtomicInteger status=new java.util.concurrent.atomic.AtomicInteger(-1);PixelCopy.request(target,b,status::set,new Handler(Looper.getMainLooper()));SubjectPlannerFlowTest.idle(25);assertEquals("Window PixelCopy",PixelCopy.SUCCESS,status.get());String dir=System.getProperty("WN_QA_PNG_DIR");if(dir!=null&&name!=null){File out=new File(dir,"shelf-api"+Build.VERSION.SDK_INT+"-"+w);out.mkdirs();try(FileOutputStream s=new FileOutputStream(new File(out,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,s);}}return b;}
  static int distance(int a,int b){return Math.max(Math.abs(Color.red(a)-Color.red(b)),Math.max(Math.abs(Color.green(a)-Color.green(b)),Math.abs(Color.blue(a)-Color.blue(b))));}
  static double lin(int n){double c=n/255.;return c<=.04045?c/12.92:Math.pow((c+.055)/1.055,2.4);}
  static double luminance(int c){return .2126*lin(Color.red(c))+.7152*lin(Color.green(c))+.0722*lin(Color.blue(c));}
  static double contrast(int a,int b){double aa=luminance(a),bb=luminance(b);return (Math.max(aa,bb)+.05)/(Math.min(aa,bb)+.05);}
  static int[] loc(View v){return SubjectPlannerFlowTest.loc(v);}
  static View avatar(View row){return SubjectPlannerFlowTest.find(row,v->v.getClass().getSimpleName().equals("SubjectAvatarView"));}
  void placeVisible(View row){if(g.top()==null){int[] p=loc(row),sc=loc(a.scroll);int goal=sc[1]+(int)(a.scroll.getHeight()*.50);a.scroll.scrollBy(0,p[1]+row.getHeight()/2-goal);SubjectPlannerFlowTest.idle(65);}else SubjectPlannerFlowTest.ensureVisible(row);}
  void target(View v,String what){Rect r=new Rect();android.view.accessibility.AccessibilityNodeInfo node=v.createAccessibilityNodeInfo();node.getBoundsInScreen(r);assertTrue(what+" genuine accessible tap target >=48dp, actual "+r+" density "+d,r.width()>=48*d-.75&&r.height()>=48*d-.75&&node.isClickable());assertTrue(what+" has a spoken label",(node.getContentDescription()!=null&&node.getContentDescription().length()>0)||(node.getText()!=null&&node.getText().length()>0));}
  static class Ink {final boolean[] mask=new boolean[36*36];}
  static double iou(Ink a,Ink b){int both=0,either=0;for(int i=0;i<a.mask.length;i++){if(a.mask[i]&&b.mask[i])both++;if(a.mask[i]||b.mask[i])either++;}return both/(double)Math.max(1,either);}
  Ink actualAvatar(View row,String label)throws Exception{
    placeVisible(row);View av=avatar(row);assertNotNull(label+": actual shelf/planner contains a drawn avatar, not the old letter tile",av);
    assertTrue(label+" avatar not an extra unnamed accessibility stop",av.getImportantForAccessibility()==View.IMPORTANT_FOR_ACCESSIBILITY_NO&&!av.isClickable());
    int[] at=loc(av);int aw=av.getWidth(),ah=av.getHeight();assertEquals("equal sides before evaluating ROUND silhouette",aw,ah,1);
    Bitmap on=photo(null);av.setAlpha(0f);SubjectPlannerFlowTest.idle(20);Bitmap off=photo(null);av.setAlpha(1f);SubjectPlannerFlowTest.idle(25);
    int painted=0,nOutside=0,outsideChanged=0,inside=0,insidePaint=0,white=0,corner=0;double worst=25;float radius=Math.min(aw,ah)*.5f;
    int minX=aw,minY=ah,maxX=-1,maxY=-1;
    for(int y=0;y<ah;y++)for(int x=0;x<aw;x++){int wx=at[0]+x,wy=at[1]+y;assertTrue(label+": avatar is fully visible",wx>=0&&wy>=0&&wx<on.getWidth()&&wy<on.getHeight());int c=on.getPixel(wx,wy),b=off.getPixel(wx,wy);boolean different=distance(c,b)>18;double rr=Math.hypot((x+.5-aw*.5)/radius,(y+.5-ah*.5)/radius);
      if(different){painted++;minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);}if(rr>1.045){nOutside++;if(different)outsideChanged++;}if(rr<.89){inside++;if(different)insidePaint++;}if(rr>.78&&rr<.88)worst=Math.min(worst,contrast(Color.WHITE,c));if(rr>.72&&rr<.88&&different)corner++;if(rr<.79&&Math.min(Color.red(c),Math.min(Color.blue(c),Color.green(c)))>218)white++;
    }
    double area=painted/(double)(aw*ah);System.out.printf(Locale.ROOT,"API%d %dpx %s: actual radius %.2fdp, circular area fraction %.4f, outside ink %d/%d, disc interior %.3f, white/min bg contrast %.2f:1, bright glyph pixels %d%n",Build.VERSION.SDK_INT,w,label,(maxX-minX+1)/d/2,area,outsideChanged,nOutside,insidePaint/(double)inside,worst,white);
    assertTrue(label+": no coloured old square corners outside circle",outsideChanged<=Math.max(2,nOutside/140));assertTrue(label+": true filled circle, not outlined ring or inset square",area>.728&&area<.836&&insidePaint>.97*inside);assertTrue(label+": the touch-independent avatar is not too small",(maxX-minX+1)>=34*d&&(maxY-minY+1)>=34*d);
    assertTrue(label+": actual icon/initials have sufficient contrast against the brightest exposed edge/gradient",worst>=4.37);assertTrue(label+": actual bright center glyph, not a featureless colored ball",white>=13*d*d&&white<aw*ah*.31);
    Ink ink=new Ink();for(int y=0;y<36;y++)for(int x=0;x<36;x++){int wx=at[0]+Math.min(aw-1,(int)((x+.5)*aw/36)),wy=at[1]+Math.min(ah-1,(int)((y+.5)*ah/36)),c=on.getPixel(wx,wy);ink.mask[y*36+x]=Math.min(Color.red(c),Math.min(Color.green(c),Color.blue(c)))>=180;}return ink;
  }
  void pureShelf(boolean ru){
    // Global dock stays, but no secondary calendar, duplicated headings or unrelated call to action belongs in this tab.
    String cx=SubjectPlannerFlowTest.content(a.body);assertFalse(cx,cx.contains(ru?"План недели":"Plan week"));assertFalse(cx,cx.contains(ru?"Все предметы":"All subjects"));assertNull(a.body.findViewWithTag("subject-plan"));assertNull(a.body.findViewWithTag("shelf-days"));for(int day=1;day<=5;day++)assertNull(a.body.findViewWithTag("shelf-day-"+day));
    int[] count={0};SubjectPlannerFlowTest.find(a.header,v->{if(v.isClickable()&&v.isShown())count[0]++;return false;});assertEquals("the single header add replaces the previous second overflow",1,count[0]);View add=g.tag("subject-add");target(add,"one real Add subject action");assertTrue("add belongs to the title strip",loc(add)[1]+add.getHeight()<=loc(a.header)[1]+a.header.getHeight()+1);assertTrue(SubjectPlannerFlowTest.content(a.header).contains(ru?"Предметы":"Subjects"));
  }
  void checkHierarchy(Bitmap im,boolean ru){
    pureShelf(ru);View row=g.tag("subject-q0");int first=loc(row)[1],end=loc(a.header)[1]+a.header.getHeight();
    assertTrue("the library now begins immediately below the title: only "+(first-end)/d+"dp to first row",(first-end)/d>=-1.1&&(first-end)/d<=23);
    for(int i=0;i<3;i++){View rr=g.tag("subject-q"+i),menu=g.tag("subject-edit-q"+i);target(rr,"subject hit area");target(menu,"subject independent menu");int[] r=loc(rr),me=loc(menu);assertTrue("ellipsis does not overlap subject's own action",r[0]+rr.getWidth()<=me[0]+1);
        String title=(ru?RU:EN)[i];TextView name=(TextView)SubjectPlannerFlowTest.find(rr,v->title.equals(SubjectPlannerFlowTest.label(v)));assertNotNull(name);assertTrue("regular title fully fits "+title,name.getLayout()!=null&&name.getLayout().getEllipsisCount(0)==0);
        View av=avatar(rr);assertNotNull(av);assertTrue("title aligned beside rather than over avatar",loc(name)[0]>=loc(av)[0]+av.getWidth()+6*d);
        int bg=im.getPixel(Math.max(0,Math.round(r[0]+d)),r[1]+rr.getHeight()/2);assertTrue("high-contrast primary label",contrast(bg,name.getCurrentTextColor())>6.0);
        TextView detail=(TextView)SubjectPlannerFlowTest.find(rr,v->v instanceof TextView&&!SubjectPlannerFlowTest.label(v).equals(title)&&!SubjectPlannerFlowTest.label(v).isEmpty());assertNotNull("metadata visible",detail);assertTrue("readable room/duration on actual row background",contrast(bg,detail.getCurrentTextColor())>=4.45);
    }
  }
  void render(int width,int height,boolean ru)throws Exception{prepare(width,height,ru,true);Bitmap normal=photo(ru?"subjects-week-ru":"subjects-week-en");checkHierarchy(normal,ru);Ink hist=actualAvatar(g.tag("subject-q1"),"History"),math=actualAvatar(g.tag("subject-q2"),"Mathematics"),phys=actualAvatar(g.tag("subject-q5"),"Physics"),fallback=actualAvatar(g.tag("subject-q8"),"Custom monogram");for(Ink[] p:new Ink[][]{{hist,math},{math,phys},{phys,fallback},{hist,fallback}})assertTrue("different subjects have different genuine white glyphs, not just recolouring one asset",iou(p[0],p[1])<.84);}
  @Test @Config(qualifiers="ru-w390dp-h844dp-port-mdpi") public void savedSchoolAbbreviationsWorkWithoutRenaming()throws Exception{
    prepare(390,844,true,false);String[] names={"РОВ","История","Алгебра","Русский","Инф.","Физика","Англ.","Физ-ра"};String[] kinds={"MEETING","HISTORY","MATH","RUSSIAN","COMPUTING","PHYSICS","ENGLISH","SPORT"};
    for(int i=0;i<names.length;i++)SubjectStore.upsert(a,new SubjectStore.Subject("q"+i,names[i],i==0?"":"D"+(31+i),45,PAL[i]));ArrayList<ScheduleEngine.Lesson> rows=new ArrayList<>();for(int day:new int[]{1,3})for(int n=0;n<7;n++)rows.add(new ScheduleEngine.Lesson("short-"+day+"-"+n,day,480+60*n,525+60*n,names[n],"D"+(31+n),"q"+n));ScheduleStore.save(a,rows);a.onScheduleEdited();SubjectPlannerFlowTest.idle(80);rest();photo("subject-abbreviations-ru");
    for(int i=0;i<names.length;i++){View v=avatar(g.tag("subject-q"+i));assertNotNull(v);assertEquals("original saved abbreviated title picks its actual pictogram, no awkward rename",kinds[i],String.valueOf(GlassInteractionTest.field(v,"kind")));}
    Ink chat=actualAvatar(g.tag("subject-q0"),"РОВ / discussion"),code=actualAvatar(g.tag("subject-q4"),"Инф. / computing");assertTrue("two genuine distinct pictograms override the old initials",iou(chat,code)<.8);
  }
  @Test @Config(qualifiers="en-w360dp-h720dp-port-mdpi") public void trueShelfActionsAndSharedPlannerIdentity()throws Exception{
    prepare(360,720,false,false);assertTrue(SubjectStore.load(a).isEmpty());assertTrue(g.rows().isEmpty());pureShelf(false);photo("empty-en-compact");
    String subject=g.addSubject("Physics","R-14","42");assertEquals(1,SubjectStore.load(a).size());assertEquals("R-14",SubjectStore.load(a).get(0).room);
    pureShelf(false);View row=g.tag("subject-"+subject);Ink shelf=actualAvatar(row,"Physics in shelf");g.tap(row);
    assertTrue("tapping a subject opens its editor, not week planning",g.top() instanceof AlertDialog);assertEquals("Physics",((EditText)g.tag("subject-title")).getText().toString());assertNull(g.decor().findViewWithTag("planner-root"));g.negative();assertTrue(g.rows().isEmpty());
    g.tap(a.add.front.getChildAt(0));g.tap(g.tag("wk_dialog_item_0"));assertNotNull("global + retains planner entry",g.tag("planner-root"));g.tap(g.tag("planner-done"));assertEquals(2,a.tab);
    g.go(1);g.tap(g.tag("week-plan"));assertNotNull("Week keeps explicit planner entry",g.tag("planner-root"));g.addForm(subject);View plannerRow=g.tag("planner-subject-"+subject);assertTrue(plannerRow.isSelected());
    Ink planner=actualAvatar(plannerRow,"Physics in planner");double shared=iou(shelf,planner);System.out.println("Actual familiar Physics pictogram, shelf/planner normalized visible-ink IoU="+shared);assertTrue("same visible subject glyph across shelf and planner",shared>.58);photo("shared-planner-physics");
    g.onlyDay(2);g.tap(g.tag("planner-save"));assertEquals(1,g.rows().size());ScheduleEngine.Lesson made=g.rows().get(0);assertEquals(2,made.day);assertEquals(42,made.end-made.start);g.tap(g.tag("planner-done"));String original=ScheduleStore.exportJson(g.rows());g.go(2);pureShelf(false);
    String more="subject-edit-"+subject;g.tap(g.tag(more));assertTrue("overflow action opens the template editor without editing the schedule",g.top() instanceof AlertDialog);g.edit("subject-title","Algebra");g.edit("subject-room","R-22");g.positive();assertEquals("Algebra",SubjectStore.load(a).get(0).title);assertEquals("existing scheduled Physics does not change from library edit",original,ScheduleStore.exportJson(g.rows()));
    g.tap(g.tag(more));g.tap(((AlertDialog)g.top()).getButton(DialogInterface.BUTTON_NEUTRAL));assertTrue("explicit delete confirmation discusses existing placements",SubjectPlannerFlowTest.content(g.decor()).contains("Lessons already on your timetable will stay"));g.negative();assertEquals(1,SubjectStore.load(a).size());assertEquals(original,ScheduleStore.exportJson(g.rows()));
    // Cancel confirmation returns to the editor: its own negative button exits without touching data.
    if(g.top()!=null)g.negative();g.tap(g.tag(more));g.tap(((AlertDialog)g.top()).getButton(DialogInterface.BUTTON_NEUTRAL));g.positive();assertTrue(SubjectStore.load(a).isEmpty());assertEquals(original,ScheduleStore.exportJson(g.rows()));assertEquals(2,a.tab);
    String title="Lunar workshop for independent observations, instrument design, photography and stargazing";String id=g.addSubject(title,"North research annex with a long room description","45");View longRow=g.tag("subject-"+id);
    TextView titleView=(TextView)SubjectPlannerFlowTest.find(longRow,v->title.equals(SubjectPlannerFlowTest.label(v)));assertNotNull(titleView);assertTrue("long title is ellipsized rather than clipped into the menu",titleView.getLayout()!=null&&titleView.getLayout().getEllipsisCount(0)>0);assertTrue("full long title still spoken",longRow.getContentDescription().toString().contains(title));assertEquals(original,ScheduleStore.exportJson(g.rows()));photo("long-custom-subject-compact");
  }
  @Test @Config(qualifiers="en-w360dp-h800dp-port-mdpi") public void english360()throws Exception{render(360,800,false);}
  @Test @Config(qualifiers="ru-w390dp-h844dp-port-mdpi") public void russian390()throws Exception{render(390,844,true);}
  @Test @Config(qualifiers="ru-w432dp-h920dp-port-400dpi") public void native1080()throws Exception{render(432,920,true);}
}
