package com.weeknotch.app;

import android.app.Dialog;
import android.content.Context;
import android.os.Build;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;

/** Ephemeral, screen-reader-friendly feedback inside our own window, never an OS Toast. */
final class WeekBanner {
    private static final WeakHashMap<MainActivity,ArrayList<WeakReference<Dialog>>> windows=new WeakHashMap<>();
    private static final WeakHashMap<MainActivity,WeakReference<View>> active=new WeakHashMap<>();
    private WeekBanner(){}
    static void track(MainActivity a,Dialog d){
        if(a==null||d==null)return;ArrayList<WeakReference<Dialog>> stack=windows.get(a);
        if(stack==null){stack=new ArrayList<>();windows.put(a,stack);}
        for(int i=stack.size()-1;i>=0;i--){Dialog old=stack.get(i).get();if(old==null||old==d||!old.isShowing())stack.remove(i);}
        stack.add(new WeakReference<>(d));
    }
    private static Dialog top(MainActivity a){
        ArrayList<WeakReference<Dialog>> stack=windows.get(a);if(stack==null)return null;
        for(int i=stack.size()-1;i>=0;i--){Dialog d=stack.get(i).get();if(d!=null&&d.isShowing())return d;stack.remove(i);}
        return null;
    }
    static void clear(MainActivity a){
        WeakReference<View> r=active.remove(a);View prior=r==null?null:r.get();
        if(prior!=null&&prior.getParent() instanceof ViewGroup){prior.animate().cancel();((ViewGroup)prior.getParent()).removeView(prior);}
    }
    /** Activity teardown may also occur while an info sheet or keyboard is still open. */
    static void release(MainActivity a){
        clear(a);ArrayList<WeakReference<Dialog>> stack=windows.remove(a);if(stack==null)return;
        for(int i=stack.size()-1;i>=0;i--){Dialog d=stack.get(i).get();if(d!=null&&d.isShowing())d.dismiss();}
    }
    static void show(MainActivity a,String text){show(a,null,text);}
    static void show(MainActivity a,Dialog preferred,String text){
        if(a==null||text==null||text.trim().isEmpty())return;
        if(Looper.myLooper()!=Looper.getMainLooper()){a.runOnUiThread(()->show(a,preferred,text));return;}
        if(a.isFinishing()||a.isDestroyed())return;Dialog front=preferred!=null&&preferred.isShowing()?preferred:top(a);
        Window w=front==null?a.getWindow():front.getWindow();if(w==null)return;
        View decor=w.getDecorView();if(!(decor instanceof FrameLayout))return;
        FrameLayout root=(FrameLayout)decor;clear(a);
        final LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.HORIZONTAL);box.setGravity(Gravity.CENTER_VERTICAL);
        box.setTag("wk_banner");box.setBackground(WeekDialog.bg(a,MainActivity.HI,16,0));box.setElevation(WeekDialog.dp(a,4));
        box.setPadding(WeekDialog.dp(a,13),WeekDialog.dp(a,8),WeekDialog.dp(a,16),WeekDialog.dp(a,8));
        box.setMinimumHeight(WeekDialog.dp(a,44));box.setClickable(false);box.setFocusable(false);
        box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);box.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.setContentDescription(text);
        box.addView(new WIcon(a,"mark",MainActivity.FG,17),WeekDialog.dp(a,21),WeekDialog.dp(a,24));
        TextView msg=new TextView(a);msg.setText(text);msg.setTextSize(14);msg.setTextColor(MainActivity.WHITE);msg.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int avail=root.getWidth()>0?root.getWidth():a.getResources().getDisplayMetrics().widthPixels;
        msg.setMaxWidth(Math.max(WeekDialog.dp(a,50),Math.min(WeekDialog.dp(a,360),avail-WeekDialog.dp(a,94))));
        LinearLayout.LayoutParams mlp=new LinearLayout.LayoutParams(-2,-2);mlp.leftMargin=WeekDialog.dp(a,7);box.addView(msg,mlp);
        int bottom=0,top=0;WindowInsets ins=root.getRootWindowInsets();if(ins!=null){bottom=ins.getStableInsetBottom();top=ins.getStableInsetTop();}
        boolean inModal=front!=null;FrameLayout.LayoutParams place=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER_HORIZONTAL|(inModal?Gravity.TOP:Gravity.BOTTOM));
        if(inModal)place.topMargin=WeekDialog.dp(a,8)+(root.getHeight()>a.getResources().getDisplayMetrics().heightPixels*.83f?top:0);
        else place.bottomMargin=bottom+WeekDialog.dp(a,Math.max(28,a.dockHeight()+28));
        root.addView(box,place);active.put(a,new WeakReference<View>(box));
        int ms=Math.max(2700,Math.min(5600,1500+text.length()*42));
        AccessibilityManager am=(AccessibilityManager)a.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if(am!=null){if(Build.VERSION.SDK_INT>=29)ms=am.getRecommendedTimeoutMillis(ms,AccessibilityManager.FLAG_CONTENT_TEXT|AccessibilityManager.FLAG_CONTENT_ICONS);
            else if(am.isTouchExplorationEnabled())ms=Math.max(ms,6000);}
        final Runnable remove=()->{if(box.getParent()==root)root.removeView(box);};
        box.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}public void onViewDetachedFromWindow(View v){v.removeCallbacks(remove);}
        });
        if(MainActivity.animations()){box.setAlpha(.2f);box.setTranslationY(WeekDialog.dp(a,inModal?-5:5));box.animate().alpha(1).translationY(0).setDuration(125).start();}
        box.postDelayed(remove,ms);
    }
}
