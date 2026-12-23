package com.weeknotch.app;

import android.graphics.*; import android.os.*; import android.view.*; import android.widget.*;
import java.io.*; import java.util.*; import org.junit.*; import static org.junit.Assert.*; import org.junit.runner.RunWith;
import org.robolectric.*; import org.robolectric.annotation.*;
/** Real screen controls -> persisted preferences -> native pixels on the application dock.
 * The test surface contains grey bars only; colour in A/B results must come from chromatic refraction. */
@RunWith(RobolectricTestRunner.class) @Config(sdk={32,35},qualifiers="en-w390dp-h844dp-port-mdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AppearanceFlowTest {
 SubjectPlannerFlowTest g; MainActivity a; Probe probe; final String[] tags={"transparency","refraction","prism"};
 @Before public void launch(){g=new SubjectPlannerFlowTest();g.fresh();a=g.a;}
 @After public void close(){g.close();}
 void show(View v){View cur=v;boolean inside=false;while(cur.getParent() instanceof View){if(cur==a.scroll){inside=true;break;}cur=(View)cur.getParent();}if(inside){int[] p=SubjectPlannerFlowTest.loc(v),sc=SubjectPlannerFlowTest.loc(a.scroll);int goal=sc[1]+(int)(a.scroll.getHeight()*.40);a.scroll.scrollBy(0,p[1]+v.getHeight()/2-goal);SubjectPlannerFlowTest.idle(65);}}
 void press(View v){show(v);g.tap(v);}
 void open(){g.go(3);press(g.tag("open-appearance"));assertNotNull(g.tag("appearance-preview-nav"));}
 SeekBar slider(int i){View v=g.tag("appearance-"+tags[i]);assertTrue(tags[i]+" must be editable by Android touch/keyboard/accessibility",v instanceof SeekBar);return (SeekBar)v;}
 void preset(String which){press(g.tag("appearance-preset-"+which));}
 void dragTo(int i,int to){SeekBar bar=slider(i);assertTrue(bar.isEnabled());show(bar);SubjectPlannerFlowTest.ensureVisible(bar);int[] pos=SubjectPlannerFlowTest.loc(bar);float x=pos[0]+bar.getPaddingLeft()+(bar.getWidth()-bar.getPaddingLeft()-bar.getPaddingRight())*to/100f,y=pos[1]+bar.getHeight()*.5f;g.tapAt(x,y);assertEquals("physical SeekBar "+tags[i]+" @ "+to,to,bar.getProgress(),1);}
 AppearancePrefs.Config config(){return AppearancePrefs.load(a);}void check(AppearancePrefs.Style style,int... values){AppearancePrefs.Config c=config();assertEquals(style,c.style);int[] cfg={c.transparency,c.refraction,c.prism};for(int i=0;i<3;i++){assertEquals(tags[i]+" persisted",values[i],cfg[i],1);assertEquals(tags[i]+" displayed immediately",cfg[i],slider(i).getProgress());assertEquals(style!=AppearancePrefs.Style.SOLID,slider(i).isEnabled());}}
 void dialoguePositiveIfNeeded(){if(g.top() instanceof android.app.AlertDialog)g.positive();}
 class Probe extends View {int mode;Paint p=new Paint(); Probe(){super(a);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}protected void onDraw(Canvas c){int gray=mode==0?0x74:mode==1?0x22:mode==2?0xdf:0x28;c.drawColor(mode==4?0xffde247f:mode==5?0xff2cdec4:Color.rgb(gray,gray,gray));if(mode==3){p.setColor(0xffdedede);for(int x=0;x<getWidth()+3;x+=7)c.drawRect(x,0,x+3,getHeight(),p);}}}
 void setProbe(int mode){if(probe==null)probe=new Probe();if(probe.getParent()!=a.surface){if(probe.getParent()!=null)((ViewGroup)probe.getParent()).removeView(probe);a.surface.addView(probe,new FrameLayout.LayoutParams(-1,a.dp(120),Gravity.BOTTOM));}probe.mode=mode;probe.invalidate();SubjectPlannerFlowTest.idle(40);a.updateGlass();SubjectPlannerFlowTest.idle(80);a.nav.invalidate();}
 void frames(int n)throws Exception{int w=a.nav.getWidth(),h=a.nav.getHeight();RenderNode node=new RenderNode("test time");node.setPosition(0,0,w,h);for(int i=0;i<n;i++){Thread.sleep(14);SubjectPlannerFlowTest.idle(16);RecordingCanvas c=node.beginRecording();a.nav.draw(c);node.endRecording();}node.discardDisplayList();}
 Bitmap dock(String name)throws Exception{int[] p=SubjectPlannerFlowTest.loc(a.nav);int w=a.nav.getWidth(),h=a.nav.getHeight();Rect area=new Rect(p[0],p[1],p[0]+w,p[1]+h);Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);java.util.concurrent.atomic.AtomicInteger status=new java.util.concurrent.atomic.AtomicInteger(-1);PixelCopy.request(a.getWindow(),area,b,status::set,new Handler(Looper.getMainLooper()));SubjectPlannerFlowTest.idle(18);assertEquals(PixelCopy.SUCCESS,status.get());String dir=System.getProperty("WN_QA_PNG_DIR");if(dir!=null&&name!=null){File out=new File(dir,"appearance-api"+Build.VERSION.SDK_INT);out.mkdirs();try(FileOutputStream s=new FileOutputStream(new File(out,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,s);}}return b;}
 int changed(Bitmap a,Bitmap b,RectF r,int threshold){int n=0;for(int y=(int)r.top+1;y<(int)r.bottom-1;y++)for(int x=(int)r.left+1;x<(int)r.right-1;x++){float hh=r.height()/2,hw=r.width()/2;double dx=Math.max(0,Math.abs(x+.5-r.centerX())-(hw-hh));if(Math.hypot(dx,y+.5-r.centerY())>hh-2)continue;if(GlassInteractionTest.metric(a.getPixel(x,y),b.getPixel(x,y))>threshold)n++;}return n;}
 int scheduleMessages(){int n=0;for(android.content.Intent i:Shadows.shadowOf((android.app.Application)g.app).getBroadcastIntents())if(ScheduleStore.changeAction(a).equals(i.getAction()))n++;return n;}
 @Test public void actualControlsChangeImmediatelyRestoreAndLeaveTimetableAlone()throws Exception {
   List<ScheduleEngine.Lesson> sample=Collections.singletonList(new ScheduleEngine.Lesson("retained-test",1,540,585,"Math","12"));ScheduleStore.save(a,sample);String json=ScheduleStore.exportJson(ScheduleStore.load(a));open();g.saveFrame("appearance-liquid-en");int count=scheduleMessages();check(AppearancePrefs.Style.LIQUID,84,62,22);preset("frosted");check(AppearancePrefs.Style.FROSTED,64,40,12);dragTo(0,33);dragTo(1,79);dragTo(2,90);check(AppearancePrefs.Style.FROSTED,33,79,90);
   // Adjusting the slider changes the live setting, not the unheld dock.
   frames(30);
   SeekBar live=slider(0);show(live);setProbe(2);Bitmap beforeDrag=dock(null);int[] pos=SubjectPlannerFlowTest.loc(live);int usable=live.getWidth()-live.getPaddingLeft()-live.getPaddingRight();float ox=pos[0]+live.getPaddingLeft(),wy=pos[1]+live.getHeight()*.5f;
   g.point(MotionEvent.ACTION_DOWN,ox+usable*.33f,wy);g.point(MotionEvent.ACTION_MOVE,ox+usable*.92f,wy);SubjectPlannerFlowTest.idle(90);Bitmap whileDown=dock("slider-live-before-release");assertTrue("seekbar receives physical drag",live.getProgress()>88);RectF sel=GlassInteractionTest.rect(a.nav,"rect");assertEquals("material updates during slider drag",live.getProgress(),a.appearance.transparency);
   assertEquals("a slider drag is not a dock press",0,changed(beforeDrag,whileDown,sel,3));
   g.point(MotionEvent.ACTION_UP,ox+usable*.92f,wy);SubjectPlannerFlowTest.idle(75);dragTo(0,33);
   // The preview is itself a real interactive nav, and never changes the real selected page.
   View pv=g.tag("appearance-preview-nav");SubjectPlannerFlowTest.ensureVisible(pv);int[] p=SubjectPlannerFlowTest.loc(pv);float x=p[0]+pv.getWidth()*.375f,y=p[1]+pv.getHeight()*.5f;g.point(0,x,y);SubjectPlannerFlowTest.idle(80);g.point(2,p[0]+pv.getWidth()*.675f,y);SubjectPlannerFlowTest.idle(50);g.point(1,p[0]+pv.getWidth()*.675f,y);SubjectPlannerFlowTest.idle(180);assertEquals("preview never steals application nav",3,a.tab);assertNotNull(g.tag("appearance-back"));
   g.coldStart();a=g.a;open();check(AppearancePrefs.Style.FROSTED,33,79,90);preset("solid");check(AppearancePrefs.Style.SOLID,0,0,0);frames(38);setProbe(1);frames(7);Bitmap dark=dock("solid-on-dark");setProbe(2);frames(7);Bitmap white=dock("solid-on-white");RectF r=GlassInteractionTest.rect(a.nav,"rect");int opaqueDelta=changed(dark,white,r,3);System.out.println("Settled solid selected body differences (white vs black page): "+opaqueDelta+" in "+r);assertTrue("solid dock does not expose live page",opaqueDelta<3);press(g.tag("appearance-reset"));dialoguePositiveIfNeeded();check(AppearancePrefs.Style.LIQUID,84,62,22);assertEquals(json,ScheduleStore.exportJson(ScheduleStore.load(a)));assertEquals("appearance sliders and switch do not disturb widget/bell schedules",count,scheduleMessages());g.tap(g.tag("appearance-back"));assertNotNull(g.tag("open-appearance"));
 }
 // In 1.3.3 the page entered the texture and the tab artwork bypassed both
 // renderers. Verify the texture, then prove the effect in the actual window.
 void assertOpticalInk(LiquidTabBar nav, GlassPanel panel) throws Exception {
   Bitmap input = (Bitmap) GlassInteractionTest.field(nav, "base");
   assertNotNull("optical scene is ready", input);
   int gx = panel.opticalGutter(), gy = panel.opticalGutterY();
   for (int i = 0; i < 4; i++) {
     ViewGroup cell = (ViewGroup) nav.getChildAt(i);
     int split = cell.getChildAt(1).getTop(), icons = 0, letters = 0;
     for (int y = 0; y < nav.getHeight(); y++) {
       for (int x = cell.getLeft(); x < cell.getRight(); x++) {
         if (Color.green(input.getPixel(gx + x, gy + y)) <= 120) continue;
         if (y < split) icons++; else letters++;
       }
     }
     assertTrue("icon and caption both enter the scene in slot " + i, icons > 25 && letters > 8);
   }
 }

 void assertLayer(LiquidTabBar nav, boolean active) throws Exception {
   assertEquals("capture should follow contact",active,nav.wantsGlass());
   assertEquals("shader and foreground cutout must agree",Boolean.valueOf(active),
           GlassInteractionTest.field(nav,"drewGlass"));
 }

 @Test public void sameCompactAndHeldShapesOnEveryTabWithNoGlassTail() throws Exception {
   frames(12);
   assertNull("no capture for the initial idle tab",GlassInteractionTest.field(a.nav,"base"));
   float d = a.getResources().getDisplayMetrics().density;
   assertEquals("slim rail at 390dp",302f,a.nav.getWidth()/d,.55f);
   assertEquals("rail height",52f,a.nav.getHeight()/d,.55f);
   for(int slot=0;slot<4;slot++) {
     if (slot!=a.tab) g.go(slot);
     frames(34);
     assertLayer(a.nav,false);
     RectF rest=GlassInteractionTest.rect(a.nav,"rect");
     assertEquals(73.50f,rest.width()/d,.25f);
     assertEquals(43.99f,rest.height()/d,.25f);
     Bitmap before=dock("rest-"+slot);
     int[] origin=SubjectPlannerFlowTest.loc(a.nav);
     float x=origin[0]+rest.centerX(), y=origin[1]+rest.centerY();
     g.point(MotionEvent.ACTION_DOWN,x,y); frames(28);
     assertLayer(a.nav,true);
     assertOpticalInk(a.nav,a.bar);
     RectF pressed=GlassInteractionTest.rect(a.nav,"rect");
     assertEquals("lifted width",87.75f,pressed.width()/d,.25f);
     assertEquals("lifted height",58.24f,pressed.height()/d,.25f);
     assertEquals("the cap grows equally on both axes",pressed.width()-rest.width(),
             pressed.height()-rest.height(),.05f*d);
     assertEquals("no side shift",rest.centerX(),pressed.centerX(),.6f*d);
     Bitmap active=dock("pressed-"+slot);
     assertTrue("real icon pixels change during contact",changed(before,active,rest,45)>20);
     g.point(slot%2==0 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_CANCEL,x,y);
     assertFalse("release disables sampling before the next frame",a.nav.wantsGlass());
     frames(1); assertLayer(a.nav,false);
     frames(32); assertLayer(a.nav,false);
     assertEquals("the old texture must not cut out the live icon or label",0,
             changed(before,dock("released-"+slot),rest,3));
     assertEquals(slot,a.tab);
   }
 }

 @Test public void opticsOnlyWhileHeldInThePreviewAndTheRealDock() throws Exception {
   open(); preset("liquid"); frames(32);
   LiquidTabBar preview=a.appearanceUi.previewNav;
   SubjectPlannerFlowTest.ensureVisible(preview);
   tickControl(preview,8); assertLayer(preview,false); assertLayer(a.nav,false);
   RectF rest=GlassInteractionTest.rect(preview,"rect");
   Bitmap ordinary=windowTile(preview,0,"preview-idle");
   int[] at=SubjectPlannerFlowTest.loc(preview);
   float px=at[0]+rest.centerX(), py=at[1]+rest.centerY();
   a.changeAppearance(new AppearancePrefs.Config(AppearancePrefs.Style.LIQUID,84,0,0),false);
   SubjectPlannerFlowTest.idle(80); tickControl(preview,5);
   assertEquals("an optical preference alone must not affect the idle indicator",0,
           changed(ordinary,windowTile(preview,0,null),rest,3));
   g.point(MotionEvent.ACTION_DOWN,px,py); tickControl(preview,26);
   assertLayer(preview,true); assertLayer(a.nav,false);
   assertOpticalInk(preview,a.appearanceUi.previewPanel);
   Bitmap straight=windowTile(preview,0,"held-preview-straight");
   a.changeAppearance(a.appearance.withRefraction(100),false);
   SubjectPlannerFlowTest.idle(80); tickControl(preview,6);
   Bitmap curved=windowTile(preview,0,"held-preview-refracted");
   assertTrue("refraction moves real artwork under a stationary finger",changed(straight,curved,rest,12)>30);
   g.point(MotionEvent.ACTION_UP,px,py); tickControl(preview,1); assertLayer(preview,false);
   tickControl(preview,32);
   assertEquals("no refracted residue in preview",0,changed(ordinary,windowTile(preview,0,null),rest,3));
   assertEquals("preview never navigates",3,a.tab);

   RectF body=GlassInteractionTest.rect(a.nav,"rect");
   setProbe(4); frames(5); Bitmap pink=dock("idle-on-pink");
   setProbe(5); frames(5); Bitmap green=dock("idle-on-green");
   assertEquals("no page bleed through an idle indicator",0,changed(pink,green,body,3));
   int[] pos=SubjectPlannerFlowTest.loc(a.nav);
   float x=pos[0]+body.centerX(), y=pos[1]+body.centerY();
   for(AppearancePrefs.Style style:AppearancePrefs.Style.values()) {
     a.changeAppearance(AppearancePrefs.preset(style),false);
     SubjectPlannerFlowTest.idle(75); frames(5);
     assertLayer(a.nav,false);
     assertEquals("all presets share the flat resting face",0,changed(green,dock(null),body,3));
     g.point(MotionEvent.ACTION_DOWN,x,y); frames(26);
     boolean optical=style!=AppearancePrefs.Style.SOLID;
     assertLayer(a.nav,optical); assertLayer(preview,false);
     if(optical) assertOpticalInk(a.nav,a.bar);
     g.point(MotionEvent.ACTION_CANCEL,x,y); frames(1); assertLayer(a.nav,false); frames(33);
     assertEquals(3,a.tab);
   }
 }

 // The rail is opaque: stripes painted on the page behind it are NOT a
 // valid optical stimulus. During a real horizontal scrub an actual neighbouring
 // white nav glyph enters the lens rim and supplies the registered achromatic edge.
 @Test public void nativeRefractionSplitsRealGlyphEdgesAndNeverInventsFlatHighlights() throws Exception {
   open();preset("liquid");dragTo(0,100);dragTo(1,100);dragTo(2,0);setProbe(0);frames(15);
   int[] navOrigin=SubjectPlannerFlowTest.loc(a.nav);float pick=a.nav.getWidth()*.5f,wy=navOrigin[1]+a.nav.getHeight()*.5f;
   g.point(MotionEvent.ACTION_DOWN,navOrigin[0]+a.nav.getWidth()*.875f,wy);g.point(MotionEvent.ACTION_MOVE,navOrigin[0]+pick,wy);frames(32);
   Bitmap mono=dock("01-glyph-prism-zero");a.changeAppearance(a.appearance.withPrism(22),false);SubjectPlannerFlowTest.idle(65);frames(5);Bitmap mild=dock("glyph-prism-default-22");
   a.changeAppearance(a.appearance.withPrism(100),false);SubjectPlannerFlowTest.idle(65);frames(5);Bitmap color=dock("02-glyph-prism-full");
   Object activeLens = GlassInteractionTest.field(a.nav, "lens");
   if (Build.VERSION.SDK_INT >= 33) {
     assertNotNull("HWUI used RuntimeShader", GlassInteractionTest.field(activeLens, "gpu"));
     assertEquals(Boolean.FALSE, GlassInteractionTest.field(activeLens, "gpuFailed"));
   } else {
     assertNotNull("Android 12L used the optical mesh", GlassInteractionTest.field(activeLens, "mesh"));
   }
   a.changeAppearance(a.appearance.withPrism(0).withRefraction(0),false);
   SubjectPlannerFlowTest.idle(80); frames(6);
   Bitmap unbent = dock("03-glyph-bend-zero");
   RectF r = GlassInteractionTest.rect(a.nav, "rect");
   float den = a.getResources().getDisplayMetrics().density;
   float hw = r.width()*.5f, hh = r.height()*.5f;
   int peak=0, mildPeak=0, centralPeak=0, chromatic=0, moved=0, vacated=0, gained=0;
   long sum=0, mildSum=0;
   // Sample only real glyphs, not captions or the plate boundary. A second
   // unrefracted pass would keep the old white pixels even when the lens moves them.
   View icon = ((ViewGroup)a.nav.getChildAt(1)).getChildAt(0);
   float iconY = icon.getY()+icon.getHeight()*.5f;
   for (int y=2; y<color.getHeight()-2; y++) {
     if (Math.abs(y+.5f-iconY)>15*den) continue;
     for (int x=(int)r.left+1; x<(int)r.right; x++) {
       float dx=Math.max(0,Math.abs(x+.5f-r.centerX())-(hw-hh));
       double depth=hh-Math.hypot(dx,y+.5f-r.centerY());
       if (depth<0) continue;
       int m=mono.getPixel(x,y), c=color.getPixel(x,y), u=unbent.getPixel(x,y);
       int diff=Math.abs((Color.red(c)-Color.blue(c))-(Color.red(m)-Color.blue(m)));
       if (depth>hh*.86) centralPeak=Math.max(centralPeak,diff);
       if (depth<hh*.67) {
         int p=mild.getPixel(x,y);
         int small=Math.abs((Color.red(p)-Color.blue(p))-(Color.red(m)-Color.blue(m)));
         mildPeak=Math.max(mildPeak,small); mildSum+=small; sum+=diff;
         peak=Math.max(peak,diff); if (diff>12) chromatic++;
       }
       if (depth>1.5f*den) {
         if (GlassInteractionTest.metric(m,u)>18) moved++;
         if (Color.green(u)>170 && Color.green(m)<100) vacated++;
         if (Color.green(m)>170 && Color.green(u)<100) gained++;
       }
     }
   }
   System.out.println("API"+Build.VERSION.SDK_INT+" ink moved="+moved+" vacated="+vacated+
           " gained="+gained+" prism peak="+peak+" rim px="+chromatic+" default/full="+mildSum+"/"+sum);
   assertTrue("default prism visible but gentler",mildPeak>=3 && mildSum<sum*.75);
   assertTrue("glyph edges split with prism",peak>=22 && chromatic>=4);
   assertTrue("clear neutral lens centre",centralPeak<Math.max(14,peak/4));
   assertTrue("refraction alone moves the white ink",moved>15 && gained>3);
   assertTrue("no flat duplicate drawn on top",vacated>3);
   g.point(MotionEvent.ACTION_CANCEL,navOrigin[0]+pick,wy); frames(32);
   assertLayer(a.nav,false);
   assertEquals("cancel keeps Settings",3,a.tab);
   assertEquals("cancel restores the original selection",3,((Integer)GlassInteractionTest.field(a.nav,"filledSlot")).intValue());

   // Compare a truly blank field: moving captions on a taller bar are not glints.
   for (int i=0;i<4;i++) a.nav.getChildAt(i).setAlpha(0f);
   a.changeAppearance(a.appearance.withPrism(100).withRefraction(100),false);
   setProbe(0); frames(5);
   r=GlassInteractionTest.rect(a.nav,"rect");
   Bitmap[] sides=new Bitmap[2];
   float x=navOrigin[0]+r.centerX();
   for (int i=0;i<2;i++) {
     float y=navOrigin[1]+r.centerY()+(i==0?-12:12)*den;
     g.point(MotionEvent.ACTION_DOWN,x,y); frames(24);
     sides[i]=dock("flat-hold-"+i);
     g.point(MotionEvent.ACTION_CANCEL,x,y); frames(32);
   }
   assertEquals("no travelling highlight on a flat field",0,changed(sides[0],sides[1],r,5));
 }

 @Test public void heldRimStillTransmitsTheActualPageOutsideTheRail() throws Exception {
   open(); preset("liquid"); frames(24);
   int[] origin=SubjectPlannerFlowTest.loc(a.nav);
   float x=origin[0]+a.nav.getWidth()*.5f,y=origin[1]+a.nav.getHeight()*.5f;
   g.point(MotionEvent.ACTION_DOWN,origin[0]+a.nav.getWidth()*.875f,y);
   g.point(MotionEvent.ACTION_MOVE,x,y);frames(32);
   // Exercise the background independently: light at the exposed glass edge
   // must still respond to changes in the real underlying page.
   int gutter=a.dp(8);setProbe(4);frames(6);Bitmap magenta=windowTile(a.nav,gutter,null);
   setProbe(5);frames(6);Bitmap green=windowTile(a.nav,gutter,null);
   assertTrue("page still changes outside the shell",GlassInteractionTest.metric(
       magenta.getPixel(gutter+a.dp(60),1),green.getPixel(gutter+a.dp(60),1))>120);
   a.changeAppearance(new AppearancePrefs.Config(AppearancePrefs.Style.LIQUID,65,0,0),false);
   SubjectPlannerFlowTest.idle(80);frames(6);
   setProbe(4);frames(5);magenta=windowTile(a.nav,gutter,null);
   setProbe(5);frames(5);green=windowTile(a.nav,gutter,null);
   int cx=gutter+Math.round(GlassInteractionTest.rect(a.nav,"rect").centerX());
   int diff=GlassInteractionTest.metric(magenta.getPixel(cx,gutter-a.dp(2)),green.getPixel(cx,gutter-a.dp(2)));
   assertTrue("lifted glass transmits tinted page pixels: "+diff,diff>55&&diff<180);
   g.point(MotionEvent.ACTION_CANCEL,x,y);frames(30);assertEquals(3,a.tab);
 }
 @Test public void launchPreferenceReplayAndDismissal() throws Exception {
   android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_MAIN)
       .addCategory(android.content.Intent.CATEGORY_LAUNCHER);
   assertTrue(LaunchFold.enabled(a));
   assertEquals(MainActivity.animations(),LaunchFold.shouldPlay(a,intent,null));
   assertFalse(LaunchFold.shouldPlay(a,intent,new Bundle()));
   assertFalse(LaunchFold.shouldPlay(a,new android.content.Intent(intent).putExtra(LaunchFold.DIRECT,true),null));
   assertFalse(LaunchFold.shouldPlay(a,new android.content.Intent(intent).addFlags(android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY),null));
   open();LiquidSwitch toggle=(LiquidSwitch)g.tag("appearance-intro");assertTrue(toggle.isChecked());
   toggle.performClick();assertFalse(LaunchFold.shouldPlay(a,intent,null));assertFalse(LaunchFold.enabled(a));
   View decor=a.getWindow().getDecorView();View preview=g.tag("appearance-intro-preview");
   preview.performClick();View layer=decor.findViewWithTag("launch-fold");
   if(MainActivity.animations()){
     assertNotNull(layer);layer.performClick();assertNull(decor.findViewWithTag("launch-fold"));
     preview.performClick();a.onBackPressed();assertTrue(a.appearanceOpen);assertNull(decor.findViewWithTag("launch-fold"));
     preview.performClick();SubjectPlannerFlowTest.idle(LaunchFold.DURATION_MS+200);
   }
   assertNull(decor.findViewWithTag("launch-fold"));assertFalse(LaunchFold.enabled(a));
   toggle.performClick();assertTrue(LaunchFold.enabled(a));
 }
 Bitmap windowTile(View v,int gutter,String name)throws Exception{
    int[] n=SubjectPlannerFlowTest.loc(v);Rect r=new Rect(n[0]-gutter,n[1]-gutter,n[0]+v.getWidth()+gutter,n[1]+v.getHeight()+gutter);
    Bitmap b=Bitmap.createBitmap(r.width(),r.height(),Bitmap.Config.ARGB_8888);java.util.concurrent.atomic.AtomicInteger status=new java.util.concurrent.atomic.AtomicInteger(-1);
    PixelCopy.request(a.getWindow(),r,b,status::set,new Handler(Looper.getMainLooper()));SubjectPlannerFlowTest.idle(18);assertEquals(PixelCopy.SUCCESS,status.get());
    String dir=System.getProperty("WN_QA_PNG_DIR");if(dir!=null&&name!=null){File out=new File(dir,"appearance-api"+Build.VERSION.SDK_INT);out.mkdirs();try(FileOutputStream s=new FileOutputStream(new File(out,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,s);}}
    return b;
 }
 void tickControl(View v,int count)throws Exception{int w=v.getWidth(),h=v.getHeight();RenderNode n=new RenderNode("QA control clock");n.setPosition(0,0,w,h);for(int k=0;k<count;k++){Thread.sleep(14);SubjectPlannerFlowTest.idle(16);RecordingCanvas rc=n.beginRecording();v.draw(rc);n.endRecording();}n.discardDisplayList();}
 static int blobWidth(int[] b){return b[3]-b[1]+1;}static int blobHeight(int[] b){return b[4]-b[2]+1;}
 void setAccessible(SeekBar s,int value){Bundle b=new Bundle();b.putFloat(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,value);
    assertTrue("native SeekBar accessibility set progress",s.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(),b));SubjectPlannerFlowTest.idle(70);assertEquals(value,s.getProgress());}
 @Test public void whiteIosSliderActualPixelsTouchFocusAndAccessibility()throws Exception{
    open();preset("liquid");SeekBar s=slider(0);setAccessible(s,43);assertEquals(43,config().transparency);
    float density=a.getResources().getDisplayMetrics().density;show(s);SubjectPlannerFlowTest.ensureVisible(s);tickControl(s,7);Bitmap rest=windowTile(s,0,"ios-slider-rest");
    int[] rb=GlassInteractionTest.whiteBlob(rest);int rw=blobWidth(rb),rh=blobHeight(rb);float cx=(rb[1]+rb[3])*.5f,cy=(rb[2]+rb[4])*.5f;
    System.out.printf(Locale.ROOT,"API%d actual slider rest: %dx%d white pixels, centre %.1f/%.1f%n",Build.VERSION.SDK_INT,rw,rh,cx,cy);
    assertTrue("substantial horizontally oval, pure-white slider thumb",rw>rh*1.10f&&rh>9*density&&rw/rh<3&&rb[0]>.60f*rh*rw);assertEquals(s.getHeight()/2f,cy,1.3f*density);
    int left=s.getPaddingLeft(),travel=s.getWidth()-left-s.getPaddingRight(),ym=Math.round(cy),activeX=Math.round(left+travel*.20f),inactiveX=Math.round(left+travel*.82f);
    int blue=rest.getPixel(activeX,ym),grey=rest.getPixel(inactiveX,ym);
    assertTrue("active track really blue",Color.blue(blue)-Color.red(blue)>45&&Color.blue(blue)-Color.green(blue)>15);
    assertTrue("inactive track is darker and neutral",Math.max(Math.abs(Color.red(grey)-Color.blue(grey)),Math.abs(Color.green(grey)-Color.blue(grey)))<45&&Color.blue(blue)>Color.blue(grey)+35);
    int th=0;for(int y=0;y<rest.getHeight();y++)if(GlassInteractionTest.metric(blue,rest.getPixel(activeX,y))<20)th++;
    assertTrue("track thin relative to grab handle, thickness "+th,th>=2*density&&th<=8*density&&th<rh*.55f);
    for(int x=activeX;x<cx-rw/2-2;x++)assertTrue("filled track continuous",GlassInteractionTest.metric(blue,rest.getPixel(x,ym))<25);
    for(int x=(int)(cx+rw/2+3);x<=inactiveX;x++)assertTrue("unfilled track continuous",GlassInteractionTest.metric(grey,rest.getPixel(x,ym))<25);
    int[] xy=SubjectPlannerFlowTest.loc(s);float y=xy[1]+cy;g.point(0,xy[0]+cx,y);tickControl(s,15);Bitmap hold=windowTile(s,0,"ios-slider-held");int[] hb=GlassInteractionTest.whiteBlob(hold);assertTrue("plain white slider knob grows in both dimensions on deliberate hold: "+Arrays.toString(hb),blobWidth(hb)>=rw+2*density&&blobHeight(hb)>=rh+1*density);
    float target=left+travel*.70f;g.point(2,xy[0]+target,y);tickControl(s,5);Bitmap moved=windowTile(s,0,"ios-slider-drag");int[] mb=GlassInteractionTest.whiteBlob(moved);
    assertEquals("actual white moving handle follows pointer",target,(mb[1]+mb[3])*.5f,2.4*density);assertEquals(70,s.getProgress(),1);assertEquals("visually changed before release",s.getProgress(),a.appearance.transparency);assertTrue("still opaque white during slide",mb[0]>rb[0]);
    g.point(1,xy[0]+target,y);tickControl(s,20);assertEquals(s.getProgress(),config().transparency);
    android.view.accessibility.AccessibilityNodeInfo ai=s.createAccessibilityNodeInfo();assertNotNull("real range semantics for TalkBack",ai.getRangeInfo());assertEquals(0,ai.getRangeInfo().getMin(),.01);assertEquals(100,ai.getRangeInfo().getMax(),.01);assertEquals(s.getProgress(),ai.getRangeInfo().getCurrent(),.01);
    s.setFocusableInTouchMode(true);assertTrue(s.requestFocus());int prev=s.getProgress();long time=SystemClock.uptimeMillis();assertTrue("right arrow via real Activity",a.dispatchKeyEvent(new KeyEvent(time,time,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT,0)));a.dispatchKeyEvent(new KeyEvent(time,time+22,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_RIGHT,0));SubjectPlannerFlowTest.idle(70);assertTrue(s.getProgress()>prev);assertEquals(s.getProgress(),config().transparency);s.clearFocus();
    for(int i=1;i<=2;i++){SeekBar u=slider(i);setAccessible(u,45);show(u);SubjectPlannerFlowTest.ensureVisible(u);int[] other=GlassInteractionTest.whiteBlob(windowTile(u,0,null));assertTrue("other optical controls share the same true-white oval",Math.abs(blobWidth(other)-rw)<=2&&Math.abs(blobHeight(other)-rh)<=2);}
    preset("solid");for(int i=0;i<3;i++){SeekBar u=slider(i);assertFalse(u.isEnabled());Bundle b=new Bundle();b.putFloat(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,71);u.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(),b);assertEquals("Solid optical controls cannot mutate",0,u.getProgress());}
 }
 @Test public void nestedPreviewHasUnclippedLiftToo()throws Exception{
    open();preset("solid");View nav=g.tag("appearance-preview-nav");SubjectPlannerFlowTest.ensureVisible(nav);tickControl(nav,30);int gutter=a.dp(9);int[] n=SubjectPlannerFlowTest.loc(nav);int x=Math.round(n[0]+nav.getWidth()*.375f),y=n[1]+nav.getHeight()/2;
    Bitmap before=windowTile(nav,gutter,"preview-rest");g.point(0,x,y);tickControl(nav,19);RectF r=GlassInteractionTest.rect(nav,"rect");assertTrue("same protruding geometry in live sample",r.top<-2&&r.bottom>nav.getHeight()+2);
    Bitmap held=windowTile(nav,gutter,"preview-held");for(int sign:new int[]{-1,1}){int threshold=0,body=0,cy=sign<0?gutter:gutter+nav.getHeight();float extent=sign<0?-r.top:r.bottom-nav.getHeight();
       for(int yy=1;yy<=Math.floor(extent-.65);yy++)for(int xx=-3;xx<=3;xx++){int px=Math.round(r.centerX())+gutter+xx,py=cy+(sign<0?-yy:yy-1);int c=held.getPixel(px,py);if(GlassInteractionTest.metric(c,0xff33363a)<4)body++;if(GlassInteractionTest.metric(c,before.getPixel(px,py))>10)threshold++;}
       assertTrue("genuinely visible outside the NESTED preview shell at "+sign+", selected optical body="+body+", changed="+threshold,body>=5&&threshold>=5);}
    g.point(3,x,y);tickControl(nav,29);assertEquals("preview cancel does not switch the application",3,a.tab);
 }
 @Test public void plateAndSeparateAddAreEntirelyFlatOpaqueAcrossActualPageAndStyles()throws Exception{
    open();frames(30);float d=a.getResources().getDisplayMetrics().density;int fixed=0;
    for(String style:new String[]{"liquid","frosted","solid"}){
      preset(style);if(!style.equals("solid")){dragTo(0,100);dragTo(1,100);dragTo(2,100);}setProbe(4);frames(9);
      Bitmap n1=windowTile(a.nav,0,"plate-"+style+"-magenta"),b1=windowTile(a.add,0,"add-"+style+"-magenta");Bitmap area1=windowTile(a.nav,a.dp(4),null);
      setProbe(5);frames(9);Bitmap n2=windowTile(a.nav,0,"plate-"+style+"-green"),b2=windowTile(a.add,0,"add-"+style+"-green"),area2=windowTile(a.nav,a.dp(4),null);
      assertTrue("source control outside rail changed by a large amount",GlassInteractionTest.metric(area1.getPixel(area1.getWidth()/2,1),area2.getPixel(area2.getWidth()/2,1))>150);
      int ref=n1.getPixel(n1.getWidth()/2,Math.round(9*d)),hi=Math.max(Color.red(ref),Math.max(Color.green(ref),Color.blue(ref))),lo=Math.min(Color.red(ref),Math.min(Color.green(ref),Color.blue(ref)));
      assertTrue("plate is dark neutral and opaque, got #"+Integer.toHexString(ref),Color.alpha(ref)==255&&hi<56&&hi>9&&hi-lo<7);
      if(fixed==0)fixed=ref;else assertEquals("same flat enclosure across surface styles",fixed,ref);
      int[] origins=SubjectPlannerFlowTest.loc(a.nav);RectF sel=GlassInteractionTest.rect(a.nav,"rect");int unchanged=0,flat=0;
      for(int y=a.dp(3);y<n1.getHeight()-a.dp(3);y++)for(int x=n1.getHeight()/2+a.dp(1);x<n1.getWidth()-n1.getHeight()/2-a.dp(1);x++){
        if(x>=sel.left-2*d&&x<=sel.right+2*d)continue;int ca=n1.getPixel(x,y),cb=n2.getPixel(x,y);assertEquals("all exposed rail pixels completely independent of page colours, "+style+" @"+x+","+y,ca,cb);unchanged++;
        boolean ink=false;for(int slot=0;slot<4;slot++){View v=a.nav.getChildAt(slot);float cx=v.getX()+v.getWidth()/2f;ViewGroup cell=(ViewGroup)v;View icon=cell.getChildAt(0),caption=cell.getChildAt(1);
          if((Math.abs(x+.5-cx)<15.5*d&&Math.abs(y+.5-icon.getHeight()/2f)<15.5*d)||
             (x>=v.getLeft()-1&&x<=v.getRight()+1&&y>=caption.getTop()-1&&y<=caption.getBottom()+1)){ink=true;break;}}
        if(!ink){assertEquals("no authored gradient, texture, frosting or shine anywhere on flat rail",ref,ca);flat++;}
      }
      int addFlat=0,addN=0;float rr=b1.getWidth()*.5f;for(int y=0;y<b1.getHeight();y++)for(int x=0;x<b1.getWidth();x++){
        double ax=x+.5-b1.getWidth()*.5,ay=y+.5-b1.getHeight()*.5,r=Math.hypot(ax,ay);if(r>rr-3*d)continue;
        int ca=b1.getPixel(x,y);assertEquals("separate Add also opaque",ca,b2.getPixel(x,y));addN++;
        if(Math.abs(ax)>16*d||Math.abs(ay)>16*d){assertEquals("separate Add uses the very same flat material",ref,ca);addFlat++;}
      }
      assertTrue("substantial native surfaces inspected",unchanged>2000&&flat>1250&&addN>1400&&addFlat>400);
      System.out.println("API"+Build.VERSION.SDK_INT+" "+style+" opaque #"+Integer.toHexString(ref)+"; "+unchanged+" stationary nav pixels and "+addN+" Add pixels exact under opposing real source colours");
    }
 }
 @Test public void actualRussianAppearanceRowsAndReachableControls()throws Exception {g.go(3);g.tap(g.text("Language"));g.tap(g.text("Русский"));SubjectPlannerFlowTest.idle(120);g.coldStart();a=g.a;open();String content=SubjectPlannerFlowTest.content(g.decor());for(String s:new String[]{"Прозрачность","Преломление","Призма","Сбросить оформление"})assertTrue(content,content.contains(s));g.saveFrame("appearance-russian");preset("frosted");check(AppearancePrefs.Style.FROSTED,64,40,12);}
}
