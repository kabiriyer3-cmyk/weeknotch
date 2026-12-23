package com.weeknotch.app;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import static com.weeknotch.app.MainActivity.*;
import static com.weeknotch.app.SubjectStore.Subject;

/** Reusable subject shelf. A template is a default for future placements, never a command
 * to modify all existing lessons. Only the small draft is saved across rotations. */
final class SubjectLibraryView {
    private static final int[] COLORS={0xff74aafa,0xff72c5ae,0xfff0ae77,0xffc19aea,0xfff18d9f,0xff73bfda,0xffd8bd70,0xff9fade6};
    // Only the subject identities carry hue. Text-entry chrome stays neutral,
    // including the native insertion/selection affordances while typing.
    private static final int FIELD_FILL=0xff242424, FIELD_EDGE=0xff303030;
    private final MainActivity a;
    private AlertDialog editor,confirm;
    private EditText title,room,duration,invalidField;private TextView error;private final FrameLayout[] swatches=new FrameLayout[8];
    private String editedId;private int selectedColor,returnDay,visibleLimit=40;
    SubjectLibraryView(MainActivity host){a=host;}
    static int color(int i){return COLORS[i>=0&&i<COLORS.length?i:0];}
    private String tr(String en,String ru){return a.tr(en,ru);}
    String count(int n){if(!a.ru)return n+(n==1?" subject":" subjects");int u=n%10,t=n%100;return n+" "+(u==1&&t!=11?"предмет":u>=2&&u<=4&&(t<12||t>14)?"предмета":"предметов");}
    /** A labelled add button in the page header: the word says what the plus does. */
    void headerActions(FrameLayout header){
        View add=a.pill("plus",tr("Add","Добавить"),tr("Add subject","Добавить предмет"),"subject-add",()->open(null,0,null));
        header.addView(add,a.f(WRAP,42,Gravity.END|Gravity.CENTER_VERTICAL,0,0,16,0));
    }
    void render(LinearLayout body){
        List<Subject> subjects=a.subjects;
        if(subjects.isEmpty()){empty(body);return;}
        // Flat contact-like rows. The only colorful surfaces are the subject
        // identities; separators start at the name, never through an avatar.
        LinearLayout list=a.column();list.setTag("subject-library-list");body.addView(list,a.lp(-1,WRAP));
        for(int i=0,limit=Math.min(visibleLimit,subjects.size());i<limit;i++){
            if(i>0)a.line(list,72,16);subjectRow(list,subjects.get(i));
        }
        if(subjects.size()>visibleLimit){
            int n=Math.min(40,subjects.size()-visibleLimit);
            String label=tr("Show "+n+" more","Показать ещё "+n);
            TextView more=a.center(label,14,ACCENT,true);more.setTag("subject-more");a.child(body,more,48,16,6,16,4);
            a.action(more,label,()->{visibleLimit+=40;a.refresh();});
        }
        TextView tip=a.text(tr("Tap a subject to edit it. To put it in your timetable, tap + and choose “Add lesson”.","Нажми на предмет, чтобы изменить его. Чтобы поставить его в расписание, нажми «+» и выбери «Добавить урок»."),12,DIM,false);
        tip.setTag("subject-library-tip");a.child(body,tip,WRAP,18,14,18,0);
    }
    private void empty(LinearLayout body){
        LinearLayout note=a.column();note.setTag("subject-library-empty");note.setGravity(Gravity.CENTER);
        a.pad(note,20,24,20,16);a.child(body,note,WRAP,0,12,0,0);
        note.addView(a.glyph("list",DIM,27),a.lp(44,40));
        TextView h=a.center(tr("No subjects yet","Пока нет предметов"),18,FG,true);a.pad(h,0,8,0,0);note.addView(h);
        TextView help=a.center(tr("A subject is a reusable template: name, room, lesson length and color. Add your subjects, then place them on weekdays.","Предмет — это шаблон: название, кабинет, длительность урока и цвет. Добавь свои предметы, а затем расставь их по дням недели."),14,MUTED,false);
        help.setMaxWidth(a.dp(300));a.pad(help,0,7,0,0);note.addView(help);
        TextView start=a.center(tr("Add subject","Добавить предмет"),15,WHITE,true);start.setTag("subject-empty-add");start.setBackground(a.shape(HI,24,BR));a.pad(start,21,0,21,0);
        LinearLayout.LayoutParams sp=a.lp(WRAP,48);sp.topMargin=a.dp(18);note.addView(start,sp);a.action(start,start.getText().toString(),()->open(null,0,null));
    }
    private void subjectRow(LinearLayout list,Subject s){
        LinearLayout row=a.row();row.setMinimumHeight(a.dp(64));a.pad(row,0,0,7,0);list.addView(row,a.lp(-1,WRAP));
        LinearLayout main=a.row();main.setTag("subject-"+s.id);main.setMinimumHeight(a.dp(64));
        main.setPaddingRelative(a.dp(18),a.dp(8),a.dp(4),a.dp(8));row.addView(main,new LinearLayout.LayoutParams(0,WRAP,1));
        SubjectAvatarView avatar=new SubjectAvatarView(a,s);avatar.setTag("subject-avatar-"+s.id);avatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);main.addView(avatar,a.lp(42,42));
        LinearLayout words=a.column();words.setGravity(Gravity.CENTER_VERTICAL);words.setPaddingRelative(a.dp(12),0,0,0);
        words.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);main.addView(words,new LinearLayout.LayoutParams(0,WRAP,1));
        TextView name=a.text(s.title,16,FG,true);a.one(name);if(a.getResources().getConfiguration().fontScale>1.28f)name.setMaxLines(2);words.addView(name);
        // Say how the template relates to the timetable: placed N times a week, or not yet.
        int placed=0;for(ScheduleEngine.Lesson l:a.lessons){Subject m=SubjectStore.lookup(a.subjects,l);if(m!=null&&m.id.equals(s.id))placed++;}
        String details=s.duration+tr(" min"," мин")+(s.room.isEmpty()?"":" · "+tr("Room ","Каб. ")+s.room)+" · "+(placed>0?a.nLessons(placed)+tr(" a week"," в неделю"):tr("not in timetable yet","ещё не в расписании"));
        TextView meta=a.text(details,13,MUTED,false);a.one(meta);a.pad(meta,0,3,0,0);words.addView(meta);
        a.action(main,tr("Edit subject: ","Изменить предмет: ")+s.title+", "+details,()->open(s,0,null));
        FrameLayout edit=new FrameLayout(a);edit.setTag("subject-edit-"+s.id);
        edit.addView(a.glyph("compose",DIM,18),a.f(-1,-1,Gravity.CENTER,0,0,0,0));
        a.action(edit,tr("Edit ","Изменить: ")+s.title,()->open(s,0,null));row.addView(edit,a.lp(48,48));
    }
    boolean isShowing(){return editor!=null&&editor.isShowing();}
    void dismiss(){if(confirm!=null)confirm.dismiss();if(editor!=null)editor.dismiss();}
    Bundle draft(){if(!isShowing())return null;Bundle d=new Bundle();d.putString("ed",editedId);d.putString("title",title.getText().toString());d.putString("room",room.getText().toString());d.putString("duration",duration.getText().toString());d.putInt("color",selectedColor);d.putInt("returnDay",returnDay);return d;}
    void restore(Bundle d){String id=d.getString("ed");Subject original=null;if(id!=null){for(Subject s:a.subjects)if(s.id.equals(id)){original=s;break;}if(original==null)return;}open(original,d.getInt("returnDay"),d);}
    void open(Subject original,int placeDay,Bundle draft){
        if(isShowing())return;invalidField=null;editedId=original==null?null:original.id;returnDay=placeDay;selectedColor=draft!=null?draft.getInt("color",0):original!=null?original.color:SubjectStore.randomColor(a.subjects);
        LinearLayout form=a.column();form.setFocusableInTouchMode(true);a.pad(form,3,2,3,4);
        title=field(form,tr("Name","Название"),tr("e.g. Mathematics","Например, математика"),draft!=null?draft.getString("title",""):original==null?"":original.title,"subject-title",false,120);
        room=field(form,tr("Default room (optional)","Кабинет по умолчанию (необязательно)"),tr("e.g. 204","Например, 204"),draft!=null?draft.getString("room",""):original==null?"":original.room,"subject-room",false,120);
        duration=field(form,tr("Lesson length, minutes","Длительность урока, мин"),"45",draft!=null?draft.getString("duration","45"):String.valueOf(original==null?45:original.duration),"subject-duration",true,3);
        a.child(form,a.text(tr("Subject color","Цвет предмета"),13,MUTED,false),WRAP,0,12,0,0);
        String[] names=a.ru?new String[]{"Голубой","Мятный","Персиковый","Лиловый","Розовый","Бирюзовый","Песочный","Серо-синий"}:new String[]{"Blue","Mint","Apricot","Violet","Rose","Cyan","Sand","Periwinkle"};
        for(int row=0;row<2;row++){LinearLayout colors=a.row();form.addView(colors,a.lp(-1,48));for(int col=0;col<4;col++){final int i=row*4+col;FrameLayout target=new FrameLayout(a);swatches[i]=target;colors.addView(target,new LinearLayout.LayoutParams(0,-1,1));target.setTag("subject-color-"+i);a.action(target,tr("Color: ","Цвет: ")+names[i],()->{selectedColor=i;paintSwatches();});target.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo n){super.onInitializeAccessibilityNodeInfo(v,n);n.setClassName("android.widget.RadioButton");n.setCheckable(true);n.setChecked(i==selectedColor);}});}}
        paintSwatches();
        a.child(form,a.text(original==null?tr("These defaults apply when you place a new lesson.","Эти значения подставятся, когда ты добавишь урок в расписание."):tr("Changes affect future placements only. Existing lessons keep their own details.","Изменения применятся к новым урокам. Уже поставленные уроки останутся как есть."),12,DIM,false),WRAP,0,5,0,1);
        error=a.text("",13,RED,false);error.setTag("subject-error");error.setVisibility(View.GONE);error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);a.child(form,error,WRAP,0,6,0,1);
        ScrollView sc=new ScrollView(a);sc.setVerticalScrollBarEnabled(false);sc.addView(form);
        WeekDialog.Builder b=WeekDialog.builder(a).setHeaderIcon("list").setTitle(original==null?tr("Add subject","Добавить предмет"):tr("Edit subject","Изменить предмет")).setView(sc).setNegativeButton(tr("Cancel","Отмена"),null).setPositiveButton(tr("Save","Сохранить"),null);
        if(original!=null)b.setNeutralButton(tr("Delete","Удалить"),null);editor=b.create();editor.show();editor.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->save(original));
        if(original!=null){Button remove=editor.getButton(DialogInterface.BUTTON_NEUTRAL);tint(remove,RED);remove.setOnClickListener(v->remove(original));}
    }
    private EditText field(LinearLayout form,String label,String hint,String value,String tag,boolean number,int max){
        TextView lbl=a.text(label,13,MUTED,false);a.child(form,lbl,WRAP,0,10,0,3);EditText v=new EditText(WeekDialog.inputContext(a));v.setId(View.generateViewId());lbl.setLabelFor(v.getId());v.setTag(tag);v.setSingleLine(true);v.setInputType(number?InputType.TYPE_CLASS_NUMBER:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);v.setImeOptions(number?EditorInfo.IME_ACTION_DONE:EditorInfo.IME_ACTION_NEXT);v.setTypeface(Typeface.DEFAULT);v.setTextSize(16);v.setTextColor(WHITE);v.setHintTextColor(DIM);v.setHighlightColor(0x55ffffff);v.setBackgroundTintList(null);v.setBackground(a.shape(FIELD_FILL,12,FIELD_EDGE));a.pad(v,12,0,12,0);v.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});v.setText(value);v.setHint(hint);v.setSelection(v.length());v.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View view,AccessibilityNodeInfo n){super.onInitializeAccessibilityNodeInfo(view,n);if(invalidField==v&&error!=null&&error.getVisibility()==View.VISIBLE){n.setContentInvalid(true);n.setError(error.getText());}}});v.addTextChangedListener(new android.text.TextWatcher(){@Override public void beforeTextChanged(CharSequence s,int st,int count,int after){}@Override public void onTextChanged(CharSequence s,int st,int before,int count){if(invalidField==v&&error!=null){invalidField=null;v.setBackground(a.shape(FIELD_FILL,12,FIELD_EDGE));error.setVisibility(View.GONE);}}@Override public void afterTextChanged(android.text.Editable text){}});form.addView(v,a.lp(-1,48));return v;
    }
    private void paintSwatches(){for(int i=0;i<swatches.length;i++){FrameLayout v=swatches[i];if(v==null)continue;v.removeAllViews();boolean selected=i==selectedColor;v.setSelected(selected);View dot=selected?a.glyph("check",0xff151515,15):new View(a);dot.setBackground(a.shape(color(i),13,0));dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);v.addView(dot,a.f(23,23,Gravity.CENTER,0,0,0,0));if(selected){View ring=new View(a);ring.setBackground(a.shape(Color.TRANSPARENT,16,FG));ring.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);v.addView(ring,a.f(31,31,Gravity.CENTER,0,0,0,0));}}}
    private void tint(Button b,int c){b.setAllCaps(false);b.setTextColor(c);}
    private void problem(String code){String msg;View focus=title;
        if("duplicate".equals(code)){msg=tr("A subject with this name already exists.","Предмет с таким названием уже есть.");}
        else if("title".equals(code)){msg=tr("Enter a name, up to 120 characters.","Введи название: до 120 символов.");}
        else if("room".equals(code)){msg=tr("The room name is too long.","Название кабинета слишком длинное.");focus=room;}
        else if("duration".equals(code)){msg=tr("Enter a lesson length of 1–480 minutes.","Укажи длительность от 1 до 480 минут.");focus=duration;}
        else if("size".equals(code)){msg=tr("The subject shelf is full.","Библиотека предметов заполнена.");focus=null;}
        else{msg=tr("Could not save this subject.","Не удалось сохранить предмет.");focus=null;}
        // A single inline error, not Android's separate popup/overlay on the input.
        if(invalidField!=null)invalidField.setBackground(a.shape(FIELD_FILL,12,FIELD_EDGE));invalidField=(EditText)focus;
        LinearLayout form=(LinearLayout)error.getParent();if(form!=null){ViewGroup.LayoutParams lp=error.getLayoutParams();form.removeView(error);form.addView(error,focus==null?form.getChildCount():form.indexOfChild(focus)+1,lp);}
        error.setText(msg);error.setVisibility(View.VISIBLE);if(focus!=null){focus.setBackground(a.shape(FIELD_FILL,12,RED));focus.requestFocus();}
    }
    private void save(Subject original){int mins;try{String typed=duration.getText().toString().trim();mins=typed.isEmpty()?SubjectStore.DEFAULT_DURATION:Integer.parseInt(typed);}catch(NumberFormatException e){problem("duration");return;}
        try{Subject candidate=new Subject(original==null?UUID.randomUUID().toString():original.id,title.getText().toString().trim(),room.getText().toString().trim(),mins,selectedColor);String e=SubjectStore.validate(a.subjects,candidate);if(e!=null){problem(e);return;}Subject saved=SubjectStore.upsert(a,candidate);int day=returnDay;editor.dismiss();a.onScheduleEdited();if(day>0)a.planWeek(saved.id,day);a.toast(original==null?tr("Subject added","Предмет добавлен"):tr("Subject updated","Предмет изменён"));}
        catch(IllegalArgumentException ex){problem(ex.getMessage());}catch(RuntimeException ex){problem("save");}}
    private void remove(Subject original){confirm=WeekDialog.builder(a).setTitle(tr("Delete subject?","Удалить предмет?")).setMessage(original.title+"\n\n"+tr("This removes it from the subject shelf. Lessons already on your timetable will stay.","Предмет исчезнет из библиотеки. Уже поставленные уроки останутся в расписании.")).setNegativeButton(tr("Cancel","Отмена"),null).setDestructiveButton(tr("Delete subject","Удалить предмет"),(d,w)->{try{SubjectStore.delete(a,original.id);editor.dismiss();a.onScheduleEdited();a.toast(tr("Subject removed","Предмет удалён"));}catch(RuntimeException ex){a.toast(tr("Could not delete the subject.","Не удалось удалить предмет."));}}).show();}
}
