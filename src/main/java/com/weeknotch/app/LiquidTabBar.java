package com.weeknotch.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.util.function.IntConsumer;

/** One shape for all four tabs: ordinary selection at rest, optical lens on contact only. */
final class LiquidTabBar extends ViewGroup {
    static final String[] ICONS={"clock","cal","list","settings"};
    private static final String[] DOCK_ART={"dock-clock","dock-week","dock-book","dock-gear"};
    private final MainActivity host; private final GlassPanel glass; private final IntConsumer navigate;
    private final RailSpring motion=new RailSpring();
    private final NavJelly jelly=new NavJelly();
    private final int[] navOrigin=new int[2],otherOrigin=new int[2];
    private float clearance; private final LiquidLens lens;private final DockStadium geometry;private final RectF rect,dest=new RectF();
    private final Paint layerPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final LensTilt tilt=new LensTilt();private final Paint focusPaint=new Paint(1);private float fingerX,fingerY;
    private final float den; private final int slop; private final String[] names=new String[4]; private final WIcon[] icons=new WIcon[4];
    private int chosen,filledSlot,pointer=-1,detent; private boolean opaque; private boolean drag,aborted;
    private float downX,downY,offset,lastContactF;private boolean suppressWall; private long lastFrame,lastHaptic,lastEvent,contactTime; private Bitmap base;
    private Canvas cacheCanvas;
    private final Path lensCutout = new Path();
    private final Paint solidFace = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean inputDirty = true, drewGlass;

    // The spring keeps moving after UP. Only a live single-pointer gesture
    // can turn on capture, refraction and the matching foreground cutout.
    private boolean holding() { return pointer >= 0 && !aborted && isEnabled(); }
    boolean wantsGlass() { return holding() && !opaque; }

