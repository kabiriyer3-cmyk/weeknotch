package com.weeknotch.app;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.SeekBar;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Read-only, scrubbable school-day ribbon. Nothing here mutates the timetable or the real clock. */
public final class DayFlowView extends View {
    private static final int PAPER=0xff151618,EDGE=0xff282a2d,INK=0xfff0f1f3,MUTED=0xffa4a8ae,
        TICK=0xff9297a0,PAST=0xff404248,FUTURE=0xff55585f,GAP=0xff4a4b50,BLUE=0xffa8c8ff;
    private static final Typeface REG=Typeface.create("sans-serif",Typeface.NORMAL),
        MED=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF rect=new RectF();
    private final Path path=new Path();
    private final float unit,textScale;
    private final int slop;
    private final boolean ru;
    private final List<ScheduleEngine.Lesson> source;
    private final DateTimeFormatter clock;
    private final String[] stamps=new String[DayFlowAxis.END-DayFlowAxis.START+1];
    private DayFlowAxis axis=new DayFlowAxis(Collections.<ScheduleEngine.Lesson>emptyList(),0);
    private LocalDate date;
    private int wallMinute=-1, live=-1, inspected=-1, pointer=-1;
    private float downX,downY,position=Float.NaN,goal=Float.NaN,velocity;
    private boolean swiping,vertical,resetPress,touchClick;
    private long frame,lastBuzz;
    private String previousDescription="";

    public DayFlowView(MainActivity host,List<ScheduleEngine.Lesson> dayLessons) {
        super(host);
        unit=getResources().getDisplayMetrics().density;
        textScale=Math.min(1.33f,Math.max(.9f,getResources().getConfiguration().fontScale));
        slop=ViewConfiguration.get(host).getScaledTouchSlop();
        ru="ru".equals(ScheduleStore.language(host));
        Locale locale=ru?Locale.forLanguageTag("ru"):Locale.ENGLISH;
        clock=DateTimeFormatter.ofPattern(ScheduleStore.is24Hour(host)?"HH:mm":"h:mm a",locale);
        source=dayLessons==null?Collections.<ScheduleEngine.Lesson>emptyList():new ArrayList<>(dayLessons);
        setTag("weeknotch.dayflow");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setDefaultFocusHighlightEnabled(false);
        updateTime(ZonedDateTime.now());
    }

    /** Caller uses its normal Today timer; this view doesn't start an independent ticking service. */
    public void updateTime(ZonedDateTime now) {
        if (now==null) return;
        boolean newDay=!now.toLocalDate().equals(date);
        if(newDay) {
            date=now.toLocalDate();
            axis=new DayFlowAxis(source,now.getDayOfWeek().getValue());
            inspected=-1;position=goal=Float.NaN;velocity=0;
            setClickable(axis.hasLessons());setFocusable(axis.hasLessons());
        }
        int minute=now.getHour()*60+now.getMinute();
        if(newDay||minute!=wallMinute) {
            wallMinute=minute;
            live=axis.index(minute);
            describe();
            invalidate();
        }
    }

    private float d(float dp) {return dp*unit;}
    private String tr(String en,String russian) {return ru?russian:en;}
    private String time(int minute) {
        int clamped=Math.max(DayFlowAxis.START,Math.min(DayFlowAxis.END,minute)),i=clamped-DayFlowAxis.START;
        String t=stamps[i];
        if(t==null) stamps[i]=t=clock.format(LocalTime.of(clamped/60,clamped%60));
        return t;
    }
    private int chosen() {return inspected>=0?axis.index(inspected):live;}
    private String title(DayFlowAxis.Slot s) {
        if(s==null)return tr("No lessons today","Сегодня уроков нет");
        switch(s.kind) {
            case DayFlowAxis.CLASS: return s.lesson.title;
            case DayFlowAxis.BEFORE: return tr("Before the first lesson","До первого урока");
            case DayFlowAxis.AFTER: return tr("After the last lesson","После уроков");
            default: return tr("Break","Перемена");
        }
    }
    private String span(DayFlowAxis.Slot s) {return s==null?"":time(s.start)+" – "+time(s.end);}
    private String fallback() {return tr("Explore today’s lessons","Посмотри уроки дня");}
    private void describe() {
        int chosen=chosen();
        DayFlowAxis.Slot s=axis.at(chosen);
        String label=tr("Day flow","Ритм дня")+". "+(!axis.hasLessons()?title(null):s==null?fallback():title(s)+", "+span(s));
        if(inspected>=0) label+=tr(". Exploring ",". Выбрано ")+time(inspected);
        else if(live>=0) label+=tr(". Now ",". Сейчас ")+time(wallMinute);
        if(axis.hasLessons()) label+=tr(". Swipe to explore, or use left and right. Double tap to switch between exploration and now.",
                ". Листай по времени или используй стрелки. Двойное нажатие переключает просмотр и текущее время.");
        if(!label.equals(previousDescription)) {previousDescription=label;setContentDescription(label);}
    }

