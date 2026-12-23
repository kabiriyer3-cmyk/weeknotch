package com.weeknotch.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Checkable;

/** An unmarked switch with one fully opaque white thumb. Holding lifts the oval
 * without changing its material; only the thumb position and the track's fill
 * communicate the on/off state. Accessibility exposes the same checked value. */
final class LiquidSwitch extends View implements Checkable {
    interface Change { boolean request(boolean desired); }
    private static final long HOLD_MS=130L;
    private final Change change;
    private final RailSpring motion=new RailSpring(),lift=new RailSpring();
    private final RectF thumb=new RectF(),track=new RectF();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final float den;
    private final int slop;
    private boolean checked,drag,aborted,lifted,grabbed;
    private int pointer=-1;
    private float x0,y0,fingerX,fingerY,initial;
    private long frame,lastEvent,downAt;
    private Bitmap under;
    private final Runnable holdTask=()->beginLift();

    LiquidSwitch(Context c,String label,boolean initial,Change listener) {
        super(c);
        den=getResources().getDisplayMetrics().density;
        slop=ViewConfiguration.get(c).getScaledTouchSlop();
        change=listener;checked=initial;
        motion.snap(checked?1:0);
        setId(View.generateViewId());setContentDescription(label);
        setClickable(true);setFocusable(true);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    // Appearance presets style glass surfaces only. Switches intentionally remain
    // solid and identical in Liquid, Frosted and Solid modes.
    void setAppearance(AppearancePrefs.Config ignored){}
    @Override public boolean isChecked(){return checked;}
    @Override public void setChecked(boolean value){sync(value,true);}
    @Override public void toggle(){performClick();}
    void sync(boolean next,boolean animate) {
        boolean different=checked!=next;
        if(different&&pointer>=0)cancelTouch();
        checked=next;
        if(animate&&MainActivity.animations())motion.settle(next?1:0);else motion.snap(next?1:0);
        if(different){makeBackdrop();sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);}
        invalidate();
    }
    private void commit(boolean value) {
        boolean after=value;
        if(value!=checked&&change!=null)after=change.request(value);
        if(after!=checked)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        sync(after,true);
    }
    @Override public boolean performClick() {
        if(!isEnabled())return false;
        super.performClick();
        commit(!checked);
        return true;
    }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo n) {
        super.onInitializeAccessibilityNodeInfo(n);
        n.setClassName("android.widget.Switch");n.setCheckable(true);n.setChecked(checked);n.setClickable(true);
    }
    @Override public void onInitializeAccessibilityEvent(AccessibilityEvent e) {
        super.onInitializeAccessibilityEvent(e);e.setClassName("android.widget.Switch");e.setChecked(checked);
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh) {
        super.onSizeChanged(w,h,ow,oh);
        float tw=Math.min(64*den,Math.max(1,w-2*den));
        float th=Math.min(Math.min(32*den,Math.max(1,h-2*den)),tw*.52f);
        track.set((w-tw)/2,(h-th)/2,(w+tw)/2,(h+th)/2);
        makeBackdrop();
    }
    private void makeBackdrop() {
        int w=getWidth(),h=getHeight();if(w<2||h<2)return;
        if(under==null||under.getWidth()!=w||under.getHeight()!=h)under=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        under.eraseColor(Color.TRANSPARENT);Canvas c=new Canvas(under);float r=track.height()/2;
        int c0=checked?0xff377ee6:0xff333336,c1=checked?0xff2053a3:0xff232325;
        styleFill(Color.WHITE);
        p.setShader(new LinearGradient(track.left,track.top,track.right,track.bottom,c0,c1,Shader.TileMode.CLAMP));
        c.drawRoundRect(track,r,r,p);p.setShader(null);
        p.setStyle(Paint.Style.STROKE);p.setColor(checked?0xff5d9cff:0xff404043);
        p.setStrokeWidth(Math.max(1,.7f*den));c.drawRoundRect(track,r,r,p);
        // Intentionally no I/O symbols, icons or texture underneath the thumb.
        styleFill(Color.WHITE);invalidate();
    }
    private void styleFill(int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);}
    private static float clamp(float x,float a,float b){return Math.max(a,Math.min(b,x));}
    private float margin(){return Math.min(2.5f*den,track.height()*.10f);}
    private float restHalfH(){return Math.max(.5f,track.height()*.5f-margin());}
    private float restHalfW(){return Math.max(.5f,Math.min(restHalfH()*1.45f,(track.width()-2*margin())*.35f));}
    private float startX(){return track.left+margin()+restHalfW();}
    private float travel(){return Math.max(den,track.width()-2*(restHalfW()+margin()));}
    private float progress(float x){return grabbed?initial+(x-x0)/travel():(x-startX())/travel();}
    private void parentDisallow(boolean yes){ViewParent parent=getParent();if(parent!=null)parent.requestDisallowInterceptTouchEvent(yes);}
    private void beginLift() {
        if(pointer<0||aborted||!isEnabled()||lifted)return;
        lifted=true;lift.settle(1);invalidate();
    }
    private void endPointer() {
        removeCallbacks(holdTask);
        pointer=-1;drag=false;lifted=false;lift.settle(0);
        setPressed(false);parentDisallow(false);invalidate();
    }
    private void cancelTouch() {
        aborted=true;endPointer();
        motion.settle(checked?1:0);invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN) {
            if(!isEnabled()||track.isEmpty())return false;
            removeCallbacks(holdTask);
            pointer=e.getPointerId(0);initial=clamp(motion.x,0,1);
            x0=fingerX=e.getX();y0=fingerY=e.getY();lastEvent=downAt=e.getEventTime();
            float cx=startX()+travel()*initial;
            grabbed=Math.abs(x0-cx)<=restHalfW()+2*den;
            aborted=false;drag=false;lifted=false;
            motion.aim(initial,true);setPressed(true);postDelayed(holdTask,HOLD_MS);invalidate();
            return true;
        }
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_POINTER_UP) {
            if(pointer>=0)cancelTouch();return true;
        }
        if(pointer<0)return aborted;
        int index=e.findPointerIndex(pointer);if(index<0){cancelTouch();return true;}
        fingerX=e.getX(index);fingerY=e.getY(index);float dx=fingerX-x0,dy=fingerY-y0;
        if(action==MotionEvent.ACTION_MOVE) {
            if((!drag&&Math.abs(dy)>slop&&Math.abs(dy)>Math.abs(dx))||Math.abs(dy)>getHeight()*.9f){cancelTouch();return true;}
            // Follow fractional movement before Android's click/drag threshold.
            // That threshold decides intent, never the first frame of movement.
            boolean horizontal=Math.abs(dx)>=Math.abs(dy)*.95f;
            if(drag||(horizontal&&Math.abs(dx)>.55f*den)) {
                if(!drag&&Math.abs(dx)>slop){drag=true;parentDisallow(true);}
                // A definite slide need not wait for the stationary hold threshold.
                if(drag||Math.abs(dx)>Math.min(slop,4f*den))beginLift();
                motion.follow(RailSpring.soft(progress(fingerX),1),Math.max(1,e.getEventTime()-lastEvent)/1000f);
                lastEvent=e.getEventTime();
            }
            if(e.getEventTime()-downAt>=HOLD_MS)beginLift();
            invalidate();return true;
        }
        if(action==MotionEvent.ACTION_UP) {
            boolean accept=!aborted&&Math.abs(dy)<getHeight()*.9f;
            boolean slide=drag;float finalPos=progress(fingerX);
            endPointer(); // Lift eases back independently of whether a preference change was accepted.
            if(accept){if(slide)commit(finalPos>=.5f);else performClick();}
            else motion.settle(checked?1:0);
            invalidate();return true;
        }
        return true;
    }
    @Override protected void onDraw(Canvas c) {
        if(track.isEmpty())return;
        if(under==null)makeBackdrop();
        if(under!=null){styleFill(Color.WHITE);c.drawBitmap(under,0,0,p);}
        long ns=System.nanoTime();float dt=frame==0?1f/60:(ns-frame)*1e-9f;frame=ns;
        boolean animate=MainActivity.animations(),moving=false;
        boolean live=lifted&&pointer>=0&&!aborted;
        if(animate){moving=motion.advance(dt);moving|=lift.advance(dt);}
        else {motion.reduced();lift.snap(live?1:0);}
        float press=clamp(motion.p,0,1),dir=clamp(motion.v*.095f,-1,1),grow=clamp(lift.x,0,1.04f);
        float overshoot=animate?clamp(Math.max(-motion.target,motion.target-1)/.11f,0,1):0;
        float w=restHalfW(),h=restHalfH();
        // Lift the white oval on a real hold, even without motion.
        // Leave the track still: its exposed edge makes the growth legible.
        float stretch=w*(.21f*Math.abs(dir)+.045f*press*(1-Math.min(1,grow))+.075f*overshoot);
        float inset=Math.min(1.35f*den,Math.min(getWidth(),getHeight())*.04f);
        float hw=Math.min(getWidth()*.5f-inset,w*(1+.36f*grow)+stretch);
        float hh=Math.min(getHeight()*.5f-inset,h*(1+.39f*grow-.072f*Math.abs(dir)));
        hw=Math.max(.5f,hw);hh=Math.max(.5f,hh);
        // Leading edge follows the pointer; its soft tail temporarily lags and
        // regains the capsule's 1.45:1 proportion when the spring settles.
        float x=startX()+travel()*motion.x-dir*stretch*.31f;
        x=clamp(x,inset+hw,getWidth()-inset-hw);
        float y=track.centerY();thumb.set(x-hw,y-hh,x+hw,y+hh);
        // A single, unconditionally opaque draw for rest, touch and spring return.
        // Paint alpha is reset by setColor: nothing underneath can show through.
        styleFill(Color.WHITE);c.drawRoundRect(thumb,hh,hh,p);
        if(isFocused()&&!isInTouchMode()) {
            p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setColor(0xffd5e5fb);p.setStrokeWidth(den);
            float r=track.height()*.5f;c.drawRoundRect(track,r,r,p);
        }
        styleFill(Color.WHITE);
        if(moving)postInvalidateOnAnimation();else frame=0;
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);if(!focused&&pointer>=0)cancelTouch();
    }
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(holdTask);pointer=-1;lifted=false;drag=false;setPressed(false);
        motion.snap(checked?1:0);lift.snap(0);frame=0;under=null;super.onDetachedFromWindow();
    }
}
