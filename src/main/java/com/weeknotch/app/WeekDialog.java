package com.weeknotch.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;

/**
 * An entirely app-drawn dialog. The AlertDialog superclass preserves the existing public button
 * contract used by edit forms; AlertController's content is never presented to the user.
 * The grouped option sheet, confirmation card, buttons, focus states and error tint are ours.
 */
final class WeekDialog extends AlertDialog {
    // Exactly the same tokens as the Settings page, not a second "dialog" palette.
    private static final int PAPER=MainActivity.BG, SURFACE=MainActivity.PANEL, EDGE=MainActivity.BR,
            INK=MainActivity.WHITE, FG=MainActivity.FG, SUB=MainActivity.MUTED, QUIET=MainActivity.DIM,
            HI=MainActivity.HI, RED=MainActivity.RED;
    private final MainActivity host;
    private final Builder spec;
    private Button positive,negative,neutral;
    private ListView options;
    private Rows rows;
    private Limit panel;
    private int selected,width;

    static Builder builder(MainActivity host) { return new Builder(host); }
    /** Match the regular app's current artwork for the same action, including its optical cut. */
    static String glyph(String name){
        if(name==null)return "mark";
        switch(name){
            case "list":return "dock-book";case "cal":return "dock-week";
            case "addtable":return "dock-add";case "settings":return "dock-gear";
            case "clock":return "dock-clock";default:return name;
        }
    }
    /** In particular the cursor and selection handles must not inherit the Activity's blue accent. */
    static Context inputContext(Context c){return new ContextThemeWrapper(c,R.style.WeekInputTheme);}
    static final class Builder {
        private final MainActivity host;
        private CharSequence title,message,yes,no,other;
        private String icon="mark";
        private CharSequence[] items;
        private String[] itemIcons;
        private boolean choice, destructive, cancelable=true;
        private int checked=-1;
        private View custom;
        private DialogInterface.OnClickListener onYes,onNo,onOther,onItem;
        Builder(MainActivity host){this.host=host;}
        Builder setTitle(CharSequence s){title=s;return this;}
        Builder setMessage(CharSequence s){message=s;return this;}
        Builder setView(View v){custom=v;return this;}
        Builder setHeaderIcon(String glyph){icon=glyph;return this;}
        Builder setItemIcons(String[] names){itemIcons=names==null?null:names.clone();return this;}
        Builder setHeaderIcon(String glyph,int unusedColor){return setHeaderIcon(glyph);}
        Builder setItemIcons(String[] names,int[] unusedColors){return setItemIcons(names);}
        Builder setItems(CharSequence[] names,DialogInterface.OnClickListener cb){items=names==null?null:names.clone();choice=false;checked=-1;onItem=cb;return this;}
        Builder setSingleChoiceItems(CharSequence[] names,int at,DialogInterface.OnClickListener cb){items=names==null?null:names.clone();choice=true;checked=at;onItem=cb;return this;}
        Builder setPositiveButton(CharSequence s,DialogInterface.OnClickListener cb){yes=s;onYes=cb;destructive=false;return this;}
        Builder setDestructiveButton(CharSequence s,DialogInterface.OnClickListener cb){yes=s;onYes=cb;destructive=true;return this;}
        Builder setNegativeButton(CharSequence s,DialogInterface.OnClickListener cb){no=s;onNo=cb;return this;}
        Builder setNeutralButton(CharSequence s,DialogInterface.OnClickListener cb){other=s;onOther=cb;return this;}
        Builder setCancelable(boolean enabled){cancelable=enabled;return this;}
        WeekDialog create(){return new WeekDialog(host,this);}
        WeekDialog show(){WeekDialog d=create();d.show();return d;}
    }