    @Override protected void onMeasure(int ws,int hs) {
        setMeasuredDimension(resolveSize((int)d(330),ws),resolveSize((int)d(98),hs));
    }
    private float left(){return d(14);}
    private float right(){return Math.max(left()+1,getWidth()-d(14));}
    private float xpos(float minute){return left()+(right()-left())*(minute-DayFlowAxis.START)/(DayFlowAxis.END-DayFlowAxis.START);}
    private int minute(float x){return DayFlowAxis.minute(x,left(),right());}
    private float v(float value){return value*getHeight()/98f;}
    private void fill(int color) {p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.FILL);p.setStrokeCap(Paint.Cap.ROUND);}
    private void box(Canvas c,float l,float t,float r,float b,float radius,int color) {
        fill(color);rect.set(l,t,r,b);c.drawRoundRect(rect,radius,radius,p);
    }
    private void stroke(Canvas c,float l,float t,float r,float b,int color,float width) {
        fill(color);p.setStrokeWidth(width);c.drawLine(l,t,r,b,p);
    }
    private void dot(Canvas c,float x,float y,float radius,int color) {fill(color);c.drawCircle(x,y,radius,p);}
    private void type(float size,int color,boolean bold) {
        fill(color);p.setTypeface(bold?MED:REG);p.setTextAlign(Paint.Align.LEFT);p.setTextSize(d(size)*textScale);
    }
    private String clipped(String value,float width) {
        if(width<=d(4))return "";
        if(p.measureText(value)<=width)return value;
        float cap=width-p.measureText("…");if(cap<=0)return "";
        int n=p.breakText(value,true,cap,null);
        if(n>0&&n<value.length()&&Character.isHighSurrogate(value.charAt(n-1)))n--;
        while(n>0&&Character.isWhitespace(value.charAt(n-1)))n--;return value.substring(0,n)+"…";
    }
    private void textAt(Canvas c,String s,float x,float y) {c.drawText(s,x,y,p);}
    private void rightText(Canvas c,String s,float right,float y) {c.drawText(s,right-p.measureText(s),y,p);}

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w=getWidth(),h=getHeight(), l=left(),r=right(), cy=v(41), half=Math.min(d(5.2f),v(5.3f));
        if(w<d(40)||h<d(34))return;
        // A quiet platter, large finger target, one colored accent.
        box(c,.5f,.5f,w-.5f,h-.5f,d(15),isFocused()&&!isInTouchMode()?0xff6484b2:EDGE);
        box(c,d(.85f),d(.85f),w-d(.85f),h-d(.85f),d(14.4f),PAPER);
        float base=v(21);
        stroke(c,l,base-d(3),l,base-d(6),0xff8faccf,d(1.7f));
        stroke(c,l+d(3.2f),base-d(1.4f),l+d(3.2f),base-d(9),BLUE,d(1.7f));
        stroke(c,l+d(6.4f),base-d(3.2f),l+d(6.4f),base-d(6.8f),0xffa8b7cc,d(1.7f));
        stroke(c,l+d(9.6f),base-d(1.9f),l+d(9.6f),base-d(8),0xff879ab4,d(1.7f));
        String heading=tr("Day flow","Ритм дня");
        type(13.5f,INK,true);textAt(c,heading,l+d(18),base);
        float titleEnd=l+d(18)+p.measureText(heading)+d(12);
        type(10.3f,MUTED,false);
        if(inspected>=0) {
            String stamp=time(inspected);float end=r-d(16);
            rightText(c,clipped(stamp,end-titleEnd),end,base);
            float x=r-d(4),y=base-d(4);
            fill(0xffa3aec2);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(1.25f));
            rect.set(x-d(3.6f),y-d(3.6f),x+d(3.6f),y+d(3.6f));c.drawArc(rect,-115,290,false,p);
            path.rewind();path.moveTo(x-d(5),y-d(4.5f));path.lineTo(x-d(4.4f),y-d(1));path.lineTo(x-d(1),y-d(2));c.drawPath(path,p);
        } else if(axis.hasLessons()) {
            String hint=tr("Slide to explore","Веди по шкале");if(p.measureText(hint)<=r-titleEnd)rightText(c,hint,r,base);
        }
        box(c,l,cy-d(1),r,cy+d(1),d(1),0xff303135);
        int target=chosen();
        for(int i=0;i<axis.slots.size();i++) {
            DayFlowAxis.Slot s=axis.slots.get(i);
            float a=xpos(s.start),b=xpos(s.end); if(b<=a)continue;
            boolean chosen=i==target;
            if(s.kind==DayFlowAxis.CLASS) {
                float inset=Math.min(d(1.2f),(b-a)*.16f), lo=a+inset,hi=Math.max(lo+.5f,b-inset);
                int color=chosen?(inspected>=0?0xff93adc9:0xff9abce9):s.end<=wallMinute?PAST:FUTURE;
                box(c,lo,cy-half,hi,cy+half,Math.min(d(3.2f),(hi-lo)/2),color);
            } else {
                if(chosen)box(c,a+d(.5f),cy-d(3),Math.max(a+d(1),b-d(.5f)),cy+d(3),d(3),0xff354355);
                // Open edges and inter-class pauses are not synthetic lessons.
                for(float x=a+d(2);x<b-d(.5f);x+=d(4.5f))dot(c,x,cy,d(.72f),chosen?0xffa9b5c3:GAP);
            }
        }
        if(live>=0) {
            float x=xpos(wallMinute);
            stroke(c,x,cy-half-d(3),x,cy+half+d(3),inspected>=0?0xff808b9d:0xffe4efff,d(1.35f));
            dot(c,x,cy-half-d(3.4f),d(1.7f),inspected>=0?0xff91a1b3:0xffe4efff);
        }
        if(inspected>=0) {
            animateStep();float x=xpos(position);
            stroke(c,x,cy-half-d(2.2f),x,cy+half+d(2.2f),0xfff0f5ff,d(1.8f));
            dot(c,x,cy,d(4.2f),0xff4c6381);dot(c,x,cy,d(2.4f),0xffeaf3ff);
        }
        float axisY=v(62);
        type(9.6f,TICK,false);
        rightText(c,time(DayFlowAxis.END),r,axisY);
        textAt(c,time(DayFlowAxis.START),l,axisY);
        String noon=time(720);
        if(r-l>d(160))textAt(c,noon,(l+r-p.measureText(noon))*.5f,axisY);
        DayFlowAxis.Slot selected=axis.at(target);
        String legend=!axis.hasLessons()?title(null):selected==null?fallback():title(selected);
        String rg=span(selected);
        type(11.25f,MUTED,false);float rw=p.measureText(rg), bottom=v(84);
        // Under extreme width/font scaling keep the full range in the screen-reader description.
        if(rw>(r-l)*.65f){rg="";rw=0;}
        rightText(c,rg,r,bottom);
        type(12.5f,INK,true);textAt(c,clipped(legend,r-l-(rw==0?0:rw+d(10))),l,bottom);
    }

    private void animateStep() {
        long now=SystemClock.uptimeMillis();
        if(!ValueAnimator.areAnimatorsEnabled()||Float.isNaN(position)||frame==0){position=goal;velocity=0;frame=now;return;}
        float dt=Math.min(.05f,Math.max(.001f,(now-frame)/1000f));frame=now;
        if(Math.abs(position-goal)<.035f&&Math.abs(velocity)<.4f){position=goal;velocity=0;return;}
        float e=position-goal,k=29f,q=velocity+k*e,decay=(float)Math.exp(-k*dt);
        position=goal+(e+q*dt)*decay;velocity=(velocity-k*q*dt)*decay;
        position=Math.min(DayFlowAxis.END,Math.max(DayFlowAxis.START,position));
        postInvalidateOnAnimation();
    }
    private void inspect(int m,boolean feedback) {
        if(!axis.hasLessons())return;
        m=Math.max(DayFlowAxis.START,Math.min(DayFlowAxis.END-1,m));
        if(inspected==m)return;
        int previous=axis.index(inspected), next=axis.index(m);boolean first=inspected<0;
        inspected=m;goal=m;
        if(first||Float.isNaN(position)||!ValueAnimator.areAnimatorsEnabled()){position=goal;velocity=0;}
        if(first)frame=SystemClock.uptimeMillis();
        if(feedback&&previous!=next&&isHapticFeedbackEnabled()) {
            long now=SystemClock.uptimeMillis();if(now-lastBuzz>55){performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);lastBuzz=now;}
        }
        describe();invalidate();
    }
    private void resetLive(){inspected=-1;position=goal=Float.NaN;velocity=0;frame=0;describe();invalidate();}
    private void step(int direction) {
        if(!axis.hasLessons())return;
        int i=inspected>=0?axis.index(inspected):live;
        if(i<0)i=direction>0?-1:axis.slots.size();
        i=Math.max(0,Math.min(axis.slots.size()-1,i+direction));
        DayFlowAxis.Slot s=axis.at(i);if(s!=null)inspect(s.start+(s.end-s.start-1)/2,false);
    }
    private boolean resetHit(float x,float y){return inspected>=0 && x>Math.max(getWidth()*.48f,right()-d(88))&&y>=0&&y<v(30);}
    private void allowScroll(boolean allow){ViewParent parent=getParent();if(parent!=null)parent.requestDisallowInterceptTouchEvent(!allow);}
    @Override public boolean onTouchEvent(MotionEvent e){
        if(!axis.hasLessons())return false;
        int act=e.getActionMasked();
        if(act==MotionEvent.ACTION_DOWN){
            pointer=e.getPointerId(0);downX=e.getX();downY=e.getY();swiping=vertical=false;
            resetPress=resetHit(downX,downY);setPressed(true);return true;
        }
        int ix=e.findPointerIndex(pointer);
        if(act==MotionEvent.ACTION_CANCEL||ix<0){pointer=-1;swiping=false;setPressed(false);allowScroll(true);return true;}
        float x=e.getX(ix),y=e.getY(ix);
        if(act==MotionEvent.ACTION_MOVE) {
            float dx=Math.abs(x-downX),dy=Math.abs(y-downY);
            if(!swiping&&!vertical&&Math.max(dx,dy)>slop){
                if(dx>dy*1.12f){swiping=true;resetPress=false;allowScroll(false);}else if(dy>=dx){vertical=true;setPressed(false);}
            }
            if(swiping)inspect(minute(x),true); return true;
        }
        if(act==MotionEvent.ACTION_POINTER_UP&&e.getActionIndex()!=ix)return true;
        if(act==MotionEvent.ACTION_UP || act==MotionEvent.ACTION_POINTER_UP){
            if(!vertical){
                if(resetPress&&resetHit(x,y))resetLive();else inspect(minute(x),true);
                if(!swiping){touchClick=true;performClick();touchClick=false;}
            }
            pointer=-1;swiping=false;setPressed(false);allowScroll(true);return true;
        }
        return true;
    }
    @Override public boolean performClick(){
        if(!axis.hasLessons())return false;
        super.performClick();
        if(!touchClick){if(inspected>=0)resetLive();else inspect(live>=0?wallMinute:axis.firstLessonMinute(),false);}
        return true;
    }
    @Override public boolean onKeyDown(int key,KeyEvent e){
        if(!axis.hasLessons())return super.onKeyDown(key,e);
        switch(key){
            case KeyEvent.KEYCODE_DPAD_LEFT:step(-1);return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:step(1);return true;
            case KeyEvent.KEYCODE_MOVE_HOME:inspect(DayFlowAxis.START,false);return true;
            case KeyEvent.KEYCODE_MOVE_END:inspect(DayFlowAxis.END-1,false);return true;
            case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_SPACE:if(e.getRepeatCount()==0)performClick();return true;
            default:return super.onKeyDown(key,e);
        }
    }
    @Override public CharSequence getAccessibilityClassName(){return axis.hasLessons()?SeekBar.class.getName():View.class.getName();}
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo n){
        super.onInitializeAccessibilityNodeInfo(n);
        if(!axis.hasLessons())return;
        n.setScrollable(true);n.setClickable(true);
        int v=inspected>=0?inspected:live>=0?wallMinute:axis.firstLessonMinute();
        n.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,
                DayFlowAxis.START,DayFlowAxis.END-1,v));
        n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
    }
    @Override public boolean performAccessibilityAction(int action,Bundle args){
        if(axis.hasLessons()){
            if(action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD||action==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD){
                step(action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD?1:-1);sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);return true;
            }
            if(action==AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId()&&args!=null
               &&args.containsKey(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)){
                inspect(Math.round(args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)),false);
                sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);return true;
            }
        }
        return super.performAccessibilityAction(action,args);
    }
}

