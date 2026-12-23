package com.weeknotch.app;

import android.app.Dialog;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.animation.PathInterpolator;
import android.content.ClipData;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import com.weeknotch.app.ScheduleEngine.Lesson;
import com.weeknotch.app.SubjectStore.Subject;
import static com.weeknotch.app.MainActivity.BG;
import static com.weeknotch.app.MainActivity.PANEL;
import static com.weeknotch.app.MainActivity.GLASS;
import static com.weeknotch.app.MainActivity.HI;
import static com.weeknotch.app.MainActivity.WHITE;
import static com.weeknotch.app.MainActivity.FG;
import static com.weeknotch.app.MainActivity.MUTED;
import static com.weeknotch.app.MainActivity.DIM;
import static com.weeknotch.app.MainActivity.RED;

/** Mobile planner: one day's agenda, a reusable subject picker and a single explicit multi-day commit. */
final class WeekPlannerView {
    private static final int DAY=0, ADD=1, EDIT=2, MATCH=-1, WRAP=-2;
    // Chrome deliberately shares the page tokens, with color reserved for subject identity
    // and destructive/error semantics. Allocations here must never determine a subject's color.
    private static final int NO_MOVE=0, INTO=1, OUT=2, LATER=3, EARLIER=4;
    private static final PathInterpolator EASE=new PathInterpolator(.20f,0f,.12f,1f);
    private final MainActivity host;
    private Dialog dialog;
    private Dialog wheel,confirm;
    private LinearLayout root,strip,footer,agendaSection,scene;
    private View ghost;
    private ValueAnimator sceneMotion;
    private int displayedMode=DAY;
    private boolean returnAfterCommit;
    private ListView list;
    private TextView status,timeBtn,autoBtn,endBtn;
    private GlyphAction primary;
    private EditText search,room;
    private SubjectAdapter subjectAdapter;
    private int mode=DAY,day,mask,manual=-1,editDay,editStart,editEnd,pendingScroll;
    private String selectedId,editId,draftRoom="",query="",lastMessage="";
    private List<Lesson> lessons=new ArrayList<>(),undoRows=new ArrayList<>();
    private List<Subject> subjects=new ArrayList<>();
    private final Map<String,Subject> byId=new HashMap<>();
    private final List<List<Lesson>> week=new ArrayList<>(5);
    private final String initial;
    private final int[] offered=new int[5];
    private final List<String> recent=new ArrayList<>();