    LiquidTabBar(MainActivity a,GlassPanel g,int initial,IntConsumer change){
        super(a);host=a;glass=g;geometry=g.stadium;rect=geometry.lens;navigate=change;den=getResources().getDisplayMetrics().density;slop=ViewConfiguration.get(a).getScaledTouchSlop();lens=new LiquidLens(a);lens.setDockContour(true);lens.setPrecomposedBackdrop(true);opaque=AppearancePrefs.load(a).style==AppearancePrefs.Style.SOLID;
        setWillNotDraw(false);setClipToOutline(false);setClipToPadding(false);setClipChildren(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);setFocusable(false);
        solidFace.setColor(0xff33363a);
        glass.bindTabs(this);
        chosen=clampIndex(initial);filledSlot=chosen;motion.snap(chosen);
        for(int i=0;i<4;i++){final int ix=i;names[i]=a.tabName(i);FrameLayout b=new FrameLayout(a);
            WIcon ico=new WIcon(a,DOCK_ART[i],MainActivity.WHITE,a.navIconSize());icons[i]=ico;ico.setFilled(i==filledSlot);FrameLayout.LayoutParams il=new FrameLayout.LayoutParams(-1,-1);il.bottomMargin=Math.round(18*den);b.addView(ico,il);b.addView(caption(a,i),captionFrame());b.setContentDescription(names[i]);b.setFocusable(true);b.setSelected(i==chosen);
            b.setOnClickListener(v->commit(ix));b.setOnLongClickListener(v->{a.openMenu();return true;});
            b.setAccessibilityDelegate(new AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo n){super.onInitializeAccessibilityNodeInfo(v,n);n.setClassName("android.widget.RadioButton");n.setCheckable(true);n.setChecked(chosen==ix);n.setSelected(chosen==ix);n.setCollectionItemInfo(AccessibilityNodeInfo.CollectionItemInfo.obtain(0,1,ix,1,false,chosen==ix));}});
            addView(b);
        }
        setAccessibilityDelegate(new AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo n){super.onInitializeAccessibilityNodeInfo(v,n);n.setCollectionInfo(AccessibilityNodeInfo.CollectionInfo.obtain(1,4,false,AccessibilityNodeInfo.CollectionInfo.SELECTION_MODE_SINGLE));}});
    }
    private void dirty(){invalidate();glass.invalidate();}
    // Each tab names itself under its glyph, so nobody has to guess what an icon means.
    private final TextView[] captions=new TextView[4];
    private TextView caption(Context c,int i){TextView t=new TextView(c);captions[i]=t;t.setText(names[i]);t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);t.setMaxLines(1);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,11);
        // Let longer Russian names fit on small screens even at large system font scales.
        // The accessible name of the tab itself is always the full translated string.
        int min=Math.max(1,Math.round(7*den));
        int max=Math.max(min+1,Math.round(Math.min(t.getTextSize(),12*den)));
        t.setAutoSizeTextTypeUniformWithConfiguration(min,max,1,android.util.TypedValue.COMPLEX_UNIT_PX);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);paintCaption(i,i==filledSlot);return t;}
    private FrameLayout.LayoutParams captionFrame(){FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-1,Math.round(15*den),Gravity.BOTTOM);p.bottomMargin=Math.round(10*den);p.leftMargin=Math.round(2*den);p.rightMargin=Math.round(2*den);return p;}
    private void paintCaption(int i,boolean on){if(captions[i]!=null)captions[i].setTextColor(on?MainActivity.WHITE:0xffa6a6a6);}
    private int clampIndex(int i){return Math.max(0,Math.min(3,i));}
    private float step(){return geometry.step;}
    private float center(int index){return geometry.center(index);}
    private float raw(float x){return geometry.index(x);}
    private void sizeGeometry(int w, int h) {
        int window = host.availableWidth();
        int basis = host.dp(DockMetrics.pressBasis(window));
        int planned = host.dp(DockMetrics.width(window));
        // If a nested preview is externally constrained, subtract only that
        // extra constraint, not the intentional compacting of the dock.
        geometry.size(w, h, Math.max(1, basis - Math.max(0, planned - w)));
    }
    @Override protected void onMeasure(int ws,int hs){int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);sizeGeometry(w,h);
        for(int i=0;i<4;i++){int cell=Math.max(1,geometry.boundary(i+1)-geometry.boundary(i));getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cell,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));}}
    @Override protected void onLayout(boolean change,int l,int t,int r,int b){sizeGeometry(getWidth(),getHeight());
        for(int i=0;i<4;i++){int x=geometry.boundary(i),right=x+getChildAt(i).getMeasuredWidth();View child=getChildAt(i);child.layout(x,0,right,getHeight());
            // Equal optical centres, even when a slot measures a fractional pixel.
            child.setTranslationX(geometry.center(i)-(x+right)*.5f);}
        updateClearance();
        inputDirty = true; // The caption can auto-size even when the outer size is unchanged.
        invalidate();
        if(change)post(()->{updateClearance();glass.refresh();});}
    /** Independent physical edge / Add / clipped-preview guard; never cut the glass in
     * half or move a hit target. The last 2.5dp is safe breathing room for antialiasing. */
    private void updateClearance(){
        float room=glass.drawGutterX();getLocationInWindow(navOrigin);
        if(glass==host.bar){
            int side=host.dockSide();float gapDp=host.availableWidth()-2*side-host.dockHeight()-host.barWidth();
            room=Math.min(room,den*Math.max(0,Math.min(side,gapDp)));
            if(host.add!=null&&host.add.isLaidOut()&&host.root!=null){host.root.getLocationInWindow(otherOrigin);
                float left=navOrigin[0]-otherOrigin[0]-host.root.getPaddingLeft();host.add.getLocationInWindow(otherOrigin);
                float right=otherOrigin[0]-navOrigin[0]-getWidth();if(left>0&&right>0)room=Math.min(room,Math.min(left,right));}
        }else if(glass.getParent() instanceof View){View vp=(View)glass.getParent();vp.getLocationInWindow(otherOrigin);
            float left=navOrigin[0]-otherOrigin[0],right=otherOrigin[0]+vp.getWidth()-navOrigin[0]-getWidth();
            if(left>0&&right>0)room=Math.min(room,Math.min(left,right));}
        clearance=Math.max(0,room-2.5f*den);
    }
    void setAppearance(AppearancePrefs.Config c) {
        opaque = c.style == AppearancePrefs.Style.SOLID;
        lens.setAppearance(c);
        if (wantsGlass()) glass.refresh();
        backdropChanged();
    }

    // A new page strip, layout, material or detent invalidates the texture. Several
    // touch samples can arrive before the next draw; compose their final state once.
    void backdropChanged() {
        inputDirty = true;
        dirty();
    }

    private void prepareLensInput() {
        if (!inputDirty) return;
        int w = getWidth(), h = getHeight();
        if (w < 2 || h < 2 || !isAttachedToWindow()) return;
        // Capture every real scene pixel around the floating lens in both dimensions.
        // Sampling at y<0 or y>h must never clamp to a duplicated row of the rail.
        int gx=glass.opticalGutter(),gy=glass.opticalGutterY(),bw=w+2*gx,bh=h+2*gy;
        if(base==null||base.getWidth()!=bw||base.getHeight()!=bh){base=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);base.setHasAlpha(false);cacheCanvas=new Canvas(base);}
        int outer=cacheCanvas.save();cacheCanvas.translate(gx,gy);glass.paintBackdrop(cacheCanvas,w,h,layerPaint);cacheCanvas.restoreToCount(outer);
        // 1.3.0 optical order: page, opaque plate, diffusion/tint, THEN the four
        // real tab icons and captions. Their contrast is what the lens refracts.
        // Never draw the parent here: that would feed the lens its own last frame.
        glass.finishLensInput(cacheCanvas, base, layerPaint);
        outer = cacheCanvas.save();
        cacheCanvas.translate(gx, gy);
        for (int i = 0; i < icons.length; i++) {
            View cell = getChildAt(i);
            if (cell.getVisibility() != VISIBLE || cell.getAlpha() <= 0f) continue;
            int saved = cacheCanvas.save();
            // getX includes the fractional pitch correction from onLayout.
            cacheCanvas.translate(cell.getX(), cell.getY());
            drawInk(icons[i]);
            drawInk(captions[i]);
            cacheCanvas.restoreToCount(saved);
        }
        cacheCanvas.restoreToCount(outer);
        dest.set(-gx, -gy, w + gx, h + gy);
        lens.setBackdrop(base, dest);
        inputDirty = false;
    }

    private void drawInk(View ink) {
        if (ink.getVisibility() != VISIBLE || ink.getAlpha() <= 0f ||
                ink.getWidth() <= 0 || ink.getHeight() <= 0) return;
        int saved = cacheCanvas.save();
        cacheCanvas.translate(ink.getX(), ink.getY());
        ink.draw(cacheCanvas);
        cacheCanvas.restoreToCount(saved);
    }

    private void presentGlyph(int to){
        to=clampIndex(to);if(to==filledSlot)return;
        int previous=filledSlot;filledSlot=to;
        icons[previous].setFilled(false);icons[to].setFilled(true);
        paintCaption(previous,false);paintCaption(to,true);
        // Rebind in this draw, including a cancel/rejected release or a preview move.
        inputDirty = true;
    }
    private void settleTo(int to,boolean animate){
        if(!animate||!MainActivity.animations()){motion.snap(to);jelly.clear();contactTime=lastFrame=0;}
        else motion.settle(to);
    }
    void select(int to,boolean animate){to=clampIndex(to);suppressWall=false;if(to!=chosen&&Math.abs(to-motion.x)>.17f&&animate&&MainActivity.animations())jelly.kick(Math.abs(to-motion.x));chosen=to;presentGlyph(to);
        for(int i=0;i<4;i++){getChildAt(i).setSelected(i==to);}
        settleTo(to,animate);dirty();
    }
    private void commit(int to){to=clampIndex(to);boolean same=to==chosen;select(to,true);
        if(!same)getChildAt(to).sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);navigate.accept(to);}
    private void abort(){if(pointer<0)return;suppressWall=true;aborted=true;drag=false;presentGlyph(chosen);settleTo(chosen,true);getParent().requestDisallowInterceptTouchEvent(false);dirty();}
    private void followSample(float wx,long now){
        float f=raw(wx)-offset,dt=Math.max(1,now-lastEvent)*.001f;
        float old=motion.x,rawV=(f-lastContactF)/Math.max(1f/240,dt),v=Math.max(-22,Math.min(22,rawV));
        motion.follow(Math.max(0,Math.min(3,f)),dt);
        if(MainActivity.animations()&&jelly.contact(old,motion.x,v))contactTime=System.nanoTime();
        lastContactF=f;lastEvent=now;
    }
    @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e){return true;}
    @Override public boolean onTouchEvent(android.view.MotionEvent e){
        switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN: {
            if (!isEnabled() || getWidth() == 0) return false;
            pointer = e.getPointerId(0);
            downX = fingerX = e.getX();
            downY = fingerY = e.getY();
            lastEvent = e.getEventTime();
            aborted = drag = suppressWall = false;
            detent = chosen;
            float f = raw(downX);
            offset = RailSpring.pick(f, 3) == chosen ? Math.max(-.24f, Math.min(.24f, f - chosen)) : 0;
            lastContactF = f - offset;
            jelly.begin(motion.x);
            motion.aim(Math.max(0, Math.min(3, lastContactF)), true);
            tilt.reset();
            updateClearance();
            inputDirty = true;
            if (wantsGlass()) glass.beginPress();
            dirty();
            return true;
        }
        case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_POINTER_UP:abort();return true;
        case MotionEvent.ACTION_MOVE:{if(pointer<0||aborted)return true;int p=e.findPointerIndex(pointer);if(p<0){abort();return true;}fingerX=e.getX(p);fingerY=e.getY(p);float dx=fingerX-downX,dy=fingerY-downY;dirty();
            if((!drag&&Math.abs(dy)>slop*1.35f&&Math.abs(dy)>Math.abs(dx)*1.25f)||e.getY(p)<-30*den||e.getY(p)>getHeight()+30*den){abort();return true;}
            if(!drag&&Math.abs(dx)>slop){drag=true;getParent().requestDisallowInterceptTouchEvent(true);}
            if(drag||(Math.abs(dx)>.55f*den&&Math.abs(dx)>=Math.abs(dy))){for(int i=Math.max(0,e.getHistorySize()-8);i<e.getHistorySize();i++){long tm=e.getHistoricalEventTime(i);if(tm>lastEvent)followSample(e.getHistoricalX(p,i),tm);}
                float f=raw(fingerX)-offset;followSample(fingerX,e.getEventTime());int d=RailSpring.pick(f,3);presentGlyph(d);if(d!=detent){detent=d;long tm=SystemClock.uptimeMillis();if(tm-lastHaptic>=66&&MainActivity.animations()){performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);lastHaptic=tm;}}dirty();}return true;}
        case MotionEvent.ACTION_UP: {
            int p = e.findPointerIndex(pointer);
            if (!holding() || p < 0 || e.getY(p) < -slop || e.getY(p) > getHeight()+slop) {
                if (!aborted) abort();
                pointer = -1;
                return true;
            }
            boolean scrub = drag;
            int ix = RailSpring.pick(raw(e.getX(p)) - (scrub ? offset : 0), 3);
            // Turn off the optical pass before even a synchronous navigation callback.
            pointer = -1;
            drag = false;
            getParent().requestDisallowInterceptTouchEvent(false);
            if (scrub) commit(ix); else getChildAt(ix).performClick();
            dirty();
            return true;
        }
        case MotionEvent.ACTION_CANCEL:abort();pointer=-1;return true;
        default:return true;}
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);if(!hasFocus&&pointer>=0){abort();pointer=-1;}}
    @Override protected void onDraw(Canvas c){
        drewGlass = false;
        if(getWidth()<=0 || getHeight()<=0)return;long time=System.nanoTime();float dt=lastFrame==0?1f/60:(time-lastFrame)*1e-9f;lastFrame=time;
        boolean moving=false,enabled=ValueAnimator.areAnimatorsEnabled();
        if(enabled){
            float before=motion.x,oldV=motion.v;moving=motion.advance(dt);
            if(!motion.direct&&(motion.x<=0||motion.x>=3)){
                float edge=motion.x<=0?0:3;
                if(!suppressWall){float toward=edge==0?Math.min(motion.v,oldV):Math.max(motion.v,oldV);if(jelly.contact(before,edge,toward))contactTime=time;}
                if(motion.target==edge){motion.x=edge;motion.v=0;}
            }else if(!motion.direct&&!suppressWall)jelly.contact(before,motion.x,motion.v);
            boolean parked=(motion.x<=0||motion.x>=3)&&(motion.direct||motion.x==motion.target);
            float since=contactTime==0?dt:Math.max(0,(time-contactTime)*1e-9f);contactTime=0;
            moving|=jelly.advance(dt,motion.v,parked,since);
        }else{motion.reduced();jelly.clear();contactTime=0;}
        boolean touching=holding();
        presentGlyph(touching?RailSpring.pick(motion.x,3):chosen);
        float p=enabled?Math.max(0,Math.min(1,motion.p)):(touching?1:0);
        float dir=enabled?Math.max(-1,Math.min(1,motion.v*.088f)):0;
        geometry.pose(motion.x,p,jelly.strain,jelly.impact,jelly.rock,jelly.wall,clearance,Math.max(0,glass.drawGutterY()-.6f*den));
        glass.paintRail(c);
        DockStadium.outline(lensCutout, rect, geometry.taper, geometry.tip);
        if (wantsGlass()) {
            prepareLensInput();
            drewGlass = !inputDirty && base != null && !rect.isEmpty();
        }
        if (drewGlass) {
            float tx = (fingerX - rect.centerX()) / Math.max(1f, rect.width() * .5f);
            float ty = (fingerY - rect.centerY()) / Math.max(1f, rect.height() * .5f);
            moving |= tilt.advance(dt, enabled, tx, ty, dir);
            lens.setShapeWobble(geometry.taper, geometry.tip);
            lens.draw(c, rect, p, dir, false, tilt.x, tilt.y);
        } else {
            // No shader, mesh, tint or rim, even on the very first release frame.
            // Icons and text now come entirely from the live foreground.
            c.drawPath(lensCutout, solidFace);
        }
        if(moving){postInvalidateOnAnimation();glass.postInvalidateOnAnimation();}else lastFrame=0;
    }
    @Override protected void dispatchDraw(Canvas canvas){
        // Cut a hole only when this frame already contains the refracted ink.
        // A cached bitmap from an earlier press is not evidence of a live lens.
        int save = canvas.save();
        if (drewGlass) canvas.clipOutPath(lensCutout);
        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);
        // Accessibility/keyboard focus remains a sharp UI affordance, independent of the sampled ink.
        if(!isInTouchMode())for(int i=0;i<getChildCount();i++){View v=getChildAt(i);if(v.isFocused()){focusPaint.setStyle(Paint.Style.STROKE);focusPaint.setStrokeWidth(Math.max(1,den));focusPaint.setColor(0xe4c6deff);float inset=2.4f*den;canvas.drawRoundRect(v.getLeft()+inset,inset,v.getRight()-inset,getHeight()-inset,getHeight()/2f,getHeight()/2f,focusPaint);break;}}
    }
    @Override protected void onDetachedFromWindow(){pointer=-1;aborted=drag=false;presentGlyph(chosen);motion.snap(chosen);jelly.clear();lastFrame=contactTime=0;lens.clearBackdrop();base=null;cacheCanvas=null;inputDirty=true;drewGlass=false;tilt.reset();super.onDetachedFromWindow();}

}