/** Half-open interval model behind the ribbon. Empty and weekend days contain no synthetic rows. */
final class DayFlowAxis {
    static final int START=8*60,END=16*60,CLASS=1,BREAK=2,BEFORE=3,AFTER=4;
    static final class Slot{
        final int start,end,kind;final ScheduleEngine.Lesson lesson;
        Slot(int a,int b,int k,ScheduleEngine.Lesson l){start=a;end=b;kind=k;lesson=l;}
    }
    final List<Slot> slots;
    private final int first;
    DayFlowAxis(List<ScheduleEngine.Lesson> source,int day){
        ArrayList<ScheduleEngine.Lesson> real=new ArrayList<>();
        if(source!=null&&day>=1&&day<=5)for(ScheduleEngine.Lesson l:source){
            if(l!=null&&l.day==day&&l.start>=START&&l.end<=END&&l.end>l.start)real.add(l);
        }
        Collections.sort(real,new Comparator<ScheduleEngine.Lesson>(){
            public int compare(ScheduleEngine.Lesson a,ScheduleEngine.Lesson b){return Integer.compare(a.start,b.start);}
        });
        first=real.isEmpty()?START:real.get(0).start;
        ArrayList<Slot> s=new ArrayList<>();int end=START;
        for(ScheduleEngine.Lesson l:real){
            if(l.start<end)continue; // malformed overlap cannot create zero/negative synthetic intervals
            if(end<l.start)s.add(new Slot(end,l.start,s.isEmpty()?BEFORE:BREAK,null));
            s.add(new Slot(l.start,l.end,CLASS,l));end=l.end;
        }
        if(!s.isEmpty()&&end<END)s.add(new Slot(end,END,AFTER,null));
        slots=Collections.unmodifiableList(s);
    }
    boolean hasLessons(){return !slots.isEmpty();}
    int firstLessonMinute(){return first;}
    Slot at(int i){return i>=0&&i<slots.size()?slots.get(i):null;}
    int index(int minute){
        if(minute<START||minute>=END)return -1;
        int lo=0,hi=slots.size()-1;
        while(lo<=hi){int mid=(lo+hi)>>>1;Slot s=slots.get(mid);if(minute<s.start)hi=mid-1;else if(minute>=s.end)lo=mid+1;else return mid;}
        return -1;
    }
    static int minute(float x,float left,float right){
        if(!(right>left))return START;
        float fraction=Math.max(0f,Math.min(1f,(x-left)/(right-left)));
        return Math.max(START,Math.min(END-1,START+(int)Math.floor(fraction*(END-START))));
    }
}