    WeekPlannerView(MainActivity host,String initialSubjectId,int initialDay){
        this.host=host;initial=initialSubjectId;selectedId=initialSubjectId;
        day=validDay(initialDay)?initialDay:host.todayDay();mask=bit(day);
        for(int i=0;i<5;i++) week.add(new ArrayList<Lesson>());
    }
    boolean isShowing(){return dialog!=null&&dialog.isShowing();}
    void dismiss(){if(dialog!=null)dialog.dismiss();}
    private boolean startInAdd;
    /** The global Add flow opens straight on the subject picker instead of the day agenda. */
    void startAdding(){startInAdd=true;}
    int getDay(){return day;}
    String getSelectedId(){return mode==ADD?selectedId:null;}
    int getScrollOffset(){return list!=null?Math.max(0,list.getFirstVisiblePosition()*d(65)-(list.getChildCount()>0?list.getChildAt(0).getTop():0)):pendingScroll;}
    void restoreScroll(int y){pendingScroll=Math.max(0,y);ListView l=list;if(l!=null)l.post(()->{if(l==list&&isShowing())l.setSelectionFromTop(pendingScroll/Math.max(1,d(65)),-(pendingScroll%Math.max(1,d(65))));});}
    Bundle uiState(){Bundle b=new Bundle();b.putInt("mode",mode);b.putInt("day",day);b.putInt("mask",mask);b.putInt("manual",manual);
        b.putString("selected",selectedId);b.putString("query",query);b.putString("edit",editId);b.putInt("editDay",editDay);
        b.putInt("start",editStart);b.putInt("end",editEnd);b.putString("room",room==null?draftRoom:room.getText().toString());
        if(list!=null){b.putInt("first",list.getFirstVisiblePosition());b.putInt("top",list.getChildCount()>0?list.getChildAt(0).getTop():0);}return b;}
    void restoreUiState(Bundle b){if(b==null)return;day=validDay(b.getInt("day"))?b.getInt("day"):day;mask=b.getInt("mask",bit(day))&31;if(mask==0)mask=bit(day);
        selectedId=b.getString("selected",selectedId);query=b.getString("query","");editId=b.getString("edit");manual=b.getInt("manual",-1);mode=b.getInt("mode",DAY);
        editDay=b.getInt("editDay",day);if(!validDay(editDay))editDay=day;editStart=b.getInt("start",480);editEnd=b.getInt("end",525);draftRoom=b.getString("room","");
        if(mode!=ADD&&(mode!=EDIT||occurrence(editId)==null))mode=DAY;
        if(mode==ADD&&!byId.containsKey(selectedId))selectedId=defaultSubject();
        render();ListView l=list;if(l!=null)l.post(()->{if(l==list)l.setSelectionFromTop(Math.max(0,b.getInt("first")),b.getInt("top"));});}
    private static boolean validDay(int n){return n>=1&&n<=5;}
    private static int bit(int n){return 1<<(n-1);}
    private String tr(String en,String ru){return host.tr(en,ru);}
    private int d(float n){return host.dp(n);}
    private String fmt(int n){return n>=0&&n<1440?host.time(n):"—";}
    private String range(int s,int e){return fmt(s)+"–"+fmt(e);}
    private String mins(int n){return n+tr(" min"," мин");}
    private int tone(Lesson l){Subject s=byId.get(l.subjectId);if(s==null)s=SubjectStore.lookup(subjects,l);
        return SubjectLibraryView.color(s!=null?s.color:SubjectStore.suggestedColor(l.title));}
    private Lesson occurrence(String id){if(id!=null)for(Lesson l:lessons)if(l.id.equals(id))return l;return null;}
    private LinearLayout col(){return host.column();}
    private LinearLayout row(){return host.row();}
    private LinearLayout.LayoutParams lp(int w,int h){return host.lp(w,h);}
    private void pad(View v,int l,int t,int r,int b){host.pad(v,l,t,r,b);}
    private TextView txt(String s,float size,int ink,boolean bold){return host.text(s,size,ink,bold);}
    private void one(TextView t){host.one(t);}
    private void grow(LinearLayout c,View v){c.addView(v,new LinearLayout.LayoutParams(0,WRAP,1));}
    private void divider(LinearLayout c,int l,int r){host.line(c,l,r);}
    private void space(LinearLayout c,int h){c.addView(new View(host),lp(MATCH,h));}
    private void weighted(LinearLayout c,View v){c.addView(v,new LinearLayout.LayoutParams(MATCH,0,1));}
    private TextView button(String s,String tag,Runnable fn){
        TextView t=host.center(s,14,FG,true);one(t);pad(t,14,0,14,0);
        t.setMinHeight(d(48));t.setTag(tag);t.setBackground(host.shape(GLASS,22,0));host.action(t,s,fn);return t;}
    private void footerAction(LinearLayout parent,View action){
        // A single, right-aligned thumb target, not a luminous full-width banner.
        LinearLayout.LayoutParams p=lp(WRAP,48);p.gravity=Gravity.END;parent.addView(action,p);
    }
    /** A settings-style time row: a full native text-button with a changing end value,
     * plus a decorative start label/chevron, in one shared neutral group. */
    private TextView clockField(LinearLayout parent,String role,String tag,Runnable fn){
        FrameLayout line=new FrameLayout(host);line.setMinimumHeight(d(49));parent.addView(line,lp(MATCH,49));
        TextView value=txt("",15,FG,false);value.setTag(tag);value.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        value.setPaddingRelative(d(12),0,d(36),0);one(value);line.addView(value,host.f(MATCH,MATCH,Gravity.CENTER,0,0,0,0));host.action(value,role,fn);
        TextView caption=txt(role,15,FG,true);one(caption);caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.addView(caption,host.f(WRAP,MATCH,Gravity.START|Gravity.CENTER_VERTICAL,14,0,0,0));
        line.addView(host.glyph("right",DIM,14),host.f(16,18,Gravity.END|Gravity.CENTER_VERTICAL,0,0,12,0));return value;
    }
    private void clockText(TextView view,String role,int minutes){if(view!=null){String value=fmt(minutes);view.setText(value);view.setContentDescription(role+", "+value);}}
    private void timeIcon(TextView v){
        android.graphics.drawable.Drawable icon=host.getDrawable(R.drawable.wn_dock_clock).mutate();
        icon.setTint(FG);icon.setBounds(0,0,d(16),d(16));v.setCompoundDrawablesRelative(icon,null,null,null);v.setCompoundDrawablePadding(d(6));
    }
    private int availableTimeWidth(){
        // Android follows system font scaling for both the title and time; reserve enough space
        // for the localized AM/PM form rather than ellipsizing an actual lesson time.
        float scale=host.getResources().getConfiguration().fontScale;
        return Math.round((ScheduleStore.is24Hour(host)?53:68)*Math.max(1f,Math.min(scale,1.50f)));
    }
    /** Real vectors and ordinary labels, in one focusable tap target. The pair is centred as a whole,
     * so text metrics/font fallback cannot push the icon onto the baseline or to the edge of a wide CTA. */
    private final class GlyphAction extends LinearLayout {
        final TextView word;
        GlyphAction(String icon,String title,String meaning,String tag,boolean prominent,Runnable fn){
            super(WeekPlannerView.this.host);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER);setBaselineAligned(false);
            setMinimumHeight(d(48));pad(this,prominent?18:12,0,prominent?18:12,0);setTag(tag);
            setBackground(host.shape(prominent?HI:GLASS,24,0));setClipToOutline(true);
            int ink=prominent?WHITE:FG,sz=prominent?19:17;
            addView(host.glyph(icon,ink,sz),lp(sz,sz));
            word=txt(title,prominent?15:14,ink,true);one(word);word.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams textParams=lp(WRAP,WRAP);textParams.setMarginStart(d(prominent?8:5));addView(word,textParams);
            host.action(this,meaning,fn);
        }
        @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
    }
    private void softHide(){
        View focus=dialog==null||dialog.getWindow()==null?null:dialog.getWindow().getCurrentFocus();
        if(focus!=null){InputMethodManager im=(InputMethodManager)host.getSystemService(Context.INPUT_METHOD_SERVICE);if(im!=null)im.hideSoftInputFromWindow(focus.getWindowToken(),0);focus.clearFocus();}
    }
    private void read(){
        lessons=new ArrayList<>(ScheduleStore.load(host));subjects=new ArrayList<>(SubjectStore.load(host));byId.clear();
        for(Subject s:subjects)byId.put(s.id,s);for(List<Lesson> x:week)x.clear();
        for(Lesson l:ScheduleEngine.sorted(lessons))if(validDay(l.day))week.get(l.day-1).add(l);
        recent.clear();
        try{JSONArray a=new JSONArray(host.getSharedPreferences("weeknotch_planner_ui",Context.MODE_PRIVATE).getString("recent","[]"));
            for(int i=0;i<Math.min(4,a.length());i++){String id=a.optString(i,"");if(byId.containsKey(id)&&!recent.contains(id))recent.add(id);}}
        catch(Exception ignored){}
    }
    private String defaultSubject(){return byId.containsKey(selectedId)?selectedId:!recent.isEmpty()?recent.get(0):subjects.size()==1?subjects.get(0).id:null;}
    private void remember(String id){recent.remove(id);recent.add(0,id);while(recent.size()>4)recent.remove(recent.size()-1);
        JSONArray a=new JSONArray();for(String r:recent)a.put(r);host.getSharedPreferences("weeknotch_planner_ui",Context.MODE_PRIVATE).edit().putString("recent",a.toString()).apply();}
    void show(){
        if(isShowing())return;read();if(initial!=null&&byId.containsKey(initial))mode=ADD;else if(startInAdd&&!subjects.isEmpty()){mode=ADD;selectedId=defaultSubject();}startInAdd=false;
        dialog=new Dialog(host,R.style.WeekInputTheme){
            @Override public void onBackPressed(){if(mode==DAY)super.onBackPressed();else back();}
            @Override public void dismiss(){stopMotion();Window ww=getWindow();if(ww!=null&&!MainActivity.animations())ww.setWindowAnimations(0);super.dismiss();}
        };
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        root=col();root.setTag("planner-root");root.setBackgroundColor(BG);root.setFocusableInTouchMode(true);dialog.setContentView(root);
        Window w=dialog.getWindow();if(w!=null){w.setWindowAnimations(MainActivity.animations()?R.style.WeekPlannerMotion:0);w.setBackgroundDrawable(new ColorDrawable(BG));w.setStatusBarColor(BG);w.setNavigationBarColor(BG);
            if(Build.VERSION.SDK_INT>=29){w.setStatusBarContrastEnforced(false);w.setNavigationBarContrastEnforced(false);}
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
            if(Build.VERSION.SDK_INT>=30)w.setDecorFitsSystemWindows(false);else w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);}
        root.setOnApplyWindowInsetsListener((v,in)->{int l,t,r,b;if(Build.VERSION.SDK_INT>=30){android.graphics.Insets z=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());l=z.left;t=z.top;r=z.right;b=z.bottom;}
            else{l=in.getSystemWindowInsetLeft();t=in.getSystemWindowInsetTop();r=in.getSystemWindowInsetRight();b=in.getSystemWindowInsetBottom();}
            if(v.getPaddingLeft()!=l||v.getPaddingTop()!=t||v.getPaddingRight()!=r||v.getPaddingBottom()!=b)v.setPadding(l,t,r,b);return in;});
        dialog.setOnDismissListener(x->{stopMotion();if(wheel!=null&&wheel.isShowing())wheel.dismiss();if(confirm!=null&&confirm.isShowing())confirm.dismiss();});
        render();dialog.show();WeekBanner.track(host,dialog);if(w!=null)w.setLayout(MATCH,MATCH);root.requestApplyInsets();
    }
    void refresh(){if(mode==EDIT&&room!=null)draftRoom=room.getText().toString();read();
        if(mode==ADD&&!byId.containsKey(selectedId))selectedId=defaultSubject();if(mode==EDIT&&occurrence(editId)==null)mode=DAY;
        int move=returnAfterCommit?OUT:NO_MOVE;returnAfterCommit=false;if(root!=null)render(move);}
    private void back(){softHide();boolean changed=mode!=DAY;mode=DAY;editId=null;query="";manual=-1;mask=bit(day);lastMessage="";render(changed?OUT:NO_MOVE);}

    // Overlay children cannot dispatch touches and do not enter the semantic tree. Crucially, the
    // real next screen and its controls exist from frame zero, even during two rapid switches.
    private void stopMotion(){
        if(sceneMotion!=null){ValueAnimator before=sceneMotion;sceneMotion=null;before.removeAllListeners();before.removeAllUpdateListeners();before.cancel();}
        if(ghost!=null){if(root!=null)root.getOverlay().remove(ghost);ghost=null;}
        if(scene!=null){scene.setAlpha(1f);scene.setTranslationX(0f);scene.setTranslationY(0f);}
    }
    private void animateScene(int move,final View before){
        final LinearLayout live=scene;final boolean sideways=move==LATER||move==EARLIER;
        final float amount=d(sideways?8:7)*((move==EARLIER||move==OUT)?-1f:1f);
        live.setAlpha(.54f);live.setTranslationX(sideways?amount:0);live.setTranslationY(sideways?0:amount);
        // Keep the larger old lists only for the short crossfade. No offscreen bitmap, retained
        // Fragment, input listener or second copy of the active graphics is needed at rest.
        ghost=before;before.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        before.setAlpha(.82f);
        ValueAnimator anim=ValueAnimator.ofFloat(0f,1f);sceneMotion=anim;
        long duration=sideways?168L:move==OUT?170L:190L;
        anim.setDuration(duration);anim.setInterpolator(EASE);
        anim.addUpdateListener(v->{
            if(sceneMotion!=v)return;
            if(!MainActivity.animations()){stopMotion();return;}
            float k=(float)v.getAnimatedValue();
            live.setAlpha(.54f+.46f*k);float shift=(1f-k)*amount;
            live.setTranslationX(sideways?shift:0);live.setTranslationY(sideways?0:shift);
            if(ghost==before){
                float old=1f-Math.min(1f,k*1.52f);before.setAlpha(.82f*old);
                float drift=-amount*.26f*k;before.setTranslationX(sideways?drift:0);before.setTranslationY(sideways?0:drift);
                if(old<=0f){root.getOverlay().remove(before);ghost=null;}
            }
        });
        anim.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){if(sceneMotion==a)stopMotion();}});
        anim.start();
    }
    private void render(){render(NO_MOVE);}
    private void render(int move){
        if(root==null)return;stopMotion();View before=scene;
        boolean animate=move!=NO_MOVE&&before!=null&&isShowing()&&before.isAttachedToWindow()&&before.isLaidOut()&&before.getHeight()>0&&MainActivity.animations();
        if(animate)root.getOverlay().add(before);
        root.removeAllViews();list=null;status=null;primary=null;timeBtn=null;endBtn=null;room=null;search=null;subjectAdapter=null;
        LinearLayout hdr=row();pad(hdr,mode==DAY?18:9,0,12,0);root.addView(hdr,lp(MATCH,56));
        if(mode!=DAY){View back=host.ib("left",tr("Back to day","К расписанию дня"),24,this::back);
            back.setTag("planner-back");back.setBackground(new android.graphics.drawable.InsetDrawable(host.shape(GLASS,24,0),d(3)));
            LinearLayout.LayoutParams bp=lp(48,48);bp.setMarginEnd(d(7));hdr.addView(back,bp);}
        TextView h=txt(mode==DAY?tr("Timetable","Расписание"):mode==ADD?tr("Add lesson","Добавить урок"):tr("Edit lesson","Изменить урок"),mode==DAY?23:21,WHITE,true);h.setTypeface(Typeface.DEFAULT_BOLD);one(h);grow(hdr,h);
        if(mode==DAY){TextView done=button(tr("Done","Готово"),"planner-done",this::dismiss);hdr.addView(done,lp(WRAP,48));}
        else if(mode==ADD){View add=new GlyphAction("plus",tr("Subject","Предмет"),tr("Add subject","Добавить предмет"),"planner-add-subject",false,()->{softHide();host.addSubjectForPlan(firstDay());});hdr.addView(add,lp(WRAP,48));}
        if(mode==ADD){TextView l=txt(tr("Which weekdays?","В какие дни?"),12,MUTED,true);pad(l,18,0,18,3);root.addView(l,lp(MATCH,WRAP));}
        strip=row();pad(strip,2,2,2,2);strip.setBackground(host.shape(PANEL,18,0));
        LinearLayout.LayoutParams days=lp(MATCH,52);days.setMargins(d(14),0,d(14),0);root.addView(strip,days);paintDays();
        scene=col();scene.setTag("planner-scene");scene.setBackgroundColor(BG);weighted(root,scene);displayedMode=mode;
        if(mode==DAY)renderDay();else if(mode==ADD)renderAdd();else renderEdit();
        if(animate)animateScene(move,before);
    }
    private void paintDays(){
        strip.removeAllViews();for(int i=1;i<=5;i++){final int index=i;
            boolean selected=mode==ADD?(mask&bit(i))!=0:i==(mode==EDIT?editDay:day);
            LinearLayout b=col();b.setGravity(Gravity.CENTER);b.setTag("planner-day-"+i);b.setSelected(selected);
            if(selected)b.setBackground(host.shape(HI,16,0));
            LinearLayout dayLabel=row();dayLabel.setGravity(Gravity.CENTER);dayLabel.setBaselineAligned(false);b.addView(dayLabel,lp(MATCH,WRAP));
            if(selected){LinearLayout.LayoutParams cp=lp(14,14);cp.setMarginEnd(d(3));dayLabel.addView(host.glyph("check",WHITE,14),cp);}
            TextView n=host.center(host.dayName(i,true),13,selected?WHITE:FG,true);one(n);dayLabel.addView(n,lp(WRAP,WRAP));
            b.addView(host.center(String.valueOf(week.get(i-1).size()),11,selected?FG:DIM,false),lp(MATCH,WRAP));
            LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(0,MATCH,1);pp.setMargins(d(1),0,d(1),0);strip.addView(b,pp);
            host.action(b,host.dayName(i,false)+", "+host.nLessons(week.get(i-1).size())+(selected?tr(", selected",", выбран"):""),()->pickDay(index));
            b.setOnDragListener((v,e)->handleDrag(index,e));
        }
    }
    private int firstDay(){if((mask&bit(day))!=0)return day;for(int i=1;i<=5;i++)if((mask&bit(i))!=0)return i;return day;}
    private void pickDay(int index){
        if(mode==ADD){int changed=mask^bit(index);if(changed==0){if(status!=null)status.announceForAccessibility(tr("Choose at least one weekday","Нужен хотя бы один день"));return;}
            mask=changed;paintDays();updateAdd();return;}
        if(mode==EDIT){if(index!=editDay){editDay=index;paintDays();updateEdit();}return;}
        if(index!=day){int move=index>day?LATER:EARLIER;day=index;mask=bit(day);lastMessage="";pendingScroll=0;render(move);}
    }
    private void showMessage(String m,boolean bad){if(status==null)return;status.setTextColor(bad?RED:MUTED);if(!m.contentEquals(status.getText()))status.setText(m);status.setVisibility(m.isEmpty()?View.GONE:View.VISIBLE);}
    private TextView message(LinearLayout parent){TextView t=txt("",12,MUTED,false);t.setTag("planner-status");t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        t.setPadding(0,d(2),0,d(5));parent.addView(t,lp(MATCH,WRAP));return t;}
    private ListView list(LinearLayout parent){
        ListView l=new ListView(WeekDialog.inputContext(host));l.setTag("planner-scroll");l.setBackgroundColor(BG);
        // Every tappable child supplies its own neutral ripple. Never show a second OEM-tinted selector.
        l.setSelector(new ColorDrawable(Color.TRANSPARENT));l.setDivider(null);l.setDividerHeight(0);l.setCacheColorHint(Color.TRANSPARENT);
        l.setItemsCanFocus(true);l.setVerticalScrollBarEnabled(false);if(Build.VERSION.SDK_INT>=29)l.setEdgeEffectColor(MUTED);
        l.setClipToPadding(false);pad(l,14,0,14,2);weighted(parent,l);return l;
    }
    private LinearLayout fixedFooter(){divider(root,0,0);LinearLayout f=col();pad(f,16,6,16,8);root.addView(f,lp(MATCH,WRAP));return f;}
    private void renderDay(){
        agendaSection=row();pad(agendaSection,18,4,18,0);scene.addView(agendaSection,lp(MATCH,39));
        TextView title=txt(host.dayName(day,false),17,FG,true);one(title);grow(agendaSection,title);agendaSection.addView(txt(host.nLessons(week.get(day-1).size()),12,MUTED,false));
        List<Lesson> today=week.get(day-1);if(today.isEmpty()){
            LinearLayout empty=col();empty.setGravity(Gravity.CENTER);pad(empty,28,8,28,10);weighted(scene,empty);
            empty.addView(host.glyph("dock-week",DIM,29),lp(42,40));empty.addView(host.center(tr("A clear day","Пока нет уроков"),19,FG,true),lp(MATCH,36));
            TextView hint=host.center(tr("Tap “Add lesson” below to fill this day.","Нажми «Добавить урок» внизу, чтобы заполнить этот день."),14,MUTED,false);empty.addView(hint,lp(MATCH,WRAP));
        }else{list=list(scene);TextView tip=txt(tr("Tap a lesson to edit it. Hold and drag it onto another weekday to move it.","Нажми на урок, чтобы изменить его. Зажми и перетащи его на другой день, чтобы перенести."),12,DIM,false);pad(tip,4,14,4,10);list.addFooterView(tip,null,false);list.setAdapter(new DayRows(today));}
        footer=fixedFooter();if(!lastMessage.isEmpty()){LinearLayout row=row();footer.addView(row,lp(MATCH,WRAP));
            TextView t=txt(lastMessage,12,MUTED,false);t.setTag("planner-status");t.setMaxLines(2);grow(row,t);
            if(!undoRows.isEmpty()){TextView undo=button(tr("Undo","Отменить"),"planner-undo",this::undo);row.addView(undo,lp(WRAP,45));}}
        String addText=tr("Add lesson","Добавить урок");
        View addLesson=new GlyphAction("dock-add",addText,addText,"planner-add",true,()->{if(subjects.isEmpty()){host.addSubjectForPlan(day);return;}
            selectedId=defaultSubject();mode=ADD;mask=bit(day);manual=-1;query="";render(INTO);});
        footerAction(footer,addLesson);
    }
    private final class DayRows extends BaseAdapter {
        final List<Lesson> data;DayRows(List<Lesson> l){data=l;}
        public int getCount(){return data.size();} public Lesson getItem(int i){return data.get(i);}public long getItemId(int i){return i;}
        public View getView(int i,View recycled,ViewGroup parent){
            final Lesson l=getItem(i);LinearLayout wrap=col();
            if(i>0){int gap=l.start-getItem(i-1).end;if(gap>0){
                LinearLayout pause=row();pad(pause,4,0,4,0);pause.setMinimumHeight(d(16));wrap.addView(pause,lp(MATCH,WRAP));
                TextView t=txt((gap<=30?tr("Break","Перемена"):tr("Free time","Окно"))+" · "+mins(gap),11.5f,DIM,false);pause.addView(t,lp(WRAP,WRAP));
                LinearLayout tail=col();tail.setGravity(Gravity.CENTER_VERTICAL);grow(pause,tail);divider(tail,8,0);
            }else divider(wrap,availableTimeWidth()+17,4);}
            // Real flat touch rows: the schedule is one list rather than a stack of outlined cards.
            LinearLayout card=row();card.setTag("planner-lesson-"+l.id);pad(card,4,4,3,4);card.setMinimumHeight(d(50));wrap.addView(card,lp(MATCH,WRAP));
            LinearLayout time=col();time.setGravity(Gravity.CENTER_VERTICAL);TextView start=txt(fmt(l.start),13.5f,FG,true);one(start);time.addView(start);TextView end=txt(fmt(l.end),12,MUTED,false);one(end);time.addView(end);card.addView(time,lp(availableTimeWidth(),WRAP));
            View bar=new View(host);bar.setBackground(host.shape(tone(l),2,0));bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);card.addView(bar,lp(3,26));
            LinearLayout words=col();pad(words,11,0,5,0);grow(card,words);TextView name=txt(l.title,16,FG,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);words.addView(name);
            if(!l.room.isEmpty()){TextView room=txt(tr("Room ","Каб. ")+l.room,12.5f,MUTED,false);one(room);pad(room,0,1,0,0);words.addView(room);}
            card.addView(host.glyph("right",DIM,16),lp(18,24));
            host.action(card,l.title+", "+range(l.start,l.end)+(l.room.isEmpty()?"":", "+l.room),()->edit(l,day));
            card.setOnLongClickListener(v->startDrag(v,l.id,null));return wrap;
        }
    }

    private void renderAdd(){
        LinearLayout caption=row();pad(caption,18,5,14,0);scene.addView(caption,lp(MATCH,37));
        LinearLayout.LayoutParams book=lp(17,17);book.setMarginEnd(d(7));caption.addView(host.glyph("dock-book",MUTED,17),book);
        TextView h=txt(tr("Choose a subject","Выбери предмет"),16,FG,true);one(h);grow(caption,h);
        if(!recent.isEmpty())caption.addView(txt(tr("Recent first","Недавние вверху"),11.5f,DIM,false));
        if(subjects.size()>6){search=new EditText(WeekDialog.inputContext(host));search.setId(View.generateViewId());search.setTag("planner-search");search.setHint(tr("Find a subject","Найти предмет"));search.setTextColor(FG);search.setHintTextColor(DIM);search.setTextSize(15);
            search.setSingleLine(true);search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);search.setBackground(host.shape(GLASS,14,0));pad(search,12,0,12,0);
            search.setText(query);LinearLayout.LayoutParams sp=lp(MATCH,43);sp.setMargins(d(14),0,d(14),d(4));scene.addView(search,sp);
            search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int af){}public void onTextChanged(CharSequence s,int st,int b,int c){query=s.toString();if(subjectAdapter!=null)subjectAdapter.filter();}
                public void afterTextChanged(Editable e){}});
            search.setOnEditorActionListener((v,a,e)->{softHide();return true;});
        }
        list=list(scene);subjectAdapter=new SubjectAdapter();list.setAdapter(subjectAdapter);
        footer=fixedFooter();
        LinearLayout info=row();footer.addView(info,lp(MATCH,WRAP));LinearLayout messageCell=col();grow(info,messageCell);status=message(messageCell);
        autoBtn=button(tr("Auto time","Подобрать"),"planner-auto-time",()->{manual=-1;updateAdd();});LinearLayout.LayoutParams ar=lp(WRAP,48);ar.setMarginStart(d(6));info.addView(autoBtn,ar);
        LinearLayout actions=row();footer.addView(actions,lp(MATCH,WRAP));
        timeBtn=button(tr("Choose time","Выбрать время"),"planner-exact-time",this::pickStart);timeIcon(timeBtn);
        // Keep the secondary time action by the thumb without stretching it across the whole form.
        LinearLayout timeBox=row();grow(actions,timeBox);timeBox.addView(timeBtn,lp(WRAP,48));pad(timeBox,0,0,5,0);
        String addTitle=tr("Add lesson","Добавить урок");primary=new GlyphAction("dock-add",addTitle,addTitle,"planner-save",true,this::saveAdd);actions.addView(primary,lp(WRAP,48));updateAdd();
    }
    private final class SubjectAdapter extends BaseAdapter {
        final List<Subject> filtered=new ArrayList<>();SubjectAdapter(){filter();}
        void filter(){filtered.clear();String q=SubjectStore.normalizeTitle(query);Set<String> seen=new HashSet<>();
            for(String id:recent){Subject s=byId.get(id);if(s!=null&&(q.isEmpty()||SubjectStore.normalizeTitle(s.title).contains(q))){filtered.add(s);seen.add(id);}}
            for(Subject s:subjects)if(!seen.contains(s.id)&&(q.isEmpty()||SubjectStore.normalizeTitle(s.title).contains(q)))filtered.add(s);
            notifyDataSetChanged();}
        public int getCount(){return Math.max(1,filtered.size());}public Subject getItem(int i){return i<filtered.size()?filtered.get(i):null;}public long getItemId(int i){return i;}
        public View getView(int i,View recycled,ViewGroup parent){
            final Subject s=getItem(i);if(s==null){TextView e=txt(tr("No matching subjects","Предметы не найдены"),14,MUTED,false);pad(e,10,12,10,12);return e;}
            boolean on=s.id.equals(selectedId);LinearLayout wrap=col();if(i>0)divider(wrap,55,6);
            LinearLayout b=row();b.setMinimumHeight(d(55));b.setTag("planner-subject-"+s.id);b.setSelected(on);
            if(on)b.setBackground(host.shape(PANEL,12,0));pad(b,6,6,9,6);wrap.addView(b,lp(MATCH,WRAP));
            b.addView(new SubjectAvatarView(host,s),lp(38,38));
            LinearLayout words=col();pad(words,11,0,5,0);grow(b,words);TextView name=txt(s.title,15,FG,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);words.addView(name);
            String detail=mins(s.duration)+(s.room.isEmpty()?"":" · "+tr("Room ","Каб. ")+s.room);
            TextView detailView=txt(detail,12,MUTED,false);one(detailView);words.addView(detailView);
            FrameLayout mark=new FrameLayout(host);mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            if(on){mark.setBackground(host.shape(HI,12,0));mark.addView(host.glyph("check",WHITE,15),new FrameLayout.LayoutParams(d(15),d(15),Gravity.CENTER));}
            b.addView(mark,lp(22,22));
            host.action(b,s.title+", "+detail+(on?tr(", selected",", выбран"):""),()->{softHide();selectedId=s.id;notifyDataSetChanged();updateAdd();});
            b.setOnLongClickListener(v->startDrag(v,null,s.id));return wrap;
        }
    }
    private void enable(View b,boolean yes){if(b!=null){b.setEnabled(yes);b.setAlpha(yes?1:.45f);}}
    private void label(TextView b,String value){if(b!=null){b.setText(value);b.setContentDescription(value);}}
    private void label(GlyphAction b,String value){if(b!=null){b.word.setText(value);b.setContentDescription(value);}}
    private String shortDays(List<Integer> days){StringBuilder a=new StringBuilder();for(int n:days){if(a.length()>0)a.append(", ");a.append(host.dayName(n,true));}return a.toString();}
    private void updateAdd(){
        if(mode!=ADD||primary==null)return;Subject s=byId.get(selectedId);Arrays.fill(offered,-1);
        autoBtn.setVisibility(manual>=0?View.VISIBLE:View.GONE);enable(timeBtn,s!=null);
        if(s==null){label(timeBtn,tr("Start time","Начало урока"));label(primary,tr("Add lesson","Добавить урок"));enable(primary,false);showMessage(tr("Pick a subject above.","Выбери предмет выше."),false);return;}
        List<Integer> blocked=new ArrayList<>();Map<Integer,List<Integer>> byStart=new LinkedHashMap<>();
        for(int i=1;i<=5;i++)if((mask&bit(i))!=0){
            List<Lesson> r=week.get(i-1);int start=manual>=0?manual:PlannerSlots.suggest(r,s.duration,null);
            offered[i-1]=start;if(!PlannerSlots.free(r,start,s.duration,null))blocked.add(i);
            else{List<Integer> ds=byStart.get(start);if(ds==null){ds=new ArrayList<>();byStart.put(start,ds);}ds.add(i);}
        }
        int count=Integer.bitCount(mask);
        String timeLabel=manual>=0?tr("Start · ","Начало · ")+fmt(manual):tr("Change time","Изменить время");
        label(timeBtn,timeLabel);
        if(!blocked.isEmpty()){
            String m=manual>=0&&(manual<480||manual+s.duration>960)?tr("Must fit within 08:00–16:00: ","Урок должен поместиться в 08:00–16:00: "):
                manual>=0?tr("Time conflict: ","Время занято: "):tr("No free slot: ","Нет свободного окна: ");
            showMessage(m+shortDays(blocked)+". "+tr("Nothing will be added until all days fit.","Ни один урок не добавится, пока есть конфликт."),true);
        }else{
            StringBuilder desc=new StringBuilder();
            for(Map.Entry<Integer,List<Integer>> e:byStart.entrySet()){if(desc.length()>0)desc.append("  ·  ");desc.append(shortDays(e.getValue())).append("  ").append(range(e.getKey(),e.getKey()+s.duration));}
            showMessage(desc.toString(),false);
        }
        label(primary,count==1?tr("Add lesson","Добавить урок"):tr("Add on ","Добавить в ")+count+tr(" days"," дн."));
        enable(primary,blocked.isEmpty());
        primary.setContentDescription(primary.word.getText()+", "+s.title+(blocked.isEmpty()?", "+status.getText():""));
    }
    private void pickStart(){
        int t=mode==EDIT?editStart:(manual>=0?manual:offered[firstDay()-1]);if(mode==ADD&&byId.get(selectedId)==null)return;
        if(t<0)t=480;int shown=Math.min(1439,Math.max(0,t));softHide();
        wheel=LessonTimeWheel.show(host,tr("Start time","Начало урока"),shown,v->{
            if(!isShowing())return;if(mode==ADD){manual=v;updateAdd();}
            else if(mode==EDIT){int duration=Math.max(1,Math.min(480,editEnd-editStart));editStart=v;editEnd=v+duration;updateEdit();}
        });
    }
    private void saveAdd(){
        if(mode!=ADD||primary==null||!primary.isEnabled())return;
        Subject offeredSubject=byId.get(selectedId);if(offeredSubject==null)return;
        List<Lesson> made=new ArrayList<>();int[] slots=offered.clone();int days=mask;
        try{
            synchronized(ScheduleStore.class){
                Subject live=null;for(Subject s:SubjectStore.load(host))if(s.id.equals(offeredSubject.id)){live=s;break;}
                if(live==null||live.duration!=offeredSubject.duration||!live.title.equals(offeredSubject.title)||!live.room.equals(offeredSubject.room))
                    throw new IllegalArgumentException("changed");
                List<Lesson> current=new ArrayList<>(ScheduleStore.load(host));
                for(int i=1;i<=5;i++)if((days&bit(i))!=0){
                    // Validate all selected days on a private copy. No partial placement on conflict.
                    Lesson add=SubjectStore.createOccurrence(current,live,i,slots[i-1]);current.add(add);made.add(add);}
                if(made.isEmpty())return;ScheduleStore.save(host,current);
            }
            remember(offeredSubject.id);undoRows=made;day=firstDay();mask=bit(day);mode=DAY;manual=-1;query="";
            lastMessage=offeredSubject.title+" · "+(made.size()==1?fmt(made.get(0).start):host.nLessons(made.size()));
            softHide();notifySaved();
        }catch(IllegalArgumentException ex){
            refresh();showMessage(tr("The timetable changed. Check the times before adding. No lessons were saved.","Расписание изменилось. Проверь время. Ни один урок не добавлен."),true);
        }catch(RuntimeException ex){showMessage(tr("Could not save. Your timetable is unchanged.","Не удалось сохранить. Расписание не изменено."),true);}
    }
    private void edit(Lesson l,int targetDay){
        softHide();mode=EDIT;editId=l.id;draftRoom=l.room;editDay=targetDay;editStart=l.start;editEnd=l.end;
        // A drag previews a move; it doesn't commit or guess a new time without showing it.
        if(targetDay!=l.day&&!PlannerSlots.free(week.get(targetDay-1),editStart,l.end-l.start,l.id)){int s=PlannerSlots.suggest(week.get(targetDay-1),l.end-l.start,l.id);if(s>=0){editStart=s;editEnd=s+l.end-l.start;}}
        render(displayedMode==EDIT?NO_MOVE:INTO);
    }
    private void renderEdit(){
        final Lesson original=occurrence(editId);if(original==null){mode=DAY;render();return;}
        ScrollView sc=new ScrollView(WeekDialog.inputContext(host));if(Build.VERSION.SDK_INT>=29)sc.setEdgeEffectColor(MUTED);sc.setVerticalScrollBarEnabled(false);sc.setFillViewport(false);LinearLayout content=col();pad(content,16,12,16,12);sc.addView(content);weighted(scene,sc);
        LinearLayout nameRow=row();content.addView(nameRow,lp(MATCH,WRAP));View dot=new View(host);dot.setBackground(host.shape(tone(original),5,0));nameRow.addView(dot,lp(10,10));
        TextView name=txt(original.title,20,FG,true);pad(name,8,2,2,2);name.setMaxLines(3);name.setEllipsize(TextUtils.TruncateAt.END);grow(nameRow,name);
        TextView only=txt(tr("Only this lesson changes.","Изменится только этот урок."),12,MUTED,false);pad(only,0,3,0,12);content.addView(only,lp(MATCH,WRAP));
        LinearLayout times=col();times.setBackground(host.shape(PANEL,18,0));times.setClipToOutline(true);content.addView(times,lp(MATCH,WRAP));
        timeBtn=clockField(times,tr("Starts","Начало"),"planner-exact-time",this::pickStart);divider(times,14,14);
        endBtn=clockField(times,tr("Ends","Конец"),"planner-end-time",()->{softHide();wheel=LessonTimeWheel.show(host,tr("End time","Конец урока"),Math.min(1439,Math.max(0,editEnd)),v->{if(isShowing()&&mode==EDIT){editEnd=v;updateEdit();}});});
        TextView lb=txt(tr("Room (optional)","Кабинет (необязательно)"),13,MUTED,true);pad(lb,1,13,0,4);content.addView(lb,lp(MATCH,WRAP));
        room=new EditText(WeekDialog.inputContext(host));room.setId(View.generateViewId());lb.setLabelFor(room.getId());room.setTag("planner-room");room.setSingleLine(true);room.setTextSize(16);room.setTextColor(FG);room.setHintTextColor(DIM);room.setHint(tr("Room number","Номер кабинета"));
        room.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);room.setImeOptions(EditorInfo.IME_ACTION_DONE);room.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        room.setBackground(host.shape(GLASS,13,0));pad(room,13,0,13,0);room.setText(draftRoom);room.setSelection(room.length());content.addView(room,lp(MATCH,48));
        space(content,8);TextView del=button(tr("Delete this lesson","Удалить этот урок"),"planner-delete",this::confirmDelete);del.setTextColor(RED);content.addView(del,lp(MATCH,46));
        footer=fixedFooter();status=message(footer);String saveTitle=tr("Save changes","Сохранить");primary=new GlyphAction("check",saveTitle,saveTitle,"planner-save",true,this::saveEdit);footerAction(footer,primary);updateEdit();
    }
    private void updateEdit(){
        if(mode!=EDIT||primary==null)return;clockText(timeBtn,tr("Starts","Начало"),editStart);clockText(endBtn,tr("Ends","Конец"),editEnd);
        int duration=editEnd-editStart;boolean valid=PlannerSlots.free(week.get(editDay-1),editStart,duration,editId);enable(primary,valid);
        if(editStart<480||editEnd>960||duration<=0)showMessage(tr("Use a start before the end, within 08:00–16:00.","Начало должно быть раньше конца, в пределах 08:00–16:00."),true);
        else if(!valid)showMessage(tr("Another lesson already uses this time.","Это время пересекается с другим уроком."),true);
        else showMessage(host.dayName(editDay,false)+"  ·  "+range(editStart,editEnd)+"  ·  "+mins(duration),false);
    }
    private void saveEdit(){
        if(mode!=EDIT||!primary.isEnabled())return;Lesson original=occurrence(editId);if(original==null)return;
        String rm=room==null?draftRoom:room.getText().toString().trim();
        try{
            synchronized(ScheduleStore.class){
                Lesson live=null;for(Lesson l:ScheduleStore.load(host))if(l.id.equals(editId)){live=l;break;}
                if(live==null||!same(live,original))throw new IllegalArgumentException("changed");
                SubjectStore.saveEdited(host,original.id,new Lesson(original.id,editDay,editStart,editEnd,original.title,rm,original.subjectId),false);
            }
            day=editDay;mask=bit(day);mode=DAY;undoRows.clear();lastMessage=tr("Saved · ","Сохранено · ")+original.title;editId=null;softHide();notifySaved();
        }catch(IllegalArgumentException ex){String why=ex.getMessage();if("changed".equals(why)||"missing".equals(why)){back();refresh();WeekBanner.show(host,dialog,tr("This lesson changed. Open it again.","Урок уже изменён. Открой его заново."));}
            else showMessage(host.errorText(why),true);}
    }
    private void confirmDelete(){
        Lesson old=occurrence(editId);if(old==null)return;softHide();confirm=WeekDialog.builder(host).setTitle(tr("Delete this lesson?","Удалить этот урок?"))
            .setMessage(old.title+" · "+host.dayName(old.day,false)+" · "+range(old.start,old.end)+"\n\n"+tr("The subject and its other lessons will stay.","Предмет и остальные уроки останутся."))
            .setNegativeButton(tr("Cancel","Отмена"),null).setDestructiveButton(tr("Delete","Удалить"),(x,w)->{
                try{synchronized(ScheduleStore.class){
                    List<Lesson> fresh=new ArrayList<>(ScheduleStore.load(host));boolean removed=false;for(int k=0;k<fresh.size();k++)if(same(fresh.get(k),old)){fresh.remove(k);removed=true;break;}
                    if(!removed)throw new IllegalArgumentException("changed");ScheduleStore.save(host,fresh);}
                    day=old.day;mode=DAY;mask=bit(day);editId=null;undoRows.clear();lastMessage=tr("Lesson deleted","Урок удалён");notifySaved();
                }catch(RuntimeException ex){
                    // The old confirmation must not leave stale editable fields on top of a newer occurrence.
                    try{read();Lesson live=occurrence(old.id);if(live==null)back();else edit(live,live.day);}
                    catch(RuntimeException unavailable){back();}
                    String detail="changed".equals(ex.getMessage())?tr("The lesson changed. Nothing was deleted.","Урок изменился. Ничего не удалено."):tr("Could not delete the lesson.","Не удалось удалить урок.");
                    WeekBanner.show(host,dialog,detail);
                }
            }).show();
    }
    private static boolean same(Lesson a,Lesson b){return a.id.equals(b.id)&&a.day==b.day&&a.start==b.start&&a.end==b.end&&a.title.equals(b.title)&&a.room.equals(b.room)&&a.subjectId.equals(b.subjectId);}
    private void undo(){
        if(undoRows.isEmpty())return;
        try{synchronized(ScheduleStore.class){
            List<Lesson> fresh=new ArrayList<>(ScheduleStore.load(host));
            for(Lesson before:undoRows){boolean found=false;for(int k=0;k<fresh.size();k++)if(same(fresh.get(k),before)){fresh.remove(k);found=true;break;}if(!found)throw new IllegalArgumentException("changed");}
            ScheduleStore.save(host,fresh);}
            undoRows.clear();lastMessage=tr("Addition undone","Добавление отменено");notifySaved();
        }catch(RuntimeException e){undoRows.clear();lastMessage=tr("Already edited. Nothing was removed.","Уроки уже изменены. Ничего не удалено.");refresh();}
    }
    private void notifySaved(){if(root!=null)root.performHapticFeedback(Build.VERSION.SDK_INT>=30?HapticFeedbackConstants.CONFIRM:HapticFeedbackConstants.CLOCK_TICK);
        returnAfterCommit=mode==DAY && displayedMode!=DAY;
        host.onScheduleEdited();if(host.planner!=this)refresh();}
    /** Optional drag *onto a large day button*. Selection is just a preview; lifting never writes a hidden change. */
    private static final class Drag {
        final WeekPlannerView owner;final String occurrence,subject;
        Drag(WeekPlannerView owner,String id,String sub){this.owner=owner;occurrence=id;subject=sub;}
    }
    private boolean startDrag(View source,String occurrence,String subject){
        try{boolean shown=source.startDragAndDrop(ClipData.newPlainText("Weeknotch",""),new View.DragShadowBuilder(source),new Drag(this,occurrence,subject),0);
            if(shown){source.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);return true;}}
        catch(IllegalStateException unavailable){}
        if(occurrence!=null){Lesson l=occurrence(occurrence);if(l!=null)edit(l,day);}else if(subject!=null){selectedId=subject;if(subjectAdapter!=null)subjectAdapter.notifyDataSetChanged();updateAdd();}return true;
    }
    private boolean handleDrag(int target,DragEvent e){
        Object o=e.getLocalState();if(!(o instanceof Drag)||((Drag)o).owner!=this)return false;
        Drag token=(Drag)o;switch(e.getAction()){
            case DragEvent.ACTION_DRAG_STARTED:return true;
            case DragEvent.ACTION_DROP:
                if(token.occurrence!=null){Lesson l=occurrence(token.occurrence);if(l==null)return false;root.post(()->{if(isShowing())edit(l,target);});}
                else if(token.subject!=null&&byId.containsKey(token.subject)){root.post(()->{if(isShowing()&&mode==ADD){selectedId=token.subject;mask|=bit(target);paintDays();if(subjectAdapter!=null)subjectAdapter.notifyDataSetChanged();updateAdd();}});}
                return true;
            default:return true;
        }
    }
}