    private WeekDialog(MainActivity a,Builder b){
        super(a,R.style.WeekDialogTheme);host=a;spec=b;selected=b.checked;
        requestWindowFeature(Window.FEATURE_NO_TITLE);setCancelable(b.cancelable);setCanceledOnTouchOutside(b.cancelable);
    }
    static int dp(Context c,float d){return Math.round(c.getResources().getDisplayMetrics().density*d);}
    static GradientDrawable bg(Context c,int fill,int radius,int stroke){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(c,radius));if(stroke!=0)g.setStroke(dp(c,1),stroke);return g;
    }
    static RippleDrawable press(Context c,int fill,int radius){
        StateListDrawable colors=new StateListDrawable();
        colors.addState(new int[]{android.R.attr.state_focused},bg(c,fill,radius,SUB));
        colors.addState(new int[0],bg(c,fill,radius,0));
        return new RippleDrawable(ColorStateList.valueOf(0x24ffffff),colors,bg(c,Color.WHITE,radius,0));
    }
    private TextView text(CharSequence s,int size,int color,boolean bold){
        TextView t=new TextView(host);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setIncludeFontPadding(true);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));return t;
    }
    private void pad(View v,int l,int t,int r,int b){v.setPadding(dp(host,l),dp(host,t),dp(host,r),dp(host,b));}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(host,w),h<0?h:dp(host,h));}
    private void gap(LinearLayout p,int h){p.addView(new View(host),1,dp(host,h));}
    private boolean sheet(){return spec.items!=null && spec.custom==null;}
    private boolean header(){return !TextUtils.isEmpty(spec.title);}
    private int budgetWidth(){View root=host.getWindow().getDecorView();int w=root.getWidth();
        if(w<=0)w=host.getResources().getDisplayMetrics().widthPixels;
        return Math.max(dp(host,1),Math.min(w-dp(host,26),dp(host,sheet()?458:432)));}
    private static final class Limit extends LinearLayout {
        final MainActivity activity; Limit(MainActivity c){super(c);activity=c;setOrientation(VERTICAL);}
        @Override protected void onMeasure(int ws,int hs){
            int root=activity.getWindow().getDecorView().getHeight();if(root<=0)root=getResources().getDisplayMetrics().heightPixels;
            int cap=Math.max(dp(activity,64),root-dp(activity,44));
            int mode=MeasureSpec.getMode(hs),size=MeasureSpec.getSize(hs);
            if(mode!=MeasureSpec.UNSPECIFIED&&size>0)cap=Math.min(cap,size);
            super.onMeasure(ws,MeasureSpec.makeMeasureSpec(cap,MeasureSpec.AT_MOST));
        }
    }

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);width=budgetWidth();
        final Limit card=new Limit(host);panel=card;card.setTag("wk_dialog_panel");card.setBackground(bg(host,PAPER,23,0));card.setClipToOutline(true);
        card.setFocusableInTouchMode(true);pad(card,16,sheet()?2:header()?16:0,16,12);
        if(Build.VERSION.SDK_INT>=28&&header())card.setAccessibilityPaneTitle(spec.title);
        if(sheet())handle(card);
        if(header()){
            LinearLayout head=new LinearLayout(host);head.setGravity(Gravity.CENTER_VERTICAL);pad(head,3,1,1,0);
            // Unboxed glyphs mirror the normal page: no colored badge behind a generic action.
            FrameLayout tile=new FrameLayout(host);head.addView(tile,lp(25,34));
            if(spec.destructive){TextView warn=text("!",21,RED,true);warn.setGravity(Gravity.CENTER);warn.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);tile.addView(warn,-1,-1);}
            else tile.addView(new WIcon(host,glyph(spec.icon),FG,21),-1,-1);
            TextView title=text(spec.title,21,INK,true);title.setTag("wk_dialog_title");title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            title.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);if(Build.VERSION.SDK_INT>=28)title.setAccessibilityHeading(true);
            LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(0,-2,1);tlp.leftMargin=dp(host,10);head.addView(title,tlp);card.addView(head,-1,-2);gap(card,12);
        }
        if(!TextUtils.isEmpty(spec.message)){
            TextView msg=text(spec.message,15,SUB,false);msg.setTag("wk_dialog_message");msg.setLineSpacing(dp(host,1),1f);pad(msg,4,0,4,1);
            ScrollView scroll=new ScrollView(inputContext(host));scroll.setVerticalScrollBarEnabled(false);scroll.addView(msg);
            card.addView(scroll,new LinearLayout.LayoutParams(-1,-2,spec.custom==null&&!sheet()?1:0));gap(card,12);
        }
        if(spec.custom!=null){
            View custom=spec.custom;if(custom.getParent() instanceof ViewGroup)((ViewGroup)custom.getParent()).removeView(custom);
            card.addView(custom,new LinearLayout.LayoutParams(-1,-2,1));gap(card,9);
        }
        if(sheet()){
            options=new ListView(inputContext(host));options.setTag("wk_dialog_choices");options.setBackground(bg(host,SURFACE,15,0));options.setClipToOutline(true);
            options.setDivider(new ColorDrawable(EDGE));options.setDividerHeight(dp(host,1));options.setCacheColorHint(Color.TRANSPARENT);
            options.setSelector(new ColorDrawable(Color.TRANSPARENT));options.setItemsCanFocus(true);options.setVerticalScrollBarEnabled(false);
            options.setChoiceMode(spec.choice?ListView.CHOICE_MODE_SINGLE:ListView.CHOICE_MODE_NONE);
            rows=new Rows();options.setAdapter(rows);if(spec.choice&&selected>=0&&selected<rows.getCount())options.setItemChecked(selected,true);
            options.setOnItemClickListener((parent,v,index,id)->choose(index));
            card.addView(options,new LinearLayout.LayoutParams(-1,-2,1));gap(card,10);
        }
        actions(card);setContentView(card);
        Window w=getWindow();if(w!=null){w.setWindowAnimations(MainActivity.animations()?R.style.WeekModalMotion:0);w.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
            if(header())w.setTitle(spec.title);w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setDimAmount(.60f);
            WindowManager.LayoutParams at=w.getAttributes();at.gravity=(sheet()?Gravity.BOTTOM:Gravity.CENTER_VERTICAL)|Gravity.CENTER_HORIZONTAL;
            at.y=sheet()?dp(host,12):0;w.setAttributes(at);}
    }
    @Override public void show(){
        if(host.isFinishing()||host.isDestroyed()||isShowing())return;super.show();
        Window w=getWindow();if(w!=null)w.setLayout(width,WindowManager.LayoutParams.WRAP_CONTENT);
        if(panel!=null){panel.animate().cancel();if(MainActivity.animations()){
            panel.setAlpha(.45f);panel.setTranslationY(dp(host,8));panel.setScaleX(.978f);panel.setScaleY(.978f);
            panel.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(178).setInterpolator(PageMotion.SOFT_OUT).start();
        }else settleEntry();}
        WeekBanner.track(host,this);
    }
    private void settleEntry(){if(panel!=null){panel.animate().cancel();panel.setAlpha(1f);panel.setScaleX(1f);panel.setScaleY(1f);panel.setTranslationY(0f);}}
    @Override public void dismiss(){
        // No delayed callbacks: stacked confirmations, saving, accessibility,
        // Back and the next tap see the real window removed synchronously.
        if(panel!=null)panel.animate().cancel();Window w=getWindow();
        if(w!=null&&(!MainActivity.animations()||host.isFinishing()||host.isDestroyed()))w.setWindowAnimations(0);
        super.dismiss();
    }
    @Override public Button getButton(int which){return which==BUTTON_POSITIVE?positive:which==BUTTON_NEGATIVE?negative:which==BUTTON_NEUTRAL?neutral:null;}
    @Override public ListView getListView(){return options;}

    private void choose(int index){
        if(!isShowing()||spec.items==null||index<0||index>=spec.items.length)return;
        if(spec.choice){selected=index;options.setItemChecked(index,true);rows.notifyDataSetChanged();}
        else dismiss();
        if(spec.onItem!=null)spec.onItem.onClick(this,index);
    }

    private void handle(Limit card){
        FrameLayout drag=new FrameLayout(host);drag.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        View line=new View(host);line.setBackground(bg(host,QUIET,3,0));line.setAlpha(.46f);drag.addView(line,new FrameLayout.LayoutParams(dp(host,32),dp(host,4),Gravity.CENTER));
        card.addView(drag,-1,dp(host,22));if(!spec.cancelable)return;
        drag.setOnTouchListener(new View.OnTouchListener(){float y;
            public boolean onTouch(View v,MotionEvent e){switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:settleEntry();y=e.getRawY();return true;
                case MotionEvent.ACTION_MOVE:card.setTranslationY(Math.max(0,e.getRawY()-y));return true;
                case MotionEvent.ACTION_UP:if(e.getRawY()-y>=dp(host,44)){cancel();return true;}
                case MotionEvent.ACTION_CANCEL:if(MainActivity.animations())card.animate().translationY(0).setDuration(120).start();else card.setTranslationY(0);return true;
            }return false;}});
    }
    private final class Rows extends BaseAdapter {
        public int getCount(){return spec.items.length;}
        public CharSequence getItem(int i){return spec.items[i];}
        public long getItemId(int i){return i;}
        public View getView(int i,View unused,ViewGroup parent){
            boolean checked=spec.choice&&selected==i;
            LinearLayout r=new LinearLayout(host);r.setTag("wk_dialog_item_"+i);r.setGravity(Gravity.CENTER_VERTICAL);
            r.setMinimumHeight(dp(host,54));pad(r,13,6,14,6);r.setSelected(checked);r.setContentDescription(spec.items[i]);
            // Let the entire row itself handle touch, keyboard and accessibility activation;
            // AbsListView still intercepts a genuine scroll and cancels the child's click.
            r.setBackground(press(host,Color.TRANSPARENT,9));r.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            r.setFocusable(true);r.setOnClickListener(v->choose(i));
            String ico=spec.itemIcons!=null&&i<spec.itemIcons.length?spec.itemIcons[i]:null;
            if(ico!=null){LinearLayout.LayoutParams p=lp(23,28);p.rightMargin=dp(host,11);r.addView(new WIcon(host,glyph(ico),FG,19),p);}
            TextView title=text(spec.items[i],16,FG,false);title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            r.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            if(!spec.choice||checked)r.addView(new WIcon(host,spec.choice?"check":"right",checked?INK:QUIET,18),lp(25,28));
            r.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo n){
                super.onInitializeAccessibilityNodeInfo(v,n);n.setClassName(spec.choice?"android.widget.RadioButton":"android.widget.Button");
                if(spec.choice){n.setCheckable(true);n.setChecked(checked);}
            }});
            return r;
        }
    }
    private Button action(CharSequence title,int which,DialogInterface.OnClickListener cb){
        Button b=new Button(inputContext(host),null,android.R.attr.borderlessButtonStyle);b.setTag(which==BUTTON_POSITIVE?"wk_dialog_positive":which==BUTTON_NEGATIVE?"wk_dialog_negative":"wk_dialog_neutral");
        boolean primary=which==BUTTON_POSITIVE, red=primary&&spec.destructive;
        b.setText(title);b.setAllCaps(false);b.setTextSize(15);b.setTypeface(Typeface.create(primary?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        b.setTextColor(red?RED:primary?INK:FG);b.setIncludeFontPadding(true);b.setGravity(Gravity.CENTER);
        b.setSingleLine(false);b.setMinHeight(dp(host,48));b.setMinimumHeight(dp(host,48));b.setMinWidth(0);b.setMinimumWidth(0);
        b.setBackgroundTintList(null);b.setStateListAnimator(null);b.setBackground(press(host,primary?HI:SURFACE,13));pad(b,9,6,9,6);
        b.setOnClickListener(v->{if(!isShowing())return;dismiss();if(cb!=null)cb.onClick(this,which);});return b;
    }
    private void actions(LinearLayout card){
        ArrayList<Button> buttons=new ArrayList<>(3);if(spec.other!=null){neutral=action(spec.other,BUTTON_NEUTRAL,spec.onOther);buttons.add(neutral);}
        if(spec.no!=null){negative=action(spec.no,BUTTON_NEGATIVE,spec.onNo);buttons.add(negative);}
        if(spec.yes!=null){positive=action(spec.yes,BUTTON_POSITIVE,spec.onYes);buttons.add(positive);}
        if(buttons.isEmpty())return;
        int avail=width-dp(host,32),slot=(avail-dp(host,8)*(buttons.size()-1))/buttons.size();boolean stack=false;
        for(Button b:buttons)if(b.getPaint().measureText(b.getText().toString())+dp(host,20)>slot)stack=true;
        LinearLayout row=new LinearLayout(host);row.setTag("wk_dialog_actions");row.setOrientation(stack?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);card.addView(row,-1,-2);
        for(int i=0;i<buttons.size();i++){LinearLayout.LayoutParams p=stack?lp(-1,-2):new LinearLayout.LayoutParams(0,-2,1);
            if(i>0){if(stack)p.topMargin=dp(host,6);else p.leftMargin=dp(host,8);}row.addView(buttons.get(i),p);}
    }
}
