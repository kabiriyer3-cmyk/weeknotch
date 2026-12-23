package com.weeknotch.app;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;

import static android.view.Gravity.*;
import static com.weeknotch.app.ScheduleEngine.Lesson;

public final class MainActivity extends Activity {
 static final int BG=0xff0d0d0d,PANEL=0xff151515,GLASS=0xff191919,HI=0xff2a2a2a,BR=0xff292929,WHITE=0xfff5f5f5,FG=0xffe4e4e4,MUTED=0xffa0a0a0,DIM=0xff8e8e8e,ACCENT=0xff70a8ff,RED=0xffff7373,MATCH=-1,WRAP=-2;
 static final int IMPORT=501,EXPORT=502,BELLPERM=503;
 final Handler handler=new Handler(Looper.getMainLooper());
 FrameLayout root,surface,header,dock,menuLayer;LinearLayout stack,body;ScrollView scroll;
 private LaunchFold intro;
 void playIntro(){
     if(intro!=null||isFinishing()||isDestroyed())return;
     if(!animations()){toast(tr("Animations are disabled in Android.","Анимации отключены в настройках Android."));return;}
     ViewGroup content=findViewById(android.R.id.content);
     intro=new LaunchFold(this,()->intro=null);
     content.addView(intro,MATCH,MATCH);
 }
 private void stopIntro(){if(intro!=null)intro.dismiss();}
 private PageMotion pageMotion;private int pageDirection=1;
 GlassPanel bar,add,popup;LiquidTabBar nav;LiquidSwitch bellSwitch,formatSwitch;TextView mainTimer,nextTimer,exactValue;Track track;
 LessonEditor editor;SubjectLibraryView shelf;WeekPlannerView planner;DayFlowView dayFlow;ContextSelector quickDialog;List<SubjectStore.Subject> subjects=new ArrayList<>();String dayKey="",weekKey="";long epochMinute=Long.MIN_VALUE;
 AppearancePrefs.Config appearance,persistedAppearance;AppearanceSettingsView appearanceUi;TextView appearanceValue;boolean appearanceOpen,appearanceFramePending;int settingsScroll;
 final Runnable appearanceFrame=()->{appearanceFramePending=false;paintAppearance();};
 boolean running,menuOpen,ru;int tab,expanded=1,weekOffset;List<Lesson> lessons=new ArrayList<>();
 final Runnable tick=new Runnable(){public void run(){if(!running)return;ZonedDateTime now=ZonedDateTime.now();
     if(tab==0){ScheduleEngine.State s=ScheduleEngine.state(lessons,now);if(!dayKey.equals(sig(now,s)))refresh();else {updateTimer(s,now);if(mainTimer!=null)updateGlass();}}
     else if(tab==1&&epochMinute!=now.toEpochSecond()/60){epochMinute=now.toEpochSecond()/60;ScheduleEngine.State s=ScheduleEngine.state(lessons,now);if(!weekKey.equals(wsig(now,s)))refresh();}
     handler.postDelayed(this,Math.max(30,1005-System.currentTimeMillis()%1000));}};
 @Override protected void attachBaseContext(Context base){Configuration c=new Configuration(base.getResources().getConfiguration());c.setLocale("ru".equals(ScheduleStore.language(base))?new Locale("ru"):Locale.ENGLISH);super.attachBaseContext(base.createConfigurationContext(c));}
 @Override public void onCreate(Bundle b){super.onCreate(b);ru="ru".equals(ScheduleStore.language(this));shelf=new SubjectLibraryView(this);appearance=persistedAppearance=AppearancePrefs.load(this);reloadData();expanded=todayDay();
     if(b!=null){tab=b.getInt("tab",0);expanded=b.getInt("sel",expanded);weekOffset=b.getInt("weekOff",0);appearanceOpen=tab==3&&b.getBoolean("appearanceOpen");settingsScroll=b.getInt("settingsScroll");}
     Window w=getWindow();w.setStatusBarColor(Color.TRANSPARENT);w.setNavigationBarColor(Color.TRANSPARENT);if(Build.VERSION.SDK_INT>=29){w.setStatusBarContrastEnforced(false);w.setNavigationBarContrastEnforced(false);}
     if(Build.VERSION.SDK_INT>=30){View decor=w.getDecorView();w.setDecorFitsSystemWindows(false);decor.post(()->{WindowInsetsController wc=decor.getWindowInsetsController();if(wc!=null)wc.setSystemBarsAppearance(0,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);});}else w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
     root=new FrameLayout(this);root.setBackgroundColor(BG);setContentView(root);root.setOnApplyWindowInsetsListener((v,ins)->{int l,t,r,bt;if(Build.VERSION.SDK_INT>=30){android.graphics.Insets a=ins.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());l=a.left;t=a.top;r=a.right;bt=a.bottom;}else{l=ins.getSystemWindowInsetLeft();t=ins.getSystemWindowInsetTop();r=ins.getSystemWindowInsetRight();bt=ins.getSystemWindowInsetBottom();}if(root.getPaddingTop()!=t||root.getPaddingBottom()!=bt||root.getPaddingLeft()!=l||root.getPaddingRight()!=r){root.setPadding(l,t,r,bt);sizeDock();updateGlass();}return ins;});
     surface=new FrameLayout(this);surface.setBackgroundColor(BG);root.addView(surface,f(-1,-1,TOP,0,0,0,0));pageMotion=new PageMotion(this,surface);
     buildPage(false);dock=new DockHitSurface();root.addView(dock,f(-1,dockHeight()+2*DockMetrics.MARGIN_Y,BOTTOM,0,0,0,1));buildDock();root.addOnLayoutChangeListener((v,l,t,r,bt,ol,ot,or_,ob)->{if(r-l!=or_-ol||bt-t!=ob-ot){sizeDock();updateGlass();}});root.requestApplyInsets();
     if(LaunchFold.shouldPlay(this,getIntent(),b))playIntro();
     if(b!=null)root.post(()->{if(isFinishing()||isDestroyed())return;
         if(appearanceOpen&&scroll!=null)scroll.scrollTo(0,b.getInt("appearanceScroll"));
         if(b.getBoolean("planner")){planWeek(b.getString("planId"),b.getInt("planDay",todayDay()));if(planner!=null){Bundle state=b.getBundle("plannerUi");if(state!=null)planner.restoreUiState(state);else planner.restoreScroll(b.getInt("planScroll"));}}
         if(b.getBundle("subjectForm")!=null)shelf.restore(b.getBundle("subjectForm"));
         else if(b.getBundle("draft")!=null){editor=new LessonEditor(this,null,b.getBundle("draft"));editor.show();}
         else if(b.getBoolean("quick"))quickAdd();});
 }
 @Override protected void onResume(){super.onResume();reloadAppearance();WidgetProvider.refresh(this);running=true;epochMinute=Long.MIN_VALUE;syncSettings(false);handler.removeCallbacks(tick);handler.post(tick);}
 @Override protected void onPause(){stopIntro();if(pageMotion!=null)pageMotion.finish();persistAppearance();running=false;handler.removeCallbacks(tick);super.onPause();}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);persistAppearance();b.putBoolean("appearanceOpen",appearanceOpen);b.putInt("settingsScroll",settingsScroll);b.putInt("appearanceScroll",appearanceOpen&&scroll!=null?scroll.getScrollY():0);b.putInt("tab",tab);b.putInt("sel",expanded);b.putInt("weekOff",weekOffset);if(editor!=null&&editor.isShowing())b.putBundle("draft",editor.state());
     if(shelf!=null&&shelf.isShowing())b.putBundle("subjectForm",shelf.draft());
     if(planner!=null&&planner.isShowing()){b.putBoolean("planner",true);b.putInt("planDay",planner.getDay());b.putString("planId",planner.getSelectedId());b.putInt("planScroll",planner.getScrollOffset());b.putBundle("plannerUi",planner.uiState());}
     b.putBoolean("quick",quickDialog!=null&&quickDialog.isShowing());}
 @Override protected void onDestroy(){stopIntro();if(pageMotion!=null)pageMotion.finish();if(root!=null)root.removeCallbacks(appearanceFrame);WeekBanner.release(this);if(quickDialog!=null)quickDialog.dismiss();if(shelf!=null)shelf.dismiss();if(editor!=null)editor.dismiss();if(planner!=null)planner.dismiss();super.onDestroy();}
 @Override public void onBackPressed(){if(intro!=null){stopIntro();return;}if(menuOpen){closeMenu(true);return;}if(appearanceOpen){leaveAppearance();return;}if(tab!=0){go(0);return;}super.onBackPressed();}
 static boolean animations(){return ValueAnimator.areAnimatorsEnabled();}
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}int len(int v){return v<0?v:dp(v);}
 String tr(String en,String russian){return ru?russian:en;}Locale loc(){return ru?new Locale("ru"):Locale.ENGLISH;}
 String tabName(int i){return new String[]{tr("Today","Сегодня"),tr("Week","Неделя"),tr("Subjects","Предметы"),tr("Settings","Настройки")}[i];}
 int todayDay(){int n=LocalDate.now().getDayOfWeek().getValue();return n>5?1:n;}
 String dayName(int n,boolean shortName){if(n<1||n>7)return "";String s=DayOfWeek.of(n).getDisplayName(shortName?java.time.format.TextStyle.SHORT:java.time.format.TextStyle.FULL,loc()).replace(".","");return cap(s);}
 String cap(String s){return s.isEmpty()?s:s.substring(0,1).toUpperCase(loc())+s.substring(1);}
 String time(int m){return LocalTime.of(m/60,m%60).format(DateTimeFormatter.ofPattern(ScheduleStore.is24Hour(this)?"HH:mm":"h:mm a",loc()));}
 String range(int a,int b){return time(a)+" – "+time(b);}String date(LocalDate d,String fmt){return cap(d.format(DateTimeFormatter.ofPattern(fmt,loc())));}
 String nLessons(int n){if(!ru)return n+(n==1?" lesson":" lessons");int a=n%10,b=n%100;return n+" "+(a==1&&b!=11?"урок":a>=2&&a<=4&&(b<12||b>14)?"урока":"уроков");}
 String countdown(long n){if(n<0)return "—";return n>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",n/3600,n%3600/60,n%60):String.format(Locale.ROOT,"%02d:%02d",n/60,n%60);}
 List<Lesson> ofDay(int d){return ScheduleEngine.forDay(lessons,d);}String sig(ZonedDateTime n,ScheduleEngine.State s){return n.toLocalDate()+"|"+s.kind+"|"+(s.current==null?"":s.current.id)+"|"+(s.next==null?"":s.next.id);}String wsig(ZonedDateTime n,ScheduleEngine.State s){return n.toLocalDate()+"|"+(s.current==null?"":s.current.id);}
 GradientDrawable shape(int color,float radius,int border){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));if(border!=0)g.setStroke(Math.max(1,dp(.8f)),border);return g;}
 TextView text(String s,float size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",0));v.setIncludeFontPadding(false);v.setGravity(START|CENTER_VERTICAL);return v;}
 void one(TextView v){v.setMaxLines(1);v.setEllipsize(TextUtils.TruncateAt.END);}TextView center(String s,float size,int c,boolean b){TextView v=text(s,size,c,b);v.setGravity(CENTER);return v;}
 FrameLayout.LayoutParams f(int w,int h,int g,int l,int t,int r,int b){FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(len(w),len(h),g);p.setMargins(dp(l),dp(t),dp(r),dp(b));return p;}
 LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(len(w),len(h));}void pad(View v,int l,int t,int r,int b){v.setPadding(dp(l),dp(t),dp(r),dp(b));}
 LinearLayout column(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);return c;}LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(CENTER_VERTICAL);return r;}
 void child(LinearLayout p,View v,int h,int l,int t,int r,int b){LinearLayout.LayoutParams x=lp(-1,h);x.setMargins(dp(l),dp(t),dp(r),dp(b));p.addView(v,x);}
 void space(LinearLayout p,int h){p.addView(new View(this),lp(-1,h));}void line(LinearLayout g,int l,int r){View z=new View(this);z.setBackgroundColor(0xff242424);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,Math.max(1,dp(.65f)));p.setMargins(dp(l),0,dp(r),0);g.addView(z,p);}
 TextView grow(LinearLayout p,String s,float size,int c,boolean b){TextView t=text(s,size,c,b);one(t);p.addView(t,new LinearLayout.LayoutParams(0,-2,1));return t;}
 LinearLayout pair(LinearLayout p,int h,int l,int r){LinearLayout v=row();pad(v,l,0,r,0);p.addView(v,lp(-1,h));return v;}
 void action(View v,String desc,Runnable task){v.setClickable(true);v.setFocusable(true);v.setContentDescription(desc);v.setForeground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x24ffffff),null,shape(0xffffffff,18,0)));v.setOnClickListener(w->task.run());}
 WIcon glyph(String n,int c,float size){return new WIcon(this,n,c,size);}View ib(String n,String label,int size,Runnable click){FrameLayout v=new FrameLayout(this);v.addView(glyph(n,WHITE,size),f(-1,-1,CENTER,0,0,0,0));action(v,label,click);v.setOnTouchListener((w,e)->{if(!animations())return false;int a=e.getActionMasked();if(a==MotionEvent.ACTION_DOWN)w.animate().scaleX(.93f).scaleY(.93f).setDuration(80).start();if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)w.animate().scaleX(1).scaleY(1).setDuration(130).start();return false;});return v;}
 void go(int target){closeMenu(false);if(appearanceOpen){if(target==3){leaveAppearance();return;}persistAppearance();appearanceOpen=false;}if(tab==target){if(scroll!=null)scroll.smoothScrollTo(0,0);return;}pageDirection=target>tab?1:-1;tab=target;if(nav!=null)nav.select(tab,true);buildPage(true);}
 void buildPage(boolean animate){closeMenu(false);appearanceUi=null;appearanceValue=null;dayFlow=null;mainTimer=null;nextTimer=null;track=null;bellSwitch=null;formatSwitch=null;exactValue=null;dayKey="";
     // Only swap the page subtree. The gesture-owning glass bar, buttons, pointer and spring remain attached.
     boolean move=pageMotion.remove(stack,animate);stack=column();surface.addView(stack,f(-1,-1,TOP,0,0,0,0));header=new FrameLayout(this);stack.addView(header,lp(-1,64));buildHeader();
     scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);stack.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));scroll.setClipToPadding(false);pad(scroll,0,0,0,DockMetrics.contentBottom(dockHeight()));body=column();pad(body,0,0,0,2);scroll.addView(body,new ScrollView.LayoutParams(-1,-2));populate();
     scroll.setOnScrollChangeListener((View v,int x,int y,int ox,int oy)->{if(nav!=null)nav.scrollImpulse(y-oy);updateGlass();});body.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or_,ob)->updateGlass());surface.post(this::updateGlass);
     if(move)pageMotion.enter(header,scroll,pageDirection);}
 void populate(){if(tab==0)today();else if(tab==1)week();else if(tab==2)shelf.render(body);else if(appearanceOpen){appearanceUi=new AppearanceSettingsView(this);appearanceUi.render();}else settings();}
 void refresh(){if(body==null)return;int pos=scroll.getScrollY();body.removeAllViews();populate();ScrollView v=scroll;v.post(()->v.scrollTo(0,pos));updateGlass();}
 void buildHeader(){if(tab==3&&appearanceOpen){View back=ib("left",tr("Back to Settings","Назад к настройкам"),20,this::leaveAppearance);back.setTag("appearance-back");back.setBackground(shape(PANEL,19,BR));header.addView(back,f(48,48,START|CENTER_VERTICAL,12,0,0,0));TextView h=text(tr("Appearance","Оформление"),23,WHITE,true);h.setTypeface(Typeface.DEFAULT_BOLD);one(h);header.addView(h,f(-1,-1,START,72,0,12,0));return;}TextView t=text(tabName(tab),23,WHITE,true);t.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));one(t);header.addView(t,f(-2,-1,START,18,0,150,0));if(tab==3)return;if(tab==2){shelf.headerActions(header);return;}
     // One labelled action instead of two unlabelled glyphs: the word says what it does.
     header.addView(pill("compose",tr("Edit","Изменить"),tr("Edit timetable","Изменить расписание"),"header-edit",()->planWeek(null,editorDay())),f(WRAP,42,END|CENTER_VERTICAL,0,0,16,0));}
 /** A compact labelled button: a glyph and a word in one focusable target. */
 View pill(String icon,String word,String meaning,String tag,Runnable click){LinearLayout p=row();p.setGravity(CENTER);p.setTag(tag);p.setBackground(shape(GLASS,21,BR));p.setClipToOutline(true);pad(p,12,0,15,0);p.addView(glyph(icon,WHITE,17),lp(18,18));TextView w=text(word,14.5f,WHITE,true);one(w);w.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams wl=lp(WRAP,WRAP);wl.setMarginStart(dp(7));p.addView(w,wl);action(p,meaning,click);return p;}
 int availableWidth(){int w=root==null?0:Math.round((root.getWidth()-root.getPaddingLeft()-root.getPaddingRight())/getResources().getDisplayMetrics().density);if(w<=0)w=getResources().getConfiguration().screenWidthDp;return w>0?w:390;}
 // The complete dock is one centred cluster, not a row stretched toward
 // opposite screen edges. Nominal dp describe visible faces, never touch halos.
 int navIconSize(){return DockMetrics.ICON;}
 int dockHeight(){return DockMetrics.height(availableWidth());}
 int barWidth(){return DockMetrics.width(availableWidth());}
 int dockSide(){return DockMetrics.side(availableWidth());}
 // These insets are capture space for the lifted lens. They do not paint
 // a larger rail or move an icon when it is tapped.
 int railGutter(){return availableWidth()<341?17:22;}
 FrameLayout.LayoutParams railFrame(){int gx=dp(railGutter()),gy=dp(DockMetrics.GUTTER_Y);FrameLayout.LayoutParams p=f(barWidth(),dockHeight(),START|CENTER_VERTICAL,0,0,0,0);
     p.width+=2*gx;p.height+=2*gy;p.setMarginStart(dp(dockSide())-gx);return p;}
 private FrameLayout.LayoutParams addFrame(boolean menu){int h=dockHeight();FrameLayout.LayoutParams p=f(h,h,END|(menu?BOTTOM:CENTER_VERTICAL),0,0,0,menu?DockMetrics.FACE_BOTTOM:0);p.setMarginEnd(dp(dockSide()));return p;}
 void sizeDock(){
     if(bar==null||add==null)return;
     int h=dockHeight();FrameLayout.LayoutParams desired=railFrame(),old=(FrameLayout.LayoutParams)bar.getLayoutParams();
     if(old.width!=desired.width||old.height!=desired.height||old.getMarginStart()!=desired.getMarginStart()){
         bar.enableElasticRail(dp(railGutter()),dp(DockMetrics.GUTTER_Y));bar.setLayoutParams(desired);
         add.setLayoutParams(addFrame(false));dock.setLayoutParams(f(-1,h+2*DockMetrics.MARGIN_Y,BOTTOM,0,0,0,1));
         if(scroll!=null)pad(scroll,0,0,0,DockMetrics.contentBottom(h));
     }
 }
 void buildDock(){bar=new GlassPanel(this,surface,40);bar.enableElasticRail(dp(railGutter()),dp(DockMetrics.GUTTER_Y));dock.addView(bar,railFrame());nav=new LiquidTabBar(this,bar,tab,this::go);bar.front.addView(nav,f(-1,-1,CENTER,0,0,0,0));bar.afterCapture=nav::backdropChanged;
     add=new GlassPanel(this,surface,40);dock.addView(add,addFrame(false));add.front.addView(ib("dock-add",tr("Add to timetable","Добавить в расписание"),navIconSize(),this::quickAdd),f(-1,-1,CENTER,0,0,0,0));GlassPanel.join(bar,add);paintAppearance();}
 // Invisible vertical comfort margins extend the visible targets on
 // phones without fattening the rail. Standard TouchDelegate would retarget a
 // below-edge tab tap to the *whole rail's centre*. Keep the real finger X and
 // subsequent displacement instead. Ordinary in-bounds touches remain native.
 private final class DockHitSurface extends FrameLayout{
     private final int[] boxPos=new int[2],targetPos=new int[2];private View forwarded;private float offsetX,offsetY;
     DockHitSurface(){super(MainActivity.this);}
     private boolean claim(View v,float x,float y){if(v==null||!v.isShown()||v.getWidth()<1||v.getHeight()<1)return false;
         v.getLocationInWindow(targetPos);float left=targetPos[0]-boxPos[0],top=targetPos[1]-boxPos[1],xx=x-left,yy=y-top;
         int h=v.getHeight(),halo=dp(5);if(xx<0||xx>=v.getWidth()||(yy>=0&&yy<h)||yy< -halo||yy>=h+halo)return false;
         forwarded=v;offsetX=-left;offsetY=-top+Math.max(1f,Math.min(h-1f,yy))-yy;return true;}
     @Override public boolean dispatchTouchEvent(MotionEvent event){int action=event.getActionMasked();
         if(action==MotionEvent.ACTION_DOWN){forwarded=null;getLocationInWindow(boxPos);float x=event.getX(),y=event.getY();
             if(!claim(nav,x,y)&&add!=null&&add.front.getChildCount()>0)claim(add.front.getChildAt(0),x,y);}
         if(forwarded==null)return super.dispatchTouchEvent(event);
         MotionEvent mapped=MotionEvent.obtain(event);boolean consumed;
         try{mapped.offsetLocation(offsetX,offsetY);consumed=forwarded.dispatchTouchEvent(mapped);}finally{mapped.recycle();}
         if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP||!consumed)forwarded=null;
         return consumed||(action==MotionEvent.ACTION_DOWN&&super.dispatchTouchEvent(event));}
 }
 void updateGlass(){if(bar!=null)bar.refresh();if(add!=null)add.refresh();if(popup!=null)popup.refresh();}
 void openMenu(){if(menuOpen){closeMenu(true);return;}menuOpen=true;menuLayer=new FrameLayout(this);root.addView(menuLayer,f(-1,-1,TOP,0,0,0,0));View scrim=new View(this);scrim.setBackgroundColor(0x25000000);menuLayer.addView(scrim,f(-1,-1,TOP,0,0,0,0));scrim.setOnClickListener(v->closeMenu(true));scrim.setContentDescription(tr("Close menu","Закрыть меню"));bar.setVisibility(View.INVISIBLE);if(Build.VERSION.SDK_INT>=31)GlassPanel.Effects.blur(surface,dp(1.6f));
    View right=ib("dock-add",tr("Add to timetable","Добавить в расписание"),navIconSize(),()->{closeMenu(false);quickAdd();});right.setBackground(shape(0xff1b1b1b,dockHeight()*.5f,0));menuLayer.addView(right,addFrame(true));popup=new GlassPanel(this,surface,25,true);popup.setAppearance(appearance);FrameLayout.LayoutParams paper=f(barWidth(),321,START|BOTTOM,0,0,0,DockMetrics.FACE_BOTTOM);paper.setMarginStart(dp(dockSide()));menuLayer.addView(popup,paper);LinearLayout m=column();pad(m,9,8,9,8);popup.front.addView(m,f(-1,-1,TOP,0,0,0,0));LinearLayout h=pair(m,47,10,8);FrameLayout badge=new FrameLayout(this);badge.setBackground(shape(0xff356ebc,16,0));badge.addView(glyph("mark",WHITE,14),f(-1,-1,CENTER,0,0,0,0));h.addView(badge,lp(23,23));pad(grow(h,"Weeknotch",16,WHITE,true),10,0,0,0);h.addView(glyph("both",DIM,16),lp(22,22));line(m,6,6);space(m,5);
    for(int i=0;i<6;i++){final int k=i;String label=i<4?tabName(i):i==4?tr("Add to timetable","Добавить в расписание"):tr("School hours","Школьные часы");String ico=i<4?LiquidTabBar.ICONS[i]:i==4?"plus":"clock";LinearLayout r=pair(m,42,9,7);if(i==tab)r.setBackground(shape(HI,20,0));r.addView(glyph(ico,WHITE,22),lp(29,40));pad(grow(r,label,16,FG,i==tab),10,0,0,0);action(r,label,()->{closeMenu(false);if(k<4)go(k);else if(k==4)quickAdd();else schoolHours();});}
    if(animations()){popup.setPivotX(0);popup.setPivotY(dp(321));popup.setAlpha(.2f);popup.setScaleY(.88f);popup.setTranslationY(dp(8));popup.animate().alpha(1).scaleY(1).translationY(0).setDuration(185).start();}popup.post(this::updateGlass);popup.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);}
 void closeMenu(boolean anim){if(!menuOpen)return;menuOpen=false;FrameLayout stale=menuLayer;GlassPanel old=popup;menuLayer=null;popup=null;if(Build.VERSION.SDK_INT>=31)GlassPanel.Effects.blur(surface,0);bar.setVisibility(View.VISIBLE);if(anim&&animations())old.animate().alpha(0).scaleY(.92f).translationY(dp(6)).setDuration(105).withEndAction(()->root.removeView(stale)).start();else root.removeView(stale);updateGlass();}

 
 String place(Lesson l){return l.room.isEmpty()?"":"  ·  "+tr("Room ","Каб. ")+l.room;}
 void today(){dayFlow=null;mainTimer=null;nextTimer=null;track=null;ZonedDateTime now=ZonedDateTime.now();ScheduleEngine.State s=ScheduleEngine.state(lessons,now);dayKey=sig(now,s);LocalDate dt=now.toLocalDate();int dow=dt.getDayOfWeek().getValue();List<Lesson> list=ofDay(dow);int minute=now.getHour()*60+now.getMinute();boolean weekend=dow>5;
     // The date line says what today holds (how many lessons, until when) instead of a bare "08–16".
     LinearLayout dates=pair(body,38,18,18);grow(dates,date(dt,ru?"EEEE, d MMMM":"EEEE, MMMM d"),13,MUTED,false);dates.addView(text(list.isEmpty()?(weekend?tr("Weekend","Выходной"):tr("No lessons","Без уроков")):nLessons(list.size())+" · "+tr("until ","до ")+time(list.get(list.size()-1).end),12,DIM,false));
     if(s.kind==ScheduleEngine.Kind.EMPTY){emptyToday();return;}boolean a=s.kind==ScheduleEngine.Kind.ACTIVE,b=s.kind==ScheduleEngine.Kind.BREAK,w=s.kind==ScheduleEngine.Kind.WAITING,live=a||b||w,finished=s.kind==ScheduleEngine.Kind.FINISHED||(s.kind==ScheduleEngine.Kind.CLOSED&&!weekend&&!list.isEmpty()&&minute>=ScheduleEngine.CLOSE);Lesson main=a?s.current:s.next;
     String status=a?tr("In class","Идёт урок"):b?tr("On a break","Перемена"):w?tr("Before class","До уроков"):finished?tr("School day complete","Уроки закончились"):weekend?tr("Weekend","Выходные"):list.isEmpty()?tr("No lessons today","Сегодня нет уроков"):minute<ScheduleEngine.OPEN?tr("School hasn’t started yet","Уроки ещё не начались"):tr("Outside school hours","Учебный день не идёт");
     LinearLayout state=row();state.setGravity(CENTER);child(body,state,25,18,16,18,0);View dot=new View(this);dot.setBackground(shape(live?ACCENT:DIM,6,0));state.addView(dot,lp(6,6));TextView txt=text(status,12,MUTED,false);pad(txt,7,0,0,0);state.addView(txt);
     TextView subj=center(live&&main!=null?main.title:finished?tr("Done for today","На сегодня всё"):weekend?tr("Enjoy your weekend","Хороших выходных"):tr("No class now","Сейчас нет урока"),21,WHITE,true);subj.setMaxLines(2);child(body,subj,WRAP,18,4,18,0);
     String meta=live&&main!=null?range(main.start,main.end)+place(main):s.next!=null&&s.nextAt!=null?tr("Next: ","Дальше: ")+whenNext(s,dt)+time(s.next.start):tr("Monday – Friday · 08:00–16:00","Понедельник – пятница · 08:00–16:00");child(body,center(meta,13,MUTED,false),WRAP,18,6,18,0);
     if(live){mainTimer=center("",61,WHITE,true);mainTimer.setTypeface(Typeface.DEFAULT_BOLD);mainTimer.setFontFeatureSettings("tnum");mainTimer.setMaxLines(1);child(body,mainTimer,WRAP,14,9,14,0);child(body,center(a?tr("Until the bell","До звонка"):tr("Until class starts","До начала урока"),13,MUTED,false),WRAP,14,1,14,0);track=new Track(this);child(body,track,3,68,15,68,19);}else space(body,24);
     line(body,18,18);if(s.next!=null){space(body,12);child(body,text(a?tr("Up next","Следом"):tr("Next lesson","Следующий урок"),12,DIM,false),WRAP,18,0,18,3);
         LinearLayout nr=pair(body,WRAP,18,18);LinearLayout left=column();nr.addView(left,new LinearLayout.LayoutParams(0,-2,1));TextView n=text(s.next.title,18,FG,true);one(n);left.addView(n);String rg=whenNext(s,dt)+range(s.next.start,s.next.end)+place(s.next);TextView when=text(rg,12,MUTED,false);one(when);left.addView(when);pad(left,0,0,8,2);
         if(a&&s.nextSeconds>=0){LinearLayout right=column();right.setGravity(END);nr.addView(right,lp(WRAP,WRAP));nextTimer=text("",27,WHITE,true);nextTimer.setFontFeatureSettings("tnum");right.addView(nextTimer);right.addView(text(tr("Starts in","До начала"),12,DIM,false));}space(body,13);line(body,18,18);}
     if(!list.isEmpty()){dayFlow=new DayFlowView(this,list);child(body,dayFlow,98,14,9,14,3);dayFlow.updateTime(now);}
     int done=0;for(Lesson l:list)if(l.end<=minute)done++;LinearLayout sh=pair(body,48,18,18);grow(sh,tr("Today’s lessons","Уроки сегодня"),17,FG,true);if(!list.isEmpty())sh.addView(text(done+(ru?" из ":" of ")+list.size()+tr(" done"," пройдено"),12,DIM,false));
     if(list.isEmpty()){child(body,text(weekend?tr("No lessons at the weekend.","В выходные уроков нет."):tr("No lessons scheduled today.","Сегодня уроков нет."),14,DIM,false),WRAP,18,5,18,weekend?10:2);
         if(!weekend){TextView addToday=text(tr("+ Add a lesson for today","+ Добавить урок на сегодня"),14,ACCENT,true);addToday.setTag("today-add-lesson");pad(addToday,18,0,18,0);child(body,addToday,44,0,0,0,8);action(addToday,addToday.getText().toString(),()->addLesson(dow));}}
     for(int i=0;i<list.size();i++){Lesson l=list.get(i);boolean current=a&&s.current!=null&&l.id.equals(s.current.id);todayRow(l.title,range(l.start,l.end),current?"now":minute>=l.end?"done":"next",lessonInk(l),()->openEditor(l));if(i<list.size()-1&&l.end<list.get(i+1).start&&minute>=l.start&&minute<list.get(i+1).start)todayRow(tr("Break","Перемена"),range(l.end,list.get(i+1).start),"pause",DIM,null);}
     updateTimer(s,now);
 }
 /** "Tomorrow · " or "Mon · " before the next lesson's time; nothing when it is today. */
 String whenNext(ScheduleEngine.State s,LocalDate today){if(s.next==null||s.nextAt==null)return "";LocalDate d=s.nextAt.toLocalDate();if(d.equals(today))return "";return (d.equals(today.plusDays(1))?tr("Tomorrow","Завтра"):dayName(s.next.day,true))+" · ";}
 // One subject keeps its catalog hue everywhere, including after a redraw.
 // A detached legacy lesson still has a stable hue; rendering never rolls a new color.
 int lessonInk(Lesson lesson){SubjectStore.Subject s=SubjectStore.lookup(subjects,lesson);return SubjectLibraryView.color(s!=null?s.color:SubjectStore.suggestedColor(lesson.title));}
 private int completedInk(int color){return Color.rgb((Color.red(color)+2*Color.red(BG))/3,(Color.green(color)+2*Color.green(BG))/3,(Color.blue(color)+2*Color.blue(BG))/3);}
 void todayRow(String subject,String time,String kind,int ink,Runnable command){LinearLayout r=pair(body,43,17,command!=null?12:18);r.addView(glyph(kind,kind.equals("done")?completedInk(ink):ink,16),lp(20,25));pad(grow(r,subject,14,kind.equals("done")||kind.equals("pause")?DIM:FG,kind.equals("now")),8,0,8,0);r.addView(text(time,11,DIM,false));if(command!=null){r.addView(glyph("right",0xff5e5e5e,13),lp(16,20));action(r,subject+", "+time,command);}line(body,44,18);}
 void emptyToday(){boolean ready=!subjects.isEmpty();space(body,30);child(body,glyph("addtable",0xff777777,39),47,18,0,18,0);child(body,center(ready?tr("Your subjects are ready","Предметы готовы"):tr("Your timetable starts here","Здесь будет расписание"),22,FG,true),WRAP,15,15,15,0);child(body,center(tr("Set it up in three steps:","Настрой его за три шага:"),15,MUTED,false),WRAP,20,10,20,12);
     LinearLayout steps=column();steps.setTag("today-steps");steps.setBackground(shape(PANEL,20,0));pad(steps,4,4,4,4);child(body,steps,WRAP,18,0,18,18);
     step(steps,1,tr("Add your subjects","Добавь свои предметы"),tr("Name, room, lesson length and color","Название, кабинет, длительность и цвет"),ready);
     step(steps,2,tr("Place them on weekdays","Расставь их по дням недели"),tr("Each lesson then repeats every week","Каждый урок будет повторяться каждую неделю"),false);
     step(steps,3,tr("Follow the countdown","Следи за обратным отсчётом"),tr("Optional: bell reminders and home-screen widgets","По желанию: напоминания о звонке и виджеты"),false);
     LinearLayout r=row();r.setGravity(CENTER);body.addView(r,lp(-1,53));TextView addBtn=center(ready?tr("Add lessons","Добавить уроки"):tr("Add your first subject","Добавить первый предмет"),15,WHITE,true);addBtn.setTag("today-start");addBtn.setBackground(shape(HI,24,BR));pad(addBtn,21,0,21,0);r.addView(addBtn,lp(WRAP,48));action(addBtn,addBtn.getText().toString(),()->{if(ready)addLesson(todayDay());else addSubjectForPlan(todayDay());});
     TextView demo=center(tr("Try a sample week","Попробовать пример"),14,MUTED,false);child(body,demo,44,38,6,38,0);action(demo,demo.getText().toString(),this::sampleWeek);
     TextView imp=center(tr("Import timetable","Импортировать расписание"),14,MUTED,false);child(body,imp,44,38,0,38,0);action(imp,imp.getText().toString(),this::importSchedule);}
 /** One onboarding step: a numbered (or ticked) badge, a title and a short explanation. */
 void step(LinearLayout list,int n,String title,String detail,boolean done){if(list.getChildCount()>0)line(list,54,12);LinearLayout r=row();pad(r,12,10,12,10);list.addView(r,lp(-1,WRAP));
     FrameLayout badge=new FrameLayout(this);badge.setBackground(shape(done?0xffe4e4e4:HI,14,0));View mark=done?glyph("check",0xff151515,15):center(String.valueOf(n),13,FG,true);badge.addView(mark,f(-1,-1,CENTER,0,0,0,0));r.addView(badge,lp(28,28));
     LinearLayout words=column();pad(words,14,0,0,0);r.addView(words,new LinearLayout.LayoutParams(0,-2,1));TextView t=text(title,15,done?MUTED:FG,true);words.addView(t);TextView d=text(detail,12.5f,DIM,false);pad(d,0,3,0,0);words.addView(d);
     r.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);r.setContentDescription((done?tr("Done: ","Готово: "):n+". ")+title+". "+detail);words.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);}
 void updateTimer(ScheduleEngine.State s,ZonedDateTime now){if(dayFlow!=null)dayFlow.updateTime(now);if(mainTimer!=null){String v=countdown(s.kind==ScheduleEngine.Kind.ACTIVE?s.bellSeconds:s.nextSeconds);if(!v.contentEquals(mainTimer.getText()))mainTimer.setText(v);}if(nextTimer!=null){String v=countdown(s.nextSeconds);if(!v.contentEquals(nextTimer.getText()))nextTimer.setText(v);}
     if(track!=null){int start=480,end=960,n=now.getHour()*60+now.getMinute();if(s.current!=null){start=s.current.start;end=s.current.end;}else if(s.next!=null){end=s.next.start;for(Lesson l:ofDay(now.getDayOfWeek().getValue()))if(l.end<=n)start=l.end;}track.value((n*60+now.getSecond()-start*60f)/(Math.max(1,end-start)*60f));}}
 static final class Track extends View{final Paint p=new Paint(1);float v;Track(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}void value(float x){x=Math.max(0,Math.min(1,x));if(x!=v){v=x;invalidate();}}@Override protected void onDraw(Canvas c){float h=getHeight(),w=getWidth();p.setColor(BR);c.drawRoundRect(0,0,w,h,h/2,h/2,p);if(v>0){p.setColor(0xffc7c7c7);c.drawRoundRect(0,0,w*v,h,h/2,h/2,p);}}}
 LocalDate monday(){return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(weekOffset);}
 String weekRange(LocalDate m){LocalDate fr=m.plusDays(4);return m.getMonth()==fr.getMonth()?m.getDayOfMonth()+" – "+date(fr,"d MMMM"):date(m,"d MMM")+" – "+date(fr,"d MMM");}
 void week(){ZonedDateTime now=ZonedDateTime.now();ScheduleEngine.State st=ScheduleEngine.state(lessons,now);weekKey=wsig(now,st);epochMinute=now.toEpochSecond()/60;LocalDate mon=monday(),today=now.toLocalDate();if(expanded<1||expanded>5)expanded=todayDay();
     // Which week is shown, in words, with a one-tap way back to the current one.
     LinearLayout top=pair(body,58,18,14);LinearLayout heading=column();top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
     TextView which=text(weekLabel()+" · "+nLessons(lessons.size()),12,weekOffset==0?ACCENT:DIM,false);one(which);heading.addView(which);TextView span=text(weekRange(mon),17,FG,true);one(span);pad(span,0,4,0,0);heading.addView(span);
     if(weekOffset!=0){TextView home=center(tr("This week","Текущая"),13,WHITE,true);home.setTag("week-current");home.setBackground(shape(GLASS,19,BR));pad(home,12,0,12,0);LinearLayout.LayoutParams hl=lp(WRAP,38);hl.setMarginEnd(dp(8));top.addView(home,hl);action(home,tr("Back to this week","Вернуться к текущей неделе"),()->{weekOffset=0;expanded=todayDay();refresh();});}
     LinearLayout arr=row();arr.setBackground(shape(GLASS,21,BR));top.addView(arr,lp(84,40));arr.addView(ib("left",tr("Previous week","Предыдущая неделя"),17,()->shiftWeek(-1)),lp(42,40));arr.addView(ib("right",tr("Next week","Следующая неделя"),17,()->shiftWeek(1)),lp(42,40));
     // One weekday picker: the dots show how full each day is, and today is highlighted.
     LinearLayout days=row();days.setBackground(shape(PANEL,25,BR));pad(days,3,3,3,3);child(body,days,64,14,6,14,12);
     for(int i=1;i<=5;i++){final int day=i;LocalDate d=mon.plusDays(i-1);boolean sel=expanded==i,isToday=d.equals(today);int count=ofDay(i).size();LinearLayout c=column();c.setGravity(CENTER);c.setTag("week-day-"+i);if(sel)c.setBackground(shape(HI,22,0));
         c.addView(center(dayName(i,true),11,isToday?ACCENT:sel?FG:DIM,isToday));TextView num=center(""+d.getDayOfMonth(),16,sel?WHITE:MUTED,sel);pad(num,0,3,0,3);c.addView(num);TextView load=center(dots(count),9,sel?FG:DIM,false);one(load);c.addView(load);
         days.addView(c,new LinearLayout.LayoutParams(0,-1,1));c.setSelected(sel);action(c,dayName(i,false)+", "+d.getDayOfMonth()+", "+nLessons(count)+(isToday?", "+tr("today","сегодня"):""),()->{expanded=day;refresh();});}
     // The chosen day in full: times, breaks, rooms, and a direct way to add a lesson.
     LocalDate chosen=mon.plusDays(expanded-1);List<Lesson> ls=ofDay(expanded);boolean live=weekOffset==0&&chosen.equals(today);
     LinearLayout dh=pair(body,40,18,18);grow(dh,dayName(expanded,false)+", "+date(chosen,ru?"d MMMM":"MMMM d"),16,FG,true);if(!ls.isEmpty())dh.addView(text(nLessons(ls.size()),12,DIM,false));
     LinearLayout card=column();card.setTag("week-day-card");card.setBackground(shape(PANEL,20,0));card.setClipToOutline(true);child(body,card,WRAP,14,0,14,0);
     if(ls.isEmpty()){TextView e=text(tr("No lessons on this day yet.","На этот день уроков пока нет."),14,MUTED,false);pad(e,16,0,16,0);card.addView(e,lp(-1,54));}
     for(int k=0;k<ls.size();k++){Lesson l=ls.get(k);if(k>0){int gap=l.start-ls.get(k-1).end;if(gap>0){LinearLayout br=row();pad(br,16,0,16,0);card.addView(br,lp(-1,26));TextView bt=text((gap<=30?tr("Break","Перемена"):tr("Free time","Окно"))+" · "+gap+tr(" min"," мин"),11.5f,DIM,false);one(bt);br.addView(bt,lp(WRAP,WRAP));LinearLayout tail=column();br.addView(tail,new LinearLayout.LayoutParams(0,-2,1));line(tail,8,0);}else line(card,16,16);}
         weekRow(card,l,live&&st.current!=null&&l.id.equals(st.current.id));}
     line(card,16,16);LinearLayout addRow=row();addRow.setTag("week-add-lesson");pad(addRow,16,0,16,0);card.addView(addRow,lp(-1,52));addRow.addView(glyph("plus",ACCENT,17),lp(20,20));TextView at=text(tr("Add lesson","Добавить урок"),15,ACCENT,true);one(at);pad(at,10,0,0,0);addRow.addView(at,new LinearLayout.LayoutParams(0,-2,1));final int target=expanded;action(addRow,tr("Add lesson on ","Добавить урок: ")+dayName(target,false),()->addLesson(target));
     child(body,text(tr("Tap a lesson to change its time or room. The timetable repeats every school week.","Нажми на урок, чтобы изменить время или кабинет. Расписание повторяется каждую учебную неделю."),12,DIM,false),WRAP,18,12,18,0);}
 /** A full lesson row: start and end, the subject's color, title, room and an edit chevron. */
 void weekRow(LinearLayout card,Lesson l,boolean now){LinearLayout r=row();r.setTag("week-lesson-"+l.id);r.setMinimumHeight(dp(56));pad(r,16,7,12,7);card.addView(r,lp(-1,WRAP));
     LinearLayout t=column();TextView from=text(time(l.start),13.5f,now?WHITE:FG,true);one(from);t.addView(from);TextView to=text(time(l.end),12,MUTED,false);one(to);pad(to,0,2,0,0);t.addView(to);r.addView(t,lp(timeColumn(),WRAP));
     View bar=new View(this);bar.setBackground(shape(lessonInk(l),2,0));bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);r.addView(bar,lp(3,30));
     LinearLayout w=column();pad(w,12,0,6,0);r.addView(w,new LinearLayout.LayoutParams(0,-2,1));TextView name=text(l.title,15.5f,FG,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);w.addView(name);
     String sub=now?tr("Now","Сейчас"):"";if(!l.room.isEmpty())sub+=(sub.isEmpty()?"":" · ")+tr("Room ","Каб. ")+l.room;if(!sub.isEmpty()){TextView m=text(sub,12.5f,now?ACCENT:MUTED,false);one(m);pad(m,0,2,0,0);w.addView(m);}
     r.addView(glyph("right",DIM,15),lp(18,22));action(r,l.title+", "+range(l.start,l.end)+(l.room.isEmpty()?"":", "+tr("room ","кабинет ")+l.room),()->openEditor(l));}
 int timeColumn(){float scale=getResources().getConfiguration().fontScale;return Math.round((ScheduleStore.is24Hour(this)?50:68)*Math.max(1f,Math.min(scale,1.5f)));}
 String dots(int n){if(n<=0)return "–";StringBuilder b=new StringBuilder();for(int i=0;i<Math.min(8,n);i++)b.append('•');if(n>8)b.append('+');return b.toString();}
 String weekLabel(){int n=weekOffset,k=Math.abs(n);if(n==0)return tr("This week","Эта неделя");if(n==1)return tr("Next week","Следующая неделя");if(n==-1)return tr("Last week","Прошлая неделя");if(!ru)return n>0?"In "+k+" weeks":k+" weeks ago";int u=k%10,h=k%100;String w=u==1&&h!=11?"неделю":u>=2&&u<=4&&(h<12||h>14)?"недели":"недель";return n>0?"Через "+k+" "+w:k+" "+w+" назад";}
 void shiftWeek(int n){weekOffset=Math.max(-2600,Math.min(2600,weekOffset+n));refresh();}
 void showSubjects(){if(planner!=null&&planner.isShowing())planner.dismiss();go(2);}
 void quickAdd(){closeMenu(false);if(quickDialog!=null&&quickDialog.isShowing())return;String subjectLabel=tr("Add subject","Добавить предмет"),lessonLabel=tr("Add lesson","Добавить урок");boolean empty=subjects.isEmpty();View anchor=add!=null&&add.front.getChildCount()>0?add.front.getChildAt(0):null;quickDialog=ContextSelector.openQuick(this,anchor,tr("Add to timetable","Добавить в расписание"),empty?new String[]{subjectLabel,lessonLabel}:new String[]{lessonLabel,subjectLabel},empty?new String[]{"list","cal"}:new String[]{"cal","list"},i->{boolean make=empty?i==0:i==1;if(make)shelf.open(null,0,null);else addLesson(editorDay());});}
 /** Straight to the subject picker for one weekday. Without subjects, create one first and then place it. */
 void addLesson(int day){closeMenu(false);int d=Math.max(1,Math.min(5,day));if(subjects.isEmpty()){addSubjectForPlan(d);return;}if(planner!=null&&planner.isShowing())planner.dismiss();planner=new WeekPlannerView(this,null,d);planner.startAdding();planner.show();}
 void addSubjectForPlan(int day){shelf.open(null,Math.max(1,Math.min(5,day)),null);}
 void planWeek(String id,int day){closeMenu(false);if(planner!=null&&planner.isShowing())planner.dismiss();planner=new WeekPlannerView(this,id,Math.max(1,Math.min(5,day)));planner.show();}
 void reloadData(){subjects=new ArrayList<>(SubjectStore.load(this));lessons=new ArrayList<>(ScheduleStore.load(this));}
 void onScheduleEdited(){reloadData();refresh();if(planner!=null&&planner.isShowing())planner.refresh();}
 LinearLayout group(){LinearLayout g=column();g.setBackground(shape(PANEL,23,0));g.setClipToOutline(true);child(body,g,WRAP,14,0,14,14);return g;}
 TextView setting(LinearLayout g,String name,String value,String ico,Runnable command){if(g.getChildCount()>0)line(g,0,0);LinearLayout r=pair(g,49,14,12);pad(grow(r,name,15.5f,FG,false),0,0,8,0);TextView v=text(value,14.5f,0xffcccccc,false);one(v);v.setMaxWidth(dp(147));r.addView(v);if(ico!=null)r.addView(glyph(ico,0xff666666,15),lp(17,21));if(command!=null)action(r,name+(value.isEmpty()?"":": "+value),command);return v;}
 LiquidSwitch toggleRow(LinearLayout g,String label,boolean on,LiquidSwitch.Change cb){if(g.getChildCount()>0)line(g,0,0);LinearLayout r=pair(g,51,14,10);TextView l=grow(r,label,15.5f,FG,false);LiquidSwitch sw=new LiquidSwitch(this,label,on,cb);sw.setAppearance(appearance);r.addView(sw,lp(68,48));l.setLabelFor(sw.getId());l.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);r.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);r.setOnClickListener(v->sw.performClick());r.setFocusable(false);return sw;}
 void settings(){
     section(tr("Timetable","Расписание"));LinearLayout p=group();setting(p,tr("Edit timetable","Изменить расписание"),"","right",()->planWeek(null,editorDay()));setting(p,tr("Subjects","Предметы"),shelf.count(subjects.size()),"right",this::showSubjects);TextView hours=setting(p,tr("School hours","Школьные часы"),tr("Mon – Fri · 08:00–16:00","Пн – Пт · 08:00–16:00"),null,this::schoolHours);hours.setMaxWidth(dp(200));if(lessons.isEmpty())setting(p,tr("Try a sample week","Попробовать пример"),"","right",this::sampleWeek);
     section(tr("Reminders","Напоминания"));p=group();bellSwitch=toggleRow(p,tr("Bell reminders","Напоминания о звонке"),bellActive(),this::requestBell);
     if(Build.VERSION.SDK_INT>=31)exactValue=setting(p,tr("Exact timing","Точные звонки"),canExact()?tr("Allowed","Разрешено"):tr("Standard","Обычные"),"right",this::exactTiming);
     section(tr("Display","Отображение"));p=group();TextView languageValue=setting(p,tr("Language","Язык"),ru?"Русский":"English","both",this::languagePicker);((View)languageValue.getParent()).setTag("language-setting");appearanceValue=setting(p,tr("Appearance","Оформление"),AppearanceSettingsView.name(this,appearance.style),"right",this::openAppearance);((View)appearanceValue.getParent()).setTag("open-appearance");
     formatSwitch=toggleRow(p,tr("24-hour time","24-часовой формат"),ScheduleStore.is24Hour(this),value->{ScheduleStore.set24Hour(this,value);return ScheduleStore.is24Hour(this);});
     TextView widgetValue=setting(p,tr("Home-screen widgets","Виджеты рабочего стола"),"","right",this::widgets);((View)widgetValue.getParent()).setTag("widgets-setting");
     section(tr("Backup","Резервная копия"));p=group();setting(p,tr("Export timetable","Экспорт расписания"),"","right",this::exportSchedule);setting(p,tr("Import timetable","Импорт расписания"),"","right",this::importSchedule);
     String version="1.3.2";try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(PackageManager.NameNotFoundException ignored){}
     child(body,center(tr("Weeknotch for Android · v","Weeknotch для Android · v")+version,12,0xff777777,false),WRAP,16,22,16,0);}
 /** A small heading over a settings group, so related rows read as one section. */
 void section(String title){TextView h=text(title,13,DIM,true);if(Build.VERSION.SDK_INT>=28)h.setAccessibilityHeading(true);child(body,h,WRAP,20,10,20,8);}
 void openAppearance(){if(tab!=3||appearanceOpen)return;settingsScroll=scroll==null?0:scroll.getScrollY();appearanceOpen=true;pageDirection=1;buildPage(true);}
 void leaveAppearance(){if(!appearanceOpen)return;persistAppearance();appearanceOpen=false;pageDirection=-1;buildPage(true);ScrollView v=scroll;if(v!=null)v.post(()->v.scrollTo(0,settingsScroll));}
 void changeAppearance(AppearancePrefs.Config next,boolean commit){
     if(next==null)return;if(!next.equals(appearance)){appearance=next;if(appearanceUi!=null)appearanceUi.sync(next);
         // Scroll/drag, USB mouse and stylus callbacks may outpace the display. Coalesce
         // real material rebinding to at most one pass per vsync without recreating the dock.
         if(root!=null&&!appearanceFramePending){appearanceFramePending=true;root.postOnAnimation(appearanceFrame);}}
     if(commit)persistAppearance();
 }
 void persistAppearance(){if(appearance==null||appearance.equals(persistedAppearance))return;
     try{persistedAppearance=AppearancePrefs.save(this,appearance);}catch(RuntimeException e){toast(tr("Could not save your appearance.","Не удалось сохранить оформление."));}}
 private void reloadAppearance(){AppearancePrefs.Config disk=AppearancePrefs.load(this);if(!disk.equals(appearance)){
     appearance=persistedAppearance=disk;if(appearanceUi!=null)appearanceUi.sync(disk);paintAppearance();}else persistedAppearance=disk;}
 private void paintAppearance(){if(appearance==null)return;if(bar!=null)bar.setAppearance(appearance);if(add!=null)add.setAppearance(appearance);
     if(nav!=null)nav.setAppearance(appearance);if(popup!=null)popup.setAppearance(appearance);
     if(bellSwitch!=null)bellSwitch.setAppearance(appearance);if(formatSwitch!=null)formatSwitch.setAppearance(appearance);
     if(appearanceUi!=null)appearanceUi.applyMaterial(appearance);
     if(appearanceValue!=null)appearanceValue.setText(AppearanceSettingsView.name(this,appearance.style));updateGlass();}
 void syncSettings(boolean animate){if(tab!=3)return;if(bellSwitch!=null)bellSwitch.sync(bellActive(),animate);if(formatSwitch!=null)formatSwitch.sync(ScheduleStore.is24Hour(this),animate);if(exactValue!=null)exactValue.setText(canExact()?tr("Allowed","Разрешено"):tr("Standard","Обычные"));}
 WeekDialog.Builder alert(){return WeekDialog.builder(this);}
 void toast(String x){WeekBanner.show(this,x);}void info(String title,String message){alert().setTitle(title).setMessage(message).setPositiveButton("OK",null).show();}
 void schoolHours(){info(tr("School hours","Школьные часы"),tr("Monday to Friday, 08:00–16:00. Timers use the local time on your phone. Each lesson can have its own start and end time.","С понедельника по пятницу, с 08:00 до 16:00. Таймеры используют местное время телефона. У каждого урока можно задать своё время начала и конца."));}
 void languagePicker(){ContextSelector.open(this,root.findViewWithTag("language-setting"),tr("Language","Язык"),new String[]{"English","Русский"},null,ru?1:0,false,i->{boolean nr=i==1;if(ru!=nr){ScheduleStore.setLanguage(this,nr?"ru":"en");recreate();}});}
 static final String BELL_CHANNEL="school_bells_v1";
 boolean channelBlocked(){NotificationManager n=getSystemService(NotificationManager.class);NotificationChannel c=n==null?null:n.getNotificationChannel(BELL_CHANNEL);return c!=null&&c.getImportance()==NotificationManager.IMPORTANCE_NONE;}
 boolean notifyAllowed(){NotificationManager n=getSystemService(NotificationManager.class);return (Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)&&n!=null&&n.areNotificationsEnabled()&&!channelBlocked();}
 boolean bellActive(){return ScheduleStore.bellsEnabled(this)&&notifyAllowed();}
 boolean requestBell(boolean on){if(!on){ScheduleStore.setBellsEnabled(this,false);return false;}if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},BELLPERM);return false;}if(!notifyAllowed()){notificationsOff();return false;}ScheduleStore.setBellsEnabled(this,true);return bellActive();}
 void notificationsOff(){alert().setTitle(tr("Notifications are off","Уведомления выключены")).setMessage(tr("Allow notifications in Android settings, then enable bell reminders here.","Разреши уведомления в настройках Android, затем включи здесь напоминания.")).setPositiveButton(tr("Android settings","Настройки Android"),(d,w)->{Intent i=new Intent(channelBlocked()?android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS:android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());if(channelBlocked())i.putExtra(android.provider.Settings.EXTRA_CHANNEL_ID,BELL_CHANNEL);try{startActivity(i);}catch(ActivityNotFoundException e){toast(tr("Open Weeknotch in Android notification settings.","Открой Weeknotch в настройках уведомлений Android."));}}).setNegativeButton(tr("Not now","Не сейчас"),null).show();}
 @Override public void onRequestPermissionsResult(int code,String[] perms,int[] res){super.onRequestPermissionsResult(code,perms,res);if(code!=BELLPERM)return;boolean ok=res.length>0&&res[0]==PackageManager.PERMISSION_GRANTED&&notifyAllowed();ScheduleStore.setBellsEnabled(this,ok);syncSettings(true);if(!ok){if(Build.VERSION.SDK_INT>=33&&!shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))notificationsOff();else toast(tr("Reminders are off.","Напоминания выключены."));}}
 boolean canExact(){AlarmManager alarms=getSystemService(AlarmManager.class);return Build.VERSION.SDK_INT<31||alarms!=null&&alarms.canScheduleExactAlarms();}
 void exactTiming(){if(Build.VERSION.SDK_INT<31)return;String title=tr("Exact timing","Точные звонки");if(canExact()){info(title,tr("Android allows precise updates at lesson boundaries. Bell notifications are controlled separately.","Android разрешает обновления на границах уроков без обычной задержки. Уведомления о звонке включаются отдельно."));return;}
    alert().setTitle(title).setMessage(tr("Optional: let Weeknotch update widgets and enabled reminders at lesson boundaries. Without this permission Android may delay background updates.","По желанию можно разрешить Weeknotch вовремя обновлять виджеты и напоминания. Без разрешения Android может задерживать фоновые обновления.")).setPositiveButton(tr("Open Android settings","Открыть настройки Android"),(d,w)->{try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(ActivityNotFoundException|SecurityException e){info(title,tr("Check Special app access → Alarms & reminders, if your device supports it.","Открой Специальный доступ → Будильники и напоминания, если это поддерживается телефоном."));}}).setNegativeButton(tr("Not now","Не сейчас"),null).show();}
 void widgets(){String title=tr("Home-screen widgets","Виджеты рабочего стола");ContextSelector.open(this,root.findViewWithTag("widgets-setting"),title,new String[]{tr("Countdown · compact","Таймер · компактный"),tr("Agenda · wide","Расписание · широкий")},new String[]{"clock","list"},-1,false,i->{AppWidgetManager aw=AppWidgetManager.getInstance(this);ComponentName key=i==0?new ComponentName(this,WidgetProvider.class):new ComponentName(this,AgendaWidgetProvider.class);try{if(aw!=null&&aw.isRequestPinAppWidgetSupported()&&aw.requestPinAppWidget(key,null,null))return;}catch(SecurityException ignored){}info(title,tr("Long-press an empty space on the home screen → Widgets → Weeknotch. Drag a widget into place.","Зажми пустое место на рабочем столе → Виджеты → Weeknotch. Перетащи нужный виджет."));});}
 void sampleWeek(){if(!lessons.isEmpty())return;alert().setTitle(tr("Try a sample week?","Добавить пример расписания?")).setMessage(tr("Add an editable timetable for Monday through Friday. Any lesson can be changed or removed.","Добавится пример с понедельника по пятницу. Любой урок можно изменить или удалить.")).setPositiveButton(tr("Add sample","Добавить"),(d,w)->{try{SubjectStore.applySample(this);onScheduleEdited();if(tab!=0)go(0);toast(tr("Sample week added","Пример расписания добавлен"));}catch(RuntimeException e){toast(tr("Could not save your timetable.","Не удалось сохранить расписание."));}}).setNegativeButton(tr("Cancel","Отмена"),null).show();}
 boolean saveLessons(List<Lesson> list){try{ScheduleStore.save(this,list);onScheduleEdited();return true;}catch(RuntimeException e){toast(tr("Could not save your timetable.","Не удалось сохранить расписание."));return false;}}
 void openEditor(Lesson l){closeMenu(false);if(l==null){quickAdd();return;}if(editor!=null&&editor.isShowing())return;editor=new LessonEditor(this,l,null);editor.show();}
 int editorDay(){return tab==1&&expanded>0?expanded:todayDay();}
 void savedEditor(String id,Lesson value){saveOccurrence(editor!=null&&editor.original==null?null:id,value,false);}
 private void saveOccurrence(String originalId,Lesson value,boolean allowCreate){
     try{SubjectStore.saveEdited(this,originalId,value,allowCreate);if(editor!=null)editor.dismiss();onScheduleEdited();toast(tr("Lesson saved","Урок сохранён"));}
     catch(IllegalArgumentException ex){String issue=ex.getMessage();if("newSubject".equals(issue)&&!allowCreate){alert().setTitle(tr("Add this subject?","Добавить этот предмет?")).setMessage(value.title+"\n\n"+tr("This name isn’t in your subject shelf. Save it as a new subject and use it for this lesson? Other lessons won’t change.","Такого названия нет в библиотеке. Создать предмет и привязать к нему этот урок? Другие уроки не изменятся.")).setNegativeButton(tr("Back","Назад"),null).setPositiveButton(tr("Add and save","Добавить и сохранить"),(d,w)->saveOccurrence(originalId,value,true)).show();}
         else toast("missing".equals(issue)?tr("This lesson is no longer available.","Этого урока уже нет в расписании."):errorText(issue==null?"save":issue));}
     catch(RuntimeException ex){toast(tr("Could not save your timetable.","Не удалось сохранить расписание."));}}
 void deleteLesson(Lesson l){alert().setTitle(tr("Delete lesson?","Удалить урок?")).setMessage(dayName(l.day,true)+" · "+range(l.start,l.end)+"\n"+l.title).setDestructiveButton(tr("Delete","Удалить"),(d,w)->{ArrayList<Lesson>x=new ArrayList<>(lessons);x.removeIf(k->k.id.equals(l.id));if(saveLessons(x)){if(editor!=null)editor.dismiss();toast(tr("Lesson removed","Урок удалён"));}}).setNegativeButton(tr("Cancel","Отмена"),null).show();}
 String errorText(String code){switch(code){case "title":return tr("Enter a subject (up to 120 characters).","Введи предмет (до 120 символов).");case "room":return tr("The room name is too long.","Название кабинета слишком длинное.");case "overlap":return tr("Another lesson already uses part of this time.","На часть этого времени уже назначен урок.");case "time":return tr("Choose a start before the end, both from 08:00 to 16:00.","Начало должно быть раньше конца, в пределах 08:00–16:00.");case "day":return tr("Choose a weekday.","Выбери день с понедельника по пятницу.");default:return tr("This lesson could not be saved.","Не удалось сохранить этот урок.");}}
 void importSchedule(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/json","text/plain","application/octet-stream"});i.addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,IMPORT);}catch(ActivityNotFoundException e){toast(tr("No document picker is available.","Не найдено приложение для выбора файла."));}}
 void exportSchedule(){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"Weeknotch-timetable.json");try{startActivityForResult(i,EXPORT);}catch(ActivityNotFoundException e){toast(tr("No document picker is available.","Не найдено приложение для выбора файла."));}}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null||(request!=IMPORT&&request!=EXPORT))return;final Uri uri=data.getData();final boolean exporting=request==EXPORT;
    new Thread(()->{try{if(exporting){String json=SubjectStore.exportBackup(this);try(OutputStream o=getContentResolver().openOutputStream(uri,"wt")){if(o==null)throw new IOException();o.write(json.getBytes(StandardCharsets.UTF_8));o.flush();}runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())toast(tr("Timetable exported","Расписание экспортировано"));});}
        else {String json;try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){if(in==null)throw new IOException();byte[] buf=new byte[8192];int count,n=0;while((count=in.read(buf))!=-1){n+=count;if(n>4*SubjectStore.MAX_BACKUP_CHARS)throw new IllegalArgumentException();out.write(buf,0,count);}json=new String(out.toByteArray(),StandardCharsets.UTF_8);}
            final SubjectStore.Backup imp=SubjectStore.parseBackup(json);runOnUiThread(()->{if(isFinishing()||isDestroyed())return;alert().setHeaderIcon("cal",0xffb7ccef).setTitle(tr("Import timetable?","Импортировать расписание?")).setMessage(shelf.count(imp.subjects.size())+" · "+nLessons(imp.lessons.size())+". "+tr("This replaces the subject shelf and the weekly timetable on this phone.","Это заменит библиотеку предметов и недельное расписание на этом телефоне.")).setPositiveButton(tr("Import","Импортировать"),(q,v)->{try{SubjectStore.restore(this,imp);onScheduleEdited();toast(tr("Timetable imported","Расписание импортировано"));}catch(RuntimeException e){toast(tr("Could not restore this timetable.","Не удалось восстановить расписание."));}}).setNegativeButton(tr("Cancel","Отмена"),null).show();});}}
        catch(Exception e){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())info(exporting?tr("Export failed","Ошибка экспорта"):tr("Import failed","Ошибка импорта"),exporting?tr("Could not write the file. Try another folder.","Не удалось записать файл. Попробуй другую папку."):tr("Choose a valid Weeknotch JSON file. Your existing lessons were not changed.","Выбери корректный JSON-файл Weeknotch. Твои уроки не изменились."));});}},"Weeknotch-Documents").start();}
}

