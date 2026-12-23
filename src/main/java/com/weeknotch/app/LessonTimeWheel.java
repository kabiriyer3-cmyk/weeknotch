package com.weeknotch.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;

/** Weeknotch's two-column time wheel. No analog clock, keyboard mode or system time dialog.
 * The native NumberPicker wheels supply fling/snap, virtual accessibility children and D-pad
 * handling. Neither rolling a column nor dismissing the sheet changes the caller's data. */
final class LessonTimeWheel {
    interface OnTimePicked { void picked(int minutesFromMidnight); }
    static final String ROOT="lesson_time_wheels", HOURS="lesson_time_hours", MINUTES="lesson_time_minutes";
    private static final int INK=MainActivity.WHITE, MUTED=MainActivity.MUTED,
            BIN=MainActivity.PANEL, ROW=MainActivity.HI;
    private LessonTimeWheel(){}

    private static int dp(Context c,float d){return Math.round(c.getResources().getDisplayMetrics().density*d);}
    private static float sp(Context c,float s){
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,s,c.getResources().getDisplayMetrics());
    }
    private static String two(int v){return v<10?"0"+v:Integer.toString(v);}
    private static GradientDrawable bg(Context c, int color, float r, int line){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(c,r));
        if(line!=0)g.setStroke(dp(c,1),line);
        return g;
    }
    private static TextView label(Context c,String str,int size,int color,boolean bold){
        TextView t=new TextView(c);t.setText(str);t.setTextColor(color);t.setTextSize(size);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        t.setIncludeFontPadding(false);return t;
    }
    private static void pad(Context c,View v,int x1,int y1,int x2,int y2){v.setPadding(dp(c,x1),dp(c,y1),dp(c,x2),dp(c,y2));}
    private static final class Wheel extends NumberPicker {
        private String role;
        private AccessibilityNodeProvider delegate,augmented;
        Wheel(Context c,String role,int last,int initial,String tag){
            // The dark material number-picker style is a wheel (including on API 26–28);
            // the sheet, column composition, selected band, fades and labels are our own.
            super(c);this.role=role;setTag(tag);setId(View.generateViewId());
            setMinValue(0);setMaxValue(last);
            String[] labels=new String[last+1];for(int i=0;i<labels.length;i++)labels[i]=two(i);
            setDisplayedValues(labels);setWrapSelectorWheel(true);
            setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            setFocusable(true);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setBackgroundColor(Color.TRANSPARENT);setVerticalFadingEdgeEnabled(false);
            if(Build.VERSION.SDK_INT>=29){setSelectionDividerHeight(0);setTextColor(INK);setTextSize(sp(c,28));}
            setValue(initial);setOnValueChangedListener((p,old,v)->sync());sync();
        }
        private void sync(){
            if(role==null)return;
            if(Build.VERSION.SDK_INT>=30){setContentDescription(role);setStateDescription(two(getValue()));}
            else setContentDescription(role+", "+two(getValue()));
        }
        @Override public void setValue(int v){super.setValue(v);sync();}
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(info);
            describeRange(info);
        }
        private void describeRange(AccessibilityNodeInfo info){
            info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,
                    getMinValue(),getMaxValue(),getValue()));
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
        }
        @Override public AccessibilityNodeProvider getAccessibilityNodeProvider(){
            // A NumberPicker's accessibility host is created by its native virtual provider,
            // bypassing View.onInitializeAccessibilityNodeInfo. Preserve the native virtual
            // increment/value/decrement controls and augment only the host's labeled range.
            final AccessibilityNodeProvider base=super.getAccessibilityNodeProvider();
            if(base==null||role==null)return base;
            if(augmented!=null&&delegate==base)return augmented;
            delegate=base;augmented=new AccessibilityNodeProvider(){
                @Override public AccessibilityNodeInfo createAccessibilityNodeInfo(int id){
                    AccessibilityNodeInfo info=base.createAccessibilityNodeInfo(id);
                    if(id==HOST_VIEW_ID&&info!=null){
                        info.setContentDescription(Build.VERSION.SDK_INT>=30?role:role+", "+two(getValue()));
                        if(Build.VERSION.SDK_INT>=30)info.setStateDescription(two(getValue()));
                        describeRange(info);
                    }return info;
                }
                @Override public boolean performAction(int id,int action,Bundle args){
                    if(id==HOST_VIEW_ID&&action==AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId())
                        return Wheel.this.performAccessibilityAction(action,args);
                    return base.performAction(id,action,args);
                }
                @Override public AccessibilityNodeInfo findFocus(int focus){return base.findFocus(focus);}
                @Override public java.util.List<AccessibilityNodeInfo> findAccessibilityNodeInfosByText(String text,int id){
                    return base.findAccessibilityNodeInfosByText(text,id);
                }
                @Override public void addExtraDataToAccessibilityNodeInfo(int id,AccessibilityNodeInfo info,String key,Bundle args){
                    base.addExtraDataToAccessibilityNodeInfo(id,info,key,args);
                }
            };return augmented;
        }
        @Override public boolean performAccessibilityAction(int action,Bundle args){
            if(action==AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId() && args!=null
                    && args.containsKey(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)){
                float raw=args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE);
                if(Float.isNaN(raw)||Float.isInfinite(raw))return false;
                setValue(Math.max(getMinValue(),Math.min(getMaxValue(),Math.round(raw))));
                sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);return true;
            }
            return super.performAccessibilityAction(action,args);
        }
    }

    static AlertDialog show(MainActivity host,String heading,int initialMinutes,OnTimePicked done){
        if(host==null||done==null||host.isFinishing()||host.isDestroyed())return null;
        final Context c=new ContextThemeWrapper(host,R.style.WeekDialogTheme);
        final int value=Math.max(0,Math.min(23*60+59,initialMinutes));
        final boolean compact=c.getResources().getConfiguration().screenHeightDp>0
                && c.getResources().getConfiguration().screenHeightDp<410;
        final int available=c.getResources().getDisplayMetrics().widthPixels;
        final int outer=Math.max(dp(c,1),Math.min(dp(c,390),available-dp(c,28)));
        final int colonW=dp(c,16),colW=Math.max(dp(c,42),Math.min(dp(c,89),(outer-dp(c,64)-colonW)/2));
        LinearLayout body=new LinearLayout(c);body.setOrientation(LinearLayout.VERTICAL);body.setTag(ROOT);
        body.setFocusableInTouchMode(true);pad(c,body,4,compact?12:21,4,0);
        TextView cap=label(c,host.tr("24-HOUR TIME","24-ЧАСОВОЙ ФОРМАТ"),11,MUTED,true);
        cap.setLetterSpacing(.075f);body.addView(cap,-1,-2);
        TextView title=label(c,heading==null?host.tr("Lesson time","Время урока"):heading,23,INK,true);
        title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        if(Build.VERSION.SDK_INT>=28)title.setAccessibilityHeading(true);
        LinearLayout.LayoutParams headLp=new LinearLayout.LayoutParams(-1,-2);headLp.topMargin=dp(c,5);body.addView(title,headLp);
        final Wheel hours=new Wheel(c,host.tr("Hours","Часы"),23,value/60,HOURS);
        final Wheel minutes=new Wheel(c,host.tr("Minutes","Минуты"),59,value%60,MINUTES);
        LinearLayout captions=new LinearLayout(c);captions.setGravity(Gravity.CENTER);captions.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView hCap=label(c,host.tr("Hours","Часы"),12,MUTED,false), mCap=label(c,host.tr("Minutes","Минуты"),12,MUTED,false);
        hCap.setGravity(Gravity.CENTER);mCap.setGravity(Gravity.CENTER);hCap.setLabelFor(hours.getId());mCap.setLabelFor(minutes.getId());
        captions.addView(hCap,colW,-2);captions.addView(new View(c),colonW,1);captions.addView(mCap,colW,-2);
        LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,-2);clp.topMargin=dp(c,compact?9:17);clp.bottomMargin=dp(c,6);body.addView(captions,clp);
        FrameLayout chamber=new FrameLayout(c);chamber.setBackground(bg(c,BIN,17,0));chamber.setClipToOutline(true);
        body.addView(chamber,-1,dp(c,compact?126:162));
        View band=new View(c);band.setBackground(bg(c,ROW,12,0));band.setTag("lesson_time_selected_band");
        band.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams blp=new FrameLayout.LayoutParams(-1,dp(c,compact?40:48),Gravity.CENTER);
        blp.leftMargin=dp(c,8);blp.rightMargin=dp(c,8);chamber.addView(band,blp);
        LinearLayout columns=new LinearLayout(c);columns.setGravity(Gravity.CENTER);columns.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        columns.addView(hours,colW,-1);
        TextView colon=label(c,":",27,INK,true);colon.setGravity(Gravity.CENTER);colon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        columns.addView(colon,colonW,-1);columns.addView(minutes,colW,-1);
        chamber.addView(columns,new FrameLayout.LayoutParams(-1,-1));
        for(boolean top:new boolean[]{true,false}){
            View fade=new View(c);fade.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            fade.setBackground(new GradientDrawable(top?GradientDrawable.Orientation.TOP_BOTTOM:GradientDrawable.Orientation.BOTTOM_TOP,
                    new int[]{(BIN&0x00ffffff)|0xf0000000,(BIN&0x00ffffff)|0x78000000,BIN&0x00ffffff}));
            chamber.addView(fade,new FrameLayout.LayoutParams(-1,dp(c,compact?35:47),top?Gravity.TOP:Gravity.BOTTOM));
        }
        WeekDialog dialog=WeekDialog.builder(host)
                .setView(body).setNegativeButton(host.tr("Cancel","Отмена"),null)
                .setPositiveButton(host.tr("Done","Готово"),(d,w)->done.picked(hours.getValue()*60+minutes.getValue())).create();
        dialog.show();
        return dialog;
    }
}
