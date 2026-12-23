package com.weeknotch.app;

import android.app.*; import android.appwidget.*; import android.content.*; import android.graphics.*; import android.net.Uri;
import android.os.*; import android.view.*; import android.widget.*;
import java.io.*; import java.nio.charset.StandardCharsets; import java.time.Duration; import java.util.*;
import org.junit.*; import static org.junit.Assert.*; import org.junit.runner.RunWith;
import org.robolectric.*; import org.robolectric.android.controller.ActivityController; import org.robolectric.annotation.*; import org.robolectric.shadows.*; import org.robolectric.util.ReflectionHelpers;

/** End-to-end subject library / planner through the packaged Activity's real forms, a real Android startDragAndDrop
 * and negotiated framework DragEvents. The headless window service records but does not route drag events, so the
 * test routes them through the actual dialog decor, with the ClipData + localState the source registered itself. */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35},qualifiers="en-w390dp-h844dp-port-mdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SubjectPlannerFlowTest {
 MainActivity a; ActivityController<MainActivity> ctl; Context app; final int W=390,H=844;
 static void idle(int ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));}
 @Before public void fresh(){app=RuntimeEnvironment.getApplication();assertTrue("new installation has no imported data",app.getSharedPreferences("weeknotch_v1",0).getAll().isEmpty());launch();}
 void launch(){ctl=Robolectric.buildActivity(MainActivity.class).setup().windowFocusChanged(true);a=ctl.get();View v=a.getWindow().getDecorView();v.measure(View.MeasureSpec.makeMeasureSpec(W,1073741824),View.MeasureSpec.makeMeasureSpec(H,1073741824));v.layout(0,0,W,H);idle(110);}
 @After public void close(){if(app!=null){ShadowAppWidgetManager wm=Shadows.shadowOf(AppWidgetManager.getInstance(app));for(int id:new int[]{71,72})wm.bindAppWidgetId(id,new ComponentName(app.getPackageName(),"unused.TestHostRemovedWidget"));WidgetProvider.refresh(app);idle(10);}if(ctl!=null&&!a.isDestroyed())ctl.pause().stop().destroy();}
 Dialog top(){List<Dialog> ds=ShadowDialog.getShownDialogs();for(int i=ds.size()-1;i>=0;i--)if(ds.get(i).isShowing())return ds.get(i);return null;}
 Window window(){Dialog dialog=top();return dialog!=null?dialog.getWindow():a.getWindow();} View decor(){return window().getDecorView();}
 interface Pred{boolean matches(View v);} static View find(View v,Pred p){if(p.matches(v))return v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View t=find(g.getChildAt(i),p);if(t!=null)return t;}}return null;}
 static String label(View v){return v instanceof TextView?String.valueOf(((TextView)v).getText()):"";} static String description(View v){return String.valueOf(v.getContentDescription());}
 View tag(String key){View v=decor().findViewWithTag(key);assertNotNull("no view with tag "+key+"; actual screen: "+content(decor()),v);return v;}
 View text(String value){View v=find(decor(),q->value.equals(label(q))||value.equals(description(q)));assertNotNull("text not found: "+value+"; actual screen: "+content(decor()),v);return v;}
 static String content(View v){StringBuilder s=new StringBuilder();find(v,q->{if(q.getVisibility()==View.VISIBLE&&!label(q).isEmpty())s.append(label(q)).append(" | ");return false;});return s.toString();}
 static int[] loc(View v){int[] p=new int[2];v.getLocationInWindow(p);return p;}
 static void ensureVisible(View v){v.requestRectangleOnScreen(new Rect(0,0,Math.max(1,v.getWidth()),Math.max(1,v.getHeight())),true);idle(70);}
 long down; void point(int action,float x,float y){long now=SystemClock.uptimeMillis();if(action==MotionEvent.ACTION_DOWN)down=now;MotionEvent e=MotionEvent.obtain(down,now,action,x,y,0);try{Window.Callback c=window().getCallback();boolean ok=c.dispatchTouchEvent(e);if(action==MotionEvent.ACTION_DOWN)assertTrue("DOWN must reach an actual window at "+x+","+y,ok);}finally{e.recycle();}}
 void tapAt(float x,float y){Dialog prior=top();point(MotionEvent.ACTION_DOWN,x,y);idle(24);point(MotionEvent.ACTION_UP,x,y);idle(prior instanceof ContextSelector?220:110);}
 void tap(View v){ensureVisible(v);int[] p=loc(v);assertTrue("tap target has area: "+v,v.getWidth()>1&&v.getHeight()>1);tapAt(p[0]+v.getWidth()*.5f,p[1]+v.getHeight()*.5f);}
 void go(int n){assertNull("must have closed dialog before navigation",top());int[] p=loc(a.nav);tapAt(p[0]+a.nav.getWidth()*(n+.5f)/4,p[1]+a.nav.getHeight()*.5f);assertEquals(n,a.tab);}
 void edit(String key,String val){View v=tag(key);assertTrue("editable field for "+key,v instanceof EditText);((EditText)v).setText(val);}
 void positive(){assertTrue("actual confirmation expected",top() instanceof AlertDialog);tap(((AlertDialog)top()).getButton(DialogInterface.BUTTON_POSITIVE));}
 String addSubject(String title,String room,String duration){tap(tag("subject-add"));edit("subject-title",title);edit("subject-room",room);edit("subject-duration",duration);positive();View item=find(decor(),v->v.getTag() instanceof String&&((String)v.getTag()).startsWith("subject-")&&find(v,q->title.equals(label(q)))!=null&&v.getContentDescription()!=null&&description(v).toLowerCase(Locale.ROOT).contains(title.toLowerCase(Locale.ROOT)));assertNotNull("saved subject listed, not merely present in prefs: "+content(decor()),item);return item.getTag().toString().substring("subject-".length());}
 List<ScheduleEngine.Lesson> rows(){return ScheduleStore.load(a);} ScheduleEngine.Lesson row(int day,int start){for(ScheduleEngine.Lesson l:rows())if(l.day==day&&l.start==start)return l;fail("no lesson at ISO day "+day+", minute "+start+": "+rows());return null;}
 void assertRow(ScheduleEngine.Lesson l,String title,String room,int duration){assertEquals(title,l.title);assertEquals(room,l.room);assertEquals(duration,l.end-l.start);}
 void negative(){assertTrue(top() instanceof AlertDialog);tap(((AlertDialog)top()).getButton(DialogInterface.BUTTON_NEGATIVE));}
 @Test public void allQuickMenuPosesStayClearOfNeighbouringRail(){
   QuickMorph morph=new QuickMorph();Region bound=new Region(0,0,1800,2300),shape=new Region(),intersection=new Region();
   for(float d:new float[]{1f,2.5f})for(int gapDp:new int[]{6,12})for(boolean mirror:new boolean[]{false,true}){
     int d52=Math.round(52*d),gap=Math.round(gapDp*d),right=mirror?Math.round(70*d):Math.round(390*d);
     Rect add=new Rect(right-d52,Math.round(585*d),right,Math.round(585*d)+d52);
     for(int panelDp:new int[]{178,224,310}){float pw=panelDp*d,edge=mirror?add.left:add.right;
       RectF menu=new RectF(mirror?edge:edge-pw,add.top-109*d,mirror?edge+pw:edge,add.top-5*d);
       Rect other=mirror?new Rect(add.right+gap,add.top,Math.round(680*d),add.bottom):new Rect(0,add.top,add.left-gap,add.bottom);
       for(int n=0;n<=120;n++){morph.build(add,menu,n/120f,d,gap);shape.setPath(morph.path,bound);assertTrue("same source centre throughout morph",shape.contains(add.centerX(),add.centerY()));
         intersection.set(shape);intersection.op(other,Region.Op.INTERSECT);if(!intersection.isEmpty())fail("shape crossed independently interactive rail at phase "+n+"/120 width="+panelDp+" gap="+gapDp+" mirror="+mirror+": "+intersection.getBounds());}
     }
   }
 }
 void nativeKey(int code){long t=SystemClock.uptimeMillis();Window.Callback win=window().getCallback();win.dispatchKeyEvent(new KeyEvent(t,t,KeyEvent.ACTION_DOWN,code,0));win.dispatchKeyEvent(new KeyEvent(t,t+25,KeyEvent.ACTION_UP,code,0));idle(210);}
 void landscapeViewport(){View decor=a.getWindow().getDecorView();int w=720,h=360;decor.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));decor.layout(0,0,w,h);idle(110);}
 @Test @Config(qualifiers="en-w720dp-h360dp-land-mdpi") public void contextSelectorsLandscapeKeyboardAndRecreation(){
   landscapeViewport();go(3);tap(tag("language-setting"));assertTrue(top() instanceof ContextSelector);View panel=tag("wk_selector_panel"),layer=tag("wk_selector_layer");
   assertTrue("real landscape window",layer.getWidth()>layer.getHeight());int[] p=loc(panel),q=loc(layer);
   assertTrue("compact menu is fully inside this short window, not a bottom sheet",panel.getWidth()<=190&&p[0]>=q[0]&&p[1]>=q[1]&&p[1]+panel.getHeight()<=q[1]+layer.getHeight());
   nativeKey(KeyEvent.KEYCODE_DPAD_DOWN);nativeKey(KeyEvent.KEYCODE_DPAD_DOWN);assertTrue("physical DPAD focuses the next option without committing it",tag("wk_dialog_item_1").isFocused());assertEquals("en",ScheduleStore.language(a));
   nativeKey(KeyEvent.KEYCODE_ESCAPE);assertNull(top());assertEquals("en",ScheduleStore.language(a));
   tap(tag("language-setting"));Dialog first=top();ctl.recreate();a=ctl.get();ctl.windowFocusChanged(true);landscapeViewport();assertFalse("old owner window does not leak or commit",first.isShowing());assertNull(top());assertEquals("en",ScheduleStore.language(a));assertEquals(3,a.tab);
   tap(tag("language-setting"));nativeKey(KeyEvent.KEYCODE_DPAD_DOWN);nativeKey(KeyEvent.KEYCODE_DPAD_DOWN);nativeKey(KeyEvent.KEYCODE_ENTER);assertEquals("ru",ScheduleStore.language(a));assertNull(top());assertTrue(rows().isEmpty());
 }
 NumberPicker wheel(String key){assertTrue("Weeknotch uses its own dialog, not the OS clock",top() instanceof AlertDialog && !(top() instanceof TimePickerDialog));assertNotNull(tag("lesson_time_wheels"));View v=tag(key);assertTrue(v instanceof NumberPicker);return (NumberPicker)v;}
 void selectNumber(NumberPicker p,int n){Bundle b=new Bundle();b.putFloat(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,n);assertTrue("wheel exposes a real set-progress accessibility action",p.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(),b));assertEquals(n,p.getValue());}
 void wheelValues(int hour,int minute){selectNumber(wheel("lesson_time_hours"),hour);selectNumber(wheel("lesson_time_minutes"),minute);}
 void exact(int minute){tap(tag("planner-exact-time"));wheelValues(minute/60,minute%60);positive();}
 void onlyDay(int ISO){View d=tag("planner-day-"+ISO);if(!d.isSelected())tap(d);for(int i=1;i<=5;i++)if(i!=ISO&&tag("planner-day-"+i).isSelected())tap(tag("planner-day-"+i));assertTrue(tag("planner-day-"+ISO).isSelected());}
 void addForm(String id){tap(tag("planner-add"));View subject=decor().findViewWithTag("planner-subject-"+id);if(subject!=null)tap(subject);assertNotNull(tag("planner-save"));}
 void gesturesChangeWheel(NumberPicker wheel){
   ensureVisible(wheel);int[] p=loc(wheel);int h=wheel.getHeight(),initial=wheel.getValue();float x=p[0]+wheel.getWidth()*.5f,y=p[1]+h*.76f;
   point(MotionEvent.ACTION_DOWN,x,y);idle(34);
   for(int i=1;i<=5;i++){point(MotionEvent.ACTION_MOVE,x,y-i*h*.098f);idle(34);}
   point(MotionEvent.ACTION_UP,x,y-h*.49f);
   for(int i=0;i<80;i++){idle(18);wheel.computeScroll();}
   assertNotEquals("a real drag across the digits must scroll to a new snapped value",initial,wheel.getValue());
   int settled=wheel.getValue();idle(400);wheel.computeScroll();assertEquals("wheel settled at an integer",settled,wheel.getValue());
 }
 void saveFrame(String name) throws Exception {String base=System.getProperty("WN_QA_PNG_DIR");boolean actualWheel=name.contains("wheel");if(base==null&&!actualWheel)return;Window w=window();View d=w.getDecorView();Bitmap b=Bitmap.createBitmap(d.getWidth(),d.getHeight(),Bitmap.Config.ARGB_8888);java.util.concurrent.atomic.AtomicInteger status=new java.util.concurrent.atomic.AtomicInteger(-1);PixelCopy.request(w,b,status::set,new Handler(Looper.getMainLooper()));idle(18);assertEquals(PixelCopy.SUCCESS,status.get());
   if(actualWheel){int[] pixels=new int[b.getWidth()*b.getHeight()];b.getPixels(pixels,0,b.getWidth(),0,0,b.getWidth(),b.getHeight());int visible=0,colored=0;for(int p:pixels){if(Color.alpha(p)<248)continue;visible++;if(Math.max(Color.red(p),Math.max(Color.green(p),Color.blue(p)))-Math.min(Color.red(p),Math.min(Color.green(p),Color.blue(p)))>1)colored++;}assertTrue("visible rendered wheel on Android "+Build.VERSION.SDK_INT,visible>pixels.length/2);assertEquals("hour/minute labels, focus band, Done and Cancel use the real app's neutral palette",0,colored);}
   if(base==null)return;File dir=new File(base,"planner-api"+Build.VERSION.SDK_INT);dir.mkdirs();try(FileOutputStream s=new FileOutputStream(new File(dir,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,s);}}
 ClipData clip; Object state; View dragRoot;
 boolean dragEvent(int action,float x,float y,boolean result){DragEvent e=DragEventBuilder.newBuilder().setAction(action).setX(x).setY(y).setLocalState(state).setClipDescription(clip.getDescription()).setClipData(action==DragEvent.ACTION_DROP?clip:null).setResult(result).build();return dragRoot.dispatchDragEvent(e);}
 void beginDrag(View source){ensureVisible(source);ShadowWindowManagerGlobal.clearLastDragClipData();int[] xy=loc(source);float sx=xy[0]+source.getWidth()*.50f,sy=xy[1]+source.getHeight()*.5f;dragRoot=decor();Object root=ReflectionHelpers.callInstanceMethod(dragRoot,"getViewRootImpl");ShadowViewRootImpl sr=org.robolectric.shadow.api.Shadow.extract(root);sr.callWindowFocusChanged(true);idle(25);
   // Headless HWUI normally draws to RenderNode, without the actual display buffer queue that
   // Android requires for native drag startup. Give only this test window a real ImageReader
   // consumer surface during the press, then restore it. No application code is replaced.
   Surface previous=ReflectionHelpers.getField(root,"mSurface");android.media.ImageReader reader=null;
   if(!previous.isValid()){reader=android.media.ImageReader.newInstance(390,844,android.graphics.PixelFormat.RGBA_8888,2);assertTrue("native offscreen test window surface",reader.getSurface().isValid());ReflectionHelpers.setField(root,"mSurface",reader.getSurface());}
   try{point(MotionEvent.ACTION_DOWN,sx,sy);idle(ViewConfiguration.getTapTimeout()+20);idle(ViewConfiguration.getLongPressTimeout()+100);clip=ShadowWindowManagerGlobal.getLastDragClipData();}finally{if(reader!=null){ReflectionHelpers.setField(root,"mSurface",previous);reader.close();}}
   if(clip==null)for(ShadowLog.LogItem l:ShadowLog.getLogs()){if((l.tag+" "+l.msg).toLowerCase(Locale.ROOT).contains("drag")||l.type>=android.util.Log.ERROR)System.out.println(l.tag+": "+l.msg+" "+l.throwable);}
   assertNotNull("real long-press must call Android startDragAndDrop with a ClipData",clip);state=ReflectionHelpers.getField(root,"mLocalDragState");assertNotNull("source-authored local drag data, not a forged test subject",state);assertTrue("window negotiated source MIME + LocalState",dragEvent(DragEvent.ACTION_DRAG_STARTED,sx,sy,false));}
 void dragDay(int day,boolean drop){View v=tag("planner-day-"+day);int[] p=loc(v);float x=p[0]+v.getWidth()*.5f,y=p[1]+v.getHeight()*.5f;dragEvent(DragEvent.ACTION_DRAG_LOCATION,x,y,false);idle(300);if(drop)assertTrue("day is a native drop target",dragEvent(DragEvent.ACTION_DROP,x,y,false));dragEvent(DragEvent.ACTION_DRAG_ENDED,x,y,drop);point(MotionEvent.ACTION_CANCEL,x,y);idle(120);}
 void coldStart() throws Exception {if(!a.isDestroyed())ctl.pause().stop().destroy();ctl=null;Class<?> w=Class.forName("android.app.QueuedWork");ReflectionHelpers.callStaticMethod(w,"waitToFinish");File stored=new File(new File(app.getApplicationInfo().dataDir,"shared_prefs"),"weeknotch_v1.xml");assertTrue("committed to the real sandbox preference file",stored.isFile()&&stored.length()>30);Map<?,?> appCaches=ReflectionHelpers.getStaticField(Class.forName("android.app.ContextImpl"),"sSharedPrefsCache");if(appCaches!=null)appCaches.clear();launch();}
 @Test @GraphicsMode(GraphicsMode.Mode.LEGACY) public void compactWeekManyDaysCancelDragAndConflict() throws Exception {
   go(2);String id=addSubject("Math","204","50");String id2=addSubject("Robotics","Lab","30");
   List<SubjectStore.Subject> shelf=SubjectStore.load(a);assertEquals(2,shelf.size());assertNotEquals("new default subject color avoids the previous",shelf.get(0).color,shelf.get(1).color);
   go(1);tap(tag("week-plan"));addForm(id);onlyDay(1);tap(tag("planner-day-3"));exact(540);assertTrue(rows().isEmpty());tap(tag("planner-save"));
   assertEquals(2,rows().size());ScheduleEngine.Lesson mon=row(1,540),wed=row(3,540);assertRow(mon,"Math","204",50);assertNotEquals(mon.id,wed.id);assertEquals(mon.subjectId,wed.subjectId);
   tap(tag("planner-day-1"));addForm(id2);onlyDay(1);tap(tag("planner-day-2"));exact(550);tap(tag("planner-save"));
   assertEquals("Monday conflict must not partially place Tuesday",2,rows().size());assertNotNull(tag("planner-save"));assertTrue("error is reported inline to the user",tag("planner-status").isShown());
   tap(tag("planner-back"));tap(tag("planner-day-1"));beginDrag(tag("planner-lesson-"+mon.id));dragDay(5,false);assertEquals(mon.id,row(1,540).id);
   beginDrag(tag("planner-lesson-"+mon.id));dragDay(5,true);assertEquals("drop only opens a preview",mon.id,row(1,540).id);assertTrue(tag("planner-day-5").isSelected());tap(tag("planner-back"));assertEquals(mon.id,row(1,540).id);
   tap(tag("planner-day-1"));tap(tag("planner-lesson-"+mon.id));tap(tag("planner-day-5"));exact(613);edit("planner-room","305");tap(tag("planner-save"));assertEquals("move keeps the instance, not a duplicate",2,rows().size());assertEquals(mon.id,row(5,613).id);assertRow(row(5,613),"Math","305",50);assertRow(row(3,540),"Math","204",50);
   tap(tag("planner-done"));coldStart();assertEquals(mon.id,row(5,613).id);assertEquals(2,SubjectStore.load(a).size());System.out.println("Compact day view, multi-day atomic commit, conflict, real touch drag preview/cancel, edit and restart API "+Build.VERSION.SDK_INT);
 }
 void registerWidget(ShadowAppWidgetManager am,int id,Class<?> p){AppWidgetProviderInfo w=new AppWidgetProviderInfo();w.provider=new ComponentName(app,p);am.addBoundWidget(id,w);}
 static String oldFile(){return "{\"format\":\"weeknotch.timetable\",\"version\":1,\"lessons\":[{\"id\":\"old-mon\",\"day\":1,\"start\":\"09:00\",\"end\":\"09:40\",\"title\":\"Literature\",\"room\":\"17\"},{\"id\":\"old-fri\",\"day\":5,\"start\":\"11:05\",\"end\":\"11:45\",\"title\":\"Literature\",\"room\":\"17\"}]}";}
 void throughPicker(String json,String command) throws Exception {tap(text(command));ShadowActivity sa=Shadows.shadowOf(a);ShadowActivity.IntentForResult request=sa.peekNextStartedActivityForResult();assertNotNull("a native document request must have been launched",request);assertEquals(Intent.ACTION_OPEN_DOCUMENT,request.intent.getAction());Uri u=Uri.parse("content://test.weeknotch.documents/local-old-export");Shadows.shadowOf(app.getContentResolver()).registerInputStream(u,new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));sa.receiveResult(request.intent,Activity.RESULT_OK,new Intent().setData(u));for(int i=0;i<120&&top()==null;i++){Thread.sleep(10);idle(10);}assertTrue("import must present an explicit result/confirmation",top() instanceof AlertDialog);}
 @Test public void actualDocumentImportLegacyDataAndWidgetsAndRussian() throws Exception {
   ShadowAppWidgetManager wm=Shadows.shadowOf(AppWidgetManager.getInstance(app));registerWidget(wm,71,WidgetProvider.class);registerWidget(wm,72,AgendaWidgetProvider.class);
   go(3);throughPicker(oldFile(),"Import schedule");positive();idle(120);assertEquals(2,rows().size());assertEquals("old-mon",row(1,540).id);assertEquals("old-fri",row(5,665).id);assertEquals(1,SubjectStore.load(a).size());assertEquals("Literature",SubjectStore.load(a).get(0).title);assertEquals(40,SubjectStore.load(a).get(0).duration);
   assertNotNull("actual compact RemoteViews updated via schedule-change broadcast",wm.getViewFor(71));assertNotNull(wm.getViewFor(72));assertTrue("compact uses actual imported row at any day or time",content(wm.getViewFor(71)).contains("Literature"));assertTrue("agenda uses actual row",content(wm.getViewFor(72)).contains("Literature"));
   throughPicker("{not-json","Import schedule");positive();assertEquals("bad file must not discard prior data",2,rows().size());assertEquals(1,SubjectStore.load(a).size());
   // Change language using the actual Settings row + native single choice, then launch clean Activity from disk.
   tap(text("Language"));tap(text("Русский"));idle(180);coldStart();assertEquals("ru",ScheduleStore.language(a));go(2);assertEquals("Добавить предмет",description(tag("subject-add")));go(1);tap(tag("week-plan"));tap(tag("planner-day-5"));assertNotNull(tag("planner-lesson-old-fri"));saveFrame("03-planner-ru");
   System.out.println("Native API"+Build.VERSION.SDK_INT+": real document picker, legacy JSON, atomic bad-import rejection, widgets and RU planner passed");
 }

 @Test public void actualNativePlannerExactMinuteAndDiskSnapshot() throws Exception {
   go(2);String id=addSubject("Math","204","50");saveFrame("01-subject-library");go(1);tap(tag("week-plan"));addForm(id);onlyDay(1);exact(540);tap(tag("planner-save"));ScheduleEngine.Lesson mon=row(1,540);assertRow(mon,"Math","204",50);
   addForm(id);onlyDay(1);exact(510);tap(tag("planner-save"));assertEquals("overlap rejected",1,rows().size());assertNotNull(tag("planner-save"));onlyDay(2);
   tap(tag("planner-exact-time"));wheelValues(10,13);negative();assertEquals("cancel does not create an occurrence",1,rows().size());tap(tag("planner-exact-time"));wheelValues(10,13);saveFrame("02a-wheel-1013");positive();tap(tag("planner-save"));
   assertRow(row(2,613),"Math","204",50);saveFrame("02-planner-tuesday");tap(tag("planner-done"));go(2);
   tap(tag("subject-edit-"+id));edit("subject-title","Algebra");edit("subject-room","305");edit("subject-duration","35");positive();go(1);tap(tag("week-plan"));addForm(id);onlyDay(5);exact(585);tap(tag("planner-save"));assertRow(row(5,585),"Algebra","305",35);tap(tag("planner-done"));go(2);tap(tag("subject-edit-"+id));tap(((AlertDialog)top()).getButton(DialogInterface.BUTTON_NEUTRAL));positive();coldStart();assertTrue(SubjectStore.load(a).isEmpty());assertEquals(3,rows().size());assertEquals(mon.id,row(1,540).id);assertRow(row(2,613),"Math","204",50);assertRow(row(5,585),"Algebra","305",35);
   System.out.println("Native API"+Build.VERSION.SDK_INT+": compact picker, exact minute 10:13, conflict rejection, independent copies, edit/delete, cold disk reload passed");
 }
 static String editorFixture(){List<ScheduleEngine.Lesson> data=new ArrayList<>();for(int d=1;d<=5;d++){data.add(new ScheduleEngine.Lesson("w"+d,d,540,585,"Wheel demo","207"));data.add(new ScheduleEngine.Lesson("n"+d,d,780,840,"Science","302"));}return ScheduleStore.exportJson(data);}
 @Test public void editorHasCustomAccessibleSpinningColumnsAndCancelWithoutMutation() throws Exception {
   go(3);throughPicker(editorFixture(),"Import schedule");positive();go(1);tap(text("Wheel demo"));assertNotNull(a.editor);int day=a.editor.day;tap(text("Starts"));
   NumberPicker h=wheel("lesson_time_hours"),m=wheel("lesson_time_minutes");
   assertEquals(0,h.getMinValue());assertEquals(23,h.getMaxValue());assertEquals(0,m.getMinValue());assertEquals(59,m.getMaxValue());
   assertEquals("00",h.getDisplayedValues()[0]);assertEquals("09",h.getDisplayedValues()[9]);assertEquals("59",m.getDisplayedValues()[59]);assertEquals(9,h.getValue());assertEquals(0,m.getValue());assertTrue(h.getWrapSelectorWheel()&&m.getWrapSelectorWheel());
   assertNull("no Android clock face inside the sheet",find(decor(),v->v instanceof TimePicker));assertTrue(content(decor()).contains("24-HOUR TIME"));
   assertEquals("Hours",description(h));assertEquals("Minutes",description(m));assertNotNull(h.getAccessibilityNodeProvider());
   assertNotNull(h.createAccessibilityNodeInfo().getRangeInfo());gesturesChangeWheel(m);gesturesChangeWheel(h);
   wheelValues(10,13);negative();assertEquals(540,a.editor.start);assertEquals(585,a.editor.end);assertEquals(585,row(day,540).end);
   tap(text("Starts"));wheelValues(10,13);positive();assertEquals(613,a.editor.start);assertEquals("move an entire lesson including its duration",658,a.editor.end);assertEquals(585,row(day,540).end);
   tap(text("Ends"));wheelValues(10,23);positive();assertEquals(623,a.editor.end);assertEquals("207",a.editor.room.getText().toString());
   tap(text("Starts"));wheelValues(15,59);positive();assertEquals("do not silently shorten the lesson to one minute at 16:00",613,a.editor.start);assertEquals(623,a.editor.end);assertTrue(a.editor.error.isShown());
   tap(text("Starts"));wheelValues(13,0);positive();tap(text("Save lesson"));assertTrue("overlap is still rejected",a.editor.error.isShown());assertEquals(585,row(day,540).end);
   tap(text("Starts"));wheelValues(10,13);positive();tap(text("Save lesson"));assertRow(row(day,613),"Wheel demo","207",10);
   ScheduleStore.set24Hour(a,false);ScheduleStore.setLanguage(a,"ru");coldStart();go(1);tap(text("Wheel demo"));tap(text("Начало"));
   h=wheel("lesson_time_hours");m=wheel("lesson_time_minutes");assertEquals("Часы",description(h));assertEquals("Минуты",description(m));assertEquals(23,h.getMaxValue());assertEquals(10,h.getValue());assertEquals(13,m.getValue());assertTrue(content(decor()).contains("24-ЧАСОВОЙ ФОРМАТ"));assertEquals("Готово",label(((AlertDialog)top()).getButton(DialogInterface.BUTTON_POSITIVE)));
   saveFrame("05-wheel-ru");wheelValues(8,0);negative();assertEquals(613,a.editor.start);assertFalse(ScheduleStore.is24Hour(a));assertEquals("ru",ScheduleStore.language(a));assertRow(row(day,613),"Wheel demo","207",10);
   System.out.println("API "+Build.VERSION.SDK_INT+": actual lesson editor wheels, real finger drags and snap, exact accessibility input, both languages, both display modes, cancel/range/conflict and persistence passed");
 }
 @Test public void actualTodayFlowScrubsWithoutMutatingSchedule() throws Exception {
   assertNull("empty school day does not invent a timeline",decor().findViewWithTag("weeknotch.dayflow"));
   StringBuilder json=new StringBuilder("{\"format\":\"weeknotch.timetable\",\"version\":1,\"lessons\":[");for(int d=1;d<=5;d++)for(int k=0;k<2;k++){if(d!=1||k!=0)json.append(',');json.append("{\"id\":\"s-").append(d).append('-').append(k).append("\",\"day\":").append(d).append(",\"start\":\"").append(k==0?"09:00":"13:00").append("\",\"end\":\"").append(k==0?"09:45":"13:45").append("\",\"title\":\"").append(k==0?"Astronomy":"Music").append("\",\"room\":\"12\"}");}json.append("]}");
   go(3);throughPicker(json.toString(),"Import schedule");positive();go(0);String original=ScheduleStore.exportJson(rows());if(java.time.LocalDate.now().getDayOfWeek().getValue()>5){assertNull("no current-day flow at the weekend",decor().findViewWithTag("weeknotch.dayflow"));return;}
   View flow=tag("weeknotch.dayflow");ensureVisible(flow);String before=description(flow);assertTrue(before.startsWith("Day flow"));assertFalse(before.contains(". Exploring "));int[] q=loc(flow);float y=q[1]+flow.getHeight()*41/98f,w=flow.getWidth(),x1=q[0]+14+(w-28)*(75/480f),x2=q[0]+14+(w-28)*(195/480f),x3=q[0]+14+(w-28)*(315/480f);
   point(MotionEvent.ACTION_DOWN,x1,y);idle(20);point(MotionEvent.ACTION_MOVE,x2,y);idle(60);assertTrue(description(flow),description(flow).contains("Break")&&description(flow).contains(". Exploring "));point(MotionEvent.ACTION_MOVE,x3,y);idle(70);point(MotionEvent.ACTION_UP,x3,y);idle(80);assertTrue(description(flow),description(flow).contains("Music")&&description(flow).contains(". Exploring "));saveFrame("04-today-scrub");tapAt(q[0]+w-21,q[1]+flow.getHeight()*14/98f);assertFalse(description(flow),description(flow).contains(". Exploring "));assertEquals("scrub returns to the real current-time state",before,description(flow));assertEquals("scrolling a day never edits data",original,ScheduleStore.exportJson(rows()));
 }
}