/** Half-open intervals. Prefer appending with a 10-minute break, then any genuine gap;
 * adjacency is permitted when it is the only way to fit. Never shorten a template. */
final class PlannerSlots {
    private static final int OPEN=480,CLOSE=960,REST=10;
    private PlannerSlots(){}
    static boolean free(List<ScheduleEngine.Lesson> rows,int start,int duration,String ignore){
        if(duration<1||duration>CLOSE-OPEN||start<OPEN||start>CLOSE-duration)return false;
        if(rows!=null)for(ScheduleEngine.Lesson l:rows)if(!l.id.equals(ignore)&&start<l.end&&start+duration>l.start)return false;
        return true;
    }
    static int suggest(List<ScheduleEngine.Lesson> rows,int duration,String ignore){
        if(duration<1||duration>CLOSE-OPEN)return -1;
        List<ScheduleEngine.Lesson> sorted=ScheduleEngine.sorted(rows);int end=OPEN, count=0;
        for(ScheduleEngine.Lesson l:sorted)if(!l.id.equals(ignore)){end=Math.max(end,l.end);count++;}
        if(count==0)return OPEN;
        if(free(sorted,end+REST,duration,ignore))return end+REST;
        if(free(sorted,end,duration,ignore))return end;
        // A full tail needn't make a day "full": inspect the morning and internal windows.
        int last=OPEN;boolean prior=false;
        for(ScheduleEngine.Lesson l:sorted){if(l.id.equals(ignore))continue;
            int roomy=last+(prior?REST:0);if(roomy+duration<=l.start)return roomy;
            if(last+duration<=l.start)return last;last=Math.max(last,l.end);prior=true;}
        return -1;
    }
}

