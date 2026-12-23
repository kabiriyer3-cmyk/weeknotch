package com.weeknotch.app;

import android.app.Dialog;
import android.content.Context;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * An anchor menu, not a sheet: only the little rounded list is painted. The
 * transparent window provides native modal focus, Back and a reliable outside
 * touch target (no accidental click-through to the row under a dismissed menu).
 */
final class ContextSelector extends Dialog {
    interface Choice {void pick(int which);}
    private final MainActivity host; private final View anchor; private final String caption;
    private final String[] labels,icons; private final int selected; private final boolean preferAbove,connected;
    private final Choice choice;
    private final Rect anchorBounds=new Rect(),safe=new Rect(),visible=new Rect();
    private final int[] pa=new int[2],pl=new int[2],pn=new int[2];private float railGap;
    private Layer layer; private ScrollView panel; private LinearLayout items; private View[] rows;private Toggle toggle;
    private final RectF menuBounds=new RectF();private final QuickMorph morph=new QuickMorph();
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float phase=0,from,to,sourceAlpha;private int duration;private long began;
    private boolean started,moving,closing,sourceHidden,readyToDraw; private int pendingChoice=-1;
    private final Runnable frame=this::step;
    private View source(){return connected&&host.add!=null?host.add:anchor;}
    private int idealWidth,ix,iy; private boolean chosen,checkingAnchor;
    private final ViewTreeObserver.OnScrollChangedListener scroll=()->{if(layer!=null&&isShowing())layer.requestLayout();};
    private final View.OnLayoutChangeListener anchorLayout=(v,l,t,r,b,ol,ot,or,ob)->{if(layer!=null&&isShowing())layer.requestLayout();};
    private final View.OnAttachStateChangeListener attach=new View.OnAttachStateChangeListener(){
        public void onViewAttachedToWindow(View v){} public void onViewDetachedFromWindow(View v){if(isShowing())dismiss();}
    };
    static ContextSelector open(MainActivity host,View anchor,String caption,String[] labels,String[] icons,int selected,boolean preferAbove,Choice cb){
        if(host==null||anchor==null||labels==null||labels.length==0||cb==null||host.isFinishing()||host.isDestroyed()||!anchor.isAttachedToWindow())return null;
        ContextSelector out=new ContextSelector(host,anchor,caption,labels,icons,selected,preferAbove,false,cb);out.show();return out;
    }
    static ContextSelector openQuick(MainActivity h,View v,String title,String[] names,String[] glyphs,Choice cb){
        if(h==null||v==null||names==null||names.length==0||cb==null||h.isFinishing()||h.isDestroyed()||!v.isAttachedToWindow())return null;
        ContextSelector out=new ContextSelector(h,v,title,names,glyphs,-1,true,true,cb);out.show();return out;
    }
    private ContextSelector(MainActivity a,View v,String title,String[] names,String[] glyphs,int current,boolean above,boolean join,Choice cb){
        super(a,R.style.WeekContextTheme);setOwnerActivity(a);host=a;anchor=v;caption=title;labels=names.clone();icons=glyphs==null?null:glyphs.clone();
        selected=current;preferAbove=above;connected=join;choice=cb;ink.setColor(QuickMorph.PLATE);setCancelable(true);setCanceledOnTouchOutside(true);
    }
    private int dp(float v){return host.dp(v);}
    private static int clamp(int x,int lo,int hi){return Math.max(lo,Math.min(x,hi));}

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);Window w=getWindow();
        if(w!=null){w.setTitle(caption);w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setDimAmount(0);
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setWindowAnimations(0);
            w.setStatusBarColor(Color.TRANSPARENT);w.setNavigationBarColor(Color.TRANSPARENT);
            if(Build.VERSION.SDK_INT>=29){w.setStatusBarContrastEnforced(false);w.setNavigationBarContrastEnforced(false);}
            if(Build.VERSION.SDK_INT>=30)w.setDecorFitsSystemWindows(false);
            else w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            if(Build.VERSION.SDK_INT>=28){WindowManager.LayoutParams p=w.getAttributes();p.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;w.setAttributes(p);}
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
        layer=new Layer(host);layer.setTag("wk_selector_layer");layer.setBackgroundColor(Color.TRANSPARENT);
        layer.setLayoutDirection(anchor.getLayoutDirection());layer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        layer.setClipChildren(false);layer.setClipToPadding(false);layer.setOnClickListener(v->cancel());
        panel=new ScrollView(WeekDialog.inputContext(host));panel.setTag("wk_selector_panel");
        if(!connected){panel.setBackground(host.shape(MainActivity.GLASS,17,MainActivity.BR));panel.setClipToOutline(true);panel.setElevation(dp(8));}
        panel.setVerticalScrollBarEnabled(false);panel.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);panel.setFocusable(false);
        if(Build.VERSION.SDK_INT>=28)panel.setAccessibilityPaneTitle(caption);
        panel.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo n){super.onInitializeAccessibilityNodeInfo(v,n);n.setDismissable(true);n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS);}
            @Override public boolean performAccessibilityAction(View v,int action,Bundle args){if(action==AccessibilityNodeInfo.ACTION_DISMISS){cancel();return true;}return super.performAccessibilityAction(v,action,args);}
        });
        items=new LinearLayout(host);items.setOrientation(LinearLayout.VERTICAL);host.pad(items,4,4,4,4);
        panel.addView(items,new ScrollView.LayoutParams(-1,-2));layer.addView(panel,new FrameLayout.LayoutParams(-2,-2));
        rows=new View[labels.length];idealWidth=dp(icons==null?154:178);
        for(int i=0;i<labels.length;i++)addRow(i);
        if(connected){toggle=new Toggle(host);layer.addView(toggle,new FrameLayout.LayoutParams(-2,-2));}
        phase=MainActivity.animations()?0:1;paintPhase();
        layer.setOnApplyWindowInsetsListener((v,i)->{v.requestLayout();return i;});setContentView(layer);
        if(w!=null)w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT);
    }
    private void addRow(final int index){
        boolean check=selected>=0,active=index==selected;
        LinearLayout row=new LinearLayout(host);rows[index]=row;row.setTag("wk_dialog_item_"+index);
        row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(48));host.pad(row,11,7,11,7);
        row.setBackground(WeekDialog.press(host,active?MainActivity.HI:Color.TRANSPARENT,12));row.setFocusable(true);row.setSelected(active);
        row.setContentDescription(labels[index]);row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        row.setDefaultFocusHighlightEnabled(false);
        row.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo n){
            super.onInitializeAccessibilityNodeInfo(v,n);n.setClassName(check?"android.widget.RadioButton":"android.widget.Button");if(check){n.setCheckable(true);n.setChecked(active);}
        }});
        String icon=icons!=null&&index<icons.length?icons[index]:null;
        if(icon!=null){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(21),dp(25));p.setMarginEnd(dp(9));row.addView(new WIcon(host,WeekDialog.glyph(icon),MainActivity.FG,18),p);}
        TextView t=host.text(labels[index],15.5f,MainActivity.WHITE,active);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        if(check){WIcon tickIcon=new WIcon(host,"check",MainActivity.WHITE,17);tickIcon.setVisibility(active?View.VISIBLE:View.INVISIBLE);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(19),dp(24));p.setMarginStart(dp(10));row.addView(tickIcon,p);}
        idealWidth=Math.max(idealWidth,(int)Math.ceil(t.getPaint().measureText(labels[index]))+dp(32+(icon==null?0:30)+(check?29:0)));
        if(connected)row.setOnTouchListener(new View.OnTouchListener(){boolean notYetVisible;
            @Override public boolean onTouch(View v,MotionEvent e){int a=e.getActionMasked();if(a==MotionEvent.ACTION_DOWN)notYetVisible=row.getAlpha()<.08f;
                boolean skip=notYetVisible;if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)notYetVisible=false;return skip;}});
        row.setOnClickListener(v->{if(chosen||closing||!isShowing())return;chosen=true;pendingChoice=index;startClose();});
        items.addView(row,new LinearLayout.LayoutParams(-1,-2));if(active)row.setFocusedByDefault(true);
    }
    @Override public void show(){
        super.show();Window w=getWindow();if(w!=null)w.setLayout(-1,-1);anchor.addOnLayoutChangeListener(anchorLayout);anchor.addOnAttachStateChangeListener(attach);
        ViewTreeObserver o=anchor.getViewTreeObserver();if(o.isAlive())o.addOnScrollChangedListener(scroll);
        WeekBanner.track(host,this);layer.requestApplyInsets();
        // A hardware keyboard should start at the actual selection without throwing a
        // focus ring on an ordinary finger tap.
        layer.post(()->{if(isShowing()&&!layer.isInTouchMode())rows[selected>=0&&selected<rows.length?selected:0].requestFocus();});
    }
    @Override public void cancel(){if(isShowing()&&!closing)startClose();}
    private void startClose(){if(closing)return;closing=true;
        if(!MainActivity.animations()||!started||phase<=.005f){finishClose();return;}animateTo(0,(connected?172:78)*phase);}
    private void finishClose(){
        int which=pendingChoice;pendingChoice=-1;dismiss();
        if(which>=0&&!host.isFinishing()&&!host.isDestroyed()&&anchor.isAttachedToWindow())choice.pick(which);
    }
    /** Framework/owner teardown is immediate. A pending action never outlives its owner. */
    @Override public void dismiss(){if(layer!=null){layer.removeCallbacks(frame);moving=false;}pendingChoice=-1;closing=true;
        if(sourceHidden){sourceHidden=false;source().setAlpha(sourceAlpha);}
        anchor.removeOnLayoutChangeListener(anchorLayout);anchor.removeOnAttachStateChangeListener(attach);
        ViewTreeObserver o=anchor.getViewTreeObserver();if(o.isAlive())o.removeOnScrollChangedListener(scroll);super.dismiss();}
    private void animateTo(float dest,float ms){layer.removeCallbacks(frame);from=phase;to=dest;
        float scale=ValueAnimator.getDurationScale();if(!MainActivity.animations()||scale<=0){phase=dest;paintPhase();if(closing)finishClose();return;}
        duration=Math.max(20,Math.round(ms*scale));began=SystemClock.uptimeMillis();moving=true;step();}
    private void step(){if(!moving||layer==null)return;float t=MainActivity.animations()?QuickMorph.clamp((SystemClock.uptimeMillis()-began)/(float)duration):1;
        // Retract at once when the user interrupts the opening. The initial slope is
        // gentler than a pop, and the same continuous contour is traversed backwards.
        float f=closing?QuickMorph.smooth(t):t;phase=from+(to-from)*f;paintPhase();
        if(t>=1){moving=false;if(closing)finishClose();return;}layer.postOnAnimation(frame);}
    private void paintPhase(){if(layer==null||rows==null||panel==null)return;
        if(connected){
            // Text arrives after there is physical space for the *entire* label.
            // Reversing this curve also removes text before the shoulder folds in.
            for(int i=0;i<rows.length;i++){float at=.668f+.033f*i;float reveal=QuickMorph.smooth((phase-at)/(1-at));rows[i].setAlpha(reveal);rows[i].setTranslationY(dp(6)*(1-reveal));}
            if(toggle!=null)toggle.pose(QuickMorph.smooth((phase-.14f)/.70f));
            layer.invalidate();
        }else{
            float t=1-(1-phase)*(1-phase);panel.setAlpha(t);panel.setScaleX(.952f+.048f*t);panel.setScaleY(.952f+.048f*t);
            panel.setTranslationY((menuBounds.centerY()>anchorBounds.centerY()?-1:1)*dp(4)*(1-t));
        }}
    private void firstLayout(){
        if(started||closing||!readyToDraw)return;started=true;
        if(connected&&!sourceHidden){sourceAlpha=source().getAlpha();sourceHidden=true;source().setAlpha(0);}
        if(!MainActivity.animations()){phase=1;paintPhase();return;}
        animateTo(1,connected?295:122);
    }
    private final class Toggle extends FrameLayout {
        final WIcon original;final View cross;float last=-1;
        Toggle(Context c){super(c);setTag("wk_quick_toggle");setContentDescription(host.tr("Close actions","Закрыть меню"));
            setClickable(true);setFocusable(true);setOnClickListener(v->cancel());
            setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo n){super.onInitializeAccessibilityNodeInfo(v,n);n.setClassName("android.widget.Button");}});
            original=new WIcon(host,"dock-add",MainActivity.WHITE,host.navIconSize());addView(original,new FrameLayout.LayoutParams(-1,-1));
            cross=new View(c){final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);@Override protected void onDraw(Canvas canvas){
                p.setColor(MainActivity.WHITE);p.setStrokeWidth(Math.max(1,1.9f*getResources().getDisplayMetrics().density));p.setStrokeCap(Paint.Cap.ROUND);
                float x=getWidth()*.5f,y=getHeight()*.5f,arm=dp(8);canvas.drawLine(x-arm,y,x+arm,y,p);canvas.drawLine(x,y-arm,x,y+arm,p);}};
            cross.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);addView(cross,new FrameLayout.LayoutParams(-1,-1));
        }
        void pose(float t){if(last==t)return;last=t;original.setAlpha(1-t);original.setScaleX(1-t*.1f);original.setScaleY(1-t*.1f);cross.setAlpha(t);cross.setRotation(45*t);cross.setScaleX(.85f+t*.15f);cross.setScaleY(.85f+t*.15f);}
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int key=e.getKeyCode(),act=e.getAction();
        if(key==KeyEvent.KEYCODE_ESCAPE){if(act==KeyEvent.ACTION_UP)cancel();return true;}
        if((key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_UP)&&rows!=null){
            if(act==KeyEvent.ACTION_DOWN){int at=-1;for(int i=0;i<rows.length;i++)if(rows[i].isFocused()){at=i;break;}
                int next=at<0?(selected>=0?selected:0):clamp(at+(key==KeyEvent.KEYCODE_DPAD_DOWN?1:-1),0,rows.length-1);
                rows[next].requestFocusFromTouch();}return true;
        }
        if((key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_NUMPAD_ENTER||key==KeyEvent.KEYCODE_SPACE)&&rows!=null){
            if(toggle!=null&&toggle.isFocused()){if(act==KeyEvent.ACTION_UP)cancel();return true;}
            if(act==KeyEvent.ACTION_UP){View target=rows[selected>=0&&selected<rows.length?selected:0];for(View r:rows)if(r.isFocused()){target=r;break;}target.performClick();}return true;
        }
        return super.dispatchKeyEvent(e);
    }
    private final class Layer extends FrameLayout{
        private final Region boundsRegion=new Region(),hitRegion=new Region();private boolean outsideShape;
        Layer(Context c){super(c);}
        @Override public boolean dispatchTouchEvent(MotionEvent e){
            // clipPath affects pixels, not Android's hit search. An early tap on a
            // still-empty future row / the rounded cutout must dismiss rather than
            // activate invisible content. Assistive/keyboard activation of a real
            // option doesn't have to wait for a decorative fade.
            if(connected){int action=e.getActionMasked();
                if(action==MotionEvent.ACTION_DOWN&&readyToDraw){
                    morph.build(anchorBounds,menuBounds,phase,getResources().getDisplayMetrics().density,railGap);
                    boundsRegion.set(0,0,getWidth(),getHeight());hitRegion.setPath(morph.path,boundsRegion);
                    outsideShape=!hitRegion.contains((int)e.getX(),(int)e.getY());
                }
                if(outsideShape){if(action==MotionEvent.ACTION_UP){outsideShape=false;cancel();}else if(action==MotionEvent.ACTION_CANCEL)outsideShape=false;return true;}
            }
            return super.dispatchTouchEvent(e);
        }
        @Override protected void onMeasure(int ws,int hs){int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);if(panel!=null)position(w,h);}
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){if(panel==null)return;position(r-l,b-t);panel.layout(ix,iy,ix+panel.getMeasuredWidth(),iy+panel.getMeasuredHeight());
            if(connected&&toggle!=null)toggle.layout(anchorBounds.left,anchorBounds.top,anchorBounds.right,anchorBounds.bottom);
            firstLayout();}
        @Override protected void dispatchDraw(Canvas c){
            if(!connected||!readyToDraw){super.dispatchDraw(c);return;}
            morph.build(anchorBounds,menuBounds,phase,getResources().getDisplayMetrics().density,railGap);
            c.drawPath(morph.path,ink);int saved=c.save();c.clipPath(morph.path);
            super.dispatchDraw(c);c.restoreToCount(saved);
        }
    }
    /** Positions everything in this dialog's own coordinates, even if its anchor is in a
     * different window (weekday inside a floating editor) or the app is in split screen. */
    private void position(int width,int height){
        if(width<=0||height<=0)return;int il=0,it=0,ir=0,ib=0;WindowInsets wi=layer.getRootWindowInsets();
        if(wi!=null){if(Build.VERSION.SDK_INT>=30){android.graphics.Insets in=wi.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());il=in.left;it=in.top;ir=in.right;ib=in.bottom;}
            else{il=wi.getSystemWindowInsetLeft();it=wi.getSystemWindowInsetTop();ir=wi.getSystemWindowInsetRight();ib=wi.getSystemWindowInsetBottom();}}
        int mx=Math.min(dp(8),Math.max(0,(width-il-ir-1)/2)),my=Math.min(dp(8),Math.max(0,(height-it-ib-1)/2));
        safe.set(il+mx,it+my,Math.max(il+mx+1,width-ir-mx),Math.max(it+my+1,height-ib-my));
        View geo=source();geo.getLocationOnScreen(pa);layer.getLocationOnScreen(pl);
        if(!geo.getLocalVisibleRect(visible)||visible.isEmpty()){
            // A scrolled-away/detached setting does not leave a stranded menu on the
            // opposite edge. Allow the initial layout of a restored Quick Add to finish.
            if(anchor.isLaidOut()&&!checkingAnchor){checkingAnchor=true;layer.post(()->{checkingAnchor=false;Rect r=new Rect();
                if(isShowing()&&(!anchor.isShown()||!anchor.getLocalVisibleRect(r)||r.isEmpty()))dismiss();});}
            visible.set(0,0,geo.getWidth(),geo.getHeight());
        }
        anchorBounds.set(visible);anchorBounds.offset(pa[0]-pl[0],pa[1]-pl[1]);
        if(connected&&toggle!=null){toggle.measure(View.MeasureSpec.makeMeasureSpec(Math.max(0,anchorBounds.width()),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(Math.max(0,anchorBounds.height()),View.MeasureSpec.EXACTLY));
            railGap=dp(12);if(host.nav!=null&&host.nav.getWidth()>0){host.nav.getLocationOnScreen(pn);int near=pn[0]-pl[0],far=near+host.nav.getWidth();
                if(far<=anchorBounds.left)railGap=anchorBounds.left-far;else if(near>=anchorBounds.right)railGap=near-anchorBounds.right;}}
        int fontMax=host.getResources().getConfiguration().fontScale>1.3f?336:280;
        int widthPx=Math.min(safe.width(),Math.min(idealWidth,dp(fontMax)));widthPx=Math.max(1,widthPx);
        int ws=View.MeasureSpec.makeMeasureSpec(widthPx,View.MeasureSpec.EXACTLY);
        panel.measure(ws,View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));int natural=panel.getMeasuredHeight();
        int gap=dp(5),up=Math.max(0,anchorBounds.top-gap-safe.top),down=Math.max(0,safe.bottom-anchorBounds.bottom-gap);
        boolean above=preferAbove?(up>=natural||up>=down&&down<natural):!(down>=natural||down>=up&&up<natural);
        int room=above?up:down;
        // Only extremely short multi-window / keyboard configurations may overlap the
        // anchor. Preserve one complete, scrollable target there rather than clipping.
        if(room<dp(48)+dp(8))room=safe.height();
        panel.measure(ws,View.MeasureSpec.makeMeasureSpec(Math.max(1,Math.min(room,safe.height())),View.MeasureSpec.AT_MOST));
        int h=panel.getMeasuredHeight();boolean rtl=anchor.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
        // The global add shares its physical *outer* tangent with the crest,
        // even if the device mirrors text independently of the dock hardware.
        // Normal setting menus still align to their logical trailing edge.
        boolean opensRight=connected?anchorBounds.centerX()<safe.centerX():rtl;
        ix=clamp(opensRight?anchorBounds.left:anchorBounds.right-widthPx,safe.left,safe.right-widthPx);
        iy=clamp(above?anchorBounds.top-gap-h:anchorBounds.bottom+gap,safe.top,safe.bottom-h);
        menuBounds.set(ix,iy,ix+widthPx,iy+h);readyToDraw=!anchorBounds.isEmpty()&&!menuBounds.isEmpty();
        if(!connected){panel.setPivotX(clamp(anchorBounds.centerX()-ix,0,widthPx));panel.setPivotY(above?h:0);}
    }
}
