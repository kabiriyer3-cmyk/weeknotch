package com.weeknotch.app;

import android.app.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.UUID;
import static com.weeknotch.app.ScheduleEngine.Lesson;
import static com.weeknotch.app.MainActivity.*;

final class LessonEditor {
 final MainActivity a;final String id;final Lesson original;String initTitle,initRoom;int day,start,end;boolean manual;Dialog dlg;AlertDialog timeWheel;EditText title,room;TextView dv,sv,ev,error;
 LessonEditor(MainActivity host,Lesson orig,Bundle draft){a=host;if(draft!=null){id=draft.getString("id",UUID.randomUUID().toString());Lesson found=null;for(Lesson l:a.lessons)if(l.id.equals(id)){found=l;break;}original=found;initTitle=draft.getString("title","");initRoom=draft.getString("room","");day=draft.getInt("day",a.editorDay());start=draft.getInt("start",480);end=draft.getInt("end",525);manual=draft.getBoolean("timeSet",false);}
     else {original=orig;id=orig==null?UUID.randomUUID().toString():orig.id;initTitle=orig==null?"":orig.title;initRoom=orig==null?"":orig.room;day=orig==null?a.editorDay():orig.day;if(orig!=null){start=orig.start;end=orig.end;manual=true;}else suggest();}}
 void suggest(){int t=480,best=0,bs=480;for(Lesson l:a.ofDay(day)){int n=l.start-t;if(n>=45){start=t;end=t+45;return;}if(n>best){best=n;bs=t;}t=Math.max(t,l.end);}if(960-t>=45){start=t;end=t+45;return;}if(960-t>best){bs=t;best=960-t;}start=best>0?bs:480;end=best>0?bs+best:525;}
 boolean isShowing(){return dlg!=null&&dlg.isShowing();}void dismiss(){if(timeWheel!=null)timeWheel.dismiss();if(dlg!=null)dlg.dismiss();}
 Bundle state(){Bundle b=new Bundle();b.putString("id",id);b.putString("title",title==null?initTitle:title.getText().toString());b.putString("room",room==null?initRoom:room.getText().toString());b.putInt("day",day);b.putInt("start",start);b.putInt("end",end);b.putBoolean("timeSet",manual);return b;}
 String tr(String en,String ru){return a.tr(en,ru);}
 void show(){dlg=new Dialog(a,R.style.WeekDialogTheme);dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);ScrollView sc=new ScrollView(a);sc.setVerticalScrollBarEnabled(false);sc.setBackground(a.shape(BG,23,0));sc.setClipToOutline(true);LinearLayout form=a.column();a.pad(form,18,16,18,17);form.setFocusableInTouchMode(true);sc.addView(form);
    LinearLayout head=a.pair(form,43,0,0);a.grow(head,original==null?tr("Add lesson","Добавить урок"):tr("Edit lesson","Изменить урок"),21,WHITE,true);TextView close=a.center("×",25,MUTED,false);close.setBackground(a.shape(HI,19,0));head.addView(close,a.lp(36,36));a.action(close,tr("Cancel","Отмена"),this::dismiss);
    title=field(form,tr("Subject","Предмет"),tr("e.g. Mathematics","Например, математика"),initTitle,EditorInfo.IME_ACTION_NEXT);room=field(form,tr("Room (optional)","Кабинет (необязательно)"),tr("e.g. 204","Например, 204"),initRoom,EditorInfo.IME_ACTION_DONE);
    LinearLayout g=a.column();g.setBackground(a.shape(PANEL,18,0));g.setClipToOutline(true);a.child(form,g,WRAP,0,14,0,0);dv=row(g,tr("Day","День"),this::pickDay);a.line(g,12,12);sv=row(g,tr("Starts","Начало"),()->pickTime(true));a.line(g,12,12);ev=row(g,tr("Ends","Конец"),()->pickTime(false));update();
    a.child(form,a.text(tr("Monday – Friday · 08:00–16:00","Понедельник – пятница · 08:00–16:00"),12,DIM,false),WRAP,2,9,2,0);error=a.text("",14,RED,false);error.setVisibility(View.GONE);error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);a.child(form,error,WRAP,2,9,2,0);
    LinearLayout actions=a.row();actions.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);a.child(form,actions,50,0,16,0,0);if(original!=null){TextView del=a.text(tr("Delete","Удалить"),15,RED,false);a.pad(del,8,0,8,0);actions.addView(del,new LinearLayout.LayoutParams(0,-1,1));a.action(del,tr("Delete lesson","Удалить урок"),()->a.deleteLesson(original));}
    TextView save=a.center(tr("Save lesson","Сохранить"),15,WHITE,true);a.pad(save,19,0,19,0);save.setBackground(a.shape(HI,22,0));actions.addView(save,a.lp(WRAP,43));a.action(save,save.getText().toString(),this::commit);
    dlg.setContentView(sc);Window w=dlg.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setDimAmount(.5f);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);w.setGravity(Gravity.CENTER);}
    dlg.setCanceledOnTouchOutside(true);dlg.show();WeekBanner.track(a,dlg);if(w!=null){int width=a.getResources().getDisplayMetrics().widthPixels;w.setLayout(Math.min(a.dp(438),width-a.dp(26)),WindowManager.LayoutParams.WRAP_CONTENT);if(Build.VERSION.SDK_INT>=31){WindowManager.LayoutParams params=w.getAttributes();params.flags|=WindowManager.LayoutParams.FLAG_BLUR_BEHIND;params.setBlurBehindRadius(a.dp(11));w.setAttributes(params);}}
    if(MainActivity.animations()){sc.setAlpha(.65f);sc.setTranslationY(a.dp(8));sc.animate().alpha(1).translationY(0).setDuration(150).start();}}
 EditText field(LinearLayout form,String label,String hint,String value,int ime){TextView cap=a.text(label,13,MUTED,false);a.child(form,cap,WRAP,1,13,1,5);EditText ed=new EditText(WeekDialog.inputContext(a));ed.setId(View.generateViewId());cap.setLabelFor(ed.getId());ed.setSingleLine(true);ed.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);ed.setImeOptions(ime);ed.setTextSize(16);ed.setTextColor(WHITE);ed.setHintTextColor(DIM);ed.setHint(hint);ed.setText(value);ed.setSelection(ed.length());ed.setTypeface(Typeface.create("sans-serif",0));ed.setBackgroundTintList(null);ed.setBackground(a.shape(GLASS,13,BR));a.pad(ed,13,0,13,0);ed.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});form.addView(ed,a.lp(-1,46));return ed;}
 TextView row(LinearLayout g,String name,Runnable cmd){LinearLayout r=a.pair(g,47,12,9);a.grow(r,name,15,FG,false);TextView value=a.text("",15,MUTED,false);r.addView(value);r.addView(a.glyph("right",DIM,16),a.lp(22,22));a.action(r,name,cmd);return value;}
 void update(){if(dv==null)return;dv.setText(a.dayName(day,false));sv.setText(a.time(start));ev.setText(a.time(end));((View)dv.getParent()).setContentDescription(tr("Day: ","День: ")+dv.getText());((View)sv.getParent()).setContentDescription(tr("Starts: ","Начало: ")+sv.getText());((View)ev.getParent()).setContentDescription(tr("Ends: ","Конец: ")+ev.getText());if(error!=null)error.setVisibility(View.GONE);}
 void pickDay(){String[] names=new String[5];for(int i=1;i<=5;i++)names[i-1]=a.dayName(i,false);View anchor=dv!=null?(View)dv.getParent():null;ContextSelector.open(a,anchor,tr("Weekday","День недели"),names,null,day-1,false,i->{day=i+1;if(!manual)suggest();update();});}
 void pickTime(boolean st){int old=st?start:end;
    if(timeWheel!=null&&timeWheel.isShowing())return;
    timeWheel=LessonTimeWheel.show(a,st?tr("Start time","Начало урока"):tr("End time","Конец урока"),old,v->{
        int duration=Math.max(1,end-start);
        if(v<ScheduleEngine.OPEN||v>ScheduleEngine.CLOSE||(st?v+duration>ScheduleEngine.CLOSE:v<=start)){
            error.setText(st&&v>=ScheduleEngine.OPEN&&v+duration>ScheduleEngine.CLOSE
                ?tr("The whole lesson must fit before 16:00. Choose an earlier start or shorten it first.",
                    "Урок целиком должен поместиться до 16:00. Выбери начало пораньше или сначала сократи урок.")
                :a.errorText("time"));error.setVisibility(View.VISIBLE);return;}
        manual=true;if(st){start=v;end=v+duration;}else end=v;update();});
    if(timeWheel!=null)timeWheel.setOnDismissListener(d->{if(d==timeWheel)timeWheel=null;});}
 void commit(){Lesson l=new Lesson(id,day,start,end,title.getText().toString(),room.getText().toString());String issue=ScheduleEngine.validate(a.lessons,l);if(issue!=null){error.setText(a.errorText(issue));error.setVisibility(View.VISIBLE);if("title".equals(issue))title.requestFocus();return;}a.savedEditor(id,l);}
}

