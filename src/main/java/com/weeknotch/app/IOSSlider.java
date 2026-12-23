package com.weeknotch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.SeekBar;

/** A continuous native range with iOS-like visual geometry, not an image or a
 * simulated accessibility control. SeekBar owns the range, touch arbitration
 * inside ScrollView, DPAD in either direction and the TalkBack range actions. */
final class IOSSlider extends SeekBar {
    private static final int BLUE=0xff70a8ff,TRACK=0xff45474e,DISABLED_TRACK=0xff35373b;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private float lift,fromLift,desiredLift;
    private long started;
    private boolean interrupted;

    IOSSlider(Context context) {
        super(context);
        density=getResources().getDisplayMetrics().density;
        // The extra end room accommodates the full, raised thumb at 0 and 100.
        int cap=Math.round(22*density);setPadding(cap,0,cap,0);
        setBackground(null);setThumb(null);setTickMark(null);setSplitTrack(false);
        setMax(100);setKeyProgressIncrement(1);setFocusable(true);
    }

    private void updateLift(long now) {
        if(lift==desiredLift)return;
        long duration=desiredLift>fromLift?122:166;
        float t=Math.max(0,Math.min(1,(now-started)/(float)duration));
        // A short monotone ease, without spring overshoot at the ends of the bar.
        float inverse=1-t;
        lift=t==1?desiredLift:fromLift+(desiredLift-fromLift)*(1-inverse*inverse*inverse);
    }
    private void pressure(boolean down) {
        float next=down?1:0;
        if(next==desiredLift)return;
        long now=SystemClock.uptimeMillis();updateLift(now);
        fromLift=lift;started=now;desiredLift=next;
        if(!MainActivity.animations())lift=next;
        invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent event) {
        int kind=event.getActionMasked();
        if(!isEnabled())return false;
        if(kind==MotionEvent.ACTION_DOWN){interrupted=false;pressure(true);}
        else if(interrupted)return true;
        if(kind==MotionEvent.ACTION_POINTER_DOWN||kind==MotionEvent.ACTION_POINTER_UP){
            interrupted=true;
            MotionEvent cancel=MotionEvent.obtain(event);
            try{cancel.setAction(MotionEvent.ACTION_CANCEL);super.onTouchEvent(cancel);}finally{cancel.recycle();}
            pressure(false);return true;
        }
        boolean used=super.onTouchEvent(event);
        if(!used||kind==MotionEvent.ACTION_UP||kind==MotionEvent.ACTION_CANCEL)pressure(false);
        invalidate();return used;
    }
    @Override public boolean onKeyDown(int k,KeyEvent e){boolean used=super.onKeyDown(k,e);if(used)invalidate();return used;}
    @Override public synchronized void setProgress(int n){super.setProgress(n);invalidate();}
    @Override public void setProgress(int n,boolean animate){super.setProgress(n,animate);invalidate();}
    @Override public void setEnabled(boolean enabled){super.setEnabled(enabled);if(!enabled)pressure(false);invalidate();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(!focused)pressure(false);}
    @Override protected void onDetachedFromWindow(){lift=fromLift=desiredLift=0;interrupted=false;super.onDetachedFromWindow();}

    @Override protected synchronized void onDraw(Canvas c) {
        // Do not call SeekBar's default drawing: no Android ripple/halo, tick
        // marks or second thumb can show below or through the white face.
        if(!MainActivity.animations())lift=desiredLift;else updateLift(SystemClock.uptimeMillis());
        float left=getPaddingLeft(),right=Math.max(left,getWidth()-getPaddingRight());
        float cy=(getHeight()+getPaddingTop()-getPaddingBottom())*.5f;
        float f=(getProgress()-getMin())/(float)Math.max(1,getMax()-getMin());
        boolean rtl=getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
        float x=rtl?right-f*(right-left):left+f*(right-left);
        float railH=Math.min(2*density,getHeight()*.25f);
        ink.setStyle(Paint.Style.FILL);ink.setColor(isEnabled()?TRACK:DISABLED_TRACK);
        c.drawRoundRect(left,cy-railH,right,cy+railH,railH,railH,ink);
        if(f>0){ink.setColor(isEnabled()?BLUE:0xff6a707b);
            c.drawRoundRect(rtl?x:left,cy-railH,rtl?right:x,cy+railH,railH,railH,ink);}
        float hw=Math.min((17f+3.4f*lift)*density,getWidth()*.48f);
        float hh=Math.min((11f+2.35f*lift)*density,getHeight()*.46f);
        // Slight contact shadow, behind (never on or through) the opaque face.
        ink.setColor(0x43000000);float dy=(1.15f+.6f*lift)*density;
        c.drawRoundRect(x-hw-.4f*density,cy-hh+dy,x+hw+.4f*density,cy+hh+dy,hh,hh,ink);
        if(hasFocus()&&!isInTouchMode()&&isEnabled()){
            ink.setColor(BLUE);float rim=1.8f*density;
            c.drawRoundRect(x-hw-rim,cy-hh-rim,x+hw+rim,cy+hh+rim,hh+rim,hh+rim,ink);
        }
        ink.setColor(Color.WHITE);c.drawRoundRect(x-hw,cy-hh,x+hw,cy+hh,hh,hh,ink);
        if(lift!=desiredLift)postInvalidateOnAnimation();
    }
}
